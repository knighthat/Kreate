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
import kotlinx.coroutines.flow.Flow
import me.knighthat.kreate3.database.model.Album
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.database.model.UserAlbum
import me.knighthat.kreate3.database.model.UserAlbumView
import me.knighthat.kreate3.database.paging.SortDirection
import me.knighthat.kreate3.database.paging.SortOrder
import me.knighthat.kreate3.database.paging.UserAlbumSort
import me.knighthat.kreate3.model.AlbumListSort
import me.knighthat.kreate3.model.Origin

/**
 * The albums the active user keeps in their library, as the user sees them: the user's own
 * value when set, the shared one otherwise. Only the active user's data is touched,
 * the shared album lives in [AlbumRepository].
 */
interface UserAlbumRepository {

    /**
     * Every album in the library, a page at a time. Pages load as the list is read,
     * and the list follows changes in the database.
     *
     * @param sortedBy what the albums are sorted by, the first before the second and so on, then
     * by title; by title alone when empty. The play time field reads the play history, and the
     * page then also follows its changes
     * @param reversed the order from its end
     * @param origins only the albums from these, every album when empty
     * @param excluded never the albums from these, even when in [origins]
     * @param bookmarked whether the albums show by the user's bookmark
     * @param query only the albums whose title or artists contain it, every one when blank
     */
    fun all(
        sortedBy: List<AlbumListSort> = emptyList(),
        reversed: Boolean = false,
        origins: Set<Origin> = emptySet(),
        bookmarked: Requirement = Requirement.NEUTRAL,
        excluded: Set<Origin> = emptySet(),
        query: String = "",
    ): Flow<PagingData<UserAlbumView>>

    /**
     * Every album in the library right now, all at once, in the order [all] shows them.
     *
     * @param origins only the albums from these, every album when empty
     * @param excluded never the albums from these, even when in [origins]
     */
    suspend fun list(
        order: SortOrder<UserAlbumSort> = SortOrder(UserAlbumSort.NAME),
        origins: Set<Origin> = emptySet(),
        excluded: Set<Origin> = emptySet(),
    ): List<UserAlbumView>

    /**
     * The albums [all] shows without a search, all at once. It follows changes in the database.
     *
     * @param origins only the albums from these, every album when empty
     * @param excluded never the albums from these, even when in [origins]
     * @param bookmarked whether the albums show by the user's bookmark
     */
    fun observeList(
        sortedBy: List<AlbumListSort> = emptyList(),
        reversed: Boolean = false,
        origins: Set<Origin> = emptySet(),
        bookmarked: Requirement = Requirement.NEUTRAL,
        excluded: Set<Origin> = emptySet(),
    ): Flow<List<UserAlbumView>>

    /**
     * How many albums [all] has right now.
     *
     * @param origins only the albums from these, every album when empty
     * @param excluded never the albums from these, even when in [origins]
     * @param bookmarked whether the albums show by the user's bookmark
     * @param query only the albums whose title or artists contain it, every one when blank
     */
    suspend fun count(
        origins: Set<Origin> = emptySet(),
        bookmarked: Requirement = Requirement.NEUTRAL,
        excluded: Set<Origin> = emptySet(),
        query: String = "",
    ): Int

    /**
     * The origins the library has albums from. It follows changes in the database.
     */
    fun origins(): Flow<Set<Origin>>

    /**
     * One album of the library picked at random, `null` when there is none.
     *
     * @param origins only the albums from these, every album when empty
     * @param excluded never the albums from these, even when in [origins]
     * @param bookmarked whether the albums show by the user's bookmark
     * @param query only the albums whose title or artists contain it, every one when blank
     */
    suspend fun random(
        origins: Set<Origin> = emptySet(),
        bookmarked: Requirement = Requirement.NEUTRAL,
        excluded: Set<Origin> = emptySet(),
        query: String = "",
    ): UserAlbumView?

    /**
     * Albums the user bookmarked, a page at a time. Newest bookmark first unless [order] says otherwise.
     */
    fun bookmarked(
        order: SortOrder<UserAlbumSort> = SortOrder(
            UserAlbumSort.BOOKMARKED_AT,
            SortDirection.DESCENDING
        ),
    ): Flow<PagingData<UserAlbumView>>

    /**
     * Albums of the library that have a song the artist is credited on, newest first, at most
     * [limit] of them. The list follows changes in the database.
     */
    fun ofArtist(artistId: String, limit: Int): Flow<List<UserAlbumView>>

    /**
     * Albums of the library whose title or artists contain [query], a page at a time.
     */
    fun search(
        query: String,
        order: SortOrder<UserAlbumSort> = SortOrder(UserAlbumSort.NAME),
    ): Flow<PagingData<UserAlbumView>>

    /** Every album [search] finds right now, all at once. */
    suspend fun listSearch(
        query: String,
        order: SortOrder<UserAlbumSort> = SortOrder(UserAlbumSort.NAME),
    ): List<UserAlbumView>

    fun find(albumId: String): Flow<UserAlbumView?>

    /**
     * What the active user keeps of their own about the album, as stored: the values they changed, `null` for the others.
     * `null` when the album isn't in the library.
     */
    suspend fun own(albumId: String): UserAlbum?

    /**
     * Adds to the library, or replaces the entry. The [Album] must be saved first.
     * Use [update] to change a few fields.
     */
    suspend fun save(album: UserAlbum)

    /**
     * Changes what the active user keeps about the album, only what [transform] changes is replaced.
     * [transform] starts from an empty [UserAlbum] when the album isn't in the library yet, which adds it.
     * The [Album] must be saved first.
     *
     * @throws IllegalArgumentException when [transform] changes the album id
     */
    suspend fun update(albumId: String, transform: (UserAlbum) -> UserAlbum)

    /**
     * Makes the bookmarks of the stored albums from [origin] what the source says: an album it lists
     * becomes bookmarked (now) unless it already is, one it doesn't list loses its bookmark, and
     * the row goes when it held nothing else, see [removeIfEmpty]. A listed album that
     * was disliked becomes bookmarked, a disliked one the source doesn't list stays disliked. Albums that
     * aren't stored are not added.
     *
     * @param bookmarked the ids of the albums the source lists as bookmarked
     * @param complete whether [bookmarked] is every one, when `false` nothing loses its bookmark
     */
    suspend fun syncBookmarks(origin: Origin, bookmarked: Set<String>, complete: Boolean = true)

    /**
     * Applies a bookmark the source just took, or took away, to the stored row of [albumId]: the
     * same as [syncBookmarks] for one album, without asking the source for its list, which may not
     * show the change yet. Nothing when the album isn't in the library.
     */
    suspend fun syncBookmark(albumId: String, bookmarked: Boolean)

    /**
     * Removes the album from the library. The shared album stays.
     */
    suspend fun remove(albumId: String)

    /**
     * Removes the album from the library when the user keeps nothing about it: no bookmark or
     * dislike and none of their own values. An album of the device stays, it is in the library
     * for its songs. The shared album stays.
     *
     * @return whether it was removed
     */
    suspend fun removeIfEmpty(albumId: String): Boolean
}
