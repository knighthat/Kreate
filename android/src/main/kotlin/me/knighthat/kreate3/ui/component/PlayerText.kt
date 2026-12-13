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

package me.knighthat.kreate3.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A text of the full player, outlined in the surface's color while [outlineWidth] (in dp) is above
 * `0`. [modifier] is for what holds the text, [textModifier] for the text itself.
 */
@Composable
fun PlayerText(
    text: String,
    outlineWidth: Int,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
    modifier: Modifier = Modifier,
    textModifier: Modifier = Modifier,
) {
    if (outlineWidth > 0)
        OutlinedText(
            text = text,
            modifier = modifier,
            textModifier = textModifier,
            fillColor = color,
            outlineColor = MaterialTheme.colorScheme.surface,
            style = style,
            fontWeight = fontWeight,
            textAlign = textAlign,
            overflow = overflow,
            maxLines = maxLines,
            outlineDrawStyle = Stroke(
                width = with(LocalDensity.current) { outlineWidth.dp.toPx() },
                join = StrokeJoin.Round,
            ),
        )
    else
        Text(
            text = text,
            modifier = modifier.then(textModifier),
            color = color,
            style = style,
            fontWeight = fontWeight,
            textAlign = textAlign,
            overflow = overflow,
            maxLines = maxLines,
        )
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun PlayerTextPreview() = PreviewTheme {
    Surface {
        Column {
            listOf(0, 2, 5, 10).forEach { width ->
                PlayerText(
                    text = "Paper Lanterns $width",
                    outlineWidth = width,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
//</editor-fold>
