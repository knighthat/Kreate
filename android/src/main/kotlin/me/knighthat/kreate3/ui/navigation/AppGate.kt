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

package me.knighthat.kreate3.ui.navigation

import androidx.compose.runtime.Composable

/**
 * A screen a platform puts in front of the whole app (the patreon build's sign in), shown instead
 * of the app until the user passes it. A platform's `platformModule` declares one with Koin; the
 * others declare none, and `KreateActivity` then shows the app at once.
 */
fun interface AppGate {

    /** Shows [content], the app, once the user may use it, else the gate's own screen. */
    @Composable
    fun Gate(content: @Composable () -> Unit)
}
