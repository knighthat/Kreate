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
package me.knighthat.kreate3.ui.screen.settings.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.knighthat.kreate3.R
import me.knighthat.kreate3.ui.screen.settings.SettingsPage
import me.knighthat.kreate3.ui.theme.SystemBarIcons
import kotlin.math.hypot
import kotlin.math.max

private val ROW_CORNER = 12.dp
private val ROW_SHAPE = RoundedCornerShape(ROW_CORNER)
private const val SPREAD_MILLIS = 450

/**
 * A picked choice on its way in: its page shows in a circle growing from the tap, at [from], up to
 * the radius [reach], which covers the screen.
 */
private class Spread<T>(val choice: T, val from: Offset, val reach: Float)

/**
 * A page of color choices, every one on a row drawn in the colors it gives. The picked colors
 * then spread over the screen from the tap.
 *
 * @param colors what the first argument's row looks like while the second is the picked one; a
 * choice's colors with itself picked are the page's
 * @param isDark whether the page is dark with this choice picked
 * @param onDescribe what holding a row does, `null` for nothing
 * @param header what stands above the rows
 */
@Composable
internal fun <T : Any> ColorChoicesPage(
    title: String,
    choices: List<T>,
    selected: T,
    label: (T) -> String,
    colors: @Composable (T, T) -> ColorScheme,
    isDark: @Composable (T) -> Boolean,
    onSelect: (T) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onDescribe: ((T) -> Unit)? = null,
    header: @Composable () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val applied by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    var spread by remember { mutableStateOf<Spread<T>?>(null) }
    val progress = remember { Animatable(0f) }
    // Shared, so the page coming in is scrolled like the one it covers
    val scrollState = rememberScrollState()
    // Where the screen is, only read on a tap
    val screen = remember { mutableMapOf<Unit, Rect>() }

    fun pick(choice: T, tap: Offset) {
        if (spread != null || choice == applied) return

        val bounds = screen.getValue(Unit)
        val from = tap - bounds.topLeft
        // As far as the farthest corner
        val reach = hypot(max(from.x, bounds.width - from.x), max(from.y, bounds.height - from.y))
        spread = Spread(choice, from, reach)
        scope.launch {
            var stored = false
            try {
                progress.snapTo(0f)
                progress.animateTo(1f, tween(SPREAD_MILLIS, easing = LinearEasing))
                // Only now, so nothing changes color ahead of the circle
                select(choice)
                stored = true
                snapshotFlow { applied }.first { it == choice }
                withFrameNanos {}
            } finally {
                // Leaving the screen early still keeps the choice
                if (!stored) select(choice)
                spread = null
            }
        }
    }

    Box(modifier.onGloballyPositioned { screen[Unit] = it.boundsInRoot() }) {
        // A new page for a new choice: the old one's top bar and rows would still be animating to
        // the new colors as the cover leaves
        key(selected) {
            SettingsPage(title, onBack, scrollState = scrollState) {
                header()
                ChoiceRows(choices, selected, label, colors, ::pick, onDescribe)
            }
        }

        // The same page in the picked colors, over the current one
        spread?.let { coming ->
            // The system's bar icons follow once the circle is up there with them
            val atTop by remember(coming) {
                derivedStateOf { progress.value * coming.reach >= coming.from.y }
            }
            if (atTop)
                SystemBarIcons(isDark(coming.choice))

            MaterialTheme(
                colorScheme = colors(coming.choice, coming.choice),
                typography = MaterialTheme.typography,
            ) {
                SettingsPage(
                    title = title,
                    onBack = onBack,
                    scrollState = scrollState,
                    modifier = Modifier.drawWithContent {
                        val circle = Path().apply {
                            addOval(Rect(coming.from, coming.reach * progress.value))
                        }
                        clipPath(circle) { this@drawWithContent.drawContent() }
                    },
                ) {
                    header()
                    // As they will be once picked, so no row changes after the spread
                    ChoiceRows(choices, coming.choice, label, colors, ::pick, onDescribe)
                }
            }
        }
    }
}

@Composable
private fun <T : Any> ChoiceRows(
    choices: List<T>,
    selected: T,
    label: (T) -> String,
    colors: @Composable (T, T) -> ColorScheme,
    onSelect: (T, Offset) -> Unit,
    onDescribe: ((T) -> Unit)?,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.selectableGroup()
    ) {
        choices.forEach { option ->
            val scheme = colors(option, selected)

            // Where the row is and where it was last touched, the middle for a key press
            val place = remember { mutableMapOf<Unit, Rect>() }
            val touch = remember { mutableMapOf<Unit, Offset>() }

            ListItem(
                content = { Text(label(option)) },
                leadingContent = {
                    Icon(
                        painterResource(R.drawable.palette),
                        contentDescription = null,
                        tint = scheme.primary
                    )
                },
                trailingContent = {
                    RadioButton(
                        selected = option == selected,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = scheme.tertiary,
                            unselectedColor = scheme.tertiary,
                        ),
                    )
                },
                // background is what the pages are painted with, a Scaffold's default
                // The row is marked as selected, so the text takes its "selected" color too once picked
                colors = ListItemDefaults.colors(
                    containerColor = scheme.background,
                    contentColor = scheme.onBackground,
                    selectedContainerColor = scheme.background,
                    selectedContentColor = scheme.onBackground,
                ),
                // The app's own outline, a row's colors can match the page's. The picked one has none
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .onGloballyPositioned { place[Unit] = it.boundsInRoot() }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            // Only watches, the click is the combinedClickable's
                            val down = awaitFirstDown(requireUnconsumed = false)
                            touch[Unit] = down.position
                        }
                    }
                    .then(
                        if (option == selected)
                            Modifier
                        else
                            Modifier.border(1.dp, MaterialTheme.colorScheme.outline, ROW_SHAPE)
                    )
                    .clip(ROW_SHAPE)
                    // No ripple, the spreading colors answer the tap
                    .semantics { this.selected = option == selected }
                    .combinedClickable(
                        interactionSource = null,
                        indication = null,
                        role = Role.RadioButton,
                        onLongClick = onDescribe?.let { { it(option) } },
                        onClick = {
                            val bounds = place.getValue(Unit)
                            val tap =
                                touch.remove(Unit)?.let { bounds.topLeft + it } ?: bounds.center
                            onSelect(option, tap)
                        },
                    ),
                shapes = ListItemDefaults.shapes(
                    shape = RectangleShape,
                    selectedShape = RectangleShape,
                    pressedShape = RectangleShape,
                    focusedShape = RectangleShape,
                    hoveredShape = RectangleShape,
                    draggedShape = RectangleShape
                ),
            )
        }
    }
}
