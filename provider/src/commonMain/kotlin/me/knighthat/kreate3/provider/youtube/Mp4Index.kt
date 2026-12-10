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

/**
 * Reads where the fragments of an MP4 file are from its `sidx` box: YouTube's AAC audio (itags 139
 * and 140) has it in the header, after `ftyp` and `moov`.
 */
internal object Mp4Index {

    private const val SIDX = "sidx"
    private const val MILLIS = 1000L

    /**
     * @param header the first bytes of the file, as many as were given
     * @return `null` when [header] holds no complete `sidx` of plain references (one pointing at
     * other indexes is left out)
     */
    fun of(header: ByteArray): ClusterIndex? {
        var at = 0L
        while (at + 8 <= header.size) {
            val size = uint(header, at, 4)
            val type = String(header, (at + 4).toInt(), 4, Charsets.ISO_8859_1)
            // A box of 64-bit size or one that runs to the end of the file ends the search
            if (size < 8) return null
            if (type == SIDX) return sidx(header, at, size)
            at += size
        }
        return null
    }

    private fun sidx(data: ByteArray, start: Long, size: Long): ClusterIndex? {
        if (start + size > data.size) return null
        var at = start + 8
        val version = uint(data, at, 1).toInt()
        // Version, flags, reference id
        at += 4 + 4
        val timescale = uint(data, at, 4)
        at += 4
        if (timescale == 0L) return null
        val timeBytes = if (version == 0) 4 else 8
        var time = uint(data, at, timeBytes)
        at += timeBytes
        val firstOffset = uint(data, at, timeBytes)
        at += timeBytes
        // Reserved
        at += 2
        val count = uint(data, at, 2).toInt()
        at += 2
        if (at + count * 12L > start + size) return null

        var position = start + size + firstOffset
        val clusters = ArrayList<ClusterIndex.Cluster>(count)
        repeat(count) {
            val word = uint(data, at, 4)
            // The first bit says the reference is another sidx, not a fragment
            if (word and 0x80000000L != 0L) return null
            val duration = uint(data, at + 4, 4)
            clusters += ClusterIndex.Cluster(time * MILLIS / timescale, position)
            position += word
            time += duration
            at += 12
        }
        return ClusterIndex(clusters).takeIf { clusters.isNotEmpty() }
    }

    private fun uint(data: ByteArray, at: Long, length: Int): Long {
        var value = 0L
        for (i in 0 until length) value =
            (value shl 8) or (data[(at + i).toInt()].toLong() and 0xFF)
        return value
    }
}
