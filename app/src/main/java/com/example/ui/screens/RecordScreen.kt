package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.audio.MicOwner
import com.example.audio.RecordPhase
import com.example.audio.RecorderState
import com.example.data.model.SongEntity
import com.example.data.prefs.ActiveTakeRecovery
import com.example.ui.components.TakeFourMasthead
import com.example.ui.theme.AntonDisplayFamily
import com.example.ui.theme.GroteskFamily
import com.example.ui.theme.LocalTakeFourEdition
import com.example.ui.theme.MonoFamily
import java.util.Locale

private fun formatTimer(ms: Long): String {
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val tenths = (ms % 1000L) / 100L
    return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}

@Composable
fun RecordScreen(
    state: RecorderState,
    micOwner: MicOwner,
    allSongs: List<SongEntity>,
    pendingRecovery: ActiveTakeRecovery?,
    onOpenAppearance: () -> Unit,
    onStart: () -> Unit,
    onSwitchFromTuner: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStopAndSave: () -> Unit,
    onMarkRiff: () -> Unit,
    onSelectSongLink: (SongEntity?) -> Unit,
    onSaveRecovery: (ActiveTakeRecovery) -> Unit,
    onDiscardRecovery: (ActiveTakeRecovery) -> Unit,
    modifier: Modifier = Modifier,
) {
    val edition = LocalTakeFourEdition.current
    val context = LocalContext.current
    var permissionDenied by remember { mutableStateOf(false) }
    var songMenuOpen by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionDenied = !granted
        if (granted) onStart()
    }

    fun requestAndStart() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            permissionDenied = false
            onStart()
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val tunerHoldingMic = micOwner == MicOwner.TUNER

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(edition.paper)
            .verticalScroll(rememberScrollState()),
    ) {
        TakeFourMasthead(onOpenAppearance = onOpenAppearance)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "RECORD",
                fontFamily = AntonDisplayFamily,
                fontSize = 64.sp,
                lineHeight = 60.sp,
                letterSpacing = (-1.5).sp,
                color = edition.ink,
            )
            Text(
                text = "WAV / 44.1 KHZ",
                fontFamily = MonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = edition.mutedInk,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        HorizontalDivider(thickness = 1.5.dp, color = edition.ink)

        // Interrupted take recovery banner
        if (pendingRecovery != null && state.phase == RecordPhase.IDLE) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(edition.accent)
                    .padding(16.dp),
            ) {
                Text(
                    "INTERRUPTED TAKE FOUND",
                    fontFamily = MonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = edition.onAccent,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    pendingRecovery.title,
                    fontFamily = GroteskFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = edition.onAccent,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .background(edition.ink)
                            .clickable { onSaveRecovery(pendingRecovery) }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("RECOVER", fontFamily = MonoFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = edition.paper)
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .border(1.dp, edition.onAccent)
                            .clickable { onDiscardRecovery(pendingRecovery) }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("DISCARD", fontFamily = MonoFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = edition.onAccent)
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = edition.ink)
        }

        // Mic conflict banner if Tuner is running
        if (tunerHoldingMic) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(edition.surfaceAlt)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Tuner is using the mic.",
                    fontFamily = GroteskFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = edition.ink,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .background(edition.accent)
                        .clickable { onSwitchFromTuner() }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("STOP & REC", fontFamily = MonoFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = edition.onAccent)
                }
            }
            HorizontalDivider(thickness = 1.dp, color = edition.hairline)
        }

        // Song link selector
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(enabled = state.phase == RecordPhase.IDLE) { songMenuOpen = true }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "LINK TO SONG",
                    fontFamily = MonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = edition.mutedInk,
                )
                Text(
                    text = state.linkedSongTitle ?: "Standalone take",
                    fontFamily = GroteskFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = edition.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DropdownMenu(
                expanded = songMenuOpen,
                onDismissRequest = { songMenuOpen = false },
                containerColor = edition.paper,
            ) {
                DropdownMenuItem(
                    text = { Text("Standalone (no song)", color = edition.ink) },
                    onClick = { onSelectSongLink(null); songMenuOpen = false },
                )
                allSongs.forEach { song ->
                    DropdownMenuItem(
                        text = { Text(song.title, color = edition.ink) },
                        onClick = { onSelectSongLink(song); songMenuOpen = false },
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = edition.hairline)

        // Timer + Live Waveform block
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = formatTimer(state.elapsedMs),
                fontFamily = AntonDisplayFamily,
                fontSize = 72.sp,
                lineHeight = 68.sp,
                color = if (state.phase == RecordPhase.RECORDING) edition.accentText else edition.ink,
                modifier = Modifier.testTag("record_timer_display"),
            )
            Text(
                text = when (state.phase) {
                    RecordPhase.RECORDING -> "RECORDING" + if (state.bookmarkedCount > 0) "  /  ${state.bookmarkedCount} RIFF(S)" else ""
                    RecordPhase.PAUSED -> "PAUSED"
                    RecordPhase.IDLE -> "READY"
                },
                fontFamily = MonoFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = edition.mutedInk,
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Live scrolling waveform Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .border(1.5.dp, edition.ink)
                    .background(edition.surfaceAlt),
            ) {
                val w = size.width
                val h = size.height
                val midY = h / 2f
                // Baseline center rule
                drawLine(
                    color = edition.hairline,
                    start = Offset(0f, midY),
                    end = Offset(w, midY),
                    strokeWidth = 2f,
                )
                val peaks = state.waveformPeaks
                if (peaks.isNotEmpty()) {
                    val slotW = w / 96f
                    peaks.forEachIndexed { idx, amp ->
                        val x = idx * slotW + slotW * 0.5f
                        val halfBar = (amp * h * 0.44f).coerceAtLeast(3f)
                        drawLine(
                            color = if (state.phase == RecordPhase.RECORDING) edition.accent else edition.ink,
                            start = Offset(x, midY - halfBar),
                            end = Offset(x, midY + halfBar),
                            strokeWidth = (slotW * 0.62f).coerceAtLeast(2f),
                        )
                    }
                }
            }
        }

        if (state.lastMessage != null) {
            Text(
                text = state.lastMessage,
                fontFamily = MonoFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = edition.accentText,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        if (state.errorMessage != null) {
            Text(
                text = state.errorMessage,
                fontFamily = GroteskFamily,
                fontSize = 13.sp,
                color = edition.accentText,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        if (permissionDenied) {
            Text(
                text = "Microphone permission denied. Grant Microphone access in settings to record real audio.",
                fontFamily = GroteskFamily,
                fontSize = 13.sp,
                color = edition.accentText,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("record_permission_denied_text"),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Transport Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.phase == RecordPhase.IDLE) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .background(edition.accent)
                        .clickable { requestAndStart() }
                        .testTag("record_start_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "START RECORDING",
                        fontFamily = GroteskFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp,
                        color = edition.onAccent,
                    )
                }
            } else {
                // Mark Riff button (bookmarks previous 20s, clipped at start!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .background(edition.accent)
                        .clickable { onMarkRiff() }
                        .testTag("record_mark_riff_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "MARK RIFF  (LAST 20S)",
                        fontFamily = GroteskFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = edition.onAccent,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .border(1.5.dp, edition.ink)
                            .clickable {
                                if (state.phase == RecordPhase.RECORDING) onPause() else onResume()
                            }
                            .testTag("record_pause_resume_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            if (state.phase == RecordPhase.RECORDING) "PAUSE" else "RESUME",
                            fontFamily = MonoFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = edition.ink,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .background(edition.ink)
                            .clickable { onStopAndSave() }
                            .testTag("record_stop_save_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "STOP & SAVE",
                            fontFamily = MonoFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = edition.paper,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.record_background_note),
                fontFamily = GroteskFamily,
                fontSize = 12.sp,
                color = edition.mutedInk,
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}
