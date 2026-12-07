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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.screen_playlist_hint_search
import me.knighthat.kreate3.composeapp.resources.snackbar_this_playlist
import me.knighthat.kreate3.constant.QueueAction
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.model.PlaylistSongSort
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.provider.Providers
import me.knighthat.kreate3.ui.component.CollectionKind
import me.knighthat.kreate3.ui.component.CollectionSource
import me.knighthat.kreate3.ui.component.CoverEditMode
import me.knighthat.kreate3.ui.component.DownloadCoverOverlay
import me.knighthat.kreate3.ui.component.FilterField
import me.knighthat.kreate3.ui.component.LocalNotifier
import me.knighthat.kreate3.ui.component.OPEN_SUBSONIC_PLAYLIST_SORTS
import me.knighthat.kreate3.ui.component.PlaylistSortSheet
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ProvideDownloadProgress
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SongFilterChips
import me.knighthat.kreate3.ui.component.SongItem
import me.knighthat.kreate3.ui.component.arrangedBy
import me.knighthat.kreate3.ui.component.playlistPictureKey
import me.knighthat.kreate3.ui.component.previewSongs
import me.knighthat.kreate3.ui.component.rememberQueueActions
import me.knighthat.kreate3.ui.component.rememberSongTap
import me.knighthat.kreate3.ui.component.thumbnailModel
import me.knighthat.kreate3.ui.navigation.OpenSubsonicPlaylist
import me.knighthat.kreate3.ui.screen.SongFilters
import me.knighthat.kreate3.ui.screen.account.sheetFilters
import me.knighthat.kreate3.ui.screen.home.OriginChoice
import me.knighthat.kreate3.ui.theme.CoverTheme
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/**
 * A playlist of the OpenSubsonic server, fetched when the screen opens and never stored. Its
 * songs can be moved and taken out on the page, the server is told when that is turned off.
 */
@Composable
fun OpenSubsonicPlaylistDetailScreen(
    onBack: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: OpenSubsonicPlaylistDetailViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val canShare by viewModel.canShare.collectAsStateWithLifecycle()
    val edit = viewModel.edit.collectState()
    val searching by viewModel.searching.collectAsStateWithLifecycle()
    val query by viewModel.search.text.collectAsStateWithLifecycle()
    val fuzzy by viewModel.search.fuzzy.collectAsStateWithLifecycle()
    val minChars by Preferences.FUZZY_SEARCH_MIN_CHARS.collectAsStateWithLifecycle()
    val found by viewModel.found.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val reversed by Preferences.PLAYLIST_REVERSED.collectAsStateWithLifecycle()
    val sort by Preferences.OPEN_SUBSONIC_PLAYLIST_SORT.collectAsStateWithLifecycle()
    val shownSongs: () -> List<MediaItem> = {
        viewModel.listed().arrangedBy(sort, reversed, OPEN_SUBSONIC_PLAYLIST_SORTS)
    }
    val notifier = LocalNotifier.current
    val resources = LocalResources.current
    val deleteFailed = stringResource(R.string.error_playlist_delete)
    val name = (state as? LiveState.Ready)?.value?.name
    val deleted = stringResource(
        R.string.snackbar_playlist_deleted,
        name?.let { stringResource(Res.string.quoted, it) }
            ?: stringResource(Res.string.snackbar_this_playlist)
    )

    // Like the header: what it was opened with until the server answers
    val ready = (state as? LiveState.Ready)?.value
    val cover = if (ready != null) ready.thumbnail else viewModel.opened.picture
    val firstCovers = (state as? LiveState.Ready)?.value?.songs.orEmpty()
    val providers = koinInject<Providers>()
    val coverModels = remember(cover, firstCovers, providers) {
        listOfNotNull(thumbnailModel(cover, null)).ifEmpty {
            firstCovers.songCovers(providers).take(1)
        }
    }
    val actions = remember(viewModel, notifier, resources, deleted, deleteFailed, onBack) {
        PlaylistEditActions(
            onArrange = viewModel.edit::arrange,
            onModeChange = { new ->
                if (new == CoverEditMode.NONE) {
                    viewModel.saveChanges { _, message -> notifier.post(message) }
                } else {
                    viewModel.startEditing(new)
                }
            },
            onRemoved = { song, undo ->
                notifier.post { removedMessage(resources, song, undo) }
            },
            onAskDelete = viewModel.edit::askDelete,
            onCancelDelete = viewModel.edit::cancelDelete,
            onDelete = {
                viewModel.deletePlaylist { done ->
                    if (done) {
                        notifier.post(deleted)
                        onBack()
                    } else {
                        notifier.post(deleteFailed)
                    }
                }
            },
            onSaveAndLeave = {
                viewModel.saveChanges { saved, message ->
                    notifier.post(message)
                    if (saved) onBack()
                }
            },
            onDiscardAndLeave = {
                viewModel.edit.discard()
                onBack()
            },
        )
    }

    viewModel.RefreshOnPull(enabled = !edit.editing) {
        CoverTheme(coverModels) {
            OpenSubsonicPlaylistDetailContent(
                state = state,
                opened = viewModel.opened,
                pictureKey = playlistPictureKey(OpenSubsonicPlaylist(viewModel.playlistId)),
                addTo = CollectionSource(
                    CollectionKind.PLAYLIST,
                    Origin.OPEN_SUBSONIC,
                    viewModel.playlistId,
                ),
                onRetry = viewModel::load,
                onBack = onBack,
                onEdit = onEdit,
                onAction = rememberQueueActions(shownSongs),
                onSongClick = rememberSongTap(null, shownSongs),
                reversed = reversed,
                onToggleOrder = { Preferences.PLAYLIST_REVERSED.update { !it } },
                sort = sort,
                onSortChange = { picked -> Preferences.OPEN_SUBSONIC_PLAYLIST_SORT.update { picked } },
                share = if (canShare) viewModel::shareLink else null,
                searching = searching,
                onToggleSearching = viewModel::toggleSearching,
                query = query,
                onQueryChange = viewModel.search::type,
                fuzzy = fuzzy,
                onFuzzyChange = viewModel.search::setFuzzy,
                minChars = minChars,
                found = found,
                filters = filters,
                onFilter = viewModel::filter,
                edit = edit,
                actions = actions,
                modifier = modifier,
                contentPadding = contentPadding,
            )
        }
    }
}

/**
 * @param reversed whether the songs are listed from the playlist's end
 * @param onToggleOrder turns them around
 * @param sort what the songs are sorted by, the first before the second and so on
 * @param onSortChange sets another, from the sheet a long press on the order button opens
 * @param share gives a link to the playlist, `null` while the user may not share
 * @param searching whether the search bar shows under the header's buttons, turned on from the
 * menu; [query] is what it holds, [fuzzy] whether it searches fuzzily from [minChars]
 * characters on, [found] are the songs it and [filters] keep
 * @param filters what the menu's chips pick
 * @param edit where moving and taking out songs stands
 * @param actions what the user can do about it
 */
@Composable
private fun OpenSubsonicPlaylistDetailContent(
    state: LiveState<OpenSubsonicPlaylistDetail>,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAction: (QueueAction) -> Unit,
    onSongClick: (MediaItem) -> Unit,
    reversed: Boolean,
    onToggleOrder: () -> Unit,
    sort: List<PlaylistSongSort>,
    onSortChange: (List<PlaylistSongSort>) -> Unit,
    share: (suspend (name: String?) -> Result<String>)?,
    searching: Boolean,
    onToggleSearching: () -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    fuzzy: Boolean,
    onFuzzyChange: (Boolean) -> Unit,
    minChars: Int,
    found: List<MediaItem>,
    filters: SongFilters,
    onFilter: ((SongFilters) -> SongFilters) -> Unit,
    edit: PlaylistEditState,
    actions: PlaylistEditActions,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    opened: OpenedItem = OpenedItem(null, null),
    pictureKey: String? = null,
    addTo: CollectionSource? = null,
) {
    val playlist = (state as? LiveState.Ready)?.value
    val resources = LocalResources.current
    val listState = rememberLazyListState()
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    var downloadButtons by rememberSaveable { mutableStateOf(false) }
    // One thing over the covers at a time. Only once the mode is on: it may ask first, or fail
    LaunchedEffect(edit.mode) {
        if (edit.mode != CoverEditMode.NONE) downloadButtons = false
    }
    var sorting by rememberSaveable { mutableStateOf(false) }
    val editing = rememberPlaylistEditing(edit, actions, listState, contentPadding, reversed)

    // Changes not sent are not lost without asking; while a request waits, back waits
    PlaylistEditBackHandler(edit) { confirmLeave = true }
    // What it was opened with until the server answers
    val cover = if (playlist != null) playlist.thumbnail else opened.picture
    val models = remember(cover) { listOfNotNull(thumbnailModel(cover, null)) }
    val providers = koinInject<Providers>()
    val songCovers = remember(playlist?.songs, providers) {
        playlist?.songs.orEmpty().songCovers(providers)
    }
    // Whether the search or the chips pick the songs listed
    val narrowed = query.isNotBlank() || filters.whileEditing(edit.mode) != SongFilters()
    val listed = if (narrowed) found else playlist?.songs.orEmpty()
    val shown = remember(listed, reversed, sort) {
        listed.arrangedBy(sort, reversed, OPEN_SUBSONIC_PLAYLIST_SORTS)
    }
    val foundIds = remember(found, narrowed) {
        if (narrowed) found.mapTo(HashSet()) { it.mediaId } else null
    }

    ProvideDownloadProgress(downloadButtons) {
        PlaylistDetailScaffold(
            name = playlist?.name ?: opened.name.orEmpty(),
            models = models,
            songCovers = songCovers,
            owner = null,
            summary = playlist?.songs?.takeIf { it.isNotEmpty() }?.let { songs ->
                listOfNotNull(
                    resources.songCount(songs.size),
                    resources.totalLength(songs.sumOf { it.mediaMetadata.durationMs ?: 0 }),
                )
            }.orEmpty(),
            origin = Origin.OPEN_SUBSONIC,
            onBack = { if (edit.dirty) confirmLeave = true else onBack() },
            onAction = onAction.takeIf { shown.isNotEmpty() },
            share = if (share != null && playlist != null) ({ share(playlist.name) }) else null,
            modifier = modifier,
            contentPadding = contentPadding,
            listState = listState,
            reversed = reversed,
            onToggleOrder = onToggleOrder.takeIf { shown.isNotEmpty() && !edit.editing },
            onOrderLongClick = { sorting = true }.takeIf { shown.isNotEmpty() && !edit.editing },
            pictureKey = pictureKey,
            menu = { onDismiss ->
                PlaylistMenu(
                    name = playlist?.name,
                    onDismiss = onDismiss,
                    onAction = onAction.takeIf { shown.isNotEmpty() },
                    share = if (share != null && playlist != null) {
                        { share(playlist.name) }
                    } else {
                        null
                    },
                    mode = edit.mode,
                    // Stays on while the last song is taken out, so it can be turned off
                    canEdit = playlist?.editable == true &&
                            (edit.mode != CoverEditMode.NONE || playlist.songs.isNotEmpty()),
                    onModeChange = actions.onModeChange,
                    addTo = addTo,
                    onEdit = onEdit.takeIf { playlist?.editable == true },
                    onDelete = actions.onAskDelete,
                    canDelete = playlist?.editable == true,
                    busy = edit.busy,
                    downloadButtons = downloadButtons,
                    canShowDownloads = playlist?.songs?.isNotEmpty() == true,
                    onDownloadButtonsChange = { downloadButtons = it },
                    searching = searching,
                    onToggleSearching = onToggleSearching,
                    // Moving takes every song, and the songs edited are never disliked ones
                    filters = sheetFilters(emptyList(), OriginChoice(), {}) {
                        SongFilterChips(
                            filters,
                            onPick = { trait -> onFilter { it.next(trait) } },
                            enabled = !edit.busy && edit.mode != CoverEditMode.REORDER,
                            dislikedEnabled = edit.mode == CoverEditMode.NONE,
                        )
                    },
                )
            },
        ) {
            if (playlist == null) {
                item(key = "status") { LiveStatus(state, onRetry, Modifier.fillMaxWidth()) }
                return@PlaylistDetailScaffold
            }
            if (searching)
                item(key = "search") {
                    FilterField(
                        text = query,
                        onTextChange = onQueryChange,
                        hint = stringResource(Res.string.screen_playlist_hint_search),
                        fuzzy = fuzzy,
                        onFuzzyChange = onFuzzyChange,
                        minChars = minChars,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            if (editing.active) {
                with(editing) { rows(onSongClick, foundIds) }
                if (edit.arranging?.isEmpty() == true) item(key = "empty") { EmptyPlaylist() }
            } else {
                items(shown, key = { it.mediaId }) {
                    SongItem(
                        it,
                        onClick = { onSongClick(it) },
                        modifier = Modifier.animateItem(),
                        thumbnailOverlay = { DownloadCoverOverlay(it, shown = downloadButtons) },
                    )
                }
                if (playlist.songs.isEmpty())
                    item(key = "empty") { EmptyPlaylist() }
            }
        }
    }

    if (sorting)
        PlaylistSortSheet(
            selected = sort,
            onChange = onSortChange,
            onDismiss = { sorting = false },
            unsupported = PlaylistSongSort.entries.toSet() - OPEN_SUBSONIC_PLAYLIST_SORTS -
                    PlaylistSongSort.POSITION,
        )

    if (edit.confirmingDelete)
        PlaylistDeleteDialog(
            name = playlist?.name.orEmpty(),
            deleting = edit.deleting,
            onDelete = actions.onDelete,
            onCancel = actions.onCancelDelete,
        )

    if (confirmLeave)
        PlaylistLeaveDialog(
            onSave = {
                confirmLeave = false
                actions.onSaveAndLeave()
            },
            onDiscard = {
                confirmLeave = false
                actions.onDiscardAndLeave()
            },
            onClose = { confirmLeave = false },
        )
}

@ScreenPreviews
@Composable
private fun OpenSubsonicPlaylistDetailPreview() = PreviewTheme {
    OpenSubsonicPlaylistDetailContent(
        state = LiveState.Ready(
            OpenSubsonicPlaylistDetail(
                name = "Road trip",
                thumbnail = null,
                songs = previewSongs(Origin.OPEN_SUBSONIC),
                editable = true,
            )
        ),
        onRetry = {},
        onBack = {},
        onEdit = {},
        onAction = {},
        onSongClick = {},
        reversed = false,
        onToggleOrder = {},
        sort = emptyList(),
        onSortChange = {},
        share = { Result.success("") },
        searching = true,
        onToggleSearching = {},
        query = "",
        onQueryChange = {},
        fuzzy = true,
        onFuzzyChange = {},
        minChars = 3,
        found = emptyList(),
        filters = SongFilters(),
        onFilter = {},
        edit = PlaylistEditState(),
        actions = PlaylistEditActions(),
    )
}
