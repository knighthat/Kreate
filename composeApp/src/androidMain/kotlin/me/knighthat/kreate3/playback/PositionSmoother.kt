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

import android.os.SystemClock
import kotlin.math.absoluteValue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * A media controller guesses where the song is between the player's updates (every 3 seconds) and
 * snaps to the real place when one arrives, which can be a bit off the guess: the seek bars and
 * the countdown then step backward or forward. The place shown runs on the clock instead and
 * closes the gap to the controller's place gradually (over a few [TAU]), so it never stops or
 * steps. A gap of more than [MAX_GAP] (a seek, another song) goes through at once.
 */
class PositionSmoother(private val now: () -> Long = SystemClock::elapsedRealtime) {

    private var shown = -1.0
    private var lastRaw = -1L
    private var lastTime = 0L

    /** The place to show for [raw], the position the controller reports. */
    fun smooth(raw: Long): Long {
        val time = now()
        val dt = time - lastTime
        when {
            shown < 0 -> shown = raw.toDouble()
            // Called again within the same millisecond
            dt <= 0 -> return shown.toLong()
            // Paused: the controller's place doesn't move
            raw == lastRaw -> shown = raw.toDouble()
            else -> {
                shown += dt
                val gap = raw - shown
                shown = if (gap.absoluteValue.milliseconds > MAX_GAP) {
                    raw.toDouble()
                } else {
                    shown + gap * (dt.milliseconds / TAU).coerceAtMost(1.0)
                }
            }
        }
        lastRaw = raw
        lastTime = time
        return shown.toLong()
    }

    /** Forget what was shown, the song was moved on purpose. */
    fun reset() {
        shown = -1.0
    }

    companion object {

        /** The steps seen were 150-190 ms, a seek of that size is not worth easing. */
        val MAX_GAP = 400.milliseconds

        /** How long the gap takes to shrink to a third. */
        val TAU = 1.seconds
    }
}
