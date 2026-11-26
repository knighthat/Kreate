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

package me.knighthat.kreate3.tv.ui.screen

import co.touchlab.kermit.Logger
import com.eygraber.uri.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.provider.youtube.YouTubeItem
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.source.youtube.CARD_ARTWORK
import me.knighthat.kreate3.source.youtube.HEADER_ARTWORK
import me.knighthat.kreate3.source.youtube.artwork
import me.knighthat.kreate3.ui.navigation.YouTubeAlbum
import me.knighthat.kreate3.ui.navigation.YouTubeArtist
import me.knighthat.kreate3.ui.navigation.YouTubePlaylist

private const val LOG_TAG = "Discover"

/**
 * Makes [DiscoverContent] from YouTube Music's home feed: every row is a shelf of its albums,
 * artists and playlists (songs are left out, a row of nothing else goes too) and the feed's wide
 * picture is the background. Nothing is saved.
 */
class DiscoverLoader(private val youTube: YouTubeProvider) {

    /** The feed's first page and the one after it, [DiscoverState.Failed] when the first fails. */
    suspend fun load(): DiscoverState = withContext(Dispatchers.Default) {
        try {
            val first = youTube.home()
            val sections = first.items + (first.continuation?.let { moreSections(it) }.orEmpty())

            var next = 0
            val rows = sections.mapNotNull { section ->
                val items = section.items.mapNotNull { it.toDiscoverItem(next++) }
                if (items.isEmpty()) null else Triple(section.title.orEmpty(), items, section.more)
            }
            DiscoverState.Ready(
                DiscoverContent(
                    shelves = rows.map { (title, items, more) ->
                        DiscoverShelf(
                            title,
                            items,
                            more
                        )
                    },
                    // As YouTube made it, 16:9: resizing would cut it square
                    background = first.background,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, LOG_TAG) { "Couldn't load the home feed" }
            DiscoverState.Failed
        }
    }

    /** The page after the first, nothing when it can't be had: the first page is enough. */
    private suspend fun moreSections(continuation: String) = try {
        youTube.home(continuation).items
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Logger.w(e, LOG_TAG) { "Couldn't load more of the home feed" }
        emptyList()
    }

    /** [index] makes the id unique, the same song may sit in several rows. */
    private fun YouTubeItem.toDiscoverItem(index: Int): DiscoverItem? = when (this) {
        // Albums, artists and playlists only for now
        is YouTubeItem.SongItem -> null

        is YouTubeItem.AlbumItem -> album.name?.let {
            val cover = album.thumbnail.sized(CARD_ARTWORK)
            DiscoverItem(
                id = "$index:album:${album.id}",
                title = it,
                cover = cover,
                backdrop = album.thumbnail.sized(HEADER_ARTWORK),
                route = YouTubeAlbum(album.id, it, cover),
            )
        }

        is YouTubeItem.ArtistItem -> artist.name?.let {
            val cover = artist.thumbnail.sized(CARD_ARTWORK)
            DiscoverItem(
                id = "$index:artist:${artist.id}",
                title = it,
                cover = cover,
                backdrop = artist.thumbnail.sized(HEADER_ARTWORK),
                route = YouTubeArtist(artist.id, it, cover),
            )
        }

        is YouTubeItem.PlaylistItem -> {
            val cover = playlist.thumbnail.sized(CARD_ARTWORK)
            DiscoverItem(
                id = "$index:playlist:${playlist.remoteId ?: playlist.id}",
                title = playlist.name,
                cover = cover,
                backdrop = playlist.thumbnail.sized(HEADER_ARTWORK),
                route = playlist.remoteId?.let { YouTubePlaylist(it, playlist.name, cover) },
            )
        }
    }

    private fun Uri?.sized(size: Int): String? = youTube.artwork(this, size)?.toString()
}
