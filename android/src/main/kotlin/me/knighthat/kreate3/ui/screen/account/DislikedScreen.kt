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

package me.knighthat.kreate3.ui.screen.account

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_undislike
import me.knighthat.kreate3.composeapp.resources.constant_playlist_song_sort_disliked_at
import me.knighthat.kreate3.composeapp.resources.dialog_title_undislike_all
import me.knighthat.kreate3.composeapp.resources.menu_shortcut_undislike
import me.knighthat.kreate3.composeapp.resources.screen_disliked_hint_search
import me.knighthat.kreate3.composeapp.resources.screen_home_hint_sort
import me.knighthat.kreate3.composeapp.resources.screen_title_disliked
import me.knighthat.kreate3.composeapp.resources.semantic_undislike_displayed_songs
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.model.PlaylistSongSort
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.ConfigButton
import me.knighthat.kreate3.ui.component.ConfigSheet
import me.knighthat.kreate3.ui.component.FilterField
import me.knighthat.kreate3.ui.component.KreateDialog
import me.knighthat.kreate3.ui.component.LabeledIconButton
import me.knighthat.kreate3.ui.component.ListOrderButton
import me.knighthat.kreate3.ui.component.LocalNotifier
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SongItem
import me.knighthat.kreate3.ui.component.SortSheet
import me.knighthat.kreate3.ui.component.icon
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.playTapped
import me.knighthat.kreate3.ui.component.previewSongs
import me.knighthat.kreate3.ui.screen.detail.DetailScaffold
import me.knighthat.kreate3.ui.screen.home.OriginChoice
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * The songs the active user disliked, which every other list hides, each with how long ago it
 * was disliked, most recently disliked first. A tap plays the song alone.
 *
 * @param contentPadding room the list adds after its rows, e.g. so the last one can scroll clear
 * of what floats over the screen
 */
@Composable
fun DislikedScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: DislikedViewModel = koinViewModel(),
) {
    val choices by viewModel.choices.collectAsStateWithLifecycle()
    val selected by viewModel.origins.collectAsStateWithLifecycle()
    val query by viewModel.search.text.collectAsStateWithLifecycle()
    val fuzzy by viewModel.search.fuzzy.collectAsStateWithLifecycle()
    val minChars by Preferences.FUZZY_SEARCH_MIN_CHARS.collectAsStateWithLifecycle()
    val sort by viewModel.order.sort.collectAsStateWithLifecycle()
    val reversed by viewModel.order.reversed.collectAsStateWithLifecycle()

    val playback = koinInject<PlaybackController>()
    val notifier = LocalNotifier.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    DislikedContent(
        songs = viewModel.songs.collectAsLazyPagingItems(),
        choices = choices,
        selected = selected,
        sort = sort,
        reversed = reversed,
        onSortChange = viewModel.order::pick,
        onBack = onBack,
        onToggleOrigin = viewModel::toggleOrigin,
        query = query,
        onQueryChange = viewModel.search::type,
        fuzzy = fuzzy,
        onFuzzyChange = viewModel.search::setFuzzy,
        minChars = minChars,
        onToggleOrder = viewModel.order::toggle,
        onPlay = { row ->
            scope.launch {
                withContext(Dispatchers.Default) {
                    playback.playTapped(resources, row.item, listOf(row.item), radio = false)
                }?.let(notifier::post)
            }
        },
        onUndislikeAll = { viewModel.undislikeAll(notifier::post) },
        modifier = modifier,
        contentPadding = contentPadding,
    )
}

/** The fields of the page's sheet: the time of the dislike, and what a song has of its own. */
private val DISLIKED_SORTS =
    PlaylistSongSort.entries - PlaylistSongSort.POSITION - PlaylistSongSort.TOTAL_PLAY_TIME -
            PlaylistSongSort.RELATIVE_PLAY_TIME

@Composable
private fun DislikedContent(
    songs: LazyPagingItems<DislikedRow>,
    choices: List<Origin>,
    selected: OriginChoice,
    sort: List<PlaylistSongSort>,
    reversed: Boolean,
    onSortChange: (List<PlaylistSongSort>) -> Unit,
    onBack: () -> Unit,
    onToggleOrigin: (Origin) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    fuzzy: Boolean,
    onFuzzyChange: (Boolean) -> Unit,
    minChars: Int,
    onToggleOrder: () -> Unit,
    onPlay: (DislikedRow) -> Unit,
    onUndislikeAll: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    // A search is a filter too: the empty text and the dialog speak of what's shown
    val filtered = !selected.isEmpty || query.isNotBlank()
    val empty = songs.loadState.refresh is LoadState.NotLoading && songs.itemCount == 0
    val listState = rememberLazyListState()

    // Another order or filter starts at the top, coming back to the page keeps the place
    val listQuery = if (songs.itemCount > 0) songs.peek(0)?.query else null
    var shownQuery by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(listQuery) {
        if (listQuery == null || listQuery == shownQuery) return@LaunchedEffect
        if (shownQuery != null) listState.scrollToItem(0)
        shownQuery = listQuery
    }
    var confirmUndislike by rememberSaveable { mutableStateOf(false) }
    var configuring by rememberSaveable { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf(false) }

    if (confirmUndislike)
        UndislikeAllDialog(
            filtered = filtered,
            onConfirm = {
                confirmUndislike = false
                onUndislikeAll()
            },
            onDismiss = { confirmUndislike = false },
        )

    DetailScaffold(
        title = stringResource(Res.string.screen_title_disliked),
        onBack = onBack,
        modifier = modifier,
        contentPadding = contentPadding,
        actions = {
            ListOrderButton(
                reversed = reversed,
                onClick = onToggleOrder,
                onLongClick = { sorting = true },
                loading = sort.any { it.readsHistory } &&
                        songs.loadState.refresh is LoadState.Loading,
            )
            ConfigButton({ configuring = true })
        },
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            // Nothing to search on a page with no songs at all
            if (!empty || filtered)
                FilterField(
                    text = query,
                    onTextChange = onQueryChange,
                    fuzzy = fuzzy,
                    onFuzzyChange = onFuzzyChange,
                    minChars = minChars,
                    hint = stringResource(Res.string.screen_disliked_hint_search),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )

            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (empty)
                    item(key = "empty") {
                        Text(
                            stringResource(
                                if (filtered)
                                    R.string.screen_disliked_status_no_matches
                                else
                                    R.string.screen_disliked_status_nothing_disliked
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillParentMaxSize()
                                .wrapContentSize(Alignment.Center),
                        )
                    }

                items(
                    count = songs.itemCount,
                    key = songs.itemKey { "${it.query}:${it.item.mediaId}" },
                ) { index ->
                    songs[index]?.let { row ->
                        SongItem(
                            item = row.item,
                            onClick = { onPlay(row) },
                            // Every song here is disliked
                            showDisliked = false,
                            trailing = {
                                Text(row.time, style = MaterialTheme.typography.labelMedium)
                            },
                        )
                    }
                }
            }
        }
    }

    if (sorting)
        SortSheet(
            choices = DISLIKED_SORTS,
            selected = sort,
            onChange = onSortChange,
            onDismiss = { sorting = false },
            label = { if (it == PlaylistSongSort.LIKED_AT) Res.string.constant_playlist_song_sort_disliked_at else it.labelRes },
            icon = { if (it == PlaylistSongSort.LIKED_AT) R.drawable.thumb_down_outline else it.icon },
            hint = Res.string.screen_home_hint_sort,
        )

    if (configuring)
        ConfigSheet(
            onDismiss = { configuring = false },
            filters = sheetFilters(choices, selected, onToggleOrigin),
            actions = { close ->
                LabeledIconButton(
                    R.drawable.thumb_down_outline,
                    stringResource(Res.string.menu_shortcut_undislike),
                    description = stringResource(Res.string.semantic_undislike_displayed_songs),
                    enabled = !empty,
                ) { close { confirmUndislike = true } }
            },
        )
}

@Composable
private fun UndislikeAllDialog(filtered: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) =
    KreateDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.dialog_title_undislike_all)) },
        text = {
            Text(
                stringResource(
                    if (filtered)
                        R.string.dialog_body_undislike_all_shown
                    else
                        R.string.dialog_body_undislike_all
                )
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(Res.string.action_undislike)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
    )

@ScreenPreviews
@Composable
private fun DislikedPreview() = PreviewTheme { DislikedSample() }

@Composable
private fun DislikedSample() {
    val times = listOf("5 min. ago", "2 hr. ago", "Yesterday", "3 days ago", "Oct 2")
    val rows = (previewSongs() + previewSongs(Origin.YOUTUBE)).mapIndexed { index, item ->
        DislikedRow(item, times[index % times.size], query = 1)
    }

    DislikedContent(
        songs = flowOf(PagingData.from(rows)).collectAsLazyPagingItems(),
        choices = listOf(Origin.LOCAL, Origin.YOUTUBE),
        selected = OriginChoice(shown = setOf(Origin.LOCAL)),
        sort = listOf(PlaylistSongSort.LIKED_AT),
        reversed = true,
        onSortChange = {},
        onBack = {},
        onToggleOrigin = {},
        query = "",
        onQueryChange = {},
        fuzzy = true,
        onFuzzyChange = {},
        minChars = 3,
        onToggleOrder = {},
        onPlay = {},
        onUndislikeAll = {},
    )
}
