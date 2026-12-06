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
package me.knighthat.kreate3.ui.screen.home

import androidx.media3.common.MediaItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveItemsTest {

    /** The time [LiveItems.awaitFirstFetch] took on the test's clock. */
    private fun TestScope.waited(live: LiveItems): Long {
        val start = currentTime
        var done = false
        backgroundScope.launch {
            live.awaitFirstFetch()
            done = true
        }
        runCurrent()
        // In steps: the idle jump of the scheduler skips what a background scope waits for
        while (!done && currentTime - start < 5_000) {
            advanceTimeBy(100)
            runCurrent()
        }
        return if (done) currentTime - start else -1
    }

    @Test
    fun noWaitWhileNoSourceSyncs() = runTest {
        val live = LiveItems(
            backgroundScope,
            syncing = { false }) { CompletableDeferred<List<MediaItem>>().await() }

        assertEquals(0L, waited(live))
    }

    @Test
    fun waitsOnlyAsLongAsTheFetchTakes() = runTest {
        val answer = CompletableDeferred<List<MediaItem>>()
        val live = LiveItems(backgroundScope) { answer.await() }
        live.refresh()
        val start = currentTime
        var done = false
        backgroundScope.launch {
            live.awaitFirstFetch()
            done = true
        }
        advanceTimeBy(300)
        assertFalse(done)

        answer.complete(emptyList())
        runCurrent()

        assertTrue(done)
        assertEquals(300L, currentTime - start)
    }

    @Test
    fun givesUpAfterASecond() = runTest {
        val live = LiveItems(backgroundScope) { CompletableDeferred<List<MediaItem>>().await() }
        live.refresh()

        assertEquals(1_000L, waited(live))
    }

    @Test
    fun noWaitOnceFetched() = runTest {
        val live = LiveItems(backgroundScope) { emptyList() }
        live.refresh()
        runCurrent()

        assertEquals(0L, waited(live))
    }
}
