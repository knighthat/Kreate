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

import android.content.Context
import android.content.res.Resources
import androidx.compose.runtime.Immutable
import me.knighthat.kreate3.composeapp.R
import me.knighthat.kreate3.preferences.Preferences

/**
 * The room something takes on the device out of its limit, as numbers and as text.
 *
 * @property userBytes the active user's part of [allBytes], all of it for what users share
 * @property allBytes every user's
 * @property limitBytes the most it may take, `0` while it is off, [Long.MAX_VALUE] without a limit
 * @property scaleBytes what the bar is drawn out of: [limitBytes], or with no limit the room it
 * takes and the room left on the device
 * @property limit [limitBytes] as text, the status while it is off or has no limit
 */
@Immutable
data class StorageUse(
    val userBytes: Long,
    val allBytes: Long,
    val limitBytes: Long,
    val scaleBytes: Long,
    val user: String,
    val all: String,
    val limit: String,
) {

    /** Whether other users take room this user doesn't. */
    val shared: Boolean
        get() = allBytes > userBytes

    /** Whether [limitBytes] is a size, not off or unlimited. */
    val limited: Boolean
        get() = limitBytes in 1..<Long.MAX_VALUE
}

/**
 * A [StorageUse] of [allBytes] out of [limitBytes], [userBytes] of them the active user's.
 *
 * @param binary the units of the texts, see [fileSize]
 * @param freeBytes the room left where it is kept, asked only without a limit
 */
fun Context.storageUse(
    userBytes: Long,
    allBytes: Long,
    limitBytes: Long,
    binary: Boolean,
    freeBytes: () -> Long,
): StorageUse {
    val size = { bytes: Long -> resources.fileSize(bytes, binary) }
    return StorageUse(
        userBytes = userBytes,
        allBytes = allBytes,
        limitBytes = limitBytes,
        scaleBytes = when {
            limitBytes <= 0 -> allBytes
            limitBytes == Long.MAX_VALUE -> allBytes + freeBytes()
            else -> limitBytes
        },
        user = size(userBytes),
        all = size(allBytes),
        limit = when {
            limitBytes <= 0 -> getString(R.string.status_off)
            limitBytes == Long.MAX_VALUE -> getString(R.string.status_unlimited)
            else -> size(limitBytes)
        },
    )
}

/** Unit strings of [fileSize] from bytes up, in units of 1024. */
val BINARY_UNITS = intArrayOf(
    R.string.bytes, R.string.kib, R.string.mib, R.string.gib, R.string.tib, R.string.pib,
)

/** Unit strings of [fileSize] from bytes up, in units of 1000. */
val DECIMAL_UNITS = intArrayOf(
    R.string.bytes, R.string.kb, R.string.mb, R.string.gb, R.string.tb, R.string.pb,
)

/**
 * [bytes] as a short size, in units of 1024 (KiB, MiB…) when [binary], of 1000 (kB, MB…)
 * otherwise. Like Android's short file sizes: past 900 it goes to the next unit, and it keeps two
 * digits under 1, one under 10, none above.
 */
fun Resources.fileSize(bytes: Long, binary: Boolean = Preferences.BINARY_SIZES.value): String {
    val units = if (binary) BINARY_UNITS else DECIMAL_UNITS
    val base = if (binary) 1024.0 else 1000.0
    var value = bytes.toDouble()
    var unit = 0
    while (value > 900 && unit < units.lastIndex) {
        value /= base
        unit++
    }
    val format = when {
        unit == 0 || value >= 10 -> "%.0f"
        value < 1 -> "%.2f"
        else -> "%.1f"
    }
    return getString(units[unit], format.format(configuration.locales[0], value))
}
