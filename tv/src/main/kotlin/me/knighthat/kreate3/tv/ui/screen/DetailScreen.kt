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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.paging.compose.collectAsLazyPagingItems
import com.eygraber.uri.Uri
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.minute
import me.knighthat.kreate3.composeapp.resources.song
import me.knighthat.kreate3.composeapp.resources.tab_albums
import me.knighthat.kreate3.composeapp.resources.unit_album
import me.knighthat.kreate3.tv.ui.component.LibraryTab
import me.knighthat.kreate3.tv.ui.component.cardCover
import me.knighthat.kreate3.ui.component.thumbnailModel
import me.knighthat.kreate3.ui.navigation.LocalAlbum
import me.knighthat.kreate3.ui.navigation.LocalArtist
import me.knighthat.kreate3.ui.navigation.LocalPlaylist
import me.knighthat.kreate3.ui.navigation.JellyfinAlbum
import me.knighthat.kreate3.ui.navigation.JellyfinArtist
import me.knighthat.kreate3.ui.navigation.JellyfinPlaylist
import me.knighthat.kreate3.ui.navigation.OpenSubsonicAlbum
import me.knighthat.kreate3.ui.navigation.OpenSubsonicArtist
import me.knighthat.kreate3.ui.navigation.OpenSubsonicPlaylist
import me.knighthat.kreate3.ui.navigation.Tab
import me.knighthat.kreate3.ui.navigation.YouTubeAlbum
import me.knighthat.kreate3.ui.navigation.YouTubeArtist
import me.knighthat.kreate3.ui.navigation.YouTubePlaylist
import me.knighthat.kreate3.ui.navigation.albumRoute
import me.knighthat.kreate3.ui.navigation.artistRoute
import me.knighthat.kreate3.ui.navigation.itemRoute
import me.knighthat.kreate3.ui.navigation.playlistRoute
import me.knighthat.kreate3.ui.navigation.routeViewModel
import me.knighthat.kreate3.ui.screen.detail.LiveSection
import me.knighthat.kreate3.ui.screen.detail.LiveState
import me.knighthat.kreate3.ui.screen.detail.LocalAlbumDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.LocalArtistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.LocalPlaylistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.JellyfinAlbumDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.JellyfinArtistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.JellyfinPlaylistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicAlbumDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicArtistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicPlaylistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.YouTubeAlbumDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.YouTubeArtistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.YouTubePlaylistDetailViewModel
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import me.knighthat.kreate3.composeapp.R as AppR
import me.knighthat.kreate3.ui.navigation.Route as AppRoute

/**
 * The page of an album, artist or playlist of the library or a source, from the phone's view
 * models. `null` for a library tab without pages (songs).
 */
fun detailRoute(tab: LibraryTab, item: MediaItem): AppRoute? = when (tab) {
    LibraryTab.ALBUMS -> albumRoute(item)
    LibraryTab.ARTISTS -> artistRoute(item)
    LibraryTab.PLAYLISTS -> playlistRoute(item)
    LibraryTab.SONGS, LibraryTab.DISCOVER -> null
}

/** Whether TV has a page for [route]. */
val AppRoute.hasTvPage: Boolean
    get() = this is LocalAlbum || this is LocalArtist || this is LocalPlaylist ||
            this is OpenSubsonicAlbum || this is OpenSubsonicArtist ||
            this is OpenSubsonicPlaylist || this is JellyfinAlbum || this is JellyfinArtist ||
            this is JellyfinPlaylist || this is YouTubeAlbum || this is YouTubeArtist ||
            this is YouTubePlaylist

/**
 * The page of [route], one of those [hasTvPage] is true for. [onOpen] opens an album, artist or
 * playlist the page shows; a song plays the list from it. [safePadding] is the
 * screen's overscan, the page draws under it and keeps its contents clear of it.
 */
@Composable
fun DetailScreen(
    route: AppRoute,
    onOpen: (AppRoute) -> Unit,
    safePadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val open: (Tab, MediaItem) -> Unit = { tab, item ->
        itemRoute(tab, item)?.takeIf { it.hasTvPage }?.let(onOpen)
    }
    when (route) {
        is LocalAlbum -> LocalAlbumDetail(routeViewModel(route), safePadding, modifier)
        is LocalArtist -> LocalArtistDetail(routeViewModel(route), open, safePadding, modifier)
        is LocalPlaylist -> LocalPlaylistDetail(routeViewModel(route), safePadding, modifier)
        is OpenSubsonicAlbum -> OpenSubsonicAlbumDetail(
            routeViewModel(route),
            safePadding,
            modifier
        )

        is OpenSubsonicArtist -> OpenSubsonicArtistDetail(
            routeViewModel(route),
            open,
            safePadding,
            modifier
        )

        is OpenSubsonicPlaylist -> OpenSubsonicPlaylistDetail(
            routeViewModel(route),
            safePadding,
            modifier
        )

        is JellyfinAlbum -> JellyfinAlbumDetail(routeViewModel(route), safePadding, modifier)
        is JellyfinArtist -> JellyfinArtistDetail(routeViewModel(route), open, safePadding, modifier)
        is JellyfinPlaylist -> JellyfinPlaylistDetail(routeViewModel(route), safePadding, modifier)
        is YouTubeAlbum -> YouTubeAlbumDetail(routeViewModel(route), open, safePadding, modifier)
        is YouTubeArtist -> YouTubeArtistDetail(routeViewModel(route), open, safePadding, modifier)
        is YouTubePlaylist -> YouTubePlaylistDetail(routeViewModel(route), safePadding, modifier)
        else -> Unit
    }
}

/** An album's artists and year, as one line under its name. */
private fun albumLine(artists: List<String>?, year: Int?): String? =
    listOfNotNull(artists?.takeIf { it.isNotEmpty() }?.joinToString(", "), year?.toString())
        .joinToString(" · ")
        .ifEmpty { null }

/** `12 songs · 47 minutes` of [songs], the length left out when it isn't known; `null` for none. */
@Composable
private fun songsLine(songs: List<MediaItem>): String? {
    if (songs.isEmpty()) return null
    val count = pluralStringResource(Res.plurals.song, songs.size, songs.size)
    val totalMs = songs.sumOf { it.mediaMetadata.durationMs ?: 0 }
    // Rounded to the nearest minute
    val minutes = ((totalMs + 30_000) / 60_000).toInt()
    val length =
        if (totalMs > 0) pluralStringResource(Res.plurals.minute, minutes, minutes) else null
    return listOfNotNull(count, length).joinToString(" · ")
}

/** `album · 12 songs · 47 minutes`, the line under an album's name. */
@Composable
private fun albumDetails(songs: List<MediaItem>): String =
    listOfNotNull(pluralStringResource(Res.plurals.unit_album, 1), songsLine(songs))
        .joinToString(" · ")

private fun cover(vararg uris: Uri?): Any? = thumbnailModel(uris.firstOrNull { it != null }, null)

private val <T> LiveState<T>.status: DetailStatus
    get() = when (this) {
        LiveState.Loading -> DetailStatus.Loading
        is LiveState.Failed -> DetailStatus.Failed(reason)
        is LiveState.Ready -> DetailStatus.Ready
    }

private fun List<MediaItem>.asAlbums(): List<Pair<Tab, MediaItem>> = map { Tab.ALBUMS to it }

/** The rows of a YouTube page below its songs. */
private fun LazyListScope.sections(
    sections: List<LiveSection>,
    onOpen: (Tab, MediaItem) -> Unit,
) = sections.forEachIndexed { index, section ->
    shelf("section:$index", section.title, section.items, onOpen)
}

//<editor-fold desc="Library">
@Composable
private fun LocalAlbumDetail(
    viewModel: LocalAlbumDetailViewModel,
    safePadding: PaddingValues,
    modifier: Modifier,
) {
    val album by viewModel.album.collectAsStateWithLifecycle()
    val tracks by viewModel.tracks.collectAsStateWithLifecycle()
    val songs = viewModel.songs.collectAsLazyPagingItems()

    DetailPage(
        name = (album?.name ?: viewModel.opened.name).orEmpty(),
        style = HeaderStyle.ALBUM,
        details = albumDetails(tracks),
        lines = listOfNotNull(albumLine(album?.artists, album?.year)),
        cover = cover(album?.thumbnail, viewModel.opened.picture),
        placeholder = AppR.drawable.album,
        description = null,
        status = DetailStatus.Ready,
        safePadding = safePadding,
        songs = viewModel::allSongs,
        modifier = modifier
    ) {
        songs("songs", songs)
    }
}

@Composable
private fun LocalArtistDetail(
    viewModel: LocalArtistDetailViewModel,
    onOpen: (Tab, MediaItem) -> Unit,
    safePadding: PaddingValues,
    modifier: Modifier,
) {
    val artist by viewModel.artist.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val songs = viewModel.songs.collectAsLazyPagingItems()
    val albumsTitle = stringResource(Res.string.tab_albums)
    val albumCards = remember(albums) { albums.asAlbums() }

    DetailPage(
        style = HeaderStyle.ARTIST,
        name = (artist?.name ?: viewModel.opened.name).orEmpty(),
        details = null,
        lines = emptyList(),
        cover = cover(artist?.thumbnail, viewModel.opened.picture),
        placeholder = AppR.drawable.mic,
        description = null,
        status = DetailStatus.Ready,
        safePadding = safePadding,
        songs = viewModel::allSongs,
        modifier = modifier
    ) {
        songs("songs", songs)
        shelf("albums", albumsTitle, albumCards, onOpen)
    }
}

@Composable
private fun LocalPlaylistDetail(
    viewModel: LocalPlaylistDetailViewModel,
    safePadding: PaddingValues,
    modifier: Modifier,
) {
    val playlist by viewModel.playlist.collectAsStateWithLifecycle()
    val songs = viewModel.songs.collectAsLazyPagingItems()
    // Every song at once for the count and length, read again when the list changes
    val all by produceState(emptyList(), playlist, songs.itemCount) {
        value = viewModel.allSongs()
    }
    // Without a picture of its own, the playlist shows its first song's
    val firstSong = if (songs.itemCount > 0) songs.peek(0) else null
    val cover = playlist?.thumbnail?.let { thumbnailModel(it, null) } ?: firstSong?.cardCover

    DetailPage(
        name = playlist?.name.orEmpty(),
        style = HeaderStyle.PLAYLIST,
        details = songsLine(all),
        lines = emptyList(),
        cover = cover,
        placeholder = AppR.drawable.queue_music,
        description = null,
        status = DetailStatus.Ready,
        safePadding = safePadding,
        songs = viewModel::allSongs,
        modifier = modifier
    ) {
        songs("songs", songs)
    }
}
//</editor-fold>

//<editor-fold desc="OpenSubsonic">
@Composable
private fun OpenSubsonicAlbumDetail(
    viewModel: OpenSubsonicAlbumDetailViewModel,
    safePadding: PaddingValues,
    modifier: Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val album = (state as? LiveState.Ready)?.value

    DetailPage(
        name = (album?.name ?: viewModel.opened.name).orEmpty(),
        style = HeaderStyle.ALBUM,
        details = albumDetails(album?.songs.orEmpty()),
        lines = listOfNotNull(albumLine(album?.artists, album?.year)),
        cover = cover(album?.thumbnail, viewModel.opened.picture),
        placeholder = AppR.drawable.album,
        description = album?.description,
        status = state.status,
        safePadding = safePadding,
        songs = { album?.songs.orEmpty() },
        modifier = modifier
    ) {
        songs("songs", album?.songs.orEmpty())
    }
}

@Composable
private fun OpenSubsonicArtistDetail(
    viewModel: OpenSubsonicArtistDetailViewModel,
    onOpen: (Tab, MediaItem) -> Unit,
    safePadding: PaddingValues,
    modifier: Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val topSongs by viewModel.topSongs.collectAsStateWithLifecycle()
    val description by viewModel.description.collectAsStateWithLifecycle()
    val artist = (state as? LiveState.Ready)?.value
    val songs = (topSongs as? LiveState.Ready)?.value?.songs.orEmpty()
    val albumsTitle = stringResource(Res.string.tab_albums)
    val albumCards = remember(artist) { artist?.albums.orEmpty().asAlbums() }

    DetailPage(
        style = HeaderStyle.ARTIST,
        name = (artist?.name ?: viewModel.opened.name).orEmpty(),
        details = null,
        lines = emptyList(),
        cover = cover(artist?.thumbnail, viewModel.opened.picture),
        placeholder = AppR.drawable.mic,
        description = (description as? LiveState.Ready)?.value,
        status = state.status,
        safePadding = safePadding,
        // Every song of the artist, the top ones while the rest can't be had
        songs = { viewModel.allSongs() ?: songs },
        shownSongs = { songs },
        modifier = modifier
    ) {
        songs("songs", songs)
        shelf("albums", albumsTitle, albumCards, onOpen)
    }
}

@Composable
private fun OpenSubsonicPlaylistDetail(
    viewModel: OpenSubsonicPlaylistDetailViewModel,
    safePadding: PaddingValues,
    modifier: Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playlist = (state as? LiveState.Ready)?.value

    DetailPage(
        name = (playlist?.name ?: viewModel.opened.name).orEmpty(),
        style = HeaderStyle.PLAYLIST,
        details = songsLine(playlist?.songs.orEmpty()),
        lines = emptyList(),
        cover = cover(playlist?.thumbnail, viewModel.opened.picture),
        placeholder = AppR.drawable.queue_music,
        description = null,
        status = state.status,
        safePadding = safePadding,
        songs = { playlist?.songs.orEmpty() },
        modifier = modifier
    ) {
        songs("songs", playlist?.songs.orEmpty())
    }
}
//</editor-fold>

//<editor-fold desc="Jellyfin">
@Composable
private fun JellyfinAlbumDetail(
    viewModel: JellyfinAlbumDetailViewModel,
    safePadding: PaddingValues,
    modifier: Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val album = (state as? LiveState.Ready)?.value

    DetailPage(
        name = (album?.name ?: viewModel.opened.name).orEmpty(),
        style = HeaderStyle.ALBUM,
        details = albumDetails(album?.songs.orEmpty()),
        lines = listOfNotNull(albumLine(album?.artists, album?.year)),
        cover = cover(album?.thumbnail, viewModel.opened.picture),
        placeholder = AppR.drawable.album,
        description = null,
        status = state.status,
        safePadding = safePadding,
        songs = { album?.songs.orEmpty() },
        modifier = modifier
    ) {
        songs("songs", album?.songs.orEmpty())
    }
}

@Composable
private fun JellyfinArtistDetail(
    viewModel: JellyfinArtistDetailViewModel,
    onOpen: (Tab, MediaItem) -> Unit,
    safePadding: PaddingValues,
    modifier: Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val artist = (state as? LiveState.Ready)?.value
    val songs = artist?.songs.orEmpty()
    val albumsTitle = stringResource(Res.string.tab_albums)
    val albumCards = remember(artist) { artist?.albums.orEmpty().asAlbums() }

    DetailPage(
        style = HeaderStyle.ARTIST,
        name = (artist?.name ?: viewModel.opened.name).orEmpty(),
        details = null,
        lines = emptyList(),
        cover = cover(artist?.thumbnail, viewModel.opened.picture),
        placeholder = AppR.drawable.mic,
        description = null,
        status = state.status,
        safePadding = safePadding,
        songs = { songs },
        modifier = modifier
    ) {
        songs("songs", songs)
        shelf("albums", albumsTitle, albumCards, onOpen)
    }
}

@Composable
private fun JellyfinPlaylistDetail(
    viewModel: JellyfinPlaylistDetailViewModel,
    safePadding: PaddingValues,
    modifier: Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playlist = (state as? LiveState.Ready)?.value

    DetailPage(
        name = (playlist?.name ?: viewModel.opened.name).orEmpty(),
        style = HeaderStyle.PLAYLIST,
        details = songsLine(playlist?.songs.orEmpty()),
        lines = emptyList(),
        cover = cover(playlist?.thumbnail, viewModel.opened.picture),
        placeholder = AppR.drawable.queue_music,
        description = null,
        status = state.status,
        safePadding = safePadding,
        songs = { playlist?.songs.orEmpty() },
        modifier = modifier
    ) {
        songs("songs", playlist?.songs.orEmpty())
    }
}
//</editor-fold>

//<editor-fold desc="YouTube">
@Composable
private fun YouTubeAlbumDetail(
    viewModel: YouTubeAlbumDetailViewModel,
    onOpen: (Tab, MediaItem) -> Unit,
    safePadding: PaddingValues,
    modifier: Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val album = (state as? LiveState.Ready)?.value

    DetailPage(
        name = (album?.name ?: viewModel.opened.name).orEmpty(),
        style = HeaderStyle.ALBUM,
        details = albumDetails(album?.songs.orEmpty()),
        lines = listOfNotNull(albumLine(album?.artists, album?.year)),
        cover = cover(album?.thumbnail, viewModel.opened.picture),
        placeholder = AppR.drawable.album,
        description = album?.description,
        status = state.status,
        safePadding = safePadding,
        songs = { album?.songs.orEmpty() },
        modifier = modifier
    ) {
        songs("songs", album?.songs.orEmpty())
        sections(album?.sections.orEmpty(), onOpen)
    }
}

@Composable
private fun YouTubeArtistDetail(
    viewModel: YouTubeArtistDetailViewModel,
    onOpen: (Tab, MediaItem) -> Unit,
    safePadding: PaddingValues,
    modifier: Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val artist = (state as? LiveState.Ready)?.value

    DetailPage(
        name = (artist?.name ?: viewModel.opened.name).orEmpty(),
        style = HeaderStyle.ARTIST,
        details = artist?.audience,
        lines = emptyList(),
        cover = cover(viewModel.picture, artist?.thumbnail),
        placeholder = AppR.drawable.mic,
        description = artist?.description,
        status = state.status,
        safePadding = safePadding,
        songs = { artist?.topSongs.orEmpty() },
        modifier = modifier
    ) {
        songs("songs", artist?.topSongs.orEmpty())
        sections(artist?.sections.orEmpty(), onOpen)
    }
}

@Composable
private fun YouTubePlaylistDetail(
    viewModel: YouTubePlaylistDetailViewModel,
    safePadding: PaddingValues,
    modifier: Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val hasMore by viewModel.hasMore.collectAsStateWithLifecycle()
    val playlist = (state as? LiveState.Ready)?.value

    DetailPage(
        name = (playlist?.name ?: viewModel.opened.name).orEmpty(),
        style = HeaderStyle.PLAYLIST,
        details = playlist?.summary,
        // Its owner, under the cover like the phone's
        lines = listOfNotNull(playlist?.subtitle),
        cover = cover(playlist?.thumbnail, viewModel.opened.picture),
        placeholder = AppR.drawable.queue_music,
        description = null,
        status = state.status,
        safePadding = safePadding,
        // The songs loaded so far
        songs = { viewModel.songs.value },
        modifier = modifier
    ) {
        songs("songs", songs)
        // YouTube gives a playlist in parts: the next one is asked for when the list reaches here
        if (hasMore)
            item(key = "more") {
                LaunchedEffect(songs.size) { viewModel.loadMore() }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
    }
}
//</editor-fold>
