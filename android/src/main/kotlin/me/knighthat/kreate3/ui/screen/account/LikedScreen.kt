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

import androidx.compose.foundation.layout.Arrangement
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
import me.knighthat.kreate3.composeapp.resources.action_unlike
import me.knighthat.kreate3.composeapp.resources.dialog_title_unlike_all
import me.knighthat.kreate3.composeapp.resources.menu_shortcut_unlike
import me.knighthat.kreate3.composeapp.resources.screen_home_hint_sort
import me.knighthat.kreate3.composeapp.resources.screen_liked_hint_search
import me.knighthat.kreate3.composeapp.resources.screen_title_liked
import me.knighthat.kreate3.composeapp.resources.semantic_unlike_displayed_songs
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
import me.knighthat.kreate3.ui.component.sourceRes
import me.knighthat.kreate3.ui.screen.detail.DetailScaffold
import me.knighthat.kreate3.ui.screen.home.OriginChoice
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * The songs the active user liked, each with how long ago it was liked, most recently liked
 * first. A tap plays the song alone.
 *
 * @param contentPadding room the list adds after its rows, e.g. so the last one can scroll clear
 * of what floats over the screen
 */
@Composable
fun LikedScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: LikedViewModel = koinViewModel(),
) {
    val choices by viewModel.choices.collectAsStateWithLifecycle()
    val selected by viewModel.origins.collectAsStateWithLifecycle()
    val query by viewModel.search.text.collectAsStateWithLifecycle()
    val fuzzy by viewModel.search.fuzzy.collectAsStateWithLifecycle()
    val minChars by Preferences.FUZZY_SEARCH_MIN_CHARS.collectAsStateWithLifecycle()
    val sort by viewModel.order.sort.collectAsStateWithLifecycle()
    val reversed by viewModel.order.reversed.collectAsStateWithLifecycle()
    val affected by viewModel.affectedOrigins.collectAsStateWithLifecycle()

    val playback = koinInject<PlaybackController>()
    val notifier = LocalNotifier.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    LikedContent(
        songs = viewModel.songs.collectAsLazyPagingItems(),
        choices = choices,
        selected = selected,
        affected = affected,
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
        onUnlikeAll = { viewModel.unlikeAll(notifier::post) },
        modifier = modifier,
        contentPadding = contentPadding,
    )
}

private val LIKED_SORTS = PlaylistSongSort.entries - PlaylistSongSort.POSITION

@Composable
private fun LikedContent(
    songs: LazyPagingItems<LikedRow>,
    choices: List<Origin>,
    selected: OriginChoice,
    affected: Set<Origin>,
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
    onPlay: (LikedRow) -> Unit,
    onUnlikeAll: () -> Unit,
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
    var confirmUnlike by rememberSaveable { mutableStateOf(false) }
    var configuring by rememberSaveable { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf(false) }

    if (confirmUnlike)
        UnlikeAllDialog(
            filtered = filtered,
            origins = affected,
            onConfirm = {
                confirmUnlike = false
                onUnlikeAll()
            },
            onDismiss = { confirmUnlike = false },
        )

    DetailScaffold(
        title = stringResource(Res.string.screen_title_liked),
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
                    hint = stringResource(Res.string.screen_liked_hint_search),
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
                                    R.string.screen_liked_status_no_matches
                                else
                                    R.string.screen_liked_status_nothing_liked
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
            choices = LIKED_SORTS,
            selected = sort,
            onChange = onSortChange,
            onDismiss = { sorting = false },
            label = PlaylistSongSort::labelRes,
            icon = PlaylistSongSort::icon,
            hint = Res.string.screen_home_hint_sort,
        )

    if (configuring)
        ConfigSheet(
            onDismiss = { configuring = false },
            filters = sheetFilters(choices, selected, onToggleOrigin),
            actions = { close ->
                LabeledIconButton(
                    R.drawable.thumb_up_outline,
                    stringResource(Res.string.menu_shortcut_unlike),
                    description = stringResource(Res.string.semantic_unlike_displayed_songs),
                    enabled = !empty,
                ) { close { confirmUnlike = true } }
            },
        )
}

/**
 * Asks to take the like from every song shown. For each of [origins] that sends the change to its
 * server, a line says so.
 */
@Composable
private fun UnlikeAllDialog(
    filtered: Boolean,
    origins: Set<Origin>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) = KreateDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.dialog_title_unlike_all)) },
    text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(
                    if (filtered)
                        R.string.dialog_body_unlike_all_shown
                    else
                        R.string.dialog_body_unlike_all
                )
            )
            Origin.entries.filter { it in origins }.forEach {
                val warning = when (it) {
                    Origin.YOUTUBE -> R.string.dialog_body_unlike_all_ytm
                    Origin.OPEN_SUBSONIC -> R.string.dialog_body_unlike_all_opensubsonic
                    else -> return@forEach
                }
                Text(stringResource(warning, stringResource(it.sourceRes)))
            }
        }
    },
    confirmButton = {
        TextButton(onClick = onConfirm) { Text(stringResource(Res.string.action_unlike)) }
    },
    dismissButton = {
        TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
    },
)

@ScreenPreviews
@Composable
private fun LikedPreview() = PreviewTheme { LikedSample() }

@Composable
private fun LikedSample() {
    val times = listOf("5 min. ago", "2 hr. ago", "Yesterday", "3 days ago", "Oct 2")
    val rows = (previewSongs() + previewSongs(Origin.YOUTUBE)).mapIndexed { index, item ->
        LikedRow(item, times[index % times.size], query = 1)
    }

    LikedContent(
        songs = flowOf(PagingData.from(rows)).collectAsLazyPagingItems(),
        choices = listOf(Origin.LOCAL, Origin.YOUTUBE),
        selected = OriginChoice(shown = setOf(Origin.LOCAL)),
        affected = setOf(Origin.LOCAL),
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
        onUnlikeAll = {},
    )
}
