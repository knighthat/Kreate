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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eygraber.uri.Uri
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.song
import me.knighthat.kreate3.composeapp.resources.status_unknown_artist
import me.knighthat.kreate3.database.repository.ArtistRepository
import me.knighthat.kreate3.database.repository.UserArtistRepository
import me.knighthat.kreate3.source.ArtistPictures
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * [artist] as a row of a picker: its picture, its name and, when the library has songs of it, how
 * many. The library knows the name of an artist a live song didn't name, and the user's own
 * picture; an artist it doesn't have is asked for its picture at its source, once per run.
 */
@Composable
internal fun ArtistPickerRow(artist: SongArtist, onClick: () -> Unit) {
    val library = koinInject<UserArtistRepository>()
    val shared = koinInject<ArtistRepository>()
    val pictures = koinInject<ArtistPictures>()
    // Only artists the user keeps are in the library; the ones of stored songs are in the shared table
    val stored by remember(artist.id) { library.find(artist.id) }
        .collectAsStateWithLifecycle(initialValue = null)
    val known by remember(artist.id) { shared.find(artist.id) }
        .collectAsStateWithLifecycle(initialValue = null)
    val fetched by produceState<Uri?>(null, artist.id, artist.origin) {
        value = artist.origin?.let { pictures.pictureOf(artist.id, it) }
    }

    ArtistRow(
        name = artist.name ?: stored?.name ?: known?.name
        ?: stringResource(Res.string.status_unknown_artist),
        picture = stored?.thumbnail ?: known?.thumbnail ?: fetched,
        songs = stored?.songCount ?: 0,
        onClick = onClick,
    )
}

/** What [ArtistPickerRow] draws; [songs] is left out of the row while it is 0. */
@Composable
internal fun ArtistRow(name: String, picture: Uri?, songs: Int, onClick: () -> Unit) = ListItem(
    content = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    supportingContent = songs.takeIf { it > 0 }
        ?.let { { Text(pluralStringResource(Res.plurals.song, it, it)) } },
    leadingContent = {
        Thumbnail(uri = picture, shape = CircleShape, modifier = Modifier.size(48.dp))
    },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = Modifier.clickable(onClick = onClick),
)

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun ArtistRowPreview() = PreviewTheme {
    Surface {
        Column {
            ArtistRow("Paper Lanterns", picture = null, songs = 12, onClick = {})
            ArtistRow("An artist the library doesn't have", picture = null, songs = 0, onClick = {})
            ArtistRow("One song", picture = null, songs = 1, onClick = {})
        }
    }
}
//</editor-fold>
