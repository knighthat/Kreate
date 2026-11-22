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

package me.knighthat.kreate3.provider.opensubsonic

import me.knighthat.kreate3.provider.CertificateException

/**
 * A self-signed certificate the user trusts for [host].
 *
 * @property fingerprint SHA-256 of the certificate, as uppercase hex pairs split by `:`
 */
data class CertificatePin(val host: String, val fingerprint: String)

/**
 * The server presented a self-signed certificate other than the one trusted for it. The
 * connection is refused until the user trusts the new one.
 */
class CertificateChangedException(
    val host: String,
    val fingerprint: String,
    val pinnedFingerprint: String,
) : CertificateException("The certificate of $host changed")

/**
 * A self-signed certificate a server presented that nobody trusted yet, for the user to look at.
 *
 * @property subject who the certificate names, like `CN=music.example.com`
 * @property notBefore start of its validity, epoch milliseconds
 * @property notAfter end of its validity, epoch milliseconds
 * @property fingerprint SHA-256 of the certificate, see `sha256`
 */
data class SelfSignedCertificate(
    val host: String,
    val subject: String,
    val notBefore: Long,
    val notAfter: Long,
    val fingerprint: String,
)

/**
 * The server presented a self-signed certificate that isn't trusted, because none was trusted for
 * it yet or self-signed certificates aren't allowed. The connection is refused until the user
 * trusts [certificate].
 */
class UntrustedSelfSignedException(
    val certificate: SelfSignedCertificate,
) : CertificateException("The certificate of ${certificate.host} is self-signed")
