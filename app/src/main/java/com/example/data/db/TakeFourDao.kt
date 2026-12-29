package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.RiffEntity
import com.example.data.model.SetlistEntity
import com.example.data.model.SetlistEntryEntity
import com.example.data.model.SongEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TakeFourDao {
    // --- Songs ---
    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    fun observeAllSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAllSongsOnce(): List<SongEntity>

    @Query("SELECT * FROM songs WHERE id = :id")
    fun observeSongById(id: Long): Flow<SongEntity?>

    @Query("SELECT * FROM songs WHERE id = :id")
    suspend fun getSongById(id: Long): SongEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSong(song: SongEntity): Long

    @Update
    suspend fun updateSong(song: SongEntity)

    @Delete
    suspend fun deleteSong(song: SongEntity)

    @Query("DELETE FROM songs WHERE isDemo = 1")
    suspend fun deleteDemoSongs()

    @Query("SELECT COUNT(*) FROM songs WHERE isDemo = 1")
    suspend fun countDemoSongs(): Int

    @Query("SELECT COUNT(*) FROM songs")
    suspend fun countAllSongs(): Int

    // --- Setlists ---
    @Query("SELECT * FROM setlists ORDER BY createdAtMs ASC")
    fun observeAllSetlists(): Flow<List<SetlistEntity>>

    @Query("SELECT * FROM setlists ORDER BY createdAtMs ASC")
    suspend fun getAllSetlistsOnce(): List<SetlistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetlist(setlist: SetlistEntity): Long

    @Update
    suspend fun updateSetlist(setlist: SetlistEntity)

    @Query("DELETE FROM setlists WHERE id = :setlistId")
    suspend fun deleteSetlistById(setlistId: Long)

    @Query("DELETE FROM setlists WHERE isDemo = 1")
    suspend fun deleteDemoSetlists()

    // --- Setlist entries ---
    @Query("SELECT * FROM setlist_entries WHERE setlistId = :setlistId ORDER BY position ASC")
    fun observeEntriesForSetlist(setlistId: Long): Flow<List<SetlistEntryEntity>>

    @Query("SELECT * FROM setlist_entries ORDER BY setlistId ASC, position ASC")
    suspend fun getAllEntriesOnce(): List<SetlistEntryEntity>

    @Query("SELECT * FROM setlist_entries WHERE setlistId = :setlistId ORDER BY position ASC")
    suspend fun getEntriesForSetlistOnce(setlistId: Long): List<SetlistEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: SetlistEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<SetlistEntryEntity>)

    @Query("DELETE FROM setlist_entries WHERE id = :entryId")
    suspend fun deleteEntryById(entryId: Long)

    @Query("UPDATE setlist_entries SET position = :position WHERE id = :entryId")
    suspend fun updateEntryPosition(entryId: Long, position: Int)

    @Query("DELETE FROM setlist_entries WHERE setlistId = :setlistId")
    suspend fun clearEntriesForSetlist(setlistId: Long)

    @Transaction
    suspend fun replaceSetlistOrder(setlistId: Long, orderedEntryIds: List<Long>) {
        orderedEntryIds.forEachIndexed { index, entryId ->
            updateEntryPosition(entryId, index)
        }
    }

    @Transaction
    suspend fun removeEntryAndCompact(setlistId: Long, entryId: Long) {
        deleteEntryById(entryId)
        val remaining = getEntriesForSetlistOnce(setlistId)
        remaining.forEachIndexed { index, entry ->
            if (entry.position != index) {
                updateEntryPosition(entry.id, index)
            }
        }
    }

    // --- Riffs & Takes ---
    @Query("SELECT * FROM riffs ORDER BY createdAtMs DESC")
    fun observeAllRiffs(): Flow<List<RiffEntity>>

    @Query("SELECT * FROM riffs ORDER BY createdAtMs DESC")
    suspend fun getAllRiffsOnce(): List<RiffEntity>

    @Query("SELECT * FROM riffs WHERE id = :id")
    suspend fun getRiffById(id: Long): RiffEntity?

    @Query("SELECT COUNT(*) FROM riffs WHERE filePath = :path AND id != :excludeId")
    suspend fun countRiffsUsingFile(path: String, excludeId: Long): Int

    @Query("SELECT COUNT(*) FROM riffs WHERE sourceFilePath = :path AND id != :excludeId")
    suspend fun countClipsReferencingSource(path: String, excludeId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRiff(riff: RiffEntity): Long

    @Update
    suspend fun updateRiff(riff: RiffEntity)

    @Delete
    suspend fun deleteRiff(riff: RiffEntity)

    @Query("UPDATE riffs SET songId = NULL WHERE songId = :songId")
    suspend fun unlinkRiffsFromSong(songId: Long)

    @Query("DELETE FROM songs")
    suspend fun wipeSongs()

    @Query("DELETE FROM setlists")
    suspend fun wipeSetlists()

    @Query("DELETE FROM setlist_entries")
    suspend fun wipeEntries()

    @Query("DELETE FROM riffs")
    suspend fun wipeRiffs()
}
