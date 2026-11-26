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
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.inter
import org.jetbrains.compose.resources.Font

/** The weights a variable font is asked for. */
val weights = listOf(
    FontWeight.Thin,
    FontWeight.ExtraLight,
    FontWeight.Light,
    FontWeight.Normal,
    FontWeight.Medium,
    FontWeight.SemiBold,
    FontWeight.Bold,
    FontWeight.ExtraBold,
    FontWeight.Black,
)

/** The name of [rememberInterFontFamily], shown where the font is named. */
const val INTER_NAME = "Inter"

/**
 * The bundled Inter, a variable font with one entry per weight of [weights] (the variation is
 * taken from the weight). `inter.ttf` is in `composeResources/font`.
 */
@Composable
fun rememberInterFontFamily(): FontFamily {
    val fonts = weights.map { Font(Res.font.inter, weight = it, style = FontStyle.Normal) }
    return remember(fonts) { FontFamily(fonts) }
}
