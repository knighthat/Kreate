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

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.core.net.toUri
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.error_reason_refused
import me.knighthat.kreate3.composeapp.resources.error_reason_unreachable
import me.knighthat.kreate3.scrobble.FlushResult
import me.knighthat.kreate3.scrobble.ListenFailureReporter
import org.jetbrains.compose.resources.getString
import java.util.concurrent.atomic.AtomicBoolean

/** Where the user verifies the email address of the account ListenBrainz signs in with; no other
 * service asks for one. */
private const val PROFILE_PAGE = "https://metabrainz.org/profile"

/**
 * Tells the user why listens couldn't be sent to one service: a snackbar while the app is on
 * screen, else a notification of [AppChannel.SCROBBLER]. A missing verified email, which every song would fail
 * on, is told once, with a button to verify it, and not again until the app restarts; a user
 * asking to send is answered every time, on screen only.
 *
 * @param service the service's name
 * @param rejectedReason why, once the service rejects the sign in; takes the service's name
 */
class ListenFailureMessages(
    private val context: Context,
    private val notifier: Notifier,
    @param:StringRes private val service: Int,
    @param:StringRes private val rejectedReason: Int,
) : ListenFailureReporter {

    private val toldAboutEmail = AtomicBoolean()

    override fun report(failure: FlushResult, isReply: Boolean) {
        val isAboutEmail = failure == FlushResult.EMAIL_NOT_VERIFIED
        // An answer counts as having told it too
        if (isAboutEmail && toldAboutEmail.getAndSet(true) && !isReply) return

        notifier.post {
            val reason = reasonOf(failure)
            Message(
                text = context.getString(R.string.snackbar_send_listens_failed, reason),
                duration = MessageDuration.LONG,
                actionLabel =
                    if (isAboutEmail) context.getString(R.string.action_verify) else null,
                onAction = ::openProfile,
                channel = if (isReply) null else AppChannel.SCROBBLER,
                actionLink = if (isAboutEmail) PROFILE_PAGE else null,
            )
        }
    }

    private suspend fun reasonOf(failure: FlushResult): String {
        val service = context.getString(service)
        return when (failure) {
            FlushResult.SIGN_IN_REJECTED -> context.getString(rejectedReason, service)
            FlushResult.EMAIL_NOT_VERIFIED ->
                context.getString(R.string.error_reason_email_not_verified)

            FlushResult.NO_NETWORK -> context.getString(R.string.error_reason_no_network)
            FlushResult.UNREACHABLE -> getString(Res.string.error_reason_unreachable, service)
            FlushResult.RATE_LIMITED -> context.getString(R.string.error_reason_too_many_requests)
            FlushResult.REFUSED -> getString(Res.string.error_reason_refused, service)
            FlushResult.DONE, FlushResult.OFF, FlushResult.SIGNED_OUT ->
                error("$failure is no failure")
        }
    }

    private fun openProfile() {
        val open = Intent(Intent.ACTION_VIEW, PROFILE_PAGE.toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(open)
        } catch (_: ActivityNotFoundException) {
            notifier.post(context.getString(R.string.error_no_browser))
        }
    }
}
