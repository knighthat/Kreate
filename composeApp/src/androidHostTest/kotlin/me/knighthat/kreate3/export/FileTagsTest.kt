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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class FileTagsTest {

    private fun picture(type: String = TagPicture.FRONT_COVER) =
        TagPicture(byteArrayOf(1), "image/jpeg", type)

    @Test
    fun `a known value only fills a tag the file lacks`() {
        val file = FileTags(mapOf("TITLE" to listOf("File"), "ALBUM" to listOf("")))
        val song = SongTags(
            known = mapOf(
                "TITLE" to listOf("Source"),
                "ALBUM" to listOf("Album"),
                "DATE" to listOf("2020"),
            ),
        )

        assertEquals(
            mapOf(
                "TITLE" to listOf("File"),
                "ALBUM" to listOf("Album"),
                "DATE" to listOf("2020"),
            ),
            file.with(song).properties,
        )
    }

    @Test
    fun `an edit replaces the file's tag`() {
        val file = FileTags(mapOf("TITLE" to listOf("File")))
        val song = SongTags(
            edits = mapOf("TITLE" to listOf("Mine")),
            known = mapOf("TITLE" to listOf("Source")),
        )

        assertEquals(listOf("Mine"), file.with(song).properties["TITLE"])
    }

    @Test
    fun `tags the app knows nothing of stay`() {
        val file = FileTags(
            mapOf("REPLAYGAIN_TRACK_GAIN" to listOf("-3 dB"), "COMMENT" to listOf("note")),
        )

        assertEquals(file.properties, file.with(SongTags()).properties)
    }

    @Test
    fun `blank values are never written`() {
        val file = FileTags(mapOf("TITLE" to listOf("File")))
        val song = SongTags(
            edits = mapOf("TITLE" to listOf(" ")),
            known = mapOf("ALBUM" to listOf("")),
        )

        assertEquals(file.properties, file.with(song).properties)
    }

    @Test
    fun `a known cover only goes into a file without pictures`() {
        val own = picture("Back Cover")
        val known = picture()

        val withPicture = FileTags(pictures = listOf(own))
        assertSame(withPicture.pictures, withPicture.with(SongTags(knownCover = known)).pictures)
        assertEquals(listOf(known), FileTags().with(SongTags(knownCover = known)).pictures)
    }

    @Test
    fun `an edited cover takes the front cover's place`() {
        val back = picture("Back Cover")
        val file = FileTags(pictures = listOf(picture(), back, picture("")))
        val mine = picture()

        val covers = file.with(SongTags(editedCover = mine, knownCover = picture())).pictures

        assertEquals(listOf(mine, back), covers)
    }
}
