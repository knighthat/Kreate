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
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import me.knighthat.kreate3.utils.IS_ANDROID_12_AND_UP

@Composable
actual fun dynamicColorScheme(darkTheme: Boolean): ColorScheme? {
    // Available on Android 12 and up
    if (!IS_ANDROID_12_AND_UP) return null

    val context = LocalContext.current
    return if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
}

/** How many [LightStatusBarIcons] are shown right now. */
private var lightStatusBarRequests by mutableIntStateOf(0)

/**
 * Keeps the status bar's icons light while shown, whatever the theme, for what draws a dark
 * picture under them. [SystemBarIcons] stays the only one setting them, so a change of theme
 * can't turn them back.
 */
@Composable
fun LightStatusBarIcons() {
    DisposableEffect(Unit) {
        lightStatusBarRequests++
        onDispose { lightStatusBarRequests-- }
    }
}

@Composable
actual fun SystemBarIcons(darkTheme: Boolean) {
    val window = LocalActivity.current?.window
    // enableEdgeToEdge sets the icons by the system's theme on every configuration change, like a
    // rotation: reading the configuration runs this again after it
    LocalConfiguration.current
    // Read here, so this runs again when it changes
    val lightRequested = lightStatusBarRequests > 0
    SideEffect {
        if (window == null) return@SideEffect
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !darkTheme && !lightRequested
            isAppearanceLightNavigationBars = !darkTheme
        }
    }
}
