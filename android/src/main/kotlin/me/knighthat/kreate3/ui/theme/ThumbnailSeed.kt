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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import me.knighthat.kreate3.ui.component.rememberSongThumbnails

/**
 * The color to seed [me.knighthat.kreate3.constant.ThemeMode.THUMBNAIL] with: the most fitting
 * color of the picture of [item]. It is [Color.Unspecified] until there is one, and the one of
 * the previous item stays while the next picture loads. Nothing is loaded while [enabled] is
 * `false`.
 *
 * The seed only lives in memory, it is worked out again for the next song.
 */
@Composable
fun rememberThumbnailSeed(item: MediaItem?, enabled: Boolean): Color {
    val context = LocalContext.current
    val models = rememberSongThumbnails(item)
    var seed by remember { mutableStateOf(Color.Unspecified) }

    LaunchedEffect(item?.mediaId, enabled) {
        if (!enabled) return@LaunchedEffect
        if (item == null) {
            seed = Color.Unspecified
            return@LaunchedEffect
        }
        seed = extractSeed(context, models) ?: Color.Unspecified
    }

    return seed
}
