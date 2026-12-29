package com.example.audio

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min

data class SampleBounds(
    val startSample: Long,
    val endSample: Long,
) {
    val sampleCount: Long get() = max(0L, endSample - startSample)
}

object WavUtils {
    const val HEADER_SIZE = 44
    const val DEFAULT_SAMPLE_RATE = 44100
    const val BYTES_PER_SAMPLE = 2 // 16-bit mono PCM
    const val BOOKMARK_LOOKBACK_SECONDS = 20

    /**
     * Computes exact sample bounds for a "mark riff" lookback bookmark,
     * cleanly clipping at sample 0 if the take is shorter than [lookbackSeconds].
     */
    fun computeBookmarkBounds(
        currentSample: Long,
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
        lookbackSeconds: Int = BOOKMARK_LOOKBACK_SECONDS,
    ): SampleBounds {
        val safeEnd = max(0L, currentSample)
        val lookbackSamples = lookbackSeconds.toLong() * sampleRate.toLong()
        val start = max(0L, safeEnd - lookbackSamples)
        return SampleBounds(startSample = start, endSample = safeEnd)
    }

    /**
     * Computes validated, clamped trim bounds within [0, totalSamples].
     */
    fun computeTrimBounds(
        startMs: Long,
        endMs: Long,
        totalSamples: Long,
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
    ): SampleBounds {
        val safeTotal = max(0L, totalSamples)
        val rawStart = (startMs.coerceAtLeast(0L) * sampleRate.toLong()) / 1000L
        val rawEnd = (endMs.coerceAtLeast(0L) * sampleRate.toLong()) / 1000L
        val start = min(rawStart, safeTotal)
        val end = min(max(rawEnd, start), safeTotal)
        return SampleBounds(startSample = start, endSample = end)
    }

    fun buildWavHeader(
        pcmDataBytes: Long,
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
        channels: Int = 1,
        bitsPerSample: Int = 16,
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val totalDataLen = pcmDataBytes + 36L
        val buffer = ByteBuffer.allocate(HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(totalDataLen.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16) // PCM chunk size
        buffer.putShort(1.toShort()) // PCM format
        buffer.putShort(channels.toShort())
        buffer.putInt(sampleRate)
        buffer.putInt(byteRate)
        buffer.putShort(blockAlign.toShort())
        buffer.putShort(bitsPerSample.toShort())
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(pcmDataBytes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        return buffer.array()
    }

    /** Writes a placeholder 44-byte header at offset 0 of a new recording file. */
    fun writePlaceholderHeader(file: File, sampleRate: Int = DEFAULT_SAMPLE_RATE) {
        file.parentFile?.mkdirs()
        RandomAccessFile(file, "rw").use { raf ->
            raf.setLength(0L)
            raf.write(buildWavHeader(0L, sampleRate = sampleRate))
        }
    }

    /** Repairs/finalizes RIFF & data chunk sizes using the actual file length on disk. */
    fun finalizeHeader(file: File, sampleRate: Int = DEFAULT_SAMPLE_RATE): Long {
        if (!file.exists()) return 0L
        val length = file.length()
        if (length < HEADER_SIZE) return 0L
        val pcmBytes = max(0L, length - HEADER_SIZE)
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0L)
            raf.write(buildWavHeader(pcmBytes, sampleRate = sampleRate))
        }
        return pcmBytes / BYTES_PER_SAMPLE
    }

    fun readSampleCount(file: File): Long {
        if (!file.exists() || file.length() <= HEADER_SIZE) return 0L
        return (file.length() - HEADER_SIZE) / BYTES_PER_SAMPLE
    }

    fun durationMs(sampleCount: Long, sampleRate: Int = DEFAULT_SAMPLE_RATE): Long {
        if (sampleRate <= 0 || sampleCount <= 0L) return 0L
        return (sampleCount * 1000L) / sampleRate.toLong()
    }

    /**
     * Copies a bounded sample range from [source] WAV into a new valid WAV file [destination].
     */
    fun sliceWav(
        source: File,
        destination: File,
        bounds: SampleBounds,
        sampleRate: Int = DEFAULT_SAMPLE_RATE,
    ): Long {
        if (!source.exists() || bounds.sampleCount <= 0L) return 0L
        destination.parentFile?.mkdirs()
        val availableSamples = readSampleCount(source)
        val clampedStart = bounds.startSample.coerceIn(0L, availableSamples)
        val clampedEnd = bounds.endSample.coerceIn(clampedStart, availableSamples)
        val byteOffset = HEADER_SIZE.toLong() + clampedStart * BYTES_PER_SAMPLE
        var bytesRemaining = (clampedEnd - clampedStart) * BYTES_PER_SAMPLE
        val buffer = ByteArray(16 * 1024)

        RandomAccessFile(source, "r").use { input ->
            RandomAccessFile(destination, "rw").use { output ->
                output.setLength(0L)
                output.write(buildWavHeader(bytesRemaining, sampleRate = sampleRate))
                input.seek(byteOffset)
                while (bytesRemaining > 0L) {
                    val toRead = min(buffer.size.toLong(), bytesRemaining).toInt()
                    val read = input.read(buffer, 0, toRead)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    bytesRemaining -= read
                }
            }
        }
        return finalizeHeader(destination, sampleRate = sampleRate)
    }

    /** Reads compact waveform peak amplitudes [0f..1f] across a WAV file for visualization. */
    fun extractWaveformPeaks(file: File, barCount: Int = 64): List<Float> {
        if (!file.exists() || barCount <= 0) return emptyList()
        val totalSamples = readSampleCount(file)
        if (totalSamples <= 0L) return emptyList()
        val samplesPerBar = max(1L, totalSamples / barCount)
        val peaks = MutableList(barCount) { 0f }
        val stepReadBytes = 2048
        val chunk = ByteArray(stepReadBytes)

        RandomAccessFile(file, "r").use { raf ->
            raf.seek(HEADER_SIZE.toLong())
            for (bar in 0 until barCount) {
                val startSample = bar * samplesPerBar
                val barByteOffset = HEADER_SIZE.toLong() + startSample * BYTES_PER_SAMPLE
                if (barByteOffset >= file.length()) break
                raf.seek(barByteOffset)
                val read = raf.read(chunk, 0, min(chunk.size.toLong(), (file.length() - barByteOffset)).toInt())
                var maxAmp = 0
                var i = 0
                while (i + 1 < read) {
                    val low = chunk[i].toInt() and 0xFF
                    val high = chunk[i + 1].toInt()
                    val sample = (high shl 8) or low
                    val absVal = kotlin.math.abs(sample)
                    if (absVal > maxAmp) maxAmp = absVal
                    i += 2
                }
                peaks[bar] = (maxAmp / 32768f).coerceIn(0.04f, 1f)
            }
        }
        return peaks
    }
}
