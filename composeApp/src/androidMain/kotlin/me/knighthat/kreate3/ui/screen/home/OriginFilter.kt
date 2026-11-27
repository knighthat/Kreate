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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preference
import me.knighthat.kreate3.ui.component.origin
import kotlin.random.Random

/**
 * What a source filter's chips pick: the origins [shown], every origin while it is empty, and
 * the ones [excluded], left out even while every origin shows. An origin is never in both.
 */
data class OriginChoice(
    val shown: Set<Origin> = emptySet(),
    val excluded: Set<Origin> = emptySet(),
) {

    /** Whether nothing is picked, every origin shows. */
    val isEmpty: Boolean get() = shown.isEmpty() && excluded.isEmpty()

    /**
     * The choice after a tap on [origin]'s chip: off → shown → excluded → off, or off → shown →
     * off unless [canExclude] (TV's chips).
     */
    fun next(origin: Origin, canExclude: Boolean = true): OriginChoice = when (origin) {
        in shown -> OriginChoice(shown - origin, if (canExclude) excluded + origin else excluded)
        in excluded -> copy(excluded = excluded - origin)
        else -> copy(shown = shown + origin)
    }

    /** Whether the items of [origin] show. */
    fun keeps(origin: Origin?): Boolean =
        (shown.isEmpty() || origin in shown) && origin !in excluded

    /**
     * The origins to offer a chip for: the ones of [stored] items and the picked ones, so they
     * can be turned off. Empty when there's nothing to choose between, unless [always].
     */
    fun choices(stored: Set<Origin>, always: Boolean = false): List<Origin> {
        val offered = stored + shown + excluded
        return if (!always && offered.size <= 1 && isEmpty)
            emptyList()
        else
            Origin.entries.filter { it in offered }
    }
}

/**
 * The origins a home tab shows, kept in [preference], and the ones it leaves out, kept in
 * [exclusions] (see [OriginChoice]).
 *
 * @param stored the origins of the tab's items in the database
 * @param liveItems the tab's items fetched live, unfiltered
 */
class OriginFilter(
    scope: CoroutineScope,
    private val preference: Preference<Set<String>>,
    private val exclusions: Preference<Set<String>>,
    stored: Flow<Set<Origin>>,
    liveItems: StateFlow<List<MediaItem>> = MutableStateFlow(emptyList()),
) {

    val choice: StateFlow<OriginChoice> =
        combine(preference.state, exclusions.state) { shown, excluded ->
            OriginChoice(shown.toOrigins(), excluded.toOrigins())
        }.stateIn(
            scope,
            SharingStarted.Eagerly,
            OriginChoice(preference.value.toOrigins(), exclusions.value.toOrigins()),
        )

    /** The origins to offer a chip for, see [OriginChoice.choices]. */
    val choices: StateFlow<List<Origin>> =
        combine(stored, liveItems, choice) { db, live, picked ->
            picked.choices(db + live.mapNotNull { it.origin })
        }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** The items of `liveItems` the filter shows. */
    val live: StateFlow<List<MediaItem>> =
        combine(liveItems, choice) { list, picked -> list.filterBy(picked) }
            .stateIn(scope, SharingStarted.Eagerly, liveItems.value.filterBy(choice.value))

    /** Moves [origin]'s chip to its next state, see [OriginChoice.next]. */
    fun toggle(origin: Origin, canExclude: Boolean = true) {
        val next = choice.value.next(origin, canExclude)
        // The one it leaves first, so it's never in both for a moment
        if (origin in next.shown) {
            exclusions.update { it - origin.name }
            preference.update { it + origin.name }
        } else {
            preference.update { it - origin.name }
            if (origin in next.excluded)
                exclusions.update { it + origin.name }
            else
                exclusions.update { it - origin.name }
        }
    }

    private fun List<MediaItem>.filterBy(picked: OriginChoice) =
        if (picked.isEmpty) this else filter { picked.keeps(it.origin) }

    // Names of origins that no longer exist are left out
    private fun Set<String>.toOrigins(): Set<Origin> =
        Origin.entries.filterTo(mutableSetOf()) { it.name in this }
}

/**
 * One item at random, each of the [stored] items of the database and of [live] as likely as the
 * others. `null` when there is none.
 *
 * @param pickStored picks one of the database's items at random
 */
suspend fun pickRandom(
    stored: Int,
    live: List<MediaItem>,
    pickStored: suspend () -> MediaItem?,
): MediaItem? {
    val total = stored + live.size
    if (total == 0) return null

    val index = Random.nextInt(total)
    return if (index < stored) pickStored() else live[index - stored]
}
