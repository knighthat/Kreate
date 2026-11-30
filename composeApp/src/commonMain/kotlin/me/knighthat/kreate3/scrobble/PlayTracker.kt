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

package me.knighthat.kreate3.scrobble

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Playing this much of any song counts as listening to it. */
private val LONGEST_THRESHOLD = 4.minutes

/**
 * How much of a song of [duration] has to be played for it to count as listened to: half of it, or
 * 4 minutes when that is less or the length isn't known.
 */
fun listenThreshold(duration: Duration?): Duration =
    if (duration == null || !duration.isPositive())
        LONGEST_THRESHOLD
    else
        minOf(duration / 2, LONGEST_THRESHOLD)

/**
 * Adds up how much of the song of one play was played, in the song's own time: pauses, loading and
 * seeking add nothing, and a faster speed adds more. Not thread safe.
 */
class PlayTracker(private val timeSource: TimeSource = TimeSource.Monotonic) {

    private var playingSince: TimeMark? = null
    private var speed = 1f
    private var before = Duration.ZERO

    /** Whether this play counted already. */
    var isCounted = false
        private set

    /** Forgets everything, a new play starts. */
    fun reset() {
        playingSince = null
        before = Duration.ZERO
        isCounted = false
    }

    /** Call it whenever playback starts or stops, or its speed changes. */
    fun update(playing: Boolean, speed: Float) {
        before = played()
        this.speed = speed
        playingSince = if (playing) timeSource.markNow() else null
    }

    /**
     * @return `true` the one time the play of a song of [duration] has become long enough to count
     */
    fun countIfDue(duration: Duration?): Boolean {
        if (isCounted || played() < listenThreshold(duration)) return false
        isCounted = true
        return true
    }

    /**
     * Real time of playing left until the play counts, `null` while it isn't playing or when it
     * counted already.
     */
    fun timeLeft(duration: Duration?): Duration? {
        if (isCounted || playingSince == null || speed <= 0) return null
        return ((listenThreshold(duration) - played()) / speed.toDouble()).coerceAtLeast(Duration.ZERO)
    }

    private fun played(): Duration =
        before + (playingSince?.elapsedNow()?.times(speed.toDouble()) ?: Duration.ZERO)
}
