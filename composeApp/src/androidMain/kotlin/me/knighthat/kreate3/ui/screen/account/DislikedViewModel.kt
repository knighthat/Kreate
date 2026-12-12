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

import android.text.format.DateUtils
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
import me.knighthat.kreate3.composeapp.resources.error_dislike_song
import me.knighthat.kreate3.composeapp.resources.error_remove_dislike
import me.knighthat.kreate3.composeapp.resources.snackbar_removed_from_dislike
import me.knighthat.kreate3.composeapp.resources.snackbar_removed_from_dislike_count
import me.knighthat.kreate3.composeapp.resources.snackbar_removed_from_dislike_some_failed
import me.knighthat.kreate3.composeapp.resources.song
import me.knighthat.kreate3.database.model.DislikedSong
import me.knighthat.kreate3.database.model.UserSongView
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.notification.Message
import me.knighthat.kreate3.notification.MessageDuration
import me.knighthat.kreate3.notification.undoMessage
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.provider.jellyfin.JellyfinLibrary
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
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import kotlin.time.Instant

/**
 * A disliked song: its [item], and [time] saying how long ago it was disliked.
 *
 * @property query the query the row came from, a new one for every order or filter: the same
 * song in another query is another row, the list doesn't follow it there
 */
@Immutable
class DislikedRow(val item: MediaItem, val time: String, val query: Int)

/**
 * The songs the active user disliked, which every other list hides, most recently disliked
 * first. Nothing is kept: the page opens on every origin, newest first.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DislikedViewModel(
    private val songRepository: UserSongRepository,
    private val openSubsonicLibrary: OpenSubsonicLibrary,
    private val jellyfinLibrary: JellyfinLibrary,
    private val youTubeLibrary: YouTubeLibrary,
    private val playback: PlaybackController,
    private val scope: CoroutineScope,
) : ViewModel() {

    private val _origins = MutableStateFlow(OriginChoice())
    private var queries = 0

    /**
     * What the songs are sorted by, the time of the dislike at first, and which way. The play time
     * fields are not offered, the page doesn't read them.
     */
    val order = SongListOrder()

    /** The origins shown and left out. */
    val origins: StateFlow<OriginChoice> = _origins.asStateFlow()

    /**
     * What the search bar holds: the page shows only the songs whose title, artists or album
     * contain it, every disliked song while blank.
     */
    val search = SearchText()

    private val rowSearcher = ItemSearch<DislikedRow>(
        ITEM_FUZZY_FIELDS.map { field -> { row: DislikedRow -> field(row.item) } },
    ) { row, query -> row.item.matches(query) }

    private val songSearcher = ItemSearch<UserSongView>(SONG_VIEW_FUZZY_FIELDS) { _, _ -> true }

    /** The origins to offer a chip for, of disliked songs, see [OriginChoice.choices]. */
    val choices: StateFlow<List<Origin>> =
        combine(songRepository.dislikedOrigins(), _origins) { stored, picked ->
            picked.choices(stored)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * The disliked songs of the origins shown that match the search, in the order picked, a page
     * at a time. A fuzzy search ranks them all, best match first, and shows them as one page.
     */
    val songs: Flow<PagingData<DislikedRow>> =
        combine(_origins, order.both, search.request, ::Triple)
            .flatMapLatest { (picked, order, request) ->
                val query = ++queries
                val (sort, reversed) = order
                if (request.fuzzy)
                    return@flatMapLatest songRepository
                        .observeDisliked(picked.shown, sort, reversed, picked.excluded)
                        .map { songs ->
                            val now = System.currentTimeMillis()
                            val rows = songs.mapNotNull { it.toRow(query, now) }
                            PagingData.from(rowSearcher.narrow(rows, request))
                        }
                        .flowOn(Dispatchers.Default)
                val text = request.query
                songRepository.disliked(
                    picked.shown,
                    sort,
                    reversed,
                    picked.excluded,
                    text,
                ).map { page ->
                    val now = System.currentTimeMillis()
                    page.flatMap { listOfNotNull(it.toRow(query, now)) }
                }
            }.cachedIn(viewModelScope)

    /** Moves [origin]'s chip to its next state, see [OriginChoice.next]. */
    fun toggleOrigin(origin: Origin) = _origins.update { it.next(origin) }

    /**
     * Takes back the dislike of every song shown, of every disliked song while no origin is picked,
     * one after the other on the app's scope, so it lands even when the page closes right away.
     * Once every song is done, [onDone] gets what to say, see [undislikedMessage], with an Undo
     * that dislikes the songs done again, from the time they were disliked.
     */
    fun undislikeAll(onDone: (Message) -> Unit) {
        val picked = _origins.value
        val request = search.currentRequest
        scope.launch {
            val songs = if (request.fuzzy)
                songSearcher.narrow(
                    songRepository.listDisliked(picked.shown, picked.excluded, ""),
                    request
                )
            else
                songRepository.listDisliked(picked.shown, picked.excluded, request.query)
            // Only a dislike goes, a like made meanwhile stays
            val failures = songs.map { song ->
                react(
                    song.songId,
                    song.origin,
                    song.name,
                    Res.string.error_remove_dislike
                ) { likedAt ->
                    likedAt?.takeUnless { it.toEpochMilliseconds() < 0 }
                }
            }
            val done = songs.filterIndexed { index, _ -> failures[index] == null }
            val undo = done.takeIf { it.isNotEmpty() }?.let { { dislikeAgain(it, onDone) } }
            undislikedMessage(failures, undo)?.let(onDone)
        }
    }

    /**
     * Puts back the dislikes of [songs] as they were, taking them out of the queue again, unless
     * a reaction was made meanwhile. [onFailed] gets the first failure.
     */
    private fun dislikeAgain(songs: List<UserSongView>, onFailed: (Message) -> Unit) {
        scope.launch {
            val failures = songs.mapNotNull { song ->
                playback.remove(playback.queue.value.filter { it.mediaId == song.songId })
                react(song.songId, song.origin, song.name, Res.string.error_dislike_song) {
                    it ?: song.likedAt
                }
            }
            failures.firstOrNull()?.let { onFailed(Message(it.get(), MessageDuration.LONG)) }
        }
    }

    private suspend fun react(
        songId: String,
        origin: Origin,
        name: String?,
        asked: StringResource,
        change: (Instant?) -> Instant?,
    ): UiText? = reactToSong(
        songRepository, openSubsonicLibrary, jellyfinLibrary, youTubeLibrary,
        songId, origin, name, asked, change,
    )

    /** How long ago the song was disliked, as of [now], a date once it's over a week ago. */
    private fun DislikedSong.toRow(query: Int, now: Long): DislikedRow? =
        DislikedRow(
            item = song.toMediaItem() ?: return null,
            time = relativeTime(dislikedAt.toEpochMilliseconds(), now),
            query = query,
        )
}

/** How long ago [millis] was, as of [now], a date once it's over a week ago. */
fun relativeTime(millis: Long, now: Long): String =
    DateUtils.getRelativeTimeSpanString(
        millis,
        now,
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_ALL,
    ).toString()

/**
 * What to say once the dislikes of some songs were taken back, [failures] holding each song's
 * failure, `null` for the ones done. One song: done, or why it failed. Several: how many were
 * done, and how many failed when some did. `null` when there was no song. With [undo], a message
 * saying some were done has an Undo button running it.
 */
suspend fun undislikedMessage(
    failures: List<UiText?>,
    undo: (() -> Unit)? = null,
): Message? = removedReactionMessage(
    failures,
    undo,
    Res.string.snackbar_removed_from_dislike,
    Res.string.snackbar_removed_from_dislike_count,
    Res.string.snackbar_removed_from_dislike_some_failed,
)

/**
 * [undislikedMessage] for any reaction: [done] is the text for one song done, [counted] takes
 * "3 songs" for several, [someFailed] also takes how many failed.
 */
suspend fun removedReactionMessage(
    failures: List<UiText?>,
    undo: (() -> Unit)?,
    done: StringResource,
    counted: StringResource,
    someFailed: StringResource,
): Message? {
    val failed = failures.count { it != null }
    val succeeded = failures.size - failed
    val text = when {
        failures.isEmpty() -> return null
        failures.size == 1 -> failures.single()
            ?.let { return Message(it.get(), MessageDuration.LONG) }
            ?: getString(done)

        failed == 0 -> getString(counted, getPluralString(Res.plurals.song, succeeded, succeeded))

        else -> getString(
            someFailed,
            getPluralString(Res.plurals.song, succeeded, succeeded),
            failed,
        )
    }
    return when {
        undo != null -> undoMessage(text, undo)
        failed > 0 -> Message(text, MessageDuration.LONG)
        else -> Message(text)
    }
}
