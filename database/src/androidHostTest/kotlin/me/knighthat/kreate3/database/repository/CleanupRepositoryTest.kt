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

import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import com.eygraber.uri.Uri
import kotlinx.coroutines.runBlocking
import me.knighthat.kreate3.database.DatabaseTest
import me.knighthat.kreate3.database.entity.LyricsEntity
import me.knighthat.kreate3.database.entity.LyricsText
import me.knighthat.kreate3.database.entity.PlaybackHistoryEntity
import me.knighthat.kreate3.database.entity.SongPlaylistMapEntity
import me.knighthat.kreate3.database.entity.UserAlbumEntity
import me.knighthat.kreate3.database.entity.UserArtistEntity
import me.knighthat.kreate3.database.entity.UserPlaylistEntity
import me.knighthat.kreate3.database.entity.UserSongEntity
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.model.LyricsSync
import me.knighthat.kreate3.model.Origin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

internal class CleanupRepositoryTest : DatabaseTest() {

    private lateinit var repository: CleanupRepositoryImpl

    @Before
    fun setUp() = runBlocking {
        addUser()
        addUser(OTHER)
        repository = CleanupRepositoryImpl(database, database.cleanupDao())
    }

    private suspend fun ids(sql: String): List<String> =
        database.useReaderConnection { connection ->
            connection.usePrepared(sql) { statement ->
                buildList { while (statement.step()) add(statement.getText(0)) }
            }
        }

    private suspend fun keep(
        songId: String,
        user: String = USER,
        edit: (UserSongEntity) -> UserSongEntity = { it }
    ) =
        database.userSongDao()
            .upsert(edit(UserSongEntity(user, songId, createdAt = EPOCH, updatedAt = EPOCH)))

    private suspend fun playlist(
        user: String = USER,
        picture: Uri? = null,
        vararg songs: String
    ): Long {
        val id = database.userPlaylistDao().upsert(
            UserPlaylistEntity(
                userId = user,
                origin = Origin.LOCAL,
                name = "list",
                thumbnail = picture,
                createdAt = EPOCH,
                updatedAt = EPOCH,
            )
        )
        database.userPlaylistDao()
            .addSongs(songs.mapIndexed { i, song -> SongPlaylistMapEntity(song, id, i) })
        return id
    }

    @Test
    fun unusedLibrarySongsAndTheirSongsGo() = runBlocking {
        addSong("bare", Origin.YOUTUBE)
        addSong("liked", Origin.YOUTUBE)
        addSong("renamed", Origin.YOUTUBE)
        addSong("played", Origin.YOUTUBE)
        addSong("listed", Origin.YOUTUBE)
        addSong("device")
        keep("bare")
        keep("liked") { it.copy(likedAt = EPOCH) }
        keep("renamed") { it.copy(name = "mine") }
        keep("played")
        keep("listed")
        keep("device")
        database.playbackHistoryDao().insert(
            PlaybackHistoryEntity(
                songId = "played",
                userId = USER,
                timeSpent = 5.seconds,
                createdAt = EPOCH
            )
        )
        playlist(USER, null, "listed")

        val result = repository.cleanUp()

        assertEquals(1, result.librarySongs)
        assertEquals(1, result.songs)
        assertEquals(
            listOf("device", "liked", "listed", "played", "renamed"),
            ids("SELECT song_id FROM user_song ORDER BY song_id"),
        )
        assertEquals(
            listOf("device", "liked", "listed", "played", "renamed"),
            ids("SELECT id FROM song ORDER BY id"),
        )
    }

    @Test
    fun songsWithAStartOrAnEndStay() = runBlocking {
        addSong("start", Origin.YOUTUBE)
        addSong("end", Origin.YOUTUBE)
        keep("start") { it.copy(clipStartMs = 12_000) }
        keep("end") { it.copy(clipEndMs = 90_000) }

        repository.cleanUp()

        assertEquals(listOf("end", "start"), ids("SELECT song_id FROM user_song ORDER BY song_id"))
    }

    @Test
    fun aSongInAnotherUsersPlaylistLeavesOnlyTheLibraryRow() = runBlocking {
        addSong("shared", Origin.YOUTUBE)
        keep("shared")
        playlist(OTHER, null, "shared")

        repository.cleanUp()

        assertEquals(emptyList<String>(), ids("SELECT song_id FROM user_song"))
        assertEquals(listOf("shared"), ids("SELECT id FROM song"))
    }

    @Test
    fun songsWithImportedLyricsStay() = runBlocking {
        addSong("lyrics", Origin.YOUTUBE)
        addSong("fetched", Origin.YOUTUBE)
        listOf(
            "lyrics" to LyricsProvider.FILE,
            "fetched" to LyricsProvider.LRCLIB
        ).forEach { (song, source) ->
            database.lyricsDao().upsert(
                LyricsEntity(
                    song, source, LyricsText("la"), LyricsSync.NONE, null, EPOCH, EPOCH
                )
            )
        }

        repository.cleanUp()

        assertEquals(listOf("lyrics"), ids("SELECT id FROM song"))
    }

    @Test
    fun unchangedAlbumsAndArtistsGoWithWhatNoSongUses() = runBlocking {
        addAlbum("kept", Origin.YOUTUBE)
        addAlbum("bare", Origin.YOUTUBE)
        addAlbum("device")
        addArtist("followed", Origin.YOUTUBE)
        addArtist("bare", Origin.YOUTUBE)
        listOf("kept", "bare", "device").forEach {
            database.userAlbumDao().upsert(
                UserAlbumEntity(
                    USER,
                    it,
                    bookmarkedAt = if (it == "kept") EPOCH else null,
                    createdAt = EPOCH,
                    updatedAt = EPOCH,
                )
            )
        }
        listOf("followed", "bare").forEach {
            database.userArtistDao().upsert(
                UserArtistEntity(
                    USER,
                    it,
                    followSince = if (it == "followed") EPOCH else null,
                    createdAt = EPOCH,
                    updatedAt = EPOCH,
                )
            )
        }

        val result = repository.cleanUp()

        assertEquals(1, result.libraryAlbums)
        assertEquals(1, result.libraryArtists)
        assertEquals(listOf("device", "kept"), ids("SELECT album_id FROM user_album ORDER BY 1"))
        assertEquals(listOf("device", "kept"), ids("SELECT id FROM album ORDER BY 1"))
        assertEquals(listOf("followed"), ids("SELECT id FROM artist"))
    }

    @Test
    fun emptyPlaylistsGoWithTheirPictures() = runBlocking {
        addSong("song", Origin.YOUTUBE)
        keep("song") { it.copy(likedAt = EPOCH) }
        val picture = Uri.parse("file:///covers/playlist-1.jpg")
        val empty = playlist(OTHER, picture)
        playlist(USER, null, "song")

        val result = repository.cleanUp()

        assertEquals(
            listOf(CleanupRepository.RemovedPlaylist(OTHER, empty, picture)),
            result.playlists
        )
        assertEquals(1, ids("SELECT playlist_id FROM user_playlist").size)
    }

    @Test
    fun duplicatePlaysGoButTheFirst() = runBlocking {
        addSong("song")
        addSong("other")
        suspend fun play(song: String, seconds: Int, user: String = USER, at: Instant = EPOCH) =
            database.playbackHistoryDao().insert(
                PlaybackHistoryEntity(
                    songId = song,
                    userId = user,
                    timeSpent = seconds.seconds,
                    createdAt = at,
                )
            )
        val first = play("song", 60)
        play("song", 60, at = EPOCH + 30.milliseconds)
        play("song", 60, at = EPOCH + 2.seconds)
        play("song", 20, at = EPOCH + 30.seconds)
        val replay = play("song", 60, at = EPOCH + 63.seconds)
        val otherUser = play("song", 60, user = OTHER)
        val otherSong = play("other", 60)

        val result = repository.cleanUp()

        assertEquals(3, result.duplicatePlays)
        assertEquals(
            listOf(first, replay, otherUser, otherSong).map(Long::toString),
            ids("SELECT id FROM playback_history ORDER BY id"),
        )
    }

    @Test
    fun albumArtistsRepeatingTheTitleAreCleared() = runBlocking {
        listOf("repeats", "selfTitled", "other", "device").forEach {
            addAlbum(it, if (it == "device") Origin.LOCAL else Origin.YOUTUBE)
            database.userAlbumDao().upsert(
                UserAlbumEntity(
                    USER,
                    it,
                    bookmarkedAt = EPOCH,
                    createdAt = EPOCH,
                    updatedAt = EPOCH
                )
            )
        }
        database.useWriterConnection { connection ->
            listOf(
                """UPDATE album SET name = id, artists = '["' || id || '"]'""",
                """UPDATE album SET artists = '["someone"]' WHERE id = 'other'""",
            ).forEach { sql -> connection.usePrepared(sql) { it.step() } }
        }
        addSong("song", Origin.YOUTUBE)
        addArtist("selfTitled", Origin.YOUTUBE)
        database.useWriterConnection { connection ->
            listOf(
                "UPDATE song SET album_id = 'selfTitled' WHERE id = 'song'",
                "UPDATE artist SET name = 'selfTitled' WHERE id = 'selfTitled'",
                "INSERT INTO song_artist_map (song_id, artist_id) VALUES ('song', 'selfTitled')",
            ).forEach { sql -> connection.usePrepared(sql) { it.step() } }
        }
        keep("song") { it.copy(likedAt = EPOCH) }

        val result = repository.cleanUp()

        assertEquals(1, result.albumArtists)
        assertEquals(listOf("repeats"), ids("SELECT id FROM album WHERE artists IS NULL"))
    }

    @Test
    fun nothingToDeleteIsEmpty() = runBlocking {
        addSong("device")
        keep("device")

        assertTrue(repository.cleanUp().isEmpty)
    }

    private companion object {
        const val OTHER = "other"
    }
}
