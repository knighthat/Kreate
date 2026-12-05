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

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.coroutines.flow.flowOf
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_try_again
import me.knighthat.kreate3.composeapp.resources.error_cant_search
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.tv.ui.component.ActionButton
import me.knighthat.kreate3.tv.ui.component.LIBRARY_RAIL_WIDTH
import me.knighthat.kreate3.tv.ui.component.LibraryRail
import me.knighthat.kreate3.tv.ui.component.LocalContentPadding
import me.knighthat.kreate3.tv.ui.component.LocalPageFocus
import me.knighthat.kreate3.tv.ui.component.UNSELECTED_ALPHA
import me.knighthat.kreate3.tv.ui.component.rememberFocusReturn
import me.knighthat.kreate3.tv.ui.component.rememberSongClick
import me.knighthat.kreate3.tv.ui.component.verticalPageSlide
import me.knighthat.kreate3.ui.component.sourceRes
import me.knighthat.kreate3.ui.navigation.Tab
import me.knighthat.kreate3.ui.navigation.routeViewModel
import me.knighthat.kreate3.ui.screen.search.SearchResultsViewModel
import org.jetbrains.compose.resources.stringResource
import me.knighthat.kreate3.ui.navigation.Route as AppRoute
import me.knighthat.kreate3.ui.navigation.SearchResults as AppSearchResults

/** The kinds a search finds, in the rail's order. */
private val RESULT_TABS = listOf(Tab.SONGS, Tab.ALBUMS, Tab.ARTISTS, Tab.PLAYLISTS)

/**
 * What the search of [query] in [origin] found, laid out like the home screen: a rail with Songs,
 * Albums, Artists and Playlists on the start side and the selected kind's matches beside it as
 * cards, page after page as the grid scrolls. The phone's search results view model finds them.
 *
 * @param onOpen opens the page of an album, artist or playlist
 */
@Composable
fun SearchResultsScreen(
    query: String,
    origin: Origin,
    onOpen: (AppRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    // The tab is only where the phone's screen opens, the view model reads the query and origin
    val viewModel: SearchResultsViewModel =
        routeViewModel(AppSearchResults(query, origin, Tab.SONGS))
    val songs = viewModel.songs.collectAsLazyPagingItems()
    val albums = viewModel.albums.collectAsLazyPagingItems()
    val artists = viewModel.artists.collectAsLazyPagingItems()
    val playlists = viewModel.playlists.collectAsLazyPagingItems()
    // Only the songs loaded so far are after the one picked, like the phone's
    val onSongClick = rememberSongClick(Preferences.SEARCH_SONGS_TAP_RADIO) {
        songs.itemSnapshotList.items
    }

    SearchResultsContent(
        query = query,
        origin = origin,
        results = mapOf(
            Tab.SONGS to songs,
            Tab.ALBUMS to albums,
            Tab.ARTISTS to artists,
            Tab.PLAYLISTS to playlists,
        ),
        onSongClick = onSongClick,
        onOpen = onOpen,
        modifier = modifier
    )
}

@Composable
private fun SearchResultsContent(
    query: String,
    origin: Origin,
    results: Map<Tab, LazyPagingItems<MediaItem>>,
    onSongClick: (MediaItem) -> Unit,
    onOpen: (AppRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selected by rememberSaveable { mutableStateOf(Tab.SONGS) }

    val insets = LocalContentPadding.current
    // Where Right from the rail goes, instead of whatever lies to its right
    val pageFocus = remember { FocusRequester() }
    val railFocus = remember { FocusRequester() }

    val current = results.getValue(selected)
    val refresh = current.loadState.refresh
    // The cards take the cursor, or Try again after a failure; nothing while the page is empty
    val pageHasFocusTarget = current.itemCount > 0 || refresh is LoadState.Error
    // Down from the top bar goes there too, or to the rail while the page has nothing to focus
    val registry = LocalPageFocus.current
    DisposableEffect(pageHasFocusTarget) {
        registry.target = if (pageHasFocusTarget) pageFocus else railFocus
        onDispose { registry.target = null }
    }
    val layoutDirection = LocalLayoutDirection.current
    val start = insets.calculateStartPadding(layoutDirection)
    // What the pages leave free: the rail sits in the start side
    val pagePadding = PaddingValues(
        start = start + LIBRARY_RAIL_WIDTH,
        top = insets.calculateTopPadding(),
        end = insets.calculateEndPadding(layoutDirection),
        bottom = insets.calculateBottomPadding(),
    )

    // The cursor starts on the rail and returns to the card opened before, like the home screen's
    val focusReturn = rememberFocusReturn(fallback = railFocus)

    Box(modifier.fillMaxSize()) {
        // A later kind's page comes up from the bottom, an earlier one down from the top
        AnimatedContent(
            targetState = selected,
            transitionSpec = { verticalPageSlide(forward = targetState > initialState) },
            label = "search results page",
            modifier = Modifier.fillMaxSize()
        ) { kind ->
            val items = results.getValue(kind)
            if (items.itemCount == 0) {
                EmptyPage(
                    kind = kind,
                    query = query,
                    origin = origin,
                    refresh = items.loadState.refresh,
                    onRetry = items::retry,
                    retryFocus = pageFocus,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(pagePadding)
                )
            } else {
                LibraryPage(
                    tab = kind.libraryTab,
                    stored = items,
                    live = emptyList(),
                    choices = emptyList(),
                    selected = emptySet(),
                    onToggleOrigin = {},
                    contentPadding = pagePadding,
                    focusRequester = pageFocus,
                    // The rail's focus follows the results above, they change after a load
                    onEmptyChange = {},
                    onOpen = onOpen,
                    onSongClick = onSongClick,
                    focusReturn = focusReturn
                )
            }
        }

        val tabs = RESULT_TABS.map { it.libraryTab }
        LibraryRail(
            selected = selected.libraryTab,
            onTabClick = { tab -> selected = RESULT_TABS.first { it.libraryTab == tab } },
            tabs = tabs,
            selectedFocusRequester = railFocus,
            modifier = Modifier
                .padding(start = start)
                .padding(end = 16.dp)
                .align(Alignment.CenterStart)
                // Only Up leaves the rail for the top bar; a page without anything to focus keeps
                // the cursor on the rail
                .focusProperties {
                    right = if (pageHasFocusTarget) pageFocus else FocusRequester.Cancel
                }
        )
    }
}

/**
 * A kind's page with nothing to show yet: a spinner while the search runs, the failure with
 * Try again ([retryFocus] gives it the cursor), else a line saying nothing was found.
 */
@Composable
private fun EmptyPage(
    kind: Tab,
    query: String,
    origin: Origin,
    refresh: LoadState,
    onRetry: () -> Unit,
    retryFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val dimmed = MaterialTheme.colorScheme.onSurface.copy(alpha = UNSELECTED_ALPHA)

    Box(modifier, contentAlignment = Alignment.Center) {
        when (refresh) {
            is LoadState.Loading -> CircularProgressIndicator()

            is LoadState.Error -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(
                        Res.string.error_cant_search,
                        stringResource(origin.sourceRes)
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = dimmed
                )
                Row(
                    Modifier
                        .width(200.dp)
                        .height(48.dp)
                ) {
                    ActionButton(
                        label = stringResource(Res.string.action_try_again),
                        modifier = Modifier.focusRequester(retryFocus),
                        onClick = onRetry
                    )
                }
            }

            is LoadState.NotLoading -> Text(
                text = stringResource(kind.noResults, stringResource(Res.string.quoted, query)),
                style = MaterialTheme.typography.bodyLarge,
                color = dimmed,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun SearchResultsScreenPreview() {
    val albums = listOf("Midnight Avenue", "Paper Lanterns", "Static Bloom", "Low Tide").map {
        MediaItem.Builder()
            .setMediaId(it)
            .setMediaMetadata(
                MediaMetadata.Builder().setTitle(it).setSubtitle("Neon Harbor · 2024").build()
            )
            .build()
    }
    val songs = flowOf(PagingData.from(albums)).collectAsLazyPagingItems()
    val none = flowOf(PagingData.empty<MediaItem>()).collectAsLazyPagingItems()
    SearchResultsContent(
        query = "Neon Harbor",
        origin = Origin.YOUTUBE,
        results = mapOf(
            Tab.SONGS to songs,
            Tab.ALBUMS to none,
            Tab.ARTISTS to none,
            Tab.PLAYLISTS to none,
        ),
        onSongClick = {},
        onOpen = {}
    )
}
