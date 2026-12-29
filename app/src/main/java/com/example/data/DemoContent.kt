package com.example.data

import com.example.data.model.SongEntity

/**
 * Optional demo fixture matching the printed setlist reference in the brief.
 * All demo songs are flagged with isDemo = true so users can clear or reload them cleanly.
 */
object DemoContent {
    const val SETLIST_NAME = "Tonight"

    fun demoSongs(): List<SongEntity> = listOf(
        SongEntity(
            title = "Low Sun",
            artist = "Demo Set",
            tuning = "Standard",
            capo = 2,
            bpm = 76,
            beatsPerBar = 4,
            originalKey = "Am",
            isFavourite = true,
            isDemo = true,
            rawContent = """
                {title: Low Sun}
                {artist: Demo Set}
                {capo: 2}
                {tempo: 76}
                {time: 4/4}

                {start_of_verse: Verse}
                | Am | C | G | D |
                | Am | C | G | D |
                {end_of_verse}

                {start_of_chorus: Chorus}
                | F | C | G | Am |
                | F | C | G | G |
                {end_of_chorus}

                {start_of_verse: Verse 2}
                [Am]Amber glow along the [C]window sill
                [G]Quiet traffic rolling [D]down the hill
                [Am]Tape keeps turning on the [C]second floor
                [G]Hold the last note till we [D]hear the door
                {end_of_verse}

                {start_of_chorus: Chorus}
                [F]Wait for the low sun [C]drop behind the wire
                [G]Pull the amp up just a [Am]little higher
                [F]Every song starts [C]out a little loose
                [G]Let it ring out in the [G]evening room
                {end_of_chorus}
            """.trimIndent(),
        ),
        SongEntity(
            title = "Pale Blue",
            artist = "Demo Set",
            tuning = "Standard",
            capo = 0,
            bpm = 82,
            beatsPerBar = 4,
            originalKey = "G",
            isDemo = true,
            rawContent = """
                {title: Pale Blue}
                {artist: Demo Set}
                {tempo: 82}
                {time: 4/4}

                {start_of_verse: Verse}
                [G]Static on the dial at [Em]half past ten
                [C]Draw the curtains back and [D]start again
                [G]Fingers resting on the [Em]worn-out fret
                [C]Nothing written down on [D]paper yet
                {end_of_verse}

                {start_of_chorus: Chorus}
                [C]Pale blue sky in the [G]morning rain
                [D]Call my name across the [Em]empty lane
                [C]Same four chords on a [G]rusted string
                [D]Turn it down and hear the [G]room still ring
                {end_of_chorus}
            """.trimIndent(),
        ),
        SongEntity(
            title = "Velvet",
            artist = "Demo Set",
            tuning = "Standard",
            capo = 4,
            bpm = 95,
            beatsPerBar = 4,
            originalKey = "Em",
            isDemo = true,
            rawContent = """
                {title: Velvet}
                {artist: Demo Set}
                {capo: 4}
                {tempo: 95}
                {time: 4/4}

                {start_of_verse: Verse}
                | Em | D | C | B7 |
                | Em | D | C | B7 |
                {end_of_verse}

                {start_of_chorus: Chorus}
                [C]Velvet curtain on a [G]wooden stage
                [D]Tape the corners of the [Em]yellow page
                [C]Count it softly on the [G]edge of four
                [D]Leave the pedal ringing [B7]on the floor
                {end_of_chorus}
            """.trimIndent(),
        ),
        SongEntity(
            title = "Overpass",
            artist = "Demo Set",
            tuning = "Drop D",
            capo = 0,
            bpm = 108,
            beatsPerBar = 4,
            originalKey = "D",
            isDemo = true,
            rawContent = """
                {title: Overpass}
                {artist: Demo Set}
                {tuning: Drop D}
                {tempo: 108}
                {time: 4/4}

                {start_of_verse: Verse}
                | D5 | F5 | G5 | D5 |
                | D5 | F5 | C5 | G5 |
                {end_of_verse}

                {start_of_chorus: Chorus}
                [Bb5]Sodium lights under the [C5]concrete arch
                [D5]Kick the snare and let the [D5]engines march
                [Bb5]Headlights drifting in a [C5]double line
                [G5]Keep the chorus right on [A5]borrowed time
                {end_of_chorus}
            """.trimIndent(),
        ),
        SongEntity(
            title = "Half Light",
            artist = "Demo Set",
            tuning = "Standard",
            capo = 1,
            bpm = 72,
            beatsPerBar = 3,
            originalKey = "F",
            isFavourite = true,
            isDemo = true,
            rawContent = """
                {title: Half Light}
                {artist: Demo Set}
                {capo: 1}
                {tempo: 72}
                {time: 3/4}

                {start_of_verse: Verse}
                [F]Paper lantern on the [Dm]kitchen wall
                [Bb]Shadows lengthening down [C]the hall
                {end_of_verse}

                {start_of_chorus: Chorus}
                [Bb]Half light fading on the [F]coffee cup
                [C]Every whisper when the [Dm]wind comes up
                [Bb]Slow three-quarter till the [C]bells are done
                [F]Stay right here until the [F]night is won
                {end_of_chorus}
            """.trimIndent(),
        ),
        SongEntity(
            title = "Window Seat",
            artist = "Demo Set",
            tuning = "Standard",
            capo = 0,
            bpm = 88,
            beatsPerBar = 4,
            originalKey = "C",
            isDemo = true,
            rawContent = """
                {title: Window Seat}
                {artist: Demo Set}
                {tempo: 88}
                {time: 4/4}

                {start_of_verse: Verse}
                | C | Am | F | G |
                | C | Am | Dm | G |
                {end_of_verse}

                {start_of_chorus: Chorus}
                [F]Cloud line breaking past the [G]silver wing
                [Em]Humming softly while the [Am]turbines sing
                [F]Keep the notebook open [G]on my knee
                [C]Save the last verse for the [C]quiet sea
                {end_of_chorus}
            """.trimIndent(),
        ),
    )
}
