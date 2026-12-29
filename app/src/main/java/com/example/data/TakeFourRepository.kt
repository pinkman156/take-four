package com.example.data

import android.content.Context
import com.example.data.backup.LocalBackupManager
import com.example.data.db.TakeFourDao
import com.example.data.model.RiffEntity
import com.example.data.model.SetlistEntity
import com.example.data.model.SetlistEntryEntity
import com.example.data.model.SetlistSongRow
import com.example.data.model.SongEntity
import com.example.data.prefs.TakeFourPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.File

class TakeFourRepository(
    context: Context,
    private val dao: TakeFourDao,
    val preferences: TakeFourPreferences,
) {
    private val appContext = context.applicationContext
    val audioDir: File = File(appContext.filesDir, "audio").apply { mkdirs() }
    val backupManager = LocalBackupManager(appContext, dao)

    val allSongs: Flow<List<SongEntity>> = dao.observeAllSongs()
    val allSetlists: Flow<List<SetlistEntity>> = dao.observeAllSetlists()
    val allRiffs: Flow<List<RiffEntity>> = dao.observeAllRiffs()

    fun observeSetlistSongs(setlistId: Long): Flow<List<SetlistSongRow>> =
        combine(
            dao.observeEntriesForSetlist(setlistId),
            dao.observeAllSongs(),
        ) { entries, songs ->
            val byId = songs.associateBy { it.id }
            entries.mapNotNull { entry ->
                val song = byId[entry.songId] ?: return@mapNotNull null
                SetlistSongRow(
                    entryId = entry.id,
                    setlistId = entry.setlistId,
                    position = entry.position,
                    song = song,
                )
            }
        }

    suspend fun ensureInitialDemoIfFirstLaunch() {
        if (!preferences.isDemoInitialized()) {
            if (dao.countAllSongs() == 0) {
                loadDemoSetlist()
            }
            preferences.markDemoInitialized()
        }
    }

    suspend fun loadDemoSetlist(): Long {
        val existingSetlists = dao.getAllSetlistsOnce()
        val demoSetlistId = existingSetlists.firstOrNull { it.isDemo }?.id
            ?: dao.insertSetlist(SetlistEntity(name = DemoContent.SETLIST_NAME, isDemo = true))

        val existingSongs = dao.getAllSongsOnce().filter { it.isDemo }
        val songIds = if (existingSongs.size >= 6) {
            existingSongs.map { it.id }
        } else {
            DemoContent.demoSongs().map { song ->
                existingSongs.firstOrNull { it.title == song.title }?.id ?: dao.insertSong(song)
            }
        }

        dao.clearEntriesForSetlist(demoSetlistId)
        val entries = songIds.mapIndexed { idx, songId ->
            SetlistEntryEntity(setlistId = demoSetlistId, songId = songId, position = idx)
        }
        dao.insertEntries(entries)
        preferences.setLastSetlistId(demoSetlistId)
        return demoSetlistId
    }

    suspend fun clearDemoContent() {
        dao.deleteDemoSetlists()
        dao.deleteDemoSongs()
        val remaining = dao.getAllSetlistsOnce()
        if (remaining.isNotEmpty()) {
            preferences.setLastSetlistId(remaining.first().id)
        } else {
            val newId = dao.insertSetlist(SetlistEntity(name = "Main Set", isDemo = false))
            preferences.setLastSetlistId(newId)
        }
    }

    suspend fun countDemoSongs(): Int = dao.countDemoSongs()

    suspend fun createSetlist(name: String): Long {
        val id = dao.insertSetlist(SetlistEntity(name = name.trim().ifBlank { "New Set" }))
        preferences.setLastSetlistId(id)
        return id
    }

    suspend fun renameSetlist(setlist: SetlistEntity, newName: String) {
        if (newName.isNotBlank()) dao.updateSetlist(setlist.copy(name = newName.trim()))
    }

    suspend fun deleteSetlist(setlistId: Long) {
        dao.deleteSetlistById(setlistId)
        val remaining = dao.getAllSetlistsOnce()
        if (remaining.isNotEmpty()) {
            preferences.setLastSetlistId(remaining.first().id)
        } else {
            val fallback = dao.insertSetlist(SetlistEntity(name = "Main Set"))
            preferences.setLastSetlistId(fallback)
        }
    }

    suspend fun addSong(song: SongEntity, addToSetlistId: Long? = null): Long {
        val id = dao.insertSong(song)
        if (addToSetlistId != null) {
            appendSongToSetlist(addToSetlistId, id)
        }
        return id
    }

    suspend fun updateSong(song: SongEntity) {
        dao.updateSong(song.copy(updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun toggleFavourite(song: SongEntity) {
        dao.updateSong(song.copy(isFavourite = !song.isFavourite, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun deleteSongFromLibrary(song: SongEntity) {
        dao.unlinkRiffsFromSong(song.id)
        dao.deleteSong(song)
    }

    suspend fun appendSongToSetlist(setlistId: Long, songId: Long) {
        val current = dao.getEntriesForSetlistOnce(setlistId)
        if (current.any { it.songId == songId }) return
        dao.insertEntry(SetlistEntryEntity(setlistId = setlistId, songId = songId, position = current.size))
    }

    suspend fun removeFromSetlistOnly(setlistId: Long, entryId: Long) {
        dao.removeEntryAndCompact(setlistId, entryId)
    }

    suspend fun moveSongInSetlist(setlistId: Long, entryId: Long, direction: Int) {
        val entries = dao.getEntriesForSetlistOnce(setlistId).toMutableList()
        val idx = entries.indexOfFirst { it.id == entryId }
        val target = idx + direction
        if (idx < 0 || target !in entries.indices) return
        val item = entries.removeAt(idx)
        entries.add(target, item)
        dao.replaceSetlistOrder(setlistId, entries.map { it.id })
    }

    suspend fun saveRiff(riff: RiffEntity): Long = dao.insertRiff(riff)

    suspend fun updateRiff(riff: RiffEntity) = dao.updateRiff(riff)

    suspend fun isRiffAudioProtected(riff: RiffEntity): Boolean {
        val sharedDirect = dao.countRiffsUsingFile(riff.filePath, riff.id)
        val referencedAsSource = dao.countClipsReferencingSource(riff.filePath, riff.id)
        return sharedDirect > 0 || referencedAsSource > 0
    }

    /**
     * Deletes a riff record and removes its WAV file ONLY if no other riff/clip references it.
     * Returns true if the underlying file was deleted, false if it was kept to protect references.
     */
    suspend fun deleteRiffSafely(riff: RiffEntity): Boolean = withContext(Dispatchers.IO) {
        val protected = isRiffAudioProtected(riff)
        dao.deleteRiff(riff)
        if (!protected) {
            File(riff.filePath).delete()
            true
        } else {
            false
        }
    }

    fun newAudioFile(prefix: String): File {
        val stamp = System.currentTimeMillis()
        return File(audioDir, "${prefix}_$stamp.wav")
    }
}
