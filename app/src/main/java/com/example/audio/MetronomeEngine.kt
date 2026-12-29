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
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

data class MetronomeState(
    val isPlaying: Boolean = false,
    val bpm: Int = 92,
    val beatsPerBar: Int = 4,
    val currentBeat: Int = 0, // 1-based when playing, 0 when stopped
    val accentFirstBeat: Boolean = true,
    val isMuted: Boolean = false,
)

/**
 * Sample-clock audio metronome using AudioTrack PCM streaming.
 * Zero Handler/delay UI timers for sound timing — beat intervals are exact sample counts.
 */
class MetronomeEngine {
    private val sampleRate = TempoMath.DEFAULT_SAMPLE_RATE
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playJob: Job? = null
    private var tapTimestamps = mutableListOf<Long>()

    private val _state = MutableStateFlow(MetronomeState())
    val state: StateFlow<MetronomeState> = _state.asStateFlow()

    // Pre-synthesized crisp woodblock/click transients
    private val accentClickPcm: ShortArray = synthesizeClick(freqHz = 1760.0, durationMs = 28, gain = 0.85)
    private val normalClickPcm: ShortArray = synthesizeClick(freqHz = 1120.0, durationMs = 22, gain = 0.62)

    private fun synthesizeClick(freqHz: Double, durationMs: Int, gain: Double): ShortArray {
        val len = (sampleRate * durationMs) / 1000
        return ShortArray(len) { i ->
            val t = i.toDouble() / sampleRate.toDouble()
            val env = exp(-t * 140.0)
            val tone = sin(2.0 * PI * freqHz * t) + 0.35 * sin(2.0 * PI * (freqHz * 1.98) * t)
            (tone * env * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    fun setBpm(bpm: Int) {
        _state.update { it.copy(bpm = TempoMath.clampBpm(bpm)) }
    }

    fun nudgeBpm(delta: Int) {
        _state.update { it.copy(bpm = TempoMath.clampBpm(it.bpm + delta)) }
    }

    fun setBeatsPerBar(beats: Int) {
        _state.update { it.copy(beatsPerBar = beats.coerceIn(1, 12)) }
    }

    fun toggleAccent() {
        _state.update { it.copy(accentFirstBeat = !it.accentFirstBeat) }
    }

    fun toggleMute() {
        _state.update { it.copy(isMuted = !it.isMuted) }
    }

    fun tapTempo(nowMs: Long = System.currentTimeMillis()) {
        tapTimestamps.add(nowMs)
        val (bpm, kept) = TempoMath.computeTapTempoBpm(tapTimestamps)
        tapTimestamps = kept.toMutableList()
        if (bpm != null) {
            setBpm(bpm)
        }
    }

    fun start(bpmOverride: Int? = null, beatsPerBarOverride: Int? = null) {
        if (bpmOverride != null) setBpm(bpmOverride)
        if (beatsPerBarOverride != null) setBeatsPerBar(beatsPerBarOverride)
        if (_state.value.isPlaying) return

        _state.update { it.copy(isPlaying = true, currentBeat = 1) }

        playJob = scope.launch {
            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBufBytes * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            try {
                track?.play()
                var beatIndex = 0 // 0-based
                val chunkSamples = 512
                val outBuf = ShortArray(chunkSamples)
                var sampleInBeat = 0

                while (isActive && _state.value.isPlaying) {
                    val snapshot = _state.value
                    val samplesPerBeat = TempoMath.samplesPerBeat(snapshot.bpm, sampleRate)
                    val isAccented = snapshot.accentFirstBeat && (beatIndex == 0)
                    val clickWave = if (isAccented) accentClickPcm else normalClickPcm

                    var written = 0
                    while (written < chunkSamples && isActive && _state.value.isPlaying) {
                        val remainingInBeat = samplesPerBeat - sampleInBeat
                        val step = minOf(chunkSamples - written, remainingInBeat.coerceAtLeast(1))

                        if (sampleInBeat == 0) {
                            val displayBeat = beatIndex + 1
                            _state.update { it.copy(currentBeat = displayBeat) }
                        }

                        for (i in 0 until step) {
                            val pos = sampleInBeat + i
                            outBuf[written + i] = if (!snapshot.isMuted && pos < clickWave.size) {
                                clickWave[pos]
                            } else {
                                0
                            }
                        }

                        written += step
                        sampleInBeat += step

                        if (sampleInBeat >= samplesPerBeat) {
                            sampleInBeat = 0
                            beatIndex = (beatIndex + 1) % snapshot.beatsPerBar.coerceAtLeast(1)
                        }
                    }

                    if (written > 0 && track != null && track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        track.write(outBuf, 0, written)
                    } else {
                        // Headless/preview fallback pacing when AudioTrack unavailable
                        val sleepMs = (chunkSamples * 1000L) / sampleRate
                        kotlinx.coroutines.delay(sleepMs.coerceAtLeast(4L))
                    }
                }
            } finally {
                runCatching {
                    track?.pause()
                    track?.flush()
                    track?.release()
                }
                _state.update { it.copy(isPlaying = false, currentBeat = 0) }
            }
        }
    }

    fun stop() {
        _state.update { it.copy(isPlaying = false, currentBeat = 0) }
        playJob?.cancel()
        playJob = null
    }

    fun togglePlay() {
        if (_state.value.isPlaying) stop() else start()
    }
}
