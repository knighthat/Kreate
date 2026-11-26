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

package me.knighthat.kreate3.auto

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.toBitmap
import com.eygraber.uri.toKmpUri
import com.eygraber.uri.Uri as KmpUri

/** Query parameter holding the address of the cover, see `autoArtworkUri`. */
const val ARTWORK_SOURCE_PARAM = "source"

/** Path of every cover address, see `autoArtworkUri`. */
const val ARTWORK_COVER_PATH = "cover"

/** What the authority of the cover provider ends with, it is the package's followed by this. */
const val ARTWORK_AUTHORITY_SUFFIX = ".artwork"

/**
 * The cover at [source], drawn at most [size] wide and high, as a bitmap whose pixels can be
 * read; `null` when it can't be loaded.
 *
 * @param source what the image loader takes, an address or a song's local cover
 * @param precision [Precision.INEXACT] to leave a smaller picture at its size
 */
suspend fun Context.cover(
    source: Any,
    size: Int,
    precision: Precision = Precision.EXACT,
): Bitmap? {
    val request = ImageRequest.Builder(this)
        .data(source)
        .size(size)
        .precision(precision)
        // Compressed afterwards, a hardware bitmap can't be read
        .allowHardware(false)
        .build()
    val result = SingletonImageLoader.get(this).execute(request)
    return (result as? SuccessResult)?.image?.toBitmap()
}

/**
 * The cover an address of [ArtworkProvider] stands for, the address itself for any other. The
 * app loads the original at the size it draws, not the provider's copy. `null` for the address
 * of a song of this device that came without a cover, see [withServedArtwork].
 */
fun Uri.coverSource(): KmpUri? =
    if (isServedCover) getQueryParameter(ARTWORK_SOURCE_PARAM)?.toKmpUri() else toKmpUri()

/** [coverSource] of an address that isn't Media3's. */
fun KmpUri.coverSource(): KmpUri? =
    if (isServedCover) getQueryParameter(ARTWORK_SOURCE_PARAM)?.toKmpUri() else this

val KmpUri.isServedCover: Boolean
    get() = scheme == ContentResolver.SCHEME_CONTENT
            && authority?.endsWith(ARTWORK_AUTHORITY_SUFFIX) == true
            && pathSegments == listOf(ARTWORK_COVER_PATH)

// Told apart without a Context, the authority is the package's followed by this
val Uri.isServedCover: Boolean
    get() = scheme == ContentResolver.SCHEME_CONTENT
            && authority?.endsWith(ARTWORK_AUTHORITY_SUFFIX) == true
            && pathSegments == listOf(ARTWORK_COVER_PATH)
