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

package me.knighthat.kreate3.discord

import kotlin.uuid.Uuid

/**
 * [count] bytes from a cryptographically secure source, for what must not be guessed: the secrets
 * of a sign in. A random [Uuid] comes from the platform's secure generator on every target.
 */
internal fun secureRandomBytes(count: Int): ByteArray {
    val bytes = ByteArray(count)
    var filled = 0
    while (filled < count) {
        val chunk = Uuid.random().toByteArray()
        val take = minOf(chunk.size, count - filled)
        chunk.copyInto(bytes, filled, 0, take)
        filled += take
    }
    return bytes
}
