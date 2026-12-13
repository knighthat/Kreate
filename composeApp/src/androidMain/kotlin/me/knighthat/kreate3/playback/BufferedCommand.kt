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

package me.knighthat.kreate3.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand

/**
 * The session command the app's controller asks the player with how much of the song is loaded
 * past where it plays. The controller's own figure stands still while paused, the song loads on.
 */
object BufferedCommand {

    private const val KEY_BUFFERED = "buffered"

    val COMMAND = SessionCommand("me.knighthat.kreate3.BUFFERED", Bundle.EMPTY)

    /** The answer's extras, [millis] loaded ahead. */
    fun result(millis: Long): Bundle = Bundle().apply { putLong(KEY_BUFFERED, millis) }

    fun bufferedOf(extras: Bundle): Long = extras.getLong(KEY_BUFFERED).coerceAtLeast(0)
}
