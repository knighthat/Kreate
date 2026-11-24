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
import kotlinx.coroutines.CoroutineScope
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.error_bookmark_album
import me.knighthat.kreate3.composeapp.resources.error_remove_bookmark
import me.knighthat.kreate3.composeapp.resources.error_source_not_found_album
import me.knighthat.kreate3.composeapp.resources.error_source_not_found_album_unnamed
import me.knighthat.kreate3.composeapp.resources.snackbar_this_album
import me.knighthat.kreate3.database.model.Album
import me.knighthat.kreate3.database.repository.UserAlbumRepository
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.provider.youtube.YouTubeLinks
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.provider.youtube.YouTubeSection
import me.knighthat.kreate3.source.DeviceReactions
import me.knighthat.kreate3.source.withoutDisliked
import me.knighthat.kreate3.source.youtube.HEADER_ARTWORK
import me.knighthat.kreate3.source.youtube.SONG_ARTWORK
import me.knighthat.kreate3.source.youtube.artwork
import me.knighthat.kreate3.source.youtube.tab
import me.knighthat.kreate3.source.youtube.toMediaItem
import me.knighthat.kreate3.ui.component.UiText
import me.knighthat.kreate3.ui.component.toLiveMediaItem
import me.knighthat.kreate3.ui.navigation.LocalAlbum

/**
 * An album of YouTube as its screen shows it.
 *
 * @property songs in the album's order, each with its cover (the album's when it has none) for the queue
 * @property description YouTube's description of the album, `null` when it has none
 * @property isExplicit whether YouTube marks the album explicit
 */
data class YouTubeAlbumDetail(
    val name: String?,
    val thumbnail: Uri?,
    val artists: List<String>?,
    val year: Int?,
    val songs: List<MediaItem>,
    val sections: List<LiveSection>,
    val description: String? = null,
    val isExplicit: Boolean = false,
)

/** The row as cards to show, each item once. */
fun YouTubeSection.toLiveSection(provider: YouTubeProvider): LiveSection =
    LiveSection(
        title = title,
        items = items.map { it.tab to it.toMediaItem(provider) }
            .distinctBy { (tab, item) -> tab to item.mediaId },
        more = more,
    )

/**
 * Fetches the album whose id is in the saved state from YouTube. Nothing is stored, unless it is
 * bookmarked while nobody is signed in.
 *
 * @param scope the app's, where a bookmark is sent
 */
class YouTubeAlbumDetailViewModel(
    context: Context,
    savedStateHandle: SavedStateHandle,
    private val provider: YouTubeProvider,
    private val device: DeviceReactions,
    library: UserSongRepository,
    scope: CoroutineScope,
    notifier: Notifier,
    private val userAlbums: UserAlbumRepository,
) : LiveDetailViewModel<YouTubeAlbumDetail>(context, library.dislikedIds()) {

    val albumId: String = checkNotNull(savedStateHandle[LocalAlbum.ID]) {
        "LocalAlbum.ID is missing from the saved state"
    }

    /** What the screen shows of the album until YouTube answers. */
    val opened: OpenedItem = savedStateHandle.openedItem()

    override suspend fun notFound(): String = youTubeNotFound(
            opened.name,
        Res.string.error_source_not_found_album,
        Res.string.error_source_not_found_album_unnamed
    )

    /** The playlist of the album's songs, which is what YouTube saves to the library. */
    @Volatile
    private var playlistId: String? = null

    /** The album to keep the bookmark of on the device, `null` while it goes to YouTube. */
    @Volatile
    private var onDevice: Album? = null

    /**
     * Whether the album is bookmarked: saved to the library on YouTube while signed in, kept on
     * the device otherwise.
     */
    val bookmark = SourceToggle(
        scope,
        notifier,
        send = { on ->
            val album = onDevice
            if (album != null) {
                device.setBookmarked(album, on)
            } else {
                provider.saveAlbum(checkNotNull(playlistId), on)
                // The account took it, a row of the library follows it without asking for the list
                userAlbums.syncBookmark(albumId, on)
            }
        },
        failure = { e, on ->
            val album = itemName(opened.name, Res.string.snackbar_this_album)
            if (onDevice != null) {
                UiText.Res(
                    if (on) Res.string.error_bookmark_album else Res.string.error_remove_bookmark,
                    album
                )
            } else {
                e.youTubeFailure(album)
            }
        },
    )

    init {
        load()
    }

    override suspend fun fetch(): YouTubeAlbumDetail? {
        val page = provider.albumPage(albumId) ?: return null
        val album = page.album
        val signedIn = provider.isSignedIn()
        playlistId = page.playlistId
        onDevice = album.takeUnless { signedIn }
        bookmark.known(
            when {
                !signedIn -> device.isBookmarked(albumId)
                // Asked in the session, the page tells whether the album is saved
                page.playlistId != null -> page.saved
                else -> null
            }
        )
        return YouTubeAlbumDetail(
            name = album.name,
            thumbnail = provider.artwork(album.thumbnail, HEADER_ARTWORK),
            artists = album.artists,
            year = album.year,
            songs = page.songs.map {
                it.toLiveMediaItem(
                    provider.artwork(it.song.thumbnail ?: album.thumbnail, SONG_ARTWORK)
                )
            }.distinctBy { it.mediaId },
            sections = page.sections.map { it.toLiveSection(provider) }
                .filter { it.items.isNotEmpty() },
            description = page.description?.trim()?.ifEmpty { null },
            isExplicit = album.isExplicit == true,
        )
    }

    override fun YouTubeAlbumDetail.withoutSongs(disliked: Set<String>) = copy(
        songs = songs.withoutDisliked(disliked),
        sections = sections.withoutDislikedSongs(disliked),
    )

    /** The album's public link, it needs no request. */
    fun shareLink(): Result<String> = Result.success(YouTubeLinks.album(albumId))
}
