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

package me.knighthat.kreate3.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.menu_title_sort_by
import me.knighthat.kreate3.composeapp.resources.screen_playlist_hint_sort
import me.knighthat.kreate3.composeapp.resources.section_header_not_supported
import me.knighthat.kreate3.model.AlbumListSort
import me.knighthat.kreate3.model.ArtistListSort
import me.knighthat.kreate3.model.PlaylistListSort
import me.knighthat.kreate3.model.PlaylistSongSort
import me.knighthat.kreate3.ui.screen.account.DownloadedSort
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** What a playlist's sheet lists: every field, but the playlist's own order, an empty list. */
private val PLAYLIST_CHOICES = PlaylistSongSort.entries - PlaylistSongSort.POSITION

/**
 * What a playlist's songs are sorted by, a [SortSheet] of [PlaylistSongSort]'s fields. The
 * playlist's own order is an empty [selected]; [unsupported] are the fields its source has
 * nothing to sort by.
 */
@Composable
fun PlaylistSortSheet(
    selected: List<PlaylistSongSort>,
    onChange: (List<PlaylistSongSort>) -> Unit,
    onDismiss: () -> Unit,
    unsupported: Set<PlaylistSongSort> = emptySet(),
) = SortSheet(
    choices = PLAYLIST_CHOICES,
    selected = selected,
    onChange = onChange,
    onDismiss = onDismiss,
    label = PlaylistSongSort::labelRes,
    icon = PlaylistSongSort::icon,
    hint = Res.string.screen_playlist_hint_sort,
    unsupported = unsupported,
)

/**
 * What a list is sorted by, in a sheet the order button opens on a long press: the
 * fields in use come first, in order of priority, each in bold on a primary container; the songs
 * go by the first, the ones that tie by the second, and so on. The icon is a handle that moves a
 * field up or down, a tap on its name turns it off, and on a field below them puts it last.
 * Changes apply at once and leave the sheet open. The sheet's own gestures are off while a field
 * is dragged.
 *
 * @param choices every field the list can be sorted by
 * @param selected the fields in use, the first goes first
 * @param onChange sets the fields in use
 * @param onDismiss closes the sheet
 * @param label the name of a field
 * @param icon the icon of a field, which moves it while it is in use
 * @param hint the instruction at the top of the sheet
 * @param unsupported the fields of [choices] the list's source has nothing to sort by, listed
 * last under their own heading, grayed out
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T : Enum<T>> SortSheet(
    choices: List<T>,
    selected: List<T>,
    onChange: (List<T>) -> Unit,
    onDismiss: () -> Unit,
    label: (T) -> StringResource,
    icon: (T) -> Int,
    hint: StringResource,
    unsupported: Set<T> = emptySet(),
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    // The sheet doesn't follow the finger while a field does, or it would slide with it
    var moving by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetGesturesEnabled = !moving,
    ) {
        SortList(
            choices,
            selected,
            onChange,
            label,
            icon,
            hint,
            unsupported,
            onMoving = { moving = it })
    }
}

@Composable
private fun <T : Enum<T>> SortList(
    choices: List<T>,
    selected: List<T>,
    onChange: (List<T>) -> Unit,
    label: (T) -> StringResource,
    icon: (T) -> Int,
    hint: StringResource,
    unsupported: Set<T> = emptySet(),
    onMoving: (Boolean) -> Unit = {},
) {
    val usable = choices.filter { it !in unsupported }
    // Changed at once by the finger, the page follows on the drop
    var on by remember(selected) { mutableStateOf(selected.filter { it in usable }.distinct()) }
    val latestOn by rememberUpdatedState(on)
    val latestSelected by rememberUpdatedState(selected)
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        // Their indices count the heading too, the fields are found by key
        val fromIndex = on.indexOfFirst { it.name == from.key }
        val toIndex = on.indexOfFirst { it.name == to.key }
        if (fromIndex >= 0 && toIndex >= 0) {
            on = on.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }
    val off = usable.filter { it !in on }
    val blocked = choices.filter { it in unsupported }

    LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "hint") {
            Text(
                text = stringResource(hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            )
        }
        item(key = "title") {
            Text(
                text = stringResource(Res.string.menu_title_sort_by),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        items(on, key = { it.name }) { sort ->
            ReorderableItem(reorder, key = sort.name) { isDragging ->
                SortRow(
                    icon = icon(sort),
                    label = label(sort),
                    used = true,
                    handle = Modifier.draggableHandle(
                        onDragStarted = {
                            onMoving(true)
                            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        },
                        onDragStopped = {
                            onMoving(false)
                            if (latestOn != latestSelected) onChange(latestOn)
                        },
                    ),
                    onToggle = { onChange(on - sort) },
                    lifted = isDragging,
                )
            }
        }
        items(off, key = { it.name }) { sort ->
            SortRow(
                icon = icon(sort),
                label = label(sort),
                used = false,
                handle = Modifier,
                onToggle = { onChange(on + sort) },
                modifier = Modifier.animateItem(),
            )
        }
        if (blocked.isNotEmpty()) {
            item(key = "not-supported") {
                Text(
                    text = stringResource(Res.string.section_header_not_supported),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                )
            }
            items(blocked, key = { "blocked-${it.name}" }) { sort ->
                SortRow(
                    icon = icon(sort),
                    label = label(sort),
                    used = false,
                    handle = Modifier,
                    onToggle = {},
                    enabled = false
                )
            }
        }
    }
}

/**
 * A field: its icon, which moves it while [used] (given as [handle]), and its name, which turns it
 * on or off. One in use is bold on a container of the primary color, which tells it from the ones
 * that aren't whatever the sheet's color; [lifted] raises it above the others while it is dragged.
 * Unless [enabled] it is grayed out and takes no tap.
 */
@Composable
private fun SortRow(
    @DrawableRes icon: Int,
    label: StringResource,
    used: Boolean,
    handle: Modifier,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    lifted: Boolean = false,
    enabled: Boolean = true,
) {
    val shape = MaterialTheme.shapes.large
    val content = if (used)
        MaterialTheme.colorScheme.onPrimaryContainer
    else
        LocalContentColor.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .shadow(if (lifted) 6.dp else 0.dp, shape)
            .then(
                if (used) Modifier.background(MaterialTheme.colorScheme.primaryContainer, shape)
                else Modifier
            )
            .heightIn(min = 56.dp)
            // The look of a disabled button
            .alpha(if (enabled) 1f else 0.38f),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = handle.size(48.dp)) {
            Icon(painterResource(icon), contentDescription = null, tint = content)
        }
        Text(
            text = stringResource(label),
            color = content,
            fontWeight = if (used) FontWeight.Bold else null,
            modifier = Modifier
                .weight(1f)
                .toggleable(
                    value = used,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = { onToggle() },
                )
                .padding(horizontal = 8.dp, vertical = 16.dp),
        )
    }
}

@get:DrawableRes
val PlaylistSongSort.icon: Int
    get() = when (this) {
        PlaylistSongSort.POSITION -> R.drawable.queue_music
        PlaylistSongSort.NAME -> R.drawable.music_note
        PlaylistSongSort.ARTISTS -> R.drawable.person
        PlaylistSongSort.ALBUM -> R.drawable.album
        PlaylistSongSort.ALBUM_POSITION -> R.drawable.format_list_numbered
        PlaylistSongSort.DURATION -> R.drawable.av_timer
        PlaylistSongSort.EXPLICIT -> R.drawable.explicit
        PlaylistSongSort.ORIGIN -> R.drawable.cloud
        PlaylistSongSort.LIKED_AT -> R.drawable.thumb_up_outline
        PlaylistSongSort.TOTAL_PLAY_TIME -> R.drawable.hourglass_empty
        PlaylistSongSort.RELATIVE_PLAY_TIME -> R.drawable.replay
    }

@get:DrawableRes
val DownloadedSort.icon: Int
    get() = when (this) {
        DownloadedSort.DOWNLOADED_AT -> R.drawable.download
        DownloadedSort.NAME -> R.drawable.music_note
        DownloadedSort.ARTISTS -> R.drawable.person
        DownloadedSort.ALBUM -> R.drawable.album
        DownloadedSort.DURATION -> R.drawable.av_timer
        DownloadedSort.ORIGIN -> R.drawable.cloud
        DownloadedSort.SIZE -> R.drawable.sd
    }

@get:DrawableRes
val AlbumListSort.icon: Int
    get() = when (this) {
        AlbumListSort.NAME -> R.drawable.album
        AlbumListSort.ARTISTS -> R.drawable.person
        AlbumListSort.YEAR -> R.drawable.date_range
        AlbumListSort.SONG_COUNT -> R.drawable.format_list_numbered
        AlbumListSort.EXPLICIT -> R.drawable.explicit
        AlbumListSort.ORIGIN -> R.drawable.cloud
        AlbumListSort.BOOKMARKED_AT -> R.drawable.bookmark
        AlbumListSort.TOTAL_PLAY_TIME -> R.drawable.hourglass_empty
    }

@get:DrawableRes
val ArtistListSort.icon: Int
    get() = when (this) {
        ArtistListSort.NAME -> R.drawable.person
        ArtistListSort.SONG_COUNT -> R.drawable.format_list_numbered
        ArtistListSort.ORIGIN -> R.drawable.cloud
        ArtistListSort.FOLLOW_SINCE -> R.drawable.person_add
        ArtistListSort.TOTAL_PLAY_TIME -> R.drawable.hourglass_empty
    }

@get:DrawableRes
val PlaylistListSort.icon: Int
    get() = when (this) {
        PlaylistListSort.NAME -> R.drawable.queue_music
        PlaylistListSort.ORIGIN -> R.drawable.cloud
        PlaylistListSort.MONTHLY -> R.drawable.date_range
        PlaylistListSort.CREATED_AT -> R.drawable.library_add
        PlaylistListSort.UPDATED_AT -> R.drawable.edit
        PlaylistListSort.SONG_COUNT -> R.drawable.format_list_numbered
    }

//<editor-fold defaultstate="collapsed" desc="Previews">
/** What the sheet shows, without the sheet: a preview can't open one. */
@OptIn(ExperimentalMaterial3Api::class)
@ComponentPreviews
@Composable
private fun PlaylistSortSheetPreview() = PreviewTheme {
    Surface(color = BottomSheetDefaults.ContainerColor) {
        Column(modifier = Modifier.width(360.dp)) {
            BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally))
            Box(Modifier.height(720.dp)) {
                SortList(
                    choices = PLAYLIST_CHOICES,
                    label = PlaylistSongSort::labelRes,
                    icon = PlaylistSongSort::icon,
                    hint = Res.string.screen_playlist_hint_sort,
                    selected = listOf(
                        PlaylistSongSort.ARTISTS,
                        PlaylistSongSort.ALBUM,
                        PlaylistSongSort.ALBUM_POSITION,
                    ),
                    onChange = {},
                    unsupported = setOf(
                        PlaylistSongSort.ALBUM_POSITION,
                        PlaylistSongSort.ORIGIN,
                        PlaylistSongSort.LIKED_AT,
                    ),
                )
            }
        }
    }
}
//</editor-fold>
