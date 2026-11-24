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

import android.content.res.Resources
import me.knighthat.kreate3.composeapp.R
import me.knighthat.kreate3.preferences.Preferences

private val BINARY_UNIT_RES = intArrayOf(
    R.string.bytes, R.string.kib, R.string.mib, R.string.gib, R.string.tib, R.string.pib,
)

private val DECIMAL_UNIT_RES = intArrayOf(
    R.string.bytes, R.string.kb, R.string.mb, R.string.gb, R.string.tb, R.string.pb,
)

/** [fileSize] for code that can't suspend or compose, reading the units from Android resources. */
fun Resources.fileSize(bytes: Long, binary: Boolean = Preferences.BINARY_SIZES.value): String {
    val units = if (binary) BINARY_UNIT_RES else DECIMAL_UNIT_RES
    val base = if (binary) 1024.0 else 1000.0
    var value = bytes.toDouble()
    var unit = 0
    while (value > 900 && unit < units.lastIndex) {
        value /= base
        unit++
    }
    val digits = when {
        unit == 0 || value >= 10 -> 0
        value < 1 -> 2
        else -> 1
    }
    return getString(units[unit], decimalText(value, digits))
}
