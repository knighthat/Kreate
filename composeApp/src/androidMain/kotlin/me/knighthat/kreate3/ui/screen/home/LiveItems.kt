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
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import me.knighthat.kreate3.ui.component.origin
import kotlin.time.Duration.Companion.seconds

/**
 * Items of the external sources a home tab shows after the ones in the database. They are only
 * kept while the screen lives, never stored.
 *
 * @param fetch gives every source's items, see `liveAlbums`
 */
class LiveItems(
    private val scope: CoroutineScope,
    private val syncing: () -> Boolean = { true },
    private val fetch: suspend () -> List<MediaItem>,
) {

    private val _items = MutableStateFlow(emptyList<MediaItem>())
    private val _pulling = MutableStateFlow(false)
    private val _fetched = MutableStateFlow(false)
    private var job: Job? = null

    val items: StateFlow<List<MediaItem>> = _items.asStateFlow()

    /** Whether a pull to refresh is waiting for the items, see [pull]. */
    val pulling: StateFlow<Boolean> = _pulling.asStateFlow()

    /**
     * Waits for the first answer of the sources before a tab draws its list, so the stored items
     * don't show alone and the live ones then come in among them. Doesn't wait when no source
     * is [syncing] or the items were fetched once already, and for no more than [FIRST_DRAW_WAIT].
     */
    suspend fun awaitFirstFetch() {
        if (!syncing() || _fetched.value) return
        withTimeoutOrNull(FIRST_DRAW_WAIT) { _fetched.first { it } }
    }

    private suspend fun load() {
        _items.value = fetch()
        _fetched.value = true
    }

    /** Fetches the items again, unless they are on their way already. */
    fun refresh() {
        if (job?.isActive == true) return
        job = scope.launch { load() }
    }

    /**
     * Fetches the items again even when they are on their way: those were asked for before
     * something changed. Runs after them.
     */
    fun reload() {
        val running = job?.takeIf { it.isActive }
        job = scope.launch {
            running?.join()
            load()
        }
    }

    /** [refresh] asked by the user: [pulling] until the items arrived, also ones on their way. */
    fun pull() {
        if (_pulling.value) return
        _pulling.value = true
        val fetching = job?.takeIf { it.isActive }
            ?: scope.launch { load() }.also { job = it }
        scope.launch {
            fetching.join()
            _pulling.value = false
        }
    }
}

/** How long a tab holds its first list for the sources' items, see [LiveItems.awaitFirstFetch]. */
private val FIRST_DRAW_WAIT = 1.seconds

/** Key of a live item in a list that also holds items of the database. */
val MediaItem.liveKey: String
    get() = "live:${origin?.name}:$mediaId"
