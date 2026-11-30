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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioContainerTest {

    /** The bytes of [parts]: texts as ASCII, numbers as one byte each. */
    private fun bytes(vararg parts: Any): ByteArray = parts.flatMap { part ->
        when (part) {
            is String -> part.toByteArray(Charsets.US_ASCII).toList()
            else -> listOf((part as Int).toByte())
        }
    }.toByteArray()

    private val ebml = arrayOf<Any>(0x1A, 0x45, 0xDF, 0xA3, 0x9F, 0x42, 0x82, 0x84)

    @Test
    fun `tells the containers apart by how they start`() {
        assertEquals(
            AudioContainer.MP4,
            audioContainerOf(bytes(0, 0, 0, 24, "ftypdash")),
        )
        assertEquals(AudioContainer.WEBM, audioContainerOf(bytes(*ebml, "webm")))
        assertEquals(AudioContainer.MATROSKA, audioContainerOf(bytes(*ebml, "matroska")))
        assertEquals(AudioContainer.OPUS, audioContainerOf(bytes("OggS", 0, 2, "OpusHead")))
        assertEquals(AudioContainer.OGG, audioContainerOf(bytes("OggS", 0, 2, 1, "vorbis")))
        assertEquals(AudioContainer.FLAC, audioContainerOf(bytes("fLaC", 0)))
        assertEquals(AudioContainer.WAV, audioContainerOf(bytes("RIFF", 0, 0, 0, 0, "WAVE")))
        assertEquals(AudioContainer.MP3, audioContainerOf(bytes(0xFF, 0xFB, 0x90)))
        assertEquals(AudioContainer.AAC, audioContainerOf(bytes(0xFF, 0xF1, 0x50)))
    }

    @Test
    fun `looks behind an ID3 tag`() {
        // A tag of two bytes after its header
        val header = arrayOf<Any>("ID3", 4, 0, 0, 0, 0, 0, 2, 0, 0)

        assertEquals(AudioContainer.MP3, audioContainerOf(bytes(*header, 0xFF, 0xFB)))
        assertEquals(AudioContainer.FLAC, audioContainerOf(bytes(*header, "fLaC")))
    }

    @Test
    fun `knows nothing of other files`() {
        assertNull(audioContainerOf(bytes("<html>")))
        assertNull(audioContainerOf(ByteArray(0)))
    }

    @Test
    fun `finds the Opus codec of a Matroska file`() {
        assertTrue(holdsOpus(bytes(*ebml, "webm", 0x86, 0x86, "A_OPUS")))
        assertFalse(holdsOpus(bytes(*ebml, "webm", 0x86, 0x88, "A_VORBIS")))
    }
}
