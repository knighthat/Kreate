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

package me.knighthat.kreate3.ui.screen.settings.data

import androidx.compose.runtime.Immutable

/** What the app keeps on the device, a part of [DeviceStorage]. */
enum class StoragePart { IMAGE_CACHE, SONG_CACHE, SONG_DOWNLOADS, DOWNLOAD_COVERS, LYRICS }

/** The room [part] takes, as a number and as text. */
@Immutable
data class PartUse(val part: StoragePart, val bytes: Long, val size: String)

/**
 * The device's storage: [usedBytes] of [totalBytes] taken, [parts] of it by the app, the rest by
 * other apps and the system.
 *
 * @property app the room every part takes together, as text
 */
@Immutable
data class DeviceStorage(
    val totalBytes: Long,
    val usedBytes: Long,
    val parts: List<PartUse>,
    val total: String,
    val used: String,
    val app: String,
) {

    /** The room other apps and the system take. */
    val otherBytes: Long
        get() = (usedBytes - parts.sumOf { it.bytes }).coerceAtLeast(0)
}
