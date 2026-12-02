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
package me.knighthat.kreate3.ui.screen.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import kotlinx.coroutines.flow.flowOf
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_try_again
import me.knighthat.kreate3.composeapp.resources.error_unreachable
import me.knighthat.kreate3.composeapp.resources.screen_youtube_more_status_nothing_here
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.ui.component.AlbumItem
import me.knighthat.kreate3.ui.component.ArtistItem
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.RefreshBox
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.previewAlbums
import me.knighthat.kreate3.ui.navigation.Tab
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel

private const val ITEM_SIZE = 120

/**
 * Every item of a row of YouTube, like all the singles of an artist, as a grid. Fetched as it
 * scrolls and never stored.
 */
@Composable
fun YouTubeMoreScreen(
    onBack: () -> Unit,
    onOpen: (Tab, MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: YouTubeMoreViewModel = koinViewModel(),
) {
    YouTubeMoreContent(
        title = viewModel.title,
        items = viewModel.items.collectAsLazyPagingItems(),
        onBack = onBack,
        onOpen = onOpen,
        modifier = modifier,
        contentPadding = contentPadding,
    )
}

/**
 * @param items each with the [Tab] of its kind
 */
@Composable
private fun YouTubeMoreContent(
    title: String,
    items: LazyPagingItems<Pair<Tab, MediaItem>>,
    onBack: () -> Unit,
    onOpen: (Tab, MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val refresh = items.loadState.refresh

    DetailScaffold(title, onBack, modifier, contentPadding) { innerPadding ->
        if (items.itemCount == 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
            ) {
                when (refresh) {
                    is LoadState.Loading -> CircularProgressIndicator()
                    is LoadState.Error -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(
                                Res.string.error_unreachable,
                                stringResource(Res.string.source_ytm)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FilledTonalButton(onClick = items::retry) { Text(stringResource(Res.string.action_try_again)) }
                    }

                    else -> Text(
                        text = stringResource(Res.string.screen_youtube_more_status_nothing_here),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            return@DetailScaffold
        }

        RefreshBox(
            refreshing = refresh is LoadState.Loading,
            onRefresh = items::refresh,
            indicatorTop = innerPadding.calculateTopPadding(),
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = ITEM_SIZE.dp),
                contentPadding = innerPadding + PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(
                    count = items.itemCount,
                    key = items.itemKey { (tab, item) -> "${tab.name}:${item.mediaId}" },
                ) { index ->
                    items[index]?.let { (tab, item) ->
                        if (tab == Tab.ARTISTS)
                            ArtistItem(
                                item,
                                onClick = { onOpen(tab, item) },
                                modifier = Modifier.animateItem(),
                            )
                        else
                            AlbumItem(
                                item,
                                onClick = { onOpen(tab, item) },
                                modifier = Modifier.animateItem(),
                            )
                    }
                }
            }
        }
    }
}

@ScreenPreviews
@Composable
private fun YouTubeMorePreview() = PreviewTheme {
    YouTubeMoreContent(
        title = "Singles & EPs",
        items = flowOf(PagingData.from(previewAlbums(Origin.YOUTUBE).map { Tab.ALBUMS to it }))
            .collectAsLazyPagingItems(),
        onBack = {},
        onOpen = { _, _ -> },
    )
}
