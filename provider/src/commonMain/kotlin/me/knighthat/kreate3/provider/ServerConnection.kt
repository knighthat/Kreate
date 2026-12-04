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

package me.knighthat.kreate3.provider

import me.knighthat.kreate3.provider.opensubsonic.CertificatePin

/**
 * How to connect to a server the user set up, read at the time of each request.
 */
interface ServerConnection {

    /** Whether a server with a self-signed certificate may be trusted, see [CertificatePin]. */
    val allowSelfSigned: Boolean

    /** The self-signed certificate trusted for the server, `null` when none is. */
    val pinnedCertificate: CertificatePin?

    /** Trusts [pin] from now on, `null` forgets the trusted certificate. */
    fun pin(pin: CertificatePin?)

    /** The proxy every request to the server goes through, waits for its sign in to be read. */
    suspend fun proxy(): SourceProxy = SourceProxy.Off
}
