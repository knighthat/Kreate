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

package me.knighthat.kreate3.ui.screen.settings.network.opensubsonic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_accept
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_deny
import me.knighthat.kreate3.composeapp.resources.action_forget
import me.knighthat.kreate3.composeapp.resources.action_not_now
import me.knighthat.kreate3.composeapp.resources.action_trust_new_certificate
import me.knighthat.kreate3.composeapp.resources.dialog_body_forget_certificate
import me.knighthat.kreate3.composeapp.resources.dialog_body_trust_certificate
import me.knighthat.kreate3.composeapp.resources.dialog_title_certificate_changed
import me.knighthat.kreate3.composeapp.resources.dialog_title_forget_certificate
import me.knighthat.kreate3.composeapp.resources.dialog_title_trust_certificate
import me.knighthat.kreate3.composeapp.resources.lufs
import me.knighthat.kreate3.composeapp.resources.setting_description_report_plays_off
import me.knighthat.kreate3.composeapp.resources.setting_description_report_plays_on
import me.knighthat.kreate3.composeapp.resources.setting_description_server_status_certificate_changed
import me.knighthat.kreate3.composeapp.resources.setting_description_server_status_certificate_untrusted
import me.knighthat.kreate3.composeapp.resources.setting_description_server_status_no_server
import me.knighthat.kreate3.composeapp.resources.setting_description_server_status_not_opensubsonic
import me.knighthat.kreate3.composeapp.resources.setting_description_server_status_unreachable
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_invalid_api_key
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_signed_in_as
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_signed_in_with_api_key
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_start_syncing
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_waiting_for_server
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_wrong_credentials
import me.knighthat.kreate3.composeapp.resources.setting_description_use_opensubsonic
import me.knighthat.kreate3.composeapp.resources.setting_header_playback
import me.knighthat.kreate3.composeapp.resources.setting_header_server_library
import me.knighthat.kreate3.composeapp.resources.setting_title_allow_self_signed_certificate
import me.knighthat.kreate3.composeapp.resources.setting_title_direct_play
import me.knighthat.kreate3.composeapp.resources.setting_title_issued_to
import me.knighthat.kreate3.composeapp.resources.setting_title_presented_now
import me.knighthat.kreate3.composeapp.resources.setting_title_replay_gain_reference
import me.knighthat.kreate3.composeapp.resources.setting_title_report_plays
import me.knighthat.kreate3.composeapp.resources.setting_title_server
import me.knighthat.kreate3.composeapp.resources.setting_title_sha256_fingerprint
import me.knighthat.kreate3.composeapp.resources.setting_title_sign_in
import me.knighthat.kreate3.composeapp.resources.setting_title_sync_albums
import me.knighthat.kreate3.composeapp.resources.setting_title_sync_artists
import me.knighthat.kreate3.composeapp.resources.setting_title_sync_playlists
import me.knighthat.kreate3.composeapp.resources.setting_title_sync_songs
import me.knighthat.kreate3.composeapp.resources.setting_title_trusted_until_now
import me.knighthat.kreate3.composeapp.resources.setting_title_valid_from
import me.knighthat.kreate3.composeapp.resources.setting_title_valid_until
import me.knighthat.kreate3.composeapp.resources.source_opensubsonic
import me.knighthat.kreate3.composeapp.resources.status_certificate_changed
import me.knighthat.kreate3.composeapp.resources.status_checking_server
import me.knighthat.kreate3.composeapp.resources.status_not_signed_in
import me.knighthat.kreate3.composeapp.resources.status_online
import me.knighthat.kreate3.composeapp.resources.status_signed_in
import me.knighthat.kreate3.composeapp.resources.status_signing_in
import me.knighthat.kreate3.constant.OpenSubsonicAuth
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.constant.SyncMode
import me.knighthat.kreate3.preferences.GlobalPreferences
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.provider.opensubsonic.CheckState
import me.knighthat.kreate3.provider.opensubsonic.SelfSignedCertificate
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.provider.opensubsonic.ServerInfo
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.labelsOf
import me.knighthat.kreate3.ui.component.openSubsonicLabelRes
import me.knighthat.kreate3.ui.component.openSubsonicName
import me.knighthat.kreate3.ui.screen.settings.ChoiceSetting
import me.knighthat.kreate3.ui.screen.settings.MainSwitch
import me.knighthat.kreate3.ui.screen.settings.NumberSetting
import me.knighthat.kreate3.ui.screen.settings.PreviewProxySettings
import me.knighthat.kreate3.ui.screen.settings.ProxySettings
import me.knighthat.kreate3.ui.screen.settings.SettingsItem
import me.knighthat.kreate3.ui.screen.settings.SettingsPage
import me.knighthat.kreate3.ui.screen.settings.SettingsSection
import me.knighthat.kreate3.ui.screen.settings.StreamQualitySettings
import me.knighthat.kreate3.ui.screen.settings.SwitchPageSetting
import me.knighthat.kreate3.ui.screen.settings.SwitchSetting
import me.knighthat.kreate3.ui.screen.settings.syncAlbumsDescription
import me.knighthat.kreate3.ui.screen.settings.syncArtistsDescription
import me.knighthat.kreate3.ui.screen.settings.syncPlaylistsDescription
import me.knighthat.kreate3.ui.screen.settings.syncSongsDescription
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import java.text.DateFormat
import java.util.Date
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlowAsState

/**
 * What the ping found, for the row under the address.
 *
 * @param server what the server is called, see [openSubsonicName]
 */
@Composable
private fun CheckState.serverSummary(server: String): String? = when (this) {
    CheckState.Idle -> null
    CheckState.Checking -> stringResource(
        Res.string.status_checking_server,
        server
    )
    is CheckState.Done -> when (val result = result) {
        is ServerCheck.Success -> listOfNotNull(
            stringResource(Res.string.status_online),
            result.server.name,
            result.server.serverVersion,
        ).joinToString(" · ")

        is ServerCheck.Unreachable -> stringResource(
            Res.string.setting_description_server_status_unreachable,
            server,
            result.reason
        )

        is ServerCheck.UntrustedCertificate ->
            stringResource(
                Res.string.setting_description_server_status_certificate_untrusted,
                server
            )

        is ServerCheck.CertificateChanged ->
            stringResource(Res.string.setting_description_server_status_certificate_changed, server)

        ServerCheck.NotSubsonic -> stringResource(
            Res.string.setting_description_server_status_not_opensubsonic,
            stringResource(Res.string.source_opensubsonic)
        )
        // Not checked, the row is hidden for these
        ServerCheck.Disabled, ServerCheck.NotConfigured, is ServerCheck.Rejected -> null
    }
}

/**
 * What the credential check found, for the row under the credentials.
 *
 * @param server what the server is called, see [openSubsonicName]
 */
@Composable
private fun CheckState.credentialsSummary(server: String): String? = when (this) {
    CheckState.Idle -> null
    CheckState.Checking -> stringResource(Res.string.status_signing_in)
    is CheckState.Done -> when (val result = result) {
        is ServerCheck.Success -> stringResource(Res.string.status_signed_in)
        is ServerCheck.Rejected -> when (result.code) {
            40 -> stringResource(Res.string.setting_description_sign_in_status_wrong_credentials)
            44 -> stringResource(Res.string.setting_description_sign_in_status_invalid_api_key)
            else -> result.message.ifEmpty {
                stringResource(
                    R.string.setting_description_sign_in_status_refused,
                    server,
                    result.code
                )
            }
        }

        is ServerCheck.Unreachable -> stringResource(
            Res.string.setting_description_server_status_unreachable,
            server,
            result.reason
        )

        is ServerCheck.UntrustedCertificate ->
            stringResource(
                R.string.status_certificate_untrusted,
                server
            )

        is ServerCheck.CertificateChanged ->
            stringResource(Res.string.status_certificate_changed, server)

        ServerCheck.NotSubsonic -> stringResource(
            Res.string.setting_description_server_status_not_opensubsonic,
            stringResource(Res.string.source_opensubsonic)
        )
        ServerCheck.Disabled, ServerCheck.NotConfigured -> null
    }
}

/**
 * Where the sign in stands, for the row that opens [OpenSubsonicSignInScreen].
 *
 * @param server what the server is called, see [openSubsonicName]
 * @param serverSet whether the server's address is saved
 * @param credentialsSet whether every credential of [auth] is saved
 */
@Composable
private fun CheckState.signInSummary(
    server: String,
    auth: OpenSubsonicAuth,
    username: String,
    serverSet: Boolean,
    credentialsSet: Boolean,
): String = when {
    !credentialsSet && serverSet ->
        stringResource(Res.string.setting_description_sign_in_status_start_syncing)

    !credentialsSet -> stringResource(Res.string.status_not_signed_in)
    this is CheckState.Done && result is ServerCheck.Success -> when (auth) {
        OpenSubsonicAuth.PASSWORD ->
            stringResource(Res.string.setting_description_sign_in_status_signed_in_as, username)

        OpenSubsonicAuth.API_KEY ->
            stringResource(Res.string.setting_description_sign_in_status_signed_in_with_api_key)
    }
    // Not checked until the server answers, its row says why
    else -> credentialsSummary(server)
        ?: stringResource(Res.string.setting_description_sign_in_status_waiting_for_server)
}

/** The first pairs of a fingerprint, enough to tell two apart at a glance. */
internal fun String.shortFingerprint(): String = split(':').take(6).joinToString(":") + "…"

/**
 * Asks whether to trust the certificate the server presents now in place of the trusted one.
 */
@Composable
internal fun CertificateChangedDialog(
    change: ServerCheck.CertificateChanged,
    onTrust: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.dialog_title_certificate_changed)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(
                        R.string.dialog_body_certificate_changed,
                        change.host,
                    )
                )
                Fingerprint(
                    stringResource(Res.string.setting_title_trusted_until_now),
                    change.pinnedFingerprint
                )
                Fingerprint(
                    stringResource(Res.string.setting_title_presented_now),
                    change.fingerprint
                )
            }
        },
        confirmButton = { TextButton(onClick = onTrust) { Text(stringResource(Res.string.action_trust_new_certificate)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_not_now)) } },
    )
}

/**
 * Shows the self-signed certificate the server presents and asks whether to trust it.
 */
@Composable
internal fun SelfSignedCertificateDialog(
    certificate: SelfSignedCertificate,
    onAccept: () -> Unit,
    onDeny: () -> Unit,
) {
    val date = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    AlertDialog(
        onDismissRequest = onDeny,
        title = { Text(stringResource(Res.string.dialog_title_trust_certificate)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.dialog_body_trust_certificate, certificate.host))
                Detail(stringResource(Res.string.setting_title_issued_to), certificate.subject)
                Detail(
                    stringResource(Res.string.setting_title_valid_from),
                    date.format(Date(certificate.notBefore))
                )
                Detail(
                    stringResource(Res.string.setting_title_valid_until),
                    date.format(Date(certificate.notAfter))
                )
                Fingerprint(
                    stringResource(Res.string.setting_title_sha256_fingerprint),
                    certificate.fingerprint
                )
            }
        },
        confirmButton = { TextButton(onClick = onAccept) { Text(stringResource(Res.string.action_accept)) } },
        dismissButton = { TextButton(onClick = onDeny) { Text(stringResource(Res.string.action_deny)) } },
    )
}

/** A [value] under its [label]. */
@Composable
private fun Detail(label: String, value: String) =
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }

/** A SHA-256 fingerprint under its [label], in a font that keeps the pairs aligned. */
@Composable
private fun Fingerprint(label: String, fingerprint: String) =
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text(
            text = fingerprint,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
        )
    }

/**
 * Asks whether to forget the trusted certificate.
 *
 * @param server what the server is called, see [openSubsonicName]
 */
@Composable
internal fun ForgetCertificateDialog(server: String, onForget: () -> Unit, onDismiss: () -> Unit) =
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.dialog_title_forget_certificate)) },
        text = { Text(stringResource(Res.string.dialog_body_forget_certificate, server)) },
        confirmButton = { TextButton(onClick = onForget) { Text(stringResource(Res.string.action_forget)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    )

/**
 * The outcome of a check in a row, with a spinner while it runs. A tap runs the checks again, or
 * does what [onRetry] says while [clickable].
 */
@Composable
internal fun CheckRow(
    title: String,
    state: CheckState,
    summary: String?,
    onRetry: () -> Unit,
    clickable: Boolean = state is CheckState.Done,
) {
    summary ?: return
    SettingsItem(
        title = title,
        summary = summary,
        onClick = onRetry.takeIf { clickable },
        trailing = {
            if (state is CheckState.Checking)
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        },
    )
}

/**
 * The OpenSubsonic server: whether it is used, where it is, how to sign in, what of it is used and
 * the proxy to reach it through. Only the switch shows while it is off.
 */
@Composable
fun OpenSubsonicSettingsScreen(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OpenSubsonicSettingsViewModel = koinViewModel(),
) {
    val serverCheck by viewModel.server.collectFlowAsState()
    val allowSelfSigned by Preferences.OPEN_SUBSONIC_ALLOW_SELF_SIGNED.collectAsStateWithLifecycle()
    val directPlay by Preferences.OPEN_SUBSONIC_DIRECT_PLAY.collectAsStateWithLifecycle()
    val reportPlays by Preferences.OPEN_SUBSONIC_REPORT_PLAYS.collectAsStateWithLifecycle()
    val songCacheSize by GlobalPreferences.MEDIA3_CACHE_SIZE.collectAsStateWithLifecycle()
    val replayGainLufs by Preferences.OPEN_SUBSONIC_REPLAY_GAIN_LUFS.collectAsStateWithLifecycle()
    val certificateHost by Preferences.OPEN_SUBSONIC_CERTIFICATE_HOST.collectAsStateWithLifecycle()
    val certificate by Preferences.OPEN_SUBSONIC_CERTIFICATE_SHA256.collectAsStateWithLifecycle()
    val syncSongs by Preferences.OPEN_SUBSONIC_SYNC_SONGS.collectAsStateWithLifecycle()
    val syncAlbums by Preferences.OPEN_SUBSONIC_SYNC_ALBUMS.collectAsStateWithLifecycle()
    val syncArtists by Preferences.OPEN_SUBSONIC_SYNC_ARTISTS.collectAsStateWithLifecycle()
    val syncPlaylists by Preferences.OPEN_SUBSONIC_SYNC_PLAYLISTS.collectAsStateWithLifecycle()
    val credentialsCheck by viewModel.credentials.collectFlowAsState()
    val enabled by Preferences.OPEN_SUBSONIC_ENABLED.collectAsStateWithLifecycle()
    val auth by Preferences.OPEN_SUBSONIC_AUTH.collectAsStateWithLifecycle()
    val url by Preferences.OPEN_SUBSONIC_URL.collectAsStateWithLifecycle()
    val username by Secrets.OPEN_SUBSONIC_USERNAME.collectAsStateWithLifecycle()
    val password by Secrets.OPEN_SUBSONIC_PASSWORD.collectAsStateWithLifecycle()
    val apiKey by Secrets.OPEN_SUBSONIC_API_KEY.collectAsStateWithLifecycle()

    val server = openSubsonicName()
    OpenSubsonicSettingsContent(
        enabled = enabled,
        url = url,
        server = server,
        serverCheck = serverCheck,
        allowSelfSigned = allowSelfSigned,
        certificateHost = certificateHost,
        certificate = certificate,
        auth = auth,
        username = username,
        password = password,
        apiKey = apiKey,
        credentialsCheck = credentialsCheck,
        directPlay = directPlay,
        reportPlays = reportPlays,
        songCacheOff = songCacheSize <= 0,
        replayGainLufs = replayGainLufs,
        syncSongs = syncSongs,
        syncPlaylists = syncPlaylists,
        syncAlbums = syncAlbums,
        syncArtists = syncArtists,
        onRetry = viewModel::retry,
        onTrust = viewModel::trust,
        onAccept = viewModel::trust,
        onAllowSelfSignedChange = viewModel::setAllowSelfSigned,
        onForgetCertificate = viewModel::forgetCertificate,
        onSongSyncChange = viewModel::setSongSync,
        onSignIn = onSignIn,
        onBack = onBack,
        modifier = modifier,
        quality = {
            StreamQualitySettings(
                wifi = Preferences.OPEN_SUBSONIC_QUALITY_WIFI,
                mobile = Preferences.OPEN_SUBSONIC_QUALITY_MOBILE,
                label = labelsOf(StreamQuality.entries) { it.openSubsonicLabelRes },
            )
        },
        proxy = {
            ProxySettings(
                source = server,
                enabled = Preferences.OPEN_SUBSONIC_PROXY_ENABLED,
                type = Preferences.OPEN_SUBSONIC_PROXY_TYPE,
                host = Preferences.OPEN_SUBSONIC_PROXY_HOST,
                port = Preferences.OPEN_SUBSONIC_PROXY_PORT,
                username = Secrets.OPEN_SUBSONIC_PROXY_USERNAME,
                password = Secrets.OPEN_SUBSONIC_PROXY_PASSWORD,
            )
        },
    )
}

/**
 * @param server what the server is called, see [openSubsonicName]
 * @param certificate SHA-256 fingerprint of the trusted certificate, empty while there is none
 * @param certificateHost the host [certificate] was trusted for
 * @param onRetry runs the checks again
 * @param onAccept trusts the self-signed certificate the server presents
 * @param onAllowSelfSignedChange turning it off also forgets the trusted certificate
 * @param onSignIn opens [OpenSubsonicSignInScreen]
 * @param quality how good the streamed songs are, see [StreamQualitySettings]
 * @param proxy the server's proxy, see [ProxySettings]
 */
@Composable
private fun OpenSubsonicSettingsContent(
    enabled: Boolean,
    url: String,
    server: String,
    serverCheck: CheckState,
    allowSelfSigned: Boolean,
    certificateHost: String,
    certificate: String,
    auth: OpenSubsonicAuth,
    username: String,
    password: String,
    apiKey: String,
    credentialsCheck: CheckState,
    directPlay: Boolean,
    reportPlays: Boolean,
    songCacheOff: Boolean,
    replayGainLufs: Int,
    syncSongs: Boolean,
    syncPlaylists: Boolean,
    syncAlbums: SyncMode,
    syncArtists: SyncMode,
    onRetry: () -> Unit,
    onTrust: (ServerCheck.CertificateChanged) -> Unit,
    onAccept: (SelfSignedCertificate) -> Unit,
    onAllowSelfSignedChange: (Boolean) -> Unit,
    onForgetCertificate: () -> Unit,
    onSongSyncChange: (Boolean) -> Unit,
    onSignIn: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    quality: @Composable () -> Unit,
    proxy: @Composable () -> Unit,
) {
    // Fingerprint of the change the user put off, it isn't asked again until they tap the row
    var putOff by rememberSaveable { mutableStateOf<String?>(null) }
    var askForget by remember { mutableStateOf(false) }
    var askTrust by remember { mutableStateOf(false) }

    SettingsPage(stringResource(Res.string.source_opensubsonic), onBack, modifier) {
        MainSwitch(
            title = stringResource(Res.string.source_opensubsonic),
            summary = stringResource(Res.string.setting_description_use_opensubsonic, server),
            checked = enabled,
            onCheckedChange = { Preferences.OPEN_SUBSONIC_ENABLED.update(it) },
        )

        // Saved values stay when hidden, they are used again once the setting is back on
        if (!enabled) return@SettingsPage

        SettingsSection(stringResource(Res.string.setting_title_server))
        val result = (serverCheck as? CheckState.Done)?.result
        val change = result as? ServerCheck.CertificateChanged
        // Nothing of the certificate shows while self-signed certificates are not allowed
        val offered = (result as? ServerCheck.UntrustedCertificate)?.selfSigned
            ?.takeIf { allowSelfSigned }
        // Without an address there is nothing to check, the address is set in Sign in
        CheckRow(
            title = stringResource(Res.string.setting_title_server),
            state = serverCheck,
            summary = if (url.isEmpty())
                stringResource(Res.string.setting_description_server_status_no_server)
            else
                serverCheck.serverSummary(server),
            onRetry = {
                when {
                    url.isEmpty() -> onSignIn()
                    change != null -> putOff = null
                    offered != null -> askTrust = true
                    else -> onRetry()
                }
            },
            clickable = url.isEmpty() || serverCheck is CheckState.Done,
        )
        if (change != null && putOff != change.fingerprint)
            CertificateChangedDialog(
                change = change,
                onTrust = { onTrust(change) },
                onDismiss = { putOff = change.fingerprint },
            )

        val trusted = allowSelfSigned && certificate.isNotEmpty()
        SwitchPageSetting(
            title = stringResource(Res.string.setting_title_allow_self_signed_certificate),
            summary = when {
                !allowSelfSigned -> stringResource(
                    R.string.setting_description_allow_self_signed_certificate_status_not_allowed
                )

                change != null -> stringResource(
                    R.string.setting_description_allow_self_signed_certificate_status_changed
                )

                offered != null -> stringResource(
                    R.string.setting_description_allow_self_signed_certificate_status_detected
                )

                trusted -> stringResource(
                    R.string.setting_description_allow_self_signed_certificate_status_trusted,
                    certificateHost,
                    certificate.shortFingerprint()
                )

                else -> stringResource(
                    R.string.setting_description_allow_self_signed_certificate_status_allowed
                )
            },
            checked = allowSelfSigned,
            onCheckedChange = onAllowSelfSignedChange,
            textEnabled = change != null || offered != null || trusted,
            onClick = {
                when {
                    change != null -> putOff = null
                    offered != null -> askTrust = true
                    else -> askForget = true
                }
            },
        )
        if (askTrust && offered != null)
            SelfSignedCertificateDialog(
                certificate = offered,
                onAccept = {
                    askTrust = false
                    onAccept(offered)
                },
                onDeny = { askTrust = false },
            )
        if (askForget)
            ForgetCertificateDialog(
                server = server,
                onForget = {
                    askForget = false
                    onForgetCertificate()
                },
                onDismiss = { askForget = false },
            )

        val credentialsSet = when (auth) {
            OpenSubsonicAuth.PASSWORD -> username.isNotEmpty() && password.isNotEmpty()
            OpenSubsonicAuth.API_KEY -> apiKey.isNotEmpty()
        }
        SettingsItem(
            title = stringResource(Res.string.setting_title_sign_in),
            summary = credentialsCheck.signInSummary(
                server = server,
                auth = auth,
                username = username,
                serverSet = url.isNotEmpty(),
                credentialsSet = credentialsSet,
            ),
            onClick = onSignIn,
            trailing = {
                if (credentialsCheck is CheckState.Checking)
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            },
        )

        SettingsSection(stringResource(Res.string.setting_header_playback))
        SwitchSetting(
            title = stringResource(Res.string.setting_title_direct_play),
            // Without the cache every song streams directly, the setting waits for it
            summary = stringResource(
                if (songCacheOff)
                    R.string.setting_description_direct_play_status_cache_off
                else
                    R.string.setting_description_direct_play,
                server
            ),
            checked = directPlay,
            onCheckedChange = { Preferences.OPEN_SUBSONIC_DIRECT_PLAY.update(it) },
            enabled = !songCacheOff,
        )
        quality()
        NumberSetting(
            title = stringResource(Res.string.setting_title_replay_gain_reference),
            value = replayGainLufs.toLong(),
            min = -30,
            max = 0,
            onSave = { Preferences.OPEN_SUBSONIC_REPLAY_GAIN_LUFS.update(it.toInt()) },
            note = {
                stringResource(
                    R.string.setting_description_replay_gain_reference,
                    stringResource(Res.string.lufs, it.toInt()),
                    server,
                )
            },
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_report_plays),
            summary = stringResource(
                if (reportPlays)
                    Res.string.setting_description_report_plays_on
                else
                    Res.string.setting_description_report_plays_off,
                server,
            ),
            checked = reportPlays,
            onCheckedChange = { Preferences.OPEN_SUBSONIC_REPORT_PLAYS.update(it) },
        )

        SettingsSection(stringResource(Res.string.setting_header_server_library))
        SwitchSetting(
            title = stringResource(Res.string.setting_title_sync_songs),
            summary = syncSongsDescription(syncSongs, server),
            checked = syncSongs,
            onCheckedChange = onSongSyncChange,
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_sync_playlists),
            summary = syncPlaylistsDescription(syncPlaylists, server),
            checked = syncPlaylists,
            onCheckedChange = { Preferences.OPEN_SUBSONIC_SYNC_PLAYLISTS.update(it) },
        )
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_sync_albums),
            value = syncAlbums,
            options = SyncMode.entries,
            label = labelsOf(SyncMode.entries) { it.labelRes },
            onSelect = { Preferences.OPEN_SUBSONIC_SYNC_ALBUMS.update(it) },
            summary = syncAlbumsDescription(syncAlbums),
        )
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_sync_artists),
            value = syncArtists,
            options = SyncMode.entries,
            label = labelsOf(SyncMode.entries) { it.labelRes },
            onSelect = { Preferences.OPEN_SUBSONIC_SYNC_ARTISTS.update(it) },
            summary = syncArtistsDescription(syncArtists),
        )

        proxy()
    }
}

@ScreenPreviews
@Composable
private fun OpenSubsonicSettingsPreview() = PreviewTheme { OpenSubsonicSettingsSample(false) }

/** The song cache is off, Direct play is disabled. */
@ScreenPreviews
@Composable
private fun OpenSubsonicSettingsCacheOffPreview() = PreviewTheme {
    OpenSubsonicSettingsSample(songCacheOff = true)
}

/** Self-signed certificates are allowed and the server uses one nobody trusted yet. */
@ScreenPreviews
@Composable
private fun OpenSubsonicSettingsSelfSignedPreview() = PreviewTheme {
    val certificate = SelfSignedCertificate(
        host = "music.example.com",
        subject = "CN=music.example.com",
        notBefore = 1_735_689_600_000,
        notAfter = 1_893_456_000_000,
        fingerprint = "3A:1F:9C:44:B2:07:D8:5E:61:A0:CC:19:72:E4:0B:F3",
    )
    OpenSubsonicSettingsSample(
        songCacheOff = false,
        allowSelfSigned = true,
        serverCheck = CheckState.Done(
            ServerCheck.UntrustedCertificate("Trust anchor not found", certificate)
        ),
    )
}

@Composable
private fun OpenSubsonicSettingsSample(
    songCacheOff: Boolean,
    serverCheck: CheckState? = null,
    allowSelfSigned: Boolean = false,
) {
    val online = CheckState.Done(
        ServerCheck.Success(ServerInfo("1.16.1", "navidrome", "0.58.0", isOpenSubsonic = true))
    )
    OpenSubsonicSettingsContent(
        enabled = true,
        url = "https://music.example.com",
        server = "Navidrome",
        serverCheck = serverCheck ?: online,
        allowSelfSigned = allowSelfSigned,
        certificateHost = "",
        certificate = "",
        auth = OpenSubsonicAuth.PASSWORD,
        username = "neon",
        password = "secret",
        apiKey = "",
        credentialsCheck = online,
        directPlay = false,
        reportPlays = true,
        songCacheOff = songCacheOff,
        replayGainLufs = -18,
        syncSongs = true,
        syncPlaylists = true,
        syncAlbums = SyncMode.ALL,
        syncArtists = SyncMode.ALL,
        onRetry = {},
        onTrust = {},
        onAccept = {},
        onAllowSelfSignedChange = {},
        onForgetCertificate = {},
        onSongSyncChange = {},
        onSignIn = {},
        onBack = {},
        quality = {
            StreamQualitySettings(
                wifi = StreamQuality.ORIGINAL,
                mobile = StreamQuality.HIGH,
                label = labelsOf(StreamQuality.entries) { it.openSubsonicLabelRes },
                onWifiChange = {},
                onMobileChange = {},
            )
        },
        proxy = { PreviewProxySettings("Navidrome") },
    )
}
