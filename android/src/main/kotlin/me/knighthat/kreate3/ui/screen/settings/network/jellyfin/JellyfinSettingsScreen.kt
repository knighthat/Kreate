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

package me.knighthat.kreate3.ui.screen.settings.network.jellyfin

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.composeapp.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.setting_description_report_plays_off
import me.knighthat.kreate3.composeapp.resources.setting_description_report_plays_on
import me.knighthat.kreate3.composeapp.resources.setting_description_server_status_certificate_changed
import me.knighthat.kreate3.composeapp.resources.setting_description_server_status_certificate_untrusted
import me.knighthat.kreate3.composeapp.resources.setting_description_server_status_no_server
import me.knighthat.kreate3.composeapp.resources.setting_description_server_status_not_jellyfin
import me.knighthat.kreate3.composeapp.resources.setting_description_server_status_unreachable
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_signed_in_as
import me.knighthat.kreate3.composeapp.resources.setting_description_use_opensubsonic
import me.knighthat.kreate3.composeapp.resources.setting_header_playback
import me.knighthat.kreate3.composeapp.resources.setting_header_server_library
import me.knighthat.kreate3.composeapp.resources.setting_title_allow_self_signed_certificate
import me.knighthat.kreate3.composeapp.resources.setting_title_direct_play
import me.knighthat.kreate3.composeapp.resources.setting_title_report_plays
import me.knighthat.kreate3.composeapp.resources.setting_title_server
import me.knighthat.kreate3.composeapp.resources.setting_title_sign_in
import me.knighthat.kreate3.composeapp.resources.setting_title_sync_albums
import me.knighthat.kreate3.composeapp.resources.setting_title_sync_artists
import me.knighthat.kreate3.composeapp.resources.setting_title_sync_playlists
import me.knighthat.kreate3.composeapp.resources.setting_title_sync_songs
import me.knighthat.kreate3.composeapp.resources.source_jellyfin
import me.knighthat.kreate3.composeapp.resources.status_checking_server
import me.knighthat.kreate3.composeapp.resources.status_not_signed_in
import me.knighthat.kreate3.composeapp.resources.status_online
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
import me.knighthat.kreate3.ui.screen.settings.ChoiceSetting
import me.knighthat.kreate3.ui.screen.settings.MainSwitch
import me.knighthat.kreate3.ui.screen.settings.PreviewProxySettings
import me.knighthat.kreate3.ui.screen.settings.ProxySettings
import me.knighthat.kreate3.ui.screen.settings.SettingsItem
import me.knighthat.kreate3.ui.screen.settings.SettingsPage
import me.knighthat.kreate3.ui.screen.settings.SettingsSection
import me.knighthat.kreate3.ui.screen.settings.StreamQualitySettings
import me.knighthat.kreate3.ui.screen.settings.SwitchPageSetting
import me.knighthat.kreate3.ui.screen.settings.SwitchSetting
import me.knighthat.kreate3.ui.screen.settings.network.opensubsonic.CertificateChangedDialog
import me.knighthat.kreate3.ui.screen.settings.network.opensubsonic.CheckRow
import me.knighthat.kreate3.ui.screen.settings.network.opensubsonic.ForgetCertificateDialog
import me.knighthat.kreate3.ui.screen.settings.network.opensubsonic.SelfSignedCertificateDialog
import me.knighthat.kreate3.ui.screen.settings.network.opensubsonic.shortFingerprint
import me.knighthat.kreate3.ui.screen.settings.syncAlbumsDescription
import me.knighthat.kreate3.ui.screen.settings.syncArtistsDescription
import me.knighthat.kreate3.ui.screen.settings.syncPlaylistsDescription
import me.knighthat.kreate3.ui.screen.settings.syncSongsDescription
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlowAsState

/** What the check found, for the server's row. */
@Composable
internal fun CheckState.jellyfinSummary(): String? {
    val server = stringResource(Res.string.source_jellyfin)

    return when (this) {
        CheckState.Idle -> null
        CheckState.Checking -> stringResource(Res.string.status_checking_server, server)
        is CheckState.Done -> result.jellyfinSummary()
    }
}

/** What [this] says about the Jellyfin server, `null` when there is nothing to say. */
@Composable
internal fun ServerCheck.jellyfinSummary(): String? {
    val server = stringResource(Res.string.source_jellyfin)

    return when (this) {
        is ServerCheck.Success -> listOfNotNull(
            stringResource(Res.string.status_online),
            this.server.version,
        ).joinToString(" · ")

        is ServerCheck.Unreachable ->
            stringResource(Res.string.setting_description_server_status_unreachable, server, reason)

        is ServerCheck.UntrustedCertificate ->
            stringResource(Res.string.setting_description_server_status_certificate_untrusted, server)

        is ServerCheck.CertificateChanged ->
            stringResource(Res.string.setting_description_server_status_certificate_changed, server)

        ServerCheck.NotSubsonic ->
            stringResource(Res.string.setting_description_server_status_not_jellyfin, server)

        is ServerCheck.Rejected ->
            androidx.compose.ui.res.stringResource(
                R.string.setting_description_sign_in_status_refused,
                server,
                code,
            )

        ServerCheck.Disabled, ServerCheck.NotConfigured -> null
    }
}

/**
 * The Jellyfin server: whether it is used, where it is, who is signed in and the proxy to reach it
 * through. Only the switch shows while it is off.
 */
@Composable
fun JellyfinSettingsScreen(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: JellyfinSettingsViewModel = koinViewModel(),
) {
    val check by viewModel.server.collectFlowAsState()
    val enabled by Preferences.JELLYFIN_ENABLED.collectAsStateWithLifecycle()
    val url by Preferences.JELLYFIN_URL.collectAsStateWithLifecycle()
    val username by Secrets.JELLYFIN_USERNAME.collectAsStateWithLifecycle()
    val allowSelfSigned by Preferences.JELLYFIN_ALLOW_SELF_SIGNED.collectAsStateWithLifecycle()
    val certificateHost by Preferences.JELLYFIN_CERTIFICATE_HOST.collectAsStateWithLifecycle()
    val certificate by Preferences.JELLYFIN_CERTIFICATE_SHA256.collectAsStateWithLifecycle()
    val syncSongs by Preferences.JELLYFIN_SYNC_SONGS.collectAsStateWithLifecycle()
    val syncAlbums by Preferences.JELLYFIN_SYNC_ALBUMS.collectAsStateWithLifecycle()
    val syncArtists by Preferences.JELLYFIN_SYNC_ARTISTS.collectAsStateWithLifecycle()
    val syncPlaylists by Preferences.JELLYFIN_SYNC_PLAYLISTS.collectAsStateWithLifecycle()
    val reportPlays by Preferences.JELLYFIN_REPORT_PLAYS.collectAsStateWithLifecycle()
    val directPlay by Preferences.JELLYFIN_DIRECT_PLAY.collectAsStateWithLifecycle()
    val songCacheSize by GlobalPreferences.MEDIA3_CACHE_SIZE.collectAsStateWithLifecycle()

    JellyfinSettingsContent(
        enabled = enabled,
        url = url,
        username = username,
        check = check,
        allowSelfSigned = allowSelfSigned,
        certificateHost = certificateHost,
        certificate = certificate,
        syncSongs = syncSongs,
        syncAlbums = syncAlbums,
        syncArtists = syncArtists,
        syncPlaylists = syncPlaylists,
        reportPlays = reportPlays,
        directPlay = directPlay,
        songCacheOff = songCacheSize <= 0,
        onEnabledChange = { Preferences.JELLYFIN_ENABLED.update(it) },
        onSongSyncChange = viewModel::setSongSync,
        onRetry = viewModel::retry,
        onTrust = viewModel::trust,
        onAccept = viewModel::trust,
        onAllowSelfSignedChange = viewModel::setAllowSelfSigned,
        onForgetCertificate = viewModel::forgetCertificate,
        onSignIn = onSignIn,
        onBack = onBack,
        modifier = modifier,
        quality = {
            StreamQualitySettings(
                wifi = Preferences.JELLYFIN_QUALITY_WIFI,
                mobile = Preferences.JELLYFIN_QUALITY_MOBILE,
                label = labelsOf(StreamQuality.entries) { it.openSubsonicLabelRes },
            )
        },
        proxy = {
            ProxySettings(
                source = stringResource(Res.string.source_jellyfin),
                enabled = Preferences.JELLYFIN_PROXY_ENABLED,
                type = Secrets.JELLYFIN_PROXY_TYPE,
                host = Secrets.JELLYFIN_PROXY_HOST,
                port = Secrets.JELLYFIN_PROXY_PORT,
                username = Secrets.JELLYFIN_PROXY_USERNAME,
                password = Secrets.JELLYFIN_PROXY_PASSWORD,
            )
        },
    )
}

@Composable
private fun JellyfinSettingsContent(
    enabled: Boolean,
    url: String,
    username: String,
    check: CheckState,
    allowSelfSigned: Boolean,
    certificateHost: String,
    certificate: String,
    syncSongs: Boolean,
    syncAlbums: SyncMode,
    syncArtists: SyncMode,
    syncPlaylists: Boolean,
    reportPlays: Boolean,
    directPlay: Boolean,
    songCacheOff: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onSongSyncChange: (Boolean) -> Unit,
    onRetry: () -> Unit,
    onTrust: (ServerCheck.CertificateChanged) -> Unit,
    onAccept: (SelfSignedCertificate) -> Unit,
    onAllowSelfSignedChange: (Boolean) -> Unit,
    onForgetCertificate: () -> Unit,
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
    val server = stringResource(Res.string.source_jellyfin)

    SettingsPage(server, onBack, modifier) {
        MainSwitch(
            title = server,
            summary = stringResource(Res.string.setting_description_use_opensubsonic, server),
            checked = enabled,
            onCheckedChange = onEnabledChange,
        )

        // Saved values stay when hidden, they are used again once the setting is back on
        if (!enabled) return@SettingsPage

        SettingsSection(stringResource(Res.string.setting_title_server))
        val result = (check as? CheckState.Done)?.result
        val change = result as? ServerCheck.CertificateChanged
        // Nothing of the certificate shows while self-signed certificates are not allowed
        val offered = (result as? ServerCheck.UntrustedCertificate)?.selfSigned
            ?.takeIf { allowSelfSigned }
        CheckRow(
            title = stringResource(Res.string.setting_title_server),
            state = check,
            summary = if (url.isEmpty())
                stringResource(Res.string.setting_description_server_status_no_server)
            else
                check.jellyfinSummary(),
            onRetry = {
                when {
                    url.isEmpty() -> onSignIn()
                    change != null -> putOff = null
                    offered != null -> askTrust = true
                    else -> onRetry()
                }
            },
            clickable = url.isEmpty() || check is CheckState.Done,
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
            summary = androidx.compose.ui.res.stringResource(
                when {
                    !allowSelfSigned ->
                        R.string.setting_description_allow_self_signed_certificate_status_not_allowed

                    change != null ->
                        R.string.setting_description_allow_self_signed_certificate_status_changed

                    offered != null ->
                        R.string.setting_description_allow_self_signed_certificate_status_detected

                    trusted ->
                        R.string.setting_description_allow_self_signed_certificate_status_trusted

                    else ->
                        R.string.setting_description_allow_self_signed_certificate_status_allowed
                },
                certificateHost,
                certificate.shortFingerprint(),
            ),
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

        SettingsItem(
            title = stringResource(Res.string.setting_title_sign_in),
            summary = if (username.isEmpty())
                stringResource(Res.string.status_not_signed_in)
            else
                stringResource(Res.string.setting_description_sign_in_status_signed_in_as, username),
            onClick = onSignIn,
            trailing = {
                if (check is CheckState.Checking)
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            },
        )

        SettingsSection(stringResource(Res.string.setting_header_playback))
        SwitchSetting(
            title = stringResource(Res.string.setting_title_direct_play),
            // Without the cache every song streams directly, the setting waits for it
            summary = androidx.compose.ui.res.stringResource(
                if (songCacheOff)
                    R.string.setting_description_direct_play_status_cache_off
                else
                    R.string.setting_description_direct_play,
                server
            ),
            checked = directPlay,
            onCheckedChange = { Preferences.JELLYFIN_DIRECT_PLAY.update(it) },
            enabled = !songCacheOff,
        )
        quality()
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
            onCheckedChange = { Preferences.JELLYFIN_REPORT_PLAYS.update(it) },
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
            onCheckedChange = { Preferences.JELLYFIN_SYNC_PLAYLISTS.update(it) },
        )
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_sync_albums),
            value = syncAlbums,
            options = SyncMode.entries,
            label = labelsOf(SyncMode.entries) { it.labelRes },
            onSelect = { Preferences.JELLYFIN_SYNC_ALBUMS.update(it) },
            summary = syncAlbumsDescription(syncAlbums),
        )
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_sync_artists),
            value = syncArtists,
            options = SyncMode.entries,
            label = labelsOf(SyncMode.entries) { it.labelRes },
            onSelect = { Preferences.JELLYFIN_SYNC_ARTISTS.update(it) },
            summary = syncArtistsDescription(syncArtists),
        )

        proxy()
    }
}

@ScreenPreviews
@Composable
private fun JellyfinSettingsPreview() = PreviewTheme {
    JellyfinSettingsContent(
        enabled = true,
        url = "https://media.example.com",
        username = "neon",
        check = CheckState.Done(
            ServerCheck.Success(ServerInfo("12.4.0", "Jellyfin", "12.4.0", isOpenSubsonic = false))
        ),
        allowSelfSigned = false,
        certificateHost = "",
        certificate = "",
        syncSongs = true,
        syncAlbums = SyncMode.ALL,
        syncArtists = SyncMode.LIKED,
        syncPlaylists = true,
        reportPlays = true,
        directPlay = true,
        songCacheOff = false,
        onEnabledChange = {},
        onSongSyncChange = {},
        onRetry = {},
        onTrust = {},
        onAccept = {},
        onAllowSelfSignedChange = {},
        onForgetCertificate = {},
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
        proxy = { PreviewProxySettings(source = "Jellyfin") },
    )
}
