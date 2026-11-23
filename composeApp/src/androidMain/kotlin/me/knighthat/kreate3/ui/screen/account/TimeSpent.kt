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

package me.knighthat.kreate3.ui.screen.account

import android.content.res.Resources
import me.knighthat.kreate3.composeapp.R
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** [time] in minutes, in hours and minutes from an hour, in seconds under a minute. */
fun Resources.timeSpent(time: Duration): String {
    if (time < 1.minutes) {
        val seconds = time.inWholeSeconds.toInt()
        return getQuantityString(R.plurals.second, seconds, seconds)
    }
    val hours = time.inWholeHours.toInt()
    val minutes = (time.inWholeMinutes % 60).toInt()
    val inMinutes = getQuantityString(R.plurals.minute, minutes, minutes)
    if (hours == 0) return inMinutes

    val inHours = getQuantityString(R.plurals.hour, hours, hours)
    return if (minutes == 0) inHours else "$inHours $inMinutes"
}
