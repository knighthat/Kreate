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

package me.knighthat.kreate3.ui.screen.detail

import android.content.res.Resources
import androidx.annotation.StringRes
import me.knighthat.kreate3.composeapp.R

/** [itemName] for code that can't suspend or compose, reading Android resources. */
fun Resources.itemName(name: String?, @StringRes fallback: Int): String =
    name?.let { getString(R.string.quoted, it) } ?: getString(fallback)

/** [named] for code that can't suspend or compose, reading Android resources. */
fun Resources.named(
    name: String?,
    @StringRes withName: Int,
    @StringRes without: Int,
    vararg args: Any,
): String {
    val known = name?.takeIf { it.isNotBlank() } ?: return getString(without, *args)
    return getString(withName, *args, getString(R.string.quoted, known))
}
