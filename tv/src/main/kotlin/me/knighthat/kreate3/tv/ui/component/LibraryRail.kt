/*
 * Kreate
 * Copyright (C) 2026 KnightHat
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package me.knighthat.kreate3.tv.ui.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.composeapp.R as AppR

/**
 * What the home screen's navigation lists, in the order it does.
 */
enum class LibraryTab(
    @param:StringRes val title: Int,
    @param:DrawableRes val icon: Int,
) {
    DISCOVER(R.string.tab_discover, R.drawable.explore),
    SONGS(AppR.string.tab_songs, AppR.drawable.music_note),
    ALBUMS(AppR.string.tab_albums, AppR.drawable.album),
    ARTISTS(AppR.string.tab_artists, AppR.drawable.mic),
    PLAYLISTS(AppR.string.tab_playlists, AppR.drawable.queue_music)
}

/** The width [LibraryRail] takes with the space it leaves after itself. */
val LIBRARY_RAIL_WIDTH = 64.dp

/**
 * A column of icons, one for each of the [tabs]. The [selected] one's icon is undimmed and the
 * others are dimmed; the one with the cursor is outlined. [selectedFocusRequester] gives the cursor
 * to the selected one.
 */
@Composable
fun LibraryRail(
    selected: LibraryTab,
    onTabClick: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier,
    tabs: List<LibraryTab> = LibraryTab.entries,
    selectedFocusRequester: FocusRequester? = null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tabs.forEach {
            val isSelected = it == selected
            RailButton(
                tab = it,
                isSelected = isSelected,
                onClick = { onTabClick(it) },
                focusRequester = if (isSelected) selectedFocusRequester else null
            )
        }
    }
}

@Composable
private fun RailButton(
    tab: LibraryTab,
    isSelected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester?,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val content by animateColorAsState(
        if (isSelected) colors.onSurface else colors.onSurface.copy(alpha = UNSELECTED_ALPHA)
    )
    val outline by animateColorAsState(if (isFocused) colors.outline else Color.Transparent)

    Icon(
        painter = painterResource(tab.icon),
        contentDescription = stringResource(tab.title),
        tint = content,
        modifier = Modifier
            // Before what takes the focus (clickable)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clip(CircleShape)
            .border(2.dp, outline, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(12.dp)
            .size(24.dp)
    )
}

@Preview(heightDp = 300)
@Composable
private fun LibraryRailPreview() = LibraryRail(LibraryTab.ALBUMS, {})
