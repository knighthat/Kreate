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

package me.knighthat.kreate3.ui.screen

import androidx.media3.common.MediaItem
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.download.KeptSongs
import me.knighthat.kreate3.download.SongDownloads
import me.knighthat.kreate3.download.SongStorage
import me.knighthat.kreate3.source.markedDisliked
import me.knighthat.kreate3.ui.component.CoverEditMode
import me.knighthat.kreate3.ui.component.matches
import me.knighthat.kreate3.ui.component.origin

/** What a list of songs can be filtered by, a chip each, see [SongFilters]. */
enum class SongTrait { DISLIKED, CACHED, DOWNLOADED }

/**
 * What a list of songs shows by, besides its sources and its search: disliked songs left out at
 * first, the rest neutral. The Songs tab and the playlist pages keep one each in their view model,
 * as long as the page is in the back stack.
 *
 * @property disliked whether the songs show by the user's dislike
 * @property cached whether they show by having a whole copy in the cache
 * @property downloaded whether they show by being downloaded; never [Requirement.MUST_HAVE]
 * together with [cached], no song is both
 */
data class SongFilters(
    val disliked: Requirement = Requirement.MUST_NOT_HAVE,
    val cached: Requirement = Requirement.NEUTRAL,
    val downloaded: Requirement = Requirement.NEUTRAL,
) {

    /** Whether the songs shown depend on where each is kept on the device. */
    val readsStorage: Boolean
        get() = cached != Requirement.NEUTRAL || downloaded != Requirement.NEUTRAL

    /** Whether [song] shows, where [storage] says each song is kept ([KeptSongs.songs]). */
    fun keeps(song: MediaItem, storage: Map<String, SongStorage>): Boolean {
        if (!readsStorage) return true
        val kept = song.origin?.let { storage[SongDownloads.key(it, song.mediaId)] }
        return cached.keeps(kept == SongStorage.CACHED)
                && downloaded.keeps(kept == SongStorage.DOWNLOADED)
    }

    /**
     * After a tap on the chip of [trait], see [Requirement.next]. A Cached or Downloaded chip
     * that starts asking for its songs stops the other one asking for its own.
     */
    fun next(trait: SongTrait): SongFilters = when (trait) {
        SongTrait.DISLIKED -> copy(disliked = disliked.next())
        SongTrait.CACHED -> {
            val next = cached.next()
            copy(cached = next, downloaded = downloaded.besides(next))
        }

        SongTrait.DOWNLOADED -> {
            val next = downloaded.next()
            copy(downloaded = next, cached = cached.besides(next))
        }
    }

    /**
     * The filters as they apply while the songs of a source's playlist are edited with [mode].
     * Moving them moves the whole playlist, none applies. The songs edited are never disliked
     * ones, so only those that aren't show while some are taken out.
     */
    fun whileEditing(mode: CoverEditMode): SongFilters = when (mode) {
        CoverEditMode.NONE -> this
        CoverEditMode.REMOVE -> copy(disliked = Requirement.MUST_NOT_HAVE)
        CoverEditMode.REORDER -> SongFilters()
    }

    // Two that must both be had would leave no song, the older one turns neutral
    private fun Requirement.besides(other: Requirement): Requirement =
        if (this == Requirement.MUST_HAVE && other == Requirement.MUST_HAVE)
            Requirement.NEUTRAL
        else
            this
}

/**
 * The songs of a list fetched live that [filters] and the search [query] keep, in the same order.
 * The ones the user disliked, whose ids are [disliked], are marked as such where they show.
 *
 * @param storage where each song is kept, see [KeptSongs.songs]
 */
fun List<MediaItem>.narrowed(
    filters: SongFilters,
    query: String,
    disliked: Set<String>,
    storage: Map<String, SongStorage>,
): List<MediaItem> = mapNotNull { song ->
    val isDisliked = song.mediaId in disliked
    when {
        !filters.disliked.keeps(isDisliked) -> null
        !filters.keeps(song, storage) || !song.matches(query) -> null
        isDisliked -> song.markedDisliked()
        else -> song
    }
}
