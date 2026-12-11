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

package me.knighthat.kreate3.ui.screen.detail

import co.touchlab.kermit.Logger
import kotlinx.atomicfu.atomic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.error_reason_certificate_changed
import me.knighthat.kreate3.composeapp.resources.error_reason_refused
import me.knighthat.kreate3.composeapp.resources.error_reason_signed_out
import me.knighthat.kreate3.composeapp.resources.error_reason_unknown
import me.knighthat.kreate3.composeapp.resources.error_reason_unreachable
import me.knighthat.kreate3.composeapp.resources.error_server_certificate_untrusted
import me.knighthat.kreate3.composeapp.resources.error_sync_failed
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.notification.Message
import me.knighthat.kreate3.notification.MessageDuration
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.provider.opensubsonic.ServerException
import me.knighthat.kreate3.provider.youtube.YouTubeException
import me.knighthat.kreate3.ui.component.UiText
import me.knighthat.kreate3.ui.component.get
import me.knighthat.kreate3.ui.component.openSubsonicName
import org.jetbrains.compose.resources.StringResource

private const val TAG = "SourceToggle"

/**
 * An on/off choice of the user that a source keeps, like an album bookmarked on the server. A
 * [toggle] flips it at once and sends it; when the source doesn't take it, it flips back, unless
 * another tap replaced it meanwhile, and [notifier] says why. It is sent on [scope], the app's, so
 * it lands even when the screen closes right away, and taps are sent in their order.
 *
 * @param send tells the source the new value, throws when it can't
 * @param failure what to tell the user when [send] threw, given the value it sent
 */
class SourceToggle(
    private val scope: CoroutineScope,
    private val notifier: Notifier,
    private val send: suspend (on: Boolean) -> Unit,
    private val failure: (e: Exception, on: Boolean) -> UiText,
) {

    private val _isOn = MutableStateFlow<Boolean?>(null)

    /** Keeps taps in their order on their way to the source. */
    private val sending = Mutex()

    /** Counts taps, a failed one only flips back when no tap came after it. */
    private val taps = atomic(0)

    /** `null` while it isn't known, or when it can't be changed, like while signed out. */
    val isOn: StateFlow<Boolean?> = _isOn.asStateFlow()

    /** Sets what the source says, once the item arrived; `null` hides the choice. */
    fun known(on: Boolean?) {
        _isOn.value = on
    }

    /** Flips the choice and sends it, nothing while it isn't known. */
    fun toggle() {
        val on = !(_isOn.value ?: return)
        _isOn.value = on
        val tap = taps.incrementAndGet()

        scope.launch {
            sending.withLock {
                try {
                    send(on)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(e, TAG) { "The source didn't take the change" }
                    if (taps.value == tap) _isOn.compareAndSet(on, !on)
                    notifier.post(Message(failure(e, on).get(), MessageDuration.LONG))
                }
            }
        }
    }
}

/** [name] in quotes, or [fallback], like "this album", while the name isn't known. */
fun itemName(name: String?, fallback: StringResource): UiText =
    name?.let { UiText.Res(Res.string.quoted, it) } ?: UiText.Res(fallback)

/**
 * [withName] filled with [args] and the quoted [name], or [without] filled with [args] alone while
 * the name isn't known.
 */
fun named(
    name: String?,
    withName: StringResource,
    without: StringResource,
    vararg args: Any,
): UiText {
    val known = name?.takeIf { it.isNotBlank() } ?: return UiText.Res(without, *args)
    return UiText.Res(withName, *args, UiText.Res(Res.string.quoted, known))
}

/**
 * What to tell the user when a server ([server], the OpenSubsonic one unless said) didn't take a
 * change to [item], see [itemName]. The change is already reverted.
 */
fun Exception.serverFailure(item: UiText, server: UiText = openSubsonicName()): UiText {
    val reason = when ((this as? ServerException)?.check) {
        is ServerCheck.Rejected -> UiText.Res(Res.string.error_reason_refused, server)
        is ServerCheck.Unreachable -> UiText.Res(Res.string.error_reason_unreachable, server)
        is ServerCheck.UntrustedCertificate ->
            UiText.Res(Res.string.error_server_certificate_untrusted, server)

        is ServerCheck.CertificateChanged ->
            UiText.Res(Res.string.error_reason_certificate_changed, server)

        else -> UiText.Res(Res.string.error_reason_unknown)
    }
    return UiText.Res(Res.string.error_sync_failed, item, reason)
}

/**
 * What to tell the user when YouTube didn't take a change to [item], see [itemName]. The change
 * is already reverted.
 */
fun Exception.youTubeFailure(item: UiText): UiText {
    val e = this as? YouTubeException
    val youTube = UiText.Res(Res.string.source_ytm)
    val reason = when {
        e == null -> UiText.Res(Res.string.error_reason_unknown)
        e.signedOut -> UiText.Res(Res.string.error_reason_signed_out, youTube)
        e.status == null -> UiText.Res(Res.string.error_reason_unreachable, youTube)
        else -> UiText.Res(Res.string.error_reason_refused, youTube)
    }
    return UiText.Res(Res.string.error_sync_failed, item, reason)
}
