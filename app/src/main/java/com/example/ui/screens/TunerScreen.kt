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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.audio.GuitarStringTarget
import com.example.audio.GuitarTuning
import com.example.audio.MicOwner
import com.example.audio.TunerState
import com.example.ui.components.TakeFourMasthead
import com.example.ui.theme.AntonDisplayFamily
import com.example.ui.theme.GroteskFamily
import com.example.ui.theme.LocalTakeFourEdition
import com.example.ui.theme.MonoFamily
import java.util.Locale
import kotlin.math.abs

@Composable
fun TunerScreen(
    state: TunerState,
    micOwner: MicOwner,
    onOpenAppearance: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onSwitchFromRecorder: () -> Unit,
    onSelectTuning: (GuitarTuning) -> Unit,
    onToggleLockString: (GuitarStringTarget) -> Unit,
    onClearLock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val edition = LocalTakeFourEdition.current
    val context = LocalContext.current
    var permissionDenied by remember { mutableStateOf(false) }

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

    val reading = state.reading
    val isInTune = reading?.isInTune == true
    val recorderHoldingMic = micOwner == MicOwner.RECORDER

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
                text = "TUNER",
                fontFamily = AntonDisplayFamily,
                fontSize = 64.sp,
                lineHeight = 60.sp,
                letterSpacing = (-1.5).sp,
                color = edition.ink,
            )
            Text(
                text = "YIN / 440 HZ",
                fontFamily = MonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = edition.mutedInk,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        HorizontalDivider(thickness = 1.5.dp, color = edition.ink)

        // Tuning toggle: Standard / Drop D
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, edition.ink),
        ) {
            GuitarTuning.entries.forEach { tuning ->
                val selected = state.tuning == tuning
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .background(if (selected) edition.ink else edition.paper)
                        .clickable { onSelectTuning(tuning) }
                        .testTag("tuner_tuning_${tuning.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tuning.displayName.uppercase(),
                        fontFamily = MonoFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) edition.paper else edition.ink,
                    )
                }
            }
        }

        // Conflict banner if Recorder owns the mic
        if (recorderHoldingMic) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(edition.surfaceAlt)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Recorder is using the mic.",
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
                        .clickable { onSwitchFromRecorder() }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("STOP & TUNE", fontFamily = MonoFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = edition.onAccent)
                }
            }
            HorizontalDivider(thickness = 1.dp, color = edition.hairline)
        }

        // Main readout stage
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isInTune) edition.accent else edition.paper)
                .padding(horizontal = 16.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val readoutColor = if (isInTune) edition.onAccent else edition.ink
            val readoutMuted = if (isInTune) edition.onAccent.copy(alpha = 0.8f) else edition.mutedInk

            val mainLabel = when {
                !state.isListening -> "—"
                reading != null -> "${reading.noteName}${reading.octave}"
                else -> "…"
            }
            Text(
                text = mainLabel,
                fontFamily = AntonDisplayFamily,
                fontSize = 104.sp,
                lineHeight = 96.sp,
                color = readoutColor,
                modifier = Modifier.testTag("tuner_note_readout"),
            )

            val centsText = when {
                reading != null -> {
                    val c = reading.centsOff
                    val sign = if (c > 0.5) "+" else ""
                    val status = when {
                        abs(c) <= 5.0 -> "IN TUNE"
                        c < 0 -> "FLAT"
                        else -> "SHARP"
                    }
                    "$sign${String.format(Locale.US, "%.1f", c)} CENTS  /  $status"
                }
                state.isListening -> "PLAY A STRING"
                permissionDenied -> "MIC PERMISSION DENIED"
                else -> "MIC OFF — TAP START"
            }

            Text(
                text = centsText,
                fontFamily = MonoFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = readoutColor,
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Hard-edged analog cents meter bar (-50 .. 0 .. +50)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .border(1.5.dp, readoutColor),
            ) {
                val w = size.width
                val h = size.height
                val midX = w / 2f

                // Scale ticks
                for (i in -5..5) {
                    val tx = midX + (i / 5f) * (w * 0.44f)
                    val tickH = if (i == 0) h else if (abs(i) == 5) h * 0.6f else h * 0.35f
                    drawLine(
                        color = readoutColor.copy(alpha = if (i == 0) 1f else 0.45f),
                        start = Offset(tx, h - tickH),
                        end = Offset(tx, h),
                        strokeWidth = if (i == 0) 4f else 2f,
                    )
                }

                // Needle bar driven by real pitch cents
                if (reading != null) {
                    val clamped = (reading.centsOff / 50.0).coerceIn(-1.0, 1.0).toFloat()
                    val nx = midX + clamped * (w * 0.44f)
                    drawLine(
                        color = if (isInTune) readoutColor else edition.accent,
                        start = Offset(nx, 2f),
                        end = Offset(nx, h - 2f),
                        strokeWidth = 10f,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = reading?.let { "${String.format(Locale.US, "%.1f", it.frequencyHz)} Hz" } ?: "— Hz",
                    fontFamily = MonoFamily,
                    fontSize = 12.sp,
                    color = readoutMuted,
                )
                Text(
                    text = "TARGET: ${state.lockedString?.label ?: reading?.targetString?.label ?: "AUTO"}",
                    fontFamily = MonoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = readoutColor,
                )
                Text(
                    text = reading?.let { "CONF ${(it.confidence * 100).toInt()}%" } ?: "CONF —",
                    fontFamily = MonoFamily,
                    fontSize = 12.sp,
                    color = readoutMuted,
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = edition.ink)

        // String lock selector (AUTO + 6 strings)
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "STRINGS (TAP TO LOCK)",
                    fontFamily = MonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = edition.mutedInk,
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .border(1.dp, if (state.lockedString == null) edition.accent else edition.hairline)
                        .background(if (state.lockedString == null) edition.accent else edition.paper)
                        .clickable { onClearLock() }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "AUTO",
                        fontFamily = MonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.lockedString == null) edition.onAccent else edition.ink,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.tuning.strings.forEach { target ->
                    val isLocked = state.lockedString?.index == target.index
                    val isDetected = state.lockedString == null && reading?.targetString?.index == target.index
                    val bg = when {
                        isLocked -> edition.ink
                        isDetected -> edition.accent
                        else -> edition.paper
                    }
                    val fg = when {
                        isLocked -> edition.paper
                        isDetected -> edition.onAccent
                        else -> edition.ink
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .border(1.dp, if (isLocked || isDetected) bg else edition.hairline)
                            .background(bg)
                            .clickable { onToggleLockString(target) }
                            .testTag("tuner_string_${target.index}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            target.label,
                            fontFamily = MonoFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                        )
                        Text(
                            "${target.index}",
                            fontFamily = MonoFamily,
                            fontSize = 10.sp,
                            color = fg.copy(alpha = 0.7f),
                        )
                    }
                }
            }
        }

        if (permissionDenied) {
            Text(
                text = "Microphone access was denied. Enable Microphone in system settings to tune with live audio. No simulated input is shown.",
                fontFamily = GroteskFamily,
                fontSize = 13.sp,
                color = edition.accentText,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("tuner_permission_denied_text"),
            )
        }
        if (state.errorMessage != null) {
            Text(
                text = state.errorMessage,
                fontFamily = GroteskFamily,
                fontSize = 13.sp,
                color = edition.accentText,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        // Primary Start / Stop Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .heightIn(min = 56.dp)
                .background(if (state.isListening) edition.ink else edition.accent)
                .clickable {
                    if (state.isListening) onStop() else requestAndStart()
                }
                .testTag("tuner_toggle_button"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (state.isListening) "STOP TUNER" else "START TUNER",
                fontFamily = GroteskFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.2.sp,
                color = if (state.isListening) edition.paper else edition.onAccent,
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}
