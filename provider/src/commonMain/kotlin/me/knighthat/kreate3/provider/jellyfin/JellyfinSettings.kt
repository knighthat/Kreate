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

package me.knighthat.kreate3.provider.jellyfin

/**
 * What a [JellyfinClient] needs to know, read at the time of each request so a change applies at
 * once.
 */
interface JellyfinSettings {

    /** Nothing may contact the server while this is `false`, whatever else is set. */
    val enabled: Boolean

    /** Address of the server, with the base path it is served under, empty when not set. */
    val url: String

    /** The saved sign in, `null` when nobody is signed in. */
    suspend fun session(): JellyfinSession?
}

/**
 * A sign in: the token the server gave and the user it is of. The password is not kept.
 */
data class JellyfinSession(val userId: String, val token: String) {

    /** Without the token, which must not end up in a log. */
    override fun toString() = "JellyfinSession(userId=$userId)"
}

/**
 * How the app presents itself, the server lists its sign ins by these.
 *
 * @property deviceId stays the same for one install: the server ends a device's older token when
 * it signs in again
 */
data class JellyfinDevice(val name: String, val deviceId: String, val version: String)
