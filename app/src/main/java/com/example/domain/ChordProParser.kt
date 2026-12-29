package com.example.domain

import com.example.data.model.ChordRow
import com.example.data.model.ChordSlot
import com.example.data.model.ParsedSongChart
import com.example.data.model.SongSection

object ChordProParser {
    private val directiveRegex = Regex("""^\s*\{([^:}]+)(?::\s*(.*?))?\}\s*$""")
    private val inlineChordRegex = Regex("""\[([^\]]+)]""")
    private val singleChordRegex = Regex(
        """^([A-G][#b]?)(m|min|maj|dim|aug|sus|add|M|Δ)?([0-9#b+\-susaddmajmindimaug()]*)?(?:/([A-G][#b]?))?$""",
    )

    fun isChordToken(token: String): Boolean {
        val cleaned = token.trim().trim('|', '(', ')', '•', ',')
        if (cleaned.isEmpty() || cleaned.length > 14) return false
        if (cleaned.equals("N.C.", ignoreCase = true) || cleaned.equals("NC", ignoreCase = true)) return true
        return singleChordRegex.matches(cleaned)
    }

    fun parse(rawContent: String): ParsedSongChart {
        var title: String? = null
        var artist: String? = null
        var tuning: String? = null
        var capo: Int? = null
        var bpm: Int? = null
        var beatsPerBar: Int? = null
        var key: String? = null

        val sections = mutableListOf<SongSection>()
        var currentSectionName = "MAIN"
        var currentRows = mutableListOf<ChordRow>()
        var currentIsComment = false

        fun flushSection() {
            if (currentRows.isNotEmpty()) {
                sections.add(
                    SongSection(
                        name = currentSectionName.uppercase(),
                        rows = currentRows.toList(),
                        isComment = currentIsComment,
                    ),
                )
                currentRows = mutableListOf()
                currentIsComment = false
            }
        }

        val lines = rawContent.replace("\r\n", "\n").split("\n")
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // 1. ChordPro directive
            val directiveMatch = directiveRegex.matchEntire(trimmed)
            if (directiveMatch != null) {
                val cmd = directiveMatch.groupValues[1].trim().lowercase()
                val arg = directiveMatch.groupValues[2].trim()
                when (cmd) {
                    "title", "t" -> title = arg
                    "artist", "subtitle", "st" -> artist = arg
                    "tuning" -> tuning = arg
                    "capo" -> capo = arg.toIntOrNull()?.coerceIn(0, 12)
                    "tempo", "bpm" -> bpm = arg.filter { it.isDigit() }.toIntOrNull()?.coerceIn(30, 240)
                    "time" -> {
                        beatsPerBar = arg.substringBefore("/").toIntOrNull()?.coerceIn(1, 12)
                    }
                    "key" -> key = arg
                    "start_of_verse", "sov" -> {
                        flushSection()
                        currentSectionName = arg.ifBlank { "VERSE" }
                    }
                    "start_of_chorus", "soc" -> {
                        flushSection()
                        currentSectionName = arg.ifBlank { "CHORUS" }
                    }
                    "start_of_bridge", "sob" -> {
                        flushSection()
                        currentSectionName = arg.ifBlank { "BRIDGE" }
                    }
                    "start_of_tab", "sot" -> {
                        flushSection()
                        currentSectionName = arg.ifBlank { "RIFF / TAB" }
                    }
                    "end_of_verse", "eov",
                    "end_of_chorus", "eoc",
                    "end_of_bridge", "eob",
                    "end_of_tab", "eot",
                    -> flushSection()
                    "comment", "c", "comment_italic", "ci", "comment_box", "cb" -> {
                        flushSection()
                        currentSectionName = arg.ifBlank { "NOTE" }
                        currentIsComment = true
                    }
                }
                i++
                continue
            }

            // 2. Plain text section heading like "Verse:", "[Chorus]", "CHORUS"
            if (isPlainSectionHeading(trimmed)) {
                flushSection()
                currentSectionName = trimmed
                    .removePrefix("[")
                    .removeSuffix("]")
                    .removeSuffix(":")
                    .trim()
                i++
                continue
            }

            // 3. Bar-grid chord row like "| Am | C | G | D |"
            if (trimmed.contains("|")) {
                val chords = trimmed.split("|")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .flatMap { bar -> bar.split(Regex("\\s+")).filter { it.isNotBlank() } }
                if (chords.isNotEmpty() && chords.all { isChordToken(it) || it == "%" || it == "/" }) {
                    currentRows.add(ChordRow(chords.map { ChordSlot(it) }, isChordOnly = true))
                    i++
                    continue
                }
            }

            // 4. Inline ChordPro line with [Chord] markers
            if (inlineChordRegex.containsMatchIn(line)) {
                currentRows.add(parseInlineChordLine(line))
                i++
                continue
            }

            // 5. Plain text chords-only line (optionally followed by lyrics line!)
            val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (tokens.isNotEmpty() && tokens.all { isChordToken(it) }) {
                val nextLine = lines.getOrNull(i + 1)
                val nextTrimmed = nextLine?.trim().orEmpty()
                val nextIsLyrics = nextTrimmed.isNotEmpty() &&
                    !directiveRegex.matches(nextTrimmed) &&
                    !isPlainSectionHeading(nextTrimmed) &&
                    !inlineChordRegex.containsMatchIn(nextTrimmed) &&
                    !nextTrimmed.split(Regex("\\s+")).filter { it.isNotBlank() }.all { isChordToken(it) }

                if (nextIsLyrics && nextLine != null) {
                    currentRows.add(pairChordOverLyricLine(line, nextLine))
                    i += 2
                    continue
                } else {
                    currentRows.add(ChordRow(tokens.map { ChordSlot(it) }, isChordOnly = true))
                    i++
                    continue
                }
            }

            // 6. Plain lyric-only line
            currentRows.add(ChordRow(listOf(ChordSlot(chord = "", lyricSegment = trimmed)), isChordOnly = false))
            i++
        }

        flushSection()

        return ParsedSongChart(
            title = title,
            artist = artist,
            tuning = tuning,
            capo = capo,
            bpm = bpm,
            beatsPerBar = beatsPerBar,
            key = key,
            sections = sections,
        )
    }

    private fun isPlainSectionHeading(trimmed: String): Boolean {
        val cleaned = trimmed.removePrefix("[").removeSuffix("]").removeSuffix(":").trim()
        val keywords = listOf("verse", "chorus", "bridge", "intro", "outro", "pre-chorus", "solo", "refrain", "tag", "interlude", "coda")
        val lower = cleaned.lowercase()
        val matchesKeyword = keywords.any { kw -> lower == kw || lower.startsWith("$kw ") }
        return matchesKeyword && (trimmed.endsWith(":") || trimmed.startsWith("[") && trimmed.endsWith("]") || trimmed == trimmed.uppercase())
    }

    private fun parseInlineChordLine(line: String): ChordRow {
        val matches = inlineChordRegex.findAll(line).toList()
        if (matches.isEmpty()) return ChordRow(listOf(ChordSlot("", line.trim())), isChordOnly = false)

        val slots = mutableListOf<ChordSlot>()
        val leading = line.substring(0, matches.first().range.first).trim()
        if (leading.isNotEmpty()) {
            slots.add(ChordSlot(chord = "", lyricSegment = leading))
        }
        matches.forEachIndexed { idx, match ->
            val chord = match.groupValues[1].trim()
            val segStart = match.range.last + 1
            val segEnd = if (idx + 1 < matches.size) matches[idx + 1].range.first else line.length
            val lyric = line.substring(segStart, segEnd).trim()
            slots.add(ChordSlot(chord = chord, lyricSegment = lyric))
        }
        return ChordRow(slots = slots, isChordOnly = slots.all { it.lyricSegment.isBlank() })
    }

    private fun pairChordOverLyricLine(chordLine: String, lyricLine: String): ChordRow {
        val chordMatches = Regex("""\S+""").findAll(chordLine).toList()
        if (chordMatches.isEmpty()) return ChordRow(listOf(ChordSlot("", lyricLine.trim())), isChordOnly = false)
        val slots = mutableListOf<ChordSlot>()
        chordMatches.forEachIndexed { idx, match ->
            val start = match.range.first.coerceAtMost(lyricLine.length)
            val end = if (idx + 1 < chordMatches.size) {
                chordMatches[idx + 1].range.first.coerceAtMost(lyricLine.length)
            } else {
                lyricLine.length
            }
            val lyricSeg = if (start < end) lyricLine.substring(start, end).trim() else ""
            slots.add(ChordSlot(chord = match.value, lyricSegment = lyricSeg))
        }
        return ChordRow(slots = slots, isChordOnly = slots.all { it.lyricSegment.isBlank() })
    }
}

object ChordTransposer {
    private val sharpScale = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val flatScale = listOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")
    private val rootRegex = Regex("""^([A-G][#b]?)(.*)$""")

    fun transposeChord(chord: String, semitones: Int, preferFlats: Boolean = false): String {
        val trimmed = chord.trim()
        val normSemi = ((semitones % 12) + 12) % 12
        if (normSemi == 0 || trimmed.isEmpty() || trimmed.equals("N.C.", true) || trimmed == "%" || trimmed == "/") {
            return trimmed
        }
        val slashParts = trimmed.split("/")
        return slashParts.joinToString("/") { part ->
            val match = rootRegex.matchEntire(part.trim()) ?: return@joinToString part
            val root = match.groupValues[1]
            val suffix = match.groupValues[2]
            val idx = noteIndex(root) ?: return@joinToString part
            val scale = if (preferFlats || root.contains("b")) flatScale else sharpScale
            scale[(idx + normSemi) % 12] + suffix
        }
    }

    private fun noteIndex(note: String): Int? = when (note) {
        "C" -> 0
        "C#", "Db" -> 1
        "D" -> 2
        "D#", "Eb" -> 3
        "E", "Fb" -> 4
        "F", "E#" -> 5
        "F#", "Gb" -> 6
        "G" -> 7
        "G#", "Ab" -> 8
        "A" -> 9
        "A#", "Bb" -> 10
        "B", "Cb" -> 11
        else -> null
    }
}
