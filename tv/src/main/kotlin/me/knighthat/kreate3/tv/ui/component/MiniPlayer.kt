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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import coil3.compose.AsyncImage
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.composeapp.R as AppR

/** Share of the screen's width the mini player takes at most. */
private const val MAX_WIDTH_FRACTION = 0.3f

/** How long the cover takes to turn once while the music plays. */
private const val TURN_MILLIS = 8_000

/**
 * The song playing as a top bar button: its round cover at the start, turning while [isPlaying]
 * and standing still where it is while paused, the title over the artist beside it, at most
 * [MAX_WIDTH_FRACTION] of the screen wide. Like a tab, it is dimmed and gets an outline while it
 * has the cursor; [onClick] opens the player.
 */
@Composable
fun MiniPlayer(
    item: MediaItem,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val content by animateColorAsState(
        if (isFocused) colors.onSurface else colors.onSurface.copy(alpha = UNSELECTED_ALPHA)
    )
    val outline by animateColorAsState(if (isFocused) colors.outline else Color.Transparent)
    val maxWidth = LocalConfiguration.current.screenWidthDp.dp * MAX_WIDTH_FRACTION

    // Turns from where it stopped, a pause keeps the angle
    val angle = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            angle.animateTo(angle.value + 360f, tween(TURN_MILLIS, easing = LinearEasing))
            angle.snapTo(angle.value % 360f)
        }
    }

    val metadata = item.mediaMetadata
    val cover = remember(item) { item.cardCover }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .widthIn(max = maxWidth)
            .clip(CircleShape)
            .border(2.dp, outline, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(start = 6.dp, top = 6.dp, end = 16.dp, bottom = 6.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .rotate(angle.value)
                .clip(CircleShape)
                .background(colors.surfaceContainerHigh)
        ) {
            Icon(
                painter = painterResource(AppR.drawable.music_note),
                contentDescription = stringResource(R.string.semantic_now_playing),
                tint = content,
                modifier = Modifier.size(18.dp)
            )
            if (cover != null)
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
        }
        Column(Modifier.weight(1f, fill = false)) {
            Text(
                text = metadata.title?.toString().orEmpty(),
                color = content,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            metadata.artist?.let {
                Text(
                    text = it.toString(),
                    color = content.copy(alpha = content.alpha * 0.7f),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
