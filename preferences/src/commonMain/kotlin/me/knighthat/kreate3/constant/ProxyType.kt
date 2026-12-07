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

package me.knighthat.kreate3.constant

/** The kind of proxy a source's requests go through. */
enum class ProxyType {
    /** An HTTP proxy, which tunnels HTTPS with `CONNECT`. */
    HTTP,

    /** A SOCKS5 proxy. */
    SOCKS;

    companion object {

        /** The kind stored as [name], [HTTP] when it names none, like an unset one. */
        fun of(name: String): ProxyType = entries.find { it.name == name } ?: HTTP
    }
}
