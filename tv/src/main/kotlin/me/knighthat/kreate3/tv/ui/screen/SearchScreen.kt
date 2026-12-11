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

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import coil3.compose.AsyncImage
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.screen_search_status_no_history
import me.knighthat.kreate3.composeapp.resources.screen_search_status_no_suggestions
import me.knighthat.kreate3.composeapp.resources.section_header_recent_searches
import me.knighthat.kreate3.composeapp.resources.section_header_searches
import me.knighthat.kreate3.composeapp.resources.section_header_suggested_searches
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.tv.ui.component.ActionButton
import me.knighthat.kreate3.tv.ui.component.LibraryTab
import me.knighthat.kreate3.tv.ui.component.OnScreenKeyboard
import me.knighthat.kreate3.tv.ui.component.UNSELECTED_ALPHA
import me.knighthat.kreate3.tv.ui.component.cardCover
import me.knighthat.kreate3.tv.ui.component.hardwareTyping
import me.knighthat.kreate3.tv.ui.component.rememberSongClick
import me.knighthat.kreate3.ui.component.sourceRes
import me.knighthat.kreate3.ui.navigation.Tab
import me.knighthat.kreate3.ui.screen.search.SearchViewModel
import org.jetbrains.compose.resources.pluralStringResource
import org.koin.androidx.compose.koinViewModel
import me.knighthat.kreate3.composeapp.R as AppR
import me.knighthat.kreate3.ui.navigation.Route as AppRoute
import org.jetbrains.compose.resources.stringResource as stringResourceOf

/** Share of the screen's height the keyboard takes. */
private const val KEYBOARD_HEIGHT_FRACTION = 0.2f

/** How many library items a search of the library suggests. */
private const val SUGGESTION_LIMIT = 6

/** Kinds of the library's matches, in the order their suggestions are picked and listed. */
private val SUGGESTION_PRIORITY = listOf(Tab.SONGS, Tab.PLAYLISTS, Tab.ALBUMS, Tab.ARTISTS)

/** The library page of a kind of item. */
internal val Tab.libraryTab: LibraryTab
    get() = when (this) {
        Tab.SONGS -> LibraryTab.SONGS
        Tab.ALBUMS -> LibraryTab.ALBUMS
        Tab.ARTISTS -> LibraryTab.ARTISTS
        Tab.PLAYLISTS -> LibraryTab.PLAYLISTS
    }

/** An item suggested for what is typed, and the kind it is. */
private class Suggestion(val kind: Tab, val item: MediaItem)

/**
 * The best [SUGGESTION_LIMIT] matches of all [results], like the phone's: each kind gives its best
 * match, then its second best, and so on, so a single kind that matched fills the list by itself.
 * Kinds in [SUGGESTION_PRIORITY] come first.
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
 * What a search finds, with the way to type it at the top: the search box over the sources to
 * search, the on-screen keyboard (the sources take the width left of it) and under it Backspace,
 * Clear and Search. The rest of the screen is split in half: whole searches on the start side
 * (what YouTube suggests, then the earlier searches starting with what is typed), the items that
 * match already on the end side (the library's, or what YouTube or the server suggests). The
 * phone's search view model finds them.
 *
 * @param onQueryChange called with the change to make to the query, applied to the query as it is
 * then, so keys pressed faster than the screen redraws all count
 * @param onOpen opens the page of a suggested album, artist or playlist
 * @param onSearch opens what the search of the query in the origin finds
 */
@Composable
fun SearchScreen(
    query: String,
    onQueryChange: ((String) -> String) -> Unit,
    onOpen: (AppRoute) -> Unit,
    onSearch: (query: String, origin: Origin) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = koinViewModel(),
) {
    val serverEnabled by Preferences.OPEN_SUBSONIC_ENABLED.collectAsStateWithLifecycle()
    val jellyfinEnabled by Preferences.JELLYFIN_ENABLED.collectAsStateWithLifecycle()
    val savedOrigin by Preferences.SEARCH_ORIGIN.collectAsStateWithLifecycle()

    // The same sources and fallback as the phone's search: the server only while it is in use
    val origins = Origin.entries.filter {
        (it != Origin.JELLYFIN || jellyfinEnabled) && (it != Origin.OPEN_SUBSONIC || serverEnabled)
    }
    val origin = Origin.entries.firstOrNull { it.name == savedOrigin }
        ?.takeIf { it in origins }
        ?: Origin.LOCAL

    // The query lives in the app, so it outlasts the screen; the view model follows it
    LaunchedEffect(query) { viewModel.setText(query) }
    LaunchedEffect(origin) { viewModel.setOrigin(origin) }

    val recent by viewModel.recentSearches.collectAsStateWithLifecycle()
    val live by viewModel.liveSuggestions.collectAsStateWithLifecycle()
    val songs = viewModel.songs.collectAsLazyPagingItems()
    val albums = viewModel.albums.collectAsLazyPagingItems()
    val artists = viewModel.artists.collectAsLazyPagingItems()
    val playlists = viewModel.playlists.collectAsLazyPagingItems()

    val items = if (origin == Origin.LOCAL) {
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

    // A suggested song plays alone, or starts a radio, like the phone's
    val onPlaySong = rememberSongClick(Preferences.SEARCH_SONGS_TAP_RADIO) { emptyList() }

    // Records the search and opens its results, a blank one searches for nothing
    fun search(term: String) {
        if (term.isBlank()) return
        viewModel.setText(term)
        viewModel.submit()
        onSearch(term.trim(), origin)
    }

    SearchContent(
        query = query,
        origins = origins,
        origin = origin,
        suggestedSearches = live.queries,
        recentSearches = recent.map { it.query },
        items = items,
        onOriginChange = { Preferences.SEARCH_ORIGIN.update(it.name) },
        onQueryChange = onQueryChange,
        onSearch = ::search,
        onSearchClick = { term ->
            onQueryChange { term }
            search(term)
        },
        onItemClick = { suggestion ->
            if (suggestion.kind == Tab.SONGS)
                onPlaySong(suggestion.item)
            else
                detailRoute(suggestion.kind.libraryTab, suggestion.item)?.let(onOpen)
        },
        modifier = modifier
    )
}

/**
 * @param suggestedSearches whole searches YouTube suggests, [recentSearches] the earlier ones
 * @param onSearch searches the text given
 * @param onSearchClick types the search picked and searches it
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchContent(
    query: String,
    origins: List<Origin>,
    origin: Origin,
    suggestedSearches: List<String>,
    recentSearches: List<String>,
    items: List<Suggestion>,
    onOriginChange: (Origin) -> Unit,
    onQueryChange: ((String) -> String) -> Unit,
    onSearch: (String) -> Unit,
    onSearchClick: (String) -> Unit,
    onItemClick: (Suggestion) -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboardFocus = remember { FocusRequester() }

    // Selecting the search tab is the wish to type
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { keyboardFocus.requestFocus() }
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .hardwareTyping(
                onType = { char -> onQueryChange { it + char } },
                // No Enter: it presses what has the cursor, searching is the Search button's
                onBackspace = { onQueryChange { it.dropLast(1) } }
            )
    ) {
        val totalWidth = maxWidth

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = totalWidth * 0.1f)
                .padding(top = 16.dp)
        ) {
            Row(Modifier.fillMaxWidth()) {
                // Takes what the keyboard leaves, and keeps its place when there is nothing to
                // choose
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchBox(query)
                    if (origins.size > 1) {
                        // Side by side, wrapping to the next line when the column is full
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            origins.forEach {
                                FilterChip(
                                    selected = it == origin,
                                    onClick = { onOriginChange(it) },
                                    label = { Text(stringResourceOf(it.sourceRes)) }
                                )
                            }
                        }
                    }
                }

                Column(Modifier.width(totalWidth * 0.4f)) {
                    OnScreenKeyboard(
                        onType = { char -> onQueryChange { it + char } },
                        modifier = Modifier
                            .height(LocalConfiguration.current.screenHeightDp.dp * KEYBOARD_HEIGHT_FRACTION)
                            .focusRequester(keyboardFocus)
                    )
                    Row(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .height(48.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ActionButton(stringResource(R.string.action_backspace)) {
                            onQueryChange { it.dropLast(1) }
                        }
                        ActionButton(stringResource(AppR.string.action_clear)) { onQueryChange { "" } }
                        ActionButton(stringResource(AppR.string.action_search)) { onSearch(query) }
                    }
                }
            }

            // The two halves of what is left
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp)
            ) {
                SearchSuggestions(
                    query = query.trim(),
                    suggested = suggestedSearches,
                    recent = recentSearches,
                    onClick = onSearchClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(items, key = { it.kind.name + ":" + it.item.mediaId }) {
                        ItemSuggestionRow(
                            suggestion = it,
                            onClick = { onItemClick(it) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

/**
 * Whole searches to pick: the [suggested] ones under their heading, then the [recent] ones under
 * theirs, "Recent searches" while nothing is typed. A heading shows only while the other list has
 * rows too, like the phone's. With neither, a line saying why the side is empty.
 */
@Composable
private fun SearchSuggestions(
    query: String,
    suggested: List<String>,
    recent: List<String>,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dimmed = MaterialTheme.colorScheme.onSurface.copy(alpha = UNSELECTED_ALPHA)

    if (suggested.isEmpty() && recent.isEmpty()) {
        Text(
            text = if (query.isEmpty()) {
                stringResourceOf(Res.string.screen_search_status_no_history)
            } else {
                stringResourceOf(
                    Res.string.screen_search_status_no_suggestions,
                    stringResourceOf(Res.string.quoted, query)
                )
            },
            style = MaterialTheme.typography.bodyLarge,
            color = dimmed,
            modifier = modifier.padding(horizontal = 12.dp)
        )
        return
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val bothShown = suggested.isNotEmpty() && recent.isNotEmpty()
        if (suggested.isNotEmpty()) {
            if (bothShown)
                item(key = "suggested-title") {
                    Heading(
                        stringResourceOf(Res.string.section_header_suggested_searches),
                        Modifier.animateItem()
                    )
                }
            items(suggested, key = { "suggested:$it" }) {
                SearchRow(it, AppR.drawable.search, { onClick(it) }, Modifier.animateItem())
            }
        }
        if (recent.isNotEmpty()) {
            if (bothShown)
                item(key = "recent-title") {
                    Heading(
                        text = if (query.isEmpty())
                            stringResourceOf(Res.string.section_header_recent_searches)
                        else
                            stringResourceOf(Res.string.section_header_searches),
                        modifier = Modifier.animateItem()
                    )
                }
            items(recent, key = { "recent:$it" }) {
                SearchRow(it, AppR.drawable.history, { onClick(it) }, Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun Heading(text: String, modifier: Modifier = Modifier) =
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = UNSELECTED_ALPHA),
        modifier = modifier.padding(start = 12.dp, top = 8.dp, bottom = 4.dp)
    )

/** Outline of a row while it has the cursor. */
@Composable
private fun rowOutline(interactionSource: MutableInteractionSource): Color {
    val isFocused by interactionSource.collectIsFocusedAsState()
    val outline by animateColorAsState(
        if (isFocused) MaterialTheme.colorScheme.onSurface else Color.Transparent
    )
    return outline
}

/** A whole search, the [icon] saying where it comes from; outlined while it has the cursor. */
@Composable
private fun SearchRow(
    text: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val outline = rowOutline(interactionSource)
    val shape = RoundedCornerShape(8.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(3.dp, outline, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = UNSELECTED_ALPHA),
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * A suggested item: cover (round for an artist), name over its subtitle, and the kind it is at
 * the end. Outlined while it has the cursor.
 */
@Composable
private fun ItemSuggestionRow(
    suggestion: Suggestion,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val outline = rowOutline(interactionSource)
    val shape = RoundedCornerShape(8.dp)
    val metadata = suggestion.item.mediaMetadata
    val subtitle = (metadata.subtitle ?: metadata.artist)?.toString()
    val cover = remember(suggestion.item) { suggestion.item.cardCover }
    val coverShape = if (suggestion.kind == Tab.ARTISTS) CircleShape else RoundedCornerShape(4.dp)
    val dimmed = MaterialTheme.colorScheme.onSurface.copy(alpha = UNSELECTED_ALPHA)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(3.dp, outline, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(coverShape)
        ) {
            // Under the picture, so it stays while a cover loads or there is none
            Icon(
                painter = painterResource(suggestion.kind.icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                modifier = Modifier.size(24.dp)
            )
            if (cover != null)
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = metadata.title?.toString().orEmpty(),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = dimmed,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
        }
        Text(
            text = pluralStringResource(suggestion.kind.noun, 1)
                .replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.labelMedium,
            color = dimmed
        )
    }
}

/**
 * Shows what is typed, or the hint while nothing is. It is typed on the keyboard, so it takes no
 * cursor and can't be selected.
 */
@Composable
private fun SearchBox(query: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, colors.outline, CircleShape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(AppR.drawable.search),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = colors.onSurface
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = query.ifEmpty { stringResource(R.string.tab_search) },
            color = if (query.isEmpty()) colors.onSurface.copy(alpha = 0.5f) else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun SearchScreenPreview() {
    fun item(title: String, subtitle: String) = MediaItem.Builder()
        .setMediaId(title)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setSubtitle(subtitle).build())
        .build()

    SearchContent(
        query = "neon",
        origins = Origin.entries - Origin.JELLYFIN,
        origin = Origin.YOUTUBE,
        suggestedSearches = listOf("neon harbor", "neon harbor midnight avenue", "neon lights"),
        recentSearches = listOf("neon coast"),
        items = listOf(
            Suggestion(Tab.SONGS, item("Midnight Avenue", "Neon Harbor")),
            Suggestion(Tab.ALBUMS, item("Paper Lanterns", "Neon Harbor · 2024")),
            Suggestion(Tab.ARTISTS, item("Neon Harbor", "1.2M monthly audience")),
        ),
        onOriginChange = {},
        onQueryChange = {},
        onSearch = {},
        onSearchClick = {},
        onItemClick = {}
    )
}
