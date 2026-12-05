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

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.font.FontFamily
import me.knighthat.kreate3.constant.ContrastLevel
import me.knighthat.kreate3.constant.PresetBrightness
import me.knighthat.kreate3.constant.ThemeMode
import me.knighthat.kreate3.constant.ThemePreset
import com.materialkolor.dynamicColorScheme as seededColorScheme

private fun ColorPalette.toColorScheme(isDark: Boolean): ColorScheme =
    if (isDark) {
        darkColorScheme(
            primary = Color(primary),
            onPrimary = Color(onPrimary),
            primaryContainer = Color(primaryContainer),
            onPrimaryContainer = Color(onPrimaryContainer),
            secondary = Color(secondary),
            onSecondary = Color(onSecondary),
            secondaryContainer = Color(secondaryContainer),
            onSecondaryContainer = Color(onSecondaryContainer),
            tertiary = Color(tertiary),
            onTertiary = Color(onTertiary),
            tertiaryContainer = Color(tertiaryContainer),
            onTertiaryContainer = Color(onTertiaryContainer),
            error = Color(error),
            onError = Color(onError),
            errorContainer = Color(errorContainer),
            onErrorContainer = Color(onErrorContainer),
            background = Color(background),
            onBackground = Color(onBackground),
            surface = Color(surface),
            onSurface = Color(onSurface),
            surfaceVariant = Color(surfaceVariant),
            onSurfaceVariant = Color(onSurfaceVariant),
            outline = Color(outline),
            outlineVariant = Color(outlineVariant),
            scrim = Color(scrim),
            inverseSurface = Color(inverseSurface),
            inverseOnSurface = Color(inverseOnSurface),
            inversePrimary = Color(inversePrimary),
            surfaceDim = Color(surfaceDim),
            surfaceBright = Color(surfaceBright),
            surfaceContainerLowest = Color(surfaceContainerLowest),
            surfaceContainerLow = Color(surfaceContainerLow),
            surfaceContainer = Color(surfaceContainer),
            surfaceContainerHigh = Color(surfaceContainerHigh),
            surfaceContainerHighest = Color(surfaceContainerHighest),
        )
    } else {
        lightColorScheme(
            primary = Color(primary),
            onPrimary = Color(onPrimary),
            primaryContainer = Color(primaryContainer),
            onPrimaryContainer = Color(onPrimaryContainer),
            secondary = Color(secondary),
            onSecondary = Color(onSecondary),
            secondaryContainer = Color(secondaryContainer),
            onSecondaryContainer = Color(onSecondaryContainer),
            tertiary = Color(tertiary),
            onTertiary = Color(onTertiary),
            tertiaryContainer = Color(tertiaryContainer),
            onTertiaryContainer = Color(onTertiaryContainer),
            error = Color(error),
            onError = Color(onError),
            errorContainer = Color(errorContainer),
            onErrorContainer = Color(onErrorContainer),
            background = Color(background),
            onBackground = Color(onBackground),
            surface = Color(surface),
            onSurface = Color(onSurface),
            surfaceVariant = Color(surfaceVariant),
            onSurfaceVariant = Color(onSurfaceVariant),
            outline = Color(outline),
            outlineVariant = Color(outlineVariant),
            scrim = Color(scrim),
            inverseSurface = Color(inverseSurface),
            inverseOnSurface = Color(inverseOnSurface),
            inversePrimary = Color(inversePrimary),
            surfaceDim = Color(surfaceDim),
            surfaceBright = Color(surfaceBright),
            surfaceContainerLowest = Color(surfaceContainerLowest),
            surfaceContainerLow = Color(surfaceContainerLow),
            surfaceContainer = Color(surfaceContainer),
            surfaceContainerHigh = Color(surfaceContainerHigh),
            surfaceContainerHighest = Color(surfaceContainerHighest),
        )
    }

@Immutable
data class ColorFamily(
    val color: Color,
    val onColor: Color,
    val colorContainer: Color,
    val onColorContainer: Color
)

val unspecified_scheme = ColorFamily(
    Color.Unspecified, Color.Unspecified, Color.Unspecified, Color.Unspecified
)

private fun staticColorScheme(darkTheme: Boolean, contrastLevel: ContrastLevel): ColorScheme =
    ColorPalettes.of(darkTheme, contrastLevel).toColorScheme(darkTheme)

/**
 * The app's dark scheme, white on black only: text and accents are white on a black screen.
 * Containers are a few shades above black, so cards, bars and selected items still stand out, and
 * their text is white too. Secondary text and outlines are neutral greys that get lighter with
 * [contrastLevel]. Errors keep their red, so they aren't missed.
 */
private fun ColorScheme.onBlack(contrastLevel: ContrastLevel): ColorScheme {
    val container = Color(0xFF2E2E2E)

    return copy(
        primary = Color.White,
        onPrimary = Color.Black,
        primaryContainer = container,
        onPrimaryContainer = Color.White,
        inversePrimary = Color.Black,
        secondary = Color.White,
        onSecondary = Color.Black,
        secondaryContainer = container,
        onSecondaryContainer = Color.White,
        tertiary = Color.White,
        onTertiary = Color.Black,
        tertiaryContainer = container,
        onTertiaryContainer = Color.White,
        background = Color.Black,
        onBackground = Color.White,
        surface = Color.Black,
        onSurface = Color.White,
        surfaceVariant = Color(0xFF1F1F1F),
        onSurfaceVariant = when (contrastLevel) {
            ContrastLevel.NORMAL -> Color(0xFFBDBDBD)
            ContrastLevel.MEDIUM -> Color(0xFFD6D6D6)
            ContrastLevel.HIGH -> Color(0xFFEEEEEE)
        },
        surfaceTint = Color.Black,
        inverseSurface = Color.White,
        inverseOnSurface = Color.Black,
        outline = when (contrastLevel) {
            ContrastLevel.NORMAL -> Color(0xFF8A8A8A)
            ContrastLevel.MEDIUM -> Color(0xFFA6A6A6)
            ContrastLevel.HIGH -> Color(0xFFCCCCCC)
        },
        outlineVariant = Color(0xFF3A3A3A),
        surfaceDim = Color.Black,
        surfaceBright = Color(0xFF262626),
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0A0A0A),
        surfaceContainer = Color(0xFF121212),
        surfaceContainerHigh = Color(0xFF1A1A1A),
        surfaceContainerHighest = Color(0xFF222222),
    )
}

/**
 * The app's light scheme, [onBlack] the other way around: black on white.
 */
private fun ColorScheme.onWhite(contrastLevel: ContrastLevel): ColorScheme {
    val container = Color(0xFFD1D1D1)

    return copy(
        primary = Color.Black,
        onPrimary = Color.White,
        primaryContainer = container,
        onPrimaryContainer = Color.Black,
        inversePrimary = Color.White,
        secondary = Color.Black,
        onSecondary = Color.White,
        secondaryContainer = container,
        onSecondaryContainer = Color.Black,
        tertiary = Color.Black,
        onTertiary = Color.White,
        tertiaryContainer = container,
        onTertiaryContainer = Color.Black,
        background = Color.White,
        onBackground = Color.Black,
        surface = Color.White,
        onSurface = Color.Black,
        surfaceVariant = Color(0xFFE0E0E0),
        onSurfaceVariant = when (contrastLevel) {
            ContrastLevel.NORMAL -> Color(0xFF424242)
            ContrastLevel.MEDIUM -> Color(0xFF292929)
            ContrastLevel.HIGH -> Color(0xFF111111)
        },
        surfaceTint = Color.White,
        inverseSurface = Color.Black,
        inverseOnSurface = Color.White,
        outline = when (contrastLevel) {
            ContrastLevel.NORMAL -> Color(0xFF757575)
            ContrastLevel.MEDIUM -> Color(0xFF595959)
            ContrastLevel.HIGH -> Color(0xFF333333)
        },
        outlineVariant = Color(0xFFC5C5C5),
        surfaceDim = Color(0xFFE6E6E6),
        surfaceBright = Color.White,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF5F5F5),
        surfaceContainer = Color(0xFFEDEDED),
        surfaceContainerHigh = Color(0xFFE5E5E5),
        surfaceContainerHighest = Color(0xFFDDDDDD),
    )
}

/** The seed the app was themed with, for previews of the thumbnail modes' colors. */
val LocalColorSeed = staticCompositionLocalOf { Color.Unspecified }

/** The preset the app was themed with, for previews of [ThemeMode.PRESETS]'s colors. */
val LocalThemePreset = staticCompositionLocalOf { ThemePreset.EMBER }

/** The brightness the app was themed with, for [ThemeMode.PRESETS]. */
val LocalPresetBrightness = staticCompositionLocalOf { PresetBrightness.AUTO }

/**
 * Whether this mode shows dark colors now, the automatic ones follow the system.
 *
 * @param brightness what [ThemeMode.PRESETS] goes by, the other modes don't read it
 */
@Composable
fun ThemeMode.isDark(brightness: PresetBrightness = LocalPresetBrightness.current): Boolean =
    when (this) {
        ThemeMode.AUTOMATIC, ThemeMode.AUTOMATIC_DYNAMIC, ThemeMode.THUMBNAIL -> isSystemInDarkTheme()
        ThemeMode.PRESETS -> when (brightness) {
            PresetBrightness.LIGHT -> false
            PresetBrightness.AUTO -> isSystemInDarkTheme()
            PresetBrightness.DARK -> true
        }


        ThemeMode.LIGHT, ThemeMode.LIGHT_DYNAMIC, ThemeMode.THUMBNAIL_LIGHT -> false
        ThemeMode.DARK, ThemeMode.DARK_DYNAMIC, ThemeMode.THUMBNAIL_DARK -> true
    }

/**
 * The colors [KreateTheme] shows for these choices, also what the settings preview them with.
 *
 * @param colorSeed color used as primary by the thumbnail modes, [Color.Unspecified] means no seed
 * yet and the app's own colors are used. It is runtime-only, never store it.
 * @param preset what [ThemeMode.PRESETS] shows, the other modes don't read it
 * @param brightness see [isDark]
 */
@Composable
fun kreateColorScheme(
    themeMode: ThemeMode,
    contrastLevel: ContrastLevel,
    colorSeed: Color,
    preset: ThemePreset = LocalThemePreset.current,
    brightness: PresetBrightness = LocalPresetBrightness.current,
): ColorScheme {
    val darkTheme = themeMode.isDark(brightness)
    val contrast = themeMode.contrast(contrastLevel)

    // The platform's wallpaper colors, `null` where it has none
    val dynamicScheme =
        if (themeMode.isWallpaper)
            dynamicColorScheme(darkTheme)
        else
            null

    return when {
        themeMode.isThumbnail && colorSeed.isSpecified -> seededColorScheme(
            seedColor = colorSeed,
            isDark = darkTheme,
            contrastLevel = contrast.seedContrast,
        )

        themeMode == ThemeMode.PRESETS -> preset.colorScheme(darkTheme)

        dynamicScheme != null -> dynamicScheme

        // The app's own colors, also the thumbnail modes' without a seed
        darkTheme -> staticColorScheme(darkTheme = true, contrast).onBlack(contrast)

        else -> staticColorScheme(darkTheme = false, contrast).onWhite(contrast)
    }
}

/**
 * @param colorSeed see [kreateColorScheme]
 * @param preset see [kreateColorScheme]
 * @param brightness see [isDark]
 * @param fontFamily the font of every text style, the bundled Inter unless the app gives one
 */
@Composable
fun KreateTheme(
    themeMode: ThemeMode,
    contrastLevel: ContrastLevel,
    colorSeed: Color,
    fontFamily: FontFamily = rememberInterFontFamily(),
    preset: ThemePreset = ThemePreset.EMBER,
    brightness: PresetBrightness = PresetBrightness.AUTO,
    content: @Composable () -> Unit
) {
    val darkTheme = themeMode.isDark(brightness)
    val colorScheme =
        kreateColorScheme(themeMode, contrastLevel, colorSeed, preset, brightness)

    SystemBarIcons(darkTheme)

    CompositionLocalProvider(
        LocalChartColors provides chartColors(darkTheme),
        LocalColorSeed provides colorSeed,
        LocalThemePreset provides preset,
        LocalPresetBrightness provides brightness,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = remember(fontFamily) { appTypography(fontFamily) },
            content = content
        )
    }
}

/** How a seeded scheme, like the thumbnail modes', takes this level. */
val ContrastLevel.seedContrast: Double
    get() = when (this) {
        ContrastLevel.NORMAL -> 0.0
        ContrastLevel.MEDIUM -> 0.5
        ContrastLevel.HIGH -> 1.0
    }
