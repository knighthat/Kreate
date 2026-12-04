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

package me.knighthat.kreate3.ui.screen.search

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.coroutines.flow.flowOf
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.screen_search_hint_library
import me.knighthat.kreate3.composeapp.resources.screen_search_status_no_history
import me.knighthat.kreate3.composeapp.resources.screen_search_status_no_suggestions
import me.knighthat.kreate3.composeapp.resources.screen_title_search
import me.knighthat.kreate3.composeapp.resources.section_header_recent_searches
import me.knighthat.kreate3.composeapp.resources.section_header_searches
import me.knighthat.kreate3.composeapp.resources.section_header_suggested_searches
import me.knighthat.kreate3.composeapp.resources.source_jellyfin
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.database.model.SearchHistory
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.BackButton
import me.knighthat.kreate3.ui.component.ItemRow
import me.knighthat.kreate3.ui.component.LocalTooltipSide
import me.knighthat.kreate3.ui.component.MessageHost
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.RequirementChip
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SearchButton
import me.knighthat.kreate3.ui.component.SectionTitle
import me.knighthat.kreate3.ui.component.TooltipSide
import me.knighthat.kreate3.ui.component.icon
import me.knighthat.kreate3.ui.component.openSubsonicName
import me.knighthat.kreate3.ui.component.previewAlbums
import me.knighthat.kreate3.ui.component.previewSongs
import me.knighthat.kreate3.ui.component.rememberSongTap
import me.knighthat.kreate3.ui.component.sourceRes
import me.knighthat.kreate3.ui.navigation.Tab
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel

/** How many matches the suggestions list before the searches. */
private const val SUGGESTION_LIMIT = 3

/** How far in from an end of the source chips they fade, while more of them are past it. */
private val CHIP_FADE_WIDTH = 32.dp

/** Kinds of matches, the first one wins when there is not room for all. */
private val SUGGESTION_PRIORITY = listOf(Tab.SONGS, Tab.PLAYLISTS, Tab.ALBUMS, Tab.ARTISTS)

/**
 * Turns what a row scrolled by [state] draws see-through towards an end of it while there is more
 * past that end, over at most [CHIP_FADE_WIDTH]. It goes before the `horizontalScroll`.
 */
private fun Modifier.fadingEnds(state: ScrollState): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()

            // Read here, so scrolling only draws again
            val before = state.value.toFloat()
            val after = (state.maxValue - state.value).toFloat()
            val isLtr = layoutDirection == LayoutDirection.Ltr
            val fade = CHIP_FADE_WIDTH.toPx()
            // The fade grows with what is hidden, it doesn't pop in
            val left = (if (isLtr) before else after).coerceAtMost(fade)
            val right = (if (isLtr) after else before).coerceAtMost(fade)

            if (left > 0f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.Black),
                        startX = 0f,
                        endX = left,
                    ),
                    size = Size(left, size.height),
                    blendMode = BlendMode.DstIn,
                )
            if (right > 0f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Black, Color.Transparent),
                        startX = size.width - right,
                        endX = size.width,
                    ),
                    topLeft = Offset(size.width - right, 0f),
                    size = Size(right, size.height),
                    blendMode = BlendMode.DstIn,
                )
        }

/**
 * Shows [content], an item of a scrolling row, and while it is [selected] has the row scroll until
 * it shows whole and clear of the faded ends, see [fadingEnds].
 */
@Composable
private fun ShownWhileSelected(selected: Boolean, content: @Composable () -> Unit) {
    val requester = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val margin = with(LocalDensity.current) { CHIP_FADE_WIDTH.toPx() }

    // Once it has its size, and again when that changes, like for the server's name
    LaunchedEffect(selected, size) {
        if (selected && size != IntSize.Zero)
            requester.bringIntoView(
                Rect(-margin, 0f, size.width + margin, size.height.toFloat())
            )
    }

    Box(
        Modifier
            .bringIntoViewRequester(requester)
            .onSizeChanged { size = it }
    ) {
        content()
    }
}

/**
 * A chip per origin of [origins], one selected at a time, in a row that swipes sideways when they
 * don't fit and shows the selected one, over the text box that ends in the search button. It sits
 * where the bottom bar is on other screens.
 *
 * @param server what the OpenSubsonic chip says, see [openSubsonicName]
 */
@Composable
private fun SearchInputBar(
    origin: Origin,
    origins: List<Origin>,
    server: String,
    onOriginChange: (Origin) -> Unit,
    text: String,
    placeholder: String,
    onTextChange: (String) -> Unit,
    onSearch: () -> Unit,
    focusRequester: FocusRequester,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        // The chips' touch targets leave their own room above and below them
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 8.dp),
        ) {
            val chips = rememberScrollState()
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .fadingEnds(chips)
                    .horizontalScroll(chips)
                    .padding(horizontal = 16.dp),
            ) {
                origins.forEach {
                    // By origin, the server's chip comes and goes with its switch
                    key(it) {
                        ShownWhileSelected(it == origin) {
                            RequirementChip(
                                icon = it.icon,
                                label = if (it == Origin.OPEN_SUBSONIC)
                                    server
                                else
                                    stringResource(it.sourceRes),
                                requirement = if (it == origin)
                                    Requirement.MUST_HAVE
                                else
                                    Requirement.NEUTRAL,
                                onClick = { onOriginChange(it) },
                            )
                        }
                    }
                }
            }
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = { Text(placeholder) },
                trailingIcon = { SearchButton(onSearch) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .focusRequester(focusRequester),
            )
        }
    }
}

/**
 * What kind of item a suggestion is, so rows of different kinds can share one list.
 */
@Composable
private fun KindBadge(kind: Tab) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(kind.icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = pluralStringResource(kind.noun, 1).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private class Suggestion(val kind: Tab, val item: MediaItem)

/**
 * The best [SUGGESTION_LIMIT] matches of all [results]. Each kind gives its best match, then its
 * second best, and so on, so a single kind that matched fills the list by itself. Kinds in
 * [SUGGESTION_PRIORITY] come first.
 */
private fun suggestionsOf(results: Map<Tab, LazyPagingItems<MediaItem>>): List<Suggestion> {
    val picked = mutableListOf<Suggestion>()
    for (round in 0 until SUGGESTION_LIMIT)
        for (kind in SUGGESTION_PRIORITY) {
            val found = results[kind]?.takeIf { round < it.itemCount }?.peek(round)
            if (found != null && picked.size < SUGGESTION_LIMIT) picked += Suggestion(kind, found)
        }
    return picked.sortedBy { SUGGESTION_PRIORITY.indexOf(it.kind) }
}

/**
 * Suggestions while the user types: library items that match the text, and below them the
 * earlier searches that start with it.
 */
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenAlbum: (MediaItem) -> Unit,
    onOpenArtist: (MediaItem) -> Unit,
    onOpenPlaylist: (MediaItem) -> Unit,
    onSearch: (query: String, origin: Origin) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = koinViewModel(),
) {
    val text by viewModel.text.collectAsStateWithLifecycle()
    val savedOrigin by Preferences.SEARCH_ORIGIN.collectAsStateWithLifecycle()
    val serverEnabled by Preferences.OPEN_SUBSONIC_ENABLED.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val recent by viewModel.recentSearches.collectAsStateWithLifecycle()
    val live by viewModel.liveSuggestions.collectAsStateWithLifecycle()
    val songs = viewModel.songs.collectAsLazyPagingItems()
    val albums = viewModel.albums.collectAsLazyPagingItems()
    val artists = viewModel.artists.collectAsLazyPagingItems()
    val playlists = viewModel.playlists.collectAsLazyPagingItems()
    // The saved origin, unless it is the server and the server is off now. It stays saved, so
    // the search goes back to the server once it is on again.
    val jellyfinEnabled by Preferences.JELLYFIN_ENABLED.collectAsStateWithLifecycle()
    val offered = Origin.entries.filter {
        (it != Origin.OPEN_SUBSONIC || serverEnabled) && (it != Origin.JELLYFIN || jellyfinEnabled)
    }
    val origin = Origin.entries.firstOrNull { it.name == savedOrigin }
        ?.takeIf { it in offered }
        ?: Origin.LOCAL
    LaunchedEffect(origin) { viewModel.setOrigin(origin) }
    // A suggested song plays alone, or starts a radio
    val onPlaySong = rememberSongTap(Preferences.SEARCH_SONGS_TAP_RADIO) { emptyList() }

    // Records the search and opens its results, a blank text searches for nothing
    val search = { term: String ->
        if (term.isNotBlank()) {
            viewModel.submit()
            onSearch(term.trim(), origin)
        }
    }

    // The search bar lifts itself over the keyboard; if the system also pans the window (its
    // choice for the app's unspecified mode), the bar ends up a keyboard's height too high and
    // the top bar out of sight
    val window = LocalActivity.current?.window
    DisposableEffect(window) {
        val previous = window?.attributes?.softInputMode
        // Deprecated for edge-to-edge windows, but still what keeps the system from panning
        @Suppress("DEPRECATION")
        window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        onDispose {
            if (previous == null) return@onDispose
            // An unspecified adjust keeps the one set last, so pan is set back by name
            val adjust = previous and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST
            window.setSoftInputMode(
                if (adjust != WindowManager.LayoutParams.SOFT_INPUT_ADJUST_UNSPECIFIED)
                    previous
                else
                    previous or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
            )
        }
    }

    SearchContent(
        text = text,
        query = query,
        origin = origin,
        // The server is only offered while it is in use
        origins = offered,
        server = openSubsonicName(),
        recent = recent,
        live = live,
        songs = songs,
        albums = albums,
        artists = artists,
        playlists = playlists,
        onTextChange = viewModel::setText,
        onSearch = search,
        onOriginChange = { Preferences.SEARCH_ORIGIN.update(it.name) },
        onPlaySong = onPlaySong,
        onOpenAlbum = onOpenAlbum,
        onOpenArtist = onOpenArtist,
        onOpenPlaylist = onOpenPlaylist,
        onBack = onBack,
        modifier = modifier,
    )
}

/**
 * @param text what is typed, [query] is the part the suggestions are for
 * @param origins where the user can search, [origin] is the one chosen
 * @param server what the OpenSubsonic server is called, see [openSubsonicName]
 * @param songs the songs of the library that match, like [albums], [artists] and [playlists]
 * @param onSearch records the search and opens its results
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchContent(
    text: String,
    query: String,
    origin: Origin,
    origins: List<Origin>,
    server: String,
    recent: List<SearchHistory>,
    live: LiveSuggestions,
    songs: LazyPagingItems<MediaItem>,
    albums: LazyPagingItems<MediaItem>,
    artists: LazyPagingItems<MediaItem>,
    playlists: LazyPagingItems<MediaItem>,
    onTextChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    onOriginChange: (Origin) -> Unit,
    onPlaySong: (MediaItem) -> Unit,
    onOpenAlbum: (MediaItem) -> Unit,
    onOpenArtist: (MediaItem) -> Unit,
    onOpenPlaylist: (MediaItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val suggestions = if (origin == Origin.LOCAL) {
        suggestionsOf(
            mapOf(
                Tab.SONGS to songs,
                Tab.PLAYLISTS to playlists,
                Tab.ALBUMS to albums,
                Tab.ARTISTS to artists,
            )
        )
    } else {
        live.items.map { (kind, item) -> Suggestion(kind, item) }
    }

    Scaffold(
        topBar = {
            // Below its buttons, above them is the status bar
            CompositionLocalProvider(LocalTooltipSide provides TooltipSide.BELOW) {
                TopAppBar(
                    title = { Text(stringResource(Res.string.screen_title_search)) },
                    navigationIcon = { BackButton(onBack) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceDim,
                    ),
                )
            }
        },
        bottomBar = {
            SearchInputBar(
                origin = origin,
                origins = origins,
                server = server,
                onOriginChange = onOriginChange,
                text = text,
                placeholder = when (origin) {
                    Origin.LOCAL -> stringResource(Res.string.screen_search_hint_library)
                    Origin.YOUTUBE -> stringResource(
                        R.string.screen_search_hint_source,
                        stringResource(Res.string.source_ytm)
                    )

                    Origin.JELLYFIN -> stringResource(
                        R.string.screen_search_hint_source,
                        stringResource(Res.string.source_jellyfin)
                    )

                    Origin.OPEN_SUBSONIC ->
                        stringResource(R.string.screen_search_hint_source, server)
                },
                onTextChange = onTextChange,
                onSearch = { onSearch(text) },
                focusRequester = focusRequester,
            )
        },
        // Above the search bar, the app's scaffold would put messages over it
        snackbarHost = { MessageHost() },
        containerColor = MaterialTheme.colorScheme.surfaceDim,
        modifier = modifier,
    ) { innerPadding ->
        if (suggestions.isEmpty() && live.queries.isEmpty() && recent.isEmpty()) {
            Text(
                text = when {
                    query.isEmpty() -> stringResource(Res.string.screen_search_status_no_history)
                    else -> stringResource(
                        Res.string.screen_search_status_no_suggestions,
                        stringResource(Res.string.quoted, query)
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(innerPadding)
                    .padding(16.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                items(suggestions, key = { it.kind.name + ":" + it.item.mediaId }) {
                    ItemRow(
                        item = it.item,
                        onClick = {
                            when (it.kind) {
                                Tab.ALBUMS -> onOpenAlbum(it.item)
                                Tab.ARTISTS -> onOpenArtist(it.item)
                                Tab.PLAYLISTS -> onOpenPlaylist(it.item)
                                Tab.SONGS -> onPlaySong(it.item)
                            }
                        },
                        trailing = { KindBadge(it.kind) },
                        ripple = it.kind == Tab.SONGS,
                    )
                }
                if (live.queries.isNotEmpty()) {
                    if (suggestions.isNotEmpty())
                        item(key = "live-title") { SectionTitle(stringResource(Res.string.section_header_suggested_searches)) }
                    items(live.queries, key = { "live:$it" }) { suggestion ->
                        ListItem(
                            content = { Text(suggestion) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable {
                                onTextChange(suggestion)
                                onSearch(suggestion)
                            },
                        )
                    }
                }
                if (recent.isNotEmpty()) {
                    if (suggestions.isNotEmpty() || live.queries.isNotEmpty())
                        item(key = "recent-title") {
                            SectionTitle(
                                if (text.isBlank())
                                    stringResource(Res.string.section_header_recent_searches)
                                else
                                    stringResource(Res.string.section_header_searches)
                            )
                        }
                    items(recent, key = { "recent:" + it.query }) { recentSearch ->
                        ListItem(
                            content = { Text(recentSearch.query) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable {
                                onTextChange(recentSearch.query)
                                onSearch(recentSearch.query)
                            },
                        )
                    }
                }
            }
        }
    }
}

@ScreenPreviews
@Composable
private fun SearchPreview() = PreviewTheme {
    val none = flowOf(PagingData.empty<MediaItem>()).collectAsLazyPagingItems()
    SearchContent(
        text = "Neon",
        query = "Neon",
        origin = Origin.LOCAL,
        origins = Origin.entries,
        server = "Navidrome",
        recent = listOf(SearchHistory("Neon Coast"), SearchHistory("Neon lights")),
        live = LiveSuggestions(emptyList(), emptyList()),
        songs = flowOf(PagingData.from(previewSongs().take(2))).collectAsLazyPagingItems(),
        albums = flowOf(PagingData.from(previewAlbums().take(1))).collectAsLazyPagingItems(),
        artists = none,
        playlists = none,
        onTextChange = {},
        onSearch = {},
        onOriginChange = {},
        onPlaySong = {},
        onOpenAlbum = {},
        onOpenArtist = {},
        onOpenPlaylist = {},
        onBack = {},
    )
}
