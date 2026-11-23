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

import me.knighthat.kreate3.constant.ContrastLevel

/** The static color schemes of the app, generated from the Material Theme Builder export. */
object ColorPalettes {

    private val LIGHT_NORMAL = ColorPalette(
        primary = 0xFF6A548DL,
        onPrimary = 0xFFFFFFFFL,
        primaryContainer = 0xFFECDCFFL,
        onPrimaryContainer = 0xFF523C73L,
        secondary = 0xFF645A70L,
        onSecondary = 0xFFFFFFFFL,
        secondaryContainer = 0xFFEBDEF7L,
        onSecondaryContainer = 0xFF4C4357L,
        tertiary = 0xFF7F525BL,
        onTertiary = 0xFFFFFFFFL,
        tertiaryContainer = 0xFFFFD9DFL,
        onTertiaryContainer = 0xFF643B44L,
        error = 0xFFBA1A1AL,
        onError = 0xFFFFFFFFL,
        errorContainer = 0xFFFFDAD6L,
        onErrorContainer = 0xFF93000AL,
        background = 0xFFFEF7FFL,
        onBackground = 0xFF1D1A20L,
        surface = 0xFFFEF7FFL,
        onSurface = 0xFF1D1A20L,
        surfaceVariant = 0xFFE8E0EBL,
        onSurfaceVariant = 0xFF4A454EL,
        outline = 0xFF7B757FL,
        outlineVariant = 0xFFCBC4CFL,
        scrim = 0xFF000000L,
        inverseSurface = 0xFF322F35L,
        inverseOnSurface = 0xFFF6EEF7L,
        inversePrimary = 0xFFD5BBFCL,
        surfaceDim = 0xFFDFD8E0L,
        surfaceBright = 0xFFFEF7FFL,
        surfaceContainerLowest = 0xFFFFFFFFL,
        surfaceContainerLow = 0xFFF9F1F9L,
        surfaceContainer = 0xFFF3ECF4L,
        surfaceContainerHigh = 0xFFEDE6EEL,
        surfaceContainerHighest = 0xFFE7E0E8L,
    )

    private val LIGHT_MEDIUM = ColorPalette(
        primary = 0xFF402B61L,
        onPrimary = 0xFFFFFFFFL,
        primaryContainer = 0xFF79629CL,
        onPrimaryContainer = 0xFFFFFFFFL,
        secondary = 0xFF3B3346L,
        onSecondary = 0xFFFFFFFFL,
        secondaryContainer = 0xFF73697FL,
        onSecondaryContainer = 0xFFFFFFFFL,
        tertiary = 0xFF512A34L,
        onTertiary = 0xFFFFFFFFL,
        tertiaryContainer = 0xFF8F606AL,
        onTertiaryContainer = 0xFFFFFFFFL,
        error = 0xFF740006L,
        onError = 0xFFFFFFFFL,
        errorContainer = 0xFFCF2C27L,
        onErrorContainer = 0xFFFFFFFFL,
        background = 0xFFFEF7FFL,
        onBackground = 0xFF1D1A20L,
        surface = 0xFFFEF7FFL,
        onSurface = 0xFF131015L,
        surfaceVariant = 0xFFE8E0EBL,
        onSurfaceVariant = 0xFF39343DL,
        outline = 0xFF55515AL,
        outlineVariant = 0xFF706B75L,
        scrim = 0xFF000000L,
        inverseSurface = 0xFF322F35L,
        inverseOnSurface = 0xFFF6EEF7L,
        inversePrimary = 0xFFD5BBFCL,
        surfaceDim = 0xFFCBC4CCL,
        surfaceBright = 0xFFFEF7FFL,
        surfaceContainerLowest = 0xFFFFFFFFL,
        surfaceContainerLow = 0xFFF9F1F9L,
        surfaceContainer = 0xFFEDE6EEL,
        surfaceContainerHigh = 0xFFE1DBE3L,
        surfaceContainerHighest = 0xFFD6CFD7L,
    )

    private val LIGHT_HIGH = ColorPalette(
        primary = 0xFF362156L,
        onPrimary = 0xFFFFFFFFL,
        primaryContainer = 0xFF543E76L,
        onPrimaryContainer = 0xFFFFFFFFL,
        secondary = 0xFF30293CL,
        onSecondary = 0xFFFFFFFFL,
        secondaryContainer = 0xFF4E455AL,
        onSecondaryContainer = 0xFFFFFFFFL,
        tertiary = 0xFF46212AL,
        onTertiary = 0xFFFFFFFFL,
        tertiaryContainer = 0xFF673D46L,
        onTertiaryContainer = 0xFFFFFFFFL,
        error = 0xFF600004L,
        onError = 0xFFFFFFFFL,
        errorContainer = 0xFF98000AL,
        onErrorContainer = 0xFFFFFFFFL,
        background = 0xFFFEF7FFL,
        onBackground = 0xFF1D1A20L,
        surface = 0xFFFEF7FFL,
        onSurface = 0xFF000000L,
        surfaceVariant = 0xFFE8E0EBL,
        onSurfaceVariant = 0xFF000000L,
        outline = 0xFF2E2B33L,
        outlineVariant = 0xFF4C4750L,
        scrim = 0xFF000000L,
        inverseSurface = 0xFF322F35L,
        inverseOnSurface = 0xFFFFFFFFL,
        inversePrimary = 0xFFD5BBFCL,
        surfaceDim = 0xFFBDB7BEL,
        surfaceBright = 0xFFFEF7FFL,
        surfaceContainerLowest = 0xFFFFFFFFL,
        surfaceContainerLow = 0xFFF6EEF7L,
        surfaceContainer = 0xFFE7E0E8L,
        surfaceContainerHigh = 0xFFD9D2DAL,
        surfaceContainerHighest = 0xFFCBC4CCL,
    )

    private val DARK_NORMAL = ColorPalette(
        primary = 0xFFD5BBFCL,
        onPrimary = 0xFF3A255BL,
        primaryContainer = 0xFF523C73L,
        onPrimaryContainer = 0xFFECDCFFL,
        secondary = 0xFFCEC2DBL,
        onSecondary = 0xFF352D40L,
        secondaryContainer = 0xFF4C4357L,
        onSecondaryContainer = 0xFFEBDEF7L,
        tertiary = 0xFFF1B7C2L,
        onTertiary = 0xFF4B252EL,
        tertiaryContainer = 0xFF643B44L,
        onTertiaryContainer = 0xFFFFD9DFL,
        error = 0xFFFFB4ABL,
        onError = 0xFF690005L,
        errorContainer = 0xFF93000AL,
        onErrorContainer = 0xFFFFDAD6L,
        background = 0xFF151218L,
        onBackground = 0xFFE7E0E8L,
        surface = 0xFF151218L,
        onSurface = 0xFFE7E0E8L,
        surfaceVariant = 0xFF4A454EL,
        onSurfaceVariant = 0xFFCBC4CFL,
        outline = 0xFF958E99L,
        outlineVariant = 0xFF4A454EL,
        scrim = 0xFF000000L,
        inverseSurface = 0xFFE7E0E8L,
        inverseOnSurface = 0xFF322F35L,
        inversePrimary = 0xFF6A548DL,
        surfaceDim = 0xFF151218L,
        surfaceBright = 0xFF3B383EL,
        surfaceContainerLowest = 0xFF100D12L,
        surfaceContainerLow = 0xFF1D1A20L,
        surfaceContainer = 0xFF211E24L,
        surfaceContainerHigh = 0xFF2C292FL,
        surfaceContainerHighest = 0xFF37333AL,
    )

    private val DARK_MEDIUM = ColorPalette(
        primary = 0xFFE8D5FFL,
        onPrimary = 0xFF2F1A4FL,
        primaryContainer = 0xFF9E86C2L,
        onPrimaryContainer = 0xFF000000L,
        secondary = 0xFFE4D7F1L,
        onSecondary = 0xFF2A2235L,
        secondaryContainer = 0xFF978CA4L,
        onSecondaryContainer = 0xFF000000L,
        tertiary = 0xFFFFD1D9L,
        onTertiary = 0xFF3E1A23L,
        tertiaryContainer = 0xFFB7838DL,
        onTertiaryContainer = 0xFF000000L,
        error = 0xFFFFD2CCL,
        onError = 0xFF540003L,
        errorContainer = 0xFFFF5449L,
        onErrorContainer = 0xFF000000L,
        background = 0xFF151218L,
        onBackground = 0xFFE7E0E8L,
        surface = 0xFF151218L,
        onSurface = 0xFFFFFFFFL,
        surfaceVariant = 0xFF4A454EL,
        onSurfaceVariant = 0xFFE2DAE5L,
        outline = 0xFFB6AFBAL,
        outlineVariant = 0xFF948E98L,
        scrim = 0xFF000000L,
        inverseSurface = 0xFFE7E0E8L,
        inverseOnSurface = 0xFF2C292FL,
        inversePrimary = 0xFF533D74L,
        surfaceDim = 0xFF151218L,
        surfaceBright = 0xFF474349L,
        surfaceContainerLowest = 0xFF08070BL,
        surfaceContainerLow = 0xFF1F1C22L,
        surfaceContainer = 0xFF2A272DL,
        surfaceContainerHigh = 0xFF353137L,
        surfaceContainerHighest = 0xFF403C43L,
    )

    private val DARK_HIGH = ColorPalette(
        primary = 0xFFF7ECFFL,
        onPrimary = 0xFF000000L,
        primaryContainer = 0xFFD1B7F7L,
        onPrimaryContainer = 0xFF13002FL,
        secondary = 0xFFF7ECFFL,
        onSecondary = 0xFF000000L,
        secondaryContainer = 0xFFCABED7L,
        onSecondaryContainer = 0xFF0F0819L,
        tertiary = 0xFFFFEBEEL,
        onTertiary = 0xFF000000L,
        tertiaryContainer = 0xFFEDB4BFL,
        onTertiaryContainer = 0xFF1D0209L,
        error = 0xFFFFECE9L,
        onError = 0xFF000000L,
        errorContainer = 0xFFFFAEA4L,
        onErrorContainer = 0xFF220001L,
        background = 0xFF151218L,
        onBackground = 0xFFE7E0E8L,
        surface = 0xFF151218L,
        onSurface = 0xFFFFFFFFL,
        surfaceVariant = 0xFF4A454EL,
        onSurfaceVariant = 0xFFFFFFFFL,
        outline = 0xFFF6EDF9L,
        outlineVariant = 0xFFC7C0CBL,
        scrim = 0xFF000000L,
        inverseSurface = 0xFFE7E0E8L,
        inverseOnSurface = 0xFF000000L,
        inversePrimary = 0xFF533D74L,
        surfaceDim = 0xFF151218L,
        surfaceBright = 0xFF524F55L,
        surfaceContainerLowest = 0xFF000000L,
        surfaceContainerLow = 0xFF211E24L,
        surfaceContainer = 0xFF322F35L,
        surfaceContainerHigh = 0xFF3E3A40L,
        surfaceContainerHighest = 0xFF49454CL,
    )

    fun of(isDark: Boolean, contrastLevel: ContrastLevel): ColorPalette =
        if (isDark) {
            when (contrastLevel) {
                ContrastLevel.NORMAL -> DARK_NORMAL
                ContrastLevel.MEDIUM -> DARK_MEDIUM
                ContrastLevel.HIGH -> DARK_HIGH
            }
        } else {
            when (contrastLevel) {
                ContrastLevel.NORMAL -> LIGHT_NORMAL
                ContrastLevel.MEDIUM -> LIGHT_MEDIUM
                ContrastLevel.HIGH -> LIGHT_HIGH
            }
        }
}
