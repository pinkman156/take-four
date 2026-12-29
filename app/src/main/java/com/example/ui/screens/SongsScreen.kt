package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlaylistRemove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DemoContent
import com.example.data.model.SetlistEntity
import com.example.data.model.SetlistSongRow
import com.example.data.model.SongEntity
import com.example.ui.components.HalftoneFretboardStrip
import com.example.ui.components.HalftoneGuitarHeroArt
import com.example.ui.components.TakeFourBottomBar
import com.example.ui.components.TakeFourMasthead
import com.example.ui.components.TakeFourTab
import com.example.ui.theme.AntonDisplayFamily
import com.example.ui.theme.GroteskFamily
import com.example.ui.theme.LocalTakeFourEdition
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TakeFourEdition
import com.example.ui.theme.TakeFourShapes
import com.example.ui.theme.TakeFourTheme

@Composable
fun SongsScreen(
    activeSetlist: SetlistEntity?,
    setlistSongs: List<SetlistSongRow>,
    allSetlists: List<SetlistEntity>,
    allSongs: List<SongEntity>,
    selectedSongId: Long?,
    onSelectSong: (Long) -> Unit,
    onOpenChords: (SongEntity) -> Unit,
    onOpenAppearance: () -> Unit,
    onSaveSong: (
        existing: SongEntity?,
        title: String,
        artist: String,
        tuning: String,
        capo: Int,
        bpm: Int?,
        beatsPerBar: Int,
        rawContent: String,
        addToSetlist: Boolean,
    ) -> Unit,
    onReadFile: suspend (Uri) -> String?,
    onToggleFavourite: (SongEntity) -> Unit,
    onMoveSong: (entryId: Long, direction: Int) -> Unit,
    onRemoveFromSetlist: (entryId: Long) -> Unit,
    onSwitchSetlist: (Long) -> Unit,
    onCreateSetlist: (String) -> Unit,
    onRenameSetlist: (SetlistEntity, String) -> Unit,
    onDeleteSetlist: (Long) -> Unit,
    onAddSongToSetlist: (Long) -> Unit,
    onDeleteSongFromLibrary: (SongEntity) -> Unit,
    onLoadDemoSetlist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val edition = LocalTakeFourEdition.current
    val listState = rememberLazyListState()
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editingSong by remember { mutableStateOf<SongEntity?>(null) }
    var showLibrarySheet by remember { mutableStateOf(false) }

    // Fold poster into compact strip on scroll (matching Page 5 left!)
    val isFolded by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 96
        }
    }

    val filteredRows = remember(setlistSongs, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) setlistSongs
        else setlistSongs.filter {
            it.song.title.lowercase().contains(q) || it.song.artist.lowercase().contains(q)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(edition.paper),
    ) {
        TakeFourMasthead(
            onOpenAppearance = onOpenAppearance,
            onSearchClick = { searchOpen = !searchOpen },
            onAddClick = {
                editingSong = null
                showEditor = true
            },
        )

        // Optional inline search bar
        AnimatedVisibility(visible = searchOpen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search setlist…", fontFamily = GroteskFamily) },
                    singleLine = true,
                    shape = TakeFourShapes.small,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = edition.accent,
                        unfocusedBorderColor = edition.ink,
                        focusedTextColor = edition.ink,
                        unfocusedTextColor = edition.ink,
                        cursorColor = edition.accent,
                    ),
                    trailingIcon = {
                        IconButton(onClick = { searchQuery = ""; searchOpen = false }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close search", tint = edition.ink)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setlist_search_input"),
                )
            }
        }

        // Folded compact poster strip shown when scrolled down
        AnimatedVisibility(
            visible = isFolded && !searchOpen,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .padding(start = 16.dp)
                    .clipToBounds(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.setlist_heading),
                    fontFamily = AntonDisplayFamily,
                    fontSize = 46.sp,
                    lineHeight = 46.sp,
                    letterSpacing = (-1.2).sp,
                    color = edition.ink,
                )
                Spacer(modifier = Modifier.width(10.dp))
                HalftoneFretboardStrip(
                    accent = edition.accent,
                    paperCutout = edition.paper,
                    modifier = Modifier
                        .weight(1f)
                        .height(72.dp),
                )
            }
        }

        // Sticky TONIGHT / BPM subheader bar when folded
        if (isFolded) {
            SetlistColumnHeader(
                setlistName = activeSetlist?.name ?: "TONIGHT",
                onClickSetlist = { showLibrarySheet = true },
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            // Full hero poster item (folds cleanly once scrolled past)
            item(key = "hero_poster") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(216.dp)
                            .clipToBounds(),
                    ) {
                        // Huge condensed SETLIST headline on left
                        Text(
                            text = stringResource(R.string.setlist_heading),
                            fontFamily = AntonDisplayFamily,
                            fontSize = 114.sp,
                            lineHeight = 104.sp,
                            letterSpacing = (-3.0).sp,
                            color = edition.ink,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = 12.dp, y = (-6).dp),
                        )
                        // Transparent single-ink halftone guitar headstock overlapping lower-left to upper-right
                        HalftoneGuitarHeroArt(
                            accent = edition.accent,
                            paperCutout = edition.paper,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(216.dp)
                                .align(Alignment.BottomEnd),
                        )
                    }

                    if (!isFolded) {
                        SetlistColumnHeader(
                            setlistName = activeSetlist?.name ?: "TONIGHT",
                            onClickSetlist = { showLibrarySheet = true },
                        )
                    }
                }
            }

            if (filteredRows.isEmpty()) {
                item(key = "empty_state") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Text(
                            text = if (searchQuery.isNotBlank()) "NO MATCHES" else "EMPTY SETLIST",
                            fontFamily = AntonDisplayFamily,
                            fontSize = 32.sp,
                            color = edition.ink,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "Try another title or clear the search."
                            } else {
                                "Add or import ChordPro charts with +, or load the Tonight demo setlist."
                            },
                            fontFamily = GroteskFamily,
                            fontSize = 15.sp,
                            color = edition.mutedInk,
                        )
                        if (searchQuery.isBlank()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .background(edition.accent)
                                        .clickable { editingSong = null; showEditor = true }
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("ADD SONG", fontFamily = MonoFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = edition.onAccent)
                                }
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .border(1.dp, edition.ink)
                                        .clickable { onLoadDemoSetlist() }
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("LOAD DEMO", fontFamily = MonoFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = edition.ink)
                                }
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(filteredRows, key = { _, row -> row.entryId }) { index, row ->
                    val isSelected = row.song.id == selectedSongId
                    SetlistSongListItem(
                        displayIndex = index + 1,
                        song = row.song,
                        isSelected = isSelected,
                        canMoveUp = index > 0 && searchQuery.isBlank(),
                        canMoveDown = index < filteredRows.lastIndex && searchQuery.isBlank(),
                        onClick = { onSelectSong(row.song.id) },
                        onOpenChords = { onOpenChords(row.song) },
                        onToggleFavourite = { onToggleFavourite(row.song) },
                        onEdit = { editingSong = row.song; showEditor = true },
                        onMoveUp = { onMoveSong(row.entryId, -1) },
                        onMoveDown = { onMoveSong(row.entryId, +1) },
                        onRemoveFromSet = { onRemoveFromSetlist(row.entryId) },
                    )
                }
            }
        }
    }

    if (showEditor) {
        SongEditorSheet(
            editingSong = editingSong,
            onDismiss = { showEditor = false },
            onReadFile = onReadFile,
            onSave = onSaveSong,
        )
    }

    if (showLibrarySheet) {
        SetlistLibrarySheet(
            setlists = allSetlists,
            activeSetlist = activeSetlist,
            allSongs = allSongs,
            activeSongIds = setlistSongs.map { it.song.id }.toSet(),
            onDismiss = { showLibrarySheet = false },
            onSwitchSetlist = onSwitchSetlist,
            onCreateSetlist = onCreateSetlist,
            onRenameSetlist = onRenameSetlist,
            onDeleteSetlist = onDeleteSetlist,
            onAddSongToSetlist = onAddSongToSetlist,
            onToggleFavourite = onToggleFavourite,
            onEditSong = { editingSong = it; showEditor = true },
            onDeleteSongFromLibrary = onDeleteSongFromLibrary,
        )
    }
}

@Composable
private fun SetlistColumnHeader(
    setlistName: String,
    onClickSetlist: () -> Unit,
) {
    val edition = LocalTakeFourEdition.current
    Column(modifier = Modifier.fillMaxWidth().background(edition.paper)) {
        HorizontalDivider(thickness = 1.dp, color = edition.hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onClickSetlist)
                .testTag("setlist_name_header")
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = setlistName.uppercase(),
                fontFamily = GroteskFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                color = edition.ink,
            )
            Text(
                text = stringResource(R.string.bpm_label),
                fontFamily = GroteskFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                color = edition.ink,
            )
        }
        HorizontalDivider(thickness = 1.5.dp, color = edition.ink)
    }
}

@Composable
private fun SetlistSongListItem(
    displayIndex: Int,
    song: SongEntity,
    isSelected: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onOpenChords: () -> Unit,
    onToggleFavourite: () -> Unit,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemoveFromSet: () -> Unit,
) {
    val edition = LocalTakeFourEdition.current
    val bgColor = if (isSelected) edition.accent else edition.paper
    val fgColor = if (isSelected) edition.onAccent else edition.ink
    val indexText = displayIndex.toString().padStart(2, '0')
    val bpmText = song.bpm?.toString() ?: "—"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .clickable(onClick = onClick)
            .testTag("song_row_$indexText"),
    ) {
        // Primary straight two-column row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = indexText,
                style = TabularNumberStyle.copy(
                    fontSize = 18.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    color = fgColor,
                ),
                modifier = Modifier.width(44.dp),
            )
            Text(
                text = song.title,
                fontFamily = GroteskFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = bpmText,
                style = TabularNumberStyle.copy(
                    fontSize = 18.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = fgColor,
                ),
                textAlign = TextAlign.End,
                modifier = Modifier.width(48.dp),
            )
        }

        // Expanded details ONLY on selected song row
        AnimatedVisibility(visible = isSelected) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 60.dp, end = 8.dp, bottom = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val capoLabel = if (song.capo > 0) "Capo ${song.capo}" else song.tuning
                    Text(
                        text = capoLabel,
                        fontFamily = GroteskFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = fgColor,
                    )
                    Text(
                        text = "  /  ",
                        fontFamily = GroteskFamily,
                        fontSize = 14.sp,
                        color = fgColor.copy(alpha = 0.7f),
                    )
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onOpenChords)
                            .testTag("open_chords_button")
                            .padding(end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${stringResource(R.string.open_chords)} ↗",
                            fontFamily = GroteskFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = TextDecoration.Underline,
                            color = fgColor,
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }

                // Compact quick actions row (all >= 48.dp touch targets!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onToggleFavourite) {
                        Icon(
                            imageVector = if (song.isFavourite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favourite song",
                            tint = fgColor,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit song",
                            tint = fgColor,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowUpward,
                            contentDescription = "Move up",
                            tint = if (canMoveUp) fgColor else fgColor.copy(alpha = 0.35f),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowDownward,
                            contentDescription = "Move down",
                            tint = if (canMoveDown) fgColor else fgColor.copy(alpha = 0.35f),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(onClick = onRemoveFromSet) {
                        Icon(
                            imageVector = Icons.Outlined.PlaylistRemove,
                            contentDescription = "Remove from setlist",
                            tint = fgColor,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = if (isSelected) edition.accent else edition.hairline)
    }
}

// --- Compose Preview Fixtures matching PDF Page 1, 3, and 4 ---
private fun previewTonightRows(): List<SetlistSongRow> {
    return DemoContent.demoSongs().mapIndexed { idx, song ->
        SetlistSongRow(
            entryId = (idx + 1).toLong(),
            setlistId = 1L,
            position = idx,
            song = song.copy(id = (idx + 1).toLong()),
        )
    }
}

@Composable
private fun SongsPreviewContent(edition: TakeFourEdition) {
    val rows = remember { previewTonightRows() }
    TakeFourTheme(edition = edition) {
        Column(modifier = Modifier.fillMaxSize().background(edition.paper)) {
            Box(modifier = Modifier.weight(1f)) {
                SongsScreen(
                    activeSetlist = SetlistEntity(id = 1L, name = "Tonight", isDemo = true),
                    setlistSongs = rows,
                    allSetlists = listOf(SetlistEntity(id = 1L, name = "Tonight", isDemo = true)),
                    allSongs = rows.map { it.song },
                    selectedSongId = 1L,
                    onSelectSong = {},
                    onOpenChords = {},
                    onOpenAppearance = {},
                    onSaveSong = { _, _, _, _, _, _, _, _, _ -> },
                    onReadFile = { null },
                    onToggleFavourite = {},
                    onMoveSong = { _, _ -> },
                    onRemoveFromSetlist = {},
                    onSwitchSetlist = {},
                    onCreateSetlist = {},
                    onRenameSetlist = { _, _ -> },
                    onDeleteSetlist = {},
                    onAddSongToSetlist = {},
                    onDeleteSongFromLibrary = {},
                    onLoadDemoSetlist = {},
                )
            }
            TakeFourBottomBar(currentTab = TakeFourTab.SONGS, onSelectTab = {})
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844, name = "01 Bootleg")
@Composable
fun PreviewBootleg() = SongsPreviewContent(TakeFourEdition.BOOTLEG)

@Preview(showBackground = true, widthDp = 390, heightDp = 844, name = "02 Reissue")
@Composable
fun PreviewReissue() = SongsPreviewContent(TakeFourEdition.REISSUE)

@Preview(showBackground = true, widthDp = 390, heightDp = 844, name = "03 Xerox")
@Composable
fun PreviewXerox() = SongsPreviewContent(TakeFourEdition.XEROX)

@Preview(showBackground = true, widthDp = 390, heightDp = 844, name = "04 Encore")
@Composable
fun PreviewEncore() = SongsPreviewContent(TakeFourEdition.ENCORE)

@Preview(showBackground = true, widthDp = 390, heightDp = 844, name = "05 After Hours")
@Composable
fun PreviewAfterHours() = SongsPreviewContent(TakeFourEdition.AFTER_HOURS)
