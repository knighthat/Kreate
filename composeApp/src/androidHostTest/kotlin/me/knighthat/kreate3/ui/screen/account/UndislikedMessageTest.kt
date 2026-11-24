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
package me.knighthat.kreate3.ui.screen.account

import kotlinx.coroutines.test.runTest
import me.knighthat.kreate3.notification.MessageDuration
import me.knighthat.kreate3.ui.component.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UndislikedMessageTest {

    @Test
    fun noSongSaysNothing() = runTest {
        assertNull(undislikedMessage(emptyList()))
    }

    @Test
    fun oneSongDoneSaysSo() = runTest {
        assertEquals("Removed from dislike", undislikedMessage(listOf(null))?.text)
    }

    @Test
    fun oneSongFailedSaysWhy() = runTest {
        val message = undislikedMessage(listOf(UiText.Plain("Can't reach YouTube")))
        assertEquals("Can't reach YouTube", message?.text)
        assertEquals(MessageDuration.LONG, message?.duration)
    }

    @Test
    fun severalSongsDoneAreCounted() = runTest {
        assertEquals(
            "3 songs removed from dislike",
            undislikedMessage(listOf(null, null, null))?.text
        )
    }

    @Test
    fun severalSongsCountTheFailedOnes() = runTest {
        val message = undislikedMessage(
            listOf(null, UiText.Plain("refused"), null, UiText.Plain("unreachable")),
        )
        assertEquals("2 songs removed from dislike, 2 failed", message?.text)
        assertEquals(MessageDuration.LONG, message?.duration)
    }

    @Test
    fun severalSongsAllFailed() = runTest {
        assertEquals(
            "0 songs removed from dislike, 2 failed",
            undislikedMessage(listOf(UiText.Plain("refused"), UiText.Plain("refused")))?.text,
        )
    }
}
