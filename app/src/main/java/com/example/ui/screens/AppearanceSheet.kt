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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.prefs.ThemePreferences
import com.example.ui.theme.AntonDisplayFamily
import com.example.ui.theme.GroteskFamily
import com.example.ui.theme.LocalTakeFourEdition
import com.example.ui.theme.MonoFamily
import com.example.ui.theme.TakeFourEdition
import com.example.ui.theme.TakeFourShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSheet(
    themePrefs: ThemePreferences,
    hasDemoSongs: Boolean,
    onDismiss: () -> Unit,
    onSelectEdition: (TakeFourEdition) -> Unit,
    onToggleFollowSystem: (Boolean) -> Unit,
    onSelectLightPair: (TakeFourEdition) -> Unit,
    onSelectDarkPair: (TakeFourEdition) -> Unit,
    onLoadDemo: () -> Unit,
    onClearDemo: () -> Unit,
    onExportBackup: (Uri) -> Unit,
    onRestoreBackup: (Uri) -> Unit,
) {
    val active = LocalTakeFourEdition.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri -> if (uri != null) onExportBackup(uri) }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) onRestoreBackup(uri) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = TakeFourShapes.medium,
        containerColor = active.paper,
        contentColor = active.ink,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "APPEARANCE",
                    fontFamily = AntonDisplayFamily,
                    fontSize = 30.sp,
                    color = active.ink,
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("appearance_close_button"),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close appearance", tint = active.ink)
                }
            }
            HorizontalDivider(thickness = 1.dp, color = active.ink)

            // Five print edition swatches
            Text(
                text = "EDITIONS",
                fontFamily = MonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = active.mutedInk,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
            )

            TakeFourEdition.entries.forEach { edition ->
                val isSelected = !themePrefs.followSystem && themePrefs.manualEdition == edition
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .background(if (isSelected) edition.accent else active.paper)
                        .clickable { onSelectEdition(edition) }
                        .testTag("edition_option_${edition.name.lowercase()}")
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Mini swatch strip (paper / ink / accent)
                    Row(
                        modifier = Modifier
                            .border(1.dp, if (isSelected) edition.onAccent else active.hairline),
                    ) {
                        Box(modifier = Modifier.size(16.dp, 26.dp).background(edition.paper))
                        Box(modifier = Modifier.size(16.dp, 26.dp).background(edition.ink))
                        Box(modifier = Modifier.size(16.dp, 26.dp).background(edition.accent))
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = edition.displayName,
                            fontFamily = GroteskFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) edition.onAccent else active.ink,
                        )
                        Text(
                            text = edition.subtitle,
                            fontFamily = GroteskFamily,
                            fontSize = 12.sp,
                            color = if (isSelected) edition.onAccent.copy(alpha = 0.85f) else active.mutedInk,
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selected",
                            tint = edition.onAccent,
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = active.hairline)
            }

            // Optional system light/dark pairing
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Follow system light / dark",
                        fontFamily = GroteskFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = active.ink,
                    )
                    Text(
                        text = "Pairs ${themePrefs.lightPairEdition.displayName} (light) & ${themePrefs.darkPairEdition.displayName} (dark)",
                        fontFamily = GroteskFamily,
                        fontSize = 12.sp,
                        color = active.mutedInk,
                    )
                }
                Switch(
                    checked = themePrefs.followSystem,
                    onCheckedChange = onToggleFollowSystem,
                    modifier = Modifier.testTag("follow_system_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = active.onAccent,
                        checkedTrackColor = active.accent,
                        uncheckedThumbColor = active.ink,
                        uncheckedTrackColor = active.surfaceAlt,
                    ),
                )
            }

            if (themePrefs.followSystem) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text("LIGHT PAIR", fontFamily = MonoFamily, fontSize = 11.sp, color = active.mutedInk)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TakeFourEdition.lightEditions.forEach { ed ->
                            val picked = themePrefs.lightPairEdition == ed
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .border(1.dp, if (picked) active.accent else active.hairline)
                                    .background(if (picked) active.accent else active.paper)
                                    .clickable { onSelectLightPair(ed) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    ed.displayName,
                                    fontFamily = GroteskFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (picked) active.onAccent else active.ink,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("DARK PAIR", fontFamily = MonoFamily, fontSize = 11.sp, color = active.mutedInk)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TakeFourEdition.darkEditions.forEach { ed ->
                            val picked = themePrefs.darkPairEdition == ed
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .border(1.dp, if (picked) active.accent else active.hairline)
                                    .background(if (picked) active.accent else active.paper)
                                    .clickable { onSelectDarkPair(ed) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    ed.displayName,
                                    fontFamily = GroteskFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (picked) active.onAccent else active.ink,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 1.dp, color = active.ink)

            // Demo content & Local backup
            Text(
                text = "LOCAL LIBRARY & BACKUP",
                fontFamily = MonoFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = active.mutedInk,
                modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 8.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .border(1.dp, active.ink)
                        .clickable { exportLauncher.launch("take-four-backup.zip") }
                        .testTag("backup_export_button")
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null, tint = active.ink, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Backup ZIP", fontFamily = GroteskFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = active.ink)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .border(1.dp, active.ink)
                        .clickable { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream")) }
                        .testTag("backup_restore_button")
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null, tint = active.ink, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore ZIP", fontFamily = GroteskFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = active.ink)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp)
                    .border(1.dp, active.hairline)
                    .clickable {
                        if (hasDemoSongs) onClearDemo() else onLoadDemo()
                    }
                    .testTag("toggle_demo_content_button")
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (hasDemoSongs) "Clear Tonight demo setlist" else "Load Tonight demo setlist",
                    fontFamily = GroteskFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = active.ink,
                )
                Text(
                    text = if (hasDemoSongs) "DEMO" else "LOAD",
                    fontFamily = MonoFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = active.accentText,
                )
            }

            Text(
                text = "100% local on-device storage. No accounts, analytics, or network calls.",
                fontFamily = GroteskFamily,
                fontSize = 12.sp,
                color = active.mutedInk,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}
