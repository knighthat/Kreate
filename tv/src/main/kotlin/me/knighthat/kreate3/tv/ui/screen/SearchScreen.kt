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

package me.knighthat.kreate3.tv.ui.screen

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.tv.ui.component.OnScreenKeyboard
import me.knighthat.kreate3.ui.component.sourceRes
import me.knighthat.kreate3.composeapp.R as AppR
import org.jetbrains.compose.resources.stringResource as stringResourceOf

/** Share of the screen's height the keyboard takes. */
private const val KEYBOARD_HEIGHT_FRACTION = 0.2f

/**
 * What a search finds, with the way to type it at the top: the search box over the sources to
 * search, the on-screen keyboard (the sources take the width left of it) and under it Backspace,
 * Clear and Search. The row is 10% of the width in from each side, the keyboard 40% wide and 20% of the screen's height tall.
 * The search box is display only, and nothing is searched yet.
 */
@Composable
fun SearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val serverEnabled by Preferences.OPEN_SUBSONIC_ENABLED.collectAsStateWithLifecycle()
    val savedOrigin by Preferences.SEARCH_ORIGIN.collectAsStateWithLifecycle()

    // The same sources and fallback as the phone's search: the server only while it is in use
    val origins = Origin.entries.filter { it != Origin.OPEN_SUBSONIC || serverEnabled }
    val origin = Origin.entries.firstOrNull { it.name == savedOrigin }
        ?.takeIf { it in origins }
        ?: Origin.LOCAL

    SearchContent(
        query = query,
        origins = origins,
        origin = origin,
        onOriginChange = { Preferences.SEARCH_ORIGIN.update(it.name) },
        onQueryChange = onQueryChange,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchContent(
    query: String,
    origins: List<Origin>,
    origin: Origin,
    onOriginChange: (Origin) -> Unit,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboardFocus = remember { FocusRequester() }

    // Selecting the search tab is the wish to type
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { keyboardFocus.requestFocus() }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val totalWidth = maxWidth

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(horizontal = totalWidth * 0.1f)
                .padding(top = 16.dp)
        ) {
            // Takes what the keyboard leaves, and keeps its place when there is nothing to choose
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SearchBox(query)
                if (origins.size > 1) {
                    // Side by side, wrapping to the next line when the column is full
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        origins.forEach {
                            FilterChip(
                                selected = it == origin,
                                onClick = { onOriginChange(it) },
                                label = { Text(stringResourceOf(it.sourceRes)) }
                            )
                        }
                    }
                }
            }

            Column(Modifier.width(totalWidth * 0.4f)) {
                OnScreenKeyboard(
                    onType = { onQueryChange(query + it) },
                    modifier = Modifier
                        .height(LocalConfiguration.current.screenHeightDp.dp * KEYBOARD_HEIGHT_FRACTION)
                        .focusRequester(keyboardFocus)
                )
                Row(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .height(48.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ActionButton(stringResource(R.string.action_backspace)) {
                        onQueryChange(query.dropLast(1))
                    }
                    ActionButton(stringResource(AppR.string.action_clear)) { onQueryChange("") }
                    // Nothing is searched yet
                    ActionButton(stringResource(AppR.string.action_search)) {}
                }
            }
        }
    }
}

/**
 * Shows what is typed, or the hint while nothing is. It is typed on the keyboard, so it takes no
 * cursor and can't be selected.
 */
@Composable
private fun SearchBox(query: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, colors.outline, CircleShape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(AppR.drawable.search),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = colors.onSurface
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = query.ifEmpty { stringResource(R.string.tab_search) },
            color = if (query.isEmpty()) colors.onSurface.copy(alpha = 0.5f) else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * A button without a fill: it only gets an outline and its text brightens while it has the cursor.
 * The buttons of a row are as wide as each other.
 */
@Composable
private fun RowScope.ActionButton(label: String, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val outline by animateColorAsState(if (isFocused) colors.onSurface else Color.Transparent)
    val text by animateColorAsState(
        if (isFocused) colors.onSurface else colors.onSurface.copy(alpha = 0.7f)
    )
    val shape = RoundedCornerShape(8.dp)

    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clip(shape)
            .border(2.dp, outline, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = text)
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun SearchScreenPreview() =
    SearchContent("", Origin.entries, Origin.LOCAL, {}, {})
