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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class PlayTrackerTest {

    private val time = TestTimeSource()
    private val tracker = PlayTracker(time)

    @Test
    fun halfOfAShortSongCounts() = assertEquals(100.seconds, listenThreshold(200.seconds))

    @Test
    fun fourMinutesCountForALongSongAndAnUnknownLength() {
        assertEquals(4.minutes, listenThreshold(20.minutes))
        assertEquals(4.minutes, listenThreshold(null))
    }

    @Test
    fun aPlayCountsOnce() {
        tracker.update(true, 1f)
        time += 99.seconds
        assertFalse(tracker.countIfDue(200.seconds))
        time += 1.seconds
        assertTrue(tracker.countIfDue(200.seconds))
        assertFalse(tracker.countIfDue(200.seconds))
        assertNull(tracker.timeLeft(200.seconds))
    }

    @Test
    fun pausesAddNothing() {
        tracker.update(true, 1f)
        time += 60.seconds
        tracker.update(false, 1f)
        time += 10.minutes
        assertNull(tracker.timeLeft(200.seconds))
        tracker.update(true, 1f)
        assertEquals(40.seconds, tracker.timeLeft(200.seconds))
    }

    @Test
    fun aFasterSpeedPlaysMoreOfTheSong() {
        tracker.update(true, 2f)
        assertEquals(50.seconds, tracker.timeLeft(200.seconds))
        time += 50.seconds
        assertTrue(tracker.countIfDue(200.seconds))
    }

    @Test
    fun aResetStartsOver() {
        tracker.update(true, 1f)
        time += 100.seconds
        assertTrue(tracker.countIfDue(200.seconds))
        tracker.reset()
        assertFalse(tracker.isCounted)
        assertFalse(tracker.countIfDue(200.seconds))
    }
}
