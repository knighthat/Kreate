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
import me.knighthat.kreate3.database.dao.UserArtistDao
import me.knighthat.kreate3.database.inTransaction
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.database.model.UserArtist
import me.knighthat.kreate3.database.model.UserArtistView
import me.knighthat.kreate3.database.paging.SortOrder
import me.knighthat.kreate3.database.paging.UserArtistSort
import me.knighthat.kreate3.database.paging.pagedFlow
import me.knighthat.kreate3.database.paging.toOrderBy
import me.knighthat.kreate3.database.view.UserArtistViewEntity
import me.knighthat.kreate3.model.Origin
import kotlin.time.Clock

/**
 * Room backed implementation of [UserArtistRepository].
 */
internal class UserArtistRepositoryImpl(
    private val database: AppDatabase,
    private val userArtistDao: UserArtistDao,
    activeUser: ActiveUser,
    private val clock: Clock,
) : UserArtistRepository {

    private val scope = UserScope(activeUser)

    override fun all(
        order: SortOrder<UserArtistSort>,
        origins: Set<Origin>,
        followed: Requirement,
        excluded: Set<Origin>,
        query: String,
    ): Flow<PagingData<UserArtistView>> =
        paged(order, filter = filter(origins, excluded, followed, query)) {
            it.bindSearch(query)
        }

    override suspend fun list(
        order: SortOrder<UserArtistSort>,
        origins: Set<Origin>,
        excluded: Set<Origin>,
    ): List<UserArtistView> {
        val userId = scope.awaitId()
        return userArtistDao.list(
            RoomRawQuery(
                sql = """
                    SELECT * FROM user_artist_view WHERE user_id = ?
                    ${originFilter(origins, excluded)}
                    ${order.toOrderBy("artist_id")}
                """.trimIndent(),
                onBindStatement = { it.bindText(1, userId) },
            )
        ).map(UserArtistViewEntity::toModel)
    }

    override fun observeList(
        order: SortOrder<UserArtistSort>,
        origins: Set<Origin>,
        followed: Requirement,
        excluded: Set<Origin>,
    ): Flow<List<UserArtistView>> =
        scope.observe(emptyList()) { userId ->
            userArtistDao.observeList(
                RoomRawQuery(
                    sql = """
                        SELECT * FROM user_artist_view WHERE user_id = ?
                        ${filter(origins, excluded, followed)}
                        ${order.toOrderBy("artist_id")}
                    """.trimIndent(),
                    onBindStatement = { it.bindText(1, userId) },
                )
            ).map { rows -> rows.map(UserArtistViewEntity::toModel) }
        }

    override fun origins(): Flow<Set<Origin>> =
        scope.observe(emptySet()) { userId -> userArtistDao.origins(userId).map { it.toSet() } }

    override suspend fun count(
        origins: Set<Origin>,
        followed: Requirement,
        excluded: Set<Origin>,
        query: String,
    ): Int {
        val userId = scope.awaitId()
        return userArtistDao.count(
            RoomRawQuery(
                sql = """
                    SELECT COUNT(*) FROM user_artist_view WHERE user_id = ?
                    ${filter(origins, excluded, followed, query)}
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
        followed: Requirement,
        excluded: Set<Origin>,
        query: String,
    ): UserArtistView? {
        val userId = scope.awaitId()
        return userArtistDao.first(
            RoomRawQuery(
                sql = """
                    SELECT * FROM user_artist_view WHERE user_id = ?
                    ${filter(origins, excluded, followed, query)}
                    ORDER BY RANDOM() LIMIT 1
                """.trimIndent(),
                onBindStatement = {
                    it.bindText(1, userId)
                    it.bindSearch(query)
                },
            )
        )?.toModel()
    }

    override fun followed(order: SortOrder<UserArtistSort>): Flow<PagingData<UserArtistView>> =
        paged(order, filter = FOLLOWED)

    override fun search(query: String, order: SortOrder<UserArtistSort>) =
        paged(order, filter = SEARCH) { it.bindText(2, containsPattern(query)) }

    override suspend fun listSearch(
        query: String,
        order: SortOrder<UserArtistSort>,
    ): List<UserArtistView> {
        val userId = scope.awaitId()
        return userArtistDao.list(
            RoomRawQuery(
                sql = """
                    SELECT * FROM user_artist_view WHERE user_id = ? $SEARCH
                    ${order.toOrderBy("artist_id")}
                """.trimIndent(),
                onBindStatement = {
                    it.bindText(1, userId)
                    it.bindText(2, containsPattern(query))
                },
            )
        ).map(UserArtistViewEntity::toModel)
    }

    /**
     * @param filter extra conditions after the user's, its `?` start at position 2
     * @param bind binds the values of [filter]
     */
    private fun paged(
        order: SortOrder<UserArtistSort>,
        filter: String,
        bind: (SQLiteStatement) -> Unit = {},
    ): Flow<PagingData<UserArtistView>> =
        scope.observe(PagingData.empty()) { userId ->
            database.pagedFlow(UserArtistViewEntity::toModel, "user_artist_view") {
                userArtistDao.paged(
                    RoomRawQuery(
                        sql = "SELECT * FROM user_artist_view WHERE user_id = ? $filter ${
                            order.toOrderBy(
                                "artist_id"
                            )
                        }",
                        onBindStatement = {
                            it.bindText(1, userId)
                            bind(it)
                        },
                    )
                )
            }
        }

    override fun find(artistId: String): Flow<UserArtistView?> =
        scope.observe(null) { userId ->
            userArtistDao.find(userId, artistId).map { it?.toModel() }
        }

    override suspend fun save(artist: UserArtist) {
        val userId = scope.requireId()
        val now = clock.now()
        val createdAt = userArtistDao.get(userId, artist.artistId)?.createdAt ?: now
        userArtistDao.upsert(artist.toEntity(userId, createdAt, now))
    }

    override suspend fun own(artistId: String): UserArtist? =
        userArtistDao.get(scope.requireId(), artistId)?.toModel()

    override suspend fun update(artistId: String, transform: (UserArtist) -> UserArtist) {
        val userId = scope.requireId()
        database.inTransaction {
            val current = userArtistDao.get(userId, artistId)
            val updated = transform(current?.toModel() ?: UserArtist(artistId))
            require(updated.artistId == artistId) { "The artist of a library entry cannot be changed" }

            val now = clock.now()
            userArtistDao.upsert(updated.toEntity(userId, current?.createdAt ?: now, now))
        }
    }

    override suspend fun syncFollows(origin: Origin, followed: Set<String>, complete: Boolean) {
        val userId = scope.requireId()
        database.inTransaction {
            val now = clock.now()
            for (row in userArtistDao.ofOrigin(userId, origin)) {
                val since = row.followSince
                val disliked = since != null && since.toEpochMilliseconds() < 0

                val listed = row.artistId in followed
                // The source wins over a dislike too, one it doesn't list stays, it can't hold one
                if (listed && (since == null || disliked)) {
                    userArtistDao.upsert(row.copy(followSince = now, updatedAt = now))
                } else if (!listed && since != null && !disliked && complete) {
                    userArtistDao.upsert(row.copy(followSince = null, updatedAt = now))
                    userArtistDao.deleteIfEmpty(userId, row.artistId, Origin.LOCAL)
                }
            }
        }
    }

    override suspend fun syncFollow(artistId: String, followed: Boolean) {
        val userId = scope.requireId()
        database.inTransaction {
            val row = userArtistDao.get(userId, artistId) ?: return@inTransaction
            val since = row.followSince
            val disliked = since != null && since.toEpochMilliseconds() < 0
            val now = clock.now()
            if (followed && (since == null || disliked)) {
                userArtistDao.upsert(row.copy(followSince = now, updatedAt = now))
            } else if (!followed && since != null) {
                userArtistDao.upsert(row.copy(followSince = null, updatedAt = now))
                userArtistDao.deleteIfEmpty(userId, artistId, Origin.LOCAL)
            }
        }
    }

    override suspend fun remove(artistId: String) =
        userArtistDao.delete(scope.requireId(), artistId)

    override suspend fun removeIfEmpty(artistId: String): Boolean =
        userArtistDao.deleteIfEmpty(scope.requireId(), artistId, Origin.LOCAL) > 0

    private companion object {

        // ?2 is the pattern of what is searched
        const val SEARCH = "AND name LIKE ?2 ESCAPE '\\'"

        // A follow is a time, -1 is a dislike
        const val FOLLOWED = "AND follow_since >= 0"
        const val NOT_FOLLOWED = "AND (follow_since IS NULL OR follow_since < 0)"

        /** @param query adds [SEARCH] unless blank, see [bindSearch] */
        fun filter(
            origins: Set<Origin>,
            excluded: Set<Origin>,
            followed: Requirement,
            query: String = "",
        ) = originFilter(origins, excluded) +
                when (followed) {
                    Requirement.NEUTRAL -> ""
                    Requirement.MUST_HAVE -> " $FOLLOWED"
                    Requirement.MUST_NOT_HAVE -> " $NOT_FOLLOWED"
                } +
                if (query.isBlank()) "" else " $SEARCH"
    }
}
