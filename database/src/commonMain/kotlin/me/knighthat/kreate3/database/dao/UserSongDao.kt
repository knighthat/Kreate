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

import androidx.paging.PagingSource
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.RoomRawQuery
import androidx.room.Upsert
import com.eygraber.uri.Uri
import kotlinx.coroutines.flow.Flow
import me.knighthat.kreate3.database.entity.PlaybackHistoryEntity
import me.knighthat.kreate3.database.entity.SongPlaylistMapEntity
import me.knighthat.kreate3.database.entity.UserSongEntity
import me.knighthat.kreate3.database.view.UserSongViewEntity
import me.knighthat.kreate3.model.Origin
import kotlin.time.Instant

@Dao
internal interface UserSongDao {

    /**
     * One page at a time of the songs in [query], which must select from `user_song_view`.
     */
    @RawQuery(observedEntities = [UserSongViewEntity::class])
    fun paged(query: RoomRawQuery): PagingSource<Int, UserSongViewEntity>

    @Query("SELECT DISTINCT origin FROM user_song_view WHERE user_id = :userId")
    fun origins(userId: String): Flow<List<Origin>>

    /** The origins of the songs the user disliked, a negative `liked_at`. */
    @Query("SELECT DISTINCT origin FROM user_song_view WHERE user_id = :userId AND liked_at < 0")
    fun dislikedOrigins(userId: String): Flow<List<Origin>>

    /** The origins of the songs the user liked, a `liked_at` of 0 or more. */
    @Query("SELECT DISTINCT origin FROM user_song_view WHERE user_id = :userId AND liked_at >= 0")
    fun likedOrigins(userId: String): Flow<List<Origin>>

    /**
     * Every song in [query] at once, which must select from `user_song_view`.
     */
    @RawQuery
    suspend fun list(query: RoomRawQuery): List<UserSongViewEntity>

    /** [list], again each time the database changes. */
    @RawQuery(observedEntities = [UserSongViewEntity::class])
    fun observeList(query: RoomRawQuery): Flow<List<UserSongViewEntity>>

    /** [observeList] for a playlist's songs, which come and go in `song_playlist_map` too. */
    @RawQuery(observedEntities = [UserSongViewEntity::class, SongPlaylistMapEntity::class])
    fun observeListOfPlaylist(query: RoomRawQuery): Flow<List<UserSongViewEntity>>

    /** [observeListOfPlaylist] for an order that reads the play history, which grows as songs play. */
    @RawQuery(
        observedEntities = [
            UserSongViewEntity::class,
            SongPlaylistMapEntity::class,
            PlaybackHistoryEntity::class,
        ]
    )
    fun observeListOfPlaylistByHistory(query: RoomRawQuery): Flow<List<UserSongViewEntity>>

    /** [observeList] for an order that reads the play history, which grows as songs play. */
    @RawQuery(observedEntities = [UserSongViewEntity::class, PlaybackHistoryEntity::class])
    fun observeListByHistory(query: RoomRawQuery): Flow<List<UserSongViewEntity>>

    /** The origins of the playlist's songs in the user's library. */
    @Query(
        """
        SELECT DISTINCT origin FROM user_song_view
        WHERE user_id = :userId
        AND song_id IN (SELECT song_id FROM song_playlist_map WHERE playlist_id = :playlistId)
        """
    )
    fun playlistOrigins(userId: String, playlistId: Long): Flow<List<Origin>>

    @Query("SELECT * FROM user_song_view WHERE user_id = :userId AND song_id = :songId")
    fun find(userId: String, songId: String): Flow<UserSongViewEntity?>

    @Query("SELECT * FROM user_song WHERE user_id = :userId AND song_id = :songId")
    suspend fun get(userId: String, songId: String): UserSongEntity?

    @Query("SELECT music_brainz_id FROM user_song WHERE user_id = :userId AND song_id = :songId")
    suspend fun musicBrainzId(userId: String, songId: String): String?

    /** @return the rows changed, none when the song isn't in the user's library */
    @Query(
        """
        UPDATE user_song SET music_brainz_id = :musicBrainzId, updated_at = :now
        WHERE user_id = :userId AND song_id = :songId
        """
    )
    suspend fun setMusicBrainzId(
        userId: String,
        songId: String,
        musicBrainzId: String,
        now: Instant,
    ): Int

    /** Ids of the songs the user disliked, a negative `liked_at`. */
    @Query("SELECT song_id FROM user_song WHERE user_id = :userId AND liked_at < 0")
    fun dislikedIds(userId: String): Flow<List<String>>

    /** [dislikedIds] right now. */
    @Query("SELECT song_id FROM user_song WHERE user_id = :userId AND liked_at < 0")
    suspend fun listDislikedIds(userId: String): List<String>

    /**
     * One page at a time of the disliked songs in [query], which must select from
     * `user_song_view` with `-liked_at AS disliked_at`.
     */
    @RawQuery(observedEntities = [UserSongViewEntity::class])
    fun pagedDisliked(query: RoomRawQuery): PagingSource<Int, DislikedSongRow>

    /** [pagedDisliked], every song at once and again each time the database changes. */
    @RawQuery(observedEntities = [UserSongViewEntity::class])
    fun observeDisliked(query: RoomRawQuery): Flow<List<DislikedSongRow>>

    /** The user's songs that don't play from start to end, see [UserSongEntity.clipStartMs]. */
    @Query(
        """
        SELECT song_id, clip_start_ms, clip_end_ms FROM user_song
        WHERE user_id = :userId AND (clip_start_ms IS NOT NULL OR clip_end_ms IS NOT NULL)
        """
    )
    fun clips(userId: String): Flow<List<SongClipRow>>

    @Upsert
    suspend fun upsert(song: UserSongEntity)

    /**
     * Adds the songs the user doesn't have yet. Songs already there keep their overrides.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(songs: List<UserSongEntity>)

    /**
     * The user's rows about songs from [origin].
     */
    @Query(
        """
        SELECT us.* FROM user_song us JOIN song s ON s.id = us.song_id
        WHERE us.user_id = :userId AND s.origin = :origin
        """
    )
    suspend fun withOrigin(userId: String, origin: Origin): List<UserSongEntity>

    @Upsert
    suspend fun upsertAll(songs: List<UserSongEntity>)

    /**
     * The user's rows about songs on the album [albumId].
     */
    @Query(
        """
        SELECT us.* FROM user_song us JOIN song s ON s.id = us.song_id
        WHERE us.user_id = :userId AND s.album_id = :albumId
        """
    )
    suspend fun onAlbum(userId: String, albumId: String): List<UserSongEntity>

    /**
     * Takes the user's own album positions off the songs of the album [albumId].
     */
    @Query(
        """
        UPDATE user_song SET album_position = NULL, updated_at = :now
        WHERE user_id = :userId AND album_position IS NOT NULL
        AND song_id IN (SELECT id FROM song WHERE album_id = :albumId)
        """
    )
    suspend fun clearAlbumPositions(userId: String, albumId: String, now: Instant)

    @Query("DELETE FROM user_song WHERE user_id = :userId AND song_id = :songId")
    suspend fun delete(userId: String, songId: String)

    /**
     * Deletes the rows of every user whose cover is [thumbnail], of the song [songId] or of any
     * when `null`, that keep nothing else: no name, artists, reaction, album position, download,
     * MusicBrainz id, start or end.
     */
    @Query(
        """
        DELETE FROM user_song WHERE thumbnail = :thumbnail
        AND (:songId IS NULL OR song_id = :songId)
        AND name IS NULL AND artists IS NULL AND liked_at IS NULL
        AND album_position IS NULL AND downloaded_at IS NULL AND music_brainz_id IS NULL
        AND clip_start_ms IS NULL AND clip_end_ms IS NULL
        """
    )
    suspend fun deleteKeepingOnly(thumbnail: Uri, songId: String?)

    /**
     * Deletes the rows of the song [songId] downloaded by the user [userId], or by any when
     * `null`, that keep nothing else: no name, artists, reaction, album position, MusicBrainz id,
     * start or end, no cover but [thumbnail], no play of that user and in none of their playlists (their lists
     * read the library).
     */
    @Query(
        """
        DELETE FROM user_song WHERE song_id = :songId AND downloaded_at IS NOT NULL
        AND (:userId IS NULL OR user_id = :userId)
        AND name IS NULL AND artists IS NULL AND liked_at IS NULL
        AND album_position IS NULL AND music_brainz_id IS NULL
        AND clip_start_ms IS NULL AND clip_end_ms IS NULL
        AND (thumbnail IS NULL OR thumbnail = :thumbnail)
        AND NOT EXISTS (
            SELECT 1 FROM playback_history h
            WHERE h.user_id = user_song.user_id AND h.song_id = user_song.song_id
        )
        AND NOT EXISTS (
            SELECT 1 FROM song_playlist_map m
            JOIN user_playlist p ON p.playlist_id = m.playlist_id
            WHERE p.user_id = user_song.user_id AND m.song_id = user_song.song_id
        )
        """
    )
    suspend fun deleteKeepingOnlyDownload(songId: String, userId: String?, thumbnail: Uri?)

    /**
     * The song [songId] is no longer downloaded by the user [userId], or by any when `null`; the
     * cover [thumbnail] goes with it.
     */
    @Query(
        """
        UPDATE user_song SET downloaded_at = NULL, updated_at = :now,
        thumbnail = CASE WHEN thumbnail = :thumbnail THEN NULL ELSE thumbnail END
        WHERE song_id = :songId AND downloaded_at IS NOT NULL
        AND (:userId IS NULL OR user_id = :userId)
        """
    )
    suspend fun clearDownload(songId: String, userId: String?, thumbnail: Uri?, now: Instant)

    @Query("SELECT song_id FROM user_song WHERE user_id = :userId AND downloaded_at IS NOT NULL")
    fun downloadedIds(userId: String): Flow<List<String>>

    /**
     * The downloaded songs in [query], which must select from `user_song_view` with the user's
     * `downloaded_at`. It follows changes in the database.
     */
    @RawQuery(observedEntities = [UserSongViewEntity::class])
    fun observeDownloaded(query: RoomRawQuery): Flow<List<DownloadedSongRow>>

    /** The songs downloaded by any user. */
    @Query("SELECT DISTINCT song_id FROM user_song WHERE downloaded_at IS NOT NULL")
    suspend fun downloadedByAnyone(): List<String>

    /** The songs of [songIds] some user has in their library, once each, as one of them sees it. */
    @Query("SELECT * FROM user_song_view WHERE song_id IN (:songIds) GROUP BY song_id")
    suspend fun inAnyLibrary(songIds: List<String>): List<UserSongViewEntity>

    /** Marks [songIds] as downloaded in every library that holds them, earlier marks stay. */
    @Query(
        """
        UPDATE user_song SET downloaded_at = :now, updated_at = :now
        WHERE song_id IN (:songIds) AND downloaded_at IS NULL
        """
    )
    suspend fun markDownloaded(songIds: List<String>, now: Instant)

    /** The rows of every user who downloaded the song [songId]. */
    @Query("SELECT * FROM user_song WHERE song_id = :songId AND downloaded_at IS NOT NULL")
    suspend fun downloaders(songId: String): List<UserSongEntity>

    /** Every user's [thumbnail] of the song [songId], or of any when `null`, goes back to the shared one. */
    @Query(
        """
        UPDATE user_song SET thumbnail = NULL, updated_at = :now WHERE thumbnail = :thumbnail
        AND (:songId IS NULL OR song_id = :songId)
        """
    )
    suspend fun clearThumbnail(thumbnail: Uri, songId: String?, now: Instant)

    /** Every cover of a file on the device that a user set, any user. */
    @Query("SELECT DISTINCT thumbnail FROM user_song WHERE thumbnail LIKE 'file:%'")
    suspend fun fileThumbnails(): List<Uri>
}

/**
 * A disliked song with when it was disliked, see `UserSongRepository.disliked`.
 *
 * @property dislikedAt epoch millis
 */
internal data class DislikedSongRow(
    @Embedded val song: UserSongViewEntity,
    @ColumnInfo(name = "disliked_at")
    val dislikedAt: Long,
)

/**
 * A downloaded song with when it was downloaded, see `UserSongRepository.downloaded`.
 *
 * @property downloadedAt epoch millis
 */
internal data class DownloadedSongRow(
    @Embedded val song: UserSongViewEntity,
    @ColumnInfo(name = "downloaded_at")
    val downloadedAt: Long,
)

/** A song with a start or an end of the user's, see [UserSongEntity.clipStartMs]. */
internal data class SongClipRow(
    @ColumnInfo(name = "song_id")
    val songId: String,
    @ColumnInfo(name = "clip_start_ms")
    val startMs: Long?,
    @ColumnInfo(name = "clip_end_ms")
    val endMs: Long?,
)
