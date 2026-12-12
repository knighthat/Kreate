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

package me.knighthat.kreate3.ui.screen.detail

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.media3.common.MediaItem
import com.eygraber.uri.Uri
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import me.knighthat.kreate3.source.withoutDisliked
import me.knighthat.kreate3.ui.component.toLiveMediaItem
import me.knighthat.kreate3.ui.navigation.JellyfinPlaylist

/** A playlist of the Jellyfin server as its screen shows it. */
data class JellyfinPlaylistDetail(
    val name: String,
    val thumbnail: Uri?,
    val songs: List<MediaItem>,
)

/** Fetches the playlist whose id is in the saved state, and its songs. Nothing is stored. */
class JellyfinPlaylistDetailViewModel(
    context: Context,
    savedStateHandle: SavedStateHandle,
    private val provider: JellyfinProvider,
    library: UserSongRepository,
) : LiveDetailViewModel<JellyfinPlaylistDetail>(context, library.dislikedIds()) {

    val playlistId: String = checkNotNull(savedStateHandle[JellyfinPlaylist.ID]) {
        "JellyfinPlaylist.ID is missing from the saved state"
    }

    /** What the screen shows of the playlist until the server answers. */
    val opened: OpenedItem = savedStateHandle.openedItem()

    init {
        load()
    }

    override suspend fun notFound(): String = jellyfinOff()

    override suspend fun fetch(): JellyfinPlaylistDetail? {
        val (playlist, songs) = provider.playlistWithSongs(playlistId) ?: return null

        return JellyfinPlaylistDetail(
            name = playlist.name,
            thumbnail = playlist.thumbnail,
            songs = songs.map { it.toLiveMediaItem() }.distinctBy { it.mediaId },
        )
    }

    override fun JellyfinPlaylistDetail.withoutSongs(disliked: Set<String>) =
        copy(songs = songs.withoutDisliked(disliked))
}
