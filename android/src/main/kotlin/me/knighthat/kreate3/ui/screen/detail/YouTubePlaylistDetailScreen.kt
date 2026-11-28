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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.snackbar_this_playlist
import me.knighthat.kreate3.constant.QueueAction
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.Providers
import me.knighthat.kreate3.ui.component.CoverEditMode
import me.knighthat.kreate3.ui.component.DownloadCoverOverlay
import me.knighthat.kreate3.ui.component.FilterField
import me.knighthat.kreate3.ui.component.LocalNotifier
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ProvideDownloadProgress
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SongItem
import me.knighthat.kreate3.ui.component.playlistPictureKey
import me.knighthat.kreate3.ui.component.previewSongs
import me.knighthat.kreate3.ui.component.rememberSongTap
import me.knighthat.kreate3.ui.component.rememberYouTubePlaylistActions
import me.knighthat.kreate3.ui.component.thumbnailModel
import me.knighthat.kreate3.ui.navigation.YouTubePlaylist
import me.knighthat.kreate3.ui.theme.CoverTheme
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/** Songs from the end of the list at which the next ones are asked for. */
private const val PREFETCH_DISTANCE = 10

/**
 * A playlist of YouTube, fetched when the screen opens and never stored. Its songs come part after
 * part as the list scrolls.
 */
@Composable
fun YouTubePlaylistDetailScreen(
    onBack: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: YouTubePlaylistDetailViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val hasMore by viewModel.hasMore.collectAsStateWithLifecycle()
    val preparing by viewModel.preparing.collectAsStateWithLifecycle()
    val isSaved by viewModel.bookmark.isOn.collectAsStateWithLifecycle()
    val edit = viewModel.edit.collectState(preparing)
    val searching by viewModel.searching.collectAsStateWithLifecycle()
    val query by viewModel.search.text.collectAsStateWithLifecycle()
    val found by viewModel.found.collectAsStateWithLifecycle()
    val notifier = LocalNotifier.current
    val resources = LocalResources.current
    val deleteFailed = stringResource(R.string.error_playlist_delete)
    val name = (state as? LiveState.Ready)?.value?.name
    val deleted = stringResource(
        R.string.snackbar_playlist_deleted,
        name?.let { stringResource(Res.string.quoted, it) }
            ?: stringResource(Res.string.snackbar_this_playlist)
    )
    val actions = remember(viewModel, notifier, resources, deleted, deleteFailed, onBack) {
        PlaylistEditActions(
            onArrange = viewModel.edit::arrange,
            onModeChange = { new ->
                if (new == CoverEditMode.NONE) {
                    viewModel.saveChanges { _, message -> notifier.post(message) }
                } else {
                    viewModel.startEditing(new) { notifier.post(it) }
                }
            },
            onRemoved = { song, undo -> notifier.post { removedMessage(resources, song, undo) } },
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

    val cover = (state as? LiveState.Ready)?.value?.thumbnail
    val firstCovers = songs
    val providers = koinInject<Providers>()
    val coverModels = remember(cover, firstCovers, providers) {
        listOfNotNull(thumbnailModel(cover, null)).ifEmpty {
            firstCovers.songCovers(providers).take(1)
        }
    }

    viewModel.RefreshOnPull(enabled = !edit.editing) {
        CoverTheme(coverModels) {
            YouTubePlaylistDetailContent(
                state = state,
                opened = viewModel.opened,
                pictureKey = playlistPictureKey(YouTubePlaylist(viewModel.playlistId)),
                songs = songs,
                hasMore = hasMore,
                isSaved = isSaved,
                onToggleSaved = viewModel.bookmark::toggle,
                onLoadMore = viewModel::loadMore,
                onRetry = viewModel::load,
                onBack = onBack,
                onEdit = onEdit,
                onAction = rememberYouTubePlaylistActions(
                    playlistId = viewModel.playlistId,
                    // A search's songs play alone: YouTube's shuffle and the parts that
                    // follow are the whole playlist's
                    shuffle = {
                        (viewModel.state.value as? LiveState.Ready)?.value?.shuffle
                            ?.takeIf { viewModel.search.current.isEmpty() }
                    },
                    continuation = {
                        viewModel.continuation.takeIf { viewModel.search.current.isEmpty() }
                    },
                    songs = { viewModel.listed() },
                ),
                onSongClick = rememberSongTap(null) { viewModel.listed() },
                share = viewModel::shareLink,
                // The account's liked songs are its own, nobody else can open them
                link = viewModel.shareLink().getOrNull()?.takeUnless { it.endsWith("list=LM") },
                searching = searching,
                onToggleSearching = viewModel::toggleSearching,
                query = query,
                onQueryChange = viewModel.search::type,
                found = found,
                edit = edit,
                actions = actions,
                modifier = modifier,
                contentPadding = contentPadding,
            )
        }
    }
}

/**
 * @param songs the songs fetched so far
 * @param hasMore whether YouTube has songs after [songs], [onLoadMore] fetches them
 * @param isSaved whether the playlist is in the account's library, `null` hides the row
 * @param searching whether the search bar shows under the header's buttons, turned on from the
 * menu; [query] is what it holds, [found] are the songs it finds. While it holds text,
 * [onLoadMore] isn't called
 * @param edit where moving and taking out songs stands
 * @param actions what the user can do about it
 */
@Composable
private fun YouTubePlaylistDetailContent(
    state: LiveState<YouTubePlaylistDetail>,
    songs: List<MediaItem>,
    hasMore: Boolean,
    isSaved: Boolean?,
    onToggleSaved: () -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAction: (QueueAction) -> Unit,
    onSongClick: (MediaItem) -> Unit,
    share: suspend () -> Result<String>,
    searching: Boolean,
    onToggleSearching: () -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    found: List<MediaItem>,
    edit: PlaylistEditState,
    actions: PlaylistEditActions,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    link: String? = null,
    opened: OpenedItem = OpenedItem(null, null),
    pictureKey: String? = null,
) {
    val playlist = (state as? LiveState.Ready)?.value
    val listState = rememberLazyListState()
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    var downloadButtons by rememberSaveable { mutableStateOf(false) }
    val editing = rememberPlaylistEditing(edit, actions, listState, contentPadding)
    // Changes not sent are not lost without asking; while a request waits, back waits
    PlaylistEditBackHandler(edit) { confirmLeave = true }
    // What it was opened with until YouTube answers
    val cover = if (playlist != null) playlist.thumbnail else opened.picture
    val models = remember(cover) { listOfNotNull(thumbnailModel(cover, null)) }
    val providers = koinInject<Providers>()
    val songCovers = remember(songs, providers) { songs.songCovers(providers) }
    val shown = if (query.isBlank()) songs else found
    val foundIds = remember(found, query) {
        if (query.isBlank()) null else found.mapTo(HashSet()) { it.mediaId }
    }

    ProvideDownloadProgress(downloadButtons) {
        PlaylistDetailScaffold(
            name = playlist?.name ?: opened.name.orEmpty(),
            models = models,
            songCovers = songCovers,
            owner = playlist?.subtitle,
            // Its songs come part after part, YouTube says how many and how long
            summary = listOfNotNull(playlist?.summary),
            origin = Origin.YOUTUBE,
            onBack = { if (edit.dirty) confirmLeave = true else onBack() },
            onAction = onAction.takeIf { shown.isNotEmpty() },
            share = share,
            // A private playlist opens for its owner only, nobody else could follow the link
            link = link.takeUnless { playlist?.isPrivate == true },
            isPrivate = playlist?.isPrivate == true,
            pictureKey = pictureKey,
            modifier = modifier,
            contentPadding = contentPadding,
            listState = listState,
            menu = { onDismiss ->
                PlaylistMenu(
                    name = playlist?.name,
                    onDismiss = onDismiss,
                    onAction = onAction.takeIf { shown.isNotEmpty() },
                    share = share,
                    isSaved = isSaved,
                    onToggleSaved = onToggleSaved,
                    mode = edit.mode,
                    // Stays on while the last song is taken out, so it can be turned off
                    canEdit = playlist?.editable == true &&
                            (edit.mode != CoverEditMode.NONE || songs.isNotEmpty()),
                    onModeChange = actions.onModeChange,
                    onEdit = onEdit.takeIf { playlist?.editable == true },
                    onDelete = actions.onAskDelete,
                    canDelete = playlist?.editable == true,
                    busy = edit.busy,
                    downloadButtons = downloadButtons,
                    canShowDownloads = songs.isNotEmpty(),
                    onDownloadButtonsChange = { downloadButtons = it },
                    searching = searching,
                    onToggleSearching = onToggleSearching,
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
                        hint = stringResource(R.string.screen_playlist_hint_search),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            if (editing.active) {
                with(editing) { rows(onSongClick, foundIds) }
                if (edit.arranging?.isEmpty() == true) item(key = "empty") { EmptyPlaylist() }
                return@PlaylistDetailScaffold
            }
            itemsIndexed(shown, key = { _, it -> it.mediaId }) { index, song ->
                // A search stays with the songs fetched so far
                if (query.isBlank() && index >= songs.size - PREFETCH_DISTANCE)
                    LaunchedEffect(songs.size) { onLoadMore() }
                SongItem(
                    song,
                    onClick = { onSongClick(song) },
                    thumbnailOverlay = { DownloadCoverOverlay(song, shown = downloadButtons) },
                )
            }
            if (songs.isEmpty() && !hasMore)
                item(key = "empty") { EmptyPlaylist() }
            if (hasMore && query.isBlank())
                item(key = "more") {
                    LaunchedEffect(songs.size) { onLoadMore() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) { CircularProgressIndicator() }
                }
        }
    }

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
private fun YouTubePlaylistDetailPreview() = PreviewTheme {
    YouTubePlaylistDetailContent(
        state = LiveState.Ready(
            YouTubePlaylistDetail(
                name = "Road trip",
                thumbnail = null,
                subtitle = "Neon Coast",
                summary = "1.2K views • 42 songs • 2 hours",
                editable = true,
            )
        ),
        songs = previewSongs(Origin.YOUTUBE),
        hasMore = true,
        isSaved = false,
        onToggleSaved = {},
        onLoadMore = {},
        onRetry = {},
        onBack = {},
        onEdit = {},
        onAction = {},
        onSongClick = {},
        share = { Result.success("") },
        searching = true,
        onToggleSearching = {},
        query = "",
        onQueryChange = {},
        found = emptyList(),
        edit = PlaylistEditState(),
        actions = PlaylistEditActions(),
    )
}
