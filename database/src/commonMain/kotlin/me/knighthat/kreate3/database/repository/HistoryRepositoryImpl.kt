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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import me.knighthat.kreate3.database.ActiveUser
import me.knighthat.kreate3.database.AppDatabase
import me.knighthat.kreate3.database.dao.PeriodPlayRow
import me.knighthat.kreate3.database.dao.PeriodSummaryRow
import me.knighthat.kreate3.database.dao.PlaybackHistoryDao
import me.knighthat.kreate3.database.dao.SearchHistoryDao
import me.knighthat.kreate3.database.entity.PlaybackHistoryEntity
import me.knighthat.kreate3.database.entity.SearchHistoryEntity
import me.knighthat.kreate3.database.inTransaction
import me.knighthat.kreate3.database.model.PeriodPlay
import me.knighthat.kreate3.database.model.PeriodSummary
import me.knighthat.kreate3.database.model.PlayPeriod
import me.knighthat.kreate3.database.model.PlaybackHistory
import me.knighthat.kreate3.database.model.SearchHistory
import me.knighthat.kreate3.database.normalizeComposed
import me.knighthat.kreate3.database.paging.KeysetPage
import me.knighthat.kreate3.database.paging.LARGE_PAGE_SIZE
import me.knighthat.kreate3.database.paging.SearchSort
import me.knighthat.kreate3.database.paging.SortOrder
import me.knighthat.kreate3.database.paging.keysetPagedFlow
import me.knighthat.kreate3.database.paging.pagedFlow
import me.knighthat.kreate3.database.paging.toOrderBy
import me.knighthat.kreate3.model.Origin
import kotlin.time.Clock
import kotlin.time.Duration

/** Where a play is in the history: the time it was played at, then its id. */
private data class PlayKey(val playedAt: Long, val playId: Long)

/**
 * Room backed implementation of [HistoryRepository].
 */
internal class HistoryRepositoryImpl(
    private val database: AppDatabase,
    private val searchHistoryDao: SearchHistoryDao,
    private val playbackHistoryDao: PlaybackHistoryDao,
    activeUser: ActiveUser,
    private val clock: Clock,
) : HistoryRepository {

    private val scope = UserScope(activeUser)

    override fun searches(order: SortOrder<SearchSort>): Flow<PagingData<SearchHistory>> =
        scope.observe(PagingData.empty()) { userId ->
            database.pagedFlow(SearchHistoryEntity::toModel, "search_history") {
                searchHistoryDao.paged(
                    RoomRawQuery(
                        sql = "SELECT * FROM search_history WHERE user_id = ? ${order.toOrderBy("query")}",
                        onBindStatement = { it.bindText(1, userId) },
                    )
                )
            }
        }

    override fun searchesStartingWith(prefix: String, limit: Int): Flow<List<SearchHistory>> =
        scope.observe(emptyList()) { userId ->
            searchHistoryDao.startingWith(userId, prefixPattern(prefix), limit)
                .map { it.map(SearchHistoryEntity::toModel) }
        }

    override suspend fun recordSearch(query: String) {
        val search = query.normalized()
        val userId = scope.requireId()
        database.inTransaction {
            // The same search saved before searches were normalized
            searchHistoryDao.queries(userId)
                .filter { it != search && it.normalized() == search }
                .forEach { searchHistoryDao.delete(userId, it) }
            searchHistoryDao.upsert(SearchHistoryEntity(search, userId, clock.now()))
        }
    }

    override suspend fun deleteSearch(query: String) =
        searchHistoryDao.delete(scope.requireId(), query)

    override suspend fun clearSearches() = searchHistoryDao.clear(scope.requireId())

    override fun recentPlays(limit: Int): Flow<List<PlaybackHistory>> =
        scope.observe(emptyList()) { userId ->
            playbackHistoryDao.recent(userId, limit).map { it.map(PlaybackHistoryEntity::toModel) }
        }

    override fun plays(
        periods: List<PlayPeriod>,
        origins: Set<Origin>,
        newestFirst: Boolean,
        excluded: Set<Origin>,
    ): Flow<PagingData<PeriodPlay>> =
        if (periods.isEmpty()) {
            flowOf(PagingData.empty())
        } else {
            scope.observe(PagingData.empty()) { userId ->
                database.keysetPagedFlow(
                    PeriodPlayRow::toModel,
                    { PlayKey(it.playedAt, it.playId) },
                    "playback_history",
                    "user_song_view",
                    pageSize = LARGE_PAGE_SIZE,
                ) { page ->
                    playbackHistoryDao.listPeriodPlays(
                        periodPlays(userId, periods, origins, excluded, newestFirst, page)
                    )
                }
            }
        }

    override suspend fun listPlays(
        periods: List<PlayPeriod>,
        origins: Set<Origin>,
        newestFirst: Boolean,
        excluded: Set<Origin>,
    ): List<PeriodPlay> =
        if (periods.isEmpty()) {
            emptyList()
        } else {
            playbackHistoryDao
                .listPeriodPlays(
                    periodPlays(scope.awaitId(), periods, origins, excluded, newestFirst)
                )
                .map(PeriodPlayRow::toModel)
        }

    override fun periodSummaries(
        periods: List<PlayPeriod>,
        origins: Set<Origin>,
        excluded: Set<Origin>,
    ): Flow<List<PeriodSummary>> =
        if (periods.isEmpty()) {
            flowOf(emptyList())
        } else {
            scope.observe(emptyList()) { userId ->
                playbackHistoryDao.observeSummaries(
                    RoomRawQuery(
                        sql = """
                            SELECT p.period AS period, COUNT(*) AS plays,
                            COUNT(DISTINCT h.song_id) AS songs,
                            SUM(h.time_spent) AS time_spent
                            ${playsIn(periods, origins, excluded)} GROUP BY p.period
                        """.trimIndent(),
                        onBindStatement = { it.bindText(1, userId) },
                    )
                ).map { rows -> rows.map(PeriodSummaryRow::toModel) }
            }
        }

    override suspend fun recordPlay(songId: String, timeSpent: Duration): Long =
        playbackHistoryDao.insert(
            PlaybackHistoryEntity(
                0,
                songId,
                scope.requireId(),
                timeSpent,
                clock.now()
            )
        )

    override suspend fun updatePlay(id: Long, timeSpent: Duration) =
        playbackHistoryDao.updateTimeSpent(id, timeSpent)

    override suspend fun deletePlay(id: Long): PlaybackHistory? {
        val userId = scope.requireId()
        return database.inTransaction {
            playbackHistoryDao.byIds(userId, listOf(id)).singleOrNull()
                ?.also { playbackHistoryDao.delete(userId, listOf(id)) }
                ?.toModel()
        }
    }

    override suspend fun clearPlays(): List<PlaybackHistory> {
        val userId = scope.requireId()
        return database.inTransaction {
            playbackHistoryDao.all(userId)
                .also { playbackHistoryDao.clear(userId) }
                .map(PlaybackHistoryEntity::toModel)
        }
    }

    override suspend fun restorePlays(plays: List<PlaybackHistory>) {
        if (plays.isEmpty()) return
        val userId = scope.requireId()
        database.inTransaction {
            val songs = plays.map(PlaybackHistory::songId).distinct()
                .chunked(MAX_IDS).flatMap { playbackHistoryDao.existingSongs(it) }.toSet()
            playbackHistoryDao.insertAll(
                plays.filter { it.songId in songs }.map {
                    PlaybackHistoryEntity(it.id, it.songId, userId, it.timeSpent, it.createdAt)
                }
            )
        }
    }

    /** Trimmed, with accents composed the same whatever the keyboard. */
    private fun String.normalized(): String = normalizeComposed(trim())

    /**
     * The plays in [periods] with their songs, newest first unless [newestFirst]: a [page] of them
     * (all of them for `null`) in the order they are read from the database, which is backwards
     * for a page of the plays before its key. Its `?1` is the user.
     *
     * The periods are ordered by time, so the plays are too, and the time index (`user_id`,
     * `created_at`) gives them in order with no sort: a page reads the plays after its key and
     * stops at its limit, wherever it is in the history. Only the plays of a page get their
     * song's details, `user_song_view` works out artists for every row it gives, and their period,
     * which is looked up after the limit. `LIMIT -1` keeps SQLite from merging the plays into the
     * outer query, and `CROSS JOIN` keeps them its outer loop.
     */
    private fun periodPlays(
        userId: String,
        periods: List<PlayPeriod>,
        origins: Set<Origin>,
        excluded: Set<Origin>,
        newestFirst: Boolean,
        page: KeysetPage<PlayKey>? = null,
    ): RoomRawQuery {
        // Newest first reads the history backwards, a page of the plays before a key the other way
        val descending = newestFirst != (page?.backwards ?: false)
        val direction = if (descending) "DESC" else "ASC"
        val after = page?.key?.let {
            val comparison = (if (descending) "<" else ">") + (if (page.inclusive) "=" else "")
            "AND (h.created_at, h.id) $comparison (${it.playedAt}, ${it.playId})"
        }.orEmpty()
        val origin = originFilter(origins, excluded).replace("AND origin", "AND v.origin")
        val spans = spansOf(periods)
        // Bounds the index range, the periods are contiguous or the check below drops the gaps
        val from = periods.minOf { it.start.toEpochMilliseconds() }
        val until = periods.maxOf { it.end.toEpochMilliseconds() }

        return RoomRawQuery(
            sql = """
                SELECT v.*, p.period AS period, k.play_id AS play_id, k.played_at AS played_at
                FROM (
                    SELECT h.id AS play_id, h.created_at AS played_at, h.song_id AS song_id
                    FROM playback_history h
                    WHERE h.user_id = ?1 AND h.created_at >= $from AND h.created_at < $until $after
                    AND EXISTS (
                        SELECT 1 FROM ($spans) p
                        WHERE h.created_at >= p.start AND h.created_at < p.stop
                    )
                    AND EXISTS (
                        SELECT 1 FROM user_song_view v
                        WHERE v.user_id = h.user_id AND v.song_id = h.song_id $NOT_DISLIKED $origin
                    )
                    ORDER BY h.created_at $direction, h.id $direction
                    LIMIT ${page?.limit ?: -1}
                ) k
                CROSS JOIN ($spans) p ON k.played_at >= p.start AND k.played_at < p.stop
                CROSS JOIN user_song_view v ON v.user_id = ?1 AND v.song_id = k.song_id
                ORDER BY k.played_at $direction, k.play_id $direction
            """.trimIndent(),
            onBindStatement = { it.bindText(1, userId) },
        )
    }

    private companion object {

        // A like is a time, a dislike is negative
        const val NOT_DISLIKED = "AND (v.liked_at IS NULL OR v.liked_at >= 0)"

        /** Ids bound in one statement at most, under SQLite's limit of variables. */
        const val MAX_IDS = 500

        /** The rows `period`, `start` and `stop` of [periods], numbers written into the query. */
        fun spansOf(periods: List<PlayPeriod>): String =
            periods.withIndex().joinToString(" UNION ALL ") { (index, period) ->
                """
                    SELECT $index AS period, ${period.start.toEpochMilliseconds()} AS start,
                    ${period.end.toEpochMilliseconds()} AS stop
                """.trimIndent()
            }

        /**
         * `FROM` the plays of the user `?1` in [periods] (aliased `p`, with `period`, `start`,
         * `stop`) of songs from [origins] and not from [excluded] that the library keeps and aren't
         * disliked, aliased `h`. The songs are only checked, never read, so the query can't use
         * their columns. The periods are numbers written into the query, never the user's input.
         */
        fun playsIn(
            periods: List<PlayPeriod>,
            origins: Set<Origin>,
            excluded: Set<Origin>,
        ): String {
            val spans = spansOf(periods)
            val origin = originFilter(origins, excluded).replace("AND origin", "AND v.origin")
            return """
                FROM playback_history h
                JOIN ($spans) p ON h.created_at >= p.start AND h.created_at < p.stop
                WHERE h.user_id = ?1 AND EXISTS (
                    SELECT 1 FROM user_song_view v
                    WHERE v.user_id = h.user_id AND v.song_id = h.song_id $NOT_DISLIKED $origin
                )
            """.trimIndent()
        }
    }
}
