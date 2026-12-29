package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.example.data.TakeFourRepository
import com.example.data.model.RiffEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class RecordPhase {
    IDLE,
    RECORDING,
    PAUSED,
}

data class RecorderState(
    val phase: RecordPhase = RecordPhase.IDLE,
    val elapsedMs: Long = 0L,
    val totalSamples: Long = 0L,
    val linkedSongId: Long? = null,
    val linkedSongTitle: String? = null,
    val currentTakeTitle: String = "",
    val activeFilePath: String? = null,
    val waveformPeaks: List<Float> = emptyList(),
    val bookmarkedCount: Int = 0,
    val lastMessage: String? = null,
    val errorMessage: String? = null,
)

/**
 * Real local PCM WAV recorder with pause/resume, live waveform peaks,
 * 20-second lookback riff bookmarking (clipped cleanly at take start),
 * backgrounding finalization, and interrupted take recovery.
 */
class RecorderEngine(
    private val audioCoordinator: AudioCoordinator,
    private val repository: TakeFourRepository,
) {
    private val sampleRate = WavUtils.DEFAULT_SAMPLE_RATE
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null
    private var activeFile: File? = null
    private var activeStartMs: Long = 0L
    @Volatile
    private var isPausedFlag: Boolean = false
    @Volatile
    private var stopRequested: Boolean = false
    @Volatile
    private var currentSampleCount: Long = 0L

    private val _state = MutableStateFlow(RecorderState())
    val state: StateFlow<RecorderState> = _state.asStateFlow()

    fun setLinkedSong(songId: Long?, songTitle: String?) {
        _state.update { it.copy(linkedSongId = songId, linkedSongTitle = songTitle) }
    }

    fun clearMessage() {
        _state.update { it.copy(lastMessage = null, errorMessage = null) }
    }

    @SuppressLint("MissingPermission")
    fun startRecording(songIdOverride: Long? = null, songTitleOverride: String? = null): Boolean {
        if (_state.value.phase == RecordPhase.RECORDING) return true
        if (_state.value.phase == RecordPhase.PAUSED) {
            resumeRecording()
            return true
        }
        if (!audioCoordinator.acquireMic(MicOwner.RECORDER)) {
            _state.update { it.copy(errorMessage = "Microphone is currently in use by Tuner.") }
            return false
        }

        val songId = songIdOverride ?: _state.value.linkedSongId
        val songTitle = songTitleOverride ?: _state.value.linkedSongTitle
        val stamp = SimpleDateFormat("MMM d HH:mm", Locale.US).format(Date())
        val takeTitle = if (!songTitle.isNullOrBlank()) "$songTitle take" else "Take $stamp"
        val file = repository.newAudioFile("take")
        activeFile = file
        activeStartMs = System.currentTimeMillis()
        currentSampleCount = 0L
        isPausedFlag = false
        stopRequested = false

        _state.update {
            it.copy(
                phase = RecordPhase.RECORDING,
                elapsedMs = 0L,
                totalSamples = 0L,
                linkedSongId = songId,
                linkedSongTitle = songTitle,
                currentTakeTitle = takeTitle,
                activeFilePath = file.absolutePath,
                waveformPeaks = emptyList(),
                bookmarkedCount = 0,
                errorMessage = null,
                lastMessage = null,
            )
        }

        captureJob = scope.launch {
            WavUtils.writePlaceholderHeader(file, sampleRate)
            repository.preferences.markTakeInProgress(
                path = file.absolutePath,
                startTimeMs = activeStartMs,
                songId = songId,
                title = takeTitle,
            )

            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val audioRecord = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2,
                )
            }.getOrNull()

            if (audioRecord == null || audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { audioRecord?.release() }
                repository.preferences.clearTakeInProgress()
                file.delete()
                audioCoordinator.releaseMic(MicOwner.RECORDER)
                _state.update {
                    it.copy(
                        phase = RecordPhase.IDLE,
                        activeFilePath = null,
                        errorMessage = "Microphone recording unavailable on this device.",
                    )
                }
                return@launch
            }

            val shortBuf = ShortArray(2048)
            val byteBuf = ByteBuffer.allocate(shortBuf.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            val peaks = ArrayDeque<Float>(120)

            try {
                audioRecord.startRecording()
                RandomAccessFile(file, "rw").use { raf ->
                    raf.seek(WavUtils.HEADER_SIZE.toLong())

                    while (isActive && !stopRequested) {
                        if (isPausedFlag) {
                            kotlinx.coroutines.delay(50L)
                            continue
                        }
                        val read = audioRecord.read(shortBuf, 0, shortBuf.size)
                        if (read > 0) {
                            byteBuf.clear()
                            var maxAmp = 0
                            for (i in 0 until read) {
                                val s = shortBuf[i]
                                byteBuf.putShort(s)
                                val a = abs(s.toInt())
                                if (a > maxAmp) maxAmp = a
                            }
                            raf.write(byteBuf.array(), 0, read * 2)
                            currentSampleCount += read

                            val peak = (maxAmp / 32768f).coerceIn(0.03f, 1f)
                            if (peaks.size >= 96) peaks.removeFirst()
                            peaks.addLast(peak)

                            val elapsed = WavUtils.durationMs(currentSampleCount, sampleRate)
                            _state.update {
                                it.copy(
                                    elapsedMs = elapsed,
                                    totalSamples = currentSampleCount,
                                    waveformPeaks = peaks.toList(),
                                )
                            }
                        } else if (read < 0) {
                            break
                        }
                    }
                }
            } catch (e: Exception) {
                _state.update { it.copy(errorMessage = "Recording interrupted: ${e.message ?: "error"}") }
            } finally {
                runCatching {
                    audioRecord.stop()
                    audioRecord.release()
                }
                finalizeAndPersistTake(file, takeTitle, songId)
                audioCoordinator.releaseMic(MicOwner.RECORDER)
            }
        }
        return true
    }

    fun pauseRecording() {
        if (_state.value.phase == RecordPhase.RECORDING) {
            isPausedFlag = true
            _state.update { it.copy(phase = RecordPhase.PAUSED, lastMessage = "Take paused.") }
        }
    }

    fun resumeRecording() {
        if (_state.value.phase == RecordPhase.PAUSED) {
            isPausedFlag = false
            _state.update { it.copy(phase = RecordPhase.RECORDING, lastMessage = null) }
        }
    }

    fun stopAndSaveTake() {
        if (_state.value.phase == RecordPhase.IDLE) return
        stopRequested = true
        isPausedFlag = false
    }

    /** Called on lifecycle ON_STOP so backgrounding cleanly pauses & finalizes the take. */
    fun finalizeOnBackground() {
        if (_state.value.phase != RecordPhase.IDLE) {
            stopRequested = true
            isPausedFlag = false
        }
    }

    /**
     * Marks a riff bookmark covering the previous 20 seconds of the active take,
     * clipped cleanly at sample 0 if the take is under 20 seconds long.
     */
    fun markRiffBookmark() {
        val currentFile = activeFile ?: return
        val phase = _state.value.phase
        if (phase == RecordPhase.IDLE) return

        val snapshotSamples = currentSampleCount
        if (snapshotSamples <= sampleRate / 4) {
            _state.update { it.copy(lastMessage = "Keep playing a moment before marking a riff.") }
            return
        }

        val bounds = WavUtils.computeBookmarkBounds(
            currentSample = snapshotSamples,
            sampleRate = sampleRate,
            lookbackSeconds = WavUtils.BOOKMARK_LOOKBACK_SECONDS,
        )
        val clipIndex = _state.value.bookmarkedCount + 1
        val baseTitle = _state.value.currentTakeTitle.ifBlank { "Take" }
        val songId = _state.value.linkedSongId

        scope.launch {
            val destFile = repository.newAudioFile("riff")
            val copiedSamples = WavUtils.sliceWav(
                source = currentFile,
                destination = destFile,
                bounds = bounds,
                sampleRate = sampleRate,
            )
            if (copiedSamples > 0L) {
                val clipMs = WavUtils.durationMs(copiedSamples, sampleRate)
                repository.saveRiff(
                    RiffEntity(
                        title = "$baseTitle — Riff #$clipIndex",
                        filePath = destFile.absolutePath,
                        sourceFilePath = currentFile.absolutePath,
                        songId = songId,
                        durationMs = clipMs,
                        sampleRate = sampleRate,
                        isClip = true,
                        tagsCsv = "bookmark",
                    ),
                )
                val sec = (clipMs / 1000L).coerceAtLeast(1L)
                _state.update {
                    it.copy(
                        bookmarkedCount = clipIndex,
                        lastMessage = "Saved ${sec}s riff bookmark #$clipIndex.",
                    )
                }
            } else {
                destFile.delete()
                _state.update { it.copy(errorMessage = "Could not slice riff bookmark.") }
            }
        }
    }

    private suspend fun finalizeAndPersistTake(file: File, title: String, songId: Long?) {
        withContext(Dispatchers.IO) {
            val samples = WavUtils.finalizeHeader(file, sampleRate)
            repository.preferences.clearTakeInProgress()
            if (samples > sampleRate / 5) { // keep takes >= 0.2s
                val durationMs = WavUtils.durationMs(samples, sampleRate)
                repository.saveRiff(
                    RiffEntity(
                        title = title,
                        filePath = file.absolutePath,
                        sourceFilePath = null,
                        songId = songId,
                        durationMs = durationMs,
                        sampleRate = sampleRate,
                        isClip = false,
                        tagsCsv = "take",
                    ),
                )
                val sec = (durationMs / 1000L).coerceAtLeast(1L)
                _state.update {
                    it.copy(
                        phase = RecordPhase.IDLE,
                        elapsedMs = 0L,
                        totalSamples = 0L,
                        activeFilePath = null,
                        lastMessage = "Saved take ($sec s) to Riffs.",
                    )
                }
            } else {
                file.delete()
                _state.update {
                    it.copy(
                        phase = RecordPhase.IDLE,
                        elapsedMs = 0L,
                        totalSamples = 0L,
                        activeFilePath = null,
                    )
                }
            }
            activeFile = null
        }
    }

    /** Finalizes & recovers an interrupted take found in DataStore on launch. */
    fun saveRecoveredTake(path: String, title: String, songId: Long?) {
        scope.launch {
            val file = File(path)
            if (file.exists()) {
                val samples = WavUtils.finalizeHeader(file, sampleRate)
                if (samples > 0L) {
                    val durationMs = WavUtils.durationMs(samples, sampleRate)
                    repository.saveRiff(
                        RiffEntity(
                            title = "$title (Recovered)",
                            filePath = file.absolutePath,
                            songId = songId,
                            durationMs = durationMs,
                            sampleRate = sampleRate,
                            isClip = false,
                            tagsCsv = "recovered,take",
                        ),
                    )
                }
            }
            repository.preferences.clearTakeInProgress()
            _state.update { it.copy(lastMessage = "Recovered interrupted take to Riffs.") }
        }
    }

    fun discardRecoveredTake(path: String) {
        scope.launch {
            File(path).delete()
            repository.preferences.clearTakeInProgress()
        }
    }
}
