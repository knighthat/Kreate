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

package me.knighthat.kreate3.ui.screen.settings.general

import android.content.Intent
import android.content.res.Resources
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.app_name
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.screen_title_general
import me.knighthat.kreate3.composeapp.resources.second
import me.knighthat.kreate3.composeapp.resources.setting_description_confirm_exit_status_off
import me.knighthat.kreate3.composeapp.resources.setting_description_local_loudness
import me.knighthat.kreate3.composeapp.resources.setting_description_local_scan
import me.knighthat.kreate3.composeapp.resources.setting_description_log_copy
import me.knighthat.kreate3.composeapp.resources.setting_description_log_export
import me.knighthat.kreate3.composeapp.resources.setting_description_log_keep
import me.knighthat.kreate3.composeapp.resources.setting_description_log_rollover_size
import me.knighthat.kreate3.composeapp.resources.setting_description_minimum_chars
import me.knighthat.kreate3.composeapp.resources.setting_description_minimum_match
import me.knighthat.kreate3.composeapp.resources.setting_description_notification_opens_player
import me.knighthat.kreate3.composeapp.resources.setting_description_picture_in_picture
import me.knighthat.kreate3.composeapp.resources.setting_description_picture_in_picture_text_size
import me.knighthat.kreate3.composeapp.resources.setting_header_albums
import me.knighthat.kreate3.composeapp.resources.setting_header_artists
import me.knighthat.kreate3.composeapp.resources.setting_header_fuzzy_search
import me.knighthat.kreate3.composeapp.resources.setting_header_library
import me.knighthat.kreate3.composeapp.resources.setting_header_logging
import me.knighthat.kreate3.composeapp.resources.setting_header_navigation
import me.knighthat.kreate3.composeapp.resources.setting_header_picture_in_picture
import me.knighthat.kreate3.composeapp.resources.setting_header_playlists
import me.knighthat.kreate3.composeapp.resources.setting_header_privacy
import me.knighthat.kreate3.composeapp.resources.setting_title_always_fuzzy_search
import me.knighthat.kreate3.composeapp.resources.setting_title_confirm_exit
import me.knighthat.kreate3.composeapp.resources.setting_title_crash_log_retention
import me.knighthat.kreate3.composeapp.resources.setting_title_exit_on_back
import me.knighthat.kreate3.composeapp.resources.setting_title_first_button
import me.knighthat.kreate3.composeapp.resources.setting_title_local_loudness
import me.knighthat.kreate3.composeapp.resources.setting_title_local_scan
import me.knighthat.kreate3.composeapp.resources.setting_title_log_copy
import me.knighthat.kreate3.composeapp.resources.setting_title_log_export
import me.knighthat.kreate3.composeapp.resources.setting_title_log_keep
import me.knighthat.kreate3.composeapp.resources.setting_title_log_level
import me.knighthat.kreate3.composeapp.resources.setting_title_log_rollover_size
import me.knighthat.kreate3.composeapp.resources.setting_title_minimum_chars
import me.knighthat.kreate3.composeapp.resources.setting_title_minimum_match
import me.knighthat.kreate3.composeapp.resources.setting_title_notification_opens_player
import me.knighthat.kreate3.composeapp.resources.setting_title_page_button
import me.knighthat.kreate3.composeapp.resources.setting_title_scan_interval
import me.knighthat.kreate3.composeapp.resources.setting_title_screenshot_credentials
import me.knighthat.kreate3.composeapp.resources.setting_title_second_button
import me.knighthat.kreate3.composeapp.resources.setting_title_text_size
import me.knighthat.kreate3.composeapp.resources.status_off
import me.knighthat.kreate3.composeapp.resources.unit_character
import me.knighthat.kreate3.composeapp.resources.unit_file
import me.knighthat.kreate3.constant.AutoUpdateMode
import me.knighthat.kreate3.constant.LogLevel
import me.knighthat.kreate3.constant.PlaylistButton
import me.knighthat.kreate3.constant.QueueAction
import me.knighthat.kreate3.constant.UpdateChannel
import me.knighthat.kreate3.database.repository.UserRepository
import me.knighthat.kreate3.logging.LogActions
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.preferences.GlobalPreferences
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Profile
import me.knighthat.kreate3.preferences.ProfileManager
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SliderIcon
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.labelsOf
import me.knighthat.kreate3.ui.screen.player.PICTURE_IN_PICTURE_TEXT_SIZES
import me.knighthat.kreate3.ui.screen.settings.ChoiceSetting
import me.knighthat.kreate3.ui.screen.settings.CountSetting
import me.knighthat.kreate3.ui.screen.settings.MinuteSetting
import me.knighthat.kreate3.ui.screen.settings.NumberSetting
import me.knighthat.kreate3.ui.screen.settings.PercentSetting
import me.knighthat.kreate3.ui.screen.settings.SecondSetting
import me.knighthat.kreate3.ui.screen.settings.SettingsItem
import me.knighthat.kreate3.ui.screen.settings.SettingsNote
import me.knighthat.kreate3.ui.screen.settings.SettingsPage
import me.knighthat.kreate3.ui.screen.settings.SettingsSection
import me.knighthat.kreate3.ui.screen.settings.SliderSetting
import me.knighthat.kreate3.ui.screen.settings.SwitchSetting
import me.knighthat.kreate3.update.AppUpdater
import me.knighthat.kreate3.utils.AUDIO_PERMISSION
import me.knighthat.kreate3.utils.IS_ANDROID_11_AND_UP
import me.knighthat.kreate3.utils.hasAudioPermission
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.getKoin
import org.koin.compose.koinInject
import kotlin.time.Duration.Companion.milliseconds
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlow

/** A permission answer sooner than this after asking came without a prompt: nobody answers that fast. */
private val NO_PROMPT = 300.milliseconds

/** The minutes the scan interval slider goes between, from 10 to 2 hours, in steps of [SCAN_STEP]. */
private val SCAN_INTERVALS = 10..120
private const val SCAN_STEP = 10

/**
 * How the app behaves: first the app's updates (shown unavailable unless the build updates
 * itself), then scanning the device, leaving the app, opening it from the media notification, the
 * button of album and artist pages and the buttons of playlist pages, then logging. What is kept
 * on the device is on the Data page. The logging settings are [GlobalPreferences], only the default profile
 * changes them; exporting and copying the log are open to every profile.
 */
@Composable
fun GeneralSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    profileManager: ProfileManager = koinInject(),
    userRepository: UserRepository = koinInject(),
    notifier: Notifier = koinInject(),
) {
    val localScan by Preferences.LOCAL_SCAN.collectAsStateWithLifecycle()
    val localLoudness by Preferences.LOCAL_LOUDNESS.collectAsStateWithLifecycle()
    val scanInterval by Preferences.LOCAL_SCAN_INTERVAL.collectAsStateWithLifecycle()
    val exitOnBack by Preferences.EXIT_ON_BACK.collectAsStateWithLifecycle()
    val exitTimeout by Preferences.EXIT_CONFIRMATION_TIMEOUT.collectAsStateWithLifecycle()
    val notificationOpensPlayer by Preferences.NOTIFICATION_OPENS_PLAYER.collectAsStateWithLifecycle()
    val screenshotCredentials by Preferences.SCREENSHOT_CREDENTIALS.collectAsStateWithLifecycle()
    val fuzzyAlways by Preferences.FUZZY_SEARCH_ALWAYS.collectAsStateWithLifecycle()
    val fuzzyMinChars by Preferences.FUZZY_SEARCH_MIN_CHARS.collectAsStateWithLifecycle()
    val fuzzyCutoff by Preferences.FUZZY_SEARCH_CUTOFF.collectAsStateWithLifecycle()
    val albumPageAction by Preferences.ALBUM_PAGE_ACTION.collectAsStateWithLifecycle()
    val artistPageAction by Preferences.ARTIST_PAGE_ACTION.collectAsStateWithLifecycle()
    val playlistFirstButton by Preferences.PLAYLIST_FIRST_BUTTON.collectAsStateWithLifecycle()
    val playlistSecondButton by Preferences.PLAYLIST_SECOND_BUTTON.collectAsStateWithLifecycle()
    val pictureInPicture by Preferences.PICTURE_IN_PICTURE.collectAsStateWithLifecycle()
    val pictureInPictureTextSize by
    Preferences.PICTURE_IN_PICTURE_LYRICS_TEXT_SIZE.collectAsStateWithLifecycle()

    val logLevel by GlobalPreferences.LOG_LEVEL.collectAsStateWithLifecycle()
    val logRolloverSize by GlobalPreferences.LOG_ROLLOVER_SIZE.collectAsStateWithLifecycle()
    val logKeep by GlobalPreferences.LOG_KEEP.collectAsStateWithLifecycle()
    val crashLogDays by GlobalPreferences.CRASH_LOG_RETENTION_DAYS.collectAsStateWithLifecycle()

    val activeId by profileManager.activeId.collectFlow()
    val defaultUser by remember(userRepository) { userRepository.find(Profile.DEFAULT_ID) }
        .collectFlow(null)

    // Only a build that updates itself has one, see AppUpdater
    val koin = getKoin()
    val updater = remember(koin) { koin.getOrNull<AppUpdater>() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportTo = rememberLauncherForActivityResult(CreateDocument("text/plain")) { uri ->
        uri?.let { scope.launch { LogActions.export(context, it, notifier) } }
    }

    // Checked when the screen is rendered and again on return from the system settings
    var audioGranted by remember { mutableStateOf(context.hasAudioPermission()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) audioGranted = context.hasAudioPermission()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The system shows its prompt until it's denied for good, after that it answers at once without
    // one and only the app's settings can allow it. A denial from the prompt itself opens nothing.
    var askedAt by remember { mutableLongStateOf(0L) }
    val askAudio = rememberLauncherForActivityResult(RequestPermission()) {
        audioGranted = it
        val withoutPrompt = (SystemClock.elapsedRealtime() - askedAt).milliseconds < NO_PROMPT
        if (!it && withoutPrompt) {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", context.packageName, null))
                .also(context::startActivity)
        }
    }

    GeneralSettingsContent(
        audioGranted = audioGranted,
        onAskAudio = {
            askedAt = SystemClock.elapsedRealtime()
            askAudio.launch(AUDIO_PERMISSION)
        },
        localScan = localScan,
        localLoudness = localLoudness,
        scanInterval = scanInterval,
        exitOnBack = exitOnBack,
        exitTimeout = exitTimeout,
        notificationOpensPlayer = notificationOpensPlayer,
        screenshotCredentials = screenshotCredentials,
        fuzzyAlways = fuzzyAlways,
        fuzzyMinChars = fuzzyMinChars,
        fuzzyCutoff = fuzzyCutoff,
        albumPageAction = albumPageAction,
        artistPageAction = artistPageAction,
        playlistFirstButton = playlistFirstButton,
        playlistSecondButton = playlistSecondButton,
        pictureInPicture = pictureInPicture,
        pictureInPictureTextSize = pictureInPictureTextSize,
        logLevel = logLevel,
        logRolloverSize = logRolloverSize,
        logKeep = logKeep,
        crashLogDays = crashLogDays,
        appWide = activeId == Profile.DEFAULT_ID,
        defaultProfileName = defaultUser?.name,
        onExportLogs = { exportTo.launch(LogActions.exportName()) },
        onCopyLog = { scope.launch { LogActions.copy(context, notifier) } },
        updates = {
            if (updater != null)
                UpdateSettings(updater, activeId == Profile.DEFAULT_ID, defaultUser?.name)
            else
                UpdatesNotAvailable()
        },
        onBack = onBack,
        modifier = modifier,
    )
}

/**
 * @param logRolloverSize in bytes
 * @param crashLogDays how long crash logs are kept
 * @param appWide whether the profile may change the logging, which is [GlobalPreferences]; shown
 * read-only otherwise
 * @param defaultProfileName named in the note of what only the default profile changes, `null`
 * while it loads and the note stays hidden
 * @param onExportLogs asks where to save the latest log file
 * @param onCopyLog copies the latest part of the log
 * @param updates the Updates section, [UpdateSettings] in a build that updates itself,
 * [UpdatesNotAvailable] in the others
 */
@Composable
private fun GeneralSettingsContent(
    audioGranted: Boolean,
    onAskAudio: () -> Unit,
    localScan: Boolean,
    localLoudness: Boolean,
    scanInterval: Int,
    exitOnBack: Boolean,
    exitTimeout: Int,
    notificationOpensPlayer: Boolean,
    screenshotCredentials: Boolean,
    fuzzyAlways: Boolean,
    fuzzyMinChars: Int,
    fuzzyCutoff: Int,
    albumPageAction: QueueAction,
    artistPageAction: QueueAction,
    playlistFirstButton: PlaylistButton,
    playlistSecondButton: PlaylistButton,
    pictureInPicture: Boolean,
    pictureInPictureTextSize: Int,
    logLevel: LogLevel,
    logRolloverSize: Long,
    logKeep: Int,
    crashLogDays: Int,
    appWide: Boolean,
    defaultProfileName: String?,
    onExportLogs: () -> Unit,
    onCopyLog: () -> Unit,
    updates: @Composable () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current

    SettingsPage(stringResource(Res.string.screen_title_general), onBack, modifier) {
        updates()

        SettingsSection(stringResource(Res.string.setting_header_library))
        // Without the permission there is nothing to scan: off and out of reach
        val scanOn = localScan && audioGranted
        SwitchSetting(
            title = stringResource(Res.string.setting_title_local_scan),
            checked = scanOn,
            onCheckedChange = { Preferences.LOCAL_SCAN.update(it) },
            summary = if (audioGranted) {
                stringResource(Res.string.setting_description_local_scan)
            } else {
                stringResource(
                    R.string.setting_description_local_scan_no_permission,
                    stringResource(Res.string.app_name)
                )
            },
            enabled = audioGranted,
            onDisabledClick = onAskAudio,
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_local_loudness),
            checked = localLoudness,
            onCheckedChange = { Preferences.LOCAL_LOUDNESS.update(it) },
            summary = stringResource(Res.string.setting_description_local_loudness),
            enabled = scanOn,
        )
        MinuteSetting(
            title = stringResource(Res.string.setting_title_scan_interval),
            // A value saved before the slider that falls between two stops shows the nearer one
            value = ((scanInterval - SCAN_INTERVALS.first + SCAN_STEP / 2) / SCAN_STEP)
                .coerceIn(0, (SCAN_INTERVALS.last - SCAN_INTERVALS.first) / SCAN_STEP)
                .let { SCAN_INTERVALS.first + it * SCAN_STEP },
            range = SCAN_INTERVALS,
            step = SCAN_STEP,
            onSelect = { Preferences.LOCAL_SCAN_INTERVAL.update(it) },
            summary = {
                resources.getString(
                    R.string.setting_description_scan_interval,
                    resources.getQuantityString(R.plurals.minute, it, it)
                )
            },
            enabled = scanOn,
        )

        SettingsSection(stringResource(Res.string.setting_header_navigation))
        SwitchSetting(
            title = stringResource(Res.string.setting_title_exit_on_back),
            checked = exitOnBack,
            onCheckedChange = { Preferences.EXIT_ON_BACK.update(it) },
            summary = stringResource(
                if (exitOnBack)
                    R.string.setting_description_exit_on_back_on
                else
                    R.string.setting_description_exit_on_back_off
            ),
        )
        if (exitOnBack) {
            val off = stringResource(Res.string.status_off)
            // 0 seconds closes the app at once
            SecondSetting(
                title = stringResource(Res.string.setting_title_confirm_exit),
                value = exitTimeout,
                range = 0..10,
                onSelect = { Preferences.EXIT_CONFIRMATION_TIMEOUT.update(it) },
                summary = if (exitTimeout == 0) {
                    stringResource(Res.string.setting_description_confirm_exit_status_off)
                } else {
                    stringResource(
                        R.string.setting_description_confirm_exit_status_on,
                        pluralStringResource(Res.plurals.second, exitTimeout, exitTimeout)
                    )
                },
                number = { if (it == 0) off else it.toString() },
            )
        }
        SwitchSetting(
            title = stringResource(Res.string.setting_title_notification_opens_player),
            checked = notificationOpensPlayer,
            onCheckedChange = { Preferences.NOTIFICATION_OPENS_PLAYER.update(it) },
            summary = stringResource(Res.string.setting_description_notification_opens_player),
        )

        val actionLabels = labelsOf(QueueAction.entries) { it.labelRes }
        SettingsSection(stringResource(Res.string.setting_header_albums))
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_page_button),
            value = albumPageAction,
            options = QueueAction.entries,
            label = actionLabels,
            onSelect = { Preferences.ALBUM_PAGE_ACTION.update(it) },
        )

        SettingsSection(stringResource(Res.string.setting_header_artists))
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_page_button),
            value = artistPageAction,
            options = QueueAction.entries,
            label = actionLabels,
            onSelect = { Preferences.ARTIST_PAGE_ACTION.update(it) },
        )

        val buttonLabels = labelsOf(PlaylistButton.entries) { it.labelRes }
        SettingsSection(stringResource(Res.string.setting_header_playlists))
        // The other button's choice is left out, both can't do the same
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_first_button),
            value = playlistFirstButton,
            options = PlaylistButton.entries - playlistSecondButton,
            label = buttonLabels,
            onSelect = { Preferences.PLAYLIST_FIRST_BUTTON.update(it) },
        )
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_second_button),
            value = playlistSecondButton,
            options = PlaylistButton.entries - playlistFirstButton,
            label = buttonLabels,
            onSelect = { Preferences.PLAYLIST_SECOND_BUTTON.update(it) },
        )

        // The window needs Android 11, older versions don't get the setting
        if (IS_ANDROID_11_AND_UP) {
            SettingsSection(stringResource(Res.string.setting_header_picture_in_picture))
            SwitchSetting(
                title = stringResource(Res.string.setting_header_picture_in_picture),
                checked = pictureInPicture,
                onCheckedChange = { Preferences.PICTURE_IN_PICTURE.update(it) },
                summary = stringResource(Res.string.setting_description_picture_in_picture),
            )
            PercentSetting(
                title = stringResource(Res.string.setting_title_text_size),
                value = pictureInPictureTextSize,
                range = PICTURE_IN_PICTURE_TEXT_SIZES,
                onSelect = { Preferences.PICTURE_IN_PICTURE_LYRICS_TEXT_SIZE.update(it) },
                summary = stringResource(Res.string.setting_description_picture_in_picture_text_size),
                enabled = pictureInPicture,
                leadingIcon = {
                    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.format_size), null, Modifier.size(18.dp))
                    }
                },
                trailingIcon = {
                    Icon(painterResource(R.drawable.format_size), null, Modifier.size(28.dp))
                },
            )
        }

        SettingsSection(stringResource(Res.string.setting_header_fuzzy_search))
        SwitchSetting(
            title = stringResource(Res.string.setting_title_always_fuzzy_search),
            checked = fuzzyAlways,
            onCheckedChange = { Preferences.FUZZY_SEARCH_ALWAYS.update(it) },
        )
        CountSetting(
            title = stringResource(Res.string.setting_title_minimum_chars),
            value = fuzzyMinChars,
            range = 1..10,
            unit = { pluralStringResource(Res.plurals.unit_character, it) },
            onSelect = { Preferences.FUZZY_SEARCH_MIN_CHARS.update(it) },
            summary = stringResource(Res.string.setting_description_minimum_chars),
        )
        PercentSetting(
            title = stringResource(Res.string.setting_title_minimum_match),
            value = fuzzyCutoff,
            range = 50..100,
            onSelect = { Preferences.FUZZY_SEARCH_CUTOFF.update(it) },
            summary = stringResource(Res.string.setting_description_minimum_match),
        )

        SettingsSection(stringResource(Res.string.setting_header_privacy))
        SwitchSetting(
            title = stringResource(Res.string.setting_title_screenshot_credentials),
            checked = screenshotCredentials,
            onCheckedChange = { Preferences.SCREENSHOT_CREDENTIALS.update(it) },
            summary = stringResource(
                if (screenshotCredentials)
                    R.string.setting_description_screenshot_credentials_on
                else
                    R.string.setting_description_screenshot_credentials_off
            ),
        )

        SettingsSection(stringResource(Res.string.setting_header_logging))
        if (!appWide && defaultProfileName != null)
            SettingsNote(
                stringResource(
                    R.string.setting_description_default_profile_only,
                    stringResource(Res.string.quoted, defaultProfileName)
                )
            )
        SliderSetting(
            title = stringResource(Res.string.setting_title_log_level),
            value = logLevel,
            options = LogLevel.entries,
            label = labelsOf(LogLevel.entries) { it.labelRes },
            onSelect = { GlobalPreferences.LOG_LEVEL.update(it) },
            enabled = appWide,
            leadingIcon = { SliderIcon(R.drawable.info) },
            trailingIcon = { SliderIcon(R.drawable.warning) },
        )
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_log_rollover_size),
            value = logRolloverSize,
            options = ROLLOVER_SIZES,
            label = { sizeLabel(resources, it) },
            onSelect = { GlobalPreferences.LOG_ROLLOVER_SIZE.update(it) },
            summary = stringResource(Res.string.setting_description_log_rollover_size) +
                    "\n" + sizeLabel(resources, logRolloverSize),
            enabled = appWide,
        )
        CountSetting(
            title = stringResource(Res.string.setting_title_log_keep),
            value = logKeep,
            range = 1..20,
            unit = { pluralStringResource(Res.plurals.unit_file, it) },
            onSelect = { GlobalPreferences.LOG_KEEP.update(it) },
            summary = stringResource(Res.string.setting_description_log_keep),
            enabled = appWide,
            leadingIcon = { SliderIcon(R.drawable.insert_drive_file) },
            trailingIcon = { SliderIcon(R.drawable.insert_drive_file_stack) },
        )
        NumberSetting(
            title = stringResource(Res.string.setting_title_crash_log_retention),
            value = crashLogDays.toLong(),
            min = 1,
            max = 365,
            onSave = { GlobalPreferences.CRASH_LOG_RETENTION_DAYS.update(it.toInt()) },
            note = {
                stringResource(
                    R.string.setting_description_crash_log_retention,
                    pluralStringResource(R.plurals.day, it.toInt(), it.toInt())
                )
            },
            enabled = appWide,
        )
        SettingsItem(
            title = stringResource(Res.string.setting_title_log_export),
            summary = stringResource(Res.string.setting_description_log_export),
            onClick = onExportLogs,
        )
        SettingsItem(
            title = stringResource(Res.string.setting_title_log_copy),
            summary = stringResource(Res.string.setting_description_log_copy),
            onClick = onCopyLog,
        )
    }
}

private fun sizeLabel(resources: Resources, bytes: Long): String =
    if (bytes < MIB)
        resources.getString(R.string.kib, "${bytes / KIB}")
    else
        resources.getString(R.string.mib, "${bytes / MIB}")

private const val KIB = 1024L
private const val MIB = 1024L * KIB

/** The sizes a log file may grow to before it rolls over. */
private val ROLLOVER_SIZES = listOf(256 * KIB, 512 * KIB, MIB, 2 * MIB, 5 * MIB, 10 * MIB)

@ScreenPreviews
@Composable
private fun GeneralSettingsPreview() = PreviewTheme {
    GeneralSettingsContent(
        audioGranted = true,
        onAskAudio = {},
        localScan = true,
        localLoudness = true,
        scanInterval = 30,
        exitOnBack = true,
        exitTimeout = 2,
        notificationOpensPlayer = true,
        screenshotCredentials = false,
        fuzzyAlways = false,
        fuzzyMinChars = 3,
        fuzzyCutoff = 80,
        albumPageAction = QueueAction.PLAY,
        artistPageAction = QueueAction.SHUFFLE,
        playlistFirstButton = PlaylistButton.PLAY,
        playlistSecondButton = PlaylistButton.SHUFFLE,
        pictureInPicture = false,
        pictureInPictureTextSize = 50,
        logLevel = LogLevel.WARNING,
        logRolloverSize = MIB,
        logKeep = 5,
        crashLogDays = 30,
        appWide = true,
        defaultProfileName = "Default",
        onExportLogs = {},
        onCopyLog = {},
        updates = {
            UpdateSettings(
                mode = AutoUpdateMode.ASK,
                channel = UpdateChannel.BETA,
                checking = false,
                appWide = true,
                defaultProfileName = "Default",
                onSelect = {},
                onSelectChannel = {},
                onCheck = {},
            )
        },
        onBack = {},
    )
}
