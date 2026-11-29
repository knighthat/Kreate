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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import me.knighthat.kreate3.R
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.ui.component.ArtistItem
import me.knighthat.kreate3.ui.component.ConfigSheet
import me.knighthat.kreate3.ui.component.ConfigToggle
import me.knighthat.kreate3.ui.component.FilterField
import me.knighthat.kreate3.ui.component.LabeledIconButton
import me.knighthat.kreate3.ui.component.LocalNotifier
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.previewArtists
import me.knighthat.kreate3.ui.screen.account.originFilters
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
    val live by viewModel.live.collectAsStateWithLifecycle()
    val pulling by viewModel.pulling.collectAsStateWithLifecycle()
    val choices by viewModel.filter.choices.collectAsStateWithLifecycle()
    val origins by viewModel.filter.choice.collectAsStateWithLifecycle()
    val query by viewModel.search.text.collectAsStateWithLifecycle()
    val followedOnly by viewModel.followedOnly.collectAsStateWithLifecycle()
    val notifier = LocalNotifier.current
    val nothingToPick = stringResource(R.string.snackbar_nothing_to_pick_artists)
    val scope = rememberCoroutineScope()

    // Each visit to the tab, the items of the external sources are fetched again
    LaunchedEffect(Unit) { viewModel.refresh() }

    HomeArtistsContent(
        artists = viewModel.artists.collectAsLazyPagingItems(),
        live = live,
        choices = choices,
        origins = origins,
        followedOnly = followedOnly,
        onToggleOrigin = viewModel.filter::toggle,
        query = query,
        onQueryChange = viewModel.search::type,
        onToggleFollowedOnly = viewModel::toggleFollowedOnly,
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
        modifier = modifier,
        contentPadding = contentPadding,
    )
}

/**
 * @param live the artists of the external sources, after the ones of the database
 */
@Composable
private fun HomeArtistsContent(
    artists: LazyPagingItems<MediaItem>,
    live: List<MediaItem>,
    choices: List<Origin>,
    origins: OriginChoice,
    followedOnly: Boolean,
    onToggleOrigin: (Origin) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    onToggleFollowedOnly: () -> Unit,
    onOpen: (MediaItem) -> Unit,
    onRandom: () -> Unit,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    HomeScaffold(
        title = stringResource(R.string.screen_title_artists),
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
                hint = stringResource(R.string.screen_artists_hint_search),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        sheet = { onDismiss ->
            ConfigSheet(
                onDismiss = onDismiss,
                filters = originFilters(choices, origins, onToggleOrigin),
                actions = { close ->
                    LabeledIconButton(
                        R.drawable.casino,
                        stringResource(R.string.menu_shortcut_random),
                        description = stringResource(R.string.semantic_open_random_artist),
                        enabled = artists.itemCount > 0 || live.isNotEmpty(),
                    ) { close(onRandom) }
                },
                options = {
                    ConfigToggle(
                        R.drawable.how_to_reg,
                        stringResource(R.string.menu_followed_only),
                        followedOnly,
                        onToggle = onToggleFollowedOnly,
                    )
                },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = ARTIST_ITEM_SIZE.dp),
            contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
        ) {
            items(count = artists.itemCount, key = artists.itemKey { it.mediaId }) { index ->
                artists[index]?.let { ArtistItem(it, onClick = { onOpen(it) }) }
            }
            items(live, key = { it.liveKey }) {
                ArtistItem(it, onClick = { onOpen(it) })
            }
        }
    }
}

@ScreenPreviews
@Composable
private fun HomeArtistsPreview() = PreviewTheme {
    HomeArtistsContent(
        artists = flowOf(PagingData.from(previewArtists())).collectAsLazyPagingItems(),
        live = previewArtists(Origin.YOUTUBE).take(3),
        choices = Origin.entries,
        origins = OriginChoice(),
        followedOnly = false,
        onToggleOrigin = {},
        query = "",
        onQueryChange = {},
        onToggleFollowedOnly = {},
        onOpen = {},
        onRandom = {},
        onSearch = {},
        onProfile = {},
        onSettings = {},
        refreshing = false,
        onRefresh = {},
    )
}
