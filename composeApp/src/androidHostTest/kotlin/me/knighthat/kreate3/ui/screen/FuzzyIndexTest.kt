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

package me.knighthat.kreate3.ui.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyIndexTest {

    private data class Song(val title: String, val artist: String, val album: String)

    private val songs = listOf(
        Song("Bohemian Rhapsody", "Queen", "A Night at the Opera"),
        Song("Moonlight Sonata", "Ludwig van Beethoven", "Piano Sonatas"),
        Song("Café del Mar", "Energy 52", "Singles"),
        Song("Bad Guy", "Billie Eilish", "When We All Fall Asleep"),
        Song("Hotel California", "Eagles", "Hotel California"),
        Song("Blinding Lights", "The Weeknd", "After Hours"),
    )

    private val index = FuzzyIndex(
        songs,
        listOf<(Song) -> String>({ it.title }, { it.artist }, { it.album }),
    )

    private fun titles(query: String) = index.search(query).map { it.title }

    @Test
    fun aBlankQueryKeepsEverySongInOrder() {
        assertEquals(songs, index.search(""))
        assertEquals(songs, index.search("   "))
    }

    @Test
    fun whateverAnExactSearchKeepsIsKept() {
        assertTrue("Moonlight Sonata" in titles("moon"))
        assertTrue("Bohemian Rhapsody" in titles("rhap"))
        assertTrue("Blinding Lights" in titles("weeknd"))
        assertTrue("Bad Guy" in titles("fall asleep"))
    }

    @Test
    fun aTypoStillFindsTheSong() {
        assertEquals("Bohemian Rhapsody", titles("bohemain rapsody").first())
        assertEquals("Moonlight Sonata", titles("moonligt").first())
        assertEquals("Hotel California", titles("califronia").first())
    }

    @Test
    fun accentsAndCaseDontMatter() {
        assertEquals("Café del Mar", titles("CAFE DEL MAR").first())
        assertEquals("Café del Mar", titles("café").first())
    }

    @Test
    fun wordsFromDifferentFieldsFindTheSongInAnyOrder() {
        assertEquals("Bohemian Rhapsody", titles("queen bohemian").first())
        assertEquals("Bohemian Rhapsody", titles("bohemian queen").first())
    }

    @Test
    fun theBestMatchComesFirst() {
        val found = titles("hotel california")
        assertEquals("Hotel California", found.first())
    }

    @Test
    fun anUnrelatedQueryFindsNothing() {
        assertFalse(titles("zzzzqx").isNotEmpty())
        assertFalse(titles("xylophone").isNotEmpty())
    }

    @Test
    fun aHigherCutoffKeepsOnlyCloserMatches() {
        val loose = index.search("bohemain rapsody", cutoff = 50.0)
        val strict = index.search("bohemain rapsody", cutoff = 100.0)
        assertTrue(loose.size >= strict.size)
        assertTrue(strict.isEmpty())
    }

    @Test
    fun aShortQueryInsideALongTitleIsStillFound() {
        val found = index.search("rhap", cutoff = 95.0)
        assertEquals(listOf("Bohemian Rhapsody"), found.map { it.title })
    }
}
