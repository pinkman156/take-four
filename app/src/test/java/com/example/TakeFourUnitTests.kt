package com.example

import com.example.audio.GuitarTuning
import com.example.audio.TempoMath
import com.example.audio.WavUtils
import com.example.audio.YinPitchDetector
import com.example.audio.centsBetween
import com.example.domain.ChordProParser
import com.example.domain.ChordTransposer
import com.example.ui.theme.TakeFourEdition
import com.example.ui.theme.contrastRatio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class TakeFourUnitTests {

    private fun generateSinePcm(freqHz: Double, sampleRate: Int = 44100, length: Int = 4096): ShortArray {
        return ShortArray(length) { i ->
            val t = i.toDouble() / sampleRate.toDouble()
            (sin(2.0 * PI * freqHz * t) * 18000.0).toInt().toShort()
        }
    }

    @Test
    fun `yin detects standard and drop D guitar strings accurately`() {
        val sampleRate = 44100
        for (string in GuitarTuning.STANDARD.strings) {
            val pcm = generateSinePcm(string.frequencyHz, sampleRate)
            val result = YinPitchDetector.detect(pcm, sampleRate, GuitarTuning.STANDARD)
            assertNotNull("Expected detection for ${string.label}", result)
            assertEquals(string.label, result!!.targetString.label)
            assertTrue(
                "Expected <= 5 cents error for ${string.label}, got ${result.centsOff}",
                abs(result.centsOff) <= 5.0,
            )
            assertTrue("Expected high confidence for pure sine", result.confidence > 0.9f)
        }

        // Drop D low string (D2 = 73.42 Hz)
        val dropDPcm = generateSinePcm(73.42, sampleRate, length = 4096)
        val dropD = YinPitchDetector.detect(dropDPcm, sampleRate, GuitarTuning.DROP_D)
        assertNotNull(dropD)
        assertEquals("D2", dropD!!.targetString.label)
        assertTrue(abs(dropD.centsOff) <= 5.0)
    }

    @Test
    fun `yin detects sharp offset and rejects silence`() {
        val sharpA = generateSinePcm(112.0) // slightly sharp of A2 (110 Hz)
        val detected = YinPitchDetector.detect(sharpA)
        assertNotNull(detected)
        assertTrue("Expected sharp cents > 20", detected!!.centsOff > 20.0)

        val silence = ShortArray(4096) { 0 }
        assertNull("Silence must return null", YinPitchDetector.detect(silence))

        assertEquals(0.0, centsBetween(110.0, 110.0), 0.01)
    }

    @Test
    fun `tempo math computes sample counts and clamps 30 to 240 BPM`() {
        assertEquals(30, TempoMath.clampBpm(5))
        assertEquals(240, TempoMath.clampBpm(400))
        assertEquals(44100, TempoMath.samplesPerBeat(60, 44100))
        assertEquals(22050, TempoMath.samplesPerBeat(120, 44100))
        assertEquals(88200, TempoMath.samplesPerBeat(30, 44100))
        assertEquals(11025, TempoMath.samplesPerBeat(240, 44100))

        // Tap tempo: 500ms apart = 120 BPM
        val (bpm, _) = TempoMath.computeTapTempoBpm(listOf(0L, 500L, 1000L, 1500L))
        assertEquals(120, bpm)

        // Stale gap resets tap cluster
        val (resetBpm, kept) = TempoMath.computeTapTempoBpm(listOf(0L, 500L, 5000L))
        assertNull(resetBpm)
        assertEquals(listOf(5000L), kept)
    }

    @Test
    fun `wav bookmark bounds clip cleanly at take start`() {
        val sr = 44100
        // At 5 seconds -> clipped to [0, 5s]
        val shortTake = WavUtils.computeBookmarkBounds(currentSample = 5L * sr, sampleRate = sr, lookbackSeconds = 20)
        assertEquals(0L, shortTake.startSample)
        assertEquals(5L * sr, shortTake.endSample)

        // At 35 seconds -> [15s, 35s]
        val longTake = WavUtils.computeBookmarkBounds(currentSample = 35L * sr, sampleRate = sr, lookbackSeconds = 20)
        assertEquals(15L * sr, longTake.startSample)
        assertEquals(35L * sr, longTake.endSample)

        // Trim bounds clamped inside total
        val trim = WavUtils.computeTrimBounds(startMs = 2000L, endMs = 50000L, totalSamples = 10L * sr, sampleRate = sr)
        assertEquals(2L * sr, trim.startSample)
        assertEquals(10L * sr, trim.endSample)

        // RIFF header size is always 44 bytes with RIFF/WAVE tags
        val header = WavUtils.buildWavHeader(pcmDataBytes = 88200L, sampleRate = sr)
        assertEquals(44, header.size)
        assertEquals("RIFF", String(header.copyOfRange(0, 4), Charsets.US_ASCII))
        assertEquals("WAVE", String(header.copyOfRange(8, 12), Charsets.US_ASCII))
        assertEquals("data", String(header.copyOfRange(36, 40), Charsets.US_ASCII))
    }

    @Test
    fun `chordpro parser and slash transposer work cleanly`() {
        val raw = """
            {title: Low Sun}
            {artist: Test Band}
            {capo: 2}
            {tempo: 76}
            {time: 4/4}
            {start_of_verse: Verse}
            | Am | C | G | D |
            [Am]Amber glow along the [C]window sill
            {end_of_verse}
        """.trimIndent()

        val parsed = ChordProParser.parse(raw)
        assertEquals("Low Sun", parsed.title)
        assertEquals("Test Band", parsed.artist)
        assertEquals(2, parsed.capo)
        assertEquals(76, parsed.bpm)
        assertEquals(4, parsed.beatsPerBar)
        assertEquals(1, parsed.sections.size)
        assertEquals(2, parsed.sections.first().rows.size)

        // Transposition preserving modifiers and slash bass
        assertEquals("Bm", ChordTransposer.transposeChord("Am", 2))
        assertEquals("A/C#", ChordTransposer.transposeChord("G/B", 2))
        assertEquals("Gmaj7", ChordTransposer.transposeChord("Fmaj7", 2))
        assertEquals("G", ChordTransposer.transposeChord("G", 0))
    }

    @Test
    fun `all five editions satisfy accessible WCAG AA contrast on accent bars`() {
        TakeFourEdition.entries.forEach { edition ->
            val onAccentRatio = contrastRatio(edition.onAccent, edition.accent)
            assertTrue(
                "${edition.displayName} onAccent contrast too low: $onAccentRatio",
                onAccentRatio >= 4.5,
            )
            val textLinkRatio = contrastRatio(edition.accentText, edition.paper)
            assertTrue(
                "${edition.displayName} accentText contrast too low: $textLinkRatio",
                textLinkRatio >= 4.5,
            )
            val bodyRatio = contrastRatio(edition.ink, edition.paper)
            assertTrue(
                "${edition.displayName} body ink contrast too low: $bodyRatio",
                bodyRatio >= 7.0,
            )
        }
    }
}
