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

package me.knighthat.kreate3.font

import okio.FileSystem
import okio.IOException
import okio.Path

/**
 * Reads the table directory of a font file (TrueType, OpenType, or a collection of them, whose
 * first font is read), enough to tell a font from any other file and a variable font from a static
 * one.
 */
internal object Sfnt {

    private const val TRUE_TYPE = 0x00010000
    private const val OPEN_TYPE = 0x4F54544F // "OTTO"
    private const val APPLE_TRUE_TYPE = 0x74727565 // "true"
    private const val COLLECTION = 0x74746366 // "ttcf"

    /** The most tables a directory can claim, a real font has a few dozen. */
    private const val MAX_TABLES = 512

    /** Whether [file] is a font. */
    fun isFont(file: Path): Boolean = tables(file) != null

    /** Whether [file] is a font whose weight (and more) can be varied, it has an `fvar` table. */
    fun isVariable(file: Path): Boolean = tables(file)?.contains("fvar") == true

    /**
     * The tags of the tables of [file]'s font, `null` when it isn't one or can't be read.
     */
    fun tables(file: Path): Set<String>? = try {
        FileSystem.SYSTEM.read(file) {
            var magic = readInt()
            if (magic == COLLECTION) {
                // Version and font count, then the offset of each font's directory, read here
                // from the file's byte 16 on
                skip(8)
                val offset = readInt().toLong() and 0xFFFFFFFFL
                if (offset < 16) return@read null
                skip(offset - 16)
                magic = readInt()
            }
            if (magic != TRUE_TYPE && magic != OPEN_TYPE && magic != APPLE_TRUE_TYPE) {
                null
            } else {
                val count = readShort().toInt() and 0xFFFF
                if (count == 0 || count > MAX_TABLES) {
                    null
                } else {
                    // Search hints, then a record each: tag, checksum, offset, length
                    skip(6)
                    buildSet {
                        repeat(count) {
                            add(readString(4, Charsets.ISO_8859_1))
                            skip(12)
                        }
                    }
                }
            }
        }
    } catch (_: IOException) {
        null
    }
}
