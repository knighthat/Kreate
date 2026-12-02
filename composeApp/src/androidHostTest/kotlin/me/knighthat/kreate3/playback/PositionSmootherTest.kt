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

package me.knighthat.kreate3.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PositionSmootherTest {

    private var clock = 0L
    private val smoother = PositionSmoother { clock }

    /** One frame (16 ms) later, the controller says [raw]. */
    private fun frame(raw: Long): Long {
        clock += 16
        return smoother.smooth(raw)
    }

    @Test
    fun `a step back never stops or steps the place shown`() {
        var raw = 3000L
        var last = frame(raw)
        var worst = 0L
        repeat(300) { index ->
            raw += 16
            // The controller snaps back 170 ms after a while
            if (index == 100) raw -= 170
            val shown = frame(raw)
            worst = maxOf(worst, kotlin.math.abs(shown - last - 16))
            last = shown
        }
        // Never a step, only a slight change of pace
        assertTrue("worst deviation $worst", worst <= 3)
        assertTrue(kotlin.math.abs(last - raw) <= 10)
    }

    @Test
    fun `a step forward is eased the same way`() {
        var raw = 3000L
        var last = frame(raw)
        repeat(300) { index ->
            raw += 16
            if (index == 100) raw += 80
            val shown = frame(raw)
            assertTrue(shown - last in 13..19)
            last = shown
        }
    }

    @Test
    fun `a big gap is a seek and passes through`() {
        assertEquals(60_000L, frame(60_000))
        assertEquals(10_016L, frame(10_016))
    }

    @Test
    fun `paused follows the controller`() {
        frame(5000)
        frame(5016)
        assertEquals(5016L, frame(5016))
        assertEquals(5016L, frame(5016))
    }

    @Test
    fun `reset lets a small seek back through`() {
        assertEquals(5000L, frame(5000))
        smoother.reset()
        assertEquals(4800L, frame(4800))
    }
}
