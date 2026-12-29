package com.example.audio

import kotlin.math.roundToInt

/** Pure tempo and sample-clock calculations (also unit tested). */
object TempoMath {
    const val MIN_BPM = 30
    const val MAX_BPM = 240
    const val DEFAULT_SAMPLE_RATE = 44100
    const val TAP_RESET_MS = 2500L

    fun clampBpm(bpm: Int): Int = bpm.coerceIn(MIN_BPM, MAX_BPM)

    fun samplesPerBeat(bpm: Int, sampleRate: Int = DEFAULT_SAMPLE_RATE): Int {
        val clamped = clampBpm(bpm)
        return ((sampleRate.toDouble() * 60.0) / clamped.toDouble()).roundToInt().coerceAtLeast(1)
    }

    fun msPerBeat(bpm: Int): Double = 60_000.0 / clampBpm(bpm).toDouble()

    /**
     * Given chronological tap timestamps (ms), computes the average BPM.
     * Ignores gaps longer than [TAP_RESET_MS] by starting fresh from the latest cluster.
     */
    fun computeTapTempoBpm(tapsMs: List<Long>): Pair<Int?, List<Long>> {
        if (tapsMs.isEmpty()) return null to emptyList()
        if (tapsMs.size == 1) return null to tapsMs

        val last = tapsMs.last()
        val prev = tapsMs[tapsMs.size - 2]
        if (last - prev > TAP_RESET_MS) {
            return null to listOf(last)
        }

        val recent = tapsMs.takeLast(6)
        val intervals = recent.zipWithNext { a, b -> b - a }.filter { it in 200L..2200L }
        if (intervals.isEmpty()) return null to recent
        val avgMs = intervals.average()
        val bpm = clampBpm((60_000.0 / avgMs).roundToInt())
        return bpm to recent
    }
}
