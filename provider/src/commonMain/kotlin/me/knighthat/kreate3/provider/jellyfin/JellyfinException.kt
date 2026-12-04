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
 * A request to the server failed.
 */
sealed class JellyfinException(message: String, cause: Throwable? = null) :
    Exception(message, cause) {

    /** The server didn't answer. */
    class Unreachable(cause: Throwable) : JellyfinException("Server not reached", cause)

    /** The server refused the username and password, or the saved token. */
    class Unauthorized : JellyfinException("Sign in refused")

    /** The server answered with an error [status]. */
    class Refused(val status: Int) : JellyfinException("Server answered $status")

    /** What answered doesn't speak the API. */
    class NotJellyfin(cause: Throwable? = null) :
        JellyfinException("Not a Jellyfin server", cause)
}
