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

package me.knighthat.kreate3.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.media3.common.MediaItem
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.snackbar_this_song
import me.knighthat.kreate3.notification.Message
import me.knighthat.kreate3.playback.songTitle
import me.knighthat.kreate3.ui.navigation.LocalNavigator
import me.knighthat.kreate3.ui.screen.detail.itemName

/**
 * What a tap on the artist of a song does, like the song menu's "Go to artist" row: the artist's
 * page for one artist, a [sheet] to pick from for several. A song that names none is fetched for
 * them once, [loading] meanwhile.
 *
 * @property enabled whether there is an artist to open, or a way to find one
 * @property sheet the picker, drawn while there are several artists to pick from and nothing
 * otherwise; call it where the tap is, it has its own window
 */
internal class ArtistTap(
    val enabled: Boolean,
    val loading: Boolean,
    val onClick: () -> Unit,
    val sheet: @Composable () -> Unit,
)

/**
 * The [ArtistTap] of [item]. The page of the artist that is open is a target too, going to it
 * closes the full player over it.
 */
@Composable
internal fun rememberArtistTap(item: MediaItem): ArtistTap {
    val navigator = LocalNavigator.current
    val notifier = LocalNotifier.current
    val resources = LocalResources.current
    // The full player isn't under the song menu's overlay, its own scope outlives the picker
    val scope = rememberCoroutineScope()
    val openRoute = rememberRouteOpener(scope)
    val lookup = rememberSongLookup(item, excludeCurrent = false)
    val known = rememberSongArtists(item, excludeCurrent = false)
    val artists = known.ifEmpty { lookup.artists }
    var picking by remember(item.mediaId) { mutableStateOf(false) }

    fun open(found: List<SongArtist>) {
        if (found.size == 1) {
            openRoute(found.single().route)
        } else if (found.size > 1) {
            picking = true
        } else {
            notifier.post {
                Message(
                    resources.getString(
                        R.string.error_artist_not_found,
                        itemName(item.songTitle(), Res.string.snackbar_this_song).get()
                    )
                )
            }
        }
    }

    return ArtistTap(
        enabled = navigator != null && (artists.isNotEmpty() || lookup.needed),
        loading = lookup.loadingFor == LookupRow.ARTIST,
        onClick = {
            if (artists.isNotEmpty())
                open(artists)
            else
                lookup.resolve(LookupRow.ARTIST) { open(lookup.artists) }
        },
        sheet = {
            if (picking) CompositionLocalProvider(LocalOverlayScope provides scope) {
                ConfigSheet(
                    onDismiss = { picking = false },
                    actions = null,
                    entries = { close ->
                        ArtistPicker(artists = artists, onBack = null, close = close)
                    },
                )
            }
        },
    )
}
