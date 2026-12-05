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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.tv.ui.component.LIBRARY_RAIL_WIDTH
import me.knighthat.kreate3.tv.ui.component.LibraryRail
import me.knighthat.kreate3.tv.ui.component.LibraryTab
import me.knighthat.kreate3.tv.ui.component.LocalContentPadding
import me.knighthat.kreate3.tv.ui.component.LocalPageFocus
import me.knighthat.kreate3.tv.ui.component.rememberFocusReturn
import me.knighthat.kreate3.tv.ui.component.verticalPageSlide
import org.koin.mp.KoinPlatform
import me.knighthat.kreate3.ui.navigation.Route as AppRoute

/**
 * The library: its navigation on the start side and, beside it, the page of the selected tab. The
 * discover page runs under the navigation, its picture fills the whole screen.
 *
 * @param discover what the discover page shows, kept by the caller while another page is open
 * @param onOpen opens the page of an album, artist or playlist
 */
@Composable
fun HomeScreen(
    discover: MutableState<DiscoverState>,
    onOpen: (AppRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selected by rememberSaveable { mutableStateOf(LibraryTab.DISCOVER) }
    val isDiscover = selected == LibraryTab.DISCOVER

    var discover by discover
    // Asked when the tab is first opened and again after a failure, what loaded stays until the
    // app restarts
    LaunchedEffect(isDiscover) {
        if (!isDiscover || discover is DiscoverState.Ready) return@LaunchedEffect
        discover = DiscoverState.Loading
        discover = DiscoverLoader(KoinPlatform.getKoin().get()).load()
    }

    val insets = LocalContentPadding.current
    // Where Right from the rail goes, instead of whatever lies to its right (the top bar)
    val pageFocus = remember { FocusRequester() }
    val railFocus = remember { FocusRequester() }
    // The library pages without a chip or a card, by tab: each page reports its own, so the one
    // sliding out doesn't speak for the one coming in
    val emptyPages = remember { mutableStateMapOf<LibraryTab, Boolean>() }
    // A library page takes it on its first chip or card; an empty one leaves it where it is
    val pageHasFocusTarget =
        if (isDiscover)
            discover is DiscoverState.Ready
        else
            emptyPages[selected] != true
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

    // The cursor starts on the rail, not on the first item of the page: that one would fill the
    // header and the backdrop before anyone chose it. Back from a page, it returns to the item
    // that opened it
    val focusReturn = rememberFocusReturn(fallback = railFocus)

    // The discover page's picture runs under the top bar and the rail, edge to edge
    Box(modifier.fillMaxSize()) {
        // A later tab's page comes up from the bottom, an earlier one down from the top
        AnimatedContent(
            targetState = selected,
            transitionSpec = { verticalPageSlide(forward = targetState > initialState) },
            label = "library page",
            modifier = Modifier.fillMaxSize()
        ) { tab ->
            if (tab == LibraryTab.DISCOVER)
                when (val state = discover) {
                    DiscoverState.Loading -> Box(
                        Modifier
                            .fillMaxSize()
                            .padding(pagePadding),
                        Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }

                    DiscoverState.Failed -> Box(
                        Modifier
                            .fillMaxSize()
                            .padding(pagePadding),
                        Alignment.Center
                    ) {
                        Text(stringResource(R.string.screen_discover_failed))
                    }

                    // "See more" needs a page TV doesn't have yet
                    is DiscoverState.Ready -> DiscoverScreen(
                        content = state.content,
                        onItemClick = { it.route?.let(onOpen) },
                        onMoreClick = {},
                        contentPadding = pagePadding,
                        focusRequester = pageFocus,
                        focusReturn = focusReturn
                    )
                }
            else
                when (tab) {
                    LibraryTab.SONGS ->
                        SongsPage(pagePadding, pageFocus, { emptyPages[tab] = it }, focusReturn)

                    LibraryTab.ALBUMS -> AlbumsPage(
                        pagePadding, pageFocus, { emptyPages[tab] = it }, onOpen, focusReturn
                    )

                    LibraryTab.ARTISTS -> ArtistsPage(
                        pagePadding, pageFocus, { emptyPages[tab] = it }, onOpen, focusReturn
                    )

                    LibraryTab.PLAYLISTS -> PlaylistsPage(
                        pagePadding, pageFocus, { emptyPages[tab] = it }, onOpen, focusReturn
                    )

                    // Shown above
                    LibraryTab.DISCOVER -> Unit
                }
        }

        LibraryRail(
            selected = selected,
            onTabClick = { selected = it },
            selectedFocusRequester = railFocus,
            modifier = Modifier
                .padding(start = start, end = 0.dp)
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

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun HomeScreenPreview() =
    HomeScreen(remember { mutableStateOf(DiscoverState.Loading) }, {})
