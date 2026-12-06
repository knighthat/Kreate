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

package me.knighthat.kreate3.source.opensubsonic

import me.knighthat.kreate3.provider.opensubsonic.ServerLyrics
import me.knighthat.kreate3.provider.opensubsonic.ServerLyrics.LyricsLine
import org.junit.Assert.assertEquals
import org.junit.Test

class OpenSubsonicLyricsSourceTest {

    @Test
    fun syncedLyricsAreWrittenAsLrc() {
        val lyrics = ServerLyrics(
            synced = true,
            language = "eng",
            lines = listOf(
                LyricsLine(0, "First"),
                LyricsLine(65_430, "Second"),
                LyricsLine(3_600_000, ""),
            ),
        )

        assertEquals("[00:00.00]First\n[01:05.43]Second\n[60:00.00]", lyrics.toText())
    }

    @Test
    fun plainLyricsAreOneLineEach() {
        val lyrics = ServerLyrics(
            synced = false,
            language = "und",
            lines = listOf(LyricsLine(null, "One"), LyricsLine(null, "Two")),
        )

        assertEquals("One\nTwo", lyrics.toText())
    }
}
