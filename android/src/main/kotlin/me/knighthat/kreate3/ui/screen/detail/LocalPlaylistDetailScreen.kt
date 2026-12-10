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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.eygraber.uri.Uri
import kotlinx.coroutines.flow.flowOf
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.dialog_title_delete_playlist
import me.knighthat.kreate3.composeapp.resources.error_move_song
import me.knighthat.kreate3.composeapp.resources.error_playlist_remove_song
import me.knighthat.kreate3.composeapp.resources.menu_remove_from_playlist
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.screen_playlist_hint_search
import me.knighthat.kreate3.composeapp.resources.semantic_remove_from_the_playlist
import me.knighthat.kreate3.constant.QueueAction
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.model.PlaylistSongSort
import me.knighthat.kreate3.notification.Message
import me.knighthat.kreate3.notification.undoMessage
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.provider.Providers
import me.knighthat.kreate3.ui.component.CollectionKind
import me.knighthat.kreate3.ui.component.CollectionSource
import me.knighthat.kreate3.ui.component.CoverEditMode
import me.knighthat.kreate3.ui.component.CoverEditOverlay
import me.knighthat.kreate3.ui.component.DownloadCoverOverlay
import me.knighthat.kreate3.ui.component.FilterField
import me.knighthat.kreate3.ui.component.KreateDialog
import me.knighthat.kreate3.ui.component.LocalNotifier
import me.knighthat.kreate3.ui.component.PlaylistSortSheet
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ProvideDownloadProgress
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SongFilterChips
import me.knighthat.kreate3.ui.component.SongItem
import me.knighthat.kreate3.ui.component.SongMenuAction
import me.knighthat.kreate3.ui.component.playlistPictureKey
import me.knighthat.kreate3.ui.component.previewSongs
import me.knighthat.kreate3.ui.component.rememberQueueActions
import me.knighthat.kreate3.ui.component.rememberScreenSettled
import me.knighthat.kreate3.ui.component.rememberSongTap
import me.knighthat.kreate3.ui.component.songsLabel
import me.knighthat.kreate3.ui.component.thumbnailModel
import me.knighthat.kreate3.ui.navigation.LocalPlaylist
import me.knighthat.kreate3.ui.screen.SongFilters
import me.knighthat.kreate3.ui.screen.account.sheetFilters
import me.knighthat.kreate3.ui.screen.home.OriginChoice
import me.knighthat.kreate3.ui.theme.CoverTheme
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * A playlist of this device's library. Its ⋮ menu turns the covers into handles to move its
 * songs, or into buttons to take them out.
 */
@Composable
fun LocalPlaylistDetailScreen(
    onBack: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: LocalPlaylistDetailViewModel = koinViewModel(),
) {
    val playlist by viewModel.playlist.collectAsStateWithLifecycle()
    val mode by viewModel.editMode.collectAsStateWithLifecycle()
    val arranged by viewModel.arranged.collectAsStateWithLifecycle()
    val reversed by viewModel.reversed.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val searching by viewModel.searching.collectAsStateWithLifecycle()
    val query by viewModel.search.text.collectAsStateWithLifecycle()
    val fuzzy by viewModel.search.fuzzy.collectAsStateWithLifecycle()
    val minChars by Preferences.FUZZY_SEARCH_MIN_CHARS.collectAsStateWithLifecycle()
    val choices by viewModel.choices.collectAsStateWithLifecycle()
    val origins by viewModel.origins.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val storageSongs by viewModel.storageSongs.collectAsStateWithLifecycle()
    val notifier = LocalNotifier.current
    val resources = LocalResources.current
    val moveFailed = stringResource(Res.string.error_move_song)
    val removeFailed = stringResource(Res.string.error_playlist_remove_song)
    val deleteFailed = stringResource(R.string.error_playlist_delete)

    val songs = viewModel.songs.collectAsLazyPagingItems()
    val providers = koinInject<Providers>()
    // Counted again whenever the songs change, its pages may not hold them all
    var overview by remember { mutableStateOf<PlaylistOverview?>(null) }
    LaunchedEffect(songs.loadState.refresh) {
        if (songs.loadState.refresh is LoadState.NotLoading)
            overview = viewModel.overview(providers)
    }
    val cover = playlist?.thumbnail
    val loaded = songs.itemSnapshotList.items
    // The header stays the same whichever way the songs run and whatever narrows them: the pages
    // start at the wrong end or hold only some songs
    val narrowed = query.isNotBlank() || !origins.isEmpty || filters != SongFilters()
    // The covers its row on the Playlists tab shows come first, so the cover that moves in from
    // the row is the one the header keeps; the first songs' only for what has none
    val sharpCovers = remember(playlist?.covers, providers) {
        playlist?.covers.orEmpty().sharpCovers(providers)
    }
    val songCovers = remember(sharpCovers, loaded, providers, reversed, narrowed, overview) {
        sharpCovers.sharp.ifEmpty {
            if (reversed || narrowed)
                overview?.covers.orEmpty()
            else
                loaded.songCovers(providers)
        }
    }
    val coverModels = remember(cover, songCovers) {
        listOfNotNull(thumbnailModel(cover, null)).ifEmpty { songCovers.take(1) }
    }

    CompositionLocalProvider(LocalCoverStandIns provides sharpCovers.standIns) {
        CoverTheme(coverModels) {
            LocalPlaylistDetailContent(
                pictureKey = playlistPictureKey(LocalPlaylist(viewModel.playlistId)),
                name = playlist?.name,
                thumbnail = playlist?.thumbnail,
                songCovers = songCovers,
                summary = overview?.takeIf { it.count > 0 }
                    ?.let {
                        listOfNotNull(
                            resources.songCount(it.count),
                            resources.totalLength(it.length)
                        )
                    }.orEmpty(),
                origin = playlist?.origin,
                songs = songs,
                mode = mode,
                arranged = arranged,
                reversed = reversed,
                onToggleOrder = { Preferences.PLAYLIST_REVERSED.update { !it } },
                sort = sort,
                onSortChange = { picked -> Preferences.LOCAL_PLAYLIST_SORT.update { picked } },
                searching = searching,
                onToggleSearching = viewModel::toggleSearching,
                query = query,
                onQueryChange = viewModel.search::type,
                fuzzy = fuzzy,
                onFuzzyChange = viewModel.search::setFuzzy,
                minChars = minChars,
                choices = choices,
                origins = origins,
                onToggleOrigin = viewModel::toggleOrigin,
                filters = filters,
                onFilter = viewModel::filter,
                storageSongs = storageSongs,
                onBack = onBack,
                onEdit = onEdit,
                canRemove = playlist?.isMonthly == false,
                onDelete = {
                    val name = playlist?.name
                    viewModel.delete { deleted ->
                        if (deleted) {
                            notifier.post(
                                resources.getString(
                                    R.string.snackbar_playlist_deleted,
                                    name?.let { resources.getString(R.string.quoted, it) }
                                        ?: resources.getString(R.string.snackbar_this_playlist)
                                )
                            )
                            onBack()
                        } else {
                            notifier.post(deleteFailed)
                        }
                    }
                },
                onAction = rememberQueueActions(viewModel::allSongs),
                onSongClick = rememberSongTap(null, viewModel::allSongs),
                onModeChange = viewModel::edit,
                onMoveSong = { song, after ->
                    viewModel.moveSong(song.mediaId, after?.mediaId) { moved ->
                        if (!moved) notifier.post(moveFailed)
                    }
                },
                onRemoveSong = { song ->
                    viewModel.removeSong(song.mediaId) { removed, undo ->
                        // The song is gone from the page, its name says what was removed
                        val removedFrom = resources.getString(
                            R.string.snackbar_removed_from_playlist,
                            songsLabel(resources, listOf(song))
                        )
                        notifier.post {
                            when {
                                !removed -> Message(removeFailed)
                                undo != null -> undoMessage(removedFrom, undo)
                                else -> Message(removedFrom)
                            }
                        }
                    }
                },
                exportId = viewModel.playlistId,
                modifier = modifier,
                contentPadding = contentPadding,
            )
        }
    }
}

/**
 * @param arranged every song as listed while they are moved, see
 * [LocalPlaylistDetailViewModel.arranged]
 * @param reversed whether [songs] run from the playlist's end
 * @param onToggleOrder turns them around
 * @param sort what [songs] are sorted by, the first before the second and so on, set in the sheet
 * a long press on the order button opens; empty for the playlist's own order. The order button
 * turns it around
 * @param onSortChange sets another
 * @param searching whether the search bar shows under the header's buttons, turned on from the
 * menu; [query] is what it holds, [songs] are the ones it finds
 * @param choices the sources to offer a chip for, [origins] what they pick
 * @param filters what the menu's other chips pick
 * @param storageSongs shown instead of [songs] unless `null`, see
 * [LocalPlaylistDetailViewModel.storageSongs]
 * @param onMoveSong moves a song to right after another one in the playlist's own order, to its
 * start after `null`
 * @param onRemoveSong takes a song out
 * @param onEdit opens the screen to change the playlist's name, picture and pin
 * @param canRemove whether songs can be taken out, not of a monthly playlist
 * @param onDelete deletes the playlist, once the user confirmed
 * @param exportId the database id of the playlist its menu exports to a file, `null` for none
 */
@Composable
private fun LocalPlaylistDetailContent(
    name: String?,
    thumbnail: Uri?,
    songCovers: List<Any>,
    summary: List<String>,
    origin: Origin?,
    songs: LazyPagingItems<MediaItem>,
    mode: CoverEditMode,
    arranged: List<MediaItem>?,
    reversed: Boolean,
    onToggleOrder: () -> Unit,
    searching: Boolean,
    onToggleSearching: () -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    fuzzy: Boolean,
    onFuzzyChange: (Boolean) -> Unit,
    minChars: Int,
    choices: List<Origin>,
    origins: OriginChoice,
    onToggleOrigin: (Origin) -> Unit,
    filters: SongFilters,
    onFilter: ((SongFilters) -> SongFilters) -> Unit,
    storageSongs: List<MediaItem>?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    canRemove: Boolean,
    onDelete: () -> Unit,
    onAction: (QueueAction) -> Unit,
    onSongClick: (MediaItem) -> Unit,
    onModeChange: (CoverEditMode) -> Unit,
    onMoveSong: (song: MediaItem, after: MediaItem?) -> Unit,
    onRemoveSong: (song: MediaItem) -> Unit,
    exportId: Long? = null,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    pictureKey: String? = null,
    sort: List<PlaylistSongSort> = emptyList(),
    onSortChange: (List<PlaylistSongSort>) -> Unit = {},
) {
    val settled = rememberScreenSettled()
    val listState = rememberLazyListState()
    // Changed at once by the finger, the playlist follows on the drop
    var entries by remember(arranged) { mutableStateOf(arranged) }
    // A drag handle keeps the callbacks it was first composed with, they find the song by
    // key in this instead of trusting the list they caught then
    val latestEntries by rememberUpdatedState(entries)
    val latestReversed by rememberUpdatedState(reversed)
    var dragFrom by remember { mutableIntStateOf(-1) }
    val haptics = LocalHapticFeedback.current
    val reorder = rememberReorderableLazyListState(listState, contentPadding) { from, to ->
        // Their indices count the header too, the songs are found by key
        entries = entries?.toMutableList()?.apply {
            val fromIndex = indexOfFirst { it.mediaId == from.key }
            val toIndex = indexOfFirst { it.mediaId == to.key }
            if (fromIndex >= 0 && toIndex >= 0) add(toIndex, removeAt(fromIndex))
        }
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }
    val lifted = MaterialTheme.colorScheme.surfaceContainerHighest
    val models = remember(thumbnail) { listOfNotNull(thumbnailModel(thumbnail, null)) }
    // The songs listed, and whether something picks them, which may leave none of them
    val count = storageSongs?.size ?: songs.itemCount
    val narrowed = query.isNotBlank() || !origins.isEmpty || filters != SongFilters()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    var downloadButtons by rememberSaveable { mutableStateOf(false) }
    // One thing over the covers at a time. Only once the mode is on: it may ask first, or fail
    LaunchedEffect(mode) {
        if (mode != CoverEditMode.NONE) downloadButtons = false
    }

    ProvideDownloadProgress(downloadButtons) {
        PlaylistDetailScaffold(
            name = name.orEmpty(),
            models = models,
            songCovers = songCovers,
            owner = null,
            summary = summary,
            origin = origin,
            onBack = onBack,
            onAction = onAction.takeIf { count > 0 },
            share = null,
            canShare = false,
            modifier = modifier,
            contentPadding = contentPadding,
            listState = listState,
            reversed = reversed,
            onToggleOrder = onToggleOrder.takeIf { count > 0 && mode == CoverEditMode.NONE },
            onOrderLongClick = {
                sorting = true
            }.takeIf { count > 0 && mode == CoverEditMode.NONE },
            // The play history takes a moment to read for every song
            orderLoading = sort.any { it.readsHistory } && songs.loadState.refresh is LoadState.Loading,
            pictureKey = pictureKey,
            menu = { onDismiss ->
                PlaylistMenu(
                    name = name,
                    onDismiss = onDismiss,
                    onAction = onAction.takeIf { count > 0 },
                    share = null,
                    canShare = false,
                    mode = mode,
                    // Stays on while the last song is taken out, so it can be turned off
                    canEdit = mode != CoverEditMode.NONE || count > 0 || narrowed,
                    canRemove = canRemove,
                    onEdit = onEdit,
                    onDelete = { confirmDelete = true },
                    onModeChange = onModeChange,
                    exportId = exportId,
                    addTo = exportId?.let {
                        CollectionSource(CollectionKind.PLAYLIST, Origin.LOCAL, it.toString())
                    },
                    downloadButtons = downloadButtons,
                    canShowDownloads = count > 0,
                    onDownloadButtonsChange = { downloadButtons = it },
                    searching = searching,
                    onToggleSearching = onToggleSearching,
                    // Moving takes every song, no chip applies meanwhile
                    filters = sheetFilters(
                        choices,
                        origins,
                        onToggleOrigin,
                        originsEnabled = mode != CoverEditMode.REORDER,
                    ) {
                        SongFilterChips(
                            filters,
                            onPick = { trait -> onFilter { it.next(trait) } },
                            enabled = mode != CoverEditMode.REORDER,
                        )
                    },
                )
            },
        ) {
            if (searching)
                item(key = "search") {
                    FilterField(
                        text = query,
                        onTextChange = onQueryChange,
                        fuzzy = fuzzy,
                        onFuzzyChange = onFuzzyChange,
                        minChars = minChars,
                        hint = stringResource(Res.string.screen_playlist_hint_search),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            val moving = entries
            if (moving != null) {
                items(moving, key = { it.mediaId }) { song ->
                    ReorderableItem(reorder, key = song.mediaId) { isDragging ->
                        PlaylistSong(
                            item = song,
                            mode = mode,
                            handle = Modifier.draggableHandle(
                                onDragStarted = {
                                    dragFrom = latestEntries.orEmpty()
                                        .indexOfFirst { it.mediaId == song.mediaId }
                                    haptics.performHapticFeedback(
                                        HapticFeedbackType.GestureThresholdActivate
                                    )
                                },
                                onDragStopped = {
                                    val now = latestEntries.orEmpty()
                                    val to = now.indexOfFirst { it.mediaId == song.mediaId }
                                    if (dragFrom >= 0 && to >= 0 && to != dragFrom)
                                        onMoveSong(song, songBefore(now, to, latestReversed))
                                    dragFrom = -1
                                },
                            ),
                            onClick = { onSongClick(song) },
                            onRemove = { onRemoveSong(song) },
                            canRemove = canRemove,
                            downloadButtons = downloadButtons,
                            // Opaque, the songs it passes over don't show through it
                            modifier = if (isDragging) Modifier.background(lifted) else Modifier,
                        )
                    }
                }
            } else if (storageSongs != null) {
                items(storageSongs, key = { it.mediaId }) { song ->
                    PlaylistSong(
                        item = song,
                        mode = if (mode == CoverEditMode.REORDER) CoverEditMode.NONE else mode,
                        handle = Modifier,
                        onClick = { onSongClick(song) },
                        onRemove = { onRemoveSong(song) },
                        canRemove = canRemove,
                        downloadButtons = downloadButtons,
                        modifier = if (settled) Modifier.animateItem() else Modifier,
                    )
                }
            } else {
                items(count = songs.itemCount, key = songs.itemKey { it.mediaId }) { index ->
                    songs[index]?.let { song ->
                        PlaylistSong(
                            item = song,
                            // Handles come with the whole playlist, a page can't be reordered
                            mode = if (mode == CoverEditMode.REORDER) CoverEditMode.NONE else mode,
                            handle = Modifier,
                            onClick = { onSongClick(song) },
                            onRemove = { onRemoveSong(song) },
                            canRemove = canRemove,
                            downloadButtons = downloadButtons,
                            modifier = if (settled) Modifier.animateItem() else Modifier,
                        )
                    }
                }
            }
        }
    }

    if (sorting)
        PlaylistSortSheet(
            selected = sort,
            onChange = onSortChange,
            onDismiss = { sorting = false },
        )

    if (confirmDelete)
        KreateDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(Res.string.dialog_title_delete_playlist)) },
            text = {
                Text(
                    stringResource(
                        R.string.dialog_body_delete_playlist,
                        stringResource(Res.string.quoted, name.orEmpty())
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            },
        )
}

/**
 * A song of the playlist, its cover as [mode] says, see [CoverEditOverlay], or a download button
 * while [downloadButtons] ([DownloadCoverOverlay]).
 *
 * @param onRemove takes it out, from its menu or its cover
 * @param canRemove whether it can be taken out, else neither of them offers it
 */
@Composable
private fun PlaylistSong(
    item: MediaItem,
    mode: CoverEditMode,
    handle: Modifier,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    canRemove: Boolean,
    downloadButtons: Boolean,
    modifier: Modifier = Modifier,
) {
    val removeLabel = stringResource(Res.string.menu_remove_from_playlist)
    val remove = remember(item, onRemove, removeLabel) {
        SongMenuAction(removeLabel, R.drawable.playlist_remove, onRemove)
    }
    SongItem(
        item = item,
        onClick = onClick,
        modifier = modifier,
        thumbnailOverlay = {
            CoverEditOverlay(
                mode = mode,
                handle = handle,
                removeDescription = stringResource(Res.string.semantic_remove_from_the_playlist),
                onRemove = onRemove,
            )
            DownloadCoverOverlay(item, shown = downloadButtons)
        },
        menuActions = if (canRemove) listOf(remove) else emptyList(),
    )
}

@ScreenPreviews
@Composable
private fun LocalPlaylistDetailPreview() = PreviewTheme {
    LocalPlaylistDetailContent(
        name = "Road trip",
        thumbnail = null,
        songCovers = emptyList(),
        summary = listOf("6 songs", "23 minutes"),
        origin = Origin.LOCAL,
        songs = flowOf(PagingData.from(previewSongs())).collectAsLazyPagingItems(),
        mode = CoverEditMode.NONE,
        arranged = null,
        reversed = false,
        onToggleOrder = {},
        searching = true,
        onToggleSearching = {},
        query = "",
        onQueryChange = {},
        fuzzy = true,
        onFuzzyChange = {},
        minChars = 3,
        choices = Origin.entries,
        origins = OriginChoice(),
        onToggleOrigin = {},
        filters = SongFilters(),
        onFilter = {},
        storageSongs = null,
        onBack = {},
        onEdit = {},
        canRemove = true,
        onDelete = {},
        onAction = {},
        onSongClick = {},
        onModeChange = {},
        onMoveSong = { _, _ -> },
        onRemoveSong = {},
    )
}
