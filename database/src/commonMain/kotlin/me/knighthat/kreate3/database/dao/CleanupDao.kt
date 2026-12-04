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

package me.knighthat.kreate3.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query
import com.eygraber.uri.Uri

/** A playlist [CleanupDao.deleteEmptyPlaylists] is about to delete, with its picture. */
internal data class EmptyPlaylistRow(
    @ColumnInfo(name = "playlist_id")
    val playlistId: Long,
    @ColumnInfo(name = "user_id")
    val userId: String,
    val thumbnail: Uri?,
)

/**
 * Deletes what no user keeps, for every user at once. Device songs, albums and artists are left
 * to the library scan, which puts their library rows back each time it runs.
 */
@Dao
internal interface CleanupDao {

    /**
     * Library rows of songs the user changed nothing of, never played and has in none of their
     * playlists (their lists read the library).
     */
    @Query(
        """
        DELETE FROM user_song
        WHERE name IS NULL
          AND artists IS NULL
          AND thumbnail IS NULL
          AND liked_at IS NULL
          AND album_position IS NULL
          AND downloaded_at IS NULL
          AND music_brainz_id IS NULL
          AND clip_start_ms IS NULL
          AND clip_end_ms IS NULL
          AND song_id NOT IN (SELECT id FROM song WHERE origin = 'LOCAL')
          AND NOT EXISTS (
              SELECT 1 FROM playback_history h
              WHERE h.user_id = user_song.user_id
                AND h.song_id = user_song.song_id
          )
          AND NOT EXISTS (
              SELECT 1 FROM song_playlist_map m
              JOIN user_playlist p ON p.playlist_id = m.playlist_id
              WHERE p.user_id = user_song.user_id
                AND m.song_id = user_song.song_id
          )
        """
    )
    suspend fun deleteUnusedUserSongs(): Int

    /** Library rows of albums the user changed nothing of and didn't bookmark. */
    @Query(
        """
        DELETE FROM user_album
        WHERE name IS NULL
          AND thumbnail IS NULL
          AND artists IS NULL
          AND bookmarked_at IS NULL
          AND album_id NOT IN (SELECT id FROM album WHERE origin = 'LOCAL')
        """
    )
    suspend fun deleteUnusedUserAlbums(): Int

    /** Library rows of artists the user changed nothing of and didn't follow. */
    @Query(
        """
        DELETE FROM user_artist
        WHERE name IS NULL
          AND thumbnail IS NULL
          AND follow_since IS NULL
          AND artist_id NOT IN (SELECT id FROM artist WHERE origin = 'LOCAL')
        """
    )
    suspend fun deleteUnusedUserArtists(): Int

    /**
     * Plays of a user, song and time that is recorded more than once, but for the one listened
     * the longest (the first of them on a tie).
     */
    @Query(
        """
        DELETE FROM playback_history
        WHERE EXISTS (
            SELECT 1 FROM playback_history o
            WHERE o.user_id = playback_history.user_id
              AND o.song_id = playback_history.song_id
              AND o.created_at = playback_history.created_at
              AND (o.time_spent > playback_history.time_spent
                  OR (o.time_spent = playback_history.time_spent AND o.id < playback_history.id))
        )
        """
    )
    suspend fun deleteDuplicatePlays(): Int

    /**
     * Clears the artists of albums that only repeat the title, unless a song on the album is by
     * an artist of that name, like on a self-titled album. Artists a user typed (`user_album`)
     * and device albums are left alone.
     */
    @Query(
        """
        UPDATE album SET artists = NULL
        WHERE origin != 'LOCAL'
          AND json_array_length(artists) = 1
          AND json_extract(artists, '$[0]') = name
          AND NOT EXISTS (
              SELECT 1 FROM song s
              JOIN song_artist_map m ON m.song_id = s.id
              JOIN artist ar ON ar.id = m.artist_id
              WHERE s.album_id = album.id
                AND ar.name = album.name
          )
        """
    )
    suspend fun clearTitleAsAlbumArtists(): Int

    @Query(
        """
        SELECT playlist_id, user_id, thumbnail FROM user_playlist
        WHERE NOT EXISTS (
            SELECT 1 FROM song_playlist_map m
            WHERE m.playlist_id = user_playlist.playlist_id
        )
        """
    )
    suspend fun emptyPlaylists(): List<EmptyPlaylistRow>

    @Query(
        """
        DELETE FROM user_playlist
        WHERE NOT EXISTS (
            SELECT 1 FROM song_playlist_map m
            WHERE m.playlist_id = user_playlist.playlist_id
        )
        """
    )
    suspend fun deleteEmptyPlaylists(): Int

    /**
     * Songs no user has in their library, a playlist, their saved queue or their plays, and
     * whose lyrics weren't imported from a file. Their formats and other lyrics go with them.
     */
    @Query(
        """
        DELETE FROM song
        WHERE origin != 'LOCAL'
          AND NOT EXISTS (SELECT 1 FROM user_song us WHERE us.song_id = song.id)
          AND NOT EXISTS (SELECT 1 FROM song_playlist_map m WHERE m.song_id = song.id)
          AND NOT EXISTS (SELECT 1 FROM persistent_queue q WHERE q.song_id = song.id)
          AND NOT EXISTS (SELECT 1 FROM playback_history h WHERE h.song_id = song.id)
          AND NOT EXISTS (SELECT 1 FROM lyrics l WHERE l.song_id = song.id AND l.source = 'FILE')
        """
    )
    suspend fun deleteUnusedSongs(): Int

    /** Albums no song is on and no user has in their library. */
    @Query(
        """
        DELETE FROM album
        WHERE NOT EXISTS (SELECT 1 FROM song s WHERE s.album_id = album.id)
          AND NOT EXISTS (SELECT 1 FROM user_album ua WHERE ua.album_id = album.id)
        """
    )
    suspend fun deleteUnusedAlbums(): Int

    /** Artists no song credits and no user has in their library. */
    @Query(
        """
        DELETE FROM artist
        WHERE NOT EXISTS (SELECT 1 FROM song_artist_map m WHERE m.artist_id = artist.id)
          AND NOT EXISTS (SELECT 1 FROM user_artist ua WHERE ua.artist_id = artist.id)
        """
    )
    suspend fun deleteUnusedArtists(): Int
}
