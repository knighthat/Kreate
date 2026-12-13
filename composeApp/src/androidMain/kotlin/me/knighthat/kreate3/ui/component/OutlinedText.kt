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

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.knighthat.kreate3.constant.ContrastLevel
import me.knighthat.kreate3.constant.ThemeMode
import me.knighthat.kreate3.ui.theme.KreateTheme


// Source - https://stackoverflow.com/a/78658641
// Posted by tyg, modified by community. See post 'Timeline' for change history
// Retrieved 2026-12-03, License - CC BY-SA 4.0
@Composable
fun OutlinedText(
    text: String,
    modifier: Modifier = Modifier,
    fillColor: Color = Color.Unspecified,
    outlineColor: Color,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
    outlineDrawStyle: Stroke = Stroke(),
    textModifier: Modifier = Modifier,
    fillModifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        // Left out of a selection, which would copy the text twice
        DisableSelection {
            Text(
                text = text,
                modifier = textModifier.semantics { hideFromAccessibility() },
                color = outlineColor,
                fontSize = fontSize,
                fontStyle = fontStyle,
                fontWeight = fontWeight,
                fontFamily = fontFamily,
                letterSpacing = letterSpacing,
                textDecoration = null,
                textAlign = textAlign,
                lineHeight = lineHeight,
                overflow = overflow,
                softWrap = softWrap,
                maxLines = maxLines,
                minLines = minLines,
                style = style.copy(
                    shadow = null,
                    drawStyle = outlineDrawStyle,
                ),
            )
        }

        Text(
            text = text,
            modifier = textModifier.then(fillModifier),
            color = fillColor,
            fontSize = fontSize,
            fontStyle = fontStyle,
            fontWeight = fontWeight,
            fontFamily = fontFamily,
            letterSpacing = letterSpacing,
            textDecoration = textDecoration,
            textAlign = textAlign,
            lineHeight = lineHeight,
            overflow = overflow,
            softWrap = softWrap,
            maxLines = maxLines,
            minLines = minLines,
            onTextLayout = onTextLayout,
            style = style,
        )
    }
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@Preview(name = "Light", showBackground = true)
@Preview(
    name = "Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
private annotation class OutlinedTextPreviews

@Composable
private fun PreviewFrame(content: @Composable () -> Unit) =
    KreateTheme(
        themeMode = ThemeMode.AUTOMATIC,
        contrastLevel = ContrastLevel.NORMAL,
        colorSeed = Color.Unspecified,
    ) {
        Surface(content = content)
    }

@Composable
private fun previewStroke(width: Dp) =
    Stroke(
        width = with(LocalDensity.current) { width.toPx() },
        join = StrokeJoin.Round,
    )

@OutlinedTextPreviews
@Composable
private fun OutlinedTextDefaultPreview() = PreviewFrame {
    OutlinedText(
        text = "Paper Lanterns",
        modifier = Modifier.padding(16.dp),
        fillColor = MaterialTheme.colorScheme.surface,
        outlineColor = MaterialTheme.colorScheme.onSurface,
        fontSize = 32.sp,
    )
}

@OutlinedTextPreviews
@Composable
private fun OutlinedTextWidthsPreview() = PreviewFrame {
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(1.dp, 2.dp, 4.dp, 6.dp).forEach { width ->
            OutlinedText(
                text = "Outline $width",
                fillColor = MaterialTheme.colorScheme.primary,
                outlineColor = MaterialTheme.colorScheme.onSurface,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                outlineDrawStyle = previewStroke(width),
            )
        }
    }
}

@OutlinedTextPreviews
@Composable
private fun OutlinedTextOnArtworkPreview() = PreviewFrame {
    OutlinedText(
        text = "Paper Lanterns",
        modifier = Modifier
            .background(Brush.linearGradient(listOf(Color.White, Color.Magenta, Color.Black)))
            .padding(24.dp),
        fillColor = Color.White,
        outlineColor = Color.Black,
        fontSize = 32.sp,
        fontWeight = FontWeight.Bold,
        outlineDrawStyle = previewStroke(4.dp),
    )
}

@OutlinedTextPreviews
@Composable
private fun OutlinedTextEllipsisPreview() = PreviewFrame {
    OutlinedText(
        text = "A very long song title that keeps going until it no longer fits on two lines",
        modifier = Modifier
            .width(240.dp)
            .padding(16.dp),
        fillColor = MaterialTheme.colorScheme.primaryContainer,
        outlineColor = MaterialTheme.colorScheme.onPrimaryContainer,
        fontSize = 24.sp,
        textAlign = TextAlign.Center,
        overflow = TextOverflow.Ellipsis,
        maxLines = 2,
        outlineDrawStyle = previewStroke(3.dp),
    )
}
//</editor-fold>
