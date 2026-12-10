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
 * Where the parts of a song YouTube sends in parts start in the file (a cluster of a WebM file, a
 * fragment of an MP4 one), read from its header. A seek starts reading at one of them.
 *
 * @property clusters in file order
 */
internal class ClusterIndex(val clusters: List<Cluster>) {

    /**
     * @property timeMs when the part starts
     * @property position the byte the part starts at, from the start of the file
     */
    class Cluster(val timeMs: Long, val position: Long)

    /** The last cluster that starts at or before [position], `null` when none does. */
    fun clusterAt(position: Long): Cluster? = clusters.lastOrNull { it.position <= position }

    companion object {
        /**
         * @param header the first bytes of the file, as many as were given
         * @param mimeType of the file, like `audio/webm`
         * @return `null` when the header holds no index or the type is unknown
         */
        fun of(header: ByteArray, mimeType: String?): ClusterIndex? = when {
            mimeType == null -> null
            mimeType.startsWith("audio/webm") -> WebmIndex.of(header)
            mimeType.startsWith("audio/mp4") -> Mp4Index.of(header)
            else -> null
        }
    }
}
