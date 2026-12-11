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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.SongItem
import me.knighthat.kreate3.ui.component.playlistPictureKey
import me.knighthat.kreate3.ui.component.rememberQueueActions
import me.knighthat.kreate3.ui.component.rememberSongTap
import me.knighthat.kreate3.ui.component.thumbnailModel
import me.knighthat.kreate3.ui.navigation.JellyfinPlaylist
import me.knighthat.kreate3.ui.theme.CoverTheme
import org.koin.androidx.compose.koinViewModel

/** A playlist of the Jellyfin server and its songs, fetched when it opens and never stored. */
@Composable
fun JellyfinPlaylistDetailScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: JellyfinPlaylistDetailViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val reversed by Preferences.PLAYLIST_REVERSED.collectAsStateWithLifecycle()
    val playlist = (state as? LiveState.Ready)?.value
    val shown: () -> List<MediaItem> = {
        val songs = (viewModel.state.value as? LiveState.Ready)?.value?.songs.orEmpty()
        if (reversed) songs.asReversed() else songs
    }
    val onAction = rememberQueueActions(shown)
    val onSongClick = rememberSongTap(null, shown)
    val resources = LocalResources.current
    val cover = if (playlist != null) playlist.thumbnail else viewModel.opened.picture
    val models = remember(cover) { listOfNotNull(thumbnailModel(cover, null)) }
    val songs = remember(playlist?.songs, reversed) {
        playlist?.songs.orEmpty().let { if (reversed) it.asReversed() else it }
    }

    viewModel.RefreshOnPull {
        CoverTheme(models) {
            PlaylistDetailScaffold(
                name = playlist?.name ?: viewModel.opened.name.orEmpty(),
                models = models,
                songCovers = emptyList(),
                owner = null,
                summary = playlist?.songs?.takeIf { it.isNotEmpty() }?.let { list ->
                    listOfNotNull(
                        resources.songCount(list.size),
                        resources.totalLength(list.sumOf { it.mediaMetadata.durationMs ?: 0 }),
                    )
                }.orEmpty(),
                origin = Origin.JELLYFIN,
                onBack = onBack,
                onAction = onAction.takeIf { songs.isNotEmpty() },
                share = null,
                canShare = false,
                modifier = modifier,
                contentPadding = contentPadding,
                reversed = reversed,
                onToggleOrder = { Preferences.PLAYLIST_REVERSED.update { !it } }
                    .takeIf { songs.isNotEmpty() },
                pictureKey = playlistPictureKey(JellyfinPlaylist(viewModel.playlistId)),
                menu = { onDismiss ->
                    PlaylistMenu(
                        name = playlist?.name,
                        onDismiss = onDismiss,
                        onAction = onAction.takeIf { songs.isNotEmpty() },
                        share = null,
                        canShare = false,
                    )
                },
            ) {
                if (playlist == null) {
                    item(key = "status") {
                        LiveStatus(state, viewModel::load, Modifier.fillMaxWidth())
                    }
                    return@PlaylistDetailScaffold
                }
                items(songs, key = { it.mediaId }) {
                    SongItem(it, onClick = { onSongClick(it) }, modifier = Modifier.animateItem())
                }
                if (playlist.songs.isEmpty()) item(key = "empty") { EmptyPlaylist() }
            }
        }
    }
}
