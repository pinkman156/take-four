package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.MetronomeState
import com.example.audio.RecordPhase
import com.example.audio.RecorderState
import com.example.data.DemoContent
import com.example.data.model.ChordRow
import com.example.data.model.SetlistSongRow
import com.example.data.model.SongEntity
import com.example.domain.ChordProParser
import com.example.domain.ChordTransposer
import com.example.ui.components.HalftoneFretboardStrip
import com.example.ui.components.NavClickIcon
import com.example.ui.components.NavRecordIcon
import com.example.ui.theme.AntonDisplayFamily
import com.example.ui.theme.GroteskFamily
import com.example.ui.theme.LocalTakeFourEdition
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.TakeFourEdition
import com.example.ui.theme.TakeFourTheme
import kotlinx.coroutines.delay

private sealed class PlayListItem {
    data class SectionHeader(val sectionIndex: Int, val name: String) : PlayListItem()
    data class RowItem(
        val globalRowIndex: Int,
        val sectionIndex: Int,
        val row: ChordRow,
    ) : PlayListItem()
}

/**
 * Full-screen dark stage Performance view matching Page 5 right reference.
 * Keeps blue on black for Bootleg performance mode.
 */
@Composable
fun PlayScreen(
    song: SongEntity,
    setlistName: String,
    setlistRows: List<SetlistSongRow>,
    showLyrics: Boolean,
    fontScale: Float,
    keepAwake: Boolean,
    metronomeState: MetronomeState,
    recorderState: RecorderState,
    onBack: () -> Unit,
    onNextSong: (SongEntity) -> Unit,
    onToggleShowLyrics: (Boolean) -> Unit,
    onSetFontScale: (Float) -> Unit,
    onSetKeepAwake: (Boolean) -> Unit,
    onToggleMetronome: (bpm: Int, beatsPerBar: Int) -> Unit,
    onToggleRecord: (SongEntity) -> Unit,
    onEditSong: (SongEntity) -> Unit,
    onLoadScrollPosition: suspend (Long) -> Int,
    onSaveScrollPosition: (Long, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val edition = LocalTakeFourEdition.current
    val bg = edition.stageBg
    val fg = edition.stageInk
    val accent = edition.stageAccent
    val onAccent = edition.stageOnAccent
    val muted = edition.stageMutedInk
    val hairline = edition.stageHairline

    val view = LocalView.current
    DisposableEffect(keepAwake) {
        val prev = view.keepScreenOn
        view.keepScreenOn = keepAwake
        onDispose { view.keepScreenOn = prev }
    }

    BackHandler(onBack = onBack)

    // Compute real index and next song from the current setlist order!
    val realIdx = setlistRows.indexOfFirst { it.song.id == song.id }.coerceAtLeast(0)
    val totalCount = setlistRows.size.coerceAtLeast(1)
    val nextEntry = if (realIdx + 1 < setlistRows.size) setlistRows[realIdx + 1] else null

    val parsed = remember(song.id, song.rawContent) { ChordProParser.parse(song.rawContent) }
    val listItems = remember(parsed) {
        buildList {
            var globalRow = 0
            parsed.sections.forEachIndexed { secIdx, sec ->
                add(PlayListItem.SectionHeader(secIdx, sec.name))
                sec.rows.forEach { row ->
                    add(PlayListItem.RowItem(globalRow, secIdx, row))
                    globalRow++
                }
            }
        }
    }
    val rowItemsOnly = remember(listItems) { listItems.filterIsInstance<PlayListItem.RowItem>() }

    var transposeSemitones by remember(song.id) { mutableIntStateOf(0) }
    var activeRowIdx by remember(song.id) { mutableIntStateOf(if (rowItemsOnly.size > 1) 0 else 0) }
    var activeChordIdx by remember(song.id) { mutableIntStateOf(0) }
    var loopedSectionIdx by remember(song.id) { mutableStateOf<Int?>(null) }
    var isPlayingScroll by remember(song.id) { mutableStateOf(false) }
    var scrollSpeed by remember { mutableFloatStateOf(1.0f) }
    var menuExpanded by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    // Restore scroll position per song on entry
    LaunchedEffect(song.id) {
        val savedRow = onLoadScrollPosition(song.id)
        if (savedRow > 0 && savedRow < listItems.size) {
            listState.scrollToItem(savedRow)
        }
    }

    // Save scroll position when leaving or changing song
    DisposableEffect(song.id) {
        onDispose {
            onSaveScrollPosition(song.id, listState.firstVisibleItemIndex)
        }
    }

    // Timed auto-advance driven by song BPM & speed multiplier (paused for untimed songs unless user taps!)
    val songBpm = song.bpm
    LaunchedEffect(isPlayingScroll, songBpm, scrollSpeed, activeRowIdx, activeChordIdx, loopedSectionIdx, rowItemsOnly) {
        if (!isPlayingScroll || songBpm == null || rowItemsOnly.isEmpty()) return@LaunchedEffect
        val msPerBeat = (60_000.0 / songBpm.toDouble()) / scrollSpeed.toDouble()
        val currentRow = rowItemsOnly.getOrNull(activeRowIdx) ?: return@LaunchedEffect
        val chordsCount = currentRow.row.slots.size.coerceAtLeast(1)
        val beatsPerChord = (song.beatsPerBar.toDouble() / chordsCount.toDouble()).coerceAtLeast(0.5)
        delay((msPerBeat * beatsPerChord).toLong().coerceAtLeast(250L))

        val nextChord = activeChordIdx + 1
        if (nextChord < chordsCount) {
            activeChordIdx = nextChord
        } else {
            activeChordIdx = 0
            val loopSec = loopedSectionIdx
            if (loopSec != null) {
                val secRows = rowItemsOnly.filter { it.sectionIndex == loopSec }
                val posInSec = secRows.indexOfFirst { it.globalRowIndex == activeRowIdx }
                activeRowIdx = if (posInSec >= 0 && posInSec + 1 < secRows.size) {
                    secRows[posInSec + 1].globalRowIndex
                } else {
                    secRows.firstOrNull()?.globalRowIndex ?: activeRowIdx
                }
            } else if (activeRowIdx + 1 < rowItemsOnly.size) {
                activeRowIdx++
            } else {
                isPlayingScroll = false
            }
            val listPos = listItems.indexOfFirst { it is PlayListItem.RowItem && it.globalRowIndex == activeRowIdx }
            if (listPos >= 0) {
                listState.animateScrollToItem((listPos - 1).coerceAtLeast(0))
            }
        }
    }

    fun manualAdvanceChord() {
        val currentRow = rowItemsOnly.getOrNull(activeRowIdx) ?: return
        if (activeChordIdx + 1 < currentRow.row.slots.size) {
            activeChordIdx++
        } else {
            activeChordIdx = 0
            val loopSec = loopedSectionIdx
            if (loopSec != null) {
                val secRows = rowItemsOnly.filter { it.sectionIndex == loopSec }
                val pos = secRows.indexOfFirst { it.globalRowIndex == activeRowIdx }
                activeRowIdx = if (pos >= 0 && pos + 1 < secRows.size) {
                    secRows[pos + 1].globalRowIndex
                } else {
                    secRows.firstOrNull()?.globalRowIndex ?: 0
                }
            } else {
                activeRowIdx = (activeRowIdx + 1) % rowItemsOnly.size.coerceAtLeast(1)
            }
        }
    }

    val isRecordingThisSong = recorderState.phase != RecordPhase.IDLE

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(bg)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        // Top navigation bar: <- SETLIST    01 / 06    ...
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onBack)
                    .testTag("play_back_button")
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.back_cd),
                    tint = fg,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = setlistName.uppercase().ifBlank { "SETLIST" },
                    fontFamily = GroteskFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = fg,
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "${(realIdx + 1).toString().padStart(2, '0')} / ${totalCount.toString().padStart(2, '0')}",
                fontFamily = MonoFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = fg,
                modifier = Modifier.testTag("play_song_index"),
            )

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("play_options_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = stringResource(R.string.more_options_cd),
                        tint = fg,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = bg,
                    modifier = Modifier.border(1.dp, hairline),
                ) {
                    DropdownMenuItem(
                        text = { Text("Transpose +1 (${if (transposeSemitones >= 0) "+$transposeSemitones" else "$transposeSemitones"})", color = fg) },
                        onClick = { transposeSemitones = (transposeSemitones + 1).coerceAtMost(11) },
                    )
                    DropdownMenuItem(
                        text = { Text("Transpose −1", color = fg) },
                        onClick = { transposeSemitones = (transposeSemitones - 1).coerceAtLeast(-11) },
                    )
                    if (transposeSemitones != 0) {
                        DropdownMenuItem(
                            text = { Text("Reset transpose", color = accent) },
                            onClick = { transposeSemitones = 0; menuExpanded = false },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(if (showLyrics) "Hide lyrics" else "Show lyrics", color = fg) },
                        onClick = { onToggleShowLyrics(!showLyrics); menuExpanded = false },
                    )
                    DropdownMenuItem(
                        text = { Text("Larger chords", color = fg) },
                        onClick = { onSetFontScale((fontScale + 0.12f).coerceAtMost(1.45f)) },
                    )
                    DropdownMenuItem(
                        text = { Text("Smaller chords", color = fg) },
                        onClick = { onSetFontScale((fontScale - 0.12f).coerceAtLeast(0.8f)) },
                    )
                    DropdownMenuItem(
                        text = { Text(if (keepAwake) "Keep awake: ON" else "Keep awake: OFF", color = fg) },
                        onClick = { onSetKeepAwake(!keepAwake); menuExpanded = false },
                    )
                    DropdownMenuItem(
                        text = { Text("Edit song chart", color = fg) },
                        onClick = { onEditSong(song); menuExpanded = false },
                    )
                }
            }
        }

        // Compact poster header: Huge SONG TITLE + angled halftone fretboard strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .padding(start = 16.dp)
                .clipToBounds(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = song.title.uppercase(),
                fontFamily = AntonDisplayFamily,
                fontSize = 52.sp,
                lineHeight = 50.sp,
                letterSpacing = (-1.2).sp,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            HalftoneFretboardStrip(
                accent = accent,
                paperCutout = bg,
                modifier = Modifier
                    .weight(0.9f)
                    .height(80.dp),
            )
        }

        // Metadata line: CAPO 2 / 76 BPM / 4/4 (+ Transpose badge when active)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val metaParts = buildList {
                if (song.capo > 0) add("CAPO ${song.capo}") else add(song.tuning.uppercase())
                add(song.bpm?.let { "$it BPM" } ?: "UNTIMED")
                add("${song.beatsPerBar}/4")
                if (transposeSemitones != 0) add("${if (transposeSemitones > 0) "+" else ""}$transposeSemitones ST")
            }
            Text(
                text = metaParts.joinToString("  /  "),
                fontFamily = MonoFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.8.sp,
                color = fg,
            )
            if (song.bpm != null && isPlayingScroll) {
                Text(
                    text = "${scrollSpeed}×",
                    fontFamily = MonoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier
                        .clickable {
                            scrollSpeed = when (scrollSpeed) {
                                0.5f -> 1.0f
                                1.0f -> 1.5f
                                1.5f -> 2.0f
                                else -> 0.5f
                            }
                        }
                        .padding(horizontal = 6.dp),
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = hairline)

        // Chord Chart Scroll Area
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            if (listItems.isEmpty()) {
                item {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text("NO CHORDS YET", fontFamily = AntonDisplayFamily, fontSize = 28.sp, color = fg)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Tap ⋯ then Edit song chart to paste ChordPro or plain text chords.",
                            fontFamily = GroteskFamily,
                            fontSize = 15.sp,
                            color = muted,
                        )
                    }
                }
            } else {
                itemsIndexed(listItems) { _, item ->
                    when (item) {
                        is PlayListItem.SectionHeader -> {
                            val isLooped = loopedSectionIdx == item.sectionIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item.name,
                                    fontFamily = MonoFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                    color = if (isLooped) accent else fg,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(
                                    onClick = {
                                        loopedSectionIdx = if (isLooped) null else item.sectionIndex
                                        if (!isLooped) {
                                            val firstInSec = rowItemsOnly.firstOrNull { it.sectionIndex == item.sectionIndex }
                                            if (firstInSec != null) {
                                                activeRowIdx = firstInSec.globalRowIndex
                                                activeChordIdx = 0
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("loop_section_${item.sectionIndex}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Repeat,
                                        contentDescription = "Loop ${item.name} section",
                                        tint = if (isLooped) accent else muted,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                if (isLooped) {
                                    Text(
                                        text = "LOOPING",
                                        fontFamily = MonoFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                    )
                                }
                            }
                        }

                        is PlayListItem.RowItem -> {
                            val isActiveRow = item.globalRowIndex == activeRowIdx
                            val rowBg = if (isActiveRow) accent else bg
                            val rowFg = if (isActiveRow) onAccent else fg
                            val chordFontSize = (32f * fontScale).sp
                            val lyricFontSize = (13f * fontScale).sp

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .clickable {
                                        if (isActiveRow) {
                                            manualAdvanceChord()
                                        } else {
                                            activeRowIdx = item.globalRowIndex
                                            activeChordIdx = 0
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    item.row.slots.forEachIndexed { slotIdx, slot ->
                                        val isCurrentChord = isActiveRow && slotIdx == activeChordIdx && slot.chord.isNotBlank()
                                        val displayChord = ChordTransposer.transposeChord(slot.chord, transposeSemitones)
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            if (displayChord.isNotBlank()) {
                                                Text(
                                                    text = displayChord,
                                                    fontFamily = GroteskFamily,
                                                    fontSize = chordFontSize,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    letterSpacing = (-0.5).sp,
                                                    color = rowFg,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                                if (isCurrentChord) {
                                                    Spacer(modifier = Modifier.height(3.dp))
                                                    Box(
                                                        modifier = Modifier
                                                            .width(42.dp)
                                                            .height(4.dp)
                                                            .background(rowFg),
                                                    )
                                                }
                                            }
                                            if (showLyrics && slot.lyricSegment.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = slot.lyricSegment,
                                                    fontFamily = GroteskFamily,
                                                    fontSize = lyricFontSize,
                                                    color = rowFg.copy(alpha = 0.85f),
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Untimed hint if BPM missing
        if (song.bpm == null) {
            Text(
                text = "UNTIMED SONG — tap any row or chord to advance manually",
                fontFamily = MonoFamily,
                fontSize = 11.sp,
                color = muted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
            )
        }

        // Bottom Performance Transport Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(bg)
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            HorizontalDivider(thickness = 1.dp, color = hairline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Click / Metronome button
                Column(
                    modifier = Modifier
                        .size(width = 72.dp, height = 56.dp)
                        .clickable {
                            onToggleMetronome(song.bpm ?: metronomeState.bpm, song.beatsPerBar)
                        }
                        .testTag("play_click_button"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    NavClickIcon(
                        color = if (metronomeState.isPlaying) accent else fg,
                        iconSize = 28.dp,
                    )
                    if (metronomeState.isPlaying) {
                        Text(
                            "Beat ${metronomeState.currentBeat}",
                            fontFamily = MonoFamily,
                            fontSize = 10.sp,
                            color = accent,
                        )
                    }
                }

                // Auto-scroll Play/Pause button
                Column(
                    modifier = Modifier
                        .heightIn(min = 56.dp)
                        .clickable {
                            if (song.bpm == null) {
                                manualAdvanceChord()
                            } else {
                                isPlayingScroll = !isPlayingScroll
                            }
                        }
                        .testTag("play_autoscroll_button")
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (isPlayingScroll) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = stringResource(R.string.auto_scroll),
                        tint = if (isPlayingScroll) accent else fg,
                        modifier = Modifier.size(34.dp),
                    )
                    Text(
                        text = if (song.bpm == null) "Next chord" else stringResource(R.string.auto_scroll),
                        fontFamily = GroteskFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = fg,
                    )
                }

                // Record button
                Column(
                    modifier = Modifier
                        .size(width = 72.dp, height = 56.dp)
                        .clickable { onToggleRecord(song) }
                        .testTag("play_record_button"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    NavRecordIcon(
                        color = if (isRecordingThisSong) accent else fg,
                        iconSize = 28.dp,
                    )
                    if (isRecordingThisSong) {
                        Text("REC", fontFamily = MonoFamily, fontSize = 10.sp, color = accent, fontWeight = FontWeight.Bold)
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = hairline)

            // NEXT Song bar computed from REAL setlist order
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(enabled = nextEntry != null) {
                        if (nextEntry != null) onNextSong(nextEntry.song)
                    }
                    .testTag("play_next_song_button")
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.next_song_label),
                    fontFamily = MonoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = if (nextEntry != null) fg else muted,
                )
                Spacer(modifier = Modifier.width(16.dp))
                if (nextEntry != null) {
                    Text(
                        text = (realIdx + 2).toString().padStart(2, '0'),
                        fontFamily = MonoFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = nextEntry.song.title,
                        fontFamily = GroteskFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = "Next song",
                        tint = fg,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Text(
                        text = "End of setlist",
                        fontFamily = GroteskFamily,
                        fontSize = 15.sp,
                        color = muted,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844, name = "Play Bootleg")
@Composable
fun PlayScreenPreview() {
    val demo = DemoContent.demoSongs().mapIndexed { idx, s ->
        SetlistSongRow(idx.toLong() + 1, 1L, idx, s.copy(id = idx.toLong() + 1))
    }
    TakeFourTheme(edition = TakeFourEdition.BOOTLEG, forceDarkSystemBars = true) {
        PlayScreen(
            song = demo[0].song,
            setlistName = "Tonight",
            setlistRows = demo,
            showLyrics = false,
            fontScale = 1.0f,
            keepAwake = true,
            metronomeState = MetronomeState(),
            recorderState = RecorderState(),
            onBack = {},
            onNextSong = {},
            onToggleShowLyrics = {},
            onSetFontScale = {},
            onSetKeepAwake = {},
            onToggleMetronome = { _, _ -> },
            onToggleRecord = {},
            onEditSong = {},
            onLoadScrollPosition = { 0 },
            onSaveScrollPosition = { _, _ -> },
        )
    }
}
