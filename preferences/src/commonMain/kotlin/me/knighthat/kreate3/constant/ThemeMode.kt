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
package me.knighthat.kreate3.constant

/** Declared in the order the theme choices list them. */
enum class ThemeMode {
    /** White text and accents on a black screen. */
    PITCH_BLACK,

    /** Follows the system's light/dark mode. */
    AUTOMATIC,
    LIGHT,
    DARK,

    /**
     * The `_DYNAMIC` modes take the wallpaper's colors and are shown as "Wallpaper", "Wallpaper
     * light" and "Wallpaper dark". Don't rename them to match: preferences store the enum's name.
     */
    AUTOMATIC_DYNAMIC,
    LIGHT_DYNAMIC,
    DARK_DYNAMIC,

    /**
     * Builds the palette from a seed color, using it as the primary color. Follows the system's
     * light/dark mode, the two below don't.
     */
    THUMBNAIL,
    THUMBNAIL_LIGHT,
    THUMBNAIL_DARK,

    /** The colors of the picked [ThemePreset], light or dark as [PresetBrightness] says. */
    PRESETS;

    /** Whether the colors come from a cover, in whichever light/dark mode. */
    val isThumbnail: Boolean
        get() = this == THUMBNAIL || this == THUMBNAIL_LIGHT || this == THUMBNAIL_DARK

    /** Whether the colors come from the wallpaper, in whichever light/dark mode. */
    val isWallpaper: Boolean
        get() = this == AUTOMATIC_DYNAMIC || this == LIGHT_DYNAMIC || this == DARK_DYNAMIC

    /** Whether the contrast can be picked: wallpaper colors and the presets have only one. */
    val hasContrastLevels: Boolean
        get() = !isWallpaper && this != PRESETS

    /** The contrast this mode shows when [chosen] is picked. */
    fun contrast(chosen: ContrastLevel): ContrastLevel =
        if (hasContrastLevels)
            chosen
        else
            ContrastLevel.NORMAL
}
