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
package me.knighthat.kreate3.ui.screen.home

import androidx.media3.common.MediaItem
import me.knighthat.kreate3.model.AlbumListSort
import me.knighthat.kreate3.model.ArtistListSort
import me.knighthat.kreate3.model.PlaylistListSort
import me.knighthat.kreate3.ui.component.EXTRA_IS_MONTHLY
import me.knighthat.kreate3.ui.component.isExplicit
import me.knighthat.kreate3.ui.component.origin

/**
 * What of an item decides where it goes for one sort field, `null` for an item without it. Text is
 * in lower case, it is compared without regard to case.
 */
internal typealias SortKey = (MediaItem) -> Comparable<*>?

/**
 * The [items] of a tab as they are listed for [order], a description of the sort and direction
 * they were put in. A screen jumps to the top when the order changes, which it sees when the list
 * made for the new one arrives.
 */
data class SortedItems(val items: List<MediaItem>, val order: String)

/** Key of an item in a list of stored and live items: the same item is never in it twice. */
val MediaItem.listKey: String
    get() = "${origin?.name}:$mediaId"

private val MediaItem.titleKey: String
    get() = mediaMetadata.title?.toString().orEmpty().lowercase()

private val MediaItem.originKey: String?
    get() = origin?.name?.lowercase()

/** What a live album shows of the fields of [AlbumListSort], the others are the database's. */
internal fun AlbumListSort.liveKey(): SortKey? = when (this) {
    AlbumListSort.NAME -> { it -> it.titleKey }
    AlbumListSort.ARTISTS -> { it -> it.mediaMetadata.artist?.toString()?.lowercase() }
    AlbumListSort.YEAR -> { it -> it.mediaMetadata.releaseYear }
    AlbumListSort.SONG_COUNT -> { it -> it.mediaMetadata.totalTrackCount }
    AlbumListSort.EXPLICIT -> { it -> it.isExplicit }
    AlbumListSort.ORIGIN -> { it -> it.originKey }
    AlbumListSort.BOOKMARKED_AT, AlbumListSort.TOTAL_PLAY_TIME -> null
}

/** What a live artist shows of the fields of [ArtistListSort], the others are the database's. */
internal fun ArtistListSort.liveKey(): SortKey? = when (this) {
    ArtistListSort.NAME -> { it -> it.titleKey }
    ArtistListSort.ORIGIN -> { it -> it.originKey }
    ArtistListSort.SONG_COUNT, ArtistListSort.FOLLOW_SINCE, ArtistListSort.TOTAL_PLAY_TIME -> null
}

/** What a live playlist shows of the fields of [PlaylistListSort], the others are the database's. */
internal fun PlaylistListSort.liveKey(): SortKey? = when (this) {
    PlaylistListSort.NAME -> { it -> it.titleKey }
    PlaylistListSort.ORIGIN -> { it -> it.originKey }
    PlaylistListSort.MONTHLY -> { it -> it.mediaMetadata.extras?.getBoolean(EXTRA_IS_MONTHLY) == true }
    PlaylistListSort.CREATED_AT, PlaylistListSort.UPDATED_AT, PlaylistListSort.SONG_COUNT -> null
}

/**
 * The [stored] items, which come in the database's order, and the [live] ones of the sources as one
 * list in the order of [sortedBy], the first field before the second and so on, then by name.
 *
 * A live item has only what its source tells: a field it lacks ([keys] gives `null`, like the play
 * time or a date) puts the stored ones before it, and a value that's missing goes last, whichever
 * way the list runs. Stored items keep their order among themselves; the live ones that are in
 * [stored] too are dropped.
 *
 * @param keys the [SortKey] of a field, `null` when a live item can't tell it
 * @param first the ids of the stored items that come first whatever the sort (pinned playlists)
 */
internal fun <T : Enum<T>> mergeLive(
    stored: List<MediaItem>,
    live: List<MediaItem>,
    sortedBy: List<T>,
    reversed: Boolean,
    keys: (T) -> SortKey?,
    name: T,
    first: Set<String> = emptySet(),
): List<MediaItem> {
    if (live.isEmpty()) return stored

    val have = stored.mapTo(HashSet()) { it.listKey }
    val fresh = live.filter { it.listKey !in have }
    if (fresh.isEmpty()) return stored

    val fields = (sortedBy + name).distinct().map(keys)

    // The result of comparing two values, 0 when they tie; a missing one goes last
    fun compare(a: Comparable<*>?, b: Comparable<*>?): Int = when {
        a == null && b == null -> 0
        a == null -> 1
        b == null -> -1
        else -> {
            @Suppress("UNCHECKED_CAST")
            val c = (a as Comparable<Any>).compareTo(b)
            if (reversed) -c else c
        }
    }

    val liveOrder = Comparator<MediaItem> { a, b ->
        for (key in fields) {
            if (key == null) continue
            val c = compare(key(a), key(b))
            if (c != 0) return@Comparator c
        }
        a.mediaId.compareTo(b.mediaId)
    }

    // A stored item against a live one
    fun storedFirst(a: MediaItem, b: MediaItem): Boolean {
        if (a.mediaId in first) return true
        for (key in fields) {
            if (key == null) return true
            val c = compare(key(a), key(b))
            if (c != 0) return c < 0
        }
        return true
    }

    val sortedLive = fresh.sortedWith(liveOrder)
    val result = ArrayList<MediaItem>(stored.size + sortedLive.size)
    var s = 0
    var l = 0
    while (s < stored.size && l < sortedLive.size) {
        if (storedFirst(stored[s], sortedLive[l]))
            result += stored[s++]
        else
            result += sortedLive[l++]
    }
    while (s < stored.size) result += stored[s++]
    while (l < sortedLive.size) result += sortedLive[l++]
    return result
}
