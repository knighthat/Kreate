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

package me.knighthat.kreate3.ui.screen.settings.network.youtube

import androidx.annotation.StringRes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_sign_out
import me.knighthat.kreate3.composeapp.resources.dialog_body_sign_out_of_youtube
import me.knighthat.kreate3.composeapp.resources.dialog_title_sign_out
import me.knighthat.kreate3.composeapp.resources.setting_description_account_status_session_ended
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_youtube
import me.knighthat.kreate3.composeapp.resources.setting_header_library
import me.knighthat.kreate3.composeapp.resources.setting_header_playback
import me.knighthat.kreate3.composeapp.resources.setting_header_requests
import me.knighthat.kreate3.composeapp.resources.setting_title_account
import me.knighthat.kreate3.composeapp.resources.setting_title_login_for_playback
import me.knighthat.kreate3.composeapp.resources.setting_title_region
import me.knighthat.kreate3.composeapp.resources.setting_title_searches_per_second
import me.knighthat.kreate3.composeapp.resources.setting_title_sign_in
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.composeapp.resources.status_checking
import me.knighthat.kreate3.composeapp.resources.status_system
import me.knighthat.kreate3.composeapp.resources.unit_search
import me.knighthat.kreate3.constant.PlaybackLogin
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.provider.LibrarySection
import me.knighthat.kreate3.provider.youtube.YOUTUBE_REGIONS
import me.knighthat.kreate3.provider.youtube.YouTubeAccount
import me.knighthat.kreate3.provider.youtube.YouTubeAccountState
import me.knighthat.kreate3.provider.youtube.YouTubeChannel
import me.knighthat.kreate3.provider.youtube.youTubeSyncSetting
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.labelsOf
import me.knighthat.kreate3.ui.component.youTubeLabelRes
import me.knighthat.kreate3.ui.screen.settings.ChoiceSetting
import me.knighthat.kreate3.ui.screen.settings.CountSetting
import me.knighthat.kreate3.ui.screen.settings.LibrarySyncSettings
import me.knighthat.kreate3.ui.screen.settings.MainSwitch
import me.knighthat.kreate3.ui.screen.settings.PreviewProxySettings
import me.knighthat.kreate3.ui.screen.settings.ProxySettings
import me.knighthat.kreate3.ui.screen.settings.SettingsItem
import me.knighthat.kreate3.ui.screen.settings.SettingsPage
import me.knighthat.kreate3.ui.screen.settings.SettingsSection
import me.knighthat.kreate3.ui.screen.settings.StreamQualitySettings
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import java.text.Collator
import java.util.IllformedLocaleException
import java.util.Locale
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlowAsState

/**
 * Whether the YouTube account is used, who is signed in, with a way to sign in or out, the region
 * of the catalog, how good the songs streamed are and the proxy. Only the switch, the region, the
 * quality and the proxy show while the account is off.
 */
@Composable
fun YouTubeSettingsScreen(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: YouTubeAccountViewModel = koinViewModel(),
) {
    val account by viewModel.account.collectFlowAsState()
    val channels by viewModel.channels.collectFlowAsState()
    val pageId by viewModel.pageId.collectFlowAsState()
    val enabled by Preferences.YOUTUBE_ACCOUNT_ENABLED.collectAsStateWithLifecycle()
    val region by Preferences.YOUTUBE_REGION.collectAsStateWithLifecycle()
    val searchesPerSecond by Preferences.YOUTUBE_SEARCHES_PER_SECOND.collectAsStateWithLifecycle()
    val playbackLogin by Preferences.YOUTUBE_PLAYBACK_LOGIN.collectAsStateWithLifecycle()
    val wifiQuality by Preferences.YOUTUBE_QUALITY_WIFI_PREMIUM.collectAsStateWithLifecycle()
    val mobileQuality by Preferences.YOUTUBE_QUALITY_MOBILE_PREMIUM.collectAsStateWithLifecycle()
    // Original is asked for in the session, so the setting is kept on Always while it is picked
    val original = enabled && account is YouTubeAccountState.SignedIn &&
            (wifiQuality == StreamQuality.ORIGINAL || mobileQuality == StreamQuality.ORIGINAL)
    LaunchedEffect(original) {
        if (original) Preferences.YOUTUBE_PLAYBACK_LOGIN.update(PlaybackLogin.ALWAYS)
    }

    YouTubeSettingsContent(
        enabled = enabled,
        account = account,
        channels = channels,
        pageId = pageId,
        region = region,
        searchesPerSecond = searchesPerSecond,
        playbackLogin = playbackLogin,
        playbackLoginLocked = original,
        onEnabledChange = viewModel::setEnabled,
        onSignIn = onSignIn,
        onRetry = viewModel::retry,
        onSignOut = viewModel::signOut,
        onSwitchChannel = viewModel::switchTo,
        onBack = onBack,
        modifier = modifier,
        library = { LibrarySyncSettings({ it.youTubeSyncSetting }, viewModel::setSyncing) },
        quality = { YouTubeQualitySettings(it) },
        // Signed out requests go through it too
        proxy = {
            ProxySettings(
                source = stringResource(Res.string.source_ytm),
                enabled = Preferences.YOUTUBE_PROXY_ENABLED,
                type = Preferences.YOUTUBE_PROXY_TYPE,
                host = Preferences.YOUTUBE_PROXY_HOST,
                port = Preferences.YOUTUBE_PROXY_PORT,
                username = Secrets.YOUTUBE_PROXY_USERNAME,
                password = Secrets.YOUTUBE_PROXY_PASSWORD,
            )
        },
    )
}

/**
 * @param pageId page id of the channel acted as now, empty for the account's own
 * @param region country code of the catalog, empty for the device's region
 * @param searchesPerSecond how many searches of many songs may start in a second
 * @param playbackLogin whether the songs to play are found in the session
 * @param playbackLoginLocked while Original is picked, [playbackLogin] is set to Always and can't
 * be changed
 * @param library what of the account's library is synced, see [LibrarySyncSettings]
 * @param quality the stream quality, with Original while someone is signed in
 * @param proxy YouTube's proxy, see [ProxySettings]
 */
@Composable
private fun YouTubeSettingsContent(
    enabled: Boolean,
    account: YouTubeAccountState,
    channels: List<YouTubeChannel>,
    pageId: String,
    region: String,
    searchesPerSecond: Int,
    playbackLogin: PlaybackLogin,
    playbackLoginLocked: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onSignIn: () -> Unit,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    onSwitchChannel: (YouTubeChannel) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    library: @Composable () -> Unit,
    quality: @Composable (signedIn: Boolean) -> Unit,
    proxy: @Composable () -> Unit,
) {
    var askSignOut by remember { mutableStateOf(false) }
    var pickChannel by remember { mutableStateOf(false) }
    // A choice only when the account has several channels
    val canSwitch = channels.size > 1

    SettingsPage(stringResource(Res.string.source_ytm), onBack, modifier) {
        MainSwitch(
            title = stringResource(
                R.string.setting_title_use_youtube_account,
                stringResource(Res.string.source_ytm)
            ),
            summary = stringResource(
                if (enabled)
                    R.string.setting_description_use_youtube_account_on
                else
                    R.string.setting_description_use_youtube_account_off,
                stringResource(Res.string.source_ytm)
            ),
            checked = enabled,
            onCheckedChange = onEnabledChange,
        )

        // The session stays when hidden, it is used again once the setting is back on
        if (enabled) {

            SettingsSection(stringResource(Res.string.setting_title_account))
            when (val state = account) {
                YouTubeAccountState.SignedOut -> SettingsItem(
                    title = stringResource(Res.string.setting_title_sign_in),
                    summary = stringResource(Res.string.setting_description_sign_in_youtube),
                    onClick = onSignIn,
                    trailing = {
                        Icon(painterResource(R.drawable.chevron_right), contentDescription = null)
                    },
                )

                YouTubeAccountState.Checking ->
                    SettingsItem(
                        title = stringResource(Res.string.setting_title_account),
                        summary = stringResource(Res.string.status_checking)
                    )

                is YouTubeAccountState.SignedIn -> SettingsItem(
                    title = state.account.name,
                    summary = stringResource(
                        if (canSwitch)
                            R.string.setting_description_tap_to_change_channel
                        else
                            R.string.setting_description_tap_to_sign_out
                    ),
                    onClick = { if (canSwitch) pickChannel = true else askSignOut = true },
                )

                YouTubeAccountState.Ended -> SettingsItem(
                    title = stringResource(
                        R.string.status_signed_out,
                        stringResource(Res.string.source_ytm)
                    ),
                    summary = stringResource(Res.string.setting_description_account_status_session_ended),
                    onClick = onSignIn,
                    trailing = {
                        Icon(painterResource(R.drawable.chevron_right), contentDescription = null)
                    },
                )

                is YouTubeAccountState.Failed -> SettingsItem(
                    title = stringResource(Res.string.setting_title_account),
                    summary = stringResource(
                        R.string.setting_description_account_status_failed,
                        state.reason ?: stringResource(
                            R.string.setting_description_account_status_unreachable,
                            stringResource(Res.string.source_ytm),
                        )
                    ),
                    onClick = onRetry,
                )
            }
            if (account != YouTubeAccountState.SignedOut) {
                SettingsSection(stringResource(Res.string.setting_header_library))
                library()
            }
            if (pickChannel && canSwitch)
                YouTubeChannelPicker(
                    channels = channels,
                    pageId = pageId,
                    onPick = {
                        pickChannel = false
                        onSwitchChannel(it)
                    },
                    onDismiss = { pickChannel = false },
                    dismissLabel = stringResource(Res.string.action_sign_out),
                    onDismissClick = {
                        pickChannel = false
                        askSignOut = true
                    },
                )
            if (askSignOut)
                AlertDialog(
                    onDismissRequest = { askSignOut = false },
                    title = {
                        Text(
                            stringResource(
                                Res.string.dialog_title_sign_out,
                                stringResource(Res.string.source_ytm)
                            )
                        )
                    },
                    text = {
                        Text(
                            stringResource(
                                Res.string.dialog_body_sign_out_of_youtube,
                                stringResource(Res.string.source_ytm)
                            )
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            askSignOut = false
                            onSignOut()
                        }) { Text(stringResource(Res.string.action_sign_out)) }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            askSignOut = false
                        }) { Text(stringResource(Res.string.action_cancel)) }
                    },
                )
        }

        // Signed out requests are sent with it too
        SettingsSection(stringResource(Res.string.setting_title_region))
        RegionSetting(region)

        // Searches of many songs wait their turn, see BatchSearches
        SettingsSection(stringResource(Res.string.setting_header_requests))
        CountSetting(
            title = stringResource(Res.string.setting_title_searches_per_second),
            value = searchesPerSecond,
            range = 1..5,
            unit = { pluralStringResource(Res.plurals.unit_search, it) },
            summary = stringResource(
                R.string.setting_description_searches_per_second,
                stringResource(Res.string.source_ytm),
            ),
            onSelect = { Preferences.YOUTUBE_SEARCHES_PER_SECOND.update(it) },
        )

        // YouTube plays signed out too, only Original needs the account
        SettingsSection(stringResource(Res.string.setting_header_playback))
        quality(enabled && account is YouTubeAccountState.SignedIn)
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_login_for_playback),
            value = playbackLogin,
            options = PlaybackLogin.entries,
            label = labelsOf(PlaybackLogin.entries) { it.labelRes },
            summary = stringResource(playbackLogin.descriptionRes),
            onSelect = { Preferences.YOUTUBE_PLAYBACK_LOGIN.update(it) },
            enabled = !playbackLoginLocked,
        )

        proxy()
    }
}

/** What the option does, the dialog only names it. */
private val PlaybackLogin.descriptionRes: Int
    @StringRes get() = when (this) {
        PlaybackLogin.NEVER -> R.string.setting_description_login_for_playback_never
        PlaybackLogin.ON_FAILURE -> R.string.setting_description_login_for_playback_on_failure
        PlaybackLogin.ALWAYS -> R.string.setting_description_login_for_playback_always
    }

/**
 * The country of the catalog, each named in the app's language and sorted by that name, after
 * System (empty) which follows the device.
 */
@Composable
private fun RegionSetting(region: String) {
    val locale = LocalResources.current.configuration.locales[0]
    val regions = remember(locale) {
        val collator = Collator.getInstance(locale)
        listOf("") + YOUTUBE_REGIONS.sortedWith(compareBy(collator) { name(it, locale) })
    }
    val system = stringResource(Res.string.status_system)
    ChoiceSetting(
        title = stringResource(Res.string.setting_title_region),
        value = region,
        options = regions,
        label = { if (it.isEmpty()) system else name(it, locale) },
        onSelect = { Preferences.YOUTUBE_REGION.update(it) },
    )
}

private fun name(region: String, locale: Locale): String =
    try {
        Locale.Builder().setRegion(region).build().getDisplayCountry(locale)
    } catch (_: IllformedLocaleException) {
        // Not a code Locale knows, shown as it is
        region
    }

/**
 * The settings of while someone is [signedIn], with Original, or of while nobody is. Each keeps
 * its values while the other shows.
 */
@Composable
private fun YouTubeQualitySettings(signedIn: Boolean) =
    if (signedIn) {
        StreamQualitySettings(
            wifi = Preferences.YOUTUBE_QUALITY_WIFI_PREMIUM,
            mobile = Preferences.YOUTUBE_QUALITY_MOBILE_PREMIUM,
            label = labelsOf(StreamQuality.entries) { it.youTubeLabelRes },
        )
    } else {
        StreamQualitySettings(
            wifi = Preferences.YOUTUBE_QUALITY_WIFI,
            mobile = Preferences.YOUTUBE_QUALITY_MOBILE,
            label = labelsOf(StreamQuality.entries) { it.youTubeLabelRes },
            options = StreamQuality.entries - StreamQuality.ORIGINAL,
        )
    }

@ScreenPreviews
@Composable
private fun YouTubeSettingsPreview() = PreviewTheme {
    YouTubeSettingsContent(
        enabled = true,
        account = YouTubeAccountState.SignedIn(YouTubeAccount("Neon Coast", "@neoncoast", null)),
        channels = emptyList(),
        pageId = "",
        region = "VN",
        searchesPerSecond = 2,
        playbackLogin = PlaybackLogin.ALWAYS,
        playbackLoginLocked = true,
        onEnabledChange = {},
        onSignIn = {},
        onRetry = {},
        onSignOut = {},
        onSwitchChannel = {},
        onBack = {},
        library = {
            LibrarySyncSettings(LibrarySection.entries.associateWith { true }) { _, _ -> }
        },
        quality = {
            StreamQualitySettings(
                wifi = StreamQuality.ORIGINAL,
                mobile = StreamQuality.MEDIUM,
                label = labelsOf(StreamQuality.entries) { it.youTubeLabelRes },
                onWifiChange = {},
                onMobileChange = {},
            )
        },
        proxy = { PreviewProxySettings(stringResource(Res.string.source_ytm)) },
    )
}
