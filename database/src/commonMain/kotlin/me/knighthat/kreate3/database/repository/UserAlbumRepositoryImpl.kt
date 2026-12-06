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

import androidx.paging.PagingData
import androidx.room.RoomRawQuery
import androidx.sqlite.SQLiteStatement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import me.knighthat.kreate3.database.ActiveUser
import me.knighthat.kreate3.database.AppDatabase
import me.knighthat.kreate3.database.dao.UserAlbumDao
import me.knighthat.kreate3.database.inTransaction
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.database.model.UserAlbum
import me.knighthat.kreate3.database.model.UserAlbumView
import me.knighthat.kreate3.database.paging.SortOrder
import me.knighthat.kreate3.database.paging.UserAlbumSort
import me.knighthat.kreate3.database.paging.multiOrderBy
import me.knighthat.kreate3.database.paging.pagedFlow
import me.knighthat.kreate3.database.paging.toOrderBy
import me.knighthat.kreate3.database.view.UserAlbumViewEntity
import me.knighthat.kreate3.model.AlbumListSort
import me.knighthat.kreate3.model.Origin
import kotlin.time.Clock

/**
 * Room backed implementation of [UserAlbumRepository].
 */
internal class UserAlbumRepositoryImpl(
    private val database: AppDatabase,
    private val userAlbumDao: UserAlbumDao,
    activeUser: ActiveUser,
    private val clock: Clock,
) : UserAlbumRepository {

    private val scope = UserScope(activeUser)

    override fun all(
        sortedBy: List<AlbumListSort>,
        reversed: Boolean,
        origins: Set<Origin>,
        bookmarked: Requirement,
        excluded: Set<Origin>,
        query: String,
    ): Flow<PagingData<UserAlbumView>> =
        paged(
            albumOrder(sortedBy, reversed),
            filter = filter(origins, excluded, bookmarked, query),
            // The play history only when the order reads it, it changes while a song plays
            tables = if (sortedBy.any { it.readsHistory })
                arrayOf("user_album_view", "song", "playback_history")
            else
                arrayOf("user_album_view"),
        ) { it.bindSearch(query) }

    override suspend fun list(
        order: SortOrder<UserAlbumSort>,
        origins: Set<Origin>,
        excluded: Set<Origin>,
    ): List<UserAlbumView> {
        val userId = scope.awaitId()
        return userAlbumDao.list(
            RoomRawQuery(
                sql = """
                    SELECT * FROM user_album_view WHERE user_id = ?
                    ${originFilter(origins, excluded)}
                    ${order.toOrderBy("album_id")}
                """.trimIndent(),
                onBindStatement = { it.bindText(1, userId) },
            )
        ).map(UserAlbumViewEntity::toModel)
    }

    override fun observeList(
        sortedBy: List<AlbumListSort>,
        reversed: Boolean,
        origins: Set<Origin>,
        bookmarked: Requirement,
        excluded: Set<Origin>,
    ): Flow<List<UserAlbumView>> =
        scope.observe(emptyList()) { userId ->
            val raw = RoomRawQuery(
                sql = """
                    SELECT * FROM user_album_view WHERE user_id = ?
                    ${filter(origins, excluded, bookmarked)}
                    ${albumOrder(sortedBy, reversed)}
                """.trimIndent(),
                onBindStatement = { it.bindText(1, userId) },
            )
            val rows = if (sortedBy.any { it.readsHistory })
                userAlbumDao.observeListByHistory(raw)
            else
                userAlbumDao.observeList(raw)
            rows.map { list -> list.map(UserAlbumViewEntity::toModel) }
        }

    override fun origins(): Flow<Set<Origin>> =
        scope.observe(emptySet()) { userId -> userAlbumDao.origins(userId).map { it.toSet() } }

    override suspend fun count(
        origins: Set<Origin>,
        bookmarked: Requirement,
        excluded: Set<Origin>,
        query: String,
    ): Int {
        val userId = scope.awaitId()
        return userAlbumDao.count(
            RoomRawQuery(
                sql = """
                    SELECT COUNT(*) FROM user_album_view WHERE user_id = ?
                    ${filter(origins, excluded, bookmarked, query)}
                """.trimIndent(),
                onBindStatement = {
                    it.bindText(1, userId)
                    it.bindSearch(query)
                },
            )
        )
    }

    override suspend fun random(
        origins: Set<Origin>,
        bookmarked: Requirement,
        excluded: Set<Origin>,
        query: String,
    ): UserAlbumView? {
        val userId = scope.awaitId()
        return userAlbumDao.first(
            RoomRawQuery(
                sql = """
                    SELECT * FROM user_album_view WHERE user_id = ?
                    ${filter(origins, excluded, bookmarked, query)}
                    ORDER BY RANDOM() LIMIT 1
                """.trimIndent(),
                onBindStatement = {
                    it.bindText(1, userId)
                    it.bindSearch(query)
                },
            )
        )?.toModel()
    }

    // A bookmark is a time, -1 is a dislike
    override fun bookmarked(order: SortOrder<UserAlbumSort>): Flow<PagingData<UserAlbumView>> =
        paged(order, filter = BOOKMARKED)

    override fun search(query: String, order: SortOrder<UserAlbumSort>) =
        paged(order, filter = SEARCH) { it.bindText(2, containsPattern(query)) }

    override suspend fun listSearch(
        query: String,
        order: SortOrder<UserAlbumSort>,
    ): List<UserAlbumView> {
        val userId = scope.awaitId()
        return userAlbumDao.list(
            RoomRawQuery(
                sql = """
                    SELECT * FROM user_album_view WHERE user_id = ? $SEARCH
                    ${order.toOrderBy("album_id")}
                """.trimIndent(),
                onBindStatement = {
                    it.bindText(1, userId)
                    it.bindText(2, containsPattern(query))
                },
            )
        ).map(UserAlbumViewEntity::toModel)
    }

    /**
     * @param filter extra conditions after the user's, its `?` start at position 2
     * @param bind binds the values of [filter]
     */
    private fun paged(
        order: SortOrder<UserAlbumSort>,
        filter: String,
        bind: (SQLiteStatement) -> Unit = {},
    ): Flow<PagingData<UserAlbumView>> =
        paged(order.toOrderBy("album_id"), filter, arrayOf("user_album_view"), bind)

    /**
     * @param orderBy the `ORDER BY` clause with a unique column last
     * @param tables what the query reads, a change in them loads the list again
     */
    private fun paged(
        orderBy: String,
        filter: String,
        tables: Array<String>,
        bind: (SQLiteStatement) -> Unit = {},
    ): Flow<PagingData<UserAlbumView>> =
        scope.observe(PagingData.empty()) { userId ->
            database.pagedFlow(UserAlbumViewEntity::toModel, *tables) {
                userAlbumDao.paged(
                    RoomRawQuery(
                        sql = "SELECT * FROM user_album_view WHERE user_id = ? $filter $orderBy",
                        onBindStatement = {
                            it.bindText(1, userId)
                            bind(it)
                        },
                    )
                )
            }
        }

    override fun ofArtist(artistId: String, limit: Int): Flow<List<UserAlbumView>> =
        scope.observe(emptyList()) { userId ->
            userAlbumDao.ofArtist(userId, artistId, limit)
                .map { albums -> albums.map(UserAlbumViewEntity::toModel) }
        }

    override fun find(albumId: String): Flow<UserAlbumView?> =
        scope.observe(null) { userId ->
            userAlbumDao.find(userId, albumId).map { it?.toModel() }
        }

    override suspend fun save(album: UserAlbum) {
        val userId = scope.requireId()
        val now = clock.now()
        val createdAt = userAlbumDao.get(userId, album.albumId)?.createdAt ?: now
        userAlbumDao.upsert(album.toEntity(userId, createdAt, now))
    }

    override suspend fun own(albumId: String): UserAlbum? =
        userAlbumDao.get(scope.requireId(), albumId)?.toModel()

    override suspend fun update(albumId: String, transform: (UserAlbum) -> UserAlbum) {
        val userId = scope.requireId()
        database.inTransaction {
            val current = userAlbumDao.get(userId, albumId)
            val updated = transform(current?.toModel() ?: UserAlbum(albumId))
            require(updated.albumId == albumId) { "The album of a library entry cannot be changed" }

            val now = clock.now()
            userAlbumDao.upsert(updated.toEntity(userId, current?.createdAt ?: now, now))
        }
    }

    override suspend fun syncBookmarks(
        origin: Origin,
        bookmarked: Set<String>,
        complete: Boolean,
    ) {
        val userId = scope.requireId()
        database.inTransaction {
            val now = clock.now()
            for (row in userAlbumDao.ofOrigin(userId, origin)) {
                val at = row.bookmarkedAt
                val disliked = at != null && at.toEpochMilliseconds() < 0

                val listed = row.albumId in bookmarked
                // The source wins over a dislike too, one it doesn't list stays, it can't hold one
                if (listed && (at == null || disliked)) {
                    userAlbumDao.upsert(row.copy(bookmarkedAt = now, updatedAt = now))
                } else if (!listed && at != null && !disliked && complete) {
                    userAlbumDao.upsert(row.copy(bookmarkedAt = null, updatedAt = now))
                    userAlbumDao.deleteIfEmpty(userId, row.albumId, Origin.LOCAL)
                }
            }
        }
    }

    override suspend fun syncBookmark(albumId: String, bookmarked: Boolean) {
        val userId = scope.requireId()
        database.inTransaction {
            val row = userAlbumDao.get(userId, albumId) ?: return@inTransaction
            val at = row.bookmarkedAt
            val disliked = at != null && at.toEpochMilliseconds() < 0
            val now = clock.now()
            if (bookmarked && (at == null || disliked)) {
                userAlbumDao.upsert(row.copy(bookmarkedAt = now, updatedAt = now))
            } else if (!bookmarked && at != null) {
                userAlbumDao.upsert(row.copy(bookmarkedAt = null, updatedAt = now))
                userAlbumDao.deleteIfEmpty(userId, albumId, Origin.LOCAL)
            }
        }
    }

    override suspend fun remove(albumId: String) =
        userAlbumDao.delete(scope.requireId(), albumId)

    override suspend fun removeIfEmpty(albumId: String): Boolean =
        userAlbumDao.deleteIfEmpty(scope.requireId(), albumId, Origin.LOCAL) > 0

    private companion object {

        // What the user listened to the album's songs, in seconds
        const val ALBUM_HISTORY = """
            (SELECT COALESCE(SUM(h.time_spent), 0) FROM playback_history h
            JOIN song s ON s.id = h.song_id
            WHERE h.user_id = user_album_view.user_id AND s.album_id = user_album_view.album_id)
        """

        private fun columnOf(sort: AlbumListSort): String = when (sort) {
            AlbumListSort.NAME -> "name COLLATE NOCASE"
            AlbumListSort.ARTISTS -> "artists COLLATE NOCASE"
            AlbumListSort.YEAR -> "year"
            AlbumListSort.SONG_COUNT -> "song_count"
            AlbumListSort.EXPLICIT -> "is_explicit"
            AlbumListSort.ORIGIN -> "origin COLLATE NOCASE"
            AlbumListSort.BOOKMARKED_AT -> "bookmarked_at"
            AlbumListSort.TOTAL_PLAY_TIME -> ALBUM_HISTORY
        }

        /**
         * The `ORDER BY` of the albums: by the first of [sortedBy], the albums that tie by the
         * second, and so on, then by title; by title alone when it is empty. Each runs the other
         * way when [reversed].
         */
        fun albumOrder(sortedBy: List<AlbumListSort>, reversed: Boolean): String {
            val fields = sortedBy.ifEmpty { listOf(AlbumListSort.NAME) }
            val columns = (fields + AlbumListSort.NAME).distinct().map(::columnOf)
            return multiOrderBy(columns, reversed, "album_id")
        }

        // ?2 is the pattern of what is searched
        const val SEARCH = "AND (name LIKE ?2 ESCAPE '\\' OR artists LIKE ?2 ESCAPE '\\')"

        // A bookmark is a time, -1 is a dislike
        const val BOOKMARKED = "AND bookmarked_at >= 0"
        const val NOT_BOOKMARKED = "AND (bookmarked_at IS NULL OR bookmarked_at < 0)"

        /** @param query adds [SEARCH] unless blank, see [bindSearch] */
        fun filter(
            origins: Set<Origin>,
            excluded: Set<Origin>,
            bookmarked: Requirement,
            query: String = "",
        ) = originFilter(origins, excluded) +
                when (bookmarked) {
                    Requirement.NEUTRAL -> ""
                    Requirement.MUST_HAVE -> " $BOOKMARKED"
                    Requirement.MUST_NOT_HAVE -> " $NOT_BOOKMARKED"
                } +
                if (query.isBlank()) "" else " $SEARCH"
    }
}
