package com.example.data.backup

import android.content.Context
import com.example.data.db.TakeFourDao
import com.example.data.model.RiffEntity
import com.example.data.model.SetlistEntity
import com.example.data.model.SetlistEntryEntity
import com.example.data.model.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupResult(
    val songCount: Int,
    val setlistCount: Int,
    val riffCount: Int,
    val audioFilesCount: Int,
)

class LocalBackupManager(
    private val context: Context,
    private val dao: TakeFourDao,
) {
    companion object {
        const val SCHEMA_VERSION = 1
        private const val MANIFEST_ENTRY = "backup.json"
        private const val AUDIO_PREFIX = "audio/"
    }

    private val audioDir: File
        get() = File(context.filesDir, "audio").apply { mkdirs() }

    suspend fun exportBackup(outputStream: OutputStream): BackupResult = withContext(Dispatchers.IO) {
        val songs = dao.getAllSongsOnce()
        val setlists = dao.getAllSetlistsOnce()
        val entries = dao.getAllEntriesOnce()
        val riffs = dao.getAllRiffsOnce()

        val root = JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("exportedAtMs", System.currentTimeMillis())

            put("songs", JSONArray().apply {
                songs.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("title", s.title)
                        put("artist", s.artist)
                        put("tuning", s.tuning)
                        put("capo", s.capo)
                        if (s.bpm != null) put("bpm", s.bpm) else put("bpm", JSONObject.NULL)
                        put("beatsPerBar", s.beatsPerBar)
                        put("originalKey", s.originalKey)
                        put("rawContent", s.rawContent)
                        put("isFavourite", s.isFavourite)
                        put("isDemo", s.isDemo)
                        put("createdAtMs", s.createdAtMs)
                        put("updatedAtMs", s.updatedAtMs)
                    })
                }
            })

            put("setlists", JSONArray().apply {
                setlists.forEach { sl ->
                    put(JSONObject().apply {
                        put("id", sl.id)
                        put("name", sl.name)
                        put("isDemo", sl.isDemo)
                        put("createdAtMs", sl.createdAtMs)
                    })
                }
            })

            put("entries", JSONArray().apply {
                entries.forEach { e ->
                    put(JSONObject().apply {
                        put("setlistId", e.setlistId)
                        put("songId", e.songId)
                        put("position", e.position)
                    })
                }
            })

            put("riffs", JSONArray().apply {
                riffs.forEach { r ->
                    val fileName = File(r.filePath).name
                    val sourceName = r.sourceFilePath?.let { File(it).name }
                    put(JSONObject().apply {
                        put("title", r.title)
                        put("fileName", fileName)
                        if (sourceName != null) put("sourceFileName", sourceName)
                        if (r.songId != null) put("songId", r.songId)
                        put("durationMs", r.durationMs)
                        put("sampleRate", r.sampleRate)
                        put("isClip", r.isClip)
                        put("tagsCsv", r.tagsCsv)
                        put("createdAtMs", r.createdAtMs)
                    })
                }
            })
        }

        val audioFilesAdded = mutableSetOf<String>()
        ZipOutputStream(BufferedOutputStream(outputStream)).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
            zip.write(root.toString(2).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            riffs.forEach { riff ->
                listOfNotNull(riff.filePath, riff.sourceFilePath).forEach { path ->
                    val file = File(path)
                    if (file.exists() && file.isFile && audioFilesAdded.add(file.name)) {
                        zip.putNextEntry(ZipEntry("$AUDIO_PREFIX${file.name}"))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        }

        BackupResult(
            songCount = songs.size,
            setlistCount = setlists.size,
            riffCount = riffs.size,
            audioFilesCount = audioFilesAdded.size,
        )
    }

    suspend fun importBackup(inputStream: InputStream): Result<BackupResult> = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "backup_restore_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            var manifestJson: String? = null
            val extractedAudio = mutableMapOf<String, File>()

            ZipInputStream(BufferedInputStream(inputStream)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    // Zip-Slip guard
                    if (name.contains("..") || name.startsWith("/") || name.startsWith("\\")) {
                        throw IllegalArgumentException("Invalid archive entry path: $name")
                    }
                    if (!entry.isDirectory) {
                        when {
                            name == MANIFEST_ENTRY -> {
                                manifestJson = zip.bufferedReader(Charsets.UTF_8).readText()
                            }
                            name.startsWith(AUDIO_PREFIX) -> {
                                val fileName = File(name).name
                                if (fileName.isNotBlank() && fileName.endsWith(".wav", ignoreCase = true)) {
                                    val dest = File(tempDir, fileName)
                                    dest.outputStream().use { zip.copyTo(it) }
                                    extractedAudio[fileName] = dest
                                }
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            val rawJson = manifestJson
                ?: return@withContext Result.failure(IllegalArgumentException("Backup archive missing backup.json"))

            val root = JSONObject(rawJson)
            val version = root.optInt("schemaVersion", -1)
            if (version != SCHEMA_VERSION) {
                return@withContext Result.failure(
                    IllegalArgumentException("Unsupported backup schema version: $version"),
                )
            }

            val songsArr = root.getJSONArray("songs")
            val setlistsArr = root.getJSONArray("setlists")
            val entriesArr = root.getJSONArray("entries")
            val riffsArr = root.getJSONArray("riffs")

            // Validate before mutating DB
            for (i in 0 until songsArr.length()) {
                val obj = songsArr.getJSONObject(i)
                require(obj.has("title") && obj.getString("title").isNotBlank()) { "Song at index $i missing title" }
            }

            // Copy validated audio files into app filesDir/audio/
            var copiedAudioCount = 0
            extractedAudio.forEach { (fileName, tempFile) ->
                val target = File(audioDir, fileName)
                tempFile.copyTo(target, overwrite = true)
                copiedAudioCount++
            }

            // Restore DB mapping old IDs -> new IDs safely
            dao.wipeEntries()
            dao.wipeRiffs()
            dao.wipeSetlists()
            dao.wipeSongs()

            val songIdMap = mutableMapOf<Long, Long>()
            for (i in 0 until songsArr.length()) {
                val obj = songsArr.getJSONObject(i)
                val oldId = obj.getLong("id")
                val bpm = if (obj.isNull("bpm")) null else obj.optInt("bpm").takeIf { it > 0 }
                val newId = dao.insertSong(
                    SongEntity(
                        title = obj.getString("title"),
                        artist = obj.optString("artist", ""),
                        tuning = obj.optString("tuning", "Standard"),
                        capo = obj.optInt("capo", 0),
                        bpm = bpm,
                        beatsPerBar = obj.optInt("beatsPerBar", 4).coerceIn(1, 12),
                        originalKey = obj.optString("originalKey", ""),
                        rawContent = obj.optString("rawContent", ""),
                        isFavourite = obj.optBoolean("isFavourite", false),
                        isDemo = obj.optBoolean("isDemo", false),
                        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                        updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis()),
                    ),
                )
                songIdMap[oldId] = newId
            }

            val setlistIdMap = mutableMapOf<Long, Long>()
            for (i in 0 until setlistsArr.length()) {
                val obj = setlistsArr.getJSONObject(i)
                val oldId = obj.getLong("id")
                val newId = dao.insertSetlist(
                    SetlistEntity(
                        name = obj.optString("name", "Setlist"),
                        isDemo = obj.optBoolean("isDemo", false),
                        createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                    ),
                )
                setlistIdMap[oldId] = newId
            }

            val restoredEntries = mutableListOf<SetlistEntryEntity>()
            for (i in 0 until entriesArr.length()) {
                val obj = entriesArr.getJSONObject(i)
                val newSetlistId = setlistIdMap[obj.getLong("setlistId")] ?: continue
                val newSongId = songIdMap[obj.getLong("songId")] ?: continue
                restoredEntries.add(
                    SetlistEntryEntity(
                        setlistId = newSetlistId,
                        songId = newSongId,
                        position = obj.optInt("position", i),
                    ),
                )
            }
            if (restoredEntries.isNotEmpty()) dao.insertEntries(restoredEntries)

            var restoredRiffCount = 0
            for (i in 0 until riffsArr.length()) {
                val obj = riffsArr.getJSONObject(i)
                val fileName = obj.optString("fileName", "")
                val destFile = File(audioDir, fileName)
                if (fileName.isNotBlank() && destFile.exists()) {
                    val srcFileName = obj.optString("sourceFileName", "").takeIf { it.isNotBlank() }
                    val srcPath = srcFileName?.let { File(audioDir, it).takeIf { f -> f.exists() }?.absolutePath }
                    val mappedSongId = if (obj.has("songId")) songIdMap[obj.optLong("songId")] else null
                    dao.insertRiff(
                        RiffEntity(
                            title = obj.optString("title", "Riff"),
                            filePath = destFile.absolutePath,
                            sourceFilePath = srcPath,
                            songId = mappedSongId,
                            durationMs = obj.optLong("durationMs", 0L),
                            sampleRate = obj.optInt("sampleRate", 44100),
                            isClip = obj.optBoolean("isClip", false),
                            tagsCsv = obj.optString("tagsCsv", ""),
                            createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis()),
                        ),
                    )
                    restoredRiffCount++
                }
            }

            Result.success(
                BackupResult(
                    songCount = songIdMap.size,
                    setlistCount = setlistIdMap.size,
                    riffCount = restoredRiffCount,
                    audioFilesCount = copiedAudioCount,
                ),
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
