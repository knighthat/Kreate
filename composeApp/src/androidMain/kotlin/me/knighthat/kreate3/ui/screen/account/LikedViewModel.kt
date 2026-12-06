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

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.flatMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.error_like_song
import me.knighthat.kreate3.composeapp.resources.error_remove_like
import me.knighthat.kreate3.composeapp.resources.snackbar_removed_from_like
import me.knighthat.kreate3.composeapp.resources.snackbar_removed_from_like_count
import me.knighthat.kreate3.composeapp.resources.snackbar_removed_from_like_some_failed
import me.knighthat.kreate3.database.model.UserSongView
import me.knighthat.kreate3.database.paging.SortDirection
import me.knighthat.kreate3.database.paging.SortOrder
import me.knighthat.kreate3.database.paging.UserSongSort
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.notification.Message
import me.knighthat.kreate3.notification.MessageDuration
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicLibrary
import me.knighthat.kreate3.provider.youtube.YouTubeLibrary
import me.knighthat.kreate3.ui.component.UiText
import me.knighthat.kreate3.ui.component.get
import me.knighthat.kreate3.ui.component.matches
import me.knighthat.kreate3.ui.component.toMediaItem
import me.knighthat.kreate3.ui.screen.ITEM_FUZZY_FIELDS
import me.knighthat.kreate3.ui.screen.ItemSearch
import me.knighthat.kreate3.ui.screen.SONG_VIEW_FUZZY_FIELDS
import me.knighthat.kreate3.ui.screen.SearchText
import me.knighthat.kreate3.ui.screen.home.OriginChoice
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Instant

/**
 * A liked song: its [item], and [time] saying how long ago it was liked.
 *
 * @property query the query the row came from, a new one for every order or filter: the same
 * song in another query is another row, the list doesn't follow it there
 */
@Immutable
class LikedRow(val item: MediaItem, val time: String, val query: Int)

/**
 * The songs the active user liked, most recently liked first. Nothing is kept: the page opens on
 * every origin, newest first.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LikedViewModel(
    private val songRepository: UserSongRepository,
    private val openSubsonicLibrary: OpenSubsonicLibrary,
    private val youTubeLibrary: YouTubeLibrary,
    private val scope: CoroutineScope,
) : ViewModel() {

    private val _newestFirst = MutableStateFlow(true)
    private val _origins = MutableStateFlow(OriginChoice())
    private var queries = 0

    /** Whether the most recently liked song comes first. */
    val newestFirst: StateFlow<Boolean> = _newestFirst.asStateFlow()

    /** The origins shown and left out. */
    val origins: StateFlow<OriginChoice> = _origins.asStateFlow()

    /**
     * What the search bar holds: the page shows only the songs whose title, artists or album
     * contain it, every liked song while blank.
     */
    val search = SearchText()

    private val rowSearcher = ItemSearch<LikedRow>(
        ITEM_FUZZY_FIELDS.map { field -> { row: LikedRow -> field(row.item) } },
    ) { row, query -> row.item.matches(query) }

    private val songSearcher = ItemSearch<UserSongView>(SONG_VIEW_FUZZY_FIELDS) { _, _ -> true }

    /** The origins to offer a chip for, of liked songs, see [OriginChoice.choices]. */
    val choices: StateFlow<List<Origin>> =
        combine(songRepository.likedOrigins(), _origins) { stored, picked ->
            picked.choices(stored)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * The origins of the songs Unlike all takes the like from: the ones shown, of liked songs
     * only.
     */
    val affectedOrigins: StateFlow<Set<Origin>> =
        combine(songRepository.likedOrigins(), _origins) { stored, picked ->
            stored.filterTo(mutableSetOf(), picked::keeps)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /**
     * The liked songs of the origins shown that match the search, in the order picked, a page at a
     * time. A fuzzy search ranks them all, best match first, and shows them as one page.
     */
    val songs: Flow<PagingData<LikedRow>> =
        combine(_origins, _newestFirst, search.request, ::Triple)
            .flatMapLatest { (picked, newestFirst, request) ->
                val query = ++queries
                val direction =
                    if (newestFirst) SortDirection.DESCENDING else SortDirection.ASCENDING
                if (request.fuzzy)
                    return@flatMapLatest songRepository
                        .observeLiked(
                            SortOrder(UserSongSort.LIKED_AT, direction),
                            picked.shown,
                            picked.excluded,
                        )
                        .map { songs ->
                            val now = System.currentTimeMillis()
                            val rows = songs.mapNotNull { it.toRow(query, now) }
                            PagingData.from(rowSearcher.narrow(rows, request))
                        }
                        .flowOn(Dispatchers.Default)
                val text = request.query
                songRepository
                    .liked(
                        SortOrder(UserSongSort.LIKED_AT, direction),
                        picked.shown,
                        picked.excluded,
                        text,
                    )
                    .map { page ->
                        val now = System.currentTimeMillis()
                        page.flatMap { listOfNotNull(it.toRow(query, now)) }
                    }
            }.cachedIn(viewModelScope)

    fun toggleOrder() {
        _newestFirst.value = !_newestFirst.value
    }

    /** Moves [origin]'s chip to its next state, see [OriginChoice.next]. */
    fun toggleOrigin(origin: Origin) = _origins.update { it.next(origin) }

    /**
     * Takes back the like of every song shown, of every liked song while no origin is picked, one
     * after the other on the app's scope, so it lands even when the page closes right away. Once
     * every song is done, [onDone] gets what to say, see [unlikedMessage], with an Undo that likes
     * the songs done again, from the time they were liked.
     */
    fun unlikeAll(onDone: (Message) -> Unit) {
        val picked = _origins.value
        val request = search.currentRequest
        scope.launch {
            val songs = if (request.fuzzy)
                songSearcher.narrow(
                    songRepository.listLiked(picked.shown, picked.excluded, ""),
                    request
                )
            else
                songRepository.listLiked(picked.shown, picked.excluded, request.query)
            // Only a like goes, a dislike made meanwhile stays
            val failures = songs.map { song ->
                react(song, Res.string.error_remove_like) { likedAt ->
                    likedAt?.takeIf { it.toEpochMilliseconds() < 0 }
                }
            }
            val done = songs.filterIndexed { index, _ -> failures[index] == null }
            val undo = done.takeIf { it.isNotEmpty() }?.let { { likeAgain(it, onDone) } }
            unlikedMessage(failures, undo)?.let(onDone)
        }
    }

    /**
     * Puts back the likes of [songs] as they were, unless a reaction was made meanwhile.
     * [onFailed] gets the first failure.
     */
    private fun likeAgain(songs: List<UserSongView>, onFailed: (Message) -> Unit) {
        scope.launch {
            val failures = songs.mapNotNull { song ->
                react(song, Res.string.error_like_song) { it ?: song.likedAt }
            }
            failures.firstOrNull()?.let { onFailed(Message(it.get(), MessageDuration.LONG)) }
        }
    }

    private suspend fun react(
        song: UserSongView,
        asked: StringResource,
        change: (Instant?) -> Instant?,
    ): UiText? = reactToSong(
        songRepository, openSubsonicLibrary, youTubeLibrary,
        song.songId, song.origin, song.name, asked, change,
    )

    private fun UserSongView.toRow(query: Int, now: Long): LikedRow? = LikedRow(
        item = toMediaItem() ?: return null,
        time = relativeTime(likedAt?.toEpochMilliseconds() ?: now, now),
        query = query,
    )
}

/**
 * What to say once the likes of some songs were taken back, [failures] holding each song's
 * failure, `null` for the ones done, see [removedReactionMessage].
 */
suspend fun unlikedMessage(
    failures: List<UiText?>,
    undo: (() -> Unit)? = null,
): Message? = removedReactionMessage(
    failures,
    undo,
    Res.string.snackbar_removed_from_like,
    Res.string.snackbar_removed_from_like_count,
    Res.string.snackbar_removed_from_like_some_failed,
)
