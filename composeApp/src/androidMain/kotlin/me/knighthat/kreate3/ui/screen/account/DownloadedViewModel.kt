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

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import me.knighthat.kreate3.database.model.DownloadedSong
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.download.DownloadedFile
import me.knighthat.kreate3.download.SongDownloads
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.GlobalPreferences
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.ui.component.StorageUse
import me.knighthat.kreate3.ui.component.fileSize
import me.knighthat.kreate3.ui.component.get
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.matches
import me.knighthat.kreate3.ui.component.origin
import me.knighthat.kreate3.ui.component.storageUse
import me.knighthat.kreate3.ui.component.toMediaItem
import me.knighthat.kreate3.ui.screen.ITEM_FUZZY_FIELDS
import me.knighthat.kreate3.ui.screen.ItemSearch
import me.knighthat.kreate3.ui.screen.SearchText
import me.knighthat.kreate3.ui.screen.home.OriginChoice
import org.jetbrains.compose.resources.getString

/**
 * A whole download: its [item], and [file] saying its size and quality.
 *
 * @property disliked whether the user disliked the song, which only shows if
 * [DownloadedViewModel.disliked] lets it
 */
@Immutable
class DownloadedRow(val item: MediaItem, val file: String, val disliked: Boolean)

/**
 * The songs the active user downloaded whole, most recently downloaded first, with the room they
 * take and the downloads not whole yet ([DownloadQueueViewModel]). Nothing is kept: the page
 * opens on every origin, newest first, disliked songs left out.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DownloadedViewModel(
    private val context: Context,
    songRepository: UserSongRepository,
    private val downloads: SongDownloads,
) : DownloadQueueViewModel(context, downloads) {

    private val _sort = MutableStateFlow(listOf(DownloadedSort.DOWNLOADED_AT))
    private val _reversed = MutableStateFlow(true)
    private val _origins = MutableStateFlow(OriginChoice())
    private val _disliked = MutableStateFlow(Requirement.MUST_NOT_HAVE)

    /** Every whole download in the order picked, disliked ones too, `null` until known. */
    private val downloaded: StateFlow<List<DownloadedRow>?> =
        combine(
            songRepository.downloaded(newestFirst = false),
            // The overview comes again every second while a download runs, its files don't
            overview.filterNotNull().map { it.files }.distinctUntilChanged(),
            Preferences.BINARY_SIZES.state,
            _sort,
            _reversed,
        ) { songs, files, binary, sort, reversed ->
            val sizes = files.mapValues { it.value.bytes }
            songs.sortedBy(sort, reversed, sizes).mapNotNull { it.toRow(files, binary) }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, WHILE_SHOWN, null)

    /** What the downloads are sorted by, the time of the download at first, see [DownloadedSort]. */
    val sort: StateFlow<List<DownloadedSort>> = _sort.asStateFlow()

    /** Whether the order runs from its end, the most recently downloaded first by default. */
    val reversed: StateFlow<Boolean> = _reversed.asStateFlow()

    /** The origins shown and left out. */
    val origins: StateFlow<OriginChoice> = _origins.asStateFlow()

    /**
     * What the search bar holds: the page shows only the songs whose title, artists or album
     * contain it, or, while the bar's toggle is on fuzzy, match it roughly, best first; every
     * download while blank.
     */
    val search = SearchText()

    private val searcher = ItemSearch<DownloadedRow>(
        ITEM_FUZZY_FIELDS.map { field -> { row: DownloadedRow -> field(row.item) } },
    ) { row, query -> row.item.matches(query) }

    /** Whether the downloads show by the user's dislike, left out at first like on every list. */
    val disliked: StateFlow<Requirement> = _disliked.asStateFlow()

    /** Whether [disliked] hides some downloads. */
    val hiddenByDisliked: StateFlow<Boolean> =
        combine(downloaded, _disliked) { rows, picked ->
            rows.orEmpty().any { !picked.keeps(it.disliked) }
        }.stateIn(viewModelScope, WHILE_SHOWN, false)

    /** The origins to offer a chip for, of downloaded songs, see [OriginChoice.choices]. */
    val choices: StateFlow<List<Origin>> =
        combine(downloaded, _origins) { rows, picked ->
            picked.choices(rows.orEmpty().mapNotNull { it.item.origin }.toSet())
        }.stateIn(viewModelScope, WHILE_SHOWN, emptyList())

    /**
     * The whole downloads of the origins shown that match the search and [disliked] keeps,
     * `null` until known.
     */
    val songs: StateFlow<List<DownloadedRow>?> =
        combine(
            downloaded,
            _origins,
            _disliked,
            search.request,
        ) { rows, picked, disliked, request ->
            // The index is of every download, the origins and dislikes keep some of the matches
            rows?.let { searcher.narrow(it, request) }?.filter {
                picked.keeps(it.item.origin) && disliked.keeps(it.disliked)
            }
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, WHILE_SHOWN, null)

    /**
     * The room downloads take out of [GlobalPreferences.MEDIA3_DOWNLOAD_SIZE], the active user's and
     * every user's (see [me.knighthat.kreate3.download.DownloadsOverview]), `null` until known.
     */
    val storage: StateFlow<StorageUse?> =
        combine(
            overview,
            GlobalPreferences.MEDIA3_DOWNLOAD_SIZE.state,
            Preferences.BINARY_SIZES.state,
        ) { overview, limit, binary ->
            overview ?: return@combine null
            storageUse(overview.userBytes, overview.allBytes, limit, binary) {
                context.noBackupFilesDir.usableSpace
            }
        }.distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, WHILE_SHOWN, null)

    fun pickSort(sort: List<DownloadedSort>) {
        _sort.value = sort
    }

    fun toggleOrder() {
        _reversed.update { !it }
    }

    /** Moves [disliked]'s chip to its next state, see [Requirement.next]. */
    fun toggleDisliked() = _disliked.update { it.next() }

    /** Moves [origin]'s chip to its next state, see [OriginChoice.next]. */
    fun toggleOrigin(origin: Origin) = _origins.update { it.next(origin) }

    /** The active user leaves the download of every song shown, see [SongDownloads.delete]. */
    fun deleteAll() {
        songs.value.orEmpty().forEach { row ->
            row.item.origin?.let { downloads.delete(it, row.item.mediaId) }
        }
    }

    /**
     * A row for a song whose download is whole, `null` for one that isn't yet.
     *
     * @param binary the units of its size, see [fileSize]
     */
    private suspend fun DownloadedSong.toRow(
        files: Map<String, DownloadedFile>,
        binary: Boolean,
    ): DownloadedRow? {
        val file = files[song.songId] ?: return null
        val size = fileSize(file.bytes, binary).get()
        return DownloadedRow(
            item = song.toMediaItem() ?: return null,
            file = file.quality?.let { "$size · ${getString(it.labelRes)}" } ?: size,
            disliked = song.likedAt?.let { it.toEpochMilliseconds() < 0 } == true,
        )
    }
}
