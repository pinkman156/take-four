package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.TakeFourApp
import com.example.audio.GuitarStringTarget
import com.example.audio.GuitarTuning
import com.example.audio.MetronomeState
import com.example.audio.MicOwner
import com.example.audio.RecorderState
import com.example.audio.RiffPlayerState
import com.example.audio.TunerState
import com.example.audio.WavUtils
import com.example.data.model.RiffEntity
import com.example.data.model.SetlistEntity
import com.example.data.model.SetlistSongRow
import com.example.data.model.SongEntity
import com.example.data.prefs.ActiveTakeRecovery
import com.example.data.prefs.ThemePreferences
import com.example.domain.ChordProParser
import com.example.ui.theme.TakeFourEdition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class TakeFourViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as TakeFourApp).container
    val repository = container.repository
    private val prefs = repository.preferences
    val audioCoordinator = container.audioCoordinator
    val metronomeEngine = container.metronomeEngine
    val tunerEngine = container.tunerEngine
    val recorderEngine = container.recorderEngine
    val riffPlayerEngine = container.riffPlayerEngine

    val themePreferences: StateFlow<ThemePreferences> = prefs.themePreferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemePreferences())

    val allSetlists: StateFlow<List<SetlistEntity>> = repository.allSetlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSongs: StateFlow<List<SongEntity>> = repository.allSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRiffs: StateFlow<List<RiffEntity>> = repository.allRiffs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lastSetlistId: StateFlow<Long?> = prefs.lastSetlistId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeSetlist: StateFlow<SetlistEntity?> = combine(allSetlists, lastSetlistId) { lists, lastId ->
        lists.firstOrNull { it.id == lastId } ?: lists.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeSetlistSongs: StateFlow<List<SetlistSongRow>> = activeSetlist
        .flatMapLatest { setlist ->
            if (setlist != null) repository.observeSetlistSongs(setlist.id) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val showLyrics: StateFlow<Boolean> = prefs.showLyrics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val playFontScale: StateFlow<Float> = prefs.playFontScale
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val keepAwake: StateFlow<Boolean> = prefs.keepAwake
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val pendingRecovery: StateFlow<ActiveTakeRecovery?> = prefs.pendingRecovery
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val micOwner: StateFlow<MicOwner> = audioCoordinator.micOwner
    val metronomeState: StateFlow<MetronomeState> = metronomeEngine.state
    val tunerState: StateFlow<TunerState> = tunerEngine.state
    val recorderState: StateFlow<RecorderState> = recorderEngine.state
    val riffPlayerState: StateFlow<RiffPlayerState> = riffPlayerEngine.state

    private val _selectedSongId = MutableStateFlow<Long?>(null)
    val selectedSongId: StateFlow<Long?> = _selectedSongId.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _hasDemoSongs = MutableStateFlow(true)
    val hasDemoSongs: StateFlow<Boolean> = _hasDemoSongs.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialDemoIfFirstLaunch()
            refreshDemoFlag()
        }
        viewModelScope.launch {
            activeSetlistSongs.collect { rows ->
                if (rows.isNotEmpty() && (_selectedSongId.value == null || rows.none { it.song.id == _selectedSongId.value })) {
                    _selectedSongId.value = rows.first().song.id
                }
            }
        }
        viewModelScope.launch {
            allSongs.collect { songs ->
                _hasDemoSongs.value = songs.any { it.isDemo }
            }
        }
    }

    private suspend fun refreshDemoFlag() {
        _hasDemoSongs.value = repository.countDemoSongs() > 0
    }

    fun selectSong(songId: Long) {
        _selectedSongId.value = songId
    }

    fun clearStatusToast() {
        _statusToast.value = null
    }

    // --- Theme / Appearance ---
    fun selectEdition(edition: TakeFourEdition) {
        viewModelScope.launch { prefs.setManualEdition(edition) }
    }

    fun setFollowSystem(enabled: Boolean) {
        viewModelScope.launch { prefs.setFollowSystem(enabled) }
    }

    fun setLightPairEdition(edition: TakeFourEdition) {
        viewModelScope.launch { prefs.setLightPair(edition) }
    }

    fun setDarkPairEdition(edition: TakeFourEdition) {
        viewModelScope.launch { prefs.setDarkPair(edition) }
    }

    // --- Demo content ---
    fun loadDemoSetlist() {
        viewModelScope.launch {
            repository.loadDemoSetlist()
            _statusToast.value = "Loaded Tonight demo setlist."
        }
    }

    fun clearDemoContent() {
        viewModelScope.launch {
            repository.clearDemoContent()
            _selectedSongId.value = null
            _statusToast.value = "Cleared demo songs."
        }
    }

    // --- Setlists ---
    fun switchSetlist(setlistId: Long) {
        viewModelScope.launch {
            prefs.setLastSetlistId(setlistId)
            _selectedSongId.value = null
        }
    }

    fun createSetlist(name: String) {
        viewModelScope.launch {
            repository.createSetlist(name)
            _statusToast.value = "Created setlist \"${name.trim()}\"."
        }
    }

    fun renameSetlist(setlist: SetlistEntity, newName: String) {
        viewModelScope.launch { repository.renameSetlist(setlist, newName) }
    }

    fun deleteSetlist(setlistId: Long) {
        viewModelScope.launch { repository.deleteSetlist(setlistId) }
    }

    fun moveSongInSetlist(entryId: Long, direction: Int) {
        val slId = activeSetlist.value?.id ?: return
        viewModelScope.launch { repository.moveSongInSetlist(slId, entryId, direction) }
    }

    fun removeFromCurrentSetlist(entryId: Long) {
        val slId = activeSetlist.value?.id ?: return
        viewModelScope.launch {
            repository.removeFromSetlistOnly(slId, entryId)
            _statusToast.value = "Removed from setlist (kept in Library)."
        }
    }

    fun addExistingSongToCurrentSetlist(songId: Long) {
        val slId = activeSetlist.value?.id ?: return
        viewModelScope.launch {
            repository.appendSongToSetlist(slId, songId)
            _statusToast.value = "Added to ${activeSetlist.value?.name ?: "setlist"}."
        }
    }

    // --- Songs CRUD & Import ---
    fun saveSong(
        existing: SongEntity?,
        title: String,
        artist: String,
        tuning: String,
        capo: Int,
        bpm: Int?,
        beatsPerBar: Int,
        rawContent: String,
        addToActiveSetlist: Boolean,
    ) {
        viewModelScope.launch {
            val cleanTitle = title.trim().ifBlank { "Untitled Song" }
            if (existing != null) {
                repository.updateSong(
                    existing.copy(
                        title = cleanTitle,
                        artist = artist.trim(),
                        tuning = tuning.trim().ifBlank { "Standard" },
                        capo = capo.coerceIn(0, 12),
                        bpm = bpm?.coerceIn(30, 240),
                        beatsPerBar = beatsPerBar.coerceIn(1, 12),
                        rawContent = rawContent,
                    ),
                )
                _statusToast.value = "Updated \"$cleanTitle\"."
            } else {
                val parsed = ChordProParser.parse(rawContent)
                val setlistId = if (addToActiveSetlist) activeSetlist.value?.id else null
                val newId = repository.addSong(
                    SongEntity(
                        title = cleanTitle,
                        artist = artist.trim().ifBlank { parsed.artist.orEmpty() },
                        tuning = tuning.trim().ifBlank { parsed.tuning ?: "Standard" },
                        capo = capo.coerceIn(0, 12),
                        bpm = bpm?.coerceIn(30, 240) ?: parsed.bpm,
                        beatsPerBar = beatsPerBar.coerceIn(1, 12),
                        originalKey = parsed.key.orEmpty(),
                        rawContent = rawContent,
                        isDemo = false,
                    ),
                    addToSetlistId = setlistId,
                )
                _selectedSongId.value = newId
                _statusToast.value = "Saved \"$cleanTitle\"."
            }
        }
    }

    fun toggleFavourite(song: SongEntity) {
        viewModelScope.launch { repository.toggleFavourite(song) }
    }

    fun deleteSongFromLibrary(song: SongEntity) {
        viewModelScope.launch {
            repository.deleteSongFromLibrary(song)
            if (_selectedSongId.value == song.id) _selectedSongId.value = null
            _statusToast.value = "Deleted \"${song.title}\" from Library."
        }
    }

    suspend fun readImportedText(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            }
        }.getOrNull()
    }

    // --- Play preferences ---
    fun setShowLyrics(show: Boolean) {
        viewModelScope.launch { prefs.setShowLyrics(show) }
    }

    fun setPlayFontScale(scale: Float) {
        viewModelScope.launch { prefs.setPlayFontScale(scale) }
    }

    fun setKeepAwake(keep: Boolean) {
        viewModelScope.launch { prefs.setKeepAwake(keep) }
    }

    fun saveSongScrollPosition(songId: Long, rowIndex: Int) {
        viewModelScope.launch { prefs.saveSongScrollPosition(songId, rowIndex) }
    }

    suspend fun getSongScrollPosition(songId: Long): Int = prefs.getSongScrollPosition(songId)

    // --- Tuner ---
    fun setTuning(tuning: GuitarTuning) = tunerEngine.setTuning(tuning)
    fun toggleLockString(target: GuitarStringTarget) = tunerEngine.toggleLockString(target)
    fun clearStringLock() = tunerEngine.clearLock()
    fun startTuner() = tunerEngine.start()
    fun stopTuner() = tunerEngine.stop()
    fun switchMicToTuner() {
        recorderEngine.stopAndSaveTake()
        viewModelScope.launch {
            kotlinx.coroutines.delay(250L)
            audioCoordinator.forceTransfer(MicOwner.NONE)
            tunerEngine.start()
        }
    }

    // --- Recorder ---
    fun setRecorderSong(song: SongEntity?) {
        recorderEngine.setLinkedSong(song?.id, song?.title)
    }

    fun startRecording(song: SongEntity? = null) {
        recorderEngine.startRecording(song?.id, song?.title)
    }

    fun switchMicToRecorder(song: SongEntity? = null) {
        tunerEngine.stop()
        audioCoordinator.forceTransfer(MicOwner.NONE)
        recorderEngine.startRecording(song?.id, song?.title)
    }

    fun pauseRecording() = recorderEngine.pauseRecording()
    fun resumeRecording() = recorderEngine.resumeRecording()
    fun stopAndSaveRecording() = recorderEngine.stopAndSaveTake()
    fun markRiffBookmark() = recorderEngine.markRiffBookmark()
    fun finalizeRecordingOnBackground() = recorderEngine.finalizeOnBackground()

    fun saveRecoveredTake(recovery: ActiveTakeRecovery) {
        recorderEngine.saveRecoveredTake(recovery.filePath, recovery.title, recovery.songId)
    }

    fun discardRecoveredTake(recovery: ActiveTakeRecovery) {
        recorderEngine.discardRecoveredTake(recovery.filePath)
    }

    // --- Riffs & Trimming ---
    fun updateRiff(riff: RiffEntity, title: String, tagsCsv: String, songId: Long?) {
        viewModelScope.launch {
            repository.updateRiff(
                riff.copy(
                    title = title.trim().ifBlank { riff.title },
                    tagsCsv = tagsCsv,
                    songId = songId,
                ),
            )
            _statusToast.value = "Updated riff."
        }
    }

    suspend fun isRiffAudioProtected(riff: RiffEntity): Boolean = repository.isRiffAudioProtected(riff)

    fun deleteRiff(riff: RiffEntity) {
        viewModelScope.launch {
            if (riffPlayerEngine.state.value.playingRiffId == riff.id) {
                riffPlayerEngine.stop()
            }
            val fileDeleted = repository.deleteRiffSafely(riff)
            _statusToast.value = if (fileDeleted) {
                "Deleted \"${riff.title}\"."
            } else {
                "Removed entry; audio kept because another clip references it."
            }
        }
    }

    fun trimRiffAsNewClip(riff: RiffEntity, startMs: Long, endMs: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val source = File(riff.filePath)
            if (!source.exists()) {
                _statusToast.value = "Source audio file missing."
                return@launch
            }
            val totalSamples = WavUtils.readSampleCount(source)
            val bounds = WavUtils.computeTrimBounds(startMs, endMs, totalSamples, riff.sampleRate)
            if (bounds.sampleCount < riff.sampleRate / 10) {
                _statusToast.value = "Trimmed clip is too short."
                return@launch
            }
            val dest = repository.newAudioFile("trim")
            val copied = WavUtils.sliceWav(source, dest, bounds, riff.sampleRate)
            if (copied > 0L) {
                val clipMs = WavUtils.durationMs(copied, riff.sampleRate)
                repository.saveRiff(
                    RiffEntity(
                        title = "${riff.title} (Trim)",
                        filePath = dest.absolutePath,
                        sourceFilePath = riff.filePath,
                        songId = riff.songId,
                        durationMs = clipMs,
                        sampleRate = riff.sampleRate,
                        isClip = true,
                        tagsCsv = riff.tagsCsv.ifBlank { "trimmed" },
                    ),
                )
                _statusToast.value = "Saved trimmed clip (${clipMs / 1000}s)."
            } else {
                dest.delete()
                _statusToast.value = "Could not trim clip."
            }
        }
    }

    // --- Backup & Restore ---
    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        repository.backupManager.exportBackup(out)
                    } ?: throw IllegalStateException("Could not open backup destination.")
                }
            }
            result.onSuccess { res ->
                _statusToast.value = "Backed up ${res.songCount} songs, ${res.riffCount} riffs (${res.audioFilesCount} audio)."
            }.onFailure { err ->
                _statusToast.value = "Backup failed: ${err.message}"
            }
        }
    }

    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { inp ->
                        repository.backupManager.importBackup(inp).getOrThrow()
                    } ?: throw IllegalStateException("Could not open backup archive.")
                }
            }
            result.onSuccess { res ->
                _selectedSongId.value = null
                _statusToast.value = "Restored ${res.songCount} songs, ${res.setlistCount} sets, ${res.riffCount} riffs."
            }.onFailure { err ->
                _statusToast.value = "Restore failed: ${err.message}"
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        metronomeEngine.stop()
        tunerEngine.stop()
        riffPlayerEngine.stop()
    }
}
