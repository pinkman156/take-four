package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.audio.RecordPhase
import com.example.data.model.SongEntity
import com.example.ui.TakeFourViewModel
import com.example.ui.components.TakeFourBottomBar
import com.example.ui.components.TakeFourTab
import com.example.ui.screens.AppearanceSheet
import com.example.ui.screens.ClickScreen
import com.example.ui.screens.PlayScreen
import com.example.ui.screens.RecordScreen
import com.example.ui.screens.RiffsScreen
import com.example.ui.screens.SongEditorSheet
import com.example.ui.screens.SongsScreen
import com.example.ui.screens.TunerScreen
import com.example.ui.theme.LocalTakeFourEdition
import com.example.ui.theme.TakeFourShapes
import com.example.ui.theme.TakeFourTheme

class MainActivity : ComponentActivity() {
    private val viewModel: TakeFourViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TakeFourRoot(viewModel = viewModel)
        }
    }
}

@Composable
fun TakeFourRoot(viewModel: TakeFourViewModel) {
    val themePrefs by viewModel.themePreferences.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val activeEdition = themePrefs.resolve(systemDark)

    val allSetlists by viewModel.allSetlists.collectAsStateWithLifecycle()
    val activeSetlist by viewModel.activeSetlist.collectAsStateWithLifecycle()
    val setlistSongs by viewModel.activeSetlistSongs.collectAsStateWithLifecycle()
    val allSongs by viewModel.allSongs.collectAsStateWithLifecycle()
    val allRiffs by viewModel.allRiffs.collectAsStateWithLifecycle()
    val selectedSongId by viewModel.selectedSongId.collectAsStateWithLifecycle()
    val hasDemoSongs by viewModel.hasDemoSongs.collectAsStateWithLifecycle()
    val statusToast by viewModel.statusToast.collectAsStateWithLifecycle()

    val showLyrics by viewModel.showLyrics.collectAsStateWithLifecycle()
    val playFontScale by viewModel.playFontScale.collectAsStateWithLifecycle()
    val keepAwake by viewModel.keepAwake.collectAsStateWithLifecycle()
    val pendingRecovery by viewModel.pendingRecovery.collectAsStateWithLifecycle()

    val micOwner by viewModel.micOwner.collectAsStateWithLifecycle()
    val metronomeState by viewModel.metronomeState.collectAsStateWithLifecycle()
    val tunerState by viewModel.tunerState.collectAsStateWithLifecycle()
    val recorderState by viewModel.recorderState.collectAsStateWithLifecycle()
    val riffPlayerState by viewModel.riffPlayerState.collectAsStateWithLifecycle()

    var playingSong by remember { mutableStateOf<SongEntity?>(null) }
    var showAppearance by remember { mutableStateOf(false) }
    var editingSongFromPlay by remember { mutableStateOf<SongEntity?>(null) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TakeFourTab.SONGS.route
    val currentTab = TakeFourTab.entries.firstOrNull { it.route == currentRoute } ?: TakeFourTab.SONGS

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Graceful finalize when app backgrounds
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.finalizeRecordingOnBackground()
                viewModel.stopTuner()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(statusToast) {
        val msg = statusToast ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusToast()
    }

    // Keep playingSong in sync with edits from DB
    val activePlaySong = playingSong?.let { ps ->
        allSongs.firstOrNull { it.id == ps.id } ?: ps
    }

    val micForPlayLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val target = activePlaySong
            if (recorderState.phase != RecordPhase.IDLE) {
                viewModel.stopAndSaveRecording()
            } else {
                viewModel.switchMicToRecorder(target)
            }
        }
    }

    TakeFourTheme(
        edition = activeEdition,
        forceDarkSystemBars = activePlaySong != null || activeEdition.isDark,
    ) {
        val edition = LocalTakeFourEdition.current

        Box(modifier = Modifier.fillMaxSize()) {
            if (activePlaySong != null) {
                PlayScreen(
                    song = activePlaySong,
                    setlistName = activeSetlist?.name ?: "SETLIST",
                    setlistRows = setlistSongs,
                    showLyrics = showLyrics,
                    fontScale = playFontScale,
                    keepAwake = keepAwake,
                    metronomeState = metronomeState,
                    recorderState = recorderState,
                    onBack = { playingSong = null },
                    onNextSong = { next -> playingSong = next },
                    onToggleShowLyrics = viewModel::setShowLyrics,
                    onSetFontScale = viewModel::setPlayFontScale,
                    onSetKeepAwake = viewModel::setKeepAwake,
                    onToggleMetronome = { bpm, beats ->
                        if (metronomeState.isPlaying) {
                            viewModel.metronomeEngine.stop()
                        } else {
                            viewModel.metronomeEngine.start(bpmOverride = bpm, beatsPerBarOverride = beats)
                        }
                    },
                    onToggleRecord = { song ->
                        if (recorderState.phase != RecordPhase.IDLE) {
                            viewModel.stopAndSaveRecording()
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                viewModel.switchMicToRecorder(song)
                            } else {
                                micForPlayLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    onEditSong = { editingSongFromPlay = it },
                    onLoadScrollPosition = viewModel::getSongScrollPosition,
                    onSaveScrollPosition = viewModel::saveSongScrollPosition,
                )
            } else {
                Scaffold(
                    containerColor = edition.paper,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .background(edition.ink)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                Text(
                                    text = data.visuals.message,
                                    color = edition.paper,
                                )
                            }
                        }
                    },
                    bottomBar = {
                        TakeFourBottomBar(
                            currentTab = currentTab,
                            onSelectTab = { tab ->
                                if (tab.route != currentRoute) {
                                    navController.navigate(tab.route) {
                                        popUpTo(TakeFourTab.SONGS.route) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            isRecordingActive = recorderState.phase != RecordPhase.IDLE,
                            isClickActive = metronomeState.isPlaying,
                        )
                    },
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .windowInsetsPadding(WindowInsets.statusBars),
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = TakeFourTab.SONGS.route,
                            modifier = Modifier.weight(1f),
                        ) {
                            composable(TakeFourTab.SONGS.route) {
                                SongsScreen(
                                    activeSetlist = activeSetlist,
                                    setlistSongs = setlistSongs,
                                    allSetlists = allSetlists,
                                    allSongs = allSongs,
                                    selectedSongId = selectedSongId,
                                    onSelectSong = viewModel::selectSong,
                                    onOpenChords = { song -> playingSong = song },
                                    onOpenAppearance = { showAppearance = true },
                                    onSaveSong = viewModel::saveSong,
                                    onReadFile = viewModel::readImportedText,
                                    onToggleFavourite = viewModel::toggleFavourite,
                                    onMoveSong = viewModel::moveSongInSetlist,
                                    onRemoveFromSetlist = viewModel::removeFromCurrentSetlist,
                                    onSwitchSetlist = viewModel::switchSetlist,
                                    onCreateSetlist = viewModel::createSetlist,
                                    onRenameSetlist = viewModel::renameSetlist,
                                    onDeleteSetlist = viewModel::deleteSetlist,
                                    onAddSongToSetlist = viewModel::addExistingSongToCurrentSetlist,
                                    onDeleteSongFromLibrary = viewModel::deleteSongFromLibrary,
                                    onLoadDemoSetlist = viewModel::loadDemoSetlist,
                                )
                            }

                            composable(TakeFourTab.TUNER.route) {
                                TunerScreen(
                                    state = tunerState,
                                    micOwner = micOwner,
                                    onOpenAppearance = { showAppearance = true },
                                    onStart = { viewModel.startTuner() },
                                    onStop = { viewModel.stopTuner() },
                                    onSwitchFromRecorder = { viewModel.switchMicToTuner() },
                                    onSelectTuning = viewModel::setTuning,
                                    onToggleLockString = viewModel::toggleLockString,
                                    onClearLock = viewModel::clearStringLock,
                                )
                            }

                            composable(TakeFourTab.RECORD.route) {
                                RecordScreen(
                                    state = recorderState,
                                    micOwner = micOwner,
                                    allSongs = allSongs,
                                    pendingRecovery = pendingRecovery,
                                    onOpenAppearance = { showAppearance = true },
                                    onStart = { viewModel.startRecording() },
                                    onSwitchFromTuner = { viewModel.switchMicToRecorder() },
                                    onPause = { viewModel.pauseRecording() },
                                    onResume = { viewModel.resumeRecording() },
                                    onStopAndSave = { viewModel.stopAndSaveRecording() },
                                    onMarkRiff = { viewModel.markRiffBookmark() },
                                    onSelectSongLink = viewModel::setRecorderSong,
                                    onSaveRecovery = viewModel::saveRecoveredTake,
                                    onDiscardRecovery = viewModel::discardRecoveredTake,
                                )
                            }

                            composable(TakeFourTab.CLICK.route) {
                                ClickScreen(
                                    state = metronomeState,
                                    onOpenAppearance = { showAppearance = true },
                                    onTogglePlay = { viewModel.metronomeEngine.togglePlay() },
                                    onSetBpm = { viewModel.metronomeEngine.setBpm(it) },
                                    onNudgeBpm = { viewModel.metronomeEngine.nudgeBpm(it) },
                                    onTapTempo = { viewModel.metronomeEngine.tapTempo() },
                                    onSetBeatsPerBar = { viewModel.metronomeEngine.setBeatsPerBar(it) },
                                    onToggleAccent = { viewModel.metronomeEngine.toggleAccent() },
                                    onToggleMute = { viewModel.metronomeEngine.toggleMute() },
                                )
                            }

                            composable(TakeFourTab.RIFFS.route) {
                                RiffsScreen(
                                    riffs = allRiffs,
                                    allSongs = allSongs,
                                    playerState = riffPlayerState,
                                    onOpenAppearance = { showAppearance = true },
                                    onTogglePlay = { riff, loop, aMs, bMs ->
                                        viewModel.riffPlayerEngine.togglePlay(
                                            riffId = riff.id,
                                            filePath = riff.filePath,
                                            sampleRate = riff.sampleRate,
                                            loopEnabled = loop,
                                            loopAMs = aMs,
                                            loopBMs = bMs,
                                        )
                                    },
                                    onUpdateLoop = { enabled, aMs, bMs ->
                                        viewModel.riffPlayerEngine.updateLoop(enabled, aMs, bMs)
                                    },
                                    onUpdateRiff = viewModel::updateRiff,
                                    onTrimRiff = viewModel::trimRiffAsNewClip,
                                    onCheckAudioProtected = viewModel::isRiffAudioProtected,
                                    onDeleteRiff = viewModel::deleteRiff,
                                )
                            }
                        }
                    }
                }
            }

            if (showAppearance) {
                AppearanceSheet(
                    themePrefs = themePrefs,
                    hasDemoSongs = hasDemoSongs,
                    onDismiss = { showAppearance = false },
                    onSelectEdition = viewModel::selectEdition,
                    onToggleFollowSystem = viewModel::setFollowSystem,
                    onSelectLightPair = viewModel::setLightPairEdition,
                    onSelectDarkPair = viewModel::setDarkPairEdition,
                    onLoadDemo = viewModel::loadDemoSetlist,
                    onClearDemo = viewModel::clearDemoContent,
                    onExportBackup = viewModel::exportBackup,
                    onRestoreBackup = viewModel::restoreBackup,
                )
            }

            if (editingSongFromPlay != null) {
                SongEditorSheet(
                    editingSong = editingSongFromPlay,
                    onDismiss = { editingSongFromPlay = null },
                    onReadFile = viewModel::readImportedText,
                    onSave = viewModel::saveSong,
                )
            }
        }
    }
}
