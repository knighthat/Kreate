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
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.RoomRawQuery
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import me.knighthat.kreate3.database.entity.PlaybackHistoryEntity
import me.knighthat.kreate3.database.entity.SongArtistMapEntity
import me.knighthat.kreate3.database.entity.UserArtistEntity
import me.knighthat.kreate3.database.view.UserArtistViewEntity
import me.knighthat.kreate3.model.Origin

@Dao
internal interface UserArtistDao {

    /**
     * One page at a time of the artists in [query], which must select from `user_artist_view`.
     */
    @RawQuery(observedEntities = [UserArtistViewEntity::class])
    fun paged(query: RoomRawQuery): PagingSource<Int, UserArtistViewEntity>

    @Query("SELECT DISTINCT origin FROM user_artist_view WHERE user_id = :userId")
    fun origins(userId: String): Flow<List<Origin>>

    /**
     * Every artist in [query] at once, which must select from `user_artist_view`.
     */
    @RawQuery
    suspend fun list(query: RoomRawQuery): List<UserArtistViewEntity>

    /** [list], again each time the database changes. */
    @RawQuery(observedEntities = [UserArtistViewEntity::class])
    fun observeList(query: RoomRawQuery): Flow<List<UserArtistViewEntity>>

    /** [observeList] for an order that reads the play history, which grows as songs play. */
    @RawQuery(
        observedEntities = [
            UserArtistViewEntity::class,
            SongArtistMapEntity::class,
            PlaybackHistoryEntity::class,
        ]
    )
    fun observeListByHistory(query: RoomRawQuery): Flow<List<UserArtistViewEntity>>

    /**
     * The first artist of [query], which must select from `user_artist_view`.
     */
    @RawQuery
    suspend fun first(query: RoomRawQuery): UserArtistViewEntity?

    /**
     * The number [query] counts, which must select `COUNT(*)`.
     */
    @RawQuery
    suspend fun count(query: RoomRawQuery): Int

    @Query("SELECT * FROM user_artist_view WHERE user_id = :userId AND artist_id = :artistId")
    fun find(userId: String, artistId: String): Flow<UserArtistViewEntity?>

    @Query("SELECT * FROM user_artist WHERE user_id = :userId AND artist_id = :artistId")
    suspend fun get(userId: String, artistId: String): UserArtistEntity?

    @Upsert
    suspend fun upsert(artist: UserArtistEntity)

    /** The user's rows of the artists that come from [origin]. */
    @Query(
        """
        SELECT * FROM user_artist WHERE user_id = :userId
        AND artist_id IN (SELECT id FROM artist WHERE origin = :origin)
        """
    )
    suspend fun ofOrigin(userId: String, origin: Origin): List<UserArtistEntity>

    /**
     * Adds the artists the user doesn't have yet. Artists already there keep their overrides.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(artists: List<UserArtistEntity>)

    @Query("DELETE FROM user_artist WHERE user_id = :userId AND artist_id = :artistId")
    suspend fun delete(userId: String, artistId: String)

    /**
     * Deletes the user's row of an artist not of [device] when it holds nothing: no follow or
     * dislike and none of the user's own values.
     *
     * @return the number of rows deleted
     */
    @Query(
        """
        DELETE FROM user_artist WHERE user_id = :userId AND artist_id = :artistId
        AND follow_since IS NULL AND name IS NULL AND thumbnail IS NULL
        AND artist_id IN (SELECT id FROM artist WHERE origin != :device)
        """
    )
    suspend fun deleteIfEmpty(userId: String, artistId: String, device: Origin): Int
}
