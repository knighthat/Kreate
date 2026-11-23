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
import androidx.compose.runtime.Composable

/** The colors the system picked (Android's Material You), `null` where the platform has none. */
@Composable
expect fun dynamicColorScheme(darkTheme: Boolean): ColorScheme?

/**
 * Makes the system's bars readable on [darkTheme]: edge-to-edge picks their icons from the
 * system's mode, a theme forced to dark or light (Pitch black on a light phone) would get
 * unreadable icons. Does nothing where there are no bars.
 */
@Composable
expect fun SystemBarIcons(darkTheme: Boolean)
