package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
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

data class TunerState(
    val isListening: Boolean = false,
    val tuning: GuitarTuning = GuitarTuning.STANDARD,
    val lockedString: GuitarStringTarget? = null,
    val reading: PitchResult? = null,
    val errorMessage: String? = null,
)

/**
 * Real PCM AudioRecord tuner feeding YinPitchDetector.
 * Never fabricates or fakes microphone readings.
 */
class TunerEngine(private val audioCoordinator: AudioCoordinator) {
    private val sampleRate = 44100
    private val windowSize = 4096 // ~93ms window for crisp low-E (82 Hz) & Drop-D (73 Hz) accuracy
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null

    private val _state = MutableStateFlow(TunerState())
    val state: StateFlow<TunerState> = _state.asStateFlow()

    fun setTuning(tuning: GuitarTuning) {
        _state.update { state ->
            val updatedLock = state.lockedString?.let { old ->
                tuning.strings.firstOrNull { it.index == old.index }
            }
            state.copy(tuning = tuning, lockedString = updatedLock)
        }
    }

    fun toggleLockString(target: GuitarStringTarget) {
        _state.update { state ->
            val newLock = if (state.lockedString?.index == target.index) null else target
            state.copy(lockedString = newLock)
        }
    }

    fun clearLock() {
        _state.update { it.copy(lockedString = null) }
    }

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (_state.value.isListening) return true
        if (!audioCoordinator.acquireMic(MicOwner.TUNER)) {
            _state.update { it.copy(errorMessage = "Microphone is currently in use by Recorder.") }
            return false
        }

        _state.update { it.copy(isListening = true, errorMessage = null) }
        captureJob = scope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(windowSize * 2)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2,
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                audioCoordinator.releaseMic(MicOwner.TUNER)
                _state.update {
                    it.copy(
                        isListening = false,
                        reading = null,
                        errorMessage = "Microphone input unavailable on this device.",
                    )
                }
                return@launch
            }

            val pcm = ShortArray(windowSize)
            try {
                recorder.startRecording()
                var smoothFreq = 0.0
                while (isActive && _state.value.isListening) {
                    var readTotal = 0
                    while (readTotal < windowSize && isActive && _state.value.isListening) {
                        val n = recorder.read(pcm, readTotal, windowSize - readTotal)
                        if (n <= 0) break
                        readTotal += n
                    }
                    if (readTotal >= windowSize / 2) {
                        val snapshot = _state.value
                        val detected = YinPitchDetector.detect(
                            samples = if (readTotal == windowSize) pcm else pcm.copyOf(readTotal),
                            sampleRate = sampleRate,
                            tuning = snapshot.tuning,
                            lockedString = snapshot.lockedString,
                        )
                        if (detected != null) {
                            smoothFreq = if (smoothFreq <= 0.0) {
                                detected.frequencyHz
                            } else {
                                smoothFreq * 0.45 + detected.frequencyHz * 0.55
                            }
                            val target = snapshot.lockedString ?: snapshot.tuning.nearestString(smoothFreq)
                            val cents = centsBetween(smoothFreq, target.frequencyHz).coerceIn(-500.0, 500.0)
                            _state.update {
                                it.copy(
                                    reading = detected.copy(
                                        frequencyHz = smoothFreq,
                                        centsOff = cents,
                                        targetString = target,
                                    ),
                                )
                            }
                        } else {
                            smoothFreq = 0.0
                            _state.update { it.copy(reading = null) }
                        }
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(errorMessage = "Audio capture stopped: ${e.message ?: "error"}")
                }
            } finally {
                runCatching {
                    recorder.stop()
                    recorder.release()
                }
                audioCoordinator.releaseMic(MicOwner.TUNER)
                _state.update { it.copy(isListening = false, reading = null) }
            }
        }
        return true
    }

    fun stop() {
        _state.update { it.copy(isListening = false, reading = null) }
        captureJob?.cancel()
        captureJob = null
        audioCoordinator.releaseMic(MicOwner.TUNER)
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }
}
