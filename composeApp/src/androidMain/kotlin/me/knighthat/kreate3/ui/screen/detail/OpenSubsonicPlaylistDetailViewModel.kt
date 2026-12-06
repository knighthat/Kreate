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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import me.knighthat.kreate3.composeapp.R
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.download.KeptSongs
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.opensubsonic.ServerException
import me.knighthat.kreate3.provider.opensubsonic.Shareable
import me.knighthat.kreate3.source.withoutDisliked
import me.knighthat.kreate3.ui.component.CoverEditMode
import me.knighthat.kreate3.ui.component.toLiveMediaItem
import me.knighthat.kreate3.ui.navigation.OpenSubsonicPlaylist
import me.knighthat.kreate3.ui.screen.ItemSearch
import me.knighthat.kreate3.ui.screen.SearchText
import me.knighthat.kreate3.ui.screen.SongFilters
import me.knighthat.kreate3.ui.screen.narrowed

private const val TAG = "OpenSubsonicPlaylist"

/**
 * A playlist of the OpenSubsonic server as its screen shows it.
 *
 * @property editable whether the user may change or delete it, found when the page opens
 */
data class OpenSubsonicPlaylistDetail(
    val name: String,
    val thumbnail: Uri?,
    val songs: List<MediaItem>,
    val editable: Boolean,
)

/**
 * Fetches the playlist whose id on the server is in the saved state, and its songs. Nothing is
 * stored. Its songs can be moved and taken out, see [edit].
 */
class OpenSubsonicPlaylistDetailViewModel(
    context: Context,
    savedStateHandle: SavedStateHandle,
    private val provider: OpenSubsonicProvider,
    library: UserSongRepository,
    scope: CoroutineScope,
    keptSongs: KeptSongs,
) : LiveDetailViewModel<OpenSubsonicPlaylistDetail>(context, library.dislikedIds()) {

    val playlistId: String = checkNotNull(savedStateHandle[OpenSubsonicPlaylist.ID]) {
        "OpenSubsonicPlaylist.ID is missing from the saved state"
    }

    /** What the screen shows of the playlist until the server answers. */
    val opened: OpenedItem = savedStateHandle.openedItem()

    override suspend fun notFound(): String = serverOff()

    /** Whether the user may make shares on the server, `false` until that is known. */
    val canShare = provider.canShare(viewModelScope)

    /** Moving and taking out songs, and deleting the playlist. */
    val edit = PlaylistEdit(
        scope = scope,
        shown = { (state.value as? LiveState.Ready)?.value?.songs },
        hidden = { disliked.value },
    )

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

    /** What the menu's chips pick, see [filter]. */
    val filters: StateFlow<SongFilters> = _filters.asStateFlow()

    /**
     * The playlist's songs that the search finds and [filters] keep, as they apply while editing
     * ([SongFilters.whileEditing]), in its order.
     */
    val found: StateFlow<List<MediaItem>> =
        combine(
            unfiltered,
            disliked,
            combine(_filters, edit.mode, SongFilters::whileEditing),
            search.request,
            keptSongs.songs,
        ) { fetched, hidden, filters, request, storage ->
            val songs = (fetched as? LiveState.Ready)?.value?.songs.orEmpty()
            songs.narrowed(filters, request, hidden, storage, searcher)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        load()
    }

    /**
     * The songs the page lists right now, in the playlist's order: what its taps and quick
     * actions play.
     */
    fun listed(): List<MediaItem> =
        if (search.currentRequest.isEmpty && _filters.value.whileEditing(edit.mode.value) == SongFilters())
            (state.value as? LiveState.Ready)?.value?.songs.orEmpty()
        else
            found.value

    /** Changes what the menu's chips pick, at once. */
    fun filter(transform: (SongFilters) -> SongFilters) = _filters.update(transform)

    /** Shows or hides the search bar, see [searching]; the search stays, hidden or not. */
    fun toggleSearching() {
        _searching.value = !_searching.value
    }

    /**
     * Starts editing with [mode]. Moving songs moves the whole playlist: the search bar hides and
     * the search is emptied.
     */
    fun startEditing(mode: CoverEditMode) {
        if (mode == CoverEditMode.REORDER) {
            _searching.value = false
            search.clear()
        }
        edit.start(mode)
    }

    /**
     * Sends the changes: songs only taken out are removed by their id, whatever else changed on
     * the server meanwhile. A new order makes the server take every song out and get them back in
     * order, which only goes ahead while the playlist is what the page showed. A song the user
     * disliked, which the page doesn't show, and a song the playlist has twice keep their
     * places. Editing ends either way, with the changes on the page when it worked, the server's
     * playlist as it was when it didn't.
     *
     * @param onDone gets whether it worked and what to tell the user, on the main thread
     */
    fun saveChanges(onDone: (saved: Boolean, message: String) -> Unit) {
        edit.save(
            commit = { changes ->
                try {
                    when (provider.rearrangePlaylist(playlistId) { place(it, changes) }) {
                        true -> SaveResult.Saved
                        false -> SaveResult.Changed
                        null -> SaveResult.Failed(serverOff())
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ServerException) {
                    Logger.w(e, TAG) { "Couldn't save the changes of playlist $playlistId" }
                    SaveResult.Failed(e.reason())
                }
            },
            applied = { result, songs ->
                when (result) {
                    // The disliked songs weren't edited, they stay where they were
                    SaveResult.Saved -> amend {
                        copy(songs = this.songs.rearranged(songs, disliked.value))
                    }
                    // The server's playlist is not what the page showed, it is fetched again
                    SaveResult.Changed -> load()
                    is SaveResult.Failed -> {}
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

    /**
     * Deletes the playlist from the server. [onDone] gets whether it worked, on the main thread.
     */
    fun deletePlaylist(onDone: (Boolean) -> Unit) {
        edit.delete(call = { provider.deletePlaylist(playlistId) }, onDone = onDone)
    }

    /**
     * What the server should have after the changes. Songs only taken out leave [current] without
     * them. Otherwise [current] with the songs the page shows, one place each, in the new order;
     * `null` when they are not the songs the page showed.
     */
    private fun place(current: List<String>, changes: PlaylistChanges): List<String>? {
        if (changes.onlyRemoved) return current.filter { it !in changes.removed }

        val seen = HashSet<String>()
        val slots = current.indices.filter {
            seen.add(current[it]) && current[it] !in changes.hidden
        }
        // Only what the page showed is moved, anything else means the playlist changed
        if (slots.map { current[it] } != changes.original) return null

        // The songs left fill the first places, the other places and the copies of the taken
        // songs go; disliked songs and copies of the ones kept stay where they are
        val rank = slots.withIndex().associate { (rank, slot) -> slot to rank }
        return buildList {
            current.forEachIndexed { index, id ->
                val place = rank[index]
                when {
                    place != null -> if (place < changes.order.size) add(changes.order[place])
                    id !in changes.removed -> add(id)
                }
            }
        }
    }

    override suspend fun fetch(): OpenSubsonicPlaylistDetail? {
        val (playlist, songs, editable) = provider.playlistWithSongs(playlistId) ?: return null
        return OpenSubsonicPlaylistDetail(
            name = playlist.name,
            thumbnail = playlist.thumbnail,
            songs = songs.map { it.toLiveMediaItem() }.distinctBy { it.mediaId },
            editable = editable,
        )
    }

    override fun OpenSubsonicPlaylistDetail.withoutSongs(disliked: Set<String>) =
        copy(songs = songs.withoutDisliked(disliked))

    /**
     * A link to the playlist that anyone can open. See
     * [OpenSubsonicAlbumDetailViewModel.shareLink].
     */
    suspend fun shareLink(name: String?): Result<String> =
        provider.shareLinkOf(Shareable.Playlist(playlistId), name)
}
