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

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.paging.cachedIn
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.database.repository.PlaylistRepository
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.download.KeptSongs
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.model.PlaylistSongSort
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.Providers
import me.knighthat.kreate3.source.PickedCovers
import me.knighthat.kreate3.ui.component.CoverEditMode
import me.knighthat.kreate3.ui.component.toMediaItem
import me.knighthat.kreate3.ui.component.toMediaItems
import me.knighthat.kreate3.ui.navigation.LocalPlaylist
import me.knighthat.kreate3.ui.screen.ItemSearch
import me.knighthat.kreate3.ui.screen.SearchText
import me.knighthat.kreate3.ui.screen.SongFilters
import me.knighthat.kreate3.ui.screen.account.WHILE_SHOWN
import me.knighthat.kreate3.ui.screen.home.OriginChoice
import me.knighthat.kreate3.ui.screen.keptBy
import kotlin.time.Duration.Companion.seconds

private const val TAG = "LocalPlaylistDetail"

/**
 * What the header of a playlist's page says about its songs.
 *
 * @property length how long they are together, in milliseconds
 * @property covers the covers of its first songs, see [songCovers]
 */
data class PlaylistOverview(val count: Int, val length: Long, val covers: List<Any>)

/**
 * The song a moved one goes right after in the playlist's own order, `null` for its start.
 *
 * @param shown the songs as listed once it was dropped, at [index]
 * @param reversed whether they are listed from the playlist's end: the song it goes after is then
 * the one below it, not the one above
 */
fun <T> songBefore(shown: List<T>, index: Int, reversed: Boolean): T? =
    shown.getOrNull(if (reversed) index + 1 else index - 1)

/** What the songs of a playlist's page are listed by. */
private data class Picks(
    val reversed: Boolean,
    val sort: List<PlaylistSongSort>,
    val query: String,
    val origins: OriginChoice,
    val filters: SongFilters,
)

/**
 * The playlist whose id is in the saved state, `null` while it loads or when it doesn't exist, and its songs.
 * Its songs can be moved and taken out, see [edit].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LocalPlaylistDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: PlaylistRepository,
    private val songRepository: UserSongRepository,
    private val scope: CoroutineScope,
    private val pictures: PickedCovers,
    private val keptSongs: KeptSongs,
) : ViewModel() {

    val playlistId: Long = checkNotNull(savedStateHandle[LocalPlaylist.ID]) {
        "LocalPlaylist.ID is missing from the saved state"
    }

    val playlist = repository.find(playlistId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), null)

    private val _editMode = MutableStateFlow(CoverEditMode.NONE)

    /** What the covers of [songs] do, see [edit]. */
    val editMode = _editMode.asStateFlow()

    /**
     * Whether [songs] and [arranged] run from the playlist's end, as
     * [Preferences.PLAYLIST_REVERSED] says, edited or not.
     */
    val reversed = Preferences.PLAYLIST_REVERSED.state

    /**
     * What [songs] are sorted by, as [Preferences.LOCAL_PLAYLIST_SORT] says, the playlist's own
     * order while empty. Moving the songs takes the playlist's own order, whatever this is:
     * [arranged] and what is saved are in it.
     */
    val sort = Preferences.LOCAL_PLAYLIST_SORT.state

    private val _searching = MutableStateFlow(false)

    /**
     * Whether the page shows its search bar, off at first and never stored: turned on from the
     * menu, see [toggleSearching]. Off while [editMode] reorders the songs.
     */
    val searching = _searching.asStateFlow()

    /**
     * What the search bar holds: [songs] are only the ones whose title, artists or album contain
     * it, or, while the bar's toggle is on fuzzy, match it roughly (then [storageSongs] holds
     * them, best first); every song while blank. It stays when the bar hides, and is emptied when
     * the songs are moved.
     */
    val search = SearchText()

    private val _origins = MutableStateFlow(OriginChoice())

    /** The origins the menu's source chips show and leave out, see [toggleOrigin]. */
    val origins = _origins.asStateFlow()

    /** The origins to offer a chip for, of the playlist's songs, see [OriginChoice.choices]. */
    val choices: StateFlow<List<Origin>> =
        combine(songRepository.playlistOrigins(playlistId), _origins) { stored, picked ->
            picked.choices(stored)
        }.stateIn(viewModelScope, WHILE_SHOWN, emptyList())

    private val _filters = MutableStateFlow(SongFilters())

    /** What the menu's other chips pick, see [filter]. */
    val filters = _filters.asStateFlow()

    // What the songs are listed by, no chip applies while they are moved
    private val picks =
        combine(
            combine(reversed, sort, ::Pair),
            search.request,
            _origins,
            _filters,
            _editMode,
        ) { (reversed, sort), request, origins, filters, mode ->
            // A fuzzy search reads the whole playlist, see storageSongs
            val query = if (request.fuzzy) "" else request.query
            if (mode == CoverEditMode.REORDER)
                Picks(reversed, emptyList(), query, OriginChoice(), SongFilters())
            else
                Picks(reversed, sort, query, origins, filters)
        }

    private val searcher = ItemSearch.forItems()

    /** The songs a page at a time, shown unless [storageSongs] holds a list. */
    val songs = picks
        // Where songs are kept doesn't change the pages, they stay as they are
        .map { it.copy(filters = SongFilters(disliked = it.filters.disliked)) }
        .distinctUntilChanged()
        .flatMapLatest { picks ->
            songRepository.ofPlaylist(
                playlistId,
                sortedBy = picks.sort,
                reversed = picks.reversed,
                query = picks.query,
                origins = picks.origins.shown,
                excluded = picks.origins.excluded,
                disliked = picks.filters.disliked,
            )
        }
        .toMediaItems()
        .cachedIn(viewModelScope)

    /**
     * The songs shown while the Cached or Downloaded chip isn't neutral or the search is a fuzzy
     * one, all at once; `null` while neither is, and until they are read. As on the Songs tab,
     * where a song is kept isn't in the database, so it can't be paged by it, and a fuzzy search
     * ranks the whole playlist.
     */
    val storageSongs: StateFlow<List<MediaItem>?> =
        combine(
            picks.map { it.filters.readsStorage },
            search.request.map { it.fuzzy }) { storage, fuzzy ->
            storage || fuzzy
        }
            .distinctUntilChanged()
            .flatMapLatest { reads -> if (reads) pickByStorage() else flowOf(null) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, WHILE_SHOWN, null)

    private val _arranged = MutableStateFlow<List<MediaItem>?>(null)

    /**
     * Every song of the playlist, as [reversed] says, while [editMode] is
     * [CoverEditMode.REORDER], `null` otherwise and while they load. A page of [songs] can't be dragged around, its songs move
     * in this list instead.
     */
    val arranged = _arranged.asStateFlow()

    private var arranging: Job? = null

    // A move is relative to another song, they are made in the order the user made them
    private val moves = Mutex()

    /** Every song the page lists right now, in its order, for the quick actions. */
    suspend fun allSongs(): List<MediaItem> {
        // As picks has it
        val moving = _editMode.value == CoverEditMode.REORDER
        val filters = if (moving) SongFilters() else _filters.value
        val origins = if (moving) OriginChoice() else _origins.value
        val storage = keptSongs.songs.value
        val request = search.currentRequest
        // A fuzzy search is what storageSongs holds
        if (request.fuzzy) storageSongs.value?.let { return it }
        val sortedBy = if (moving) emptyList() else sort.value
        return listed(reversed.value, request.query, origins, filters.disliked, sortedBy)
            .filter { filters.keeps(it, storage) }
    }

    /** Moves [origin]'s chip to its next state, see [OriginChoice.next]. */
    fun toggleOrigin(origin: Origin) = _origins.update { it.next(origin) }

    /** Changes what the menu's chips besides the sources pick, at once. */
    fun filter(transform: (SongFilters) -> SongFilters) = _filters.update(transform)

    /** Shows or hides the search bar, see [searching]; the search stays, hidden or not. */
    fun toggleSearching() {
        _searching.value = !_searching.value
    }

    /**
     * What the header says about the songs right now, whichever way [songs] run, every song of the
     * playlist whatever the search.
     */
    suspend fun overview(providers: Providers): PlaylistOverview {
        val songs = listed(reversed = false)
        return withContext(Dispatchers.Default) {
            PlaylistOverview(
                count = songs.size,
                length = songs.sumOf { it.mediaMetadata.durationMs ?: 0 },
                covers = songs.songCovers(providers),
            )
        }
    }

    // Every song of a large library takes long to turn into items, never on the main thread
    private suspend fun listed(
        reversed: Boolean,
        query: String = "",
        origins: OriginChoice = OriginChoice(),
        disliked: Requirement = Requirement.MUST_NOT_HAVE,
        sortedBy: List<PlaylistSongSort> = emptyList(),
    ): List<MediaItem> =
        withContext(Dispatchers.Default) {
            songRepository
                .listOfPlaylist(
                    playlistId,
                    sortedBy = sortedBy,
                    reversed = reversed,
                    query = query,
                    origins = origins.shown,
                    excluded = origins.excluded,
                    disliked = disliked,
                )
                .mapNotNull { it.toMediaItem() }
        }

    /** The songs of [picks] the filters keep, again as the playlist or what is kept changes. */
    private fun pickByStorage(): Flow<List<MediaItem>> {
        val listed = picks
            .flatMapLatest { picks ->
                songRepository.observeListOfPlaylist(
                    playlistId,
                    sortedBy = picks.sort,
                    reversed = picks.reversed,
                    query = picks.query,
                    origins = picks.origins.shown,
                    excluded = picks.origins.excluded,
                    disliked = picks.filters.disliked,
                )
            }
            // Turned into items once, not on every change of what is kept
            .map { songs -> songs.mapNotNull { it.toMediaItem() } }

        return combine(listed, picks, keptSongs.songs, search.request) { songs, picks, storage,
                                                                         request ->
            songs.keptBy(picks.filters, storage, request, searcher)
        }
    }

    /**
     * Switches [editMode] to [mode], loading [arranged] for [CoverEditMode.REORDER], which moves
     * the whole playlist: the search bar hides then.
     */
    fun edit(mode: CoverEditMode) {
        if (mode == _editMode.value) return
        if (mode == CoverEditMode.REORDER) {
            _searching.value = false
            search.clear()
        }
        _editMode.value = mode
        arranging?.cancel()
        _arranged.value = null
        if (mode == CoverEditMode.REORDER) arrange()
    }

    private fun arrange() {
        arranging = viewModelScope.launch { _arranged.value = listed(reversed.value) }
    }

    /**
     * Moves the song [songId] to right after [after] in the playlist's own order, to its start
     * when [after] is `null`, see [songBefore]. [arranged] is expected to show it there already. [onDone] tells whether it worked, when it didn't
     * [arranged] loads again to show the order the playlist kept.
     */
    fun moveSong(songId: String, after: String?, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val moved = try {
                moves.withLock { repository.moveSong(playlistId, songId, after) }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't move $songId after $after in playlist $playlistId" }
                false
            }
            if (!moved && _editMode.value == CoverEditMode.REORDER) {
                arranging?.cancel()
                arrange()
            }
            onDone(moved)
        }
    }

    /**
     * Takes the song [songId] out of the playlist, [onDone] tells whether it worked and gets how
     * to put it back, `null` when it failed or the song wasn't in it.
     */
    fun removeSong(songId: String, onDone: (removed: Boolean, undo: (() -> Unit)?) -> Unit) {
        viewModelScope.launch {
            val position = try {
                Result.success(repository.removeSong(playlistId, songId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't remove $songId from playlist $playlistId" }
                Result.failure(e)
            }
            onDone(position.isSuccess, position.getOrNull()?.let { { putBack(songId, it) } })
        }
    }

    /**
     * Deletes the playlist on the app's scope, the page is leaving. [onDone] tells whether it
     * worked, on the main thread.
     */
    fun delete(onDone: (Boolean) -> Unit) {
        scope.launch {
            val deleted = try {
                val picture = repository.find(playlistId).first()?.thumbnail
                repository.delete(playlistId)
                // A picture picked for the playlist has no other use
                pictures.discard(PickedCovers.ownerOf(playlistId), picture, null)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't delete playlist $playlistId" }
                false
            }
            withContext(Dispatchers.Main) { onDone(deleted) }
        }
    }

    /**
     * Puts the song [songId] back at [position], where [removeSong] took it from, on the app's
     * scope: the page may be gone by the time Undo is tapped.
     */
    private fun putBack(songId: String, position: Int) {
        scope.launch {
            try {
                repository.addSong(playlistId, songId, position)
                // Being moved, the songs dragged around are a copy
                if (_editMode.value == CoverEditMode.REORDER) viewModelScope.launch {
                    arranging?.cancel()
                    arrange()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't put $songId back in playlist $playlistId" }
            }
        }
    }
}
