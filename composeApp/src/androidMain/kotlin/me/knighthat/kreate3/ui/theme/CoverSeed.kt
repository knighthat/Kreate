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

package me.knighthat.kreate3.ui.theme

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import coil3.BitmapImage
import coil3.Image
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import com.materialkolor.hct.Hct
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.score.Score
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.ui.component.memoryCacheKey
import me.knighthat.kreate3.utils.IS_ANDROID_8_AND_UP
import kotlin.math.roundToInt

private const val SAMPLE_SIZE = 48
private const val PALETTE_SIZE = 32

/** How dark a cover's shade is, HCT tone: dark enough for white text on any cover. */
private const val SHADE_TONE = 30.0

/**
 * The most fitting color of the first picture of [models] that loads, like an album's cover.
 * [Color.Unspecified] until there is one, and while [models] is empty.
 */
@Composable
fun rememberCoverSeed(models: List<Any>): Color {
    val context = LocalContext.current
    var seed by remember { mutableStateOf(Color.Unspecified) }

    LaunchedEffect(models) {
        seed = models.takeIf { it.isNotEmpty() }?.let { extractSeed(context, it) }
            ?: Color.Unspecified
    }

    return seed
}

/**
 * The picture is most likely in memory already, the item that is playing shows it. It is found
 * by its key, which is what Coil caches it under. Its pixels can't be read when it is a hardware
 * bitmap, what the screens usually cache, so a copy of it is read then. Requests are made only
 * when no picture of [models] is in memory, in their order until one loads.
 */
suspend fun extractSeed(context: Context, models: List<Any>): Color? {
    val loader = SingletonImageLoader.get(context)
    val cached = models.firstNotNullOfOrNull { model ->
        memoryCacheKey(model)?.let { loader.memoryCache?.get(MemoryCache.Key(it))?.image }
    }
    val image = cached?.readable()
        ?: models.firstNotNullOfOrNull { load(context, loader, it) }
    ?: return null

    return withContext(Dispatchers.Default) {
        // The picture can be much larger than needed
        val ratio = SAMPLE_SIZE.toFloat() / maxOf(image.width, image.height)
        val bitmap = image.toBitmap(
            width = maxOf(1, (image.width * ratio).roundToInt()),
            height = maxOf(1, (image.height * ratio).roundToInt()),
            config = Bitmap.Config.ARGB_8888,
        )
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)

        val ranked = Score.score(
            QuantizerCelebi.quantize(pixels, PALETTE_SIZE),
            desired = 1,
            fallbackColorArgb = null,
        )
        ranked.firstOrNull()?.let(::Color)
    }
}

private suspend fun load(context: Context, loader: ImageLoader, model: Any): Image? {
    val request = ImageRequest.Builder(context)
        .data(model)
        .size(Size(SAMPLE_SIZE, SAMPLE_SIZE))
        .allowHardware(false)
        // The tiny picture must not take the place of the one the screens show
        .memoryCachePolicy(CachePolicy.READ_ONLY)
        .build()
    return (loader.execute(request) as? SuccessResult)?.image
}

/**
 * This picture if its pixels can be read, else a copy of it that can: a hardware bitmap's can't,
 * nor can it be drawn on a software canvas. `null` when it can't be copied.
 */
private suspend fun Image.readable(): Image? {
    val bitmap = (this as? BitmapImage)?.bitmap
    if (!IS_ANDROID_8_AND_UP || bitmap == null || bitmap.config != Bitmap.Config.HARDWARE)
        return this

    return withContext(Dispatchers.Default) {
        bitmap.copy(Bitmap.Config.ARGB_8888, false)?.asImage()
    }
}

/**
 * The dark shade of [tint] a header is filled with, dark enough for white text on any cover; the
 * theme's primary color while there is no tint. It changes smoothly to the next one.
 */
@Composable
fun rememberCoverShade(tint: Color): Color {
    val seed = tint.takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.primary
    val shade by animateColorAsState(
        remember(seed) { Color(Hct.fromInt(seed.toArgb()).withTone(SHADE_TONE).toInt()) },
        label = "cover shade",
    )
    return shade
}
