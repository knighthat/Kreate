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

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_next
import me.knighthat.kreate3.composeapp.resources.action_sign_in
import me.knighthat.kreate3.composeapp.resources.action_update
import me.knighthat.kreate3.composeapp.resources.screen_title_sign_in
import me.knighthat.kreate3.composeapp.resources.setting_description_server_url_host
import me.knighthat.kreate3.composeapp.resources.setting_description_server_url_scheme
import me.knighthat.kreate3.composeapp.resources.setting_title_api_key
import me.knighthat.kreate3.composeapp.resources.setting_title_password
import me.knighthat.kreate3.composeapp.resources.setting_title_server_address
import me.knighthat.kreate3.composeapp.resources.setting_title_username
import me.knighthat.kreate3.composeapp.resources.visibility
import me.knighthat.kreate3.composeapp.resources.visibility_off
import me.knighthat.kreate3.constant.OpenSubsonicAuth
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.opensubsonic.SelfSignedCertificate
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.provider.opensubsonic.stagedOpenSubsonicProvider
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.tv.ui.component.ActionButton
import me.knighthat.kreate3.tv.ui.component.KeyboardLayout
import me.knighthat.kreate3.tv.ui.component.OnScreenKeyboard
import me.knighthat.kreate3.tv.ui.component.UNSELECTED_ALPHA
import me.knighthat.kreate3.tv.ui.component.hardwareTyping
import me.knighthat.kreate3.ui.component.labelRes
import org.jetbrains.compose.resources.painterResource
import org.koin.mp.KoinPlatform
import kotlin.time.Duration.Companion.seconds
import me.knighthat.kreate3.composeapp.R as AppR
import org.jetbrains.compose.resources.stringResource as stringResourceOf

/** Share of the screen's height the keyboard takes, as on the search screen. */
private const val KEYBOARD_HEIGHT_FRACTION = 0.2f

/** How long the address stays unchanged before it is pinged for its certificate. */
private val PROBE_DELAY = 1.seconds

/** How visible the text of a row is that can't be used. */
private const val DISABLED_ALPHA = 0.3f

/** What a secret shows as, one dot per character. */
private const val HIDDEN_CHARACTER = '•'

/** The boxes the keyboard can type into. */
private enum class Field { URL, USERNAME, PASSWORD, API_KEY }

/** What the boxes hold while the screen is open, `null` for a box untouched (its saved value shows). */
private data class Typed(
    val url: String? = null,
    val username: String? = null,
    val password: String? = null,
    val apiKey: String? = null,
)

/**
 * The address and credentials of the OpenSubsonic server, typed on the on-screen keyboard like the
 * search. The boxes are on the start side, the way to sign in as chips between them; selecting a
 * box makes it the one the keyboard types into and gives the cursor to the keyboard, which has `.`
 * and `/` beside `m` while the address is typed. Under the keyboard: Backspace, Clear (of that
 * box) and Next while a box of the chosen way is empty, which goes to the first empty one; once
 * all are filled, Sign in (Update once signed in). Under them, Trust self-signed certificate: a
 * second after an `https://` address stops changing, it is pinged (without credentials) and a
 * self-signed certificate it presents can be trusted with the switch; it says the fingerprint it
 * trusts.
 *
 * The switch applies as it is flipped, like the phone's: on allows self-signed certificates and
 * pins the one presented, off forgets the pinned one and stops allowing them. Nothing else is kept
 * until Sign in, which also makes the chosen way the one used and turns the server on (the TV has
 * no switch for it); the other way's credentials stay, unused. Back leaves without keeping the
 * address or credentials.
 *
 * @param onDone called once the credentials are kept
 */
@Composable
fun OpenSubsonicSignInScreen(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val url by Preferences.OPEN_SUBSONIC_URL.collectAsStateWithLifecycle()
    val auth by Preferences.OPEN_SUBSONIC_AUTH.collectAsStateWithLifecycle()
    val username by Secrets.OPEN_SUBSONIC_USERNAME.collectAsStateWithLifecycle()
    val password by Secrets.OPEN_SUBSONIC_PASSWORD.collectAsStateWithLifecycle()
    val apiKey by Secrets.OPEN_SUBSONIC_API_KEY.collectAsStateWithLifecycle()
    val serverEnabled by Preferences.OPEN_SUBSONIC_ENABLED.collectAsStateWithLifecycle()
    val allowSelfSigned by Preferences.OPEN_SUBSONIC_ALLOW_SELF_SIGNED.collectAsStateWithLifecycle()
    val pinned by Preferences.OPEN_SUBSONIC_CERTIFICATE_SHA256.collectAsStateWithLifecycle()

    val koin = remember { KoinPlatform.getKoin() }
    val provider = remember { koin.get<OpenSubsonicProvider>() }

    OpenSubsonicSignInContent(
        url = url,
        auth = auth,
        username = username,
        password = password,
        apiKey = apiKey,
        serverEnabled = serverEnabled,
        trustedFingerprint = if (allowSelfSigned) pinned else "",
        probe = { address ->
            // The typed address, before anything is kept; the ping sends no credentials
            val check = stagedOpenSubsonicProvider(koin.get(), koin.get(), address, auth).ping()
            (check as? ServerCheck.UntrustedCertificate)?.selfSigned
        },
        onSave = { address, method, user, secret, key ->
            Preferences.OPEN_SUBSONIC_URL.update(address)
            Preferences.OPEN_SUBSONIC_AUTH.update(method)
            when (method) {
                OpenSubsonicAuth.PASSWORD -> {
                    Secrets.OPEN_SUBSONIC_USERNAME.update(user)
                    Secrets.OPEN_SUBSONIC_PASSWORD.update(secret)
                }

                OpenSubsonicAuth.API_KEY -> Secrets.OPEN_SUBSONIC_API_KEY.update(key)
            }
            Preferences.OPEN_SUBSONIC_ENABLED.update(true)
            onDone()
        },
        onTrustChange = { certificate ->
            if (certificate != null) {
                provider.trust(certificate)
                Preferences.OPEN_SUBSONIC_ALLOW_SELF_SIGNED.update(true)
            } else {
                provider.forgetCertificate()
                Preferences.OPEN_SUBSONIC_ALLOW_SELF_SIGNED.update(false)
            }
        },
        modifier = modifier
    )
}

/**
 * @param url the saved address of the server
 * @param auth the way to sign in used now, chosen when the screen opens
 * @param serverEnabled whether the server is in use, Sign in turns it on
 * @param trustedFingerprint SHA-256 of the self-signed certificate trusted now, empty while none
 * is or self-signed ones aren't allowed
 * @param probe the self-signed certificate the server at the address presents, `null` for none
 * @param onSave the address (trimmed, no trailing `/`), the chosen way with the username
 * (trimmed), password and API key (trimmed)
 * @param onTrustChange the certificate to trust when the switch is turned on, `null` when it is
 * turned off
 */
@Composable
private fun OpenSubsonicSignInContent(
    url: String,
    auth: OpenSubsonicAuth,
    username: String,
    password: String,
    apiKey: String,
    serverEnabled: Boolean,
    trustedFingerprint: String,
    probe: suspend (String) -> SelfSignedCertificate?,
    onSave: (String, OpenSubsonicAuth, String, String, String) -> Unit,
    onTrustChange: (SelfSignedCertificate?) -> Unit,
    modifier: Modifier = Modifier
) {
    // Secrets are empty until their file is read, so an untouched box shows the saved value
    var typed by remember { mutableStateOf(Typed()) }
    var picked by rememberSaveable { mutableStateOf<OpenSubsonicAuth?>(null) }
    var active by rememberSaveable { mutableStateOf(Field.URL) }
    val keyboardFocus = remember { FocusRequester() }

    val shownUrl = typed.url ?: url
    val cleanUrl = shownUrl.trim().trimEnd('/')
    val urlError = serverUrlError(cleanUrl)
    val shownMethod = picked ?: auth
    val shownUsername = typed.username ?: username
    val shownPassword = typed.password ?: password
    val shownApiKey = typed.apiKey ?: apiKey
    val signedIn = when (auth) {
        OpenSubsonicAuth.PASSWORD -> username.isNotEmpty() && password.isNotEmpty()
        OpenSubsonicAuth.API_KEY -> apiKey.isNotEmpty()
    }

    // What the address presents, asked once the typing pauses
    var presented by remember { mutableStateOf<SelfSignedCertificate?>(null) }
    LaunchedEffect(cleanUrl, urlError) {
        presented = null
        if (urlError != null || !cleanUrl.startsWith("https://")) return@LaunchedEffect
        delay(PROBE_DELAY)
        presented = probe(cleanUrl)
    }
    // On when the certificate presented is the one trusted, or none is known yet and one is
    // trusted
    val isTrustOn = trustedFingerprint.isNotEmpty() &&
            presented.let { it == null || it.fingerprint == trustedFingerprint }

    // Same as the phone, plus: a server that is off can be turned on with what is saved
    val changed = !serverEnabled || cleanUrl != url || shownMethod != auth
    val canSave = cleanUrl.isNotEmpty() && urlError == null && when (shownMethod) {
        OpenSubsonicAuth.PASSWORD ->
            shownUsername.isNotBlank() && shownPassword.isNotEmpty() &&
                    (changed || shownUsername.trim() != username || shownPassword != password)

        OpenSubsonicAuth.API_KEY ->
            shownApiKey.isNotBlank() && (changed || shownApiKey.trim() != apiKey)
    }

    // The boxes the chosen way needs, top to bottom
    val fields = when (shownMethod) {
        OpenSubsonicAuth.PASSWORD -> listOf(Field.URL, Field.USERNAME, Field.PASSWORD)
        OpenSubsonicAuth.API_KEY -> listOf(Field.URL, Field.API_KEY)
    }

    fun valueOf(field: Field): String = when (field) {
        Field.URL -> shownUrl
        Field.USERNAME -> shownUsername
        Field.PASSWORD -> shownPassword
        Field.API_KEY -> shownApiKey
    }

    // Reads the state, not the values of the last draw, so keys pressed faster than the screen
    // redraws all count
    fun edit(change: (String) -> String) {
        val now = when (active) {
            Field.URL -> typed.url ?: url
            Field.USERNAME -> typed.username ?: username
            Field.PASSWORD -> typed.password ?: password
            Field.API_KEY -> typed.apiKey ?: apiKey
        }
        val next = change(now)
        typed = when (active) {
            Field.URL -> typed.copy(url = next)
            Field.USERNAME -> typed.copy(username = next)
            Field.PASSWORD -> typed.copy(password = next)
            Field.API_KEY -> typed.copy(apiKey = next)
        }
    }

    fun select(field: Field) {
        active = field
        runCatching { keyboardFocus.requestFocus() }
    }

    // Blank counts as empty, like the check of Sign in
    val firstEmpty = fields.firstOrNull { valueOf(it).isBlank() }

    // The last button: Next while a box is blank, else Sign in (Update) when it can be used
    fun primaryAction() {
        if (firstEmpty != null)
            select(firstEmpty)
        else if (canSave)
            onSave(cleanUrl, shownMethod, shownUsername.trim(), shownPassword, shownApiKey.trim())
    }

    // The keyboard's Enter runs it once the screen shows every key typed before it: keys can come
    // faster than a redraw, and the values above are the last drawn ones
    var isEnterPending by remember { mutableStateOf(false) }
    if (isEnterPending)
        LaunchedEffect(Unit) {
            isEnterPending = false
            primaryAction()
        }

    // Opening the screen is the wish to type, the address first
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
                        isActive = active == Field.URL,
                        hidden = false,
                        error = urlError,
                        onClick = { select(Field.URL) }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OpenSubsonicAuth.entries.forEach { method ->
                            FilterChip(
                                selected = shownMethod == method,
                                onClick = {
                                    picked = method
                                    // The box of the way left behind can't be typed into
                                    if (active != Field.URL)
                                        active =
                                            if (method == OpenSubsonicAuth.PASSWORD) Field.USERNAME else Field.API_KEY
                                },
                                label = { Text(stringResourceOf(method.labelRes)) }
                            )
                        }
                    }
                    when (shownMethod) {
                        OpenSubsonicAuth.PASSWORD -> {
                            TypedBox(
                                label = stringResourceOf(Res.string.setting_title_username),
                                value = shownUsername,
                                isActive = active == Field.USERNAME,
                                hidden = false,
                                onClick = { select(Field.USERNAME) }
                            )
                            TypedBox(
                                label = stringResourceOf(Res.string.setting_title_password),
                                value = shownPassword,
                                isActive = active == Field.PASSWORD,
                                hidden = true,
                                onClick = { select(Field.PASSWORD) }
                            )
                        }

                        OpenSubsonicAuth.API_KEY -> TypedBox(
                            label = stringResourceOf(Res.string.setting_title_api_key),
                            value = shownApiKey,
                            isActive = active == Field.API_KEY,
                            hidden = true,
                            onClick = { select(Field.API_KEY) }
                        )
                    }
                }

                Column(Modifier.width(totalWidth * 0.4f)) {
                    OnScreenKeyboard(
                        onType = { char -> edit { it + char } },
                        layout = if (active == Field.URL) KeyboardLayout.ADDRESS else KeyboardLayout.TEXT,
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
                                enabled = canSave,
                                onClick = ::primaryAction
                            )
                        }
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
                        // Nothing to trust until the server presents a certificate
                        enabled = isTrustOn || presented != null,
                        // Turning it on needs the certificate presented, see enabled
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

/**
 * A box the keyboard types into, display only like the search box, with its [label] above it.
 * The one [isActive] has a caret after its text and a brighter outline; one with the cursor gets
 * the outline in full. A [hidden] value shows as dots, with a button at the box's end that shows or
 * hides it.
 *
 * @param error why the value can't be kept, shown under the box
 */
@Composable
internal fun TypedBox(
    label: String,
    value: String,
    isActive: Boolean,
    hidden: Boolean,
    onClick: () -> Unit,
    error: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val outline by animateColorAsState(
        when {
            isFocused -> colors.onSurface
            isActive -> colors.outline
            else -> colors.outline.copy(alpha = UNSELECTED_ALPHA)
        }
    )
    val shape = RoundedCornerShape(12.dp)
    var isRevealed by rememberSaveable { mutableStateOf(false) }
    val shown =
        if (hidden && !isRevealed)
            HIDDEN_CHARACTER.toString().repeat(value.length)
        else
            value

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurface.copy(alpha = if (isActive) 1f else UNSELECTED_ALPHA)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isActive) "$shown|" else shown,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.StartEllipsis,
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .border(2.dp, outline, shape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            )
            if (hidden)
                RevealButton(isRevealed) { isRevealed = !isRevealed }
        }
        if (error != null)
            Text(error, color = colors.error, style = MaterialTheme.typography.bodySmall)
    }
}

/** Shows or hides a secret's text, the one with the cursor gets the outline. */
@Composable
private fun RevealButton(isRevealed: Boolean, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val outline by animateColorAsState(if (isFocused) colors.onSurface else Color.Transparent)
    val shape = RoundedCornerShape(12.dp)

    Icon(
        painter = painterResource(
            if (isRevealed)
                Res.drawable.visibility_off
            else
                Res.drawable.visibility
        ),
        contentDescription = stringResource(
            if (isRevealed) AppR.string.semantic_hide_text else AppR.string.semantic_show_text
        ),
        tint = colors.onSurface.copy(alpha = if (isFocused) 1f else UNSELECTED_ALPHA),
        modifier = Modifier
            .clip(shape)
            .border(2.dp, outline, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(12.dp)
            .size(24.dp)
    )
}

/** The first pairs of a fingerprint, enough to tell two apart at a glance, as on the phone. */
internal fun String.shortFingerprint(): String = split(':').take(6).joinToString(":") + "…"

/**
 * Trust self-signed certificate: the whole row takes the cursor (outline, no fill) and flips the
 * switch, which is drawn in the surface's own colors. A row that isn't [enabled] is dimmed and
 * skipped.
 *
 * @param summary under the title, `null` for none
 */
@Composable
internal fun TrustSwitch(
    checked: Boolean,
    summary: String?,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val outline by animateColorAsState(if (isFocused) colors.onSurface else Color.Transparent)
    val text = colors.onSurface.copy(
        alpha = when {
            !enabled -> DISABLED_ALPHA
            isFocused -> 1f
            else -> 0.7f
        }
    )
    val shape = RoundedCornerShape(8.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(2.dp, outline, shape)
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.setting_title_trust_self_signed_certificate),
                color = text
            )
            if (summary != null)
                Text(summary, color = text, style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked = checked,
            // The row flips it
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.surface,
                checkedTrackColor = colors.onSurface,
                checkedBorderColor = colors.onSurface,
                uncheckedThumbColor = colors.onSurface.copy(alpha = UNSELECTED_ALPHA),
                uncheckedTrackColor = Color.Transparent,
                uncheckedBorderColor = colors.onSurface.copy(alpha = UNSELECTED_ALPHA),
            )
        )
    }
}

/**
 * Why [url] can't be the server's address, `null` when it can: it must start with `http://` or
 * `https://` and name a host. An empty one is accepted, Sign in needs one anyway.
 */
@Composable
internal fun serverUrlError(url: String): String? {
    val scheme = stringResourceOf(Res.string.setting_description_server_url_scheme)
    val host = stringResourceOf(Res.string.setting_description_server_url_host)
    return when {
        url.isEmpty() -> null
        !url.startsWith("https://") && !url.startsWith("http://") -> scheme
        url.substringAfter("://").isBlank() -> host
        else -> null
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun OpenSubsonicSignInPreview() = OpenSubsonicSignInContent(
    url = "https://music.example.com",
    auth = OpenSubsonicAuth.PASSWORD,
    username = "neon",
    password = "secret",
    apiKey = "",
    serverEnabled = true,
    trustedFingerprint = "",
    probe = { null },
    onSave = { _, _, _, _, _ -> },
    onTrustChange = {}
)
