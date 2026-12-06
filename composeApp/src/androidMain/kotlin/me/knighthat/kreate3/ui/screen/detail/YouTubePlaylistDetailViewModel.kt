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

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import co.touchlab.kermit.Logger
import com.eygraber.uri.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.knighthat.kreate3.composeapp.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.error_source_not_found_playlist
import me.knighthat.kreate3.composeapp.resources.error_source_not_found_playlist_unnamed
import me.knighthat.kreate3.composeapp.resources.snackbar_this_playlist
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.download.KeptSongs
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.provider.youtube.PlaylistPrivacy
import me.knighthat.kreate3.provider.youtube.YouTubeException
import me.knighthat.kreate3.provider.youtube.YouTubeLinks
import me.knighthat.kreate3.provider.youtube.YouTubePlaylistEntry
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.provider.youtube.YouTubeQueueStart
import me.knighthat.kreate3.source.withoutDisliked
import me.knighthat.kreate3.source.youtube.HEADER_ARTWORK
import me.knighthat.kreate3.source.youtube.SONG_ARTWORK
import me.knighthat.kreate3.source.youtube.artwork
import me.knighthat.kreate3.ui.component.CoverEditMode
import me.knighthat.kreate3.ui.component.toLiveMediaItem
import me.knighthat.kreate3.ui.navigation.YouTubePlaylist
import me.knighthat.kreate3.ui.screen.ItemSearch
import me.knighthat.kreate3.ui.screen.SearchText
import me.knighthat.kreate3.ui.screen.SongFilters
import me.knighthat.kreate3.ui.screen.narrowed

/**
 * A playlist of YouTube as its screen shows it, its songs are [YouTubePlaylistDetailViewModel.songs].
 *
 * @property editable whether the signed in user may change or delete it: it is theirs
 * @property isPrivate whether only its owner can see it; YouTube tells only the owner
 */
data class YouTubePlaylistDetail(
    val name: String,
    val thumbnail: Uri?,
    val subtitle: String?,
    val summary: String? = null,
    val editable: Boolean = false,
    val isPrivate: Boolean = false,
    val shuffle: YouTubeQueueStart? = null,
)

/**
 * Fetches the playlist whose id is in the saved state from YouTube, and its songs part after part
 * as they are scrolled to. Nothing is stored. The user's own playlists can be edited, see [edit];
 * another's can be added to the library of the signed in account, see [bookmark].
 *
 * @param scope the app's, where a change is sent
 */
class YouTubePlaylistDetailViewModel(
    context: Context,
    savedStateHandle: SavedStateHandle,
    private val provider: YouTubeProvider,
    library: UserSongRepository,
    scope: CoroutineScope,
    notifier: Notifier,
    keptSongs: KeptSongs,
) : LiveDetailViewModel<YouTubePlaylistDetail>(context, library.dislikedIds()) {

    val playlistId: String = checkNotNull(savedStateHandle[YouTubePlaylist.ID]) {
        "YouTubePlaylist.ID is missing from the saved state"
    }

    /** What the screen shows of the playlist until YouTube answers. */
    val opened: OpenedItem = savedStateHandle.openedItem()

    override suspend fun notFound(): String = youTubeNotFound(
            opened.name,
        Res.string.error_source_not_found_playlist,
        Res.string.error_source_not_found_playlist_unnamed
    )

    /**
     * Whether the playlist is in the library of the signed in account ("Add to library"). Off
     * (`null`) while signed out, for the user's own playlists and for the ones without the button.
     */
    val bookmark = SourceToggle(
        scope,
        notifier,
        send = { on -> provider.savePlaylist(playlistId, on) },
        failure = { e, _ ->
            e.youTubeFailure(itemName(opened.name, Res.string.snackbar_this_playlist))
        },
    )

    private val _songs = MutableStateFlow(emptyList<MediaItem>())
    private val _hasMore = MutableStateFlow(false)

    /** The token of the part of the playlist after [songs], `null` when they are all there. */
    var continuation: String? = null
        private set
    private var more: Job? = null

    /**
     * The songs fetched so far, in the playlist's order, each once. The ones the user disliked
     * are left out.
     */
    val songs: StateFlow<List<MediaItem>> =
        combine(_songs, disliked, List<MediaItem>::withoutDisliked)
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Whether YouTube has songs after [songs], see [loadMore]. */
    val hasMore: StateFlow<Boolean> = _hasMore.asStateFlow()

    private val _searching = MutableStateFlow(false)

    /**
     * Whether the page shows its search bar, off at first and never stored: turned on from the
     * menu, see [toggleSearching]. Moving the songs turns it off.
     */
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    /**
     * What the search bar holds: [found] are the songs whose title, artists or album contain it,
     * or, while the bar's toggle is on fuzzy, match it roughly, best first. It stays when the bar
     * hides, and is emptied when the songs are moved.
     */
    val search = SearchText()

    private val searcher = ItemSearch.forItems()

    private val _filters = MutableStateFlow(SongFilters())

    /**
     * What the menu's chips pick, see [filter]. They pick among every song of the playlist, so
     * the page asks for them only once all are there ([loadAll]); fetching the playlist again
     * starts them over.
     */
    val filters: StateFlow<SongFilters> = _filters.asStateFlow()

    // What names each place of the playlist, by the song's id: a song held twice has two. Only
    // the signed in owner is given them.
    private val places = MutableStateFlow(emptyMap<String, List<String>>())

    private val _preparing = MutableStateFlow(false)

    /** Whether the rest of the songs is being fetched, see [loadAll]. */
    val preparing: StateFlow<Boolean> = _preparing.asStateFlow()

    private val _loadStopped = MutableStateFlow(false)

    /**
     * Whether the user chose to go on with the songs fetched so far: scrolling fetches no more,
     * see [stopLoading]. Fetching the playlist again ends it.
     */
    val loadStopped: StateFlow<Boolean> = _loadStopped.asStateFlow()

    private val _followsOrder = MutableStateFlow(false)

    /**
     * Whether the page lists its songs as the saved sort order says: when they all came with the
     * page, or once the user turned them around on it, see [followOrder]. Songs that become
     * complete by scrolling stay as they are, the list never turns around by itself.
     */
    val followsOrder: StateFlow<Boolean> = _followsOrder.asStateFlow()

    // Whether a request of the changes got through, the playlist is then not what the page showed
    private var touched = false

    /** Moving and taking out songs, and deleting the playlist. */
    val edit = PlaylistEdit(
        scope = scope,
        // Not songs.value: it is behind the part startEditing has just fetched
        shown = {
            _songs.value.withoutDisliked(disliked.value).takeIf { state.value is LiveState.Ready }
        },
        hidden = { disliked.value },
    )

    /**
     * The songs fetched so far that the search finds and [filters] keep, as they apply while
     * editing ([SongFilters.whileEditing]), in the playlist's order.
     */
    val found: StateFlow<List<MediaItem>> =
        combine(
            _songs,
            disliked,
            combine(_filters, edit.mode, SongFilters::whileEditing),
            search.request,
            keptSongs.songs,
        ) { songs, hidden, filters, request, storage ->
            songs.narrowed(filters, request, hidden, storage, searcher)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        load()
    }

    override suspend fun fetch(): YouTubePlaylistDetail? {
        more?.cancel()
        val page = provider.playlistPage(playlistId) ?: return null
        _songs.value = emptyList()
        _loadStopped.value = false
        places.value = emptyMap()
        _filters.value = SongFilters()
        add(page.entries, page.continuation)
        _followsOrder.value = page.continuation == null
        // Asked in the session, the page tells whether the playlist is in the library
        bookmark.known(page.saved.takeIf { provider.isSignedIn() && !page.editable })
        return YouTubePlaylistDetail(
            name = page.playlist.name,
            thumbnail = provider.artwork(page.playlist.thumbnail, HEADER_ARTWORK),
            subtitle = page.author,
            summary = page.summary,
            editable = page.editable,
            isPrivate = page.privacy == PlaylistPrivacy.PRIVATE,
            shuffle = page.shuffle,
        )
    }

    // The songs are kept apart, in songs
    override fun YouTubePlaylistDetail.withoutSongs(disliked: Set<String>) = this

    /** The songs the page lists right now: what its taps and quick actions play. */
    fun listed(): List<MediaItem> = if (isNarrowed()) found.value else songs.value

    /** Whether the search or [filters] pick the songs listed, rather than the whole playlist. */
    fun isNarrowed(): Boolean =
        !search.currentRequest.isEmpty ||
                _filters.value.whileEditing(edit.mode.value) != SongFilters()

    /** Changes what the menu's chips pick, at once. */
    fun filter(transform: (SongFilters) -> SongFilters) = _filters.update(transform)

    /** Shows or hides the search bar, see [searching]; the search stays, hidden or not. */
    fun toggleSearching() {
        _searching.value = !_searching.value
    }

    /**
     * Fetches the next songs unless they are on their way or there are none. A failure leaves
     * the list as it is, the next call tries again.
     */
    fun loadMore() {
        if (_loadStopped.value) return
        val token = continuation ?: return
        if (more?.isActive == true) return
        more = viewModelScope.launch {
            try {
                val page = provider.playlistEntries(token)
                add(page.items, page.continuation)
            } catch (_: YouTubeException) {
                // Scrolling to the end again retries
            }
        }
    }

    private fun add(entries: List<YouTubePlaylistEntry>, next: String?) {
        places.update { known ->
            val grown = known.toMutableMap()
            entries.forEach { entry ->
                val id = entry.song.song.id
                entry.setVideoId?.let { grown[id] = grown[id].orEmpty() + it }
            }
            grown
        }
        val items = entries.map { entry ->
            val song = entry.song
            song.toLiveMediaItem(
                provider.artwork(song.song.thumbnail ?: song.album?.thumbnail, SONG_ARTWORK)
            )
        }
        _songs.update { shown ->
            val ids = shown.mapTo(HashSet()) { it.mediaId }
            shown + items.filter { ids.add(it.mediaId) }
        }
        continuation = next
        _hasMore.value = next != null
    }

    /**
     * Stops scrolling from fetching the rest of the songs, for an action that goes on with the
     * ones fetched so far. A call already fetching finishes its part, [loadAll] still fetches
     * everything when asked.
     */
    fun stopLoading() {
        _loadStopped.value = true
    }

    /** The page goes by the saved sort order from now on, see [followsOrder]. */
    fun followOrder() {
        _followsOrder.value = true
    }

    /**
     * Fetches every song not there yet, [preparing] meanwhile, then runs [then], at once when
     * they all are. A failure keeps the songs that came, and [onFailed] gets what to tell the
     * user. Does nothing while a call is still fetching.
     */
    fun loadAll(onFailed: (String) -> Unit, then: () -> Unit) {
        if (_preparing.value) return
        if (!_hasMore.value) {
            then()
            return
        }
        _preparing.value = true
        val running = more
        // The one fetch of the page meanwhile, loadMore asks for nothing beside it
        more = viewModelScope.launch {
            try {
                running?.join()
                while (true) {
                    val token = continuation ?: break
                    val page = provider.playlistEntries(token)
                    add(page.items, page.continuation)
                }
                then()
            } catch (e: CancellationException) {
                throw e
            } catch (e: YouTubeException) {
                onFailed(e.reason())
            } finally {
                _preparing.value = false
            }
        }
    }

    /**
     * Starts editing with [mode]. Editing takes every song of the playlist, the rest is fetched
     * first, see [loadAll]; when that fails nothing starts. Moving the songs also hides the
     * search bar.
     */
    fun startEditing(mode: CoverEditMode, onFailed: (String) -> Unit) {
        // Switching modes while editing has everything already
        if (edit.arranging.value != null)
            begin(mode)
        else
            loadAll(onFailed) { begin(mode) }
    }

    private fun begin(mode: CoverEditMode) {
        if (mode == CoverEditMode.REORDER) {
            _searching.value = false
            search.clear()
        }
        edit.start(mode)
    }

    /**
     * Sends the changes: the songs taken out in one request, then each song that has to move to
     * its place in a request of its own. Editing ends either way, with the changes on the page
     * when it worked; when it didn't, and some request got through, the playlist is fetched
     * again, else the page keeps the songs as they were.
     *
     * @param onDone gets whether it worked and what to tell the user, on the main thread
     */
    fun saveChanges(onDone: (saved: Boolean, message: String) -> Unit) {
        touched = false
        edit.save(
            commit = { changes ->
                try {
                    send(changes)
                    SaveResult.Saved
                } catch (e: CancellationException) {
                    throw e
                } catch (e: YouTubeException) {
                    Logger.w(e, TAG) { "Couldn't save the changes of playlist $playlistId" }
                    SaveResult.Failed(e.reason())
                }
            },
            applied = { result, arranged ->
                when (result) {
                    SaveResult.Saved -> {
                        // The disliked songs weren't edited, they stay where they were
                        val hidden = disliked.value
                        _songs.update { it.rearranged(arranged, hidden) }
                        val kept = arranged.mapTo(HashSet()) { it.mediaId } + hidden
                        places.update { known -> known.filterKeys { it in kept } }
                    }

                    else -> if (touched) load()
                }
            },
            onDone = { result ->
                onDone(
                    result == SaveResult.Saved,
                    when (result) {
                        SaveResult.Saved -> context.getString(R.string.snackbar_changes_saved)
                        SaveResult.Changed ->
                            context.getString(R.string.error_playlist_changed_on_server)

                        is SaveResult.Failed ->
                            context.getString(R.string.error_playlist_save_changes, result.reason)
                    }
                )
            },
        )
    }

    private suspend fun send(changes: PlaylistChanges) {
        val known = places.value
        // A song held twice goes with every place it has
        val taken = changes.removed.flatMap { id -> known[id].orEmpty().map { it to id } }
        provider.removeFromPlaylist(playlistId, taken)
        touched = true

        // Each place by the first one of its song, which is where the page shows it
        val first = { id: String -> known[id]?.firstOrNull() }
        for ((id, before) in moves(
            changes.original.filter { it !in changes.removed },
            changes.order
        )) {
            provider.moveInPlaylist(
                playlistId,
                first(id) ?: continue,
                before?.let(first)
            )
        }
    }

    /**
     * Deletes the playlist from YouTube. [onDone] gets whether it worked, on the main thread.
     */
    fun deletePlaylist(onDone: (Boolean) -> Unit) {
        edit.delete(call = { provider.deletePlaylist(playlistId) }, onDone = onDone)
    }

    /** The playlist's public link, it needs no request. */
    fun shareLink(): Result<String> = Result.success(YouTubeLinks.playlist(playlistId))
}

private const val TAG = "YouTubePlaylist"

/**
 * The moves that turn [from] into [to], which hold the same ids: each is an id and the id it goes
 * right before, `null` for the end. Ids that are in the same order in both stay where they are,
 * the most of them that can, so a few songs moved make a few moves. The moves are to be made in
 * the order given: from the end of [to], each id goes before the one that follows it there, which
 * is already in place.
 */
fun moves(from: List<String>, to: List<String>): List<Pair<String, String?>> {
    if (from == to) return emptyList()
    val target = to.withIndex().associate { (index, id) -> id to index }
    val stays = longestIncreasing(from.map { target.getValue(it) }).mapTo(HashSet()) { to[it] }

    val result = ArrayList<Pair<String, String?>>()
    var following: String? = null
    for (id in to.asReversed()) {
        if (id !in stays) result += id to following
        following = id
    }
    return result
}

/** The values of a longest increasing run of [values], which are all different. */
private fun longestIncreasing(values: List<Int>): List<Int> {
    // Patience sorting: the smallest value an increasing run of each length can end with
    val tails = ArrayList<Int>()
    val tailIndex = ArrayList<Int>()
    val previous = IntArray(values.size) { -1 }
    values.forEachIndexed { index, value ->
        var low = 0
        var high = tails.size
        while (low < high) {
            val mid = (low + high) / 2
            if (tails[mid] < value) low = mid + 1 else high = mid
        }
        if (low == tails.size) {
            tails += value
            tailIndex += index
        } else {
            tails[low] = value
            tailIndex[low] = index
        }
        previous[index] = if (low > 0) tailIndex[low - 1] else -1
    }
    val run = ArrayDeque<Int>()
    var at = tailIndex.lastOrNull() ?: -1
    while (at >= 0) {
        run.addFirst(values[at])
        at = previous[at]
    }
    return run
}
