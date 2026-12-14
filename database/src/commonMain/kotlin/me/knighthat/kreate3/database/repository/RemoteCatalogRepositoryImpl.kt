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

package me.knighthat.kreate3.database.repository

import kotlinx.coroutines.withTimeoutOrNull
import me.knighthat.kreate3.database.ActiveUser
import me.knighthat.kreate3.database.AppDatabase
import me.knighthat.kreate3.database.dao.AlbumDao
import me.knighthat.kreate3.database.dao.ArtistDao
import me.knighthat.kreate3.database.dao.SongDao
import me.knighthat.kreate3.database.dao.UserSongDao
import me.knighthat.kreate3.database.entity.SongArtistMapEntity
import me.knighthat.kreate3.database.entity.UserSongEntity
import me.knighthat.kreate3.database.inTransaction
import me.knighthat.kreate3.database.model.Artist
import me.knighthat.kreate3.model.Origin
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Room backed implementation of [RemoteCatalogRepository].
 */
internal class RemoteCatalogRepositoryImpl(
    private val database: AppDatabase,
    private val albumDao: AlbumDao,
    private val artistDao: ArtistDao,
    private val songDao: SongDao,
    private val userSongDao: UserSongDao,
    activeUser: ActiveUser,
    private val clock: Clock,
) : RemoteCatalogRepository {

    private val scope = UserScope(activeUser)

    override suspend fun syncLikedSongs(
        origin: Origin,
        songs: List<RemoteSong>,
        complete: Boolean
    ) {
        requireOrigin(origin, songs.origins())
        val userId = awaitUser()

        database.inTransaction {
            val now = clock.now()
            val library = userSongDao.withOrigin(userId, origin).associateBy { it.songId }
            // Songs the library doesn't have are never added, only the stored ones follow the server
            val incoming = songs.distinctBy { it.song.id }.filter { it.song.id in library }
            storeSongs(origin, now, incoming, library)

            if (!complete) return@inTransaction
            // Only the like goes, the song stays in the user's library
            val kept = songs.map { it.song.id }.toSet()
            userSongDao.upsertAll(
                library.values.filter { it.songId !in kept && it.likedAt.isLike }
                    .map { it.copy(likedAt = null, updatedAt = now) }
            )
        }
    }

    override suspend fun savePlayedSong(song: RemoteSong) {
        val origin = song.song.origin
        require(origin != Origin.LOCAL) { "${song.song.id} is a song of the device" }
        requireOrigin(origin, listOf(song).origins())
        val userId = awaitUser()

        database.inTransaction {
            val now = clock.now()
            storeCatalog(origin, now, listOf(song))
            // Only adds it, a song already in the library keeps its like and overrides
            userSongDao.insertAll(
                listOf(UserSongEntity(userId, song.song.id, createdAt = now, updatedAt = now))
            )
        }
    }

    override suspend fun saveQueuedSong(song: RemoteSong) {
        val origin = song.song.origin
        require(origin != Origin.LOCAL) { "${song.song.id} is a song of the device" }
        requireOrigin(origin, listOf(song).origins())

        database.inTransaction { storeCatalog(origin, clock.now(), listOf(song)) }
    }

    override suspend fun addToLibrary(songId: String): Boolean {
        val userId = awaitUser()
        return database.inTransaction {
            if (songDao.get(songId) == null) return@inTransaction false

            val now = clock.now()
            userSongDao.insertAll(
                listOf(
                    UserSongEntity(
                        userId,
                        songId,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            )
            true
        }
    }

    override suspend fun replaceSong(oldId: String, song: RemoteSong): SongReplacement {
        val origin = song.song.origin
        require(origin != Origin.LOCAL) { "${song.song.id} is a song of the device" }
        requireOrigin(origin, listOf(song).origins())
        val newId = song.song.id
        require(newId != oldId) { "$oldId can't replace itself" }

        return database.inTransaction {
            val old = songDao.get(oldId) ?: return@inTransaction SongReplacement.NOT_STORED
            require(old.origin == origin) { "$oldId is a song of ${old.origin}" }
            if (songDao.isDownloaded(oldId)) return@inTransaction SongReplacement.DOWNLOADED

            val now = clock.now()
            storeCatalog(origin, now, listOf(song))

            val kept = songDao.libraryRows(newId).associateBy { it.userId }
            userSongDao.upsertAll(songDao.libraryRows(oldId).map { moved ->
                val own = kept[moved.userId]
                if (own == null) {
                    // The old album's order means nothing on the new song's album
                    moved.copy(
                        songId = newId,
                        albumPosition = null,
                        downloadedAt = null,
                        updatedAt = now,
                    )
                } else {
                    own.copy(
                        name = own.name ?: moved.name,
                        artists = own.artists ?: moved.artists,
                        thumbnail = own.thumbnail ?: moved.thumbnail,
                        likedAt = own.likedAt ?: moved.likedAt,
                        musicBrainzId = own.musicBrainzId ?: moved.musicBrainzId,
                        // The two are one choice, never one from each song
                        clipStartMs = if (own.isClipped) own.clipStartMs else moved.clipStartMs,
                        clipEndMs = if (own.isClipped) own.clipEndMs else moved.clipEndMs,
                        createdAt = minOf(own.createdAt, moved.createdAt),
                        updatedAt = now,
                    )
                }
            })
            songDao.movePlaylistPlaces(oldId, newId)
            songDao.movePlays(oldId, newId)
            songDao.moveQueued(oldId, newId)
            songDao.moveLyrics(oldId, newId)
            // What is left of it goes with it: formats, artist links, the rows not moved
            songDao.delete(oldId)
            SongReplacement.MOVED
        }
    }

    /**
     * Upserts [incoming], songs [library] holds, with what they point at and likes each in the
     * user's library, see [syncLikedSongs].
     */
    private suspend fun storeSongs(
        origin: Origin,
        now: Instant,
        incoming: List<RemoteSong>,
        library: Map<String, UserSongEntity>,
    ) {
        storeCatalog(origin, now, incoming)

        userSongDao.upsertAll(incoming.mapIndexedNotNull { index, remote ->
            val old = library.getValue(remote.song.id)
            val likedAt = remote.starredAt
                ?: old.likedAt?.takeIf { it.isLike }
                ?: (now - index.milliseconds)

            if (likedAt == old.likedAt) null else old.copy(likedAt = likedAt, updatedAt = now)
        })
    }

    /**
     * Upserts [incoming] in the shared catalog with what they point at, see [syncLikedSongs].
     * The user's library isn't touched.
     */
    private suspend fun storeCatalog(origin: Origin, now: Instant, incoming: List<RemoteSong>) {
        // What the songs point at must exist, rows already stored keep their full values
        albumDao.insertAll(incoming.mapNotNull { it.album }.distinctBy { it.id }
            .map { it.toEntity(now, now) })
        artistDao.insertAll(incoming.flatMap { it.artists }.distinctBy { it.id }
            .map { it.toEntity(now, now) })

        val stored = songDao.withOrigin(origin).associateBy { it.id }
        songDao.upsertAll(incoming.mapNotNull { (song) ->
            val old = stored[song.id]
            // The server has the song, so it is available again
            val new = song.toEntity(old?.createdAt ?: now, now).copy(unavailableSince = null)
            new.takeUnless { old != null && it.copy(updatedAt = old.updatedAt) == old }
        })

        // Each song is credited to exactly the artists the server names
        val ids = incoming.map { it.song.id }.toSet()
        val wanted = incoming.flatMap { remote ->
            remote.artists.map { SongArtistMapEntity(remote.song.id, it.id) }
        }.toSet()
        val linked = songDao.linksOfOrigin(origin).filter { it.songId in ids }.toSet()
        (linked - wanted).takeIf { it.isNotEmpty() }?.let { songDao.unlinkAll(it.toList()) }
        (wanted - linked).takeIf { it.isNotEmpty() }?.let { songDao.linkAll(it.toList()) }
    }

    /**
     * Wait outside the transaction. Right after start-up the active user may not be known yet,
     * failing here makes the caller try again instead of storing items without an owner.
     */
    private suspend fun awaitUser(): String =
        withTimeoutOrNull(ACTIVE_USER_TIMEOUT) { scope.awaitId() }
            ?: throw IllegalStateException("No active user to add the server's library to")

    /** The origin of each song and of everything it points at. */
    private fun List<RemoteSong>.origins(): List<Origin> =
        flatMap { listOfNotNull(it.song.origin, it.album?.origin) + it.artists.map(Artist::origin) }

    /** Whether a reaction column holds a like, not a dislike or nothing. */
    private val UserSongEntity.isClipped: Boolean
        get() = clipStartMs != null || clipEndMs != null

    private val Instant?.isLike: Boolean
        get() = this != null && toEpochMilliseconds() >= 0

    private fun requireOrigin(origin: Origin, origins: List<Origin>) =
        require(origins.all { it == origin }) { "Every item must be from $origin" }

    private companion object {

        val ACTIVE_USER_TIMEOUT = 10.seconds
    }
}
