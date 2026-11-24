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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The gap `KreateApp` leaves between the top bar and the content, see `LocalContentPadding`. */
private val BAR_GAP = 16.dp

/** The gap before a home page's rows, and the navigation's end padding, see `HomeScreen`. */
private val RAIL_GAP = 16.dp

/** How far below the content's start the fade under the top bar reaches. */
private val UNDER_BAR_FADE_LENGTH = 72.dp

/** How far in from the top and bottom edges a [verticalFadingEdges] fade reaches. */
val FADING_EDGE_LENGTH = 48.dp

/**
 * Fades what is drawn into nothing toward the top edge while [state] can scroll back, and toward
 * the bottom edge while it can scroll on, over [length]; each fade comes and goes smoothly as the
 * list reaches an end.
 */
@Composable
fun Modifier.verticalFadingEdges(
    state: ScrollableState,
    length: Dp = FADING_EDGE_LENGTH,
): Modifier {
    val top by animateFloatAsState(if (state.canScrollBackward) 1f else 0f, label = "top fade")
    val bottom by animateFloatAsState(if (state.canScrollForward) 1f else 0f, label = "bottom fade")

    return this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()

            // Never more than half the height each, a short list keeps its middle
            val height = length.toPx().coerceAtMost(size.height / 2)
            if (top > 0f)
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 1f - top),
                        1f to Color.Black,
                        startY = 0f,
                        endY = height,
                    ),
                    size = Size(size.width, height),
                    blendMode = BlendMode.DstIn,
                )
            if (bottom > 0f)
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Black,
                        1f to Color.Black.copy(alpha = 1f - bottom),
                        startY = size.height - height,
                        endY = size.height,
                    ),
                    topLeft = Offset(0f, size.height - height),
                    size = Size(size.width, height),
                    blendMode = BlendMode.DstIn,
                )
        }
}

/**
 * Scrolls what gets the cursor [margin] clear of the list's edges, so it never sits in a
 * [verticalFadingEdges] fade. Something taller than the room left is lined up with the top margin.
 */
class EdgeClearBringIntoViewSpec(private val margin: Float) : BringIntoViewSpec {

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val leading = offset - margin
        val trailing = offset + size + margin - containerSize
        return when {
            leading >= 0f && trailing <= 0f -> 0f
            size + 2 * margin > containerSize -> leading
            leading < 0f -> leading
            else -> trailing
        }
    }
}

/**
 * Fades what is drawn into nothing toward the top and start edges, so a home page's rows thin out
 * before they reach what floats over the page (Discover and the library tabs):
 *
 * - top: gone at the bottom of the top bar, which covers the first [top] of the page, and fully
 *   there [UNDER_BAR_UNDER_BAR_FADE_LENGTH] below [top];
 * - start: gone at the navigation's end edge (the page's content starts [start] in, the
 *   navigation's end padding before it) and fully there a gap past it, where the rows begin.
 *
 * The picture behind isn't touched.
 */
fun Modifier.fadeUnderBars(top: Dp, start: Dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()

        val barBottom = (top - BAR_GAP).toPx()
        val topHeight = (top + UNDER_BAR_FADE_LENGTH).toPx()
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                barBottom / topHeight to Color.Transparent,
                1f to Color.Black,
                startY = 0f,
                endY = topHeight,
            ),
            size = Size(size.width, topHeight),
            blendMode = BlendMode.DstIn,
        )

        val railEnd = (start - RAIL_GAP).toPx()
        val startWidth = (start + RAIL_GAP).toPx()
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color.Transparent,
                railEnd / startWidth to Color.Transparent,
                1f to Color.Black,
                startX = 0f,
                endX = startWidth,
            ),
            size = Size(startWidth, size.height),
            blendMode = BlendMode.DstIn,
        )
    }
