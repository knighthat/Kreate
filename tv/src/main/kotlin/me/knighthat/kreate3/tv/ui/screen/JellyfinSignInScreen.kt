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

package me.knighthat.kreate3.tv.ui.screen

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_next
import me.knighthat.kreate3.composeapp.resources.action_sign_in
import me.knighthat.kreate3.composeapp.resources.action_sign_out
import me.knighthat.kreate3.composeapp.resources.action_update
import me.knighthat.kreate3.composeapp.resources.screen_title_sign_in
import me.knighthat.kreate3.composeapp.resources.setting_description_server_status_certificate_changed
import me.knighthat.kreate3.composeapp.resources.setting_description_server_status_not_jellyfin
import me.knighthat.kreate3.composeapp.resources.setting_description_server_status_unreachable
import me.knighthat.kreate3.composeapp.resources.error_server_certificate_untrusted
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_wrong_credentials
import me.knighthat.kreate3.composeapp.resources.source_jellyfin
import me.knighthat.kreate3.composeapp.resources.setting_title_password
import me.knighthat.kreate3.composeapp.resources.setting_title_server_address
import me.knighthat.kreate3.composeapp.resources.setting_title_username
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.provider.jellyfin.JellyfinException
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import me.knighthat.kreate3.provider.jellyfin.stagedJellyfinProvider
import me.knighthat.kreate3.provider.opensubsonic.SelfSignedCertificate
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.tv.ui.component.ActionButton
import me.knighthat.kreate3.tv.ui.component.KeyboardLayout
import me.knighthat.kreate3.tv.ui.component.OnScreenKeyboard
import me.knighthat.kreate3.tv.ui.component.hardwareTyping
import org.koin.mp.KoinPlatform
import kotlin.time.Duration.Companion.seconds
import me.knighthat.kreate3.composeapp.R as AppR
import org.jetbrains.compose.resources.stringResource as stringResourceOf

/** Share of the screen's height the keyboard takes, as on the search screen. */
private const val KEYBOARD_HEIGHT_FRACTION = 0.2f

/** How long the address stays unchanged before it is pinged for its certificate. */
private val PROBE_DELAY = 1.seconds

/** The boxes the keyboard can type into. */
private enum class JellyfinField { URL, USERNAME, PASSWORD }

/** What the boxes hold while the screen is open, `null` for a box untouched. */
private data class JellyfinTyped(
    val url: String? = null,
    val username: String? = null,
    val password: String? = null,
)

/**
 * The address and account of the Jellyfin server, typed on the on-screen keyboard like the
 * OpenSubsonic sign in (see [OpenSubsonicSignInScreen]). Sign in asks the server for a token and
 * keeps that, never the password, and turns the server on (the TV has no switch for it). A new
 * address forgets the old token and certificate first. Sign out forgets the token, the address
 * stays.
 *
 * @param onDone called once signed in or out
 */
@Composable
fun JellyfinSignInScreen(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val url by Preferences.JELLYFIN_URL.collectAsStateWithLifecycle()
    val username by Secrets.JELLYFIN_USERNAME.collectAsStateWithLifecycle()
    val token by Secrets.JELLYFIN_TOKEN.collectAsStateWithLifecycle()
    val allowSelfSigned by Preferences.JELLYFIN_ALLOW_SELF_SIGNED.collectAsStateWithLifecycle()
    val pinned by Preferences.JELLYFIN_CERTIFICATE_SHA256.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val koin = remember { KoinPlatform.getKoin() }
    val provider = remember { koin.get<JellyfinProvider>() }
    var signingIn by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<ServerCheck?>(null) }

    fun forgetSession() {
        Secrets.JELLYFIN_USERNAME.clear()
        Secrets.JELLYFIN_USER_ID.clear()
        Secrets.JELLYFIN_TOKEN.clear()
    }

    JellyfinSignInContent(
        url = url,
        username = username,
        signedIn = token.isNotEmpty(),
        signingIn = signingIn,
        failure = failure?.signInMessage(),
        trustedFingerprint = if (allowSelfSigned) pinned else "",
        probe = { address ->
            // The typed address, before anything is kept; nothing but the address is sent
            val check = stagedJellyfinProvider(
                koin.get(), koin.get(), address, Build.MODEL, ""
            ).check()
            (check as? ServerCheck.UntrustedCertificate)?.selfSigned
        },
        onSignIn = { address, user, password ->
            signingIn = true
            failure = null
            scope.launch {
                val version = context.packageManager
                    .getPackageInfo(context.packageName, 0).versionName.orEmpty()
                // A token of another address is forgotten before anything is sent to the new one.
                // The certificate trusted on this screen is for the typed address, it stays
                val saved = Preferences.JELLYFIN_URL.value
                if (saved.isNotEmpty() && address != saved) forgetSession()
                val staged = stagedJellyfinProvider(
                    koin.get(), koin.get(), address, Build.MODEL, version
                )
                try {
                    val session = staged.signIn(user, password)
                    if (session != null) {
                        Preferences.JELLYFIN_URL.update(address)
                        Secrets.JELLYFIN_USERNAME.update(user)
                        Secrets.JELLYFIN_USER_ID.update(session.userId)
                        Secrets.JELLYFIN_TOKEN.update(session.token)
                        Preferences.JELLYFIN_ENABLED.update(true)
                        onDone()
                    }
                } catch (e: JellyfinException) {
                    failure = staged.checkOf(e)
                } finally {
                    signingIn = false
                }
            }
        },
        onSignOut = {
            forgetSession()
            onDone()
        },
        onTrustChange = { certificate ->
            if (certificate != null) {
                provider.trust(certificate)
                Preferences.JELLYFIN_ALLOW_SELF_SIGNED.update(true)
            } else {
                provider.forgetCertificate()
                Preferences.JELLYFIN_ALLOW_SELF_SIGNED.update(false)
            }
            failure = null
        },
        modifier = modifier,
    )
}

/**
 * @param url the saved address of the server
 * @param signedIn whether a token is kept
 * @param failure why the last try didn't work
 * @param trustedFingerprint SHA-256 of the self-signed certificate trusted now, empty while none
 * is or self-signed ones aren't allowed
 * @param probe the self-signed certificate the server at the address presents, `null` for none
 * @param onSignIn the address (trimmed, no trailing `/`), username (trimmed) and password
 * @param onTrustChange the certificate to trust when the switch is turned on, `null` when it is
 * turned off
 */
@Composable
private fun JellyfinSignInContent(
    url: String,
    username: String,
    signedIn: Boolean,
    signingIn: Boolean,
    failure: String?,
    trustedFingerprint: String,
    probe: suspend (String) -> SelfSignedCertificate?,
    onSignIn: (String, String, String) -> Unit,
    onSignOut: () -> Unit,
    onTrustChange: (SelfSignedCertificate?) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Secrets are empty until their file is read, so an untouched box shows the saved value
    var typed by remember { mutableStateOf(JellyfinTyped()) }
    var active by rememberSaveable { mutableStateOf(JellyfinField.URL) }
    var revealed by rememberSaveable { mutableStateOf(false) }
    val keyboardFocus = remember { FocusRequester() }

    val shownUrl = typed.url ?: url
    val cleanUrl = shownUrl.trim().trimEnd('/')
    val urlError = serverUrlError(cleanUrl)
    val shownUsername = typed.username ?: username
    val shownPassword = typed.password.orEmpty()
    // The server allows accounts without a password
    val canSignIn = !signingIn && cleanUrl.isNotEmpty() && urlError == null &&
            shownUsername.isNotBlank()

    // What the address presents, asked once the typing pauses
    var presented by remember { mutableStateOf<SelfSignedCertificate?>(null) }
    LaunchedEffect(cleanUrl, urlError) {
        presented = null
        if (urlError != null || !cleanUrl.startsWith("https://")) return@LaunchedEffect
        delay(PROBE_DELAY)
        presented = probe(cleanUrl)
    }
    val isTrustOn = trustedFingerprint.isNotEmpty() &&
            presented.let { it == null || it.fingerprint == trustedFingerprint }

    // Reads the state, not the values of the last draw, so keys pressed faster than the screen
    // redraws all count
    fun edit(change: (String) -> String) {
        typed = when (active) {
            JellyfinField.URL -> typed.copy(url = change(typed.url ?: url))
            JellyfinField.USERNAME -> typed.copy(username = change(typed.username ?: username))
            JellyfinField.PASSWORD -> typed.copy(password = change(typed.password.orEmpty()))
        }
    }

    fun select(field: JellyfinField) {
        active = field
        runCatching { keyboardFocus.requestFocus() }
    }

    val firstEmpty = listOf(
        JellyfinField.URL to shownUrl,
        JellyfinField.USERNAME to shownUsername,
    ).firstOrNull { it.second.isBlank() }?.first

    // Next while the address or the username is blank, else Sign in
    fun primaryAction() {
        if (firstEmpty != null)
            select(firstEmpty)
        else if (canSignIn)
            onSignIn(cleanUrl, shownUsername.trim(), shownPassword)
    }

    // The keyboard's Enter runs it once the screen shows every key typed before it
    var isEnterPending by remember { mutableStateOf(false) }
    if (isEnterPending)
        LaunchedEffect(Unit) {
            isEnterPending = false
            primaryAction()
        }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { keyboardFocus.requestFocus() }
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .hardwareTyping(
                onType = { char -> edit { it + char } },
                onBackspace = { edit { it.dropLast(1) } },
                onEnter = { isEnterPending = true }
            )
    ) {
        val totalWidth = maxWidth

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(horizontal = totalWidth * 0.1f)
        ) {
            Text(
                text = stringResourceOf(Res.string.screen_title_sign_in),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            Row {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TypedBox(
                        label = stringResourceOf(Res.string.setting_title_server_address),
                        value = shownUrl,
                        isActive = active == JellyfinField.URL,
                        hidden = false,
                        error = urlError,
                        onClick = { select(JellyfinField.URL) }
                    )
                    TypedBox(
                        label = stringResourceOf(Res.string.setting_title_username),
                        value = shownUsername,
                        isActive = active == JellyfinField.USERNAME,
                        hidden = false,
                        onClick = { select(JellyfinField.USERNAME) }
                    )
                    TypedBox(
                        label = stringResourceOf(Res.string.setting_title_password),
                        value = shownPassword,
                        isActive = active == JellyfinField.PASSWORD,
                        hidden = !revealed,
                        onClick = { select(JellyfinField.PASSWORD) }
                    )
                    if (failure != null)
                        Text(
                            text = failure,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                }

                Column(Modifier.width(totalWidth * 0.4f)) {
                    OnScreenKeyboard(
                        onType = { char -> edit { it + char } },
                        layout = if (active == JellyfinField.URL)
                            KeyboardLayout.ADDRESS
                        else
                            KeyboardLayout.TEXT,
                        modifier = Modifier
                            .height(LocalConfiguration.current.screenHeightDp.dp * KEYBOARD_HEIGHT_FRACTION)
                            .focusRequester(keyboardFocus)
                    )
                    Row(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .height(48.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ActionButton(stringResource(R.string.action_backspace)) {
                            edit { it.dropLast(1) }
                        }
                        ActionButton(stringResource(AppR.string.action_clear)) { edit { "" } }
                        if (firstEmpty != null) {
                            ActionButton(
                                stringResourceOf(Res.string.action_next),
                                onClick = ::primaryAction
                            )
                        } else {
                            ActionButton(
                                label = stringResourceOf(
                                    if (signedIn) Res.string.action_update else Res.string.action_sign_in
                                ),
                                enabled = canSignIn,
                                onClick = ::primaryAction
                            )
                        }
                    }
                    if (signedIn || active == JellyfinField.PASSWORD)
                        Row(
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .height(48.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (active == JellyfinField.PASSWORD)
                                ActionButton(
                                    stringResource(
                                        if (revealed)
                                            AppR.string.semantic_hide_text
                                        else
                                            AppR.string.semantic_show_text
                                    )
                                ) { revealed = !revealed }
                            if (signedIn)
                                ActionButton(
                                    stringResourceOf(Res.string.action_sign_out),
                                    onClick = onSignOut
                                )
                        }

                    val fingerprint = presented?.fingerprint ?: trustedFingerprint
                    TrustSwitch(
                        checked = isTrustOn,
                        summary = when {
                            isTrustOn && fingerprint.isNotEmpty() -> stringResource(
                                R.string.setting_description_trust_self_signed_certificate_status_trusted,
                                fingerprint.shortFingerprint()
                            )

                            presented != null -> stringResource(
                                R.string.setting_description_trust_self_signed_certificate_status_presented
                            )

                            else -> null
                        },
                        enabled = isTrustOn || presented != null,
                        onCheckedChange = { on ->
                            if (!on)
                                onTrustChange(null)
                            else
                                presented?.let(onTrustChange)
                        },
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun JellyfinSignInPreview() = JellyfinSignInContent(
    url = "https://media.example.com",
    username = "neon",
    signedIn = true,
    signingIn = false,
    failure = null,
    trustedFingerprint = "",
    probe = { null },
    onSignIn = { _, _, _ -> },
    onSignOut = {},
    onTrustChange = {},
)

/** What a failed sign in says, `null` when there is nothing to say. */
@Composable
private fun ServerCheck.signInMessage(): String? {
    val server = stringResourceOf(Res.string.source_jellyfin)

    return when (this) {
        is ServerCheck.Rejected ->
            if (code == 401)
                stringResourceOf(Res.string.setting_description_sign_in_status_wrong_credentials)
            else
                stringResource(AppR.string.setting_description_sign_in_status_refused, server, code)

        is ServerCheck.Unreachable ->
            stringResourceOf(Res.string.setting_description_server_status_unreachable, server, reason)

        // The switch is on this screen, beside the keyboard
        is ServerCheck.UntrustedCertificate ->
            stringResourceOf(Res.string.error_server_certificate_untrusted, server)

        is ServerCheck.CertificateChanged ->
            stringResourceOf(Res.string.setting_description_server_status_certificate_changed, server)

        ServerCheck.NotSubsonic ->
            stringResourceOf(Res.string.setting_description_server_status_not_jellyfin, server)

        else -> null
    }
}
