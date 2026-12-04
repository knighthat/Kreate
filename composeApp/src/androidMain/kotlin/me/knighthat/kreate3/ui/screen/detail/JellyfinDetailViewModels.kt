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
import me.knighthat.kreate3.ui.component.toLiveMediaItem
import me.knighthat.kreate3.source.withoutDisliked
import me.knighthat.kreate3.ui.navigation.LocalAlbum
import me.knighthat.kreate3.ui.navigation.LocalArtist

/**
 * An album of the Jellyfin server as its screen shows it.
 *
 * @property songs in the album's order
 */
data class JellyfinAlbumDetail(
    val name: String?,
    val thumbnail: Uri?,
    val artists: List<String>?,
    val year: Int?,
    val songs: List<MediaItem>,
)

/** Fetches the album whose id is in the saved state, and its songs. Nothing is stored. */
class JellyfinAlbumDetailViewModel(
    context: Context,
    savedStateHandle: SavedStateHandle,
    private val provider: JellyfinProvider,
    library: UserSongRepository,
) : LiveDetailViewModel<JellyfinAlbumDetail>(context, library.dislikedIds()) {

    val albumId: String = checkNotNull(savedStateHandle[LocalAlbum.ID]) {
        "LocalAlbum.ID is missing from the saved state"
    }

    /** What the screen shows of the album until the server answers. */
    val opened: OpenedItem = savedStateHandle.openedItem()

    init {
        load()
    }

    override suspend fun notFound(): String = jellyfinOff()

    override suspend fun fetch(): JellyfinAlbumDetail? {
        val album = provider.album(albumId) ?: return null
        val songs = provider.findSongs(albumId = albumId).items

        return JellyfinAlbumDetail(
            name = album.name,
            thumbnail = album.thumbnail,
            artists = album.artists,
            year = album.year,
            songs = songs.map { it.toLiveMediaItem() }.distinctBy { it.mediaId },
        )
    }

    override fun JellyfinAlbumDetail.withoutSongs(disliked: Set<String>) =
        copy(songs = songs.withoutDisliked(disliked))
}

/** An artist of the Jellyfin server: their albums, then every song on them. */
data class JellyfinArtistDetail(
    val name: String?,
    val thumbnail: Uri?,
    val albums: List<MediaItem>,
    val songs: List<MediaItem>,
)

/** Fetches the artist whose id is in the saved state. Nothing is stored. */
class JellyfinArtistDetailViewModel(
    context: Context,
    savedStateHandle: SavedStateHandle,
    private val provider: JellyfinProvider,
    library: UserSongRepository,
) : LiveDetailViewModel<JellyfinArtistDetail>(context, library.dislikedIds()) {

    val artistId: String = checkNotNull(savedStateHandle[LocalArtist.ID]) {
        "LocalArtist.ID is missing from the saved state"
    }

    /** What the screen shows of the artist until the server answers. */
    val opened: OpenedItem = savedStateHandle.openedItem()

    init {
        load()
    }

    override suspend fun notFound(): String = jellyfinOff()

    override suspend fun fetch(): JellyfinArtistDetail? {
        val artist = provider.artist(artistId) ?: return null

        return JellyfinArtistDetail(
            name = artist.name,
            thumbnail = artist.thumbnail,
            albums = provider.albumsOf(artistId).map { it.toLiveMediaItem() },
            songs = provider.findSongs(artistId = artistId).items.map { it.toLiveMediaItem() },
        )
    }

    override fun JellyfinArtistDetail.withoutSongs(disliked: Set<String>) =
        copy(songs = songs.withoutDisliked(disliked))
}
