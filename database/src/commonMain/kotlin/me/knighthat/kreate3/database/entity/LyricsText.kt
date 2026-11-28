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

package me.knighthat.kreate3.database.entity

import me.knighthat.kreate3.database.deflate
import me.knighthat.kreate3.database.inflate

/** The first byte of a blob whose rest is the text's UTF-8, compressed by [deflate]. */
private const val DEFLATE: Byte = 1

/**
 * The text of stored lyrics, which the database keeps compressed, in a blob whose first byte names
 * how.
 */
internal data class LyricsText(val value: String) {

    fun toBlob(): ByteArray = byteArrayOf(DEFLATE) + deflate(value.encodeToByteArray())

    companion object {

        /** The text [toBlob] made [blob] of. */
        fun fromBlob(blob: ByteArray): LyricsText {
            require(blob.firstOrNull() == DEFLATE) { "Unknown format of stored lyrics" }
            return LyricsText(inflate(blob, 1).decodeToString())
        }
    }
}
