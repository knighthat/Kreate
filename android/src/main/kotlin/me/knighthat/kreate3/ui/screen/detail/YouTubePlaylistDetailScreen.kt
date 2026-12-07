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
import androidx.compose.runtime.rememberUpdatedState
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
import me.knighthat.kreate3.ui.component.LIVE_PLAYLIST_SORTS
import me.knighthat.kreate3.ui.component.LoadPlaylistDialog
import me.knighthat.kreate3.ui.component.LocalNotifier
import me.knighthat.kreate3.ui.component.PlaylistSortSheet
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ProvideDownloadProgress
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SongFilterChips
import me.knighthat.kreate3.ui.component.SongItem
import me.knighthat.kreate3.ui.component.arrangedBy
import me.knighthat.kreate3.ui.component.playlistPictureKey
import me.knighthat.kreate3.ui.component.previewSongs
import me.knighthat.kreate3.ui.component.rememberSongTap
import me.knighthat.kreate3.ui.component.rememberYouTubePlaylistActions
import me.knighthat.kreate3.ui.component.thumbnailModel
import me.knighthat.kreate3.ui.navigation.YouTubePlaylist
import me.knighthat.kreate3.ui.screen.SongFilters
import me.knighthat.kreate3.ui.screen.SongTrait
import me.knighthat.kreate3.ui.screen.account.sheetFilters
import me.knighthat.kreate3.ui.screen.home.OriginChoice
import me.knighthat.kreate3.ui.theme.CoverTheme
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

/** Songs from the end of the list at which the next ones are asked for. */
private const val PREFETCH_DISTANCE = 10

/** What the user asked for that takes every song, waiting for them to agree to load the rest. */
private enum class NeedsAll(val canSkip: Boolean) {
    REVERSE(true),
    SORT(true),
    MOVE(false),
    REMOVE(false),
    FILTER(true),
}

/**
 * A playlist of YouTube, fetched when the screen opens and never stored. Its songs come part after
 * part as the list scrolls. Turning them around, sorting them, moving them, taking them out and
 * filtering them need them all, the user is asked before the rest is loaded for it.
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
    val loadStopped by viewModel.loadStopped.collectAsStateWithLifecycle()
    val preparing by viewModel.preparing.collectAsStateWithLifecycle()
    val isSaved by viewModel.bookmark.isOn.collectAsStateWithLifecycle()
    val edit = viewModel.edit.collectState(preparing)
    val searching by viewModel.searching.collectAsStateWithLifecycle()
    val query by viewModel.search.text.collectAsStateWithLifecycle()
    val fuzzy by viewModel.search.fuzzy.collectAsStateWithLifecycle()
    val minChars by Preferences.FUZZY_SEARCH_MIN_CHARS.collectAsStateWithLifecycle()
    val found by viewModel.found.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val reversedSetting by Preferences.PLAYLIST_REVERSED.collectAsStateWithLifecycle()
    val followsOrder by viewModel.followsOrder.collectAsStateWithLifecycle()
    // Only a whole playlist can run from its end, or the songs the user went on with
    val settled = !hasMore || loadStopped
    val reversed = reversedSetting && followsOrder && settled
    val sortSetting by Preferences.YOUTUBE_PLAYLIST_SORT.collectAsStateWithLifecycle()
    // Sorted like the order is turned around: once they are all there and the page follows it
    val sort = if (followsOrder && settled) sortSetting else emptyList()
    // The parts after the songs shown are in the playlist's order, not the one shown
    val inPlaylistOrder = !reversed && sort.isEmpty()
    val inPlaylistOrderNow by rememberUpdatedState(inPlaylistOrder)
    val shownSongs: () -> List<MediaItem> = { viewModel.listed().arrangedBy(sort, reversed) }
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

    // Like the header: what it was opened with until YouTube answers
    val ready = (state as? LiveState.Ready)?.value
    val cover = if (ready != null) ready.thumbnail else viewModel.opened.picture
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
                addTo = CollectionSource(
                    CollectionKind.PLAYLIST,
                    Origin.YOUTUBE,
                    viewModel.playlistId,
                ),
                songs = songs,
                hasMore = hasMore,
                loadStopped = loadStopped,
                onStopLoading = {
                    viewModel.stopLoading()
                    viewModel.followOrder()
                },
                isSaved = isSaved,
                onToggleSaved = viewModel.bookmark::toggle,
                onLoadMore = viewModel::loadMore,
                onRetry = viewModel::load,
                onBack = onBack,
                onEdit = onEdit,
                onAction = rememberYouTubePlaylistActions(
                    playlistId = viewModel.playlistId,
                    // The songs a search or the chips pick play alone: YouTube's shuffle and
                    // the parts that follow are the whole playlist's
                    shuffle = {
                        (viewModel.state.value as? LiveState.Ready)?.value?.shuffle
                            ?.takeUnless { viewModel.isNarrowed() }
                    },
                    continuation = {
                        viewModel.continuation.takeUnless {
                            viewModel.isNarrowed() || !inPlaylistOrderNow
                        }
                    },
                    songs = { shownSongs() },
                ),
                onSongClick = rememberSongTap(null, shownSongs),
                reversed = reversed,
                // Turned from what the page shows, which the setting may not be yet
                onToggleOrder = {
                    Preferences.PLAYLIST_REVERSED.update { !reversed }
                    viewModel.followOrder()
                },
                onLoadAndReverse = {
                    viewModel.loadAll(onFailed = { notifier.post(it) }) {
                        Preferences.PLAYLIST_REVERSED.update { true }
                        viewModel.followOrder()
                    }
                },
                sort = sort,
                onSortChange = { picked -> Preferences.YOUTUBE_PLAYLIST_SORT.update { picked } },
                onLoadAndSort = { then ->
                    viewModel.loadAll(onFailed = { notifier.post(it) }) {
                        viewModel.followOrder()
                        then()
                    }
                },
                share = viewModel::shareLink,
                filters = filters,
                onFilter = viewModel::filter,
                onLoadAndFilter = { trait ->
                    viewModel.loadAll(onFailed = { notifier.post(it) }) {
                        viewModel.filter { it.next(trait) }
                    }
                },
                // The account's liked songs are its own, nobody else can open them
                link = viewModel.shareLink().getOrNull()?.takeUnless { it.endsWith("list=LM") },
                searching = searching,
                onToggleSearching = viewModel::toggleSearching,
                query = query,
                onQueryChange = viewModel.search::type,
                fuzzy = fuzzy,
                onFuzzyChange = viewModel.search::setFuzzy,
                minChars = minChars,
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
 * @param loadStopped whether the user went on with [songs] as they are: scrolling fetches no more
 * and turning them around, sorting and filtering take them as the whole
 * @param onStopLoading stops fetching more, see [loadStopped]
 * @param isSaved whether the playlist is in the account's library, `null` hides the row
 * @param reversed whether the songs are listed from the playlist's end, only once they are all
 * there
 * @param onToggleOrder turns them around
 * @param onLoadAndReverse fetches the rest of the songs, then lists them from the end
 * @param sort what the songs are sorted by, the first before the second and so on, set in the
 * sheet a long press on the order button opens; none while they are not all there
 * @param onSortChange sets another
 * @param onLoadAndSort fetches the rest of the songs, then runs what it is given, which opens the
 * sheet
 * @param searching whether the search bar shows under the header's buttons, turned on from the
 * menu; [query] is what it holds, [found] are the songs it and [filters] keep. While it holds
 * text, [onLoadMore] isn't called
 * @param filters what the menu's chips pick, among every song of the playlist
 * @param onLoadAndFilter fetches the rest of the songs, then moves a chip to its next state
 * @param edit where moving and taking out songs stands
 * @param actions what the user can do about it
 */
@Composable
private fun YouTubePlaylistDetailContent(
    state: LiveState<YouTubePlaylistDetail>,
    songs: List<MediaItem>,
    hasMore: Boolean,
    loadStopped: Boolean,
    onStopLoading: () -> Unit,
    isSaved: Boolean?,
    onToggleSaved: () -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAction: (QueueAction) -> Unit,
    onSongClick: (MediaItem) -> Unit,
    reversed: Boolean,
    onToggleOrder: () -> Unit,
    onLoadAndReverse: () -> Unit,
    share: suspend () -> Result<String>,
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
    onLoadAndFilter: (SongTrait) -> Unit,
    edit: PlaylistEditState,
    actions: PlaylistEditActions,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    sort: List<PlaylistSongSort> = emptyList(),
    onSortChange: (List<PlaylistSongSort>) -> Unit = {},
    onLoadAndSort: (then: () -> Unit) -> Unit = { it() },
    link: String? = null,
    opened: OpenedItem = OpenedItem(null, null),
    pictureKey: String? = null,
    addTo: CollectionSource? = null,
) {
    val playlist = (state as? LiveState.Ready)?.value
    // Whether the songs are not all there and the user hasn't gone on without the rest
    val unsettled = hasMore && !loadStopped
    val listState = rememberLazyListState()
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    var downloadButtons by rememberSaveable { mutableStateOf(false) }
    // One thing over the covers at a time. Only once the mode is on: it may ask first, or fail
    LaunchedEffect(edit.mode) {
        if (edit.mode != CoverEditMode.NONE) downloadButtons = false
    }
    var asking by rememberSaveable { mutableStateOf<NeedsAll?>(null) }
    var sorting by rememberSaveable { mutableStateOf(false) }
    // The chip tapped on a playlist not loaded whole, kept for the spinner while the rest loads
    var picked by rememberSaveable { mutableStateOf<SongTrait?>(null) }
    val editing = rememberPlaylistEditing(edit, actions, listState, contentPadding, reversed)
    // Changes not sent are not lost without asking; while a request waits, back waits
    PlaylistEditBackHandler(edit) { confirmLeave = true }
    // What it was opened with until YouTube answers
    val cover = if (playlist != null) playlist.thumbnail else opened.picture
    val models = remember(cover) { listOfNotNull(thumbnailModel(cover, null)) }
    val providers = koinInject<Providers>()
    val songCovers = remember(songs, providers) { songs.songCovers(providers) }
    // Whether the search or the chips pick the songs listed
    val narrowed = query.isNotBlank() || filters.whileEditing(edit.mode) != SongFilters()
    val listed = if (narrowed) found else songs
    val shown = remember(listed, reversed, sort) { listed.arrangedBy(sort, reversed) }
    val foundIds = remember(found, narrowed) {
        if (narrowed) found.mapTo(HashSet()) { it.mediaId } else null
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
            reversed = reversed,
            onToggleOrder = {
                if (unsettled) {
                    picked = null
                    asking = NeedsAll.REVERSE
                } else {
                    onToggleOrder()
                }
            }.takeIf { playlist != null && shown.isNotEmpty() && !edit.editing },
            onOrderLongClick = {
                if (unsettled) {
                    picked = null
                    asking = NeedsAll.SORT
                } else {
                    sorting = true
                }
            }.takeIf { playlist != null && shown.isNotEmpty() && !edit.editing },
            orderLocked = unsettled,
            orderLoading = edit.preparing,
            menu = { onDismiss ->
                PlaylistMenu(
                    name = playlist?.name,
                    onDismiss = onDismiss,
                    onAction = onAction.takeIf { shown.isNotEmpty() },
                    share = share,
                    isSaved = isSaved,
                    onToggleSaved = onToggleSaved,
                    addTo = addTo,
                    mode = edit.mode,
                    // Stays on while the last song is taken out, so it can be turned off
                    canEdit = playlist?.editable == true &&
                            (edit.mode != CoverEditMode.NONE || songs.isNotEmpty()),
                    onModeChange = { new ->
                        picked = null
                        if (hasMore && new == CoverEditMode.REORDER)
                            asking = NeedsAll.MOVE
                        else if (hasMore && new == CoverEditMode.REMOVE)
                            asking = NeedsAll.REMOVE
                        else
                            actions.onModeChange(new)
                    },
                    onEdit = onEdit.takeIf { playlist?.editable == true },
                    onDelete = actions.onAskDelete,
                    canDelete = playlist?.editable == true,
                    busy = edit.busy,
                    downloadButtons = downloadButtons,
                    canShowDownloads = songs.isNotEmpty(),
                    onDownloadButtonsChange = { downloadButtons = it },
                    searching = searching,
                    onToggleSearching = onToggleSearching,
                    // Moving takes every song, and the songs edited are never disliked ones
                    filters = sheetFilters(emptyList(), OriginChoice(), {}) {
                        SongFilterChips(
                            filters,
                            onPick = { trait ->
                                if (unsettled) {
                                    picked = trait
                                    asking = NeedsAll.FILTER
                                } else {
                                    onFilter { it.next(trait) }
                                }
                            },
                            enabled = !edit.busy && edit.mode != CoverEditMode.REORDER,
                            dislikedEnabled = edit.mode == CoverEditMode.NONE,
                            locked = unsettled,
                            loading = picked.takeIf { edit.preparing },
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
                        fuzzy = fuzzy,
                        onFuzzyChange = onFuzzyChange,
                        minChars = minChars,
                        hint = stringResource(Res.string.screen_playlist_hint_search),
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
                    modifier = Modifier.animateItem(),
                    thumbnailOverlay = { DownloadCoverOverlay(song, shown = downloadButtons) },
                )
            }
            if (songs.isEmpty() && !hasMore)
                item(key = "empty") { EmptyPlaylist() }
            if (unsettled && query.isBlank())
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

    asking?.let { asked ->
        LoadPlaylistDialog(
            name = playlist?.name?.let { stringResource(Res.string.quoted, it) }
                ?: stringResource(Res.string.snackbar_this_playlist),
            onConfirm = {
                asking = null
                when (asked) {
                    NeedsAll.REVERSE -> onLoadAndReverse()
                    NeedsAll.SORT -> onLoadAndSort { sorting = true }
                    NeedsAll.MOVE -> actions.onModeChange(CoverEditMode.REORDER)
                    NeedsAll.REMOVE -> actions.onModeChange(CoverEditMode.REMOVE)
                    NeedsAll.FILTER -> picked?.let(onLoadAndFilter)
                }
            },
            onSkip = if (asked.canSkip) {
                {
                    asking = null
                    onStopLoading()
                    when (asked) {
                        NeedsAll.REVERSE -> onToggleOrder()
                        NeedsAll.SORT -> sorting = true
                        NeedsAll.FILTER -> picked?.let { trait -> onFilter { it.next(trait) } }
                        // Both save the whole playlist, they wait for the rest
                        NeedsAll.MOVE, NeedsAll.REMOVE -> Unit
                    }
                }
            } else {
                null
            },
            onDismiss = { asking = null },
        )
    }

    if (sorting)
        PlaylistSortSheet(
            selected = sort,
            onChange = onSortChange,
            onDismiss = { sorting = false },
            unsupported = PlaylistSongSort.entries.toSet() - LIVE_PLAYLIST_SORTS -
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
        loadStopped = false,
        onStopLoading = {},
        isSaved = false,
        onToggleSaved = {},
        onLoadMore = {},
        onRetry = {},
        onBack = {},
        onEdit = {},
        onAction = {},
        onSongClick = {},
        reversed = false,
        onToggleOrder = {},
        onLoadAndReverse = {},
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
        onLoadAndFilter = {},
        edit = PlaylistEditState(),
        actions = PlaylistEditActions(),
    )
}
