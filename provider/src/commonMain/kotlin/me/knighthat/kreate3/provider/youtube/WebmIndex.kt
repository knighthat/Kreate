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
 * Reads where the clusters of a WebM file are from its header: YouTube's Opus audio (itag 251)
 * carries its Cues there, which is all a seek needs.
 */
internal object WebmIndex {
    private const val SEGMENT = 0x18538067L
    private const val INFO = 0x1549A966L
    private const val TIMESTAMP_SCALE = 0x2AD7B1L
    private const val CUES = 0x1C53BB6BL
    private const val CUE_POINT = 0xBBL
    private const val CUE_TIME = 0xB3L
    private const val CUE_TRACK_POSITIONS = 0xB7L
    private const val CUE_CLUSTER_POSITION = 0xF1L

    /** What a timestamp counts when the header doesn't say: a millisecond, in nanoseconds. */
    private const val DEFAULT_SCALE = 1_000_000L
    private const val UNKNOWN = -1L

    /**
     * @param header the first bytes of the file, as many as were given: a cut element stops
     * the reading, the clusters found before it stay
     * @return `null` when [header] holds no Cues
     */
    fun of(header: ByteArray): ClusterIndex? {
        val reader = Reader(header)
        reader.elements(0, header.size.toLong())
        if (reader.cues.isEmpty()) return null
        val clusters = reader.cues
            .map {
                ClusterIndex.Cluster(
                    it.time * reader.scale / DEFAULT_SCALE,
                    reader.segmentStart + it.cluster,
                )
            }
            .sortedBy { it.position }
        return ClusterIndex(clusters)
    }

    private class RawCue(val time: Long, val cluster: Long)

    private class Reader(private val data: ByteArray) {
        var segmentStart = 0L
        var scale = DEFAULT_SCALE
        val cues = mutableListOf<RawCue>()

        private var cueTime = 0L
        private var cueCluster = UNKNOWN

        fun elements(from: Long, to: Long) {
            var at = from
            while (at < to) {
                val id = id(at) ?: return
                val sizeAt = at + id.length
                val size = size(sizeAt) ?: return
                val start = sizeAt + size.length
                val end = if (size.value == UNKNOWN) to else minOf(start + size.value, to)
                when (id.value) {
                    SEGMENT -> {
                        segmentStart = start
                        elements(start, end)
                    }

                    INFO, CUES -> elements(start, end)

                    CUE_POINT -> {
                        cueTime = 0
                        cueCluster = UNKNOWN
                        elements(start, end)
                        if (cueCluster != UNKNOWN) cues += RawCue(cueTime, cueCluster)
                    }

                    CUE_TRACK_POSITIONS -> elements(start, end)
                    TIMESTAMP_SCALE -> uint(start, end)?.let { scale = it }
                    CUE_TIME -> uint(start, end)?.let { cueTime = it }
                    CUE_CLUSTER_POSITION -> uint(start, end)?.let { cueCluster = it }
                }
                // An element cut by the end of the data, or one of unknown size, ends the reading
                if (size.value == UNKNOWN || start + size.value > to) return
                at = end
            }
        }

        private class Vint(val value: Long, val length: Int)

        private fun id(at: Long): Vint? {
            if (at >= data.size) return null
            val first = data[at.toInt()].toInt() and 0xFF
            val length = Integer.numberOfLeadingZeros(first) - 24 + 1
            if (first == 0 || length > 4 || at + length > data.size) return null
            var value = 0L
            for (i in 0 until length) value =
                (value shl 8) or (data[(at + i).toInt()].toLong() and 0xFF)
            return Vint(value, length)
        }

        private fun size(at: Long): Vint? {
            if (at >= data.size) return null
            val first = data[at.toInt()].toInt() and 0xFF
            val length = Integer.numberOfLeadingZeros(first) - 24 + 1
            if (first == 0 || at + length > data.size) return null
            var value = (first and (0xFF shr length)).toLong()
            var allOnes = value == (0xFF shr length).toLong()
            for (i in 1 until length) {
                val byte = data[(at + i).toInt()].toLong() and 0xFF
                allOnes = allOnes && byte == 0xFFL
                value = (value shl 8) or byte
            }
            return Vint(if (allOnes) UNKNOWN else value, length)
        }

        private fun uint(from: Long, to: Long): Long? {
            if (to > data.size || to - from !in 1..8) return null
            var value = 0L
            for (i in from until to) value = (value shl 8) or (data[i.toInt()].toLong() and 0xFF)
            return value
        }
    }
}
