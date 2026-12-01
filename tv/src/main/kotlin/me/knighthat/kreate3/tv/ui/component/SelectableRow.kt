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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

// How strong the fill of the selected row is, over the panel
private const val SELECTED_FILL_ALPHA = 0.15f

/**
 * One of the values listed in a [SideModal]: the whole row is filled while it is [isSelected], and
 * outlined while it has the cursor.
 *
 * @param role what the row is for screen readers: one of several values, or a plain button
 * @param content what the row shows, given the color its text takes: undimmed while the row is
 * selected or has the cursor, dimmed otherwise
 */
@Composable
fun SelectableRow(
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.RadioButton,
    content: @Composable RowScope.(color: Color) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val text by animateColorAsState(
        if (isSelected || isFocused)
            colors.onSurface
        else
            colors.onSurface.copy(alpha = UNSELECTED_ALPHA)
    )
    val fill by animateColorAsState(
        if (isSelected) colors.onSurface.copy(alpha = SELECTED_FILL_ALPHA) else Color.Transparent
    )
    val outline by animateColorAsState(if (isFocused) colors.onSurface else Color.Transparent)
    val shape = RoundedCornerShape(12.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .border(2.dp, outline, shape)
            .selectable(
                selected = isSelected,
                interactionSource = interactionSource,
                indication = null,
                role = role,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        content(text)
    }
}
