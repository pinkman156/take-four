package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val artist: String = "",
    val tuning: String = "Standard",
    val capo: Int = 0,
    val bpm: Int? = null, // null = untimed song (manual scroll)
    val beatsPerBar: Int = 4,
    val originalKey: String = "",
    val rawContent: String = "", // Original ChordPro or plain text preserved verbatim
    val isFavourite: Boolean = false,
    val isDemo: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "setlists")
data class SetlistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isDemo: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "setlist_entries",
    foreignKeys = [
        ForeignKey(
            entity = SetlistEntity::class,
            parentColumns = ["id"],
            childColumns = ["setlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("setlistId"), Index("songId")],
)
data class SetlistEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val setlistId: Long,
    val songId: Long,
    val position: Int,
)

@Entity(tableName = "riffs")
data class RiffEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val filePath: String, // Absolute path inside app filesDir/audio/
    val sourceFilePath: String? = null, // Original take path if derived from a take
    val songId: Long? = null, // Nullable = standalone riff; non-null = linked to song
    val durationMs: Long = 0L,
    val sampleRate: Int = 44100,
    val isClip: Boolean = false, // true = 20s bookmark clip or trimmed clip; false = full take
    val tagsCsv: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
) {
    val tags: List<String>
        get() = tagsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}

data class SetlistSongRow(
    val entryId: Long,
    val setlistId: Long,
    val position: Int,
    val song: SongEntity,
)

data class ChordSlot(
    val chord: String,
    val lyricSegment: String = "",
)

data class ChordRow(
    val slots: List<ChordSlot>,
    val isChordOnly: Boolean = slots.all { it.lyricSegment.isBlank() },
)

data class SongSection(
    val name: String,
    val rows: List<ChordRow>,
    val isComment: Boolean = false,
)

data class ParsedSongChart(
    val title: String?,
    val artist: String?,
    val tuning: String?,
    val capo: Int?,
    val bpm: Int?,
    val beatsPerBar: Int?,
    val key: String?,
    val sections: List<SongSection>,
)
