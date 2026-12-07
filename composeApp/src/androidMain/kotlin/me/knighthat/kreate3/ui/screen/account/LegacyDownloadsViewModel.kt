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

package me.knighthat.kreate3.ui.screen.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.knighthat.kreate3.download.LegacyDownloads
import me.knighthat.kreate3.provider.youtube.YouTubeException

/**
 * How far the songs of the old app are looked up.
 *
 * @property found songs that were found
 * @property done ids asked about so far, found or not
 * @property total ids to ask about
 * @property failed whether YouTube could not be reached, the rest was not looked up
 */
data class LegacyLoading(
    val found: Int = 0,
    val done: Int = 0,
    val total: Int = 0,
    val failed: Boolean = false,
) {

    val isLoading: Boolean get() = !failed && done < total
}

/**
 * The songs downloaded before, for the user to pick the ones to download: those not from YouTube
 * show at once from the library, YouTube's are looked up a hundred at a time as the page opens and
 * shown as they come. Nothing is picked at first.
 */
class LegacyDownloadsViewModel(private val legacy: LegacyDownloads) : ViewModel() {

    private val stored = legacy.stored()
    private val ids = legacy.youTubeIds()

    private val _songs = MutableStateFlow(stored)
    private val _selected = MutableStateFlow(emptyList<String>())
    private val _loading = MutableStateFlow(
        LegacyLoading(found = stored.size, done = stored.size, total = stored.size + ids.size)
    )

    /** The songs found so far: the stored ones, then YouTube's, each in the order of the list. */
    val songs: StateFlow<List<MediaItem>> = _songs.asStateFlow()

    /** Ids of the songs picked, in the order they are to download in. */
    val selected: StateFlow<List<String>> = _selected.asStateFlow()

    val loading: StateFlow<LegacyLoading> = _loading.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                for (chunk in ids.chunked(LegacyDownloads.BATCH)) {
                    val found = legacy.details(chunk)
                    _songs.update { it + found }
                    _loading.update {
                        it.copy(
                            found = it.found + found.size,
                            done = it.done + chunk.size
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: YouTubeException) {
                Logger.w(e, "LegacyDownloads") { "Couldn't look up the songs of the old app" }
                _loading.update { it.copy(failed = true) }
            }
        }
    }

    /** Picks the song [id] after the ones picked already, or takes it back. */
    fun toggle(id: String) {
        _selected.update { if (id in it) it - id else it + id }
    }

    /** Puts the picked song [from] where the picked song [to] is. */
    fun move(from: String, to: String) {
        _selected.update {
            val source = it.indexOf(from)
            val target = it.indexOf(to)
            if (source < 0 || target < 0)
                it
            else
                it.toMutableList().apply { add(target, removeAt(source)) }
        }
    }

    fun clear() {
        _selected.value = emptyList()
    }

    /** Picks every song found so far, after the ones picked already. */
    fun selectAll() {
        _selected.update { (it + _songs.value.map { song -> song.mediaId }).distinct() }
    }

    /**
     * Downloads the songs picked, in their order, and forgets the rest of the list.
     */
    fun download() {
        val byId = _songs.value.associateBy { it.mediaId }
        legacy.download(_selected.value.mapNotNull(byId::get))
    }

    /** Forgets the list, nothing is downloaded and it isn't offered again. */
    fun discard() {
        legacy.dismiss()
    }
}
