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

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import com.eygraber.uri.toKmpUri
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle

/**
 * An album as a card for a grid: a square cover, the title and "artist · year" under it.
 * Icons for a local or explicit album sit above the title, their space is kept when there are
 * none. It takes the width it is given.
 *
 * A long press lifts the card above the album's menu, see [CollectionMenu]. The card stays empty
 * in the grid meanwhile.
 */
@Composable
fun AlbumItem(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Moves into the header of the album's page as it opens, it doesn't come back from there
    val shape = rememberThumbnailShape(item)
    val picture = rememberSharedPicture(albumPictureKey(item.mediaId), shape, onlyAway = true)
    val menu = rememberCollectionAnchor(item, CollectionKind.ALBUM, slides = true) {
        LiftedItemRow(item)
    }

    AlbumCard(
        item = item,
        modifier = modifier
            .then(menu.modifier)
            // Taps don't ripple on albums, artists and playlists
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = onClick,
                onLongClick = menu.onLongClick,
            ),
        pictureModifier = picture.modifier,
    )
}

/** What [AlbumItem] shows, also lifted above its menu. */
@Composable
private fun AlbumCard(
    item: MediaItem,
    modifier: Modifier = Modifier,
    pictureModifier: Modifier = Modifier,
) {
    val metadata = item.mediaMetadata
    val shape = rememberThumbnailShape(item)
    val centered by Preferences.ALBUM_CENTERED_TEXTS.collectAsStateWithLifecycle()
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start

    Column(
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        modifier = modifier,
    ) {
        Thumbnail(
            uri = metadata.artworkUri?.toKmpUri(),
            shape = shape,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .then(pictureModifier),
        )
        ItemBadges(
            item,
            reserveHeight = true,
            horizontalArrangement = Arrangement.spacedBy(
                4.dp,
                if (centered) Alignment.CenterHorizontally else Alignment.Start,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
        )
        Text(
            text = metadata.title?.toString().orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            textAlign = textAlign,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        metadata.subtitle?.let {
            Text(
                text = it.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun AlbumItemPreview() = PreviewTheme {
    val albums = previewAlbums().take(2) + previewItem("No badges", "Artist · 2022")

    Surface {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            albums.forEach { AlbumItem(it, onClick = {}, modifier = Modifier.width(120.dp)) }
        }
    }
}
//</editor-fold>
