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

package me.knighthat.kreate3.ui.screen.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.menu_recognize_song
import me.knighthat.kreate3.composeapp.resources.screen_home_hint_sort
import me.knighthat.kreate3.composeapp.resources.screen_songs_hint_search
import me.knighthat.kreate3.composeapp.resources.screen_title_songs
import me.knighthat.kreate3.composeapp.resources.status_disabled_in_settings
import me.knighthat.kreate3.constant.QueueAction
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.model.PlaylistSongSort
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.ConfigEntry
import me.knighthat.kreate3.ui.component.ConfigSheet
import me.knighthat.kreate3.ui.component.DownloadButtonsToggle
import me.knighthat.kreate3.ui.component.DownloadCoverOverlay
import me.knighthat.kreate3.ui.component.FilterField
import me.knighthat.kreate3.ui.component.LabeledIconButton
import me.knighthat.kreate3.ui.component.ListOrderButton
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ProvideDownloadProgress
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SongFilterChips
import me.knighthat.kreate3.ui.component.SongItem
import me.knighthat.kreate3.ui.component.SortSheet
import me.knighthat.kreate3.ui.component.icon
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.previewSongs
import me.knighthat.kreate3.ui.component.rememberQueueActions
import me.knighthat.kreate3.ui.component.rememberSongTap
import me.knighthat.kreate3.ui.screen.SongFilters
import me.knighthat.kreate3.ui.screen.account.sheetFilters
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel

/**
 * Every song in the library, one per row.
 *
 * @param onRecognize opens song recognition's dialog, from the sheet; `null` in the foss build,
 * which has no song recognition and no entry for it
 */
@Composable
fun HomeSongsScreen(
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    onRecognize: (() -> Unit)?,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: HomeSongsViewModel = koinViewModel(),
) {
    val pulling by viewModel.pulling.collectAsStateWithLifecycle()
    val choices by viewModel.filter.choices.collectAsStateWithLifecycle()
    val origins by viewModel.filter.choice.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val query by viewModel.search.text.collectAsStateWithLifecycle()
    val fuzzy by viewModel.search.fuzzy.collectAsStateWithLifecycle()
    val minChars by Preferences.FUZZY_SEARCH_MIN_CHARS.collectAsStateWithLifecycle()
    val storageSongs by viewModel.storageSongs.collectAsStateWithLifecycle()
    val recognitionEnabled by Preferences.SHAZAM_ENABLED.state.collectAsStateWithLifecycle()

    // Each visit to the tab, the songs liked on YouTube are brought up to date
    LaunchedEffect(Unit) { viewModel.refresh() }

    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val reversed by viewModel.reversed.collectAsStateWithLifecycle()

    HomeSongsContent(
        songs = viewModel.songs.collectAsLazyPagingItems(),
        storageSongs = storageSongs,
        choices = choices,
        origins = origins,
        filters = filters,
        onToggleOrigin = viewModel.filter::toggle,
        onFilter = viewModel::filter,
        query = query,
        onQueryChange = viewModel.search::type,
        fuzzy = fuzzy,
        onFuzzyChange = viewModel.search::setFuzzy,
        minChars = minChars,
        onAction = rememberQueueActions(viewModel::allSongs),
        onSongClick = rememberSongTap(
            Preferences.HOME_SONGS_TAP_RADIO,
            viewModel::allSongs
        ),
        onSearch = onSearch,
        onProfile = onProfile,
        onSettings = onSettings,
        onRecognize = onRecognize,
        recognitionEnabled = recognitionEnabled,
        refreshing = pulling,
        onRefresh = viewModel::pull,
        sort = sort,
        reversed = reversed,
        onSortChange = { picked -> Preferences.HOME_SONGS_SORT.update { picked } },
        onToggleOrder = { Preferences.HOME_SONGS_REVERSED.update { !it } },
        modifier = modifier,
        contentPadding = contentPadding,
    )
}

private val SONG_SORTS = PlaylistSongSort.entries - PlaylistSongSort.POSITION

/**
 * @param songs the library, a page at a time
 * @param storageSongs shown instead of [songs] unless `null`, see
 * [HomeSongsViewModel.storageSongs]
 */
@Composable
private fun HomeSongsContent(
    songs: LazyPagingItems<MediaItem>,
    storageSongs: List<MediaItem>?,
    choices: List<Origin>,
    origins: OriginChoice,
    filters: SongFilters,
    onToggleOrigin: (Origin) -> Unit,
    onFilter: ((SongFilters) -> SongFilters) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    fuzzy: Boolean,
    onFuzzyChange: (Boolean) -> Unit,
    minChars: Int,
    onAction: (QueueAction) -> Unit,
    onSongClick: (MediaItem) -> Unit,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    onRecognize: (() -> Unit)?,
    recognitionEnabled: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    sort: List<PlaylistSongSort>,
    reversed: Boolean,
    onSortChange: (List<PlaylistSongSort>) -> Unit,
    onToggleOrder: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    var downloadButtons by rememberSaveable { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    // Spaces around the words don't change the list
    ScrollToTopOnFilter(
        listState,
        songs,
        storageSongs,
        listOf(origins, filters, query.trim(), sort, reversed),
    )

    ProvideDownloadProgress(downloadButtons) {
        HomeScaffold(
            title = stringResource(Res.string.screen_title_songs),
            modifier = modifier,
            contentPadding = contentPadding,
            onSearch = onSearch,
            onProfile = onProfile,
            onSettings = onSettings,
            refreshing = refreshing,
            onRefresh = onRefresh,
            sheet = { onDismiss ->
                SongsSheet(
                    storageSongs?.isNotEmpty() ?: (songs.itemCount > 0),
                    choices,
                    origins,
                    onToggleOrigin,
                    filters,
                    onFilter,
                    onAction,
                    onRecognize,
                    recognitionEnabled,
                    downloadButtons,
                    { downloadButtons = it },
                    onDismiss,
                )
            },
            search = {
                FilterField(
                    text = query,
                    onTextChange = onQueryChange,
                    fuzzy = fuzzy,
                    onFuzzyChange = onFuzzyChange,
                    minChars = minChars,
                    hint = stringResource(Res.string.screen_songs_hint_search),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            actions = {
                ListOrderButton(
                    reversed = reversed,
                    onClick = onToggleOrder,
                    onLongClick = { sorting = true },
                    loading = sort.any { it.readsHistory } &&
                            songs.loadState.refresh is LoadState.Loading,
                )
            },
        ) { padding ->
            LazyColumn(
                state = listState,
                contentPadding = padding,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (storageSongs == null) {
                    items(
                        count = songs.itemCount,
                        key = songs.itemKey { it.mediaId }
                    ) { index ->
                        songs[index]?.let { song ->
                            LibrarySong(song, downloadButtons) { onSongClick(song) }
                        }
                    }
                } else {
                    items(storageSongs, key = { it.mediaId }) { song ->
                        LibrarySong(song, downloadButtons) { onSongClick(song) }
                    }
                }
            }
        }
    }

    if (sorting)
        SortSheet(
            choices = SONG_SORTS,
            selected = sort,
            onChange = onSortChange,
            onDismiss = { sorting = false },
            label = PlaylistSongSort::labelRes,
            icon = PlaylistSongSort::icon,
            hint = Res.string.screen_home_hint_sort,
        )
}

/**
 * A row of the list. One leaving it (a Cached or Downloaded chip) fades out and the rows below
 * slide up, as in the queue.
 *
 * @param downloadButtons whether its cover is a download button ([DownloadCoverOverlay])
 */
@Composable
private fun LazyItemScope.LibrarySong(
    song: MediaItem,
    downloadButtons: Boolean,
    onClick: () -> Unit,
) = SongItem(
    song,
    onClick = onClick,
    modifier = Modifier.animateItem(),
    thumbnailOverlay = {
        DownloadCoverOverlay(song, shown = downloadButtons)
    },
)

/**
 * Jumps [listState] to the top, without animating, each time [filter] changes; not when the screen
 * shows again with the same one (coming back from a page, rotation).
 *
 * The list keeps showing the item it showed when its items change, so it jumps again once the
 * filtered songs arrive ([storageSongs], or [songs] while that is `null`), unless the user
 * scrolls first or the filter changes again.
 */
@Composable
private fun ScrollToTopOnFilter(
    listState: LazyListState,
    songs: LazyPagingItems<MediaItem>,
    storageSongs: List<MediaItem>?,
    filter: Any,
) {
    val current by rememberUpdatedState(filter)
    val currentStorage by rememberUpdatedState(storageSongs)
    LaunchedEffect(listState, songs) {
        snapshotFlow { current }.drop(1).collectLatest {
            listState.scrollToItem(0)
            val arrived = merge(
                snapshotFlow { currentStorage ?: songs.itemSnapshotList }.drop(1).map { true },
                snapshotFlow { listState.isScrollInProgress }.filter { it }.map { false },
            ).first()
            if (arrived) listState.requestScrollToItem(0)
        }
    }
}

/**
 * The quick actions on every song shown, the chips of the sources and of what else narrows the
 * tab ([SongFilters]), recognizing a song (unless [onRecognize] is `null`), then the download
 * buttons' switch.
 *
 * @param hasSongs whether the tab shows any song; the quick actions are grayed out without one
 * @param choices the sources to offer a chip for, none while there's only one
 * ([OriginFilter.choices]), see [OriginChoice.next]
 * @param recognitionEnabled [Preferences.SHAZAM_ENABLED]; while off, Recognize song is grayed out
 * and says it's disabled in settings
 * @param downloadButtons whether the songs' covers are download buttons ([DownloadCoverOverlay]);
 * off without songs, unless it is on
 */
@Composable
private fun SongsSheet(
    hasSongs: Boolean,
    choices: List<Origin>,
    origins: OriginChoice,
    onToggleOrigin: (Origin) -> Unit,
    filters: SongFilters,
    onFilter: ((SongFilters) -> SongFilters) -> Unit,
    onAction: (QueueAction) -> Unit,
    onRecognize: (() -> Unit)?,
    recognitionEnabled: Boolean,
    downloadButtons: Boolean,
    onDownloadButtonsChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) = ConfigSheet(
    onDismiss = onDismiss,
    actions = { close ->
        LabeledIconButton(
            R.drawable.play_arrow,
            stringResource(R.string.menu_shortcut_play),
            description = stringResource(R.string.semantic_play_displayed_songs),
            enabled = hasSongs,
        ) {
            close { onAction(QueueAction.PLAY) }
        }
        LabeledIconButton(
            R.drawable.shuffle,
            stringResource(R.string.menu_shortcut_shuffle),
            description = stringResource(R.string.semantic_shuffle_displayed_songs),
            enabled = hasSongs,
        ) {
            close { onAction(QueueAction.SHUFFLE) }
        }
        LabeledIconButton(
            R.drawable.queue_play_next,
            stringResource(R.string.menu_shortcut_add_next),
            description = stringResource(R.string.semantic_add_songs_to_play_next),
            enabled = hasSongs,
        ) {
            close { onAction(QueueAction.PLAY_NEXT) }
        }
        LabeledIconButton(
            R.drawable.playlist_add,
            stringResource(R.string.menu_shortcut_add_last),
            description = stringResource(R.string.semantic_add_songs_to_end_of_queue),
            enabled = hasSongs,
        ) {
            close { onAction(QueueAction.ENQUEUE) }
        }
    },
    filters = sheetFilters(choices, origins, onToggleOrigin) {
        SongFilterChips(filters, onPick = { trait -> onFilter { it.next(trait) } })
    },
    entries = if (onRecognize == null) {
        null
    } else {
        { close ->
            ConfigEntry(
                R.drawable.mic,
                stringResource(Res.string.menu_recognize_song),
                enabled = recognitionEnabled,
                summary = if (recognitionEnabled)
                    null
                else
                    stringResource(Res.string.status_disabled_in_settings),
            ) { close(onRecognize) }
        }
    },
    options = {
        DownloadButtonsToggle(downloadButtons, enabled = downloadButtons || hasSongs) {
            onDownloadButtonsChange(!downloadButtons)
        }
    },
)

@ScreenPreviews
@Composable
private fun HomeSongsPreview() = PreviewTheme {
    HomeSongsContent(
        songs = flowOf(PagingData.from(previewSongs() + previewSongs(Origin.YOUTUBE)))
            .collectAsLazyPagingItems(),
        storageSongs = null,
        choices = Origin.entries,
        origins = OriginChoice(shown = setOf(Origin.LOCAL), excluded = setOf(Origin.YOUTUBE)),
        filters = SongFilters(),
        onToggleOrigin = {},
        onFilter = {},
        query = "",
        onQueryChange = {},
        fuzzy = true,
        onFuzzyChange = {},
        minChars = 3,
        onAction = {},
        onSongClick = {},
        onSearch = {},
        onProfile = {},
        onSettings = {},
        onRecognize = {},
        recognitionEnabled = true,
        refreshing = false,
        onRefresh = {},
        sort = listOf(PlaylistSongSort.NAME),
        reversed = false,
        onSortChange = {},
        onToggleOrder = {},
    )
}
