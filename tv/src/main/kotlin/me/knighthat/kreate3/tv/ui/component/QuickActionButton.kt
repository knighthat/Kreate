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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.composeapp.R as AppR

/**
 * An icon that, while it has the cursor, grows its [label] out sideways like a top bar tab and
 * fills in to a button: `onSurface` behind, `surface` for the icon and text. Without the cursor it
 * is the dimmed icon alone, with no background. One that doesn't [expand] only fills in, [label]
 * is read out but never shown.
 */
@Composable
fun QuickActionButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expand: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (isFocused) colors.onSurface else Color.Transparent)
    val content by animateColorAsState(
        if (isFocused) colors.surface else colors.onSurface.copy(alpha = UNSELECTED_ALPHA)
    )

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(fill, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = if (isFocused && expand) null else label,
            modifier = Modifier.size(24.dp),
            tint = content
        )
        AnimatedVisibility(
            visible = isFocused && expand,
            enter = expandHorizontally(),
            exit = shrinkHorizontally()
        ) {
            // Measured at its full width while the box is still narrow, else the text wraps and
            // the height animates too
            Row(Modifier.wrapContentWidth(Alignment.Start, unbounded = true)) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = label,
                    color = content,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }
    }
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@Preview
@Composable
private fun QuickActionButtonPreview() = Surface {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(16.dp)
    ) {
        QuickActionButton(AppR.drawable.play_arrow, "Play all", {})
        QuickActionButton(AppR.drawable.shuffle, "Shuffle", {})
        QuickActionButton(AppR.drawable.more_vert, "More", {}, expand = false)
    }
}
//</editor-fold>
