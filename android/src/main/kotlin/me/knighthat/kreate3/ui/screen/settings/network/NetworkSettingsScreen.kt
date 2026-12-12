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

package me.knighthat.kreate3.ui.screen.settings.network

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import me.knighthat.kreate3.BuildConfig
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.screen_title_network
import me.knighthat.kreate3.composeapp.resources.setting_description_configure_opensubsonic_status_no_server
import me.knighthat.kreate3.composeapp.resources.setting_description_configure_patreon_status_signed_out
import me.knighthat.kreate3.composeapp.resources.setting_description_connect_timeout
import me.knighthat.kreate3.composeapp.resources.setting_description_read_timeout
import me.knighthat.kreate3.composeapp.resources.setting_description_retries
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_signed_in_as
import me.knighthat.kreate3.composeapp.resources.setting_header_integrations
import me.knighthat.kreate3.composeapp.resources.setting_header_requests
import me.knighthat.kreate3.composeapp.resources.setting_header_sources
import me.knighthat.kreate3.composeapp.resources.setting_title_connect_timeout
import me.knighthat.kreate3.composeapp.resources.setting_title_read_timeout
import me.knighthat.kreate3.composeapp.resources.setting_title_retries
import me.knighthat.kreate3.composeapp.resources.shazam
import me.knighthat.kreate3.composeapp.resources.source_jellyfin
import me.knighthat.kreate3.composeapp.resources.source_opensubsonic
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.composeapp.resources.status_certificate_changed
import me.knighthat.kreate3.composeapp.resources.status_checking
import me.knighthat.kreate3.composeapp.resources.status_checking_server
import me.knighthat.kreate3.composeapp.resources.status_not_signed_in
import me.knighthat.kreate3.composeapp.resources.status_off
import me.knighthat.kreate3.composeapp.resources.status_online
import me.knighthat.kreate3.composeapp.resources.status_signed_in
import me.knighthat.kreate3.composeapp.resources.status_unreachable
import me.knighthat.kreate3.composeapp.resources.unit_time
import me.knighthat.kreate3.database.repository.UserRepository
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Profile
import me.knighthat.kreate3.preferences.ProfileManager
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.provider.opensubsonic.CheckState
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicServer
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.provider.opensubsonic.ServerInfo
import me.knighthat.kreate3.provider.youtube.YouTubeAccount
import me.knighthat.kreate3.provider.youtube.YouTubeAccountState
import me.knighthat.kreate3.provider.youtube.YouTubeAccountStore
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SliderIcon
import me.knighthat.kreate3.ui.component.openSubsonicName
import me.knighthat.kreate3.ui.navigation.DiscordSettings
import me.knighthat.kreate3.ui.navigation.JellyfinSettings
import me.knighthat.kreate3.ui.navigation.LastFmSettings
import me.knighthat.kreate3.ui.navigation.ListenBrainzSettings
import me.knighthat.kreate3.ui.navigation.OpenSubsonicSettings
import me.knighthat.kreate3.ui.navigation.PatreonSettings
import me.knighthat.kreate3.ui.navigation.Route
import me.knighthat.kreate3.ui.navigation.YouTubeSettings
import me.knighthat.kreate3.ui.screen.settings.CountSetting
import me.knighthat.kreate3.ui.screen.settings.DISABLED_ALPHA
import me.knighthat.kreate3.ui.screen.settings.PreviewProxySettings
import me.knighthat.kreate3.ui.screen.settings.ProxySettings
import me.knighthat.kreate3.ui.screen.settings.SecondSetting
import me.knighthat.kreate3.ui.screen.settings.SettingsItem
import me.knighthat.kreate3.ui.screen.settings.SettingsPage
import me.knighthat.kreate3.ui.screen.settings.SettingsSection
import me.knighthat.kreate3.ui.screen.settings.SwitchSetting
import me.knighthat.kreate3.ui.screen.settings.network.discord.discordSummary
import me.knighthat.kreate3.ui.screen.settings.network.listenbrainz.listenBrainzSummary
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlowAsState

/** Only this build signs in to Patreon (src/patreon). */
private val IS_PATREON = BuildConfig.FLAVOR == "patreon"

/**
 * The Patreon row's summary: who is signed in on this device, from the device secrets the Patreon
 * page writes.
 *
 * @param token the Patreon sign in, empty while signed out
 * @param profile who signed in, as `PatreonProfile.encode` writes it
 */
@Composable
private fun patreonSummary(token: String, profile: String): String {
    if (!IS_PATREON)
        return stringResource(
            R.string.status_not_available_in,
            BuildConfig.FLAVOR.uppercase()
        )
    if (token.isEmpty())
        return stringResource(Res.string.setting_description_configure_patreon_status_signed_out)

    val name = remember(profile) {
        runCatching {
            val values = Json.parseToJsonElement(profile).jsonObject
            listOf("name", "username").firstNotNullOfOrNull { key ->
                (values[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.ifEmpty { null }
            }
        }.getOrNull()
    }
    return if (name != null)
        stringResource(Res.string.setting_description_sign_in_status_signed_in_as, name)
    else
        stringResource(Res.string.status_signed_in)
}

/** Who is signed in, for the row that opens the YouTube page. */
@Composable
private fun YouTubeAccountState.summary(): String = when (this) {
    YouTubeAccountState.SignedOut -> stringResource(Res.string.status_not_signed_in)
    YouTubeAccountState.Checking -> stringResource(Res.string.status_checking)
    is YouTubeAccountState.SignedIn ->
        stringResource(
            Res.string.setting_description_sign_in_status_signed_in_as,
            account.name
        )

    YouTubeAccountState.Ended -> stringResource(
        R.string.status_signed_out,
        stringResource(Res.string.source_ytm)
    )
    is YouTubeAccountState.Failed -> reason ?: stringResource(
        R.string.setting_description_account_status_unreachable,
        stringResource(Res.string.source_ytm)
    )
}

/**
 * The server's name and version, or why they are unknown, for the row that opens its page.
 *
 * @param server what the server is called, see [openSubsonicName]
 */
@Composable
private fun CheckState.serverName(server: String): String = when (this) {
    CheckState.Idle, CheckState.Checking ->
        stringResource(Res.string.status_checking_server, server)

    is CheckState.Done -> when (val result = result) {
        // Without the build tag, the server's page has the version as it said it
        is ServerCheck.Success -> listOfNotNull(result.server.name, result.server.version)
            .joinToString(" · ")
            .ifEmpty { stringResource(Res.string.status_online) }

        is ServerCheck.Unreachable -> stringResource(
            Res.string.status_unreachable,
            server
        )

        is ServerCheck.UntrustedCertificate -> stringResource(
            R.string.status_certificate_untrusted,
            server
        )

        is ServerCheck.CertificateChanged -> stringResource(
            Res.string.status_certificate_changed,
            server
        )

        ServerCheck.NotSubsonic -> stringResource(
            R.string.setting_description_configure_opensubsonic_status_not_opensubsonic,
            stringResource(Res.string.source_opensubsonic)
        )
        // Not what a ping returns
        ServerCheck.Disabled, ServerCheck.NotConfigured, is ServerCheck.Rejected ->
            stringResource(Res.string.status_online)
    }
}

/** What the Last.fm row says: its state, or that the build doesn't have it. */
@Composable
private fun lastFmSummary(): String {
    if (!BuildConfig.HAS_LASTFM)
        return stringResource(R.string.status_not_available_in, BuildConfig.FLAVOR.uppercase())

    val enabled by Preferences.LASTFM_ENABLED.collectAsStateWithLifecycle()
    val user by Secrets.LASTFM_USER.collectAsStateWithLifecycle()
    return scrobblerSummary(enabled, user)
}

/**
 * How requests are sent, with a page for each source to set up.
 *
 * @param onOpen called with the route of the source's page
 */
@Composable
fun NetworkSettingsScreen(
    onBack: () -> Unit,
    onOpen: (Route) -> Unit,
    modifier: Modifier = Modifier,
    youtube: YouTubeAccountStore = koinInject(),
    profileManager: ProfileManager = koinInject(),
    userRepository: UserRepository = koinInject(),
) {
    // What the app found out when it started and after each change, nothing is asked here
    val server by OpenSubsonicServer.server.collectFlowAsState()
    val youtubeAccount by youtube.state.collectFlowAsState()
    val youtubeEnabled by Preferences.YOUTUBE_ACCOUNT_ENABLED.collectAsStateWithLifecycle()
    val openSubsonicEnabled by Preferences.OPEN_SUBSONIC_ENABLED.collectAsStateWithLifecycle()
    val url by Preferences.OPEN_SUBSONIC_URL.collectAsStateWithLifecycle()
    val jellyfinEnabled by Preferences.JELLYFIN_ENABLED.collectAsStateWithLifecycle()
    val jellyfinUser by Secrets.JELLYFIN_USERNAME.collectAsStateWithLifecycle()
    val connectTimeout by Preferences.NETWORK_CONNECT_TIMEOUT.collectAsStateWithLifecycle()
    val readTimeout by Preferences.NETWORK_READ_TIMEOUT.collectAsStateWithLifecycle()
    val maxRetries by Preferences.NETWORK_MAX_RETRIES.collectAsStateWithLifecycle()
    val shazamEnabled by Preferences.SHAZAM_ENABLED.collectAsStateWithLifecycle()
    val activeId by profileManager.activeId.collectFlowAsState()
    val patreonToken by Secrets.PATREON_TOKEN.collectAsStateWithLifecycle()
    val patreonProfile by Secrets.PATREON_PROFILE.collectAsStateWithLifecycle()
    val defaultUser by remember(userRepository) { userRepository.find(Profile.DEFAULT_ID) }
        .collectFlowAsState(null)

    NetworkSettingsContent(
        connectTimeout = connectTimeout,
        readTimeout = readTimeout,
        maxRetries = maxRetries,
        youtubeEnabled = youtubeEnabled,
        youtubeAccount = youtubeAccount,
        openSubsonicEnabled = openSubsonicEnabled,
        url = url,
        server = server,
        jellyfinEnabled = jellyfinEnabled,
        jellyfinUser = jellyfinUser,
        serverName = openSubsonicName(),
        discord = discordSummary(),
        listenBrainz = listenBrainzSummary(),
        lastFm = lastFmSummary(),
        patreon = patreonSummary(patreonToken, patreonProfile),
        // The Patreon account belongs to the device, like a backup
        patreonAllowed = activeId == Profile.DEFAULT_ID,
        defaultProfileName = defaultUser?.name,
        shazamEnabled = shazamEnabled,
        onShazamEnabled = { Preferences.SHAZAM_ENABLED.update(it) },
        onBack = onBack,
        onOpen = onOpen,
        modifier = modifier,
        // A source's own proxy, on its page, overrides this one
        proxy = {
            ProxySettings(
                source = null,
                enabled = Preferences.NETWORK_PROXY_ENABLED,
                type = Secrets.NETWORK_PROXY_TYPE,
                host = Secrets.NETWORK_PROXY_HOST,
                port = Secrets.NETWORK_PROXY_PORT,
                username = Secrets.NETWORK_PROXY_USERNAME,
                password = Secrets.NETWORK_PROXY_PASSWORD,
            )
        },
    )
}

/**
 * @param url the OpenSubsonic server's address, empty while there is none
 * @param serverName what the server is called, see [openSubsonicName]
 * @param discord the status of Discord's presence, see [discordSummary]
 * @param listenBrainz the status of ListenBrainz, see [listenBrainzSummary]
 * @param lastFm the status of Last.fm, see [lastFmSummary]
 * @param hasLastFm whether the build has Last.fm, its row is grayed out otherwise
 * @param patreon the Patreon account, see [patreonSummary]
 * @param patreonAllowed whether the profile may open the Patreon page; the row is grayed out
 * otherwise, naming [defaultProfileName] (`null` while it loads, the note stays hidden)
 * @param shazamEnabled whether song recognition may send what the microphone hears to Shazam
 * @param proxy the app's proxy, see [ProxySettings]
 */
@Composable
private fun NetworkSettingsContent(
    connectTimeout: Int,
    readTimeout: Int,
    maxRetries: Int,
    youtubeEnabled: Boolean,
    youtubeAccount: YouTubeAccountState,
    openSubsonicEnabled: Boolean,
    url: String,
    server: CheckState,
    jellyfinEnabled: Boolean,
    jellyfinUser: String,
    serverName: String,
    discord: String,
    listenBrainz: String,
    lastFm: String,
    patreon: String,
    patreonAllowed: Boolean,
    defaultProfileName: String?,
    shazamEnabled: Boolean,
    onShazamEnabled: (Boolean) -> Unit,
    onBack: () -> Unit,
    onOpen: (Route) -> Unit,
    modifier: Modifier = Modifier,
    proxy: @Composable () -> Unit,
    hasLastFm: Boolean = BuildConfig.HAS_LASTFM,
) {
    SettingsPage(
        stringResource(Res.string.screen_title_network),
        onBack,
        modifier,
        restartApp = true
    ) {
        SettingsSection(stringResource(Res.string.setting_header_requests))
        SecondSetting(
            title = stringResource(Res.string.setting_title_connect_timeout),
            value = connectTimeout,
            range = 1..120,
            summary = stringResource(Res.string.setting_description_connect_timeout),
            onSelect = { Preferences.NETWORK_CONNECT_TIMEOUT.update(it) },
        )
        SecondSetting(
            title = stringResource(Res.string.setting_title_read_timeout),
            value = readTimeout,
            range = 1..300,
            summary = stringResource(Res.string.setting_description_read_timeout),
            onSelect = { Preferences.NETWORK_READ_TIMEOUT.update(it) },
        )
        CountSetting(
            title = stringResource(Res.string.setting_title_retries),
            value = maxRetries,
            range = 0..10,
            unit = { pluralStringResource(Res.plurals.unit_time, it) },
            summary = stringResource(Res.string.setting_description_retries),
            onSelect = { Preferences.NETWORK_MAX_RETRIES.update(it) },
            leadingIcon = { SliderIcon(R.drawable.replay, R.drawable.remove) },
            trailingIcon = { SliderIcon(R.drawable.replay, R.drawable.add) },
        )

        proxy()

        SettingsSection(stringResource(Res.string.setting_header_sources))
        SettingsItem(
            title = stringResource(
                R.string.setting_title_configure_source,
                stringResource(Res.string.source_ytm)
            ),
            summary = if (youtubeEnabled) youtubeAccount.summary() else stringResource(Res.string.status_off),
            onClick = { onOpen(YouTubeSettings) },
        )
        SettingsItem(
            title = stringResource(
                R.string.setting_title_configure_source,
                stringResource(Res.string.source_opensubsonic)
            ),
            summary = when {
                !openSubsonicEnabled -> stringResource(Res.string.status_off)
                url.isEmpty() -> stringResource(Res.string.setting_description_configure_opensubsonic_status_no_server)
                else -> server.serverName(serverName)
            },
            onClick = { onOpen(OpenSubsonicSettings) },
        )
        SettingsItem(
            title = stringResource(
                R.string.setting_title_configure_source,
                stringResource(Res.string.source_jellyfin)
            ),
            summary = when {
                !jellyfinEnabled -> stringResource(Res.string.status_off)
                jellyfinUser.isEmpty() -> stringResource(Res.string.status_not_signed_in)
                else -> stringResource(
                    Res.string.setting_description_sign_in_status_signed_in_as,
                    jellyfinUser,
                )
            },
            onClick = { onOpen(JellyfinSettings) },
        )

        SettingsSection(stringResource(Res.string.setting_header_integrations))
        // The foss build has no Discord, its row only says so
        SettingsItem(
            title = stringResource(
                R.string.setting_title_configure_source,
                stringResource(R.string.discord)
            ),
            modifier = if (BuildConfig.NON_FREE_NET) Modifier else Modifier.alpha(DISABLED_ALPHA),
            summary = discord,
            onClick = if (BuildConfig.NON_FREE_NET) ({ onOpen(DiscordSettings) }) else null,
        )
        SettingsItem(
            title = stringResource(
                R.string.setting_title_configure_source,
                stringResource(R.string.listenbrainz)
            ),
            summary = listenBrainz,
            onClick = { onOpen(ListenBrainzSettings) },
        )
        // Only the patreon build has it, the others' row says so
        SettingsItem(
            title = stringResource(
                R.string.setting_title_configure_source,
                stringResource(R.string.lastfm)
            ),
            modifier = if (hasLastFm) Modifier else Modifier.alpha(DISABLED_ALPHA),
            summary = lastFm,
            onClick = if (hasLastFm) ({ onOpen(LastFmSettings) }) else null,
        )
        // Only the patreon build has it, the others' row says so
        val canOpenPatreon = IS_PATREON && patreonAllowed
        SettingsItem(
            title = stringResource(
                R.string.setting_title_configure_source,
                stringResource(R.string.patreon)
            ),
            modifier = if (canOpenPatreon) Modifier else Modifier.alpha(DISABLED_ALPHA),
            summary = if (!IS_PATREON || patreonAllowed || defaultProfileName == null) {
                patreon
            } else {
                val only = stringResource(
                    R.string.setting_description_patreon_status_default_profile_only,
                    stringResource(Res.string.quoted, defaultProfileName),
                )
                "$patreon\n$only"
            },
            onClick = if (canOpenPatreon) ({ onOpen(PatreonSettings) }) else null,
        )
        SwitchSetting(
            title = stringResource(
                R.string.setting_title_shazam_enabled,
                stringResource(Res.string.shazam)
            ),
            checked = shazamEnabled && BuildConfig.NON_FREE_NET,
            onCheckedChange = onShazamEnabled,
            summary = if (BuildConfig.NON_FREE_NET) {
                stringResource(
                    R.string.setting_description_shazam_enabled,
                    stringResource(Res.string.shazam)
                )
            } else {
                stringResource(
                    R.string.status_not_available_in,
                    BuildConfig.FLAVOR.uppercase()
                )
            },
            enabled = BuildConfig.NON_FREE_NET,
        )
    }
}

@ScreenPreviews
@Composable
private fun NetworkSettingsPreview() = PreviewTheme {
    NetworkSettingsContent(
        connectTimeout = 15,
        readTimeout = 30,
        maxRetries = 3,
        youtubeEnabled = true,
        youtubeAccount = YouTubeAccountState.SignedIn(
            YouTubeAccount(
                "Neon Coast",
                "@neoncoast",
                null
            )
        ),
        openSubsonicEnabled = true,
        url = "https://music.example.com",
        server = CheckState.Done(
            ServerCheck.Success(ServerInfo("1.16.1", "navidrome", "0.58.0", isOpenSubsonic = true))
        ),
        jellyfinEnabled = false,
        jellyfinUser = "",
        serverName = "Navidrome",
        discord = "Signed in as neoncoast",
        listenBrainz = "Signed in as neoncoast",
        lastFm = "Signed in as neoncoast",
        patreon = "Signed in as Neon Coast",
        patreonAllowed = true,
        defaultProfileName = "Neon Coast",
        shazamEnabled = true,
        onShazamEnabled = {},
        onBack = {},
        onOpen = {},
        proxy = { PreviewProxySettings(source = null) },
    )
}
