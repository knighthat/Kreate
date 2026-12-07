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
package me.knighthat.kreate3.ui.screen.detail

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.screen_songs_by_hint_search
import me.knighthat.kreate3.composeapp.resources.screen_songs_by_hint_sort
import me.knighthat.kreate3.composeapp.resources.screen_title_songs
import me.knighthat.kreate3.composeapp.resources.screen_title_songs_by
import me.knighthat.kreate3.constant.QueueAction
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.model.PlaylistSongSort
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.ConfigButton
import me.knighthat.kreate3.ui.component.ConfigSheet
import me.knighthat.kreate3.ui.component.DownloadButtonsToggle
import me.knighthat.kreate3.ui.component.DownloadCoverOverlay
import me.knighthat.kreate3.ui.component.FilterField
import me.knighthat.kreate3.ui.component.ListOrderButton
import me.knighthat.kreate3.ui.component.OPEN_SUBSONIC_PLAYLIST_SORTS
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ProvideDownloadProgress
import me.knighthat.kreate3.ui.component.QueueActionRow
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SearchBarToggle
import me.knighthat.kreate3.ui.component.SongItem
import me.knighthat.kreate3.ui.component.SortSheet
import me.knighthat.kreate3.ui.component.icon
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.previewCover
import me.knighthat.kreate3.ui.component.previewSongs
import me.knighthat.kreate3.ui.component.rememberQueueActions
import me.knighthat.kreate3.ui.component.rememberSongTap
import me.knighthat.kreate3.ui.component.thumbnailModel
import me.knighthat.kreate3.ui.theme.CoverTheme
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel

/**
 * Every song of an artist of the OpenSubsonic server, album after album, behind the top songs of
 * their screen, in the colors of their picture like that screen ([CoverTheme]). Fetched when the
 * screen opens and never stored.
 */
@Composable
fun OpenSubsonicArtistSongsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: OpenSubsonicArtistSongsViewModel = koinViewModel(),
) {
    val state by viewModel.shown.collectAsStateWithLifecycle()
    val searching by viewModel.searching.collectAsStateWithLifecycle()
    val query by viewModel.search.text.collectAsStateWithLifecycle()
    val fuzzy by viewModel.search.fuzzy.collectAsStateWithLifecycle()
    val minChars by Preferences.FUZZY_SEARCH_MIN_CHARS.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val reversed by viewModel.reversed.collectAsStateWithLifecycle()
    val pictureModels = remember { listOfNotNull(thumbnailModel(viewModel.picture, null)) }
    // What the list shows, the search's songs while it has one
    val songs: suspend () -> List<MediaItem> =
        { (viewModel.shown.value as? LiveState.Ready)?.value.orEmpty() }

    viewModel.RefreshOnPull {
        CoverTheme(pictureModels) {
            OpenSubsonicArtistSongsContent(
                name = viewModel.name,
                pictureModels = pictureModels,
                state = state,
                searching = searching,
                onToggleSearching = viewModel::toggleSearching,
                query = query,
                onQueryChange = viewModel.search::type,
                fuzzy = fuzzy,
                onFuzzyChange = viewModel.search::setFuzzy,
                minChars = minChars,
                sort = sort,
                onSortChange = viewModel::setSort,
                reversed = reversed,
                onToggleOrder = viewModel::toggleOrder,
                onRetry = viewModel::load,
                onBack = onBack,
                onAction = rememberQueueActions(songs),
                onSongClick = rememberSongTap(null, songs),
                modifier = modifier,
                contentPadding = contentPadding,
            )
        }
    }
}

/**
 * @param pictureModels the artist's picture, shown blurred behind the bar
 * @param searching whether the search bar shows under the queue's buttons, turned on from the
 * sheet; [query] is what it holds, [state] has the songs it finds
 * @param sort what [state]'s songs are sorted by, set from the sheet the order button opens on a
 * long press; [reversed] whether they run from the end, turned by a tap on the button
 */
@Composable
private fun OpenSubsonicArtistSongsContent(
    name: String?,
    pictureModels: List<Any>,
    state: LiveState<List<MediaItem>>,
    searching: Boolean,
    onToggleSearching: () -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    fuzzy: Boolean,
    onFuzzyChange: (Boolean) -> Unit,
    minChars: Int,
    sort: List<PlaylistSongSort>,
    onSortChange: (List<PlaylistSongSort>) -> Unit,
    reversed: Boolean,
    onToggleOrder: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onAction: (QueueAction) -> Unit,
    onSongClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    var downloadButtons by rememberSaveable { mutableStateOf(false) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    val hasSongs = (state as? LiveState.Ready)?.value?.isNotEmpty() == true

    ProvideDownloadProgress(downloadButtons) {
        LiveDetailScreen(
            title = name?.let { stringResource(Res.string.screen_title_songs_by, it) }
                ?: stringResource(Res.string.screen_title_songs),
            onBack = onBack,
            state = state,
            onRetry = onRetry,
            modifier = modifier,
            contentPadding = contentPadding,
            barPicture = pictureModels,
            actions = {
                if (hasSongs)
                    ListOrderButton(reversed, onToggleOrder, onLongClick = { sorting = true })
                ConfigButton(onClick = { sheetOpen = true })
            },
        ) { songs, innerPadding ->
            LazyColumn(
                contentPadding = innerPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (songs.isNotEmpty())
                    item(key = "queue-actions") { QueueActionRow(onAction) }
                if (searching)
                    item(key = "search") {
                        FilterField(
                            text = query,
                            onTextChange = onQueryChange,
                            fuzzy = fuzzy,
                            onFuzzyChange = onFuzzyChange,
                            minChars = minChars,
                            hint = stringResource(Res.string.screen_songs_by_hint_search),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                items(songs, key = { it.mediaId }) { song ->
                    SongItem(
                        song,
                        onClick = { onSongClick(song) },
                        thumbnailOverlay = {
                            DownloadCoverOverlay(song, shown = downloadButtons)
                        },
                    )
                }
            }
        }
    }

    if (sorting)
        SortSheet(
            choices = PlaylistSongSort.entries.filter { it in OPEN_SUBSONIC_PLAYLIST_SORTS },
            selected = sort,
            onChange = onSortChange,
            onDismiss = { sorting = false },
            label = PlaylistSongSort::labelRes,
            icon = PlaylistSongSort::icon,
            hint = Res.string.screen_songs_by_hint_sort,
        )

    if (sheetOpen)
        ConfigSheet(
            onDismiss = { sheetOpen = false },
            actions = null,
            options = {
                SearchBarToggle(searching, onToggle = onToggleSearching)
                DownloadButtonsToggle(downloadButtons, enabled = downloadButtons || hasSongs) {
                    downloadButtons = !downloadButtons
                }
            },
        )
}

@ScreenPreviews
@Composable
private fun OpenSubsonicArtistSongsPreview() = PreviewTheme {
    OpenSubsonicArtistSongsContent(
        name = "Neon Coast",
        pictureModels = listOf(previewCover()),
        state = LiveState.Ready(previewSongs(Origin.OPEN_SUBSONIC)),
        searching = true,
        onToggleSearching = {},
        query = "",
        onQueryChange = {},
        fuzzy = true,
        onFuzzyChange = {},
        minChars = 3,
        sort = emptyList(),
        onSortChange = {},
        reversed = false,
        onToggleOrder = {},
        onRetry = {},
        onBack = {},
        onAction = {},
        onSongClick = {},
    )
}
