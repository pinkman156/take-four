package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.audio.RiffPlayerState
import com.example.audio.WavUtils
import com.example.data.model.RiffEntity
import com.example.data.model.SongEntity
import com.example.ui.components.TakeFourMasthead
import com.example.ui.theme.AntonDisplayFamily
import com.example.ui.theme.GroteskFamily
import com.example.ui.theme.LocalTakeFourEdition
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.TakeFourShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private enum class RiffFilter(val label: String) {
    ALL("ALL"),
    CLIPS("CLIPS"),
    TAKES("TAKES"),
    LINKED("LINKED"),
    STANDALONE("STANDALONE"),
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", m, s)
}

@Composable
fun RiffsScreen(
    riffs: List<RiffEntity>,
    allSongs: List<SongEntity>,
    playerState: RiffPlayerState,
    onOpenAppearance: () -> Unit,
    onTogglePlay: (riff: RiffEntity, loopEnabled: Boolean, aMs: Long, bMs: Long) -> Unit,
    onUpdateLoop: (enabled: Boolean, aMs: Long, bMs: Long) -> Unit,
    onUpdateRiff: (riff: RiffEntity, title: String, tagsCsv: String, songId: Long?) -> Unit,
    onTrimRiff: (riff: RiffEntity, startMs: Long, endMs: Long) -> Unit,
    onCheckAudioProtected: suspend (RiffEntity) -> Boolean,
    onDeleteRiff: (RiffEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val edition = LocalTakeFourEdition.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val songTitles = remember(allSongs) { allSongs.associate { it.id to it.title } }

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(RiffFilter.ALL) }
    var editingRiff by remember { mutableStateOf<RiffEntity?>(null) }
    var trimmingRiff by remember { mutableStateOf<RiffEntity?>(null) }
    var deletingRiff by remember { mutableStateOf<RiffEntity?>(null) }
    var deletingIsProtected by remember { mutableStateOf(false) }
    var selectedRiffId by remember { mutableStateOf<Long?>(null) }

    val filtered = remember(riffs, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        riffs.filter { riff ->
            val matchesFilter = when (activeFilter) {
                RiffFilter.ALL -> true
                RiffFilter.CLIPS -> riff.isClip
                RiffFilter.TAKES -> !riff.isClip
                RiffFilter.LINKED -> riff.songId != null
                RiffFilter.STANDALONE -> riff.songId == null
            }
            val matchesQ = q.isEmpty() ||
                riff.title.lowercase().contains(q) ||
                riff.tagsCsv.lowercase().contains(q) ||
                (riff.songId?.let { songTitles[it]?.lowercase()?.contains(q) } == true)
            matchesFilter && matchesQ
        }
    }

    fun exportRiff(riff: RiffEntity) {
        val file = File(riff.filePath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, riff.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Export ${riff.title}"))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(edition.paper),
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
                text = "RIFFS",
                fontFamily = AntonDisplayFamily,
                fontSize = 64.sp,
                lineHeight = 60.sp,
                letterSpacing = (-1.5).sp,
                color = edition.ink,
            )
            Text(
                text = "${filtered.size} SAVED",
                fontFamily = MonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = edition.mutedInk,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        HorizontalDivider(thickness = 1.5.dp, color = edition.ink)

        // Search input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search riffs, tags, or songs…", fontFamily = GroteskFamily) },
            singleLine = true,
            shape = TakeFourShapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("riffs_search_input"),
        )

        // Filter strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            RiffFilter.entries.forEach { f ->
                val selected = activeFilter == f
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .border(1.dp, if (selected) edition.accent else edition.hairline)
                        .background(if (selected) edition.accent else edition.paper)
                        .clickable { activeFilter = f }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        f.label,
                        fontFamily = MonoFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) edition.onAccent else edition.ink,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(thickness = 1.dp, color = edition.hairline)

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text("NO RIFFS YET", fontFamily = AntonDisplayFamily, fontSize = 30.sp, color = edition.ink)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Record a take in Record or tap Mark Riff while playing to save 20-second ideas here.",
                            fontFamily = GroteskFamily,
                            fontSize = 14.sp,
                            color = edition.mutedInk,
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { riff ->
                    val isPlayingThis = playerState.playingRiffId == riff.id && playerState.isPlaying
                    val isExpanded = selectedRiffId == riff.id || isPlayingThis
                    var loopEnabled by remember(riff.id) { mutableStateOf(false) }
                    var loopRange by remember(riff.id) { mutableStateOf(0f..riff.durationMs.toFloat().coerceAtLeast(1000f)) }

                    val bg = if (isPlayingThis) edition.accent else edition.paper
                    val fg = if (isPlayingThis) edition.onAccent else edition.ink
                    val muted = if (isPlayingThis) edition.onAccent.copy(alpha = 0.8f) else edition.mutedInk

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bg)
                            .clickable { selectedRiffId = if (selectedRiffId == riff.id) null else riff.id }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    onTogglePlay(
                                        riff,
                                        loopEnabled,
                                        loopRange.start.toLong(),
                                        loopRange.endInclusive.toLong(),
                                    )
                                },
                                modifier = Modifier.testTag("riff_play_${riff.id}"),
                            ) {
                                Icon(
                                    imageVector = if (isPlayingThis) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                    contentDescription = if (isPlayingThis) "Pause riff" else "Play riff",
                                    tint = fg,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = riff.title,
                                    fontFamily = GroteskFamily,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = fg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val linkedSong = riff.songId?.let { songTitles[it] }
                                val meta = buildList {
                                    add(if (riff.isClip) "CLIP" else "TAKE")
                                    add(formatDuration(riff.durationMs))
                                    if (linkedSong != null) add(linkedSong)
                                    if (riff.tags.isNotEmpty()) add(riff.tags.joinToString(", #", prefix = "#"))
                                }.joinToString(" / ")
                                Text(
                                    text = meta,
                                    fontFamily = MonoFamily,
                                    fontSize = 11.sp,
                                    color = muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (isExpanded) {
                            Spacer(modifier = Modifier.height(8.dp))
                            var peaks by remember(riff.filePath) { mutableStateOf<List<Float>>(emptyList()) }
                            LaunchedEffect(riff.filePath) {
                                peaks = withContext(Dispatchers.IO) {
                                    WavUtils.extractWaveformPeaks(File(riff.filePath), barCount = 48)
                                }
                            }
                            // Static waveform preview with playback head
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .border(1.dp, fg.copy(alpha = 0.5f)),
                            ) {
                                val w = size.width
                                val h = size.height
                                val mid = h / 2f
                                if (peaks.isNotEmpty()) {
                                    val step = w / peaks.size
                                    peaks.forEachIndexed { idx, amp ->
                                        val x = idx * step + step * 0.5f
                                        val half = (amp * h * 0.44f).coerceAtLeast(2f)
                                        drawLine(fg.copy(alpha = 0.75f), Offset(x, mid - half), Offset(x, mid + half), strokeWidth = (step * 0.6f).coerceAtLeast(2f))
                                    }
                                }
                                if (isPlayingThis && playerState.durationMs > 0L) {
                                    val frac = (playerState.positionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
                                    drawLine(fg, Offset(frac * w, 0f), Offset(frac * w, h), strokeWidth = 4f)
                                }
                            }

                            // A/B Loop controls
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            loopEnabled = !loopEnabled
                                            if (isPlayingThis) {
                                                onUpdateLoop(loopEnabled, loopRange.start.toLong(), loopRange.endInclusive.toLong())
                                            }
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Outlined.Repeat, contentDescription = "Toggle A/B loop", tint = fg, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (loopEnabled) "A/B LOOP ON" else "A/B LOOP OFF",
                                        fontFamily = MonoFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = fg,
                                    )
                                }
                                Text(
                                    "${formatDuration(loopRange.start.toLong())} – ${formatDuration(loopRange.endInclusive.toLong())}",
                                    fontFamily = MonoFamily,
                                    fontSize = 11.sp,
                                    color = muted,
                                )
                            }
                            if (loopEnabled && riff.durationMs > 500L) {
                                RangeSlider(
                                    value = loopRange,
                                    onValueChange = { newRange ->
                                        loopRange = newRange
                                        if (isPlayingThis) {
                                            onUpdateLoop(true, newRange.start.toLong(), newRange.endInclusive.toLong())
                                        }
                                    },
                                    valueRange = 0f..riff.durationMs.toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = fg,
                                        activeTrackColor = fg,
                                        inactiveTrackColor = fg.copy(alpha = 0.25f),
                                    ),
                                )
                            }

                            // Action row: Edit/Tags, Trim, Export, Delete
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start,
                            ) {
                                IconButton(onClick = { editingRiff = riff }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Rename and tags", tint = fg, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { trimmingRiff = riff }) {
                                    Icon(Icons.Outlined.ContentCut, contentDescription = "Trim clip", tint = fg, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { exportRiff(riff) }) {
                                    Icon(Icons.Outlined.Share, contentDescription = "Export riff WAV", tint = fg, modifier = Modifier.size(20.dp))
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            deletingIsProtected = onCheckAudioProtected(riff)
                                            deletingRiff = riff
                                        }
                                    },
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete riff", tint = fg, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = edition.hairline)
                }
            }
        }
    }

    // Rename / Edit Tags / Link Song Dialog
    if (editingRiff != null) {
        val target = editingRiff!!
        var title by remember(target) { mutableStateOf(target.title) }
        var tags by remember(target) { mutableStateOf(target.tagsCsv) }
        var linkedSongId by remember(target) { mutableStateOf(target.songId) }

        AlertDialog(
            onDismissRequest = { editingRiff = null },
            shape = TakeFourShapes.medium,
            containerColor = edition.paper,
            title = { Text("Edit riff", fontFamily = GroteskFamily, fontWeight = FontWeight.Bold, color = edition.ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags (comma separated)") }, singleLine = true)
                    Text("Song link:", fontFamily = MonoFamily, fontSize = 11.sp, color = edition.mutedInk)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .border(1.dp, edition.ink)
                                .background(if (linkedSongId == null) edition.accent else edition.paper)
                                .clickable { linkedSongId = null }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("None", fontSize = 12.sp, color = if (linkedSongId == null) edition.onAccent else edition.ink)
                        }
                        allSongs.forEach { s ->
                            val picked = linkedSongId == s.id
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .border(1.dp, edition.ink)
                                    .background(if (picked) edition.accent else edition.paper)
                                    .clickable { linkedSongId = s.id }
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(s.title, fontSize = 12.sp, color = if (picked) edition.onAccent else edition.ink)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateRiff(target, title, tags, linkedSongId)
                        editingRiff = null
                    },
                ) { Text("SAVE", color = edition.accentText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editingRiff = null }) { Text("CANCEL", color = edition.ink) }
            },
        )
    }

    // Trim dialog (non-destructive new WAV clip)
    if (trimmingRiff != null) {
        val target = trimmingRiff!!
        val maxMs = target.durationMs.toFloat().coerceAtLeast(1000f)
        var range by remember(target) { mutableStateOf(0f..maxMs) }

        AlertDialog(
            onDismissRequest = { trimmingRiff = null },
            shape = TakeFourShapes.medium,
            containerColor = edition.paper,
            title = { Text("Trim as new clip", fontFamily = GroteskFamily, fontWeight = FontWeight.Bold, color = edition.ink) },
            text = {
                Column {
                    Text(
                        "${formatDuration(range.start.toLong())} – ${formatDuration(range.endInclusive.toLong())}",
                        fontFamily = MonoFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = edition.ink,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    RangeSlider(
                        value = range,
                        onValueChange = { range = it },
                        valueRange = 0f..maxMs,
                        colors = SliderDefaults.colors(
                            thumbColor = edition.accent,
                            activeTrackColor = edition.ink,
                        ),
                    )
                    Text(
                        "Saves a new trimmed WAV clip without modifying the original take.",
                        fontFamily = GroteskFamily,
                        fontSize = 12.sp,
                        color = edition.mutedInk,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onTrimRiff(target, range.start.toLong(), range.endInclusive.toLong())
                        trimmingRiff = null
                    },
                ) { Text("SAVE CLIP", color = edition.accentText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { trimmingRiff = null }) { Text("CANCEL", color = edition.ink) }
            },
        )
    }

    // Confirmed deletion dialog with protected-audio notice
    if (deletingRiff != null) {
        val target = deletingRiff!!
        AlertDialog(
            onDismissRequest = { deletingRiff = null },
            shape = TakeFourShapes.medium,
            containerColor = edition.paper,
            title = { Text("Delete \"${target.title}\"?", fontFamily = GroteskFamily, fontWeight = FontWeight.Bold, color = edition.ink) },
            text = {
                Text(
                    if (deletingIsProtected) {
                        "Another riff clip references this recording. Only this list entry will be removed; the audio file will be kept safe."
                    } else {
                        "This removes the entry and permanently deletes its local WAV file."
                    },
                    color = edition.mutedInk,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRiff(target)
                        deletingRiff = null
                    },
                ) { Text("DELETE", color = edition.accentText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingRiff = null }) { Text("CANCEL", color = edition.ink) }
            },
        )
    }
}
