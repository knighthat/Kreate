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
import me.knighthat.kreate3.database.model.Artist
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.database.model.UserArtist
import me.knighthat.kreate3.database.model.UserArtistView
import me.knighthat.kreate3.database.paging.SortDirection
import me.knighthat.kreate3.database.paging.SortOrder
import me.knighthat.kreate3.database.paging.UserArtistSort
import me.knighthat.kreate3.model.ArtistListSort
import me.knighthat.kreate3.model.Origin

/**
 * The artists the active user keeps in their library, as the user sees them: the user's own
 * value when set, the shared one otherwise. Only the active user's data is touched,
 * the shared artist lives in [ArtistRepository].
 */
interface UserArtistRepository {

    /**
     * Every artist in the library, a page at a time. Pages load as the list is read,
     * and the list follows changes in the database.
     *
     * @param origins only the artists from these, every artist when empty
     * @param excluded never the artists from these, even when in [origins]
     * @param followed whether the artists show by the user following them
     * @param query only the artists whose name contains it, every one when blank
     * @param sortedBy what the artists are sorted by, the first before the second and so on, then
     * by name; by name alone when empty. The play time field reads the play history, and the page
     * then also follows its changes
     * @param reversed the order from its end
     */
    fun all(
        sortedBy: List<ArtistListSort> = emptyList(),
        reversed: Boolean = false,
        origins: Set<Origin> = emptySet(),
        followed: Requirement = Requirement.NEUTRAL,
        excluded: Set<Origin> = emptySet(),
        query: String = "",
    ): Flow<PagingData<UserArtistView>>

    /**
     * Every artist in the library right now, all at once, in the order [all] shows them.
     *
     * @param origins only the artists from these, every artist when empty
     * @param excluded never the artists from these, even when in [origins]
     */
    suspend fun list(
        order: SortOrder<UserArtistSort> = SortOrder(UserArtistSort.NAME),
        origins: Set<Origin> = emptySet(),
        excluded: Set<Origin> = emptySet(),
    ): List<UserArtistView>

    /**
     * The artists [all] shows without a search, all at once. It follows changes in the database.
     *
     * @param origins only the artists from these, every artist when empty
     * @param excluded never the artists from these, even when in [origins]
     * @param followed whether the artists show by the user's follow
     */
    fun observeList(
        sortedBy: List<ArtistListSort> = emptyList(),
        reversed: Boolean = false,
        origins: Set<Origin> = emptySet(),
        followed: Requirement = Requirement.NEUTRAL,
        excluded: Set<Origin> = emptySet(),
    ): Flow<List<UserArtistView>>

    /**
     * How many artists [all] has right now.
     *
     * @param origins only the artists from these, every artist when empty
     * @param excluded never the artists from these, even when in [origins]
     * @param followed whether the artists show by the user following them
     * @param query only the artists whose name contains it, every one when blank
     */
    suspend fun count(
        origins: Set<Origin> = emptySet(),
        followed: Requirement = Requirement.NEUTRAL,
        excluded: Set<Origin> = emptySet(),
        query: String = "",
    ): Int

    /**
     * The origins the library has artists from. It follows changes in the database.
     */
    fun origins(): Flow<Set<Origin>>

    /**
     * One artist of the library picked at random, `null` when there is none.
     *
     * @param origins only the artists from these, every artist when empty
     * @param excluded never the artists from these, even when in [origins]
     * @param followed whether the artists show by the user following them
     * @param query only the artists whose name contains it, every one when blank
     */
    suspend fun random(
        origins: Set<Origin> = emptySet(),
        followed: Requirement = Requirement.NEUTRAL,
        excluded: Set<Origin> = emptySet(),
        query: String = "",
    ): UserArtistView?

    /**
     * Artists the user follows, a page at a time. Newest follow first unless [order] says otherwise.
     */
    fun followed(
        order: SortOrder<UserArtistSort> = SortOrder(
            UserArtistSort.FOLLOW_SINCE,
            SortDirection.DESCENDING
        ),
    ): Flow<PagingData<UserArtistView>>

    /**
     * Artists of the library whose name contains [query], a page at a time.
     */
    fun search(
        query: String,
        order: SortOrder<UserArtistSort> = SortOrder(UserArtistSort.NAME),
    ): Flow<PagingData<UserArtistView>>

    /** Every artist [search] finds right now, all at once. */
    suspend fun listSearch(
        query: String,
        order: SortOrder<UserArtistSort> = SortOrder(UserArtistSort.NAME),
    ): List<UserArtistView>

    fun find(artistId: String): Flow<UserArtistView?>

    /**
     * What the active user keeps of their own about the artist, as stored: the values they changed, `null` for the others.
     * `null` when the artist isn't in the library.
     */
    suspend fun own(artistId: String): UserArtist?

    /**
     * Adds to the library, or replaces the entry. The [Artist] must be saved first.
     * Use [update] to change a few fields.
     */
    suspend fun save(artist: UserArtist)

    /**
     * Changes what the active user keeps about the artist, only what [transform] changes is replaced.
     * [transform] starts from an empty [UserArtist] when the artist isn't in the library yet, which adds it.
     * The [Artist] must be saved first.
     *
     * @throws IllegalArgumentException when [transform] changes the artist id
     */
    suspend fun update(artistId: String, transform: (UserArtist) -> UserArtist)

    /**
     * Makes the follows of the stored artists from [origin] what the source says: an artist it lists
     * becomes followed (now) unless they already are, one it doesn't list is unfollowed, and the
     * row goes when it held nothing else, see [removeIfEmpty]. A listed artist that was disliked
     * becomes followed, a disliked one the source doesn't list stays disliked. Artists that aren't
     * stored are not added.
     *
     * @param followed the ids of the artists the source lists as followed
     * @param complete whether [followed] is every one, when `false` nobody is unfollowed
     */
    suspend fun syncFollows(origin: Origin, followed: Set<String>, complete: Boolean = true)

    /**
     * Applies a follow the source just took, or took away, to the stored row of [artistId]: the
     * same as [syncFollows] for one artist, without asking the source for its list, which may not
     * show the change yet. Nothing when the artist isn't in the library.
     */
    suspend fun syncFollow(artistId: String, followed: Boolean)

    /**
     * Removes the artist from the library. The shared artist stays.
     */
    suspend fun remove(artistId: String)

    /**
     * Removes the artist from the library when the user keeps nothing about them: no follow or
     * dislike and none of their own values. An artist of the device stays, they are in the
     * library for their songs. The shared artist stays.
     *
     * @return whether they were removed
     */
    suspend fun removeIfEmpty(artistId: String): Boolean
}
