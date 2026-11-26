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

import androidx.compose.runtime.Immutable
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.bytes
import me.knighthat.kreate3.composeapp.resources.gb
import me.knighthat.kreate3.composeapp.resources.gib
import me.knighthat.kreate3.composeapp.resources.kb
import me.knighthat.kreate3.composeapp.resources.kib
import me.knighthat.kreate3.composeapp.resources.mb
import me.knighthat.kreate3.composeapp.resources.mib
import me.knighthat.kreate3.composeapp.resources.pb
import me.knighthat.kreate3.composeapp.resources.pib
import me.knighthat.kreate3.composeapp.resources.status_off
import me.knighthat.kreate3.composeapp.resources.status_unlimited
import me.knighthat.kreate3.composeapp.resources.tb
import me.knighthat.kreate3.composeapp.resources.tib
import me.knighthat.kreate3.preferences.Preferences
import org.jetbrains.compose.resources.getString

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
suspend fun storageUse(
    userBytes: Long,
    allBytes: Long,
    limitBytes: Long,
    binary: Boolean,
    freeBytes: () -> Long,
): StorageUse {
    val size: suspend (Long) -> String = { bytes -> fileSize(bytes, binary).get() }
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
            limitBytes <= 0 -> getString(Res.string.status_off)
            limitBytes == Long.MAX_VALUE -> getString(Res.string.status_unlimited)
            else -> size(limitBytes)
        },
    )
}

/** Unit strings of [fileSize] from bytes up, in units of 1024. */
val BINARY_UNITS = listOf(
    Res.string.bytes,
    Res.string.kib,
    Res.string.mib,
    Res.string.gib,
    Res.string.tib,
    Res.string.pib,
)

/** Unit strings of [fileSize] from bytes up, in units of 1000. */
val DECIMAL_UNITS = listOf(
    Res.string.bytes, Res.string.kb, Res.string.mb, Res.string.gb, Res.string.tb, Res.string.pb,
)

/**
 * [bytes] as a short size, in units of 1024 (KiB, MiB…) when [binary], of 1000 (kB, MB…)
 * otherwise. Like Android's short file sizes: past 900 it goes to the next unit, and it keeps two
 * digits under 1, one under 10, none above.
 */
fun fileSize(bytes: Long, binary: Boolean = Preferences.BINARY_SIZES.value): UiText {
    val units = if (binary) BINARY_UNITS else DECIMAL_UNITS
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
    return UiText.Res(units[unit], decimalText(value, digits))
}
