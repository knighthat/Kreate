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

import me.knighthat.kreate3.constant.DefaultRepeat
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultModesTest {

    @Test
    fun `repeating one turns shuffle off`() {
        val modes = StartModes(DefaultRepeat.OFF, shuffle = true).withRepeat(DefaultRepeat.ONE)

        assertEquals(StartModes(DefaultRepeat.ONE, shuffle = false), modes)
    }

    @Test
    fun `other repeats keep shuffle`() {
        for (repeat in listOf(DefaultRepeat.OFF, DefaultRepeat.ALL)) {
            for (shuffle in listOf(false, true)) {
                val modes = StartModes(DefaultRepeat.ONE, shuffle).withRepeat(repeat)

                assertEquals(StartModes(repeat, shuffle), modes)
            }
        }
    }

    @Test
    fun `shuffling turns repeat one off`() {
        val modes = StartModes(DefaultRepeat.ONE, shuffle = false).withShuffle(true)

        assertEquals(StartModes(DefaultRepeat.OFF, shuffle = true), modes)
    }

    @Test
    fun `shuffling keeps repeat all and off`() {
        for (repeat in listOf(DefaultRepeat.OFF, DefaultRepeat.ALL)) {
            val modes = StartModes(repeat, shuffle = false).withShuffle(true)

            assertEquals(StartModes(repeat, shuffle = true), modes)
        }
    }

    @Test
    fun `turning shuffle off keeps the repeat`() {
        for (repeat in DefaultRepeat.entries) {
            val modes = StartModes(repeat, shuffle = true).withShuffle(false)

            assertEquals(StartModes(repeat, shuffle = false), modes)
        }
    }
}
