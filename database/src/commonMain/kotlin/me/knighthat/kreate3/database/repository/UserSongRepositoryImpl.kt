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
import com.eygraber.uri.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import me.knighthat.kreate3.database.ActiveUser
import me.knighthat.kreate3.database.AppDatabase
import me.knighthat.kreate3.database.dao.DislikedSongRow
import me.knighthat.kreate3.database.dao.DownloadedSongRow
import me.knighthat.kreate3.database.dao.SongClipRow
import me.knighthat.kreate3.database.dao.UserSongDao
import me.knighthat.kreate3.database.inTransaction
import me.knighthat.kreate3.database.model.DislikedSong
import me.knighthat.kreate3.database.model.DownloadedSong
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.database.model.SongClip
import me.knighthat.kreate3.database.model.UserSong
import me.knighthat.kreate3.database.model.UserSongView
import me.knighthat.kreate3.database.paging.SortOrder
import me.knighthat.kreate3.database.paging.UserSongSort
import me.knighthat.kreate3.database.paging.multiOrderBy
import me.knighthat.kreate3.database.paging.pagedFlow
import me.knighthat.kreate3.database.paging.toOrderBy
import me.knighthat.kreate3.database.view.UserSongViewEntity
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.model.PlaylistSongSort
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/**
 * Room backed implementation of [UserSongRepository].
 */
internal class UserSongRepositoryImpl(
    private val database: AppDatabase,
    private val userSongDao: UserSongDao,
    activeUser: ActiveUser,
    private val clock: Clock,
) : UserSongRepository {

    private val scope = UserScope(activeUser)

    override fun all(
        sortedBy: List<PlaylistSongSort>,
        reversed: Boolean,
        origins: Set<Origin>,
        excluded: Set<Origin>,
        disliked: Requirement,
        query: String,
    ): Flow<PagingData<UserSongView>> =
        paged(
            libraryOrder(sortedBy, reversed),
            filter = librarySearch(origins, excluded, query),
            // The play history only when the order reads it, it changes while a song plays
            tables = if (sortedBy.any { it.readsHistory })
                arrayOf("user_song_view", "playback_history")
            else
                arrayOf("user_song_view"),
            disliked = disliked,
        ) { it.bindSearch(query) }

    override suspend fun list(
        sortedBy: List<PlaylistSongSort>,
        reversed: Boolean,
        origins: Set<Origin>,
        excluded: Set<Origin>,
        disliked: Requirement,
        query: String,
    ) = listed(
        libraryOrder(sortedBy, reversed),
        filter = librarySearch(origins, excluded, query),
        disliked = disliked,
    ) { it.bindSearch(query) }

    override fun observeList(
        sortedBy: List<PlaylistSongSort>,
        reversed: Boolean,
        origins: Set<Origin>,
        excluded: Set<Origin>,
        disliked: Requirement,
        query: String,
    ): Flow<List<UserSongView>> =
        scope.observe(emptyList()) { userId ->
            val raw = query(
                userId,
                libraryOrder(sortedBy, reversed),
                filter = librarySearch(origins, excluded, query),
                bind = { it.bindSearch(query) },
                disliked = disliked,
            )
            val rows = if (sortedBy.any { it.readsHistory })
                userSongDao.observeListByHistory(raw)
            else
                userSongDao.observeList(raw)
            rows.map { list -> list.map(UserSongViewEntity::toModel) }
        }

    /** The origins' condition, then [withSearch]'s. */
    private fun librarySearch(origins: Set<Origin>, excluded: Set<Origin>, query: String) =
        withSearch(originFilter(origins, excluded), query)

    /** [OF_PLAYLIST], the origins' condition, then [withSearch]'s at ?3. */
    private fun playlistSearch(origins: Set<Origin>, excluded: Set<Origin>, query: String) =
        withSearch("$OF_PLAYLIST ${originFilter(origins, excluded)}", query, index = 3)

    /**
     * [filter], then [searchClause] at [index] unless [query] is blank, bound by [bindSearch].
     */
    private fun withSearch(filter: String, query: String, index: Int = 2) =
        if (query.isBlank())
            filter
        else
            "$filter ${searchClause(index)}"


    // A like is a time, a dislike is negative
    override fun liked(
        sortedBy: List<PlaylistSongSort>,
        reversed: Boolean,
        origins: Set<Origin>,
        excluded: Set<Origin>,
        query: String,
    ): Flow<PagingData<UserSongView>> =
        paged(
            libraryOrder(sortedBy, reversed),
            filter = withSearch("AND liked_at >= 0 ${originFilter(origins, excluded)}", query),
            tables = if (sortedBy.any { it.readsHistory })
                arrayOf("user_song_view", "playback_history")
            else
                arrayOf("user_song_view"),
        ) { it.bindSearch(query) }

    override fun likedOrigins(): Flow<Set<Origin>> =
        scope.observe(emptySet()) { userId ->
            userSongDao.likedOrigins(userId).map { it.toSet() }
        }.distinctUntilChanged()

    override fun search(query: String, order: SortOrder<UserSongSort>) =
        paged(order.toOrderBy(), filter = searchClause(2)) {
            it.bindText(2, containsPattern(query))
        }

    override suspend fun listSearch(query: String, order: SortOrder<UserSongSort>) =
        listed(order.toOrderBy(), filter = searchClause(2)) {
            it.bindText(2, containsPattern(query))
        }

    override fun ofAlbum(albumId: String, order: SortOrder<UserSongSort>) =
        paged(order.toOrderBy(), filter = OF_ALBUM) { it.bindText(2, albumId) }

    override suspend fun listOfAlbum(albumId: String, order: SortOrder<UserSongSort>) =
        listed(order.toOrderBy(), filter = OF_ALBUM) { it.bindText(2, albumId) }

    override fun ofArtist(artistId: String, order: SortOrder<UserSongSort>) =
        paged(order.toOrderBy(), filter = OF_ARTIST) { it.bindText(2, artistId) }

    override suspend fun listOfArtist(artistId: String, order: SortOrder<UserSongSort>) =
        listed(order.toOrderBy(), filter = OF_ARTIST) { it.bindText(2, artistId) }

    // The playlist's songs and their order are in song_playlist_map, the view doesn't read it
    // ?2 is the playlist, the search's pattern comes after it
    override fun ofPlaylist(
        playlistId: Long,
        sortedBy: List<PlaylistSongSort>,
        reversed: Boolean,
        query: String,
        origins: Set<Origin>,
        excluded: Set<Origin>,
        disliked: Requirement,
    ) = paged(
        playlistOrder(sortedBy, reversed),
        filter = playlistSearch(origins, excluded, query),
        // The play history only when the order reads it, it changes while a song plays
        tables = if (sortedBy.any { it.readsHistory })
            arrayOf("user_song_view", "song_playlist_map", "playback_history")
        else
            arrayOf("user_song_view", "song_playlist_map"),
        disliked = disliked,
    ) {
        it.bindLong(2, playlistId)
        it.bindSearch(query, index = 3)
    }

    override suspend fun listOfPlaylist(
        playlistId: Long,
        sortedBy: List<PlaylistSongSort>,
        reversed: Boolean,
        query: String,
        origins: Set<Origin>,
        excluded: Set<Origin>,
        disliked: Requirement,
    ) = listed(
        playlistOrder(sortedBy, reversed),
        filter = playlistSearch(origins, excluded, query),
        disliked = disliked,
    ) {
        it.bindLong(2, playlistId)
        it.bindSearch(query, index = 3)
    }

    override fun observeListOfPlaylist(
        playlistId: Long,
        sortedBy: List<PlaylistSongSort>,
        reversed: Boolean,
        query: String,
        origins: Set<Origin>,
        excluded: Set<Origin>,
        disliked: Requirement,
    ): Flow<List<UserSongView>> =
        scope.observe(emptyList()) { userId ->
            val raw = query(
                userId,
                playlistOrder(sortedBy, reversed),
                filter = playlistSearch(origins, excluded, query),
                bind = {
                    it.bindLong(2, playlistId)
                    it.bindSearch(query, index = 3)
                },
                disliked = disliked,
            )
            val rows = if (sortedBy.any { it.readsHistory })
                userSongDao.observeListOfPlaylistByHistory(raw)
            else
                userSongDao.observeListOfPlaylist(raw)
            rows.map { list -> list.map(UserSongViewEntity::toModel) }
        }

    override fun playlistOrigins(playlistId: Long): Flow<Set<Origin>> =
        scope.observe(emptySet()) { userId ->
            userSongDao.playlistOrigins(userId, playlistId).map { it.toSet() }
        }.distinctUntilChanged()

    override fun origins(): Flow<Set<Origin>> =
        scope.observe(emptySet()) { userId -> userSongDao.origins(userId).map { it.toSet() } }

    override fun dislikedIds(): Flow<Set<String>> =
        scope.observe(emptySet()) { userId ->
            userSongDao.dislikedIds(userId).map { it.toSet() }
        }.distinctUntilChanged()

    override suspend fun listDislikedIds(): Set<String> =
        userSongDao.listDislikedIds(scope.awaitId()).toSet()

    override fun observeLiked(
        sortedBy: List<PlaylistSongSort>,
        reversed: Boolean,
        origins: Set<Origin>,
        excluded: Set<Origin>,
    ): Flow<List<UserSongView>> =
        scope.observe(emptyList()) { userId ->
            val raw = query(
                userId,
                libraryOrder(sortedBy, reversed),
                filter = "AND liked_at >= 0 ${originFilter(origins, excluded)}",
                bind = {},
            )
            val rows = if (sortedBy.any { it.readsHistory })
                userSongDao.observeListByHistory(raw)
            else
                userSongDao.observeList(raw)
            rows.map { list -> list.map(UserSongViewEntity::toModel) }
        }

    override fun clips(): Flow<Map<String, SongClip>?> =
        scope.observe<Map<String, SongClip>?>(null) { userId ->
            userSongDao.clips(userId)
                .map<List<SongClipRow>, Map<String, SongClip>?> { rows ->
                    rows.associate {
                        it.songId to SongClip(it.startMs?.milliseconds, it.endMs?.milliseconds)
                    }
                }
                // Never another user's while this one's are read
                .onStart { emit(null) }
        }.distinctUntilChanged()

    override fun disliked(
        origins: Set<Origin>,
        sortedBy: List<PlaylistSongSort>,
        reversed: Boolean,
        excluded: Set<Origin>,
        query: String,
    ): Flow<PagingData<DislikedSong>> =
        scope.observe(PagingData.empty()) { userId ->
            database.pagedFlow(DislikedSongRow::toModel, "user_song_view") {
                userSongDao.pagedDisliked(
                    RoomRawQuery(
                        sql = """
                            $DISLIKED ${librarySearch(origins, excluded, query)}
                            ${
                            libraryOrder(
                                sortedBy,
                                reversed,
                                DISLIKED_AT_COLUMN,
                                noHistory = true
                            )
                        }
                        """.trimIndent(),
                        onBindStatement = {
                            it.bindText(1, userId)
                            it.bindSearch(query)
                        },
                    )
                )
            }
        }

    override fun observeDisliked(
        origins: Set<Origin>,
        sortedBy: List<PlaylistSongSort>,
        reversed: Boolean,
        excluded: Set<Origin>,
    ): Flow<List<DislikedSong>> =
        scope.observe(emptyList()) { userId ->
            userSongDao.observeDisliked(
                RoomRawQuery(
                    sql = """
                        $DISLIKED ${librarySearch(origins, excluded, "")}
                        ${libraryOrder(sortedBy, reversed, DISLIKED_AT_COLUMN, noHistory = true)}
                    """.trimIndent(),
                    onBindStatement = { it.bindText(1, userId) },
                )
            ).map { rows -> rows.map(DislikedSongRow::toModel) }
        }

    override fun dislikedOrigins(): Flow<Set<Origin>> =
        scope.observe(emptySet()) { userId ->
            userSongDao.dislikedOrigins(userId).map { it.toSet() }
        }.distinctUntilChanged()

    override suspend fun listLiked(
        origins: Set<Origin>,
        excluded: Set<Origin>,
        query: String,
    ): List<UserSongView> =
        listed(
            orderBy = "",
            filter = withSearch("AND liked_at >= 0 ${originFilter(origins, excluded)}", query),
        ) { it.bindSearch(query) }

    override suspend fun listDisliked(
        origins: Set<Origin>,
        excluded: Set<Origin>,
        query: String,
    ): List<UserSongView> =
        listed(
            orderBy = "",
            filter = withSearch("AND liked_at < 0 ${originFilter(origins, excluded)}", query),
            disliked = Requirement.NEUTRAL,
        ) { it.bindSearch(query) }

    /**
     * The user's songs that [filter] keeps, disliked ones are always left out.
     *
     * @param orderBy the `ORDER BY` clause with a unique column last, it can use the values of
     * [filter]
     * @param filter extra conditions after the user's, its `?` start at position 2
     * @param tables what the query reads, a change in them loads the list again
     * @param bind binds the values of [filter]
     */
    private fun paged(
        orderBy: String,
        filter: String,
        tables: Array<String> = arrayOf("user_song_view"),
        disliked: Requirement = Requirement.MUST_NOT_HAVE,
        bind: (SQLiteStatement) -> Unit = {},
    ): Flow<PagingData<UserSongView>> =
        scope.observe(PagingData.empty()) { userId ->
            database.pagedFlow(UserSongViewEntity::toModel, *tables) {
                userSongDao.paged(query(userId, orderBy, filter, bind, disliked))
            }
        }

    /** Like [paged], every song at once. */
    private suspend fun listed(
        orderBy: String,
        filter: String,
        disliked: Requirement = Requirement.MUST_NOT_HAVE,
        bind: (SQLiteStatement) -> Unit = {},
    ): List<UserSongView> =
        userSongDao.list(query(scope.awaitId(), orderBy, filter, bind, disliked))
            .map(UserSongViewEntity::toModel)

    /** @param disliked whether the disliked songs show, which no list does unless asked */
    private fun query(
        userId: String,
        orderBy: String,
        filter: String,
        bind: (SQLiteStatement) -> Unit,
        disliked: Requirement = Requirement.MUST_NOT_HAVE,
    ) = RoomRawQuery(
        sql = """
            SELECT * FROM user_song_view WHERE user_id = ?
            ${dislikedFilter(disliked)} $filter $orderBy
        """.trimIndent(),
        onBindStatement = {
            it.bindText(1, userId)
            bind(it)
        },
    )

    private fun dislikedFilter(disliked: Requirement) = when (disliked) {
        Requirement.NEUTRAL -> ""
        Requirement.MUST_HAVE -> ONLY_DISLIKED
        Requirement.MUST_NOT_HAVE -> NOT_DISLIKED
    }

    override fun find(songId: String): Flow<UserSongView?> =
        scope.observe(null) { userId ->
            userSongDao.find(userId, songId).map { it?.toModel() }
        }

    override suspend fun musicBrainzId(songId: String): String? =
        userSongDao.musicBrainzId(scope.requireId(), songId)

    override suspend fun setMusicBrainzId(songId: String, musicBrainzId: String): Boolean =
        userSongDao.setMusicBrainzId(scope.requireId(), songId, musicBrainzId, clock.now()) > 0

    override suspend fun similar(songId: String, limit: Int): List<UserSongView> {
        val userId = scope.awaitId()
        return userSongDao.list(
            RoomRawQuery(
                sql = SIMILAR,
                onBindStatement = {
                    it.bindText(1, userId)
                    it.bindText(2, songId)
                    it.bindLong(3, limit.toLong())
                },
            )
        ).map(UserSongViewEntity::toModel)
    }

    override suspend fun save(song: UserSong) {
        val userId = scope.requireId()
        val now = clock.now()
        val createdAt = userSongDao.get(userId, song.songId)?.createdAt ?: now
        userSongDao.upsert(song.toEntity(userId, createdAt, now))
    }

    override suspend fun own(songId: String): UserSong? =
        userSongDao.get(scope.requireId(), songId)?.toModel()

    override suspend fun update(songId: String, transform: (UserSong) -> UserSong) {
        val userId = scope.requireId()
        database.inTransaction {
            val current = userSongDao.get(userId, songId)
            val updated = transform(current?.toModel() ?: UserSong(songId))
            require(updated.songId == songId) { "The song of a library entry cannot be changed" }

            val now = clock.now()
            userSongDao.upsert(updated.toEntity(userId, current?.createdAt ?: now, now))
        }
    }

    override suspend fun remove(songId: String) =
        userSongDao.delete(scope.requireId(), songId)

    override suspend fun forgetThumbnail(thumbnail: Uri, songId: String?) =
        database.inTransaction {
            userSongDao.deleteKeepingOnly(thumbnail, songId)
            userSongDao.clearThumbnail(thumbnail, songId, clock.now())
        }

    override suspend fun fileThumbnails(): List<Uri> = userSongDao.fileThumbnails()

    override fun downloadedIds(): Flow<Set<String>> =
        scope.observe(emptySet()) { userId ->
            userSongDao.downloadedIds(userId).map { it.toSet() }
        }.distinctUntilChanged()

    override fun downloaded(newestFirst: Boolean): Flow<List<DownloadedSong>> =
        scope.observe(emptyList()) { userId ->
            userSongDao.observeDownloaded(
                RoomRawQuery(
                    sql = """
                        $DOWNLOADED ORDER BY downloaded_at
                        ${if (newestFirst) "DESC" else "ASC"}, v.song_id
                    """.trimIndent(),
                    onBindStatement = { it.bindText(1, userId) },
                )
            ).map { rows -> rows.map(DownloadedSongRow::toModel) }
        }

    override suspend fun downloadedByAnyone(): Set<String> =
        userSongDao.downloadedByAnyone().toSet()

    override suspend fun inAnyLibrary(songIds: Collection<String>): List<UserSongView> =
        songIds.distinct().chunked(ID_CHUNK).flatMap { userSongDao.inAnyLibrary(it) }
            .map { it.toModel() }

    override suspend fun markDownloadedForEveryUser(songIds: Collection<String>) {
        val now = clock.now()
        database.inTransaction {
            songIds.distinct().chunked(ID_CHUNK).forEach { userSongDao.markDownloaded(it, now) }
        }
    }

    override suspend fun forgetDownload(songId: String, thumbnail: Uri?, everyUser: Boolean) {
        val userId = if (everyUser) null else scope.requireId()
        database.inTransaction {
            userSongDao.deleteKeepingOnlyDownload(songId, userId, thumbnail)
            userSongDao.clearDownload(songId, userId, thumbnail, clock.now())
        }
    }

    override suspend fun updateDownloaders(songId: String, transform: (UserSong) -> UserSong) =
        database.inTransaction {
            val now = clock.now()
            userSongDao.downloaders(songId).forEach { current ->
                val updated = transform(current.toModel())
                require(updated.songId == songId) { "The song of a library entry cannot be changed" }
                userSongDao.upsert(updated.toEntity(current.userId, current.createdAt, now))
            }
        }

    override suspend fun moveInAlbum(albumId: String, songId: String, after: String?) {
        val userId = scope.requireId()
        database.inTransaction {
            // Ids, not indices: the view leaves out songs that aren't in the library. Hidden
            // disliked songs are numbered too, they keep their place for when they come back
            val order = userSongDao.list(
                query(
                    userId,
                    SortOrder(UserSongSort.ALBUM_POSITION).toOrderBy(),
                    OF_ALBUM,
                    bind = { it.bindText(2, albumId) },
                    disliked = Requirement.NEUTRAL,
                )
            ).map { it.songId }.toMutableList()
            val from = order.indexOf(songId)
            require(from >= 0) { "Song $songId isn't on album $albumId" }
            order.removeAt(from)
            val to = if (after == null) 0 else order.indexOf(after) + 1
            require(to > 0 || after == null) { "Song $after isn't on album $albumId" }
            order.add(to, songId)

            // Every song gets the user's own position, so the shared ones no longer mix in
            val rows = userSongDao.onAlbum(userId, albumId).associateBy { it.songId }
            val now = clock.now()
            val changed = order.mapIndexedNotNull { index, id ->
                rows[id]?.takeIf { it.albumPosition != index }
                    ?.copy(albumPosition = index, updatedAt = now)
            }
            userSongDao.upsertAll(changed)
        }
    }

    override suspend fun resetAlbumOrder(albumId: String): Map<String, Int> {
        val userId = scope.requireId()
        return database.inTransaction {
            val positions = userSongDao.onAlbum(userId, albumId)
                .mapNotNull { row -> row.albumPosition?.let { row.songId to it } }
                .toMap()
            userSongDao.clearAlbumPositions(userId, albumId, clock.now())
            positions
        }
    }

    override suspend fun restoreAlbumOrder(albumId: String, positions: Map<String, Int>) {
        if (positions.isEmpty()) return
        val userId = scope.requireId()
        database.inTransaction {
            val now = clock.now()
            val changed = userSongDao.onAlbum(userId, albumId).mapNotNull { row ->
                positions[row.songId]?.takeIf { it != row.albumPosition }
                    ?.let { row.copy(albumPosition = it, updatedAt = now) }
            }
            userSongDao.upsertAll(changed)
        }
    }

    private companion object {

        /** Plays this close to each other, in milliseconds, were part of one listening session. */
        const val SESSION_MS = 30 * 60 * 1000

        /** Ids bound in one query, far under SQLite's limit. */
        const val ID_CHUNK = 500

        // ?1 user, ?2 seed song, ?3 limit
        const val SIMILAR = """
            SELECT v.* FROM user_song_view v
            WHERE v.user_id = ?1
              AND v.song_id != ?2
              AND v.origin = (SELECT origin FROM song WHERE id = ?2)
              AND (v.liked_at IS NULL OR v.liked_at >= 0)
            ORDER BY (
                3 * (SELECT COUNT(*) FROM song_artist_map a
                     JOIN song_artist_map b ON b.artist_id = a.artist_id
                     WHERE a.song_id = ?2 AND b.song_id = v.song_id)
                + 2 * (SELECT COUNT(*) FROM song_playlist_map a
                       JOIN song_playlist_map b ON b.playlist_id = a.playlist_id
                       JOIN user_playlist p ON p.playlist_id = a.playlist_id
                       WHERE a.song_id = ?2 AND b.song_id = v.song_id AND p.user_id = ?1)
                + 2 * MIN(5, (SELECT COUNT(*) FROM playback_history s
                              JOIN playback_history h ON h.user_id = s.user_id
                                  AND h.song_id = v.song_id
                                  AND h.created_at BETWEEN s.created_at - $SESSION_MS
                                                       AND s.created_at + $SESSION_MS
                              WHERE s.user_id = ?1 AND s.song_id = ?2))
                + CASE WHEN v.album_id IS NOT NULL
                        AND v.album_id = (SELECT album_id FROM song WHERE id = ?2)
                       THEN 1 ELSE 0 END
                + CASE WHEN v.liked_at >= 0 THEN 1 ELSE 0 END
            ) DESC, RANDOM()
            LIMIT ?3
        """

        // A like is a time, a dislike its time made negative
        const val NOT_DISLIKED = "AND (liked_at IS NULL OR liked_at >= 0)"
        const val ONLY_DISLIKED = "AND liked_at < 0"

        // ?1 user; a dislike is the time it was made, made negative
        const val DISLIKED = """
            SELECT *, -liked_at AS disliked_at FROM user_song_view
            WHERE user_id = ?1 AND liked_at < 0
        """

        // ?1 user; the view has no download time, the user's row has
        const val DOWNLOADED = """
            SELECT v.*, us.downloaded_at AS downloaded_at FROM user_song_view v
            JOIN user_song us ON us.user_id = v.user_id AND us.song_id = v.song_id
            WHERE v.user_id = ?1 AND us.downloaded_at IS NOT NULL
        """

        // ?2 is the pattern of what is searched
        /** Keeps the songs whose title, artists or album match the pattern at `?[index]`. */
        fun searchClause(index: Int) = """
            AND (name LIKE ?$index ESCAPE '\' OR artists LIKE ?$index ESCAPE '\'
            OR album_name LIKE ?$index ESCAPE '\')
        """

        const val OF_ALBUM = "AND album_id = ?"
        const val OF_ARTIST =
            "AND song_id IN (SELECT song_id FROM song_artist_map WHERE artist_id = ?)"
        const val OF_PLAYLIST =
            "AND song_id IN (SELECT song_id FROM song_playlist_map WHERE playlist_id = ?)"

        // ?2 is the playlist of OF_PLAYLIST. A song is once in a playlist, its row is found by both
        const val PLAYLIST_ROW = """
            FROM song_playlist_map m
            WHERE m.playlist_id = ?2 AND m.song_id = user_song_view.song_id
        """

        // What the user listened to the song, in seconds; the view's `user_id` is the active user
        const val HISTORY_ROW = """
            FROM playback_history h
            WHERE h.user_id = user_song_view.user_id AND h.song_id = user_song_view.song_id
        """

        private fun columnOf(sort: PlaylistSongSort, likedColumn: String = "liked_at"): String =
            when (sort) {
            PlaylistSongSort.POSITION -> "(SELECT m.position $PLAYLIST_ROW)"
            PlaylistSongSort.NAME -> "name COLLATE NOCASE"
            PlaylistSongSort.ARTISTS -> "artists COLLATE NOCASE"
            PlaylistSongSort.ALBUM -> "album_name COLLATE NOCASE"
            PlaylistSongSort.ALBUM_POSITION -> "album_position"
            PlaylistSongSort.DURATION -> "duration"
            PlaylistSongSort.EXPLICIT -> "is_explicit"
            PlaylistSongSort.ORIGIN -> "origin COLLATE NOCASE"
                PlaylistSongSort.LIKED_AT -> likedColumn
            PlaylistSongSort.TOTAL_PLAY_TIME ->
                "(SELECT COALESCE(SUM(h.time_spent), 0) $HISTORY_ROW)"
            // As Statistics counts a listen, see StatisticsRepositoryImpl.perSong
            PlaylistSongSort.RELATIVE_PLAY_TIME -> """
                (SELECT COALESCE(CASE WHEN user_song_view.duration > 0
                THEN SUM(h.time_spent) * 1.0 / user_song_view.duration
                ELSE COUNT(*) * 1.0 END, 0) $HISTORY_ROW)
            """.trimIndent()
        }

        /**
         * The `ORDER BY` of a playlist's songs: by the first of [sortedBy], the songs that tie by
         * the second, and so on, the playlist's own order when it is empty. Each runs the other
         * way when [reversed]. The songs still tied come in the order they were added to the
         * playlist (the row's id, which a move leaves as it was), turning around with [reversed]
         * as well.
         */
        fun playlistOrder(sortedBy: List<PlaylistSongSort>, reversed: Boolean): String {
            val way = if (reversed) "DESC" else "ASC"
            val columns = sortedBy.ifEmpty { listOf(PlaylistSongSort.POSITION) }
                .joinToString(", ") { "${columnOf(it)} $way NULLS LAST" }
            return "ORDER BY $columns, (SELECT m.rowid $PLAYLIST_ROW) $way"
        }

        /**
         * The `ORDER BY` of the library's songs: by the first of [sortedBy], the songs that tie by
         * the second, and so on, then by title; by title alone when it is empty. Each runs the
         * other way when [reversed]. [PlaylistSongSort.POSITION] has no place outside a playlist.
         * [likedColumn] is what [PlaylistSongSort.LIKED_AT] reads, [noHistory] leaves out the
         * fields that read the play history.
         */
        fun libraryOrder(
            sortedBy: List<PlaylistSongSort>,
            reversed: Boolean,
            likedColumn: String = "liked_at",
            noHistory: Boolean = false,
        ): String {
            val fields = sortedBy
                .filter { it != PlaylistSongSort.POSITION && !(noHistory && it.readsHistory) }
                .ifEmpty { listOf(PlaylistSongSort.NAME) }
            // The title breaks ties unless it is among them
            val columns =
                (fields + PlaylistSongSort.NAME).distinct().map { columnOf(it, likedColumn) }
            return multiOrderBy(columns, reversed, "song_id")
        }

        // What a dislike's time is called in DISLIKED, a like's time made negative
        const val DISLIKED_AT_COLUMN = "disliked_at"

        fun SortOrder<UserSongSort>.toOrderBy() = toOrderBy("song_id")
    }
}
