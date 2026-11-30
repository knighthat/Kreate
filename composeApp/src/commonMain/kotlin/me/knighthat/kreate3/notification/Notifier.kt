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

import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** How long a [Message] stays on screen. */
enum class MessageDuration { SHORT, LONG, INDEFINITE }

/**
 * What to tell the user, like "Added 3 songs to the queue".
 *
 * @param duration how long it stays; one with an [actionLabel] stays at least
 * [MessageDuration.LONG], so there's time to reach the button
 * @param dismissable whether it has a button to close it
 * @param actionLabel the button next to [text], like "Retry", `null` for none; tapping it runs
 * [onAction] and closes the message
 * @param actionLink the web page [onAction] opens, when that is all it does: a system
 * notification can offer such a button too
 * @param channel where it shows as a system notification while no screen shows messages, `null`
 * to drop it then, like for a reply to a tap
 */
data class Message(
    val text: String,
    val duration: MessageDuration = MessageDuration.SHORT,
    val dismissable: Boolean = false,
    val actionLabel: String? = null,
    val onAction: () -> Unit = {},
    val channel: AppChannel? = null,
    val actionLink: String? = null,
)

private const val TAG = "Notifier"

/**
 * Where any part of the app, a screen or not, tells the user something. The app shows each
 * [Message] at the bottom of whatever screen is open, a new one replaces the one showing.
 *
 * While no screen shows messages, like when the app is in the background, a message with a
 * [Message.channel] goes to [system] instead, and one without is dropped.
 *
 * Every post goes through one queue and is delivered by one coroutine on [scope], so messages
 * arrive in the order they were posted, even when reading a text takes longer for one of them.
 *
 * @param system `null` where there is nothing but screens, like in previews
 * @param scope where the messages are delivered, the app's global scope; a scope of its own
 * where there is nothing but screens, like in previews
 */
class Notifier(
    private val system: SystemMessages? = null,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {

    private val _messages = MutableSharedFlow<Message>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** What to deliver, in the order it was posted. */
    private val queue = Channel<suspend () -> Message>(Channel.UNLIMITED)

    /** Every [Message] posted from now on, for a screen to show. */
    val messages: SharedFlow<Message> = _messages.asSharedFlow()

    init {
        scope.launch {
            for (next in queue) {
                try {
                    deliver(next())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(e, TAG) { "Couldn't show a message" }
                }
            }
        }
    }

    /**
     * Suspends until a screen shows messages, see ShowMessages. A message posted before that
     * without a [Message.channel] is dropped.
     */
    suspend fun awaitScreen() {
        _messages.subscriptionCount.first { it > 0 }
    }

    /** Shows [message]. Safe to call from any thread, it never waits. */
    fun post(message: Message) = post { message }

    /**
     * Shows what [message] makes, for a text that takes a coroutine to read. Safe to call from any
     * thread, it never waits: [message] runs later, after the messages posted before it.
     */
    fun post(message: suspend () -> Message) {
        queue.trySend(message)
    }

    /** Shows [text] for a short time, see [Message.channel] for [channel]. */
    fun post(text: String, channel: AppChannel? = null) = post(Message(text, channel = channel))

    private suspend fun deliver(message: Message) {
        // Screens collect only while the app is on screen, see ShowMessages
        if (_messages.subscriptionCount.value == 0 && message.channel != null)
            system?.post(message)
        else
            _messages.tryEmit(message)
    }
}

/**
 * Shows a [Message] with a channel as a system notification, while no screen listens. It is
 * called one message at a time, in the order they were posted.
 */
fun interface SystemMessages {

    suspend fun post(message: Message)
}
