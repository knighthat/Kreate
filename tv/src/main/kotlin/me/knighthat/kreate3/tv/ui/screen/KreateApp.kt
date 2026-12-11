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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.defaultTransitionSpec
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.tv.ui.component.DeviceWarning
import me.knighthat.kreate3.tv.ui.component.HomeTopBar
import me.knighthat.kreate3.tv.ui.component.LocalContentPadding
import me.knighthat.kreate3.tv.ui.component.LocalOpenPlayer
import me.knighthat.kreate3.tv.ui.component.LocalPageFocus
import me.knighthat.kreate3.tv.ui.component.MiniPlayer
import me.knighthat.kreate3.tv.ui.component.PageFocus
import me.knighthat.kreate3.tv.ui.component.TopTab
import me.knighthat.kreate3.tv.ui.component.horizontalPageSlide
import me.knighthat.kreate3.tv.ui.navigation.Account
import me.knighthat.kreate3.tv.ui.navigation.Detail
import me.knighthat.kreate3.tv.ui.navigation.Home
import me.knighthat.kreate3.tv.ui.navigation.JellyfinSignIn
import me.knighthat.kreate3.tv.ui.navigation.OpenSubsonicSignIn
import me.knighthat.kreate3.tv.ui.navigation.Player
import me.knighthat.kreate3.tv.ui.navigation.Route
import me.knighthat.kreate3.tv.ui.navigation.Search
import me.knighthat.kreate3.tv.ui.navigation.SearchResults
import me.knighthat.kreate3.tv.ui.navigation.Settings
import me.knighthat.kreate3.tv.ui.navigation.YouTubeSignIn
import me.knighthat.kreate3.ui.theme.KreateTheme
import org.koin.compose.koinInject

/**
 * Everything KreateTV shows once the preferences are loaded: the theme, the top bar and the
 * screens, starting with [Home]. [Settings] and the screens it opens go on top of the tab's and
 * take the whole screen, without the top bar; Back returns to what was under them.
 */
// Safe area of a TV's overscan: 5% of the screen
private val SAFE_HORIZONTAL = 48.dp
private val SAFE_VERTICAL = 27.dp

// Between the top bar and what a screen lists
private val TOP_GAP = 16.dp

@Composable
fun KreateApp() {
    val themeMode by Preferences.THEME_MODE.collectAsStateWithLifecycle()
    val contrastLevel by Preferences.CONTRAST_LEVEL.collectAsStateWithLifecycle()

    val backStack = remember { mutableStateListOf<Route>(Home) }
    // Which way the next screen slides in: toward the end (1) or the start (-1) for a top tab
    // replacing another, 0 for anything else, which fades
    var tabSlide by remember { mutableIntStateOf(0) }
    fun push(route: Route) {
        tabSlide = 0
        backStack.add(route)
    }
    // Once, on top of what started the music
    val openPlayer: () -> Unit = remember(backStack) {
        { if (backStack.last() != Player) push(Player) }
    }
    val playback = koinInject<PlaybackController>()
    val playing by playback.state.collectAsStateWithLifecycle()
    val backgroundPlayback by Preferences.TV_BACKGROUND_PLAYBACK.collectAsStateWithLifecycle()
    // Lives here so the search screen keeps it while another screen shows
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // Lives here so the discover page isn't asked for again after a page it opened closes
    val discover = remember { mutableStateOf<DiscoverState>(DiscoverState.Loading) }

    KreateTheme(
        themeMode = themeMode,
        contrastLevel = contrastLevel,
        colorSeed = Color.Unspecified,
    ) {
        Surface(Modifier.fillMaxSize()) {
            // The top bar floats over the screens so one can draw behind it, each takes the room
            // it needs from LocalContentPadding
            var barHeight by remember { mutableStateOf(0.dp) }
            val pageFocus = remember { PageFocus() }
            val density = LocalDensity.current
            val contentPadding = PaddingValues(
                start = SAFE_HORIZONTAL,
                top = SAFE_VERTICAL + barHeight + TOP_GAP,
                end = SAFE_HORIZONTAL,
                bottom = SAFE_VERTICAL
            )
            val safePadding = PaddingValues(
                horizontal = SAFE_HORIZONTAL,
                vertical = SAFE_VERTICAL
            )
            val selectedTab = TopTab.of(backStack.last())

            Box(Modifier.fillMaxSize()) {
                CompositionLocalProvider(
                    LocalContentPadding provides contentPadding,
                    LocalPageFocus provides pageFocus,
                    LocalOpenPlayer provides openPlayer
                ) {
                    NavDisplay(
                        backStack = backStack,
                        modifier = Modifier.fillMaxSize(),
                        onBack = { if (backStack.size > 1) backStack.removeLast() },
                        // A top tab slides in from its side, slow, quick, slow; the rest fades
                        transitionSpec = {
                            if (tabSlide == 0)
                                defaultTransitionSpec<Route>()()
                            else
                                horizontalPageSlide(forward = tabSlide > 0)
                        },
                        // A page keeps what it remembers and its view models while another one
                        // is on top of it, and drops them once it closes
                        entryDecorators = listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                        ),
                        entryProvider = entryProvider {
                            entry<Home> {
                                HomeScreen(
                                    discover = discover,
                                    onOpen = { push(Detail(it)) }
                                )
                            }
                            entry<Detail> {
                                DetailScreen(
                                    route = it.page,
                                    onOpen = { page -> push(Detail(page)) },
                                    // Its panes run to the screen's edges
                                    safePadding = safePadding
                                )
                            }
                            entry<Search> {
                                Box(Modifier.padding(contentPadding)) {
                                    SearchScreen(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it(searchQuery) },
                                        onOpen = { push(Detail(it)) },
                                        onSearch = { query, origin ->
                                            push(SearchResults(query, origin))
                                        }
                                    )
                                }
                            }
                            entry<SearchResults> {
                                // Draws under the top bar like the home screen, the rail beside
                                SearchResultsScreen(
                                    query = it.query,
                                    origin = it.origin,
                                    onOpen = { page -> push(Detail(page)) }
                                )
                            }
                            entry<Account> {
                                Box(Modifier.padding(contentPadding)) { AccountScreen() }
                            }
                            entry<Settings> {
                                SettingsScreen(
                                    onOpen = { push(it) },
                                    // Its panes run to the screen's edges
                                    safePadding = safePadding
                                )
                            }
                            entry<YouTubeSignIn> {
                                YouTubeSignInScreen(
                                    onDone = { backStack.remove(YouTubeSignIn) },
                                    modifier = Modifier.padding(safePadding)
                                )
                            }
                            entry<Player> {
                                // The background runs to the screen's edges
                                PlayerScreen(
                                    safePadding = safePadding,
                                    onEmpty = { backStack.remove(Player) }
                                )
                            }
                            entry<JellyfinSignIn> {
                                JellyfinSignInScreen(
                                    onDone = { backStack.remove(JellyfinSignIn) },
                                    modifier = Modifier.padding(safePadding)
                                )
                            }
                            entry<OpenSubsonicSignIn> {
                                OpenSubsonicSignInScreen(
                                    onDone = { backStack.remove(OpenSubsonicSignIn) },
                                    modifier = Modifier.padding(safePadding)
                                )
                            }
                        }
                    )
                }

                // Only a tab's screen has the top bar
                if (selectedTab != null) {
                    HomeTopBar(
                        selected = selectedTab,
                        // A tab replaces what is shown: a screen settings opened goes too
                        onTabClick = { tab ->
                            if (backStack.last() != tab.route) {
                                val shown = TopTab.of(backStack.last())
                                tabSlide = when {
                                    // Search from its results starts over in place
                                    shown == null || shown == tab -> 0
                                    tab > shown -> 1
                                    else -> -1
                                }
                                backStack.clear()
                                backStack.add(tab.route)
                            }
                        },
                        onSettingsClick = { push(Settings) },
                        // Back to the player while the music goes on outside it
                        miniPlayer = playing.current
                            ?.takeIf { backgroundPlayback }
                            ?.let { song ->
                                { MiniPlayer(song, playing.isPlaying, openPlayer) }
                            },
                        modifier = Modifier
                            .padding(horizontal = SAFE_HORIZONTAL, vertical = SAFE_VERTICAL)
                            // Down goes into the screen's content, not to the nearest thing below
                            .focusProperties { down = pageFocus.target ?: FocusRequester.Default }
                            .onSizeChanged { barHeight = with(density) { it.height.toDp() } }
                    )
                }
            }

            DeviceWarning()
        }
    }
}
