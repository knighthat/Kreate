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

import me.knighthat.kreate3.constant.DefaultRepeat
import me.knighthat.kreate3.preferences.Preferences

/** The repeat and shuffle a new player starts with, never repeating one while shuffling. */
internal data class StartModes(val repeat: DefaultRepeat, val shuffle: Boolean) {

    fun withRepeat(repeat: DefaultRepeat) =
        StartModes(repeat, shuffle && repeat != DefaultRepeat.ONE)

    fun withShuffle(shuffle: Boolean) =
        StartModes(
            if (shuffle && repeat == DefaultRepeat.ONE) DefaultRepeat.OFF else repeat,
            shuffle
        )
}

/**
 * Writes the repeat and shuffle a new player starts with, keeping repeating one and shuffling
 * apart like the player does, see [KreatePlayer].
 */
object DefaultModes {

    private val current
        get() = StartModes(
            Preferences.PLAYBACK_DEFAULT_REPEAT.value,
            Preferences.PLAYBACK_DEFAULT_SHUFFLE.value,
        )

    fun setRepeat(repeat: DefaultRepeat) = write(current.withRepeat(repeat))

    fun setShuffle(shuffle: Boolean) = write(current.withShuffle(shuffle))

    private fun write(modes: StartModes) {
        Preferences.PLAYBACK_DEFAULT_REPEAT.update(modes.repeat)
        Preferences.PLAYBACK_DEFAULT_SHUFFLE.update(modes.shuffle)
    }
}
