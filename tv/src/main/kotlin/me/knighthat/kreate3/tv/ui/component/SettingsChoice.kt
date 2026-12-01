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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

// How strong the fill of the selected value is, over the panel
private const val SELECTED_FILL_ALPHA = 0.15f

/**
 * A setting with one of several values: a [SettingsEntry] showing the [selected] one under its
 * [title], which slides in a panel of the [options] to pick another. The cursor starts on the
 * selected one; OK picks and closes the panel, Back closes it.
 *
 * @param label the name of an option
 */
@Composable
fun <T> SettingsChoice(
    title: String,
    selected: T,
    options: List<T>,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }

    SettingsEntry(
        title = title,
        summary = label(selected),
        onClick = { isOpen = true },
        modifier = modifier
    )

    if (!isOpen) return

    SideModal(onDismiss = { isOpen = false }) { close ->
        val selectedFocus = remember { FocusRequester() }

        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(start = 16.dp, bottom = 24.dp)
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.verticalScroll(rememberScrollState())
        ) {
            options.forEach {
                Option(
                    label = label(it),
                    isSelected = it == selected,
                    onClick = {
                        onSelect(it)
                        close()
                    },
                    modifier = if (it == selected)
                        Modifier.focusRequester(selectedFocus)
                    else
                        Modifier
                )
            }
        }
        LaunchedEffect(Unit) {
            withFrameNanos { }
            runCatching { selectedFocus.requestFocus() }
        }
    }
}

/**
 * One value of a [SettingsChoice]: the whole row is filled while selected, and outlined while it
 * has the cursor.
 */
@Composable
private fun Option(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val content by animateColorAsState(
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

    Text(
        text = label,
        color = content,
        style = MaterialTheme.typography.titleMedium,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .border(2.dp, outline, shape)
            .selectable(
                selected = isSelected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 16.dp)
    )
}
