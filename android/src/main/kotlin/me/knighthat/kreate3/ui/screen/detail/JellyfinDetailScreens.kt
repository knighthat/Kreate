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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.tab_albums
import me.knighthat.kreate3.composeapp.resources.tab_songs
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.AlbumItem
import me.knighthat.kreate3.ui.component.SectionTitle
import me.knighthat.kreate3.ui.component.SongItem
import me.knighthat.kreate3.ui.component.rememberQueueActions
import me.knighthat.kreate3.ui.component.rememberSongTap
import me.knighthat.kreate3.ui.component.thumbnailModel
import me.knighthat.kreate3.ui.theme.CoverTheme
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel

private val ALBUM_WIDTH = 140.dp

/** An album of the Jellyfin server and its songs. */
@Composable
fun JellyfinAlbumDetailScreen(
    onBack: () -> Unit,
    onOpenStatistics: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: JellyfinAlbumDetailViewModel = koinViewModel(),
) {
    val action by Preferences.ALBUM_PAGE_ACTION.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val album = (state as? LiveState.Ready)?.value
    val cover = album?.thumbnail ?: viewModel.opened.picture
    val models = remember(cover) { listOfNotNull(thumbnailModel(cover, null)) }
    val songs = { (viewModel.state.value as? LiveState.Ready)?.value?.songs.orEmpty() }
    val onAction = rememberQueueActions { songs() }
    val onSongClick = rememberSongTap(null) { songs() }
    val resources = LocalResources.current
    val isBookmarked by viewModel.bookmark.isOn.collectAsStateWithLifecycle()

    viewModel.RefreshOnPull {
        CoverTheme(models) {
            AlbumDetailScaffold(
                name = (album?.name ?: viewModel.opened.name).orEmpty(),
                albumId = viewModel.albumId,
                models = models,
                standIn = viewModel.opened.picture,
                artists = album?.artists?.joinToString(", "),
                year = album?.year,
                summary = album?.songs?.takeIf { it.isNotEmpty() }?.let { list ->
                    resources.albumSummary(list.size, list.sumOf { it.mediaMetadata.durationMs ?: 0 })
                },
                origin = Origin.JELLYFIN,
                isExplicit = false,
                description = null,
                onBack = onBack,
                onOpenArtist = null,
                modifier = modifier,
                contentPadding = contentPadding,
                action = action,
                onAction = onAction.takeIf { album?.songs?.isNotEmpty() == true },
                menu = { onDismiss ->
                    AlbumMenu(
                        name = album?.name,
                        onDismiss = onDismiss,
                        onAction = onAction.takeIf { album?.songs?.isNotEmpty() == true },
                        isBookmarked = isBookmarked.takeIf { album != null },
                        onToggleBookmark = viewModel.bookmark::toggle,
                        share = null,
                        onOpenArtist = null,
                        onOpenStatistics = onOpenStatistics,
                    )
                },
            ) {
                if (album == null) {
                    item(key = "status") {
                        LiveStatus(state, viewModel::load, Modifier.fillMaxWidth())
                    }
                    return@AlbumDetailScaffold
                }
                itemsIndexed(album.songs, key = { _, it -> it.mediaId }) { index, song ->
                    AlbumTrack(song, index + 1, onClick = { onSongClick(song) })
                }
            }
        }
    }
}

/** An artist of the Jellyfin server: their albums, then every song on them. */
@Composable
fun JellyfinArtistDetailScreen(
    onBack: () -> Unit,
    onOpenAlbum: (MediaItem) -> Unit,
    onOpenDetails: (name: String) -> Unit,
    onOpenStatistics: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: JellyfinArtistDetailViewModel = koinViewModel(),
) {
    val action by Preferences.ARTIST_PAGE_ACTION.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val artist = (state as? LiveState.Ready)?.value
    val songs = { (viewModel.state.value as? LiveState.Ready)?.value?.songs.orEmpty() }
    val onAction = rememberQueueActions { songs() }
    val onSongClick = rememberSongTap(null) { songs() }
    val isFollowed by viewModel.follow.isOn.collectAsStateWithLifecycle()

    viewModel.RefreshOnPull {
        ArtistDetailScaffold(
            name = (artist?.name ?: viewModel.opened.name).orEmpty(),
            artistId = viewModel.artistId,
            thumbnail = artist?.thumbnail ?: viewModel.opened.picture,
            standIn = viewModel.opened.picture,
            origin = Origin.JELLYFIN,
            onBack = onBack,
            modifier = modifier,
            contentPadding = contentPadding,
            action = action,
            onAction = onAction.takeIf { artist?.songs?.isNotEmpty() == true },
            menu = { onDismiss ->
                ArtistMenu(
                    name = artist?.name,
                    onDismiss = onDismiss,
                    onAction = onAction.takeIf { artist?.songs?.isNotEmpty() == true },
                    isFollowed = isFollowed.takeIf { artist != null },
                    onToggleFollow = viewModel.follow::toggle,
                    share = null,
                    onOpenDetails = artist?.name?.let { { onOpenDetails(it) } },
                    onOpenStatistics = onOpenStatistics,
                )
            },
        ) {
            if (artist == null) {
                item(key = "status") {
                    LiveStatus(state, viewModel::load, Modifier.fillMaxWidth())
                }
                return@ArtistDetailScaffold
            }
            if (artist.albums.isNotEmpty()) item(key = "albums") {
                SectionTitle(stringResource(Res.string.tab_albums))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(artist.albums, key = { it.mediaId }) {
                        AlbumItem(
                            it,
                            onClick = { onOpenAlbum(it) },
                            modifier = Modifier
                                .animateItem()
                                .width(ALBUM_WIDTH),
                        )
                    }
                }
            }
            if (artist.songs.isNotEmpty()) item(key = "songs-title") {
                SectionTitle(stringResource(Res.string.tab_songs))
            }
            items(artist.songs, key = { it.mediaId }) {
                SongItem(it, onClick = { onSongClick(it) }, modifier = Modifier.animateItem())
            }
        }
    }
}
