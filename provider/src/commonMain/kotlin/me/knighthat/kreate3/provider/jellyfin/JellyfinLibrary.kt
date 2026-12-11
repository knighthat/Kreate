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

package me.knighthat.kreate3.provider.jellyfin

import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import me.knighthat.kreate3.constant.SyncMode
import me.knighthat.kreate3.database.repository.RemoteCatalogRepository
import me.knighthat.kreate3.database.repository.UserAlbumRepository
import me.knighthat.kreate3.database.repository.UserArtistRepository
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.ConcurrentMap
import me.knighthat.kreate3.provider.ReactionSender
import me.knighthat.kreate3.provider.isLike
import me.knighthat.kreate3.provider.opensubsonic.ServerException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * Keeps the songs marked as favorites on the Jellyfin server liked in the active user's library,
 * and the likes given in the app marked as favorites on the server. Favorites are the only part of
 * the server's library that is added to the database, its albums, artists and playlists are
 * fetched each time they show. The albums and artists already stored take their bookmark and
 * follow from the server's favorites, see [UserAlbumRepository.syncBookmarks] and
 * [UserArtistRepository.syncFollows]. Turning the server or the syncing off only stops the
 * syncing, the likes, bookmarks and follows stay as they are.
 *
 * @param syncsAlbums whether the bookmarks of stored albums are synced, [Preferences.JELLYFIN_SYNC_ALBUMS] isn't off
 * @param syncsArtists whether the follows of stored artists are synced, [Preferences.JELLYFIN_SYNC_ARTISTS] isn't off
 * @param syncs whether the favorite songs are synced, [Preferences.JELLYFIN_SYNC_SONGS]
 */
class JellyfinLibrary(
    private val provider: JellyfinProvider,
    private val repository: RemoteCatalogRepository,
    userSongs: UserSongRepository,
    private val userAlbums: UserAlbumRepository,
    private val userArtists: UserArtistRepository,
    private val scope: CoroutineScope,
    private val clock: Clock = Clock.System,
    private val syncsAlbums: () -> Boolean = {
        Preferences.JELLYFIN_SYNC_ALBUMS.value != SyncMode.OFF
    },
    private val syncsArtists: () -> Boolean = {
        Preferences.JELLYFIN_SYNC_ARTISTS.value != SyncMode.OFF
    },
    private val syncs: () -> Boolean = { Preferences.JELLYFIN_SYNC_SONGS.value },
) {

    /** When the favorites of each server address were last brought up to date, or are being now. */
    private val refreshed = ConcurrentMap<String, Instant>()

    private val sender = ReactionSender(userSongs)

    /**
     * Brings the liked songs up to date unless it was done recently or their syncing is off. A
     * failure leaves what is stored as it was, and lets the next call try again.
     *
     * @return the work, to wait for it
     */
    fun refresh(): Job =
        scope.launch {
            if (!syncs() && !syncsAlbums() && !syncsArtists()) return@launch
            val server = provider.serverUrl ?: return@launch
            val now = clock.now()

            // Claims the server, so a second call while this one runs does nothing
            val last = refreshed[server]
            if (last != null && now - last < MIN_INTERVAL) return@launch
            if (last == null && refreshed.putIfAbsent(server, now) != null) return@launch
            if (last != null && !refreshed.replace(server, last, now)) return@launch

            try {
                val stored = !syncs() || sync(server)
                syncAlbums(server)
                syncArtists(server)
                if (!stored) refreshed.remove(server)
            } catch (e: CancellationException) {
                refreshed.remove(server)
                throw e
            } catch (e: Exception) {
                refreshed.remove(server)
                Logger.w(e, TAG) { "Couldn't bring the liked songs of the server up to date" }
            }
        }

    /** Brings the liked songs up to date now, like right after turning their syncing on. */
    fun refreshNow(): Job {
        refreshed.clear()
        return refresh()
    }

    /**
     * Changes the user's reaction to [songId], a song of the server, to what [likedAt] makes of
     * the one stored, see `UserSong.likedAt`. While the syncing is on, a song that becomes liked
     * is marked as a favorite on the server and one that stops being liked loses the mark. The API
     * has no dislike, so a dislike stays on the device: a favorite that gets one only loses its
     * mark.
     *
     * When the server can't be told, the reaction is taken back to what it was, unless another
     * one replaced it meanwhile.
     *
     * @throws ServerException when the server can't be used or refuses the mark, the reaction is
     * taken back then
     */
    suspend fun react(songId: String, likedAt: (Instant?) -> Instant?) =
        sender.react(songId, likedAt) { before, after ->
            val liked = after.isLike
            if (before.isLike != liked && syncs()) {
                Logger.d(tag = TAG) { "Telling the server the favorite mark of $songId is $liked" }
                try {
                    provider.setFavorite(songId, liked)
                } catch (e: JellyfinException) {
                    throw ServerException(provider.checkOf(e))
                }
            }
        }

    /**
     * @return whether the songs were stored, `false` when the server is off, or its address
     * changed, the syncing was turned off or a reaction was saved or sent meanwhile
     */
    private suspend fun sync(server: String): Boolean {
        val since = sender.mark()
        Logger.i(tag = TAG) { "Syncing the favorite songs" }
        val songs = provider.favoriteSongs()
        if (songs == null) {
            Logger.i(tag = TAG) { "No favorite songs to sync, the server is off" }
            return false
        }

        return sender.store(since) {
            if (provider.serverUrl != server || !syncs()) {
                Logger.i(tag = TAG) { "The sync was dropped, the server or the setting changed" }
                return@store false
            }
            Logger.i(tag = TAG) { "Storing ${songs.size} favorite songs" }
            repository.syncLikedSongs(Origin.JELLYFIN, songs)
            true
        }
    }

    /**
     * Brings the bookmarks of the albums stored up to date when their syncing is on. A failure
     * leaves them as they were.
     */
    private suspend fun syncAlbums(server: String) {
        if (!syncsAlbums()) return
        try {
            val favorites = provider.libraryAlbums(favoritesOnly = true) ?: return
            if (provider.serverUrl != server || !syncsAlbums()) return
            Logger.i(tag = TAG) { "Syncing the bookmarks of ${favorites.size} albums" }
            userAlbums.syncBookmarks(Origin.JELLYFIN, favorites.map { it.item.id }.toSet())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't bring the bookmarked albums up to date" }
        }
    }

    /**
     * Brings the follows of the artists stored up to date when their syncing is on. A failure
     * leaves them as they were.
     */
    private suspend fun syncArtists(server: String) {
        if (!syncsArtists()) return
        try {
            val favorites = provider.libraryArtists(favoritesOnly = true) ?: return
            if (provider.serverUrl != server || !syncsArtists()) return
            Logger.i(tag = TAG) { "Syncing the follows of ${favorites.size} artists" }
            userArtists.syncFollows(Origin.JELLYFIN, favorites.map { it.item.id }.toSet())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't bring the followed artists up to date" }
        }
    }

    private companion object {

        const val TAG = "JellyfinLibrary"

        val MIN_INTERVAL = 5.minutes
    }
}
