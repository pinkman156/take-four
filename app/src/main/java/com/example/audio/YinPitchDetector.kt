package com.example.audio

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class GuitarStringTarget(
    val index: Int, // 6 (lowest) .. 1 (highest)
    val label: String,
    val frequencyHz: Double,
)

enum class GuitarTuning(
    val displayName: String,
    val strings: List<GuitarStringTarget>,
) {
    STANDARD(
        displayName = "Standard",
        strings = listOf(
            GuitarStringTarget(6, "E2", 82.41),
            GuitarStringTarget(5, "A2", 110.00),
            GuitarStringTarget(4, "D3", 146.83),
            GuitarStringTarget(3, "G3", 196.00),
            GuitarStringTarget(2, "B3", 246.94),
            GuitarStringTarget(1, "E4", 329.63),
        ),
    ),
    DROP_D(
        displayName = "Drop D",
        strings = listOf(
            GuitarStringTarget(6, "D2", 73.42),
            GuitarStringTarget(5, "A2", 110.00),
            GuitarStringTarget(4, "D3", 146.83),
            GuitarStringTarget(3, "G3", 196.00),
            GuitarStringTarget(2, "B3", 246.94),
            GuitarStringTarget(1, "E4", 329.63),
        ),
    );

    fun nearestString(frequencyHz: Double): GuitarStringTarget {
        return strings.minByOrNull { abs(centsBetween(frequencyHz, it.frequencyHz)) } ?: strings.first()
    }
}

data class PitchResult(
    val frequencyHz: Double,
    val confidence: Float, // 0f..1f
    val rms: Float,
    val noteName: String,
    val octave: Int,
    val centsOff: Double,
    val targetString: GuitarStringTarget,
) {
    val isInTune: Boolean get() = abs(centsOff) <= 5.0
}

fun centsBetween(freqHz: Double, referenceHz: Double): Double {
    if (freqHz <= 0.0 || referenceHz <= 0.0) return 0.0
    return 1200.0 * (ln(freqHz / referenceHz) / ln(2.0))
}

/**
 * Pure Kotlin YIN pitch detector (de Cheveigne & Kawahara, 2002) with
 * cumulative mean normalized difference, threshold selection, and parabolic interpolation.
 */
object YinPitchDetector {
    private val noteNames = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    fun detect(
        samples: ShortArray,
        sampleRate: Int = 44100,
        tuning: GuitarTuning = GuitarTuning.STANDARD,
        lockedString: GuitarStringTarget? = null,
        threshold: Float = 0.15f,
        minRms: Float = 0.008f,
        minFreqHz: Double = 60.0,
        maxFreqHz: Double = 1000.0,
    ): PitchResult? {
        val size = samples.size
        if (size < 512) return null

        // Convert to normalized floats & check RMS energy gate
        val floatBuf = FloatArray(size)
        var energy = 0.0
        for (i in 0 until size) {
            val v = samples[i] / 32768f
            floatBuf[i] = v
            energy += v * v
        }
        val rms = sqrt(energy / size).toFloat()
        if (rms < minRms) return null

        val maxTau = (sampleRate / minFreqHz).toInt().coerceAtMost(size / 2 - 2)
        val minTau = (sampleRate / maxFreqHz).toInt().coerceAtLeast(2)
        if (minTau >= maxTau) return null

        val diff = FloatArray(maxTau + 2)
        val cmnd = FloatArray(maxTau + 2)

        // Step 1: Difference function
        val windowLen = size - maxTau - 2
        for (tau in 1..maxTau + 1) {
            var sum = 0f
            for (j in 0 until windowLen) {
                val delta = floatBuf[j] - floatBuf[j + tau]
                sum += delta * delta
            }
            diff[tau] = sum
        }

        // Step 2: Cumulative mean normalized difference
        cmnd[0] = 1f
        var runningSum = 0f
        for (tau in 1..maxTau + 1) {
            runningSum += diff[tau]
            cmnd[tau] = if (runningSum > 0f) diff[tau] * tau / runningSum else 1f
        }

        // Step 3: Absolute threshold dip search
        var tauEstimate = -1
        for (tau in minTau..maxTau) {
            if (cmnd[tau] < threshold) {
                var t = tau
                while (t + 1 <= maxTau && cmnd[t + 1] < cmnd[t]) {
                    t++
                }
                tauEstimate = t
                break
            }
        }

        // Fallback: global minimum if no dip below threshold, with reduced confidence
        if (tauEstimate == -1) {
            var minVal = Float.MAX_VALUE
            var minIdx = -1
            for (tau in minTau..maxTau) {
                if (cmnd[tau] < minVal) {
                    minVal = cmnd[tau]
                    minIdx = tau
                }
            }
            if (minIdx == -1 || minVal > 0.35f) return null
            tauEstimate = minIdx
        }

        // Step 4: Parabolic interpolation around tauEstimate
        val x0 = if (tauEstimate > 1) cmnd[tauEstimate - 1] else cmnd[tauEstimate]
        val x1 = cmnd[tauEstimate]
        val x2 = if (tauEstimate + 1 <= maxTau + 1) cmnd[tauEstimate + 1] else cmnd[tauEstimate]
        val denom = (2f * (2f * x1 - x2 - x0))
        val betterTau = if (abs(denom) > 1e-6f) {
            tauEstimate + (x2 - x0) / denom
        } else {
            tauEstimate.toFloat()
        }
        if (betterTau <= 0f) return null

        val freqHz = sampleRate.toDouble() / betterTau.toDouble()
        if (freqHz < minFreqHz || freqHz > maxFreqHz) return null

        val confidence = (1f - cmnd[tauEstimate]).coerceIn(0f, 1f)
        if (confidence < 0.65f) return null

        // Map to chromatic note name + octave relative to A4 = 440 Hz
        val midiFloat = 69.0 + 12.0 * (ln(freqHz / 440.0) / ln(2.0))
        val midiRounded = midiFloat.roundToInt()
        val noteIdx = ((midiRounded % 12) + 12) % 12
        val octave = (midiRounded / 12) - 1
        val noteName = noteNames[noteIdx]

        val target = lockedString ?: tuning.nearestString(freqHz)
        val centsOff = centsBetween(freqHz, target.frequencyHz).coerceIn(-500.0, 500.0)

        return PitchResult(
            frequencyHz = freqHz,
            confidence = confidence,
            rms = rms,
            noteName = noteName,
            octave = octave,
            centsOff = centsOff,
            targetString = target,
        )
    }
}
