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
package me.knighthat.kreate3.provider.youtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The fragments found in the header of an MP4 file. */
class Mp4IndexTest {

    private fun int(value: Long, length: Int = 4) =
        ByteArray(length) { (value shr (8 * (length - 1 - it))).toByte() }

    private fun box(type: String, body: ByteArray) =
        int(8L + body.size) + type.toByteArray(Charsets.ISO_8859_1) + body

    /** @param references the size and duration of each fragment */
    private fun sidx(
        references: List<Pair<Long, Long>>,
        timescale: Long = 1000,
        firstOffset: Long = 0,
        version: Int = 0,
        flags: Long = 0,
    ): ByteArray {
        val times = if (version == 0) 4 else 8
        var body = byteArrayOf(version.toByte(), 0, 0, 0) + int(1) + int(timescale) +
                int(0, times) + int(firstOffset, times) + int(0, 2) + int(
            references.size.toLong(),
            2
        )
        references.forEach { (size, duration) ->
            body += int(size or flags) + int(duration) + int(0x90000000)
        }
        return box("sidx", body)
    }

    private fun header(sidx: ByteArray) =
        box("ftyp", ByteArray(16)) + box("moov", ByteArray(100)) + sidx

    @Test
    fun fragmentsAreFoundWithTheirBytes() {
        val data = header(sidx(listOf(161_752L to 9_948L, 161_695L to 9_984L, 1_000L to 500L)))
        val index = Mp4Index.of(data)!!

        // ftyp 24 bytes, moov 108, sidx 32 + 12 * 3 = 68
        val first = 24L + 108L + 68L
        assertEquals(listOf(0L, 9_948L, 19_932L), index.clusters.map { it.timeMs })
        assertEquals(
            listOf(first, first + 161_752, first + 161_752 + 161_695),
            index.clusters.map { it.position },
        )
    }

    @Test
    fun theFirstOffsetMovesTheFragments() {
        val data = header(sidx(listOf(100L to 10L), firstOffset = 40))

        assertEquals(24L + 108L + 32 + 12 + 40, Mp4Index.of(data)!!.clusters.single().position)
    }

    @Test
    fun timescaleChangesTheTimes() {
        val data = header(sidx(listOf(100L to 44_100L, 100L to 44_100L), timescale = 44_100))

        assertEquals(listOf(0L, 1_000L), Mp4Index.of(data)!!.clusters.map { it.timeMs })
    }

    @Test
    fun aVersionOneBoxIsRead() {
        val data = header(sidx(listOf(100L to 10L, 100L to 10L), version = 1))

        assertEquals(2, Mp4Index.of(data)!!.clusters.size)
    }

    @Test
    fun aReferenceToAnotherIndexIsNotRead() {
        val data = header(sidx(listOf(100L to 10L), flags = 0x80000000L))

        assertNull(Mp4Index.of(data))
    }

    @Test
    fun aHeaderWithoutAnIndexHasNone() {
        assertNull(Mp4Index.of(box("ftyp", ByteArray(16)) + box("moov", ByteArray(100))))
        assertNull(Mp4Index.of(ByteArray(0)))
        // Cut in the middle of the index
        assertNull(Mp4Index.of(header(sidx(listOf(100L to 10L))).copyOf(150)))
    }

    @Test
    fun theIndexIsChosenByTheFileType() {
        val data = header(sidx(listOf(100L to 10L)))

        assertEquals(1, ClusterIndex.of(data, "audio/mp4")!!.clusters.size)
        assertNull(ClusterIndex.of(data, "audio/webm"))
        assertNull(ClusterIndex.of(data, null))
        assertNull(ClusterIndex.of(data, "audio/ogg"))
    }
}
