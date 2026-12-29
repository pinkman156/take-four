package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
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
import java.io.File
import java.io.RandomAccessFile

data class RiffPlayerState(
    val playingRiffId: Long? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val loopEnabled: Boolean = false,
    val loopAMs: Long = 0L,
    val loopBMs: Long = 0L,
)

/**
 * Sample-accurate PCM WAV AudioTrack player supporting A/B looping.
 */
class RiffPlayerEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var playJob: Job? = null

    private val _state = MutableStateFlow(RiffPlayerState())
    val state: StateFlow<RiffPlayerState> = _state.asStateFlow()

    fun togglePlay(
        riffId: Long,
        filePath: String,
        sampleRate: Int = WavUtils.DEFAULT_SAMPLE_RATE,
        loopEnabled: Boolean = false,
        loopAMs: Long = 0L,
        loopBMs: Long = 0L,
    ) {
        val current = _state.value
        if (current.playingRiffId == riffId && current.isPlaying) {
            stop()
            return
        }
        start(riffId, filePath, sampleRate, loopEnabled, loopAMs, loopBMs)
    }

    fun updateLoop(enabled: Boolean, aMs: Long, bMs: Long) {
        _state.update {
            it.copy(
                loopEnabled = enabled,
                loopAMs = aMs.coerceAtLeast(0L),
                loopBMs = bMs.coerceAtLeast(aMs),
            )
        }
    }

    fun start(
        riffId: Long,
        filePath: String,
        sampleRate: Int = WavUtils.DEFAULT_SAMPLE_RATE,
        loopEnabled: Boolean = false,
        loopAMs: Long = 0L,
        loopBMs: Long = 0L,
    ) {
        stop()
        val file = File(filePath)
        if (!file.exists()) return
        val totalSamples = WavUtils.readSampleCount(file)
        if (totalSamples <= 0L) return
        val totalDurationMs = WavUtils.durationMs(totalSamples, sampleRate)

        _state.value = RiffPlayerState(
            playingRiffId = riffId,
            isPlaying = true,
            positionMs = if (loopEnabled) loopAMs.coerceIn(0L, totalDurationMs) else 0L,
            durationMs = totalDurationMs,
            loopEnabled = loopEnabled,
            loopAMs = loopAMs.coerceIn(0L, totalDurationMs),
            loopBMs = if (loopBMs > loopAMs) loopBMs.coerceAtMost(totalDurationMs) else totalDurationMs,
        )

        playJob = scope.launch {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            val buffer = ByteArray(4096)
            try {
                track?.play()
                RandomAccessFile(file, "r").use { raf ->
                    var currentSample = if (loopEnabled) {
                        ((loopAMs.coerceIn(0L, totalDurationMs) * sampleRate) / 1000L)
                    } else 0L

                    while (isActive && _state.value.isPlaying) {
                        val s = _state.value
                        val startSample = if (s.loopEnabled) {
                            ((s.loopAMs * sampleRate) / 1000L).coerceIn(0L, totalSamples)
                        } else 0L
                        val endSample = if (s.loopEnabled && s.loopBMs > s.loopAMs + 100L) {
                            ((s.loopBMs * sampleRate) / 1000L).coerceIn(startSample + 1, totalSamples)
                        } else totalSamples

                        if (currentSample >= endSample) {
                            if (s.loopEnabled) {
                                currentSample = startSample
                            } else {
                                break
                            }
                        }

                        val remainingBytes = ((endSample - currentSample) * WavUtils.BYTES_PER_SAMPLE)
                            .coerceAtMost(buffer.size.toLong())
                            .toInt()
                        if (remainingBytes <= 0) break

                        raf.seek(WavUtils.HEADER_SIZE.toLong() + currentSample * WavUtils.BYTES_PER_SAMPLE)
                        val read = raf.read(buffer, 0, remainingBytes)
                        if (read <= 0) break

                        if (track != null && track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                            track.write(buffer, 0, read)
                        } else {
                            kotlinx.coroutines.delay(((read / 2) * 1000L / sampleRate).coerceAtLeast(10L))
                        }

                        currentSample += (read / WavUtils.BYTES_PER_SAMPLE)
                        val posMs = WavUtils.durationMs(currentSample, sampleRate)
                        _state.update { it.copy(positionMs = posMs) }
                    }
                }
            } finally {
                runCatching {
                    track?.pause()
                    track?.flush()
                    track?.release()
                }
                _state.update { it.copy(isPlaying = false, positionMs = 0L) }
            }
        }
    }

    fun stop() {
        _state.update { it.copy(isPlaying = false, positionMs = 0L, playingRiffId = null) }
        playJob?.cancel()
        playJob = null
    }
}
