package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.MetronomeState
import com.example.audio.TempoMath
import com.example.ui.components.TakeFourMasthead
import com.example.ui.theme.AntonDisplayFamily
import com.example.ui.theme.GroteskFamily
import com.example.ui.theme.LocalTakeFourEdition
import com.example.ui.theme.MonoFamily

@Composable
fun ClickScreen(
    state: MetronomeState,
    onOpenAppearance: () -> Unit,
    onTogglePlay: () -> Unit,
    onSetBpm: (Int) -> Unit,
    onNudgeBpm: (Int) -> Unit,
    onTapTempo: () -> Unit,
    onSetBeatsPerBar: (Int) -> Unit,
    onToggleAccent: () -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val edition = LocalTakeFourEdition.current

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
                text = "CLICK",
                fontFamily = AntonDisplayFamily,
                fontSize = 64.sp,
                lineHeight = 60.sp,
                letterSpacing = (-1.5).sp,
                color = edition.ink,
            )
            Text(
                text = "SAMPLE-CLOCK",
                fontFamily = MonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = edition.mutedInk,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        HorizontalDivider(thickness = 1.5.dp, color = edition.ink)

        // Big tabular BPM stage
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = state.bpm.toString(),
                fontFamily = AntonDisplayFamily,
                fontSize = 108.sp,
                lineHeight = 96.sp,
                color = edition.ink,
                modifier = Modifier.testTag("click_bpm_display"),
            )
            Text(
                text = "BPM  /  ${state.beatsPerBar}/4" + if (state.isMuted) "  /  MUTED" else "",
                fontFamily = MonoFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = if (state.isMuted) edition.accentText else edition.mutedInk,
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Beat visual indicator strip (hard-edged blocks lighting on real sample-clock callbacks)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (b in 1..state.beatsPerBar) {
                    val active = state.isPlaying && state.currentBeat == b
                    val isOne = b == 1 && state.accentFirstBeat
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(if (isOne) 48.dp else 40.dp)
                            .align(Alignment.Bottom)
                            .border(1.5.dp, if (active) edition.accent else edition.ink)
                            .background(if (active) edition.accent else edition.paper),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$b",
                            fontFamily = MonoFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) edition.onAccent else edition.ink,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // BPM slider (30..240)
            Slider(
                value = state.bpm.toFloat(),
                onValueChange = { onSetBpm(it.toInt()) },
                valueRange = TempoMath.MIN_BPM.toFloat()..TempoMath.MAX_BPM.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = edition.accent,
                    activeTrackColor = edition.ink,
                    inactiveTrackColor = edition.hairline,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            // Fine nudge buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(-5 to "−5", -1 to "−1", 1 to "+1", 5 to "+5").forEach { (delta, label) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .border(1.dp, edition.ink)
                            .clickable { onNudgeBpm(delta) }
                            .testTag("click_nudge_$label"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontFamily = MonoFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = edition.ink,
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = edition.hairline)

        // Beats per bar selector
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "BEATS PER BAR",
                fontFamily = MonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = edition.mutedInk,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(2, 3, 4, 5, 6, 7).forEach { beats ->
                    val selected = state.beatsPerBar == beats
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .border(1.dp, if (selected) edition.accent else edition.hairline)
                            .background(if (selected) edition.accent else edition.paper)
                            .clickable { onSetBeatsPerBar(beats) }
                            .testTag("click_beats_$beats"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "$beats",
                            fontFamily = MonoFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) edition.onAccent else edition.ink,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Accent & Mute toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .border(1.dp, edition.ink)
                        .background(if (state.accentFirstBeat) edition.ink else edition.paper)
                        .clickable { onToggleAccent() }
                        .testTag("click_accent_toggle"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (state.accentFirstBeat) "ACCENT 1: ON" else "ACCENT 1: OFF",
                        fontFamily = MonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.accentFirstBeat) edition.paper else edition.ink,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .border(1.dp, edition.ink)
                        .background(if (state.isMuted) edition.accent else edition.paper)
                        .clickable { onToggleMute() }
                        .testTag("click_mute_toggle"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (state.isMuted) "MUTED" else "SOUND: ON",
                        fontFamily = MonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.isMuted) edition.onAccent else edition.ink,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Tap Tempo + Start/Stop
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 58.dp)
                        .border(1.5.dp, edition.ink)
                        .clickable { onTapTempo() }
                        .testTag("click_tap_tempo_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "TAP TEMPO",
                        fontFamily = GroteskFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        color = edition.ink,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 58.dp)
                        .background(if (state.isPlaying) edition.ink else edition.accent)
                        .clickable { onTogglePlay() }
                        .testTag("click_play_stop_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (state.isPlaying) "STOP" else "START",
                        fontFamily = GroteskFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp,
                        color = if (state.isPlaying) edition.paper else edition.onAccent,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}
