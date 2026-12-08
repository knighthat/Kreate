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

package me.knighthat.kreate3.tv.ui.screen

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.tv.ui.component.FocusReturn
import me.knighthat.kreate3.tv.ui.component.LibraryCard
import me.knighthat.kreate3.tv.ui.component.LibraryTab
import me.knighthat.kreate3.tv.ui.component.fadeUnderBars
import me.knighthat.kreate3.tv.ui.component.rememberSongClick
import me.knighthat.kreate3.tv.ui.component.target
import me.knighthat.kreate3.ui.component.sourceRes
import me.knighthat.kreate3.ui.screen.home.HomeAlbumsViewModel
import me.knighthat.kreate3.ui.screen.home.HomeArtistsViewModel
import me.knighthat.kreate3.ui.screen.home.HomePlaylistsViewModel
import me.knighthat.kreate3.ui.screen.home.HomeSongsViewModel
import me.knighthat.kreate3.ui.screen.home.liveKey
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import me.knighthat.kreate3.ui.navigation.Route as AppRoute

/** Narrowest a card of a library page gets; as many fit in a row as the width allows. */
private val CARD_MIN_WIDTH = 160.dp

/** Every song of the library, from the phone's Songs tab view model. */
@Composable
fun SongsPage(
    contentPadding: PaddingValues,
    focusRequester: FocusRequester,
    onEmptyChange: (Boolean) -> Unit,
    focusReturn: FocusReturn,
    modifier: Modifier = Modifier,
    viewModel: HomeSongsViewModel = koinViewModel(),
) {
    val choices by viewModel.filter.choices.collectAsStateWithLifecycle()
    val origins by viewModel.filter.choice.collectAsStateWithLifecycle()

    // Each visit to the tab, the songs liked on the sources are brought up to date
    LaunchedEffect(Unit) { viewModel.refresh() }

    LibraryPage(
        tab = LibraryTab.SONGS,
        stored = viewModel.songs.collectAsLazyPagingItems(),
        live = emptyList(),
        choices = choices,
        selected = origins.shown,
        // TV's chips only show or hide, they never exclude
        onToggleOrigin = { viewModel.filter.toggle(it, canExclude = false) },
        contentPadding = contentPadding,
        focusRequester = focusRequester,
        onEmptyChange = onEmptyChange,
        // Like the phone's tab: the library from the song, or a radio when its setting says so
        onSongClick = rememberSongClick(Preferences.HOME_SONGS_TAP_RADIO, viewModel::allSongs),
        modifier = modifier,
        focusReturn = focusReturn
    )
}

/** Every album of the library and of the sources, from the phone's Albums tab view model. */
@Composable
fun AlbumsPage(
    contentPadding: PaddingValues,
    focusRequester: FocusRequester,
    onEmptyChange: (Boolean) -> Unit,
    onOpen: (AppRoute) -> Unit,
    focusReturn: FocusReturn,
    modifier: Modifier = Modifier,
    viewModel: HomeAlbumsViewModel = koinViewModel(),
) {
    val live by viewModel.live.collectAsStateWithLifecycle()
    val choices by viewModel.filter.choices.collectAsStateWithLifecycle()
    val origins by viewModel.filter.choice.collectAsStateWithLifecycle()

    // Each visit to the tab, the items of the external sources are fetched again
    LaunchedEffect(Unit) { viewModel.refresh() }

    LibraryPage(
        tab = LibraryTab.ALBUMS,
        stored = viewModel.albums.collectAsLazyPagingItems(),
        live = live,
        choices = choices,
        selected = origins.shown,
        // TV's chips only show or hide, they never exclude
        onToggleOrigin = { viewModel.filter.toggle(it, canExclude = false) },
        contentPadding = contentPadding,
        focusRequester = focusRequester,
        onEmptyChange = onEmptyChange,
        onOpen = onOpen,
        modifier = modifier,
        focusReturn = focusReturn
    )
}

/** Every artist of the library and of the sources, from the phone's Artists tab view model. */
@Composable
fun ArtistsPage(
    contentPadding: PaddingValues,
    focusRequester: FocusRequester,
    onEmptyChange: (Boolean) -> Unit,
    onOpen: (AppRoute) -> Unit,
    focusReturn: FocusReturn,
    modifier: Modifier = Modifier,
    viewModel: HomeArtistsViewModel = koinViewModel(),
) {
    val live by viewModel.live.collectAsStateWithLifecycle()
    val choices by viewModel.filter.choices.collectAsStateWithLifecycle()
    val origins by viewModel.filter.choice.collectAsStateWithLifecycle()

    // Each visit to the tab, the items of the external sources are fetched again
    LaunchedEffect(Unit) { viewModel.refresh() }

    LibraryPage(
        tab = LibraryTab.ARTISTS,
        stored = viewModel.artists.collectAsLazyPagingItems(),
        live = live,
        choices = choices,
        selected = origins.shown,
        // TV's chips only show or hide, they never exclude
        onToggleOrigin = { viewModel.filter.toggle(it, canExclude = false) },
        contentPadding = contentPadding,
        focusRequester = focusRequester,
        onEmptyChange = onEmptyChange,
        onOpen = onOpen,
        modifier = modifier,
        focusReturn = focusReturn
    )
}

/** Every playlist of the library and of the sources, from the phone's Playlists tab view model. */
@Composable
fun PlaylistsPage(
    contentPadding: PaddingValues,
    focusRequester: FocusRequester,
    onEmptyChange: (Boolean) -> Unit,
    onOpen: (AppRoute) -> Unit,
    focusReturn: FocusReturn,
    modifier: Modifier = Modifier,
    viewModel: HomePlaylistsViewModel = koinViewModel(),
) {
    val live by viewModel.live.collectAsStateWithLifecycle()
    val choices by viewModel.filter.choices.collectAsStateWithLifecycle()
    val origins by viewModel.filter.choice.collectAsStateWithLifecycle()

    // Each visit to the tab, the items of the external sources are fetched again
    LaunchedEffect(Unit) { viewModel.refresh() }

    LibraryPage(
        tab = LibraryTab.PLAYLISTS,
        stored = viewModel.playlists.collectAsLazyPagingItems(),
        live = live,
        choices = choices,
        selected = origins.shown,
        // TV's chips only show or hide, they never exclude
        onToggleOrigin = { viewModel.filter.toggle(it, canExclude = false) },
        contentPadding = contentPadding,
        focusRequester = focusRequester,
        onEmptyChange = onEmptyChange,
        onOpen = onOpen,
        modifier = modifier,
        focusReturn = focusReturn
    )
}

/**
 * A library tab's items as square cards, as many to a row as fit: the [stored] ones, then the
 * [live] ones of the sources, like the phone's tabs. The origin chips sit above them while there
 * is a choice ([choices] not empty). [focusRequester] gives the cursor to the first chip or card;
 * [onEmptyChange] tells whether there is neither.
 * [onOpen] gets the page of a card picked, [onSongClick] a song; [focusReturn] gives the cursor
 * back to that card afterwards. Search results show their
 * matches on it too, without chips or live items.
 */
@Composable
internal fun LibraryPage(
    tab: LibraryTab,
    stored: LazyPagingItems<MediaItem>,
    live: List<MediaItem>,
    choices: List<Origin>,
    selected: Set<Origin>,
    onToggleOrigin: (Origin) -> Unit,
    contentPadding: PaddingValues,
    focusRequester: FocusRequester,
    onEmptyChange: (Boolean) -> Unit,
    onOpen: (AppRoute) -> Unit = {},
    onSongClick: (MediaItem) -> Unit = {},
    modifier: Modifier = Modifier,
    focusReturn: FocusReturn? = null,
) {
    val open: (MediaItem, String) -> Unit = { it, key ->
        focusReturn?.onOpen(key)
        if (tab == LibraryTab.SONGS)
            onSongClick(it)
        else
            detailRoute(tab, it)?.let(onOpen)
    }
    val layoutDirection = LocalLayoutDirection.current

    // Nothing to give the cursor to: no chips and no cards (also while the first page loads)
    val isEmpty = choices.isEmpty() && stored.itemCount == 0 && live.isEmpty()
    LaunchedEffect(isEmpty) { onEmptyChange(isEmpty) }

    val gridState = rememberLazyGridState()
    // Cards by key, so the cursor can be handed to one that's on screen
    val cardFocus = remember { mutableMapOf<Any, FocusRequester>() }
    // The card with the cursor, to know where Right at the end of a row comes from
    var focusedCard by remember { mutableStateOf<Any?>(null) }
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(CARD_MIN_WIDTH),
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
            top = contentPadding.calculateTopPadding() + 16.dp,
            end = contentPadding.calculateEndPadding(layoutDirection),
            bottom = contentPadding.calculateBottomPadding() + 16.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            // Rows thin out under the top bar, like Discover's
            .fadeUnderBars(
                contentPadding.calculateTopPadding(),
                contentPadding.calculateStartPadding(layoutDirection)
            )
            // Right from the last card of a row goes to the first card of the next one
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || event.key != Key.DirectionRight)
                    return@onPreviewKeyEvent false
                val info = gridState.layoutInfo
                val current = info.visibleItemsInfo.firstOrNull { it.key == focusedCard }
                    ?: return@onPreviewKeyEvent false
                val hasRight = info.visibleItemsInfo.any {
                    it.row == current.row && it.column > current.column && it.key in cardFocus
                }
                if (hasRight || current.index + 1 >= info.totalItemsCount)
                    return@onPreviewKeyEvent false
                scope.launch {
                    // Down brings the next row on screen, then the cursor goes to its start
                    focusManager.moveFocus(FocusDirection.Down)
                    withFrameNanos {}
                    val now = gridState.layoutInfo.visibleItemsInfo
                    val row = now.firstOrNull { it.key == focusedCard }?.row ?: return@launch
                    now.filter { it.row == row && it.key in cardFocus }
                        .minByOrNull { it.column }
                        ?.let { cardFocus.getValue(it.key).requestFocus() }
                }
                true
            }
            // A target for the requester: at the top it gives the cursor to the first item, at
            // the bottom to the first card of the last row, between to the first card of the row
            // in the middle of what's on screen (the first item would scroll the page back up)
            .focusProperties {
                onEnter = {
                    // Not while the cursor returns to a card
                    if (focusReturn?.pending == null && gridState.canScrollBackward) {
                        val cards =
                            gridState.layoutInfo.visibleItemsInfo.filter { it.key in cardFocus }
                        val rows = cards.map { it.row }.distinct()
                        // At the bottom, the last row
                        val target =
                            if (gridState.canScrollForward) rows.size / 2 else rows.lastIndex
                        rows.getOrNull(target)
                            ?.let { row -> cards.filter { it.row == row }.minBy { it.column } }
                            ?.let { cardFocus.getValue(it.key).requestFocus() }
                    }
                }
            }
            .focusGroup()
    ) {
        if (choices.isNotEmpty())
            item(key = "origins", span = { GridItemSpan(maxLineSpan) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.forEach {
                        FilterChip(
                            selected = it in selected,
                            onClick = { onToggleOrigin(it) },
                            label = { Text(stringResource(it.sourceRes)) }
                        )
                    }
                }
            }

        items(count = stored.itemCount, key = stored.itemKey { it.mediaId }) { index ->
            stored[index]?.let {
                val cardRequester = remember(it.mediaId) {
                    cardFocus.getOrPut(it.mediaId) { FocusRequester() }
                }
                LibraryCard(
                    it,
                    tab.icon,
                    onClick = { open(it, it.mediaId) },
                    modifier = Modifier
                        .animateItem()
                        .onFocusChanged { state -> if (state.hasFocus) focusedCard = it.mediaId }
                        .focusRequester(cardRequester)
                        .then(focusReturn.target(it.mediaId))
                )
            }
        }
        items(live, key = { it.liveKey }) {
            val cardRequester = remember(it.liveKey) {
                cardFocus.getOrPut(it.liveKey) { FocusRequester() }
            }
            LibraryCard(
                it,
                tab.icon,
                onClick = { open(it, it.liveKey) },
                modifier = Modifier
                    .animateItem()
                    .onFocusChanged { state -> if (state.hasFocus) focusedCard = it.liveKey }
                    .focusRequester(cardRequester)
                    .then(focusReturn.target(it.liveKey))
            )
        }
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun LibraryPagePreview() {
    val albums = listOf("Midnight Avenue", "Paper Lanterns", "Static Bloom", "Low Tide").map {
        MediaItem.Builder()
            .setMediaId(it)
            .setMediaMetadata(
                MediaMetadata.Builder().setTitle(it).setSubtitle("Neon Harbor · 2024").build()
            )
            .build()
    }
    LibraryPage(
        tab = LibraryTab.ALBUMS,
        stored = flowOf(PagingData.from(albums)).collectAsLazyPagingItems(),
        live = emptyList(),
        choices = Origin.entries,
        selected = setOf(Origin.YOUTUBE),
        onToggleOrigin = {},
        contentPadding = PaddingValues(),
        focusRequester = remember { FocusRequester() },
        onEmptyChange = {}
    )
}
