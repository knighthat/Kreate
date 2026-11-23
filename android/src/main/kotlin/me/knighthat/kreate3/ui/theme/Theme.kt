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

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowCompat
import me.knighthat.kreate3.constant.ContrastLevel
import me.knighthat.kreate3.constant.ThemeMode
import me.knighthat.kreate3.utils.IS_ANDROID_12_AND_UP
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
 * The scheme with white on black only, for [ThemeMode.PITCH_BLACK]: text and accents are white on
 * a black screen. Containers are a few shades above black, so cards, bars and selected items
 * still stand out, and their text is white too. Secondary text and outlines are neutral greys that
 * get lighter with [contrastLevel]. Errors keep their red, so they aren't missed.
 */
private fun ColorScheme.pitchBlack(contrastLevel: ContrastLevel): ColorScheme {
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
 * @param colorSeed color used as primary by [ThemeMode.THUMBNAIL], [Color.Unspecified] means no seed
 * yet and the static scheme is used. It is runtime-only, never store it.
 * @param fontFamily the font of every text style, the bundled Inter unless the user picked one
 */
@Composable
fun KreateTheme(
    themeMode: ThemeMode,
    contrastLevel: ContrastLevel,
    colorSeed: Color,
    fontFamily: FontFamily = interFontFamily,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.AUTOMATIC, ThemeMode.AUTOMATIC_DYNAMIC, ThemeMode.THUMBNAIL -> isSystemInDarkTheme()
        ThemeMode.LIGHT, ThemeMode.LIGHT_DYNAMIC -> false
        ThemeMode.DARK, ThemeMode.DARK_DYNAMIC, ThemeMode.PITCH_BLACK -> true
    }
    val dynamicColor = themeMode == ThemeMode.AUTOMATIC_DYNAMIC
            || themeMode == ThemeMode.LIGHT_DYNAMIC
            || themeMode == ThemeMode.DARK_DYNAMIC

    val colorScheme = when {
        themeMode == ThemeMode.THUMBNAIL && colorSeed.isSpecified -> seededColorScheme(
            seedColor = colorSeed,
            isDark = darkTheme,
            contrastLevel = contrastLevel.seedContrast,
        )

        themeMode == ThemeMode.PITCH_BLACK ->
            staticColorScheme(darkTheme = true, contrastLevel).pitchBlack(contrastLevel)

        // Dynamic color is available on Android 12+, it has no contrast levels
        dynamicColor && contrastLevel == ContrastLevel.NORMAL && IS_ANDROID_12_AND_UP -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        else -> staticColorScheme(darkTheme, contrastLevel)
    }

    // Edge-to-edge picks the bar icons from the system's mode, a theme forced to dark or light
    // (Pitch black on a light phone) would get unreadable icons
    val window = LocalActivity.current?.window
    SideEffect {
        if (window == null) return@SideEffect
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalChartColors provides chartColors(darkTheme)) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = remember(fontFamily) { appTypography(fontFamily) },
            content = content
        )
    }
}

/** How a seeded scheme, like [ThemeMode.THUMBNAIL]'s, takes this level. */
internal val ContrastLevel.seedContrast: Double
    get() = when (this) {
        ContrastLevel.NORMAL -> 0.0
        ContrastLevel.MEDIUM -> 0.5
        ContrastLevel.HIGH -> 1.0
    }
