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

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class TooltipPlacementTest {

    private val window = IntSize(1080, 2400)
    private val bubble = IntSize(400, 60)

    private fun place(button: IntRect, side: TooltipSide = TooltipSide.ABOVE): IntOffset =
        TooltipPlacement(side, gap = 10, window)
            .calculatePosition(button, window, LayoutDirection.Ltr, bubble)

    @Test
    fun aBubbleWithRoomIsCenteredAboveItsButton() {
        assertEquals(IntOffset(340, 1530), place(IntRect(480, 1600, 600, 1720)))
    }

    @Test
    fun nearTheLeftSideItStartsAtTheButtonsEdge() {
        assertEquals(IntOffset(120, 1530), place(IntRect(120, 1600, 240, 1720)))
    }

    @Test
    fun nearTheRightSideItEndsAtTheButtonsEdge() {
        assertEquals(IntOffset(560, 1530), place(IntRect(840, 1600, 960, 1720)))
    }

    @Test
    fun itStaysInsideTheWindowWhereTheButtonsEdgeWouldNot() {
        // Too close to the middle to center, too far right to start at its left edge
        val wide = IntSize(900, 60)
        val placement = TooltipPlacement(TooltipSide.ABOVE, gap = 10, window)
        val button = IntRect(300, 1600, 420, 1720)

        val x = placement.calculatePosition(button, window, LayoutDirection.Ltr, wide).x

        assertEquals(180, x)
    }

    @Test
    fun itTakesTheOtherSideWhereThereIsNoRoom() {
        assertEquals(140, place(IntRect(480, 10, 600, 130)).y)
        assertEquals(2210, place(IntRect(480, 2280, 600, 2390), TooltipSide.BELOW).y)
        assertEquals(140, place(IntRect(480, 10, 600, 130), TooltipSide.BELOW).y)
    }
}
