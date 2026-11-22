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

/**
 * What a player streams with, the network of a source: the client that goes through its proxy
 * and trusts what the user trusted. It is OkHttp's `Call.Factory` where the platform has one.
 */
expect interface StreamClient

/**
 * A problem with the certificate of a server: `java.security.cert.CertificateException` where
 * the platform has one, which TLS libraries throw and look for.
 */
expect open class CertificateException(message: String?) : Exception

/** Whether this is the TLS handshake failing or a certificate refused. */
internal expect fun Throwable.isTlsFailure(): Boolean

/** [text] in its compatibility form (NFKC): full-width letters become plain ones. */
internal expect fun normalizeCompatibility(text: String): String

/** The language and country of the device, which sets what language sources answer in. */
data class DeviceLocale(val language: String, val country: String)

/** The language the app runs in now, with the country of the device's own settings. */
internal expect fun deviceLocale(): DeviceLocale

/**
 * The country of the device's own language settings, whatever language the app is in, empty when
 * it has none.
 */
internal expect fun systemCountry(): String
