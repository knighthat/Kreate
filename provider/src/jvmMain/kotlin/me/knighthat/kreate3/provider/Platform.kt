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

import java.text.Normalizer
import java.util.Locale
import javax.net.ssl.SSLHandshakeException

actual typealias StreamClient = okhttp3.Call.Factory

actual typealias CertificateException = java.security.cert.CertificateException

internal actual fun Throwable.isTlsFailure(): Boolean =
    this is SSLHandshakeException || this is java.security.cert.CertificateException

internal actual fun normalizeCompatibility(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFKC)

internal actual fun deviceLocale(): DeviceLocale =
    Locale.getDefault().let { DeviceLocale(it.language, it.country) }
