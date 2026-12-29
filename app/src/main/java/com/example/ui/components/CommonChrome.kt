package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AntonDisplayFamily
import com.example.ui.theme.GroteskFamily
import com.example.ui.theme.LocalTakeFourEdition

enum class TakeFourTab(val route: String, val labelRes: Int) {
    SONGS("songs", R.string.nav_songs),
    TUNER("tuner", R.string.nav_tuner),
    RECORD("record", R.string.nav_record),
    CLICK("click", R.string.nav_click),
    RIFFS("riffs", R.string.nav_riffs),
}

/**
 * Printed masthead header matching Pages 3, 4, and 5:
 * //// TAKE FOUR (clickable to open Appearance & settings)  [Search] [+]
 */
@Composable
fun TakeFourMasthead(
    onOpenAppearance: () -> Unit,
    onSearchClick: (() -> Unit)? = null,
    onAddClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val edition = LocalTakeFourEdition.current
    val appearanceCd = stringResource(R.string.appearance_settings_cd)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = appearanceCd,
                    onClick = onOpenAppearance,
                )
                .semantics { contentDescription = appearanceCd }
                .testTag("appearance_wordmark_button")
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TakeFourSlashesMark(
                accent = edition.accent,
                modifier = Modifier
                    .width(34.dp)
                    .height(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.brand_wordmark),
                fontFamily = AntonDisplayFamily,
                fontSize = 20.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.2.sp,
                color = edition.ink,
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        if (onSearchClick != null) {
            IconButton(
                onClick = onSearchClick,
                modifier = Modifier.testTag("masthead_search_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = stringResource(R.string.search_cd),
                    tint = edition.ink,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        if (onAddClick != null) {
            IconButton(
                onClick = onAddClick,
                modifier = Modifier.testTag("masthead_add_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.add_song_cd),
                    tint = edition.ink,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

/**
 * Five-destination bottom navigation bar in exact brief order:
 * Songs, Tuner, Record, Click, Riffs.
 * Respects WindowInsets.navigationBars and keeps >= 48.dp touch targets.
 */
@Composable
fun TakeFourBottomBar(
    currentTab: TakeFourTab,
    onSelectTab: (TakeFourTab) -> Unit,
    isRecordingActive: Boolean = false,
    isClickActive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val edition = LocalTakeFourEdition.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(edition.paper)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        HorizontalDivider(thickness = 1.dp, color = edition.hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TakeFourTab.entries.forEach { tab ->
                val selected = tab == currentTab
                val itemColor = if (selected) edition.accentText else edition.ink
                val showDot = (tab == TakeFourTab.RECORD && isRecordingActive) ||
                    (tab == TakeFourTab.CLICK && isClickActive)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 60.dp)
                        .clickable(
                            role = Role.Tab,
                            onClick = { onSelectTab(tab) },
                        )
                        .testTag("nav_tab_${tab.route}")
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        when (tab) {
                            TakeFourTab.SONGS -> NavSongsIcon(color = itemColor, iconSize = 24.dp)
                            TakeFourTab.TUNER -> NavTunerIcon(color = itemColor, iconSize = 24.dp)
                            TakeFourTab.RECORD -> NavRecordIcon(color = itemColor, iconSize = 24.dp)
                            TakeFourTab.CLICK -> NavClickIcon(color = itemColor, iconSize = 24.dp)
                            TakeFourTab.RIFFS -> NavRiffsIcon(color = itemColor, iconSize = 24.dp)
                        }
                        if (showDot) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(edition.accent),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(tab.labelRes),
                        fontFamily = GroteskFamily,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                        color = itemColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
