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

package me.knighthat.kreate3.export

import kotlinx.coroutines.test.runTest
import me.knighthat.kreate3.database.model.Album
import me.knighthat.kreate3.database.model.Lyrics
import me.knighthat.kreate3.database.model.Song
import me.knighthat.kreate3.database.model.UserSong
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.model.LyricsSync
import me.knighthat.kreate3.model.Origin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongTagsTest {

    private val song = Song("id", Origin.YOUTUBE, name = "Title", albumPosition = 3)
    private val album = Album("album", Origin.YOUTUBE, name = "Album", year = 2020)

    private fun lyrics(text: String, sync: LyricsSync = LyricsSync.NONE) =
        Lyrics("id", text, sync, LyricsProvider.LRCLIB)

    @Test
    fun `the source's values are known ones, nothing is an edit`() {
        val tags = songTags(
            song = song,
            own = UserSong("id"),
            album = album,
            ownAlbum = null,
            artists = listOf(CreditedArtist("One", null), CreditedArtist("Two", null)),
            lyrics = null,
        )

        assertEquals(emptyMap<String, List<String>>(), tags.edits)
        assertEquals(
            mapOf(
                TagKeys.TITLE to listOf("Title"),
                TagKeys.ARTIST to listOf("One, Two"),
                TagKeys.ALBUM to listOf("Album"),
                TagKeys.TRACK_NUMBER to listOf("3"),
                TagKeys.DATE to listOf("2020"),
            ),
            tags.known,
        )
    }

    @Test
    fun `what the user changed is an edit`() {
        val tags = songTags(
            song = song,
            own = UserSong("id", name = "Mine", albumPosition = 7),
            album = album,
            ownAlbum = null,
            artists = listOf(CreditedArtist("One", "Renamed"), CreditedArtist("Two", null)),
            lyrics = null,
        )

        assertEquals(
            mapOf(
                TagKeys.TITLE to listOf("Mine"),
                TagKeys.ARTIST to listOf("Renamed, Two"),
                TagKeys.TRACK_NUMBER to listOf("7"),
            ),
            tags.edits,
        )
    }

    @Test
    fun `the song's own artists go before renamed ones`() {
        val tags = songTags(
            song = song,
            own = UserSong("id", artists = listOf("Typed")),
            album = null,
            ownAlbum = null,
            artists = listOf(CreditedArtist("One", "Renamed")),
            lyrics = null,
        )

        assertEquals(listOf("Typed"), tags.edits[TagKeys.ARTIST])
    }

    @Test
    fun `timed lyrics are written as LRC lines`() = runTest {
        val timed = lyrics("[00:01.50]First\n[01:02.05]Second", LyricsSync.LINE)

        assertEquals("[00:01.50]First\n[01:02.05]Second", taggedLyrics(timed))
    }

    @Test
    fun `plain lyrics stay as text, empty ones are left out`() = runTest {
        assertEquals("First\nSecond", taggedLyrics(lyrics("First\nSecond")))
        assertNull(taggedLyrics(lyrics("  ")))
    }

    @Test
    fun `the file is named after the artists and the title`() {
        assertEquals("A, B - Song", fileName(listOf("A", "B"), "Song"))
        assertEquals("Song", fileName(emptyList(), "Song"))
        assertEquals("AC_DC - What_", fileName(listOf("AC/DC"), "What?"))
        assertEquals("song", fileName(emptyList(), "..."))
        assertEquals(80, fileName(emptyList(), "a".repeat(200)).length)
    }
}
