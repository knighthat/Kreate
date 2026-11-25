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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalRippleConfiguration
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.screen_search_status_no_history
import me.knighthat.kreate3.composeapp.resources.screen_search_status_no_suggestions
import me.knighthat.kreate3.composeapp.resources.section_header_recent_searches
import me.knighthat.kreate3.composeapp.resources.section_header_searches
import me.knighthat.kreate3.composeapp.resources.section_header_suggested_searches
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.database.model.SearchHistory
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.BackButton
import me.knighthat.kreate3.ui.component.ConfigButton
import me.knighthat.kreate3.ui.component.ConfigSheet
import me.knighthat.kreate3.ui.component.ItemRow
import me.knighthat.kreate3.ui.component.LocalTooltipSide
import me.knighthat.kreate3.ui.component.MessageHost
import me.knighthat.kreate3.ui.component.MiniPlayerSpace
import me.knighthat.kreate3.ui.component.PlaybackMiniPlayer
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SearchButton
import me.knighthat.kreate3.ui.component.SectionTitle
import me.knighthat.kreate3.ui.component.TooltipSide
import me.knighthat.kreate3.ui.component.labelsOfResources
import me.knighthat.kreate3.ui.component.openSubsonicName
import me.knighthat.kreate3.ui.component.previewAlbums
import me.knighthat.kreate3.ui.component.previewSongs
import me.knighthat.kreate3.ui.component.rememberMiniPlayerSpace
import me.knighthat.kreate3.ui.component.rememberSongTap
import me.knighthat.kreate3.ui.component.sourceRes
import me.knighthat.kreate3.ui.navigation.Tab
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import kotlin.math.abs

/** How many matches the suggestions list before the searches. */
private const val SUGGESTION_LIMIT = 3

/** Size and opacity of an item one place away from the middle, the middle one is `1`. */
private const val SIDE_SCALE = 0.75f
private const val SIDE_ALPHA = 0.5f

/** Kinds of matches, the first one wins when there is not room for all. */
private val SUGGESTION_PRIORITY = listOf(Tab.SONGS, Tab.PLAYLISTS, Tab.ALBUMS, Tab.ARTISTS)

/** The middle of the visible part, where offsets of the items are counted from. */
private val LazyListState.middle: Float
    get() = layoutInfo.run { (viewportStartOffset + viewportEndOffset) / 2f }

/** Index of the item closest to the middle, `null` before the row is laid out. */
private fun LazyListState.centeredIndex(): Int? =
    layoutInfo.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2f - middle) }?.index

/** How far the item at [index] is from the middle, `0` there, `1` one place or more away. */
private fun LazyListState.distanceFromMiddle(index: Int): Float {
    val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: return 1f
    return (abs(item.offset + item.size / 2f - middle) / item.size).coerceIn(0f, 1f)
}

/**
 * A row that keeps the [selected] item in the middle, with the items before and after it smaller
 * on either side. Each item shows once, so the first and last have a side to themselves.
 *
 * Swiping snaps the nearest item to the middle and selects it; tapping an item slides it there.
 */
@Composable
fun <T> CenteredPicker(
    items: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val selectedIndex = items.indexOf(selected).coerceAtLeast(0)
    // The padding before the first item lets the first visible one sit in the middle
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val scope = rememberCoroutineScope()
    val currentItems by rememberUpdatedState(items)
    val currentOnSelect by rememberUpdatedState(onSelect)

    // Once a swipe or a tap settles, the item in the middle is the chosen one
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect {
                state.centeredIndex()?.let { currentItems.getOrNull(it)?.let(currentOnSelect) }
            }
    }

    // Chosen elsewhere: bring it to the middle
    LaunchedEffect(selectedIndex, items.size) {
        val centered = state.centeredIndex() ?: return@LaunchedEffect
        if (centered == selectedIndex || state.isScrollInProgress) return@LaunchedEffect
        state.animateScrollToItem(selectedIndex)
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Three places across: the middle one and one on each side
        val itemWidth = maxWidth / 3
        val fill = MaterialTheme.colorScheme.secondaryContainer
        val onFill = MaterialTheme.colorScheme.onSecondaryContainer

        LazyRow(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Center),
            contentPadding = PaddingValues(horizontal = itemWidth),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .selectableGroup(),
        ) {
            items(count = items.size) { index ->
                val item = items[index]
                val isSelected = index == selectedIndex

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(itemWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            val distance = state.distanceFromMiddle(index)
                            val scale = lerp(1f, SIDE_SCALE, distance)
                            scaleX = scale
                            scaleY = scale
                            alpha = lerp(1f, SIDE_ALPHA, distance)
                        }
                        .padding(horizontal = 4.dp)
                        // The fill fades in as the item reaches the middle
                        .drawBehind {
                            val strength = 1f - state.distanceFromMiddle(index)
                            drawRoundRect(
                                color = fill.copy(alpha = fill.alpha * strength),
                                cornerRadius = CornerRadius(size.height / 2),
                            )
                        }
                        .semantics {
                            role = Role.RadioButton
                            this.selected = isSelected
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = true,
                            onClickLabel = stringResource(R.string.semantic_select_source),
                            role = Role.RadioButton,
                            onClick = { scope.launch { state.animateScrollToItem(index) } }
                        ),
                ) {
                    Text(
                        text = label(item),
                        style = MaterialTheme.typography.titleSmall,
                        color = onFill,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            }
        }
    }
}


/**
 * The text box with its two buttons, it sits where the bottom bar is on other screens.
 */
@Composable
private fun SearchInputBar(
    text: String,
    placeholder: String,
    onTextChange: (String) -> Unit,
    onSearch: () -> Unit,
    onConfig: () -> Unit,
    focusRequester: FocusRequester,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = { Text(placeholder) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
            )
            ConfigButton(onConfig)
            SearchButton(onSearch)
        }
    }
}

/**
 * Chooses where to search, one of [origins], and which kinds of items the suggestions show.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SearchSheet(
    origin: Origin,
    origins: List<Origin>,
    onOriginChange: (Origin) -> Unit,
    categories: Set<Tab>,
    onCategoryChange: (Tab, Boolean) -> Unit,
    onDismiss: () -> Unit,
) = ConfigSheet(
    onDismiss = onDismiss,
    actions = null,
    options = {
        SectionTitle(stringResource(R.string.section_header_source))
        CenteredPicker(
            items = origins,
            selected = origin,
            onSelect = onOriginChange,
            label = labelsOfResources(Origin.entries) { it.sourceRes },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        SectionTitle(stringResource(R.string.section_header_look_for))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            // Remove ripple effect on select
            CompositionLocalProvider(LocalRippleConfiguration provides null) {
                Tab.entries.forEach {
                    FilterChip(
                        selected = it in categories,
                        onClick = { onCategoryChange(it, it !in categories) },
                        label = {
                            Text(
                                pluralStringResource(
                                    it.noun,
                                    2
                                ).replaceFirstChar { it.uppercase() })
                        },
                    )
                }
            }
        }
        // 24 dp under the chips with the sheet's own 16
        Spacer(Modifier.height(8.dp))
    },
)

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
    onSearch: (query: String, origin: Origin, tab: Tab) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = koinViewModel(),
) {
    val text by viewModel.text.collectAsStateWithLifecycle()
    val savedOrigin by Preferences.SEARCH_ORIGIN.collectAsStateWithLifecycle()
    val serverEnabled by Preferences.OPEN_SUBSONIC_ENABLED.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val origin by viewModel.origin.collectAsStateWithLifecycle()
    val recent by viewModel.recentSearches.collectAsStateWithLifecycle()
    val live by viewModel.liveSuggestions.collectAsStateWithLifecycle()
    val songs = viewModel.songs.collectAsLazyPagingItems()
    val albums = viewModel.albums.collectAsLazyPagingItems()
    val artists = viewModel.artists.collectAsLazyPagingItems()
    val playlists = viewModel.playlists.collectAsLazyPagingItems()
    // A suggested song plays alone, or starts a radio
    val onPlaySong = rememberSongTap(Preferences.SEARCH_SONGS_TAP_RADIO) { emptyList() }

    // Records the search and opens its results, a blank text searches for nothing
    val search = { term: String ->
        if (term.isNotBlank()) {
            viewModel.submit()
            // Opens on the first chosen kind, from the left
            onSearch(term.trim(), origin, Tab.entries.firstOrNull { it in categories } ?: Tab.SONGS)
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

    // The saved origin, unless it is the server and the server is off now. It stays saved, so
    // the search goes back to the server once it is on again.
    LaunchedEffect(savedOrigin, serverEnabled) {
        val origin = Origin.entries.firstOrNull { it.name == savedOrigin }
            ?.takeIf { it != Origin.OPEN_SUBSONIC || serverEnabled }
        viewModel.setOrigin(origin ?: Origin.LOCAL)
    }

    SearchContent(
        text = text,
        query = query,
        origin = origin,
        // The server is only offered while it is in use
        origins = Origin.entries.filter { it != Origin.OPEN_SUBSONIC || serverEnabled },
        categories = categories,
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
        onCategoryChange = viewModel::setCategory,
        onPlaySong = onPlaySong,
        onOpenAlbum = onOpenAlbum,
        onOpenArtist = onOpenArtist,
        onOpenPlaylist = onOpenPlaylist,
        onBack = onBack,
        modifier = modifier,
        miniPlayer = { PlaybackMiniPlayer(it) },
    )
}

/**
 * @param text what is typed, [query] is the part the suggestions are for
 * @param origins where the user can search, [origin] is the one chosen
 * @param server what the OpenSubsonic server is called, see [openSubsonicName]
 * @param songs the songs of the library that match, like [albums], [artists] and [playlists]
 * @param onSearch records the search and opens its results
 * @param miniPlayer the mini player above the search bar, measured into the space it is given
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchContent(
    text: String,
    query: String,
    origin: Origin,
    origins: List<Origin>,
    categories: Set<Tab>,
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
    onCategoryChange: (Tab, Boolean) -> Unit,
    onPlaySong: (MediaItem) -> Unit,
    onOpenAlbum: (MediaItem) -> Unit,
    onOpenArtist: (MediaItem) -> Unit,
    onOpenPlaylist: (MediaItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    miniPlayer: @Composable (MiniPlayerSpace) -> Unit,
) {
    var showConfig by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val suggestions = if (origin == Origin.LOCAL) {
        suggestionsOf(
            mapOf(
                Tab.SONGS to songs,
                Tab.PLAYLISTS to playlists,
                Tab.ALBUMS to albums,
                Tab.ARTISTS to artists,
            ).filterKeys { it in categories }
        )
    } else {
        live.items
            // Online catalogs suggest every kind, only the chosen ones show
            .filter { (kind, _) -> kind in categories }
            .map { (kind, item) -> Suggestion(kind, item) }
    }

    val miniPlayerSpace = rememberMiniPlayerSpace()
    Scaffold(
        topBar = {
            // Below its buttons, above them is the status bar
            CompositionLocalProvider(LocalTooltipSide provides TooltipSide.BELOW) {
                TopAppBar(
                    title = { Text(stringResource(R.string.screen_title_search)) },
                    navigationIcon = { BackButton(onBack) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceDim,
                    ),
                )
            }
        },
        bottomBar = {
            // The search bar stays last, next to the keyboard
            Column {
                miniPlayer(miniPlayerSpace)
                SearchInputBar(
                    text = text,
                    placeholder = when (origin) {
                        Origin.LOCAL -> stringResource(R.string.screen_search_hint_library)
                        Origin.YOUTUBE -> stringResource(
                            R.string.screen_search_hint_source,
                            stringResource(Res.string.source_ytm)
                        )

                        Origin.OPEN_SUBSONIC ->
                            stringResource(R.string.screen_search_hint_source, server)
                    },
                    onTextChange = onTextChange,
                    onSearch = { onSearch(text) },
                    onConfig = { showConfig = true },
                    focusRequester = focusRequester,
                )
            }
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
            // Clear of the search bar, but running under the mini player, see MiniPlayerSpace
            LazyColumn(
                contentPadding = miniPlayerSpace.inside,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(miniPlayerSpace.outside(innerPadding)),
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
                            headlineContent = { Text(suggestion) },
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
                            headlineContent = { Text(recentSearch.query) },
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

    if (showConfig)
        SearchSheet(
            origin = origin,
            origins = origins,
            onOriginChange = onOriginChange,
            categories = categories,
            onCategoryChange = onCategoryChange,
            onDismiss = { showConfig = false },
        )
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
        categories = Tab.entries.toSet(),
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
        onCategoryChange = { _, _ -> },
        onPlaySong = {},
        onOpenAlbum = {},
        onOpenArtist = {},
        onOpenPlaylist = {},
        onBack = {},
        miniPlayer = {},
    )
}
