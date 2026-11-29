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

package me.knighthat.kreate3.ui.screen.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.download.KeptSongs
import me.knighthat.kreate3.download.SongDownloads
import me.knighthat.kreate3.download.SongStorage
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicLibrary
import me.knighthat.kreate3.provider.youtube.YouTubeLibrary
import me.knighthat.kreate3.ui.component.origin
import me.knighthat.kreate3.ui.component.toMediaItem
import me.knighthat.kreate3.ui.component.toMediaItems
import me.knighthat.kreate3.ui.screen.SearchText
import me.knighthat.kreate3.ui.screen.account.WHILE_SHOWN

/**
 * What the Songs tab shows on top of its origins, all off at first. They live with the view
 * model, as long as the tab is in the back stack.
 *
 * @property withDisliked shows the songs the user disliked too
 * @property cachedOnly only the songs with a whole copy in the cache
 * @property downloadedOnly only the songs the user downloaded; the sheet never turns it on with
 * [cachedOnly]
 */
data class SongFilters(
    val withDisliked: Boolean = false,
    val cachedOnly: Boolean = false,
    val downloadedOnly: Boolean = false,
) {

    /** Whether only the songs kept on the device show. */
    val keptOnly: Boolean
        get() = cachedOnly || downloadedOnly

    /** Whether [song] shows, where [storage] says each song is kept ([KeptSongs.songs]). */
    fun keeps(song: MediaItem, storage: Map<String, SongStorage>): Boolean {
        if (!keptOnly) return true
        val kept = song.origin?.let { storage[SongDownloads.key(it, song.mediaId)] }
        return (cachedOnly && kept == SongStorage.CACHED)
                || (downloadedOnly && kept == SongStorage.DOWNLOADED)
    }
}

/**
 * The songs in the active user's library, of the origins the filter shows, matching the search
 * bar's [search]. Pages are kept while
 * the screen lives.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeSongsViewModel(
    private val songRepository: UserSongRepository,
    private val openSubsonicLibrary: OpenSubsonicLibrary,
    private val youtubeLibrary: YouTubeLibrary,
    private val keptSongs: KeptSongs,
) : ViewModel() {

    private val _filters = MutableStateFlow(SongFilters())

    val filter = OriginFilter(
        viewModelScope,
        Preferences.HOME_SONGS_ORIGINS,
        Preferences.HOME_SONGS_EXCLUDED_ORIGINS,
        stored = songRepository.origins(),
    )

    val filters: StateFlow<SongFilters> = _filters.asStateFlow()

    /**
     * What the search bar holds: the tab shows only the songs whose title, artists or album
     * contain it, every song while blank.
     */
    val search = SearchText()

    private val _pulling = MutableStateFlow(false)

    /** Whether the user's pull to refresh is waiting for the libraries, see [pull]. */
    val pulling: StateFlow<Boolean> = _pulling.asStateFlow()

    /** What the library is read by: the origins picked, disliked songs or not, the search. */
    private val picks =
        combine(
            filter.choice,
            _filters.map { it.withDisliked }.distinctUntilChanged(),
            search.query,
            ::Triple,
        )

    /** The library's songs a page at a time, shown unless [keptOnlySongs] holds a list. */
    val songs: Flow<PagingData<MediaItem>> =
        picks
            .flatMapLatest { (picked, withDisliked, query) ->
                songRepository.all(
                    origins = picked.shown,
                    excluded = picked.excluded,
                    withDisliked = withDisliked,
                    query = query,
                )
            }
            .toMediaItems()
            .cachedIn(viewModelScope)

    /**
     * The songs shown while Cached only or Downloaded only is on, all at once; `null` while
     * neither is, and until they are read. Where a song is kept isn't in the database, so it
     * can't be paged by it. Picked from the pages instead, the list would collapse when the
     * library changes, as a download makes it: only a stretch of it is loaded again, and few
     * of those songs may be kept.
     */
    val keptOnlySongs: StateFlow<List<MediaItem>?> =
        _filters.map { it.keptOnly }
            .distinctUntilChanged()
            .flatMapLatest { keptOnly -> if (keptOnly) pickKept() else flowOf(null) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, WHILE_SHOWN, null)

    /**
     * Brings the songs liked on the server and on YouTube into the library, call it when the tab
     * shows. Each does nothing while it isn't set up.
     */
    fun refresh() {
        openSubsonicLibrary.refresh()
        youtubeLibrary.refresh()
    }

    /**
     * [refresh] asked by the user: each library syncs now, whatever was done lately, and [pulling]
     * lasts until both are done. Each does nothing while it isn't set up.
     */
    fun pull() {
        if (_pulling.value) return
        _pulling.value = true
        viewModelScope.launch {
            try {
                joinAll(openSubsonicLibrary.refreshNow(), youtubeLibrary.refreshNow())
            } finally {
                _pulling.value = false
            }
        }
    }

    /** Changes what the tab shows on top of its origins, at once. */
    fun filter(transform: (SongFilters) -> SongFilters) = _filters.update(transform)

    /** Every song of the list right now, in its order, for the quick actions. */
    suspend fun allSongs(): List<MediaItem> =
        // Every song of a large library takes long to turn into items, never on the main thread
        withContext(Dispatchers.Default) {
            val filters = _filters.value
            val storage = keptSongs.songs.value
            songRepository
                .list(
                    origins = filter.choice.value.shown,
                    excluded = filter.choice.value.excluded,
                    withDisliked = filters.withDisliked,
                    query = search.current,
                )
                .mapNotNull { it.toMediaItem() }
                .filter { filters.keeps(it, storage) }
        }

    /** The songs of [picks] the filters keep, again as the library or what is kept changes. */
    private fun pickKept(): Flow<List<MediaItem>> {
        val library = picks
            .flatMapLatest { (picked, withDisliked, query) ->
                songRepository.observeList(
                    origins = picked.shown,
                    excluded = picked.excluded,
                    withDisliked = withDisliked,
                    query = query,
                )
            }
            // Turned into items once, not on every change of what is kept
            .map { songs -> songs.mapNotNull { it.toMediaItem() } }

        return combine(library, _filters, keptSongs.songs) { songs, filters, storage ->
            songs.filter { filters.keeps(it, storage) }
        }
    }
}
