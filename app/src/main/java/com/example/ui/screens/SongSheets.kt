package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SetlistEntity
import com.example.data.model.SongEntity
import com.example.domain.ChordProParser
import com.example.ui.theme.AntonDisplayFamily
import com.example.ui.theme.GroteskFamily
import com.example.ui.theme.LocalTakeFourEdition
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.TakeFourShapes
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongEditorSheet(
    editingSong: SongEntity?,
    onDismiss: () -> Unit,
    onReadFile: suspend (Uri) -> String?,
    onSave: (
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
) {
    val edition = LocalTakeFourEdition.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(editingSong) { mutableStateOf(editingSong?.title.orEmpty()) }
    var artist by remember(editingSong) { mutableStateOf(editingSong?.artist.orEmpty()) }
    var tuning by remember(editingSong) { mutableStateOf(editingSong?.tuning ?: "Standard") }
    var capo by remember(editingSong) { mutableIntStateOf(editingSong?.capo ?: 0) }
    var bpmText by remember(editingSong) { mutableStateOf(editingSong?.bpm?.toString().orEmpty()) }
    var beatsPerBar by remember(editingSong) { mutableIntStateOf(editingSong?.beatsPerBar ?: 4) }
    var rawContent by remember(editingSong) { mutableStateOf(editingSong?.rawContent.orEmpty()) }
    var addToSetlist by remember { mutableStateOf(editingSong == null) }
    var importNote by remember { mutableStateOf<String?>(null) }

    fun applyParsedMetadata(text: String) {
        val parsed = ChordProParser.parse(text)
        if (title.isBlank() && !parsed.title.isNullOrBlank()) title = parsed.title
        if (artist.isBlank() && !parsed.artist.isNullOrBlank()) artist = parsed.artist
        if (!parsed.tuning.isNullOrBlank()) tuning = parsed.tuning
        if (parsed.capo != null) capo = parsed.capo
        if (bpmText.isBlank() && parsed.bpm != null) bpmText = parsed.bpm.toString()
        if (parsed.beatsPerBar != null) beatsPerBar = parsed.beatsPerBar
        importNote = "Parsed ${parsed.sections.size} section(s). Original text preserved."
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = onReadFile(uri)
                if (!text.isNullOrBlank()) {
                    rawContent = text
                    applyParsedMetadata(text)
                } else {
                    importNote = "Could not read selected file."
                }
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = edition.accent,
        unfocusedBorderColor = edition.hairline,
        focusedTextColor = edition.ink,
        unfocusedTextColor = edition.ink,
        focusedLabelColor = edition.accentText,
        unfocusedLabelColor = edition.mutedInk,
        cursorColor = edition.accent,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = TakeFourShapes.medium,
        containerColor = edition.paper,
        contentColor = edition.ink,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (editingSong == null) "ADD / IMPORT SONG" else "EDIT SONG",
                    fontFamily = AntonDisplayFamily,
                    fontSize = 28.sp,
                    color = edition.ink,
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close editor", tint = edition.ink)
                }
            }
            HorizontalDivider(thickness = 1.dp, color = edition.ink)
            Spacer(modifier = Modifier.height(12.dp))

            // Local file import button (ChordPro / plain text)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .border(1.dp, edition.ink)
                    .clickable {
                        openDocLauncher.launch(arrayOf("text/*", "application/octet-stream"))
                    }
                    .testTag("import_local_file_button")
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Outlined.Description, contentDescription = null, tint = edition.ink, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Import ChordPro / Text File",
                    fontFamily = GroteskFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = edition.ink,
                )
            }
            if (importNote != null) {
                Text(
                    text = importNote!!,
                    fontFamily = MonoFamily,
                    fontSize = 11.sp,
                    color = edition.accentText,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                shape = TakeFourShapes.small,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("song_title_input"),
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = artist,
                onValueChange = { artist = it },
                label = { Text("Artist (optional)") },
                singleLine = true,
                shape = TakeFourShapes.small,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = bpmText,
                    onValueChange = { bpmText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("BPM (blank = untimed)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = TakeFourShapes.small,
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("song_bpm_input"),
                )
                OutlinedTextField(
                    value = tuning,
                    onValueChange = { tuning = it },
                    label = { Text("Tuning") },
                    singleLine = true,
                    shape = TakeFourShapes.small,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            // Capo & Beats per bar steppers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("CAPO", fontFamily = MonoFamily, fontSize = 11.sp, color = edition.mutedInk)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, edition.hairline),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { capo = (capo - 1).coerceAtLeast(0) },
                            contentAlignment = Alignment.Center,
                        ) { Text("−", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = edition.ink) }
                        Text("$capo", fontFamily = MonoFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = edition.ink)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { capo = (capo + 1).coerceAtMost(12) },
                            contentAlignment = Alignment.Center,
                        ) { Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = edition.ink) }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("BEATS / BAR", fontFamily = MonoFamily, fontSize = 11.sp, color = edition.mutedInk)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, edition.hairline),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { beatsPerBar = (beatsPerBar - 1).coerceAtLeast(1) },
                            contentAlignment = Alignment.Center,
                        ) { Text("−", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = edition.ink) }
                        Text("$beatsPerBar/4", fontFamily = MonoFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = edition.ink)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { beatsPerBar = (beatsPerBar + 1).coerceAtMost(12) },
                            contentAlignment = Alignment.Center,
                        ) { Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = edition.ink) }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "CHORDPRO OR PLAIN TEXT",
                    fontFamily = MonoFamily,
                    fontSize = 11.sp,
                    color = edition.mutedInk,
                )
                TextButton(
                    onClick = { applyParsedMetadata(rawContent) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Parse tags", fontFamily = MonoFamily, fontSize = 11.sp, color = edition.accentText)
                }
            }
            OutlinedTextField(
                value = rawContent,
                onValueChange = { rawContent = it },
                placeholder = {
                    Text(
                        "{start_of_verse: Verse}\n| Am | C | G | D |\n[Am]Lyrics go here...\n{end_of_verse}",
                        fontFamily = MonoFamily,
                        fontSize = 12.sp,
                    )
                },
                minLines = 6,
                maxLines = 12,
                shape = TakeFourShapes.small,
                colors = fieldColors,
                textStyle = androidx.compose.ui.text.TextStyle(
                    fontFamily = MonoFamily,
                    fontSize = 13.sp,
                    color = edition.ink,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("song_raw_content_input"),
            )

            if (editingSong == null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { addToSetlist = !addToSetlist },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .border(1.5.dp, edition.ink)
                            .background(if (addToSetlist) edition.accent else edition.paper),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        "Add directly to current setlist",
                        fontFamily = GroteskFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = edition.ink,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .background(edition.accent)
                    .clickable {
                        val bpmVal = bpmText.toIntOrNull()?.takeIf { it > 0 }
                        onSave(
                            editingSong,
                            title,
                            artist,
                            tuning,
                            capo,
                            bpmVal,
                            beatsPerBar,
                            rawContent,
                            addToSetlist,
                        )
                        onDismiss()
                    }
                    .testTag("song_save_button"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (editingSong == null) "SAVE SONG" else "UPDATE SONG",
                    fontFamily = GroteskFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    color = edition.onAccent,
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetlistLibrarySheet(
    setlists: List<SetlistEntity>,
    activeSetlist: SetlistEntity?,
    allSongs: List<SongEntity>,
    activeSongIds: Set<Long>,
    onDismiss: () -> Unit,
    onSwitchSetlist: (Long) -> Unit,
    onCreateSetlist: (String) -> Unit,
    onRenameSetlist: (SetlistEntity, String) -> Unit,
    onDeleteSetlist: (Long) -> Unit,
    onAddSongToSetlist: (Long) -> Unit,
    onToggleFavourite: (SongEntity) -> Unit,
    onEditSong: (SongEntity) -> Unit,
    onDeleteSongFromLibrary: (SongEntity) -> Unit,
) {
    val edition = LocalTakeFourEdition.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tabIndex by remember { mutableIntStateOf(0) } // 0 = Setlists, 1 = All Songs Library
    var newSetName by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var favsOnly by remember { mutableStateOf(false) }
    var songToDelete by remember { mutableStateOf<SongEntity?>(null) }
    var renamingSetlist by remember { mutableStateOf<SetlistEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = TakeFourShapes.medium,
        containerColor = edition.paper,
        contentColor = edition.ink,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "SETS & LIBRARY",
                    fontFamily = AntonDisplayFamily,
                    fontSize = 28.sp,
                    color = edition.ink,
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close library", tint = edition.ink)
                }
            }

            // Hard-edged tab switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, edition.ink),
            ) {
                listOf("SETLISTS (${setlists.size})", "LIBRARY (${allSongs.size})").forEachIndexed { idx, label ->
                    val selected = tabIndex == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .background(if (selected) edition.accent else edition.paper)
                            .clickable { tabIndex = idx },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            fontFamily = MonoFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) edition.onAccent else edition.ink,
                        )
                    }
                }
            }

            if (tabIndex == 0) {
                // Create new setlist row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newSetName,
                        onValueChange = { newSetName = it },
                        placeholder = { Text("New setlist name") },
                        singleLine = true,
                        shape = TakeFourShapes.small,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .background(edition.ink)
                            .clickable {
                                if (newSetName.isNotBlank()) {
                                    onCreateSetlist(newSetName)
                                    newSetName = ""
                                }
                            }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("ADD", fontFamily = MonoFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = edition.paper)
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = edition.hairline)

                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(setlists, key = { it.id }) { setlist ->
                        val isActive = setlist.id == activeSetlist?.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .background(if (isActive) edition.accent else edition.paper)
                                .clickable {
                                    onSwitchSetlist(setlist.id)
                                    onDismiss()
                                }
                                .padding(start = 16.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = setlist.name.uppercase(),
                                    fontFamily = GroteskFamily,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isActive) edition.onAccent else edition.ink,
                                )
                                if (setlist.isDemo) {
                                    Text(
                                        "DEMO SETLIST",
                                        fontFamily = MonoFamily,
                                        fontSize = 10.sp,
                                        color = if (isActive) edition.onAccent.copy(alpha = 0.8f) else edition.mutedInk,
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    renamingSetlist = setlist
                                    renameText = setlist.name
                                },
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "Rename setlist",
                                    tint = if (isActive) edition.onAccent else edition.ink,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (setlists.size > 1) {
                                IconButton(onClick = { onDeleteSetlist(setlist.id) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete setlist",
                                        tint = if (isActive) edition.onAccent else edition.mutedInk,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = edition.hairline)
                    }
                }
            } else {
                // Library search & favourites filter
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search library") },
                        singleLine = true,
                        shape = TakeFourShapes.small,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .border(1.dp, if (favsOnly) edition.accent else edition.hairline)
                            .background(if (favsOnly) edition.accent else edition.paper)
                            .clickable { favsOnly = !favsOnly }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "★",
                            fontSize = 18.sp,
                            color = if (favsOnly) edition.onAccent else edition.ink,
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = edition.hairline)

                val filtered = allSongs.filter { song ->
                    val q = searchQuery.trim().lowercase()
                    val matchesQ = q.isEmpty() ||
                        song.title.lowercase().contains(q) ||
                        song.artist.lowercase().contains(q)
                    val matchesFav = !favsOnly || song.isFavourite
                    matchesQ && matchesFav
                }

                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(filtered, key = { it.id }) { song ->
                        val inSet = song.id in activeSongIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(start = 16.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    fontFamily = GroteskFamily,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = edition.ink,
                                )
                                Text(
                                    text = buildString {
                                        if (song.artist.isNotBlank()) append(song.artist).append(" / ")
                                        append(song.bpm?.let { "$it BPM" } ?: "Untimed")
                                        if (song.isDemo) append(" / DEMO")
                                    },
                                    fontFamily = MonoFamily,
                                    fontSize = 11.sp,
                                    color = edition.mutedInk,
                                )
                            }
                            IconButton(onClick = { onToggleFavourite(song) }) {
                                Icon(
                                    imageVector = if (song.isFavourite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Favourite",
                                    tint = if (song.isFavourite) edition.accentText else edition.mutedInk,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (!inSet) {
                                IconButton(onClick = { onAddSongToSetlist(song.id) }) {
                                    Icon(
                                        Icons.Outlined.Add,
                                        contentDescription = "Add to setlist",
                                        tint = edition.accentText,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            IconButton(onClick = { onEditSong(song); onDismiss() }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit song", tint = edition.ink, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { songToDelete = song }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete song", tint = edition.mutedInk, modifier = Modifier.size(20.dp))
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = edition.hairline)
                    }
                }
            }
        }
    }

    if (songToDelete != null) {
        val target = songToDelete!!
        AlertDialog(
            onDismissRequest = { songToDelete = null },
            shape = TakeFourShapes.medium,
            containerColor = edition.paper,
            title = { Text("Delete \"${target.title}\"?", fontFamily = GroteskFamily, fontWeight = FontWeight.Bold, color = edition.ink) },
            text = {
                Text(
                    "This deletes the song from your Library and all setlists. Linked riffs will stay saved as standalone clips.",
                    color = edition.mutedInk,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSongFromLibrary(target)
                        songToDelete = null
                    },
                ) { Text("DELETE", color = edition.accentText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { songToDelete = null }) { Text("CANCEL", color = edition.ink) }
            },
        )
    }

    if (renamingSetlist != null) {
        val target = renamingSetlist!!
        AlertDialog(
            onDismissRequest = { renamingSetlist = null },
            shape = TakeFourShapes.medium,
            containerColor = edition.paper,
            title = { Text("Rename setlist", fontFamily = GroteskFamily, fontWeight = FontWeight.Bold, color = edition.ink) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    shape = TakeFourShapes.small,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameSetlist(target, renameText)
                        renamingSetlist = null
                    },
                ) { Text("SAVE", color = edition.accentText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { renamingSetlist = null }) { Text("CANCEL", color = edition.ink) }
            },
        )
    }
}
