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

package me.knighthat.kreate3.notification

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import me.knighthat.kreate3.R
import me.knighthat.kreate3.scrobble.FlushResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ListenFailureMessagesTest {

    @Test
    fun anUnverifiedEmailIsToldOnceUnlessTheUserAsks() = runTest {
        val notifier = Notifier(scope = backgroundScope)
        val shown = mutableListOf<Message>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            notifier.messages.collect { shown += it }
        }
        val failures = ListenFailureMessages(
            context = RuntimeEnvironment.getApplication(),
            notifier = notifier,
            service = R.string.listenbrainz,
            rejectedReason = R.string.error_reason_token_rejected,
        )

        repeat(2) { failures.report(FlushResult.EMAIL_NOT_VERIFIED, isReply = false) }
        repeat(2) { failures.report(FlushResult.SIGN_IN_REJECTED, isReply = false) }
        repeat(2) { failures.report(FlushResult.EMAIL_NOT_VERIFIED, isReply = true) }
        runCurrent()

        assertEquals(
            listOf(
                "Couldn't send listens: email not verified",
                "Couldn't send listens: ListenBrainz rejected the token",
                "Couldn't send listens: ListenBrainz rejected the token",
                "Couldn't send listens: email not verified",
                "Couldn't send listens: email not verified",
            ),
            shown.map { it.text },
        )
        assertEquals("Verify", shown.first().actionLabel)
        assertNotNull(shown.first().actionLink)
        assertEquals(
            listOf("Verify", null, null, "Verify", "Verify"),
            shown.map { it.actionLabel },
        )
        // An answer to the user never becomes a notification
        assertEquals(
            List(3) { AppChannel.SCROBBLER } + listOf(null, null),
            shown.map { it.channel },
        )
    }
}
