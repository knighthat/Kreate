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

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.takeOrElse
import me.knighthat.kreate3.constant.ThemePreset

/**
 * The hand-picked colors of a preset in one brightness, [text] is what reads on [background].
 *
 * @param selected behind the selected tab, chip or button, mixed from [primary] while unspecified
 */
private class Palette(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val background: Color,
    val text: Color,
    val selected: Color = Color.Unspecified,
)

private fun ThemePreset.palette(isDark: Boolean): Palette =
    when (this) {
        ThemePreset.EMBER ->
            if (isDark)
                Palette(
                    primary = Color(0xFFFF8A65),
                    secondary = Color(0xFFD9C2B9),
                    tertiary = Color(0xFFFFC15E),
                    background = Color(0xFF121010),
                    text = Color(0xFFEDE0DC),
                )
            else
                Palette(
                    primary = Color(0xFFB3401F),
                    secondary = Color(0xFF6F5A52),
                    tertiary = Color(0xFF8A5A00),
                    background = Color(0xFFFCFAF9),
                    text = Color(0xFF201A18),
                )

        ThemePreset.LAGOON ->
            if (isDark)
                Palette(
                    primary = Color(0xFF4FD8DE),
                    secondary = Color(0xFFB1CCCD),
                    tertiary = Color(0xFFFFB4A1),
                    background = Color(0xFF0E1213),
                    text = Color(0xFFDDE4E4),
                )
            else
                Palette(
                    primary = Color(0xFF00696E),
                    secondary = Color(0xFF4A6364),
                    tertiary = Color(0xFF9A4430),
                    background = Color(0xFFF8FBFB),
                    text = Color(0xFF171D1D),
                )

        ThemePreset.AMETHYST ->
            if (isDark)
                Palette(
                    primary = Color(0xFF3E92CC),
                    secondary = Color(0xFFEB9486),
                    tertiary = Color(0xFFEAF27C),
                    background = Color(0xFF0B0033),
                    text = Color(0xFFF4F2FF),
                )
            else
                Palette(
                    primary = Color(0xFF3E92CC),
                    secondary = Color(0xFF0C7C59),
                    tertiary = Color(0xFFC25F50),
                    background = Color(0xFFFAF9FF),
                    text = Color(0xFF0B0033),
                )

        ThemePreset.TANGERINE ->
            if (isDark)
                Palette(
                    primary = Color(0xFFFF8906),
                    secondary = Color(0xFFF25F4C),
                    tertiary = Color(0xFFE53170),
                    background = Color(0xFF0F0E17),
                    text = Color(0xFFFFFFFE),
                )
            else
                Palette(
                    primary = Color(0xFFD96F00),
                    secondary = Color(0xFFD6402D),
                    tertiary = Color(0xFFC81D5C),
                    background = Color(0xFFFFFBF7),
                    text = Color(0xFF0F0E17),
                )

        ThemePreset.INDIGO ->
            if (isDark)
                Palette(
                    primary = Color(0xFF8C75FF),
                    secondary = Color(0xFFD1D1E9),
                    tertiary = Color(0xFFE45858),
                    background = Color(0xFF1C1D24),
                    text = Color(0xFFFFFFFE),
                )
            else
                Palette(
                    primary = Color(0xFF6246EA),
                    secondary = Color(0xFF5A5A8C),
                    tertiary = Color(0xFFE45858),
                    background = Color(0xFFFFFFFE),
                    text = Color(0xFF2B2C34),
                )

        ThemePreset.BUBBLEGUM ->
            if (isDark)
                Palette(
                    primary = Color(0xFFF582AE),
                    secondary = Color(0xFF8BD3DD),
                    tertiary = Color(0xFFF3D2C1),
                    background = Color(0xFF001858),
                    text = Color(0xFFFEF6E4),
                )
            else
                Palette(
                    primary = Color(0xFFF582AE),
                    secondary = Color(0xFF8BD3DD),
                    tertiary = Color(0xFFB8735A),
                    background = Color(0xFFFEF6E4),
                    text = Color(0xFF001858),
                )

        ThemePreset.PEACOCK ->
            if (isDark)
                Palette(
                    primary = Color(0xFFF9BC60),
                    secondary = Color(0xFFABD1C6),
                    tertiary = Color(0xFFE16162),
                    background = Color(0xFF004643),
                    text = Color(0xFFFFFFFE),
                    // The gold primary mixed into this teal turns olive
                    selected = Color(0xFF12877D),
                )
            else
                Palette(
                    primary = Color(0xFFB87414),
                    secondary = Color(0xFF2F7D6C),
                    tertiary = Color(0xFFC94444),
                    background = Color(0xFFF2F7F5),
                    text = Color(0xFF001E1D),
                )

        ThemePreset.NEON ->
            if (isDark)
                Palette(
                    primary = Color(0xFF1EFC1E),
                    secondary = Color(0xFF3C887E),
                    tertiary = Color(0xFFA17C6B),
                    background = Color(0xFF242038),
                    text = Color(0xFFF7F7FF),
                )
            else
                Palette(
                    primary = Color(0xFF0F9D0F),
                    secondary = Color(0xFF3C887E),
                    tertiary = Color(0xFFA17C6B),
                    background = Color(0xFFF7F7FF),
                    text = Color(0xFF242038),
                )

        ThemePreset.BLUSH ->
            if (isDark)
                Palette(
                    primary = Color(0xFFEEBBC3),
                    secondary = Color(0xFFB8C1EC),
                    tertiary = Color(0xFFFFFFFE),
                    background = Color(0xFF232946),
                    text = Color(0xFFFFFFFE),
                )
            else
                Palette(
                    primary = Color(0xFFB35C6E),
                    secondary = Color(0xFF5A67A8),
                    tertiary = Color(0xFF232946),
                    background = Color(0xFFFFF7F8),
                    text = Color(0xFF232946),
                )

        ThemePreset.VIOLET ->
            if (isDark)
                Palette(
                    primary = Color(0xFF7F5AF0),
                    secondary = Color(0xFF72757E),
                    tertiary = Color(0xFF2CB67D),
                    background = Color(0xFF16161A),
                    text = Color(0xFFFFFFFE),
                )
            else
                Palette(
                    primary = Color(0xFF7F5AF0),
                    secondary = Color(0xFF72757E),
                    tertiary = Color(0xFF1E8F61),
                    background = Color(0xFFFFFFFE),
                    text = Color(0xFF16161A),
                )
    }

/** WCAG contrast ratio between two opaque colors. */
private fun contrast(a: Color, b: Color): Float {
    val first = a.luminance() + 0.05f
    val second = b.luminance() + 0.05f

    return maxOf(first, second) / minOf(first, second)
}

/** What reads best on [color]: white or near black. */
private fun on(color: Color): Color {
    val dark = Color(0xFF111111)

    return if (contrast(color, Color.White) >= contrast(color, dark))
        Color.White
    else
        dark
}

/**
 * The picked colors as they are, the other roles are mixed from them. Errors keep the app's own
 * colors. Presets have no contrast levels.
 */
internal fun ThemePreset.colorScheme(isDark: Boolean): ColorScheme {
    val palette = palette(isDark)
    val background = palette.background
    val text = palette.text

    /** [background] with this much of [color] in it. */
    fun mix(color: Color, amount: Float) = lerp(background, color, amount)

    val base =
        if (isDark)
            darkColorScheme()
        else
            lightColorScheme()

    return base.copy(
        primary = palette.primary,
        onPrimary = on(palette.primary),
        primaryContainer = mix(palette.primary, 0.3f),
        onPrimaryContainer = text,
        inversePrimary = palette.primary,
        secondary = palette.secondary,
        onSecondary = on(palette.secondary),
        // The selected tab, chip or button. Of the primary: a secondary is often greyish, which
        // looks washed out mixed into the background
        secondaryContainer = palette.selected.takeOrElse { mix(palette.primary, 0.38f) },
        onSecondaryContainer = text,
        tertiary = palette.tertiary,
        onTertiary = on(palette.tertiary),
        tertiaryContainer = mix(palette.tertiary, 0.3f),
        onTertiaryContainer = text,
        background = background,
        onBackground = text,
        surface = background,
        onSurface = text,
        surfaceVariant = mix(text, 0.1f),
        onSurfaceVariant = mix(text, 0.78f),
        surfaceTint = palette.primary,
        inverseSurface = text,
        inverseOnSurface = background,
        outline = mix(text, 0.45f),
        outlineVariant = mix(text, 0.2f),
        surfaceDim =
            if (isDark)
                background
            else
                mix(text, 0.12f),
        surfaceBright =
            if (isDark)
                mix(text, 0.16f)
            else
                background,
        surfaceContainerLowest = background,
        surfaceContainerLow = mix(text, 0.03f),
        surfaceContainer = mix(text, 0.06f),
        surfaceContainerHigh = mix(text, 0.09f),
        surfaceContainerHighest = mix(text, 0.12f),
    )
}
