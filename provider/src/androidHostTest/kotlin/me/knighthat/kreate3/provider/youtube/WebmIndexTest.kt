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

/** The clusters found in the header of a WebM file. */
class WebmIndexTest {

    private fun element(id: Long, body: ByteArray): ByteArray {
        val idBytes = id.toString(16).let { if (it.length % 2 == 1) "0$it" else it }
            .chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        // A size in two bytes
        val size = byteArrayOf((0x40 or (body.size shr 8)).toByte(), body.size.toByte())
        return idBytes + size + body
    }

    private fun uint(value: Long): ByteArray =
        value.toString(16).let { if (it.length % 2 == 1) "0$it" else it }
            .chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private fun cue(timeMs: Long, cluster: Long) = element(
        0xBB,
        element(0xB3, uint(timeMs)) +
                element(0xB7, element(0xF7, uint(1)) + element(0xF1, uint(cluster))),
    )

    private fun header(cues: ByteArray, scale: Long? = null): ByteArray {
        val info = scale?.let { element(0x1549A966, element(0x2AD7B1, uint(it))) } ?: ByteArray(0)
        val ebml = element(0x1A45DFA3, ByteArray(8))
        // A segment of a size larger than what was read, like a file cut after its header
        val segmentBody = info + element(0x1C53BB6B, cues)
        val segmentHeader = byteArrayOf(
            0x18, 0x53, 0x80.toByte(), 0x67, 0x01, 0xFF.toByte(),
            0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()
        )
        return ebml + segmentHeader + segmentBody
    }

    @Test
    fun clustersAreFoundWithTheirBytes() {
        val data = header(cue(0, 400) + cue(10_001, 179_800) + cue(20_001, 342_900))
        val index = WebmIndex.of(data)!!

        // The segment starts after the EBML header (14 bytes) and its own header (12 bytes)
        val start = 14L + 12L
        assertEquals(listOf(0L, 10_001L, 20_001L), index.clusters.map { it.timeMs })
        assertEquals(
            listOf(start + 400, start + 179_800, start + 342_900),
            index.clusters.map { it.position })
    }

    @Test
    fun clusterAtIsTheLastOneNotAfter() {
        val data = header(cue(0, 400) + cue(10_001, 179_800))
        val index = WebmIndex.of(data)!!
        val second = index.clusters[1]

        assertNull(index.clusterAt(index.clusters[0].position - 1))
        assertEquals(index.clusters[0].timeMs, index.clusterAt(index.clusters[0].position)!!.timeMs)
        assertEquals(index.clusters[0].timeMs, index.clusterAt(second.position - 1)!!.timeMs)
        assertEquals(second.timeMs, index.clusterAt(second.position + 5_000)!!.timeMs)
    }

    @Test
    fun timestampScaleChangesTheTimes() {
        // 10 ms a tick
        val data = header(cue(1_000, 400), scale = 10_000_000)

        assertEquals(10_000L, WebmIndex.of(data)!!.clusters.single().timeMs)
    }

    @Test
    fun aHeaderWithoutCuesHasNoIndex() {
        assertNull(WebmIndex.of(element(0x1A45DFA3, ByteArray(8))))
        assertNull(WebmIndex.of(ByteArray(0)))
        assertNull(WebmIndex.of(byteArrayOf(0, 1, 2)))
    }
}
