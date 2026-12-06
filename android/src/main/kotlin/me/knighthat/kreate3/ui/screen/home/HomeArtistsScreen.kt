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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import kotlinx.coroutines.launch
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.menu_followed
import me.knighthat.kreate3.composeapp.resources.menu_shortcut_random
import me.knighthat.kreate3.composeapp.resources.screen_artists_hint_search
import me.knighthat.kreate3.composeapp.resources.screen_home_hint_sort
import me.knighthat.kreate3.composeapp.resources.screen_title_artists
import me.knighthat.kreate3.composeapp.resources.semantic_open_random_artist
import me.knighthat.kreate3.composeapp.resources.snackbar_nothing_to_pick_artists
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.model.ArtistListSort
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.ArtistItem
import me.knighthat.kreate3.ui.component.ConfigSheet
import me.knighthat.kreate3.ui.component.FilterField
import me.knighthat.kreate3.ui.component.LabeledIconButton
import me.knighthat.kreate3.ui.component.ListOrderButton
import me.knighthat.kreate3.ui.component.LocalNotifier
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.RequirementChip
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SortSheet
import me.knighthat.kreate3.ui.component.icon
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.previewArtists
import me.knighthat.kreate3.ui.screen.account.sheetFilters
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel


private const val ARTIST_ITEM_SIZE = 100

/**
 * Every artist in the library, as many to a row as fit.
 */
@Composable
fun HomeArtistsScreen(
    onOpen: (MediaItem) -> Unit,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: HomeArtistsViewModel = koinViewModel(),
) {
    val shown by viewModel.shown.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val pulling by viewModel.pulling.collectAsStateWithLifecycle()
    val choices by viewModel.filter.choices.collectAsStateWithLifecycle()
    val origins by viewModel.filter.choice.collectAsStateWithLifecycle()
    val query by viewModel.search.text.collectAsStateWithLifecycle()
    val fuzzy by viewModel.search.fuzzy.collectAsStateWithLifecycle()
    val minChars by Preferences.FUZZY_SEARCH_MIN_CHARS.collectAsStateWithLifecycle()
    val followed by viewModel.followed.collectAsStateWithLifecycle()
    val notifier = LocalNotifier.current
    val nothingToPick = stringResource(Res.string.snackbar_nothing_to_pick_artists)
    val scope = rememberCoroutineScope()

    // Each visit to the tab, the items of the external sources are fetched again
    LaunchedEffect(Unit) { viewModel.refresh() }

    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val reversed by viewModel.reversed.collectAsStateWithLifecycle()

    HomeArtistsContent(
        artists = shown,
        loading = loading,
        choices = choices,
        origins = origins,
        followed = followed,
        onToggleOrigin = viewModel.filter::toggle,
        query = query,
        onQueryChange = viewModel.search::type,
        fuzzy = fuzzy,
        onFuzzyChange = viewModel.search::setFuzzy,
        minChars = minChars,
        onToggleFollowed = viewModel::toggleFollowed,
        onOpen = onOpen,
        onRandom = {
            scope.launch {
                val picked = viewModel.random()
                if (picked != null)
                    onOpen(picked)
                else
                    notifier.post(nothingToPick)
            }
        },
        onSearch = onSearch,
        onProfile = onProfile,
        onSettings = onSettings,
        refreshing = pulling,
        onRefresh = viewModel::pull,
        sort = sort,
        reversed = reversed,
        onSortChange = { picked -> Preferences.HOME_ARTISTS_SORT.update { picked } },
        onToggleOrder = { Preferences.HOME_ARTISTS_REVERSED.update { !it } },
        modifier = modifier,
        contentPadding = contentPadding,
    )
}

/**
 * @param artists the stored artists and the live ones of the sources as one list, in the tab's order
 */
@Composable
private fun HomeArtistsContent(
    artists: SortedItems,
    loading: Boolean,
    choices: List<Origin>,
    origins: OriginChoice,
    followed: Requirement,
    onToggleOrigin: (Origin) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    fuzzy: Boolean,
    onFuzzyChange: (Boolean) -> Unit,
    minChars: Int,
    onToggleFollowed: () -> Unit,
    onOpen: (MediaItem) -> Unit,
    onRandom: () -> Unit,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    sort: List<ArtistListSort>,
    reversed: Boolean,
    onSortChange: (List<ArtistListSort>) -> Unit,
    onToggleOrder: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    var sorting by rememberSaveable { mutableStateOf(false) }

    HomeScaffold(
        title = stringResource(Res.string.screen_title_artists),
        modifier = modifier,
        contentPadding = contentPadding,
        onSearch = onSearch,
        onProfile = onProfile,
        onSettings = onSettings,
        refreshing = refreshing,
        onRefresh = onRefresh,
        search = {
            FilterField(
                text = query,
                onTextChange = onQueryChange,
                fuzzy = fuzzy,
                onFuzzyChange = onFuzzyChange,
                minChars = minChars,
                hint = stringResource(Res.string.screen_artists_hint_search),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        sheet = { onDismiss ->
            ConfigSheet(
                onDismiss = onDismiss,
                filters = sheetFilters(choices, origins, onToggleOrigin) {
                    RequirementChip(
                        R.drawable.how_to_reg,
                        stringResource(Res.string.menu_followed),
                        followed,
                        onToggleFollowed,
                    )
                },
                actions = { close ->
                    LabeledIconButton(
                        R.drawable.casino,
                        stringResource(Res.string.menu_shortcut_random),
                        description = stringResource(Res.string.semantic_open_random_artist),
                        enabled = artists.items.isNotEmpty(),
                    ) { close(onRandom) }
                },
            )
        },
        actions = {
            ListOrderButton(
                reversed = reversed,
                onClick = onToggleOrder,
                onLongClick = { sorting = true },
                loading = loading,
            )
        },
    ) { padding ->
        val gridState = rememberLazyGridState()
        ScrollToTopOnOrder(gridState, artists.order)
        KeepAtTopOnInsert(gridState, artists.items)

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = ARTIST_ITEM_SIZE.dp),
            contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
        ) {
            items(artists.items, key = { it.listKey }) {
                ArtistItem(it, onClick = { onOpen(it) }, modifier = Modifier.animateItem())
            }
        }
    }

    if (sorting)
        SortSheet(
            choices = ArtistListSort.entries,
            selected = sort,
            onChange = onSortChange,
            onDismiss = { sorting = false },
            label = ArtistListSort::labelRes,
            icon = ArtistListSort::icon,
            hint = Res.string.screen_home_hint_sort,
        )
}

@ScreenPreviews
@Composable
private fun HomeArtistsPreview() = PreviewTheme {
    HomeArtistsContent(
        artists = SortedItems(previewArtists() + previewArtists(Origin.YOUTUBE).take(3), ""),
        loading = false,
        choices = Origin.entries,
        origins = OriginChoice(),
        followed = Requirement.NEUTRAL,
        onToggleOrigin = {},
        query = "",
        onQueryChange = {},
        fuzzy = true,
        onFuzzyChange = {},
        minChars = 3,
        onToggleFollowed = {},
        onOpen = {},
        onRandom = {},
        onSearch = {},
        onProfile = {},
        onSettings = {},
        refreshing = false,
        onRefresh = {},
        sort = listOf(ArtistListSort.NAME),
        reversed = false,
        onSortChange = {},
        onToggleOrder = {},
    )
}
