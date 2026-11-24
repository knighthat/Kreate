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

package me.knighthat.kreate3.tv.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import coil3.compose.AsyncImage
import com.eygraber.uri.toKmpUri
import me.knighthat.kreate3.ui.component.EXTRA_COVERS
import me.knighthat.kreate3.ui.component.thumbnailModel
import me.knighthat.kreate3.composeapp.R as AppR

/** Shape of a [LibraryCard]'s cover. */
private val CARD_SHAPE = RoundedCornerShape(8.dp)

/**
 * What Coil loads for the cover of [this]: its own picture, else (a playlist) the cover of its
 * most played song; `null` for none. TV has no songs of the device, so no local covers.
 */
private val MediaItem.cardCover: Any?
    get() {
        val metadata = mediaMetadata
        val uri = metadata.artworkUri?.toKmpUri()
            ?: metadata.extras?.getStringArray(EXTRA_COVERS)?.firstOrNull()?.toKmpUri()
        return thumbnailModel(uri, null)
    }

/**
 * A song, album, artist or playlist of the library as a square cover with its name and subtitle
 * under it; the cover is outlined while it has the cursor. [placeholder] shows while the cover
 * loads or when there is none.
 */
@Composable
fun LibraryCard(
    item: MediaItem,
    @DrawableRes placeholder: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val outline by animateColorAsState(
        if (isFocused) MaterialTheme.colorScheme.onSurface else Color.Transparent
    )
    val metadata = item.mediaMetadata
    val title = metadata.title?.toString().orEmpty()
    val subtitle = (metadata.subtitle ?: metadata.artist)?.toString()
    val cover = remember(item) { item.cardCover }

    Column(modifier) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(CARD_SHAPE)
                .border(3.dp, outline, CARD_SHAPE)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
        ) {
            // Under the picture, so it stays while a cover loads or there is none
            Icon(
                painter = painterResource(placeholder),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                modifier = Modifier.size(32.dp)
            )
            if (cover != null)
                AsyncImage(
                    model = cover,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp)
        )
        if (subtitle != null)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = UNSELECTED_ALPHA),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
    }
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@Preview
@Composable
private fun LibraryCardPreview() = Surface {
    val item = MediaItem.Builder()
        .setMediaId("preview")
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle("Midnight Avenue")
                .setSubtitle("Neon Harbor · 2024")
                .build()
        )
        .build()
    LibraryCard(
        item,
        AppR.drawable.album,
        onClick = {},
        modifier = Modifier
            .padding(16.dp)
            .width(160.dp)
    )
}
//</editor-fold>
