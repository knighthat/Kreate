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

package me.knighthat.kreate3.ui.screen

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import me.knighthat.kreate3.composeapp.resources.source_jellyfin
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import me.knighthat.kreate3.BuildConfig
import me.knighthat.kreate3.KreateActivity
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_AUTO_UPDATE
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_CONTRAST_LEVEL
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_DONE_ACTION
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_JELLYFIN_URL
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_OPEN_SUBSONIC_AUTH
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_OPEN_SUBSONIC_QUALITY_MOBILE
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_OPEN_SUBSONIC_QUALITY_WIFI
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_OPEN_SUBSONIC_URL
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_PROFILE_NAME
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_THEME_MODE
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_TOS_CHECKSUM
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_YOUTUBE_QUALITY_MOBILE
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_YOUTUBE_QUALITY_WIFI
import me.knighthat.kreate3.KreateActivity.Companion.SETUP_WIZARD_YOUTUBE_SIGNED_IN
import me.knighthat.kreate3.KreateApplication
import me.knighthat.kreate3.R
import me.knighthat.kreate3.backup.Backup
import me.knighthat.kreate3.backup.BackupException
import me.knighthat.kreate3.backup.LegacyBackup
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_go_back
import me.knighthat.kreate3.composeapp.resources.action_grant
import me.knighthat.kreate3.composeapp.resources.action_next
import me.knighthat.kreate3.composeapp.resources.action_skip
import me.knighthat.kreate3.composeapp.resources.app_name
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_invalid_api_key
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_wrong_credentials
import me.knighthat.kreate3.composeapp.resources.setting_title_contrast
import me.knighthat.kreate3.composeapp.resources.setting_title_theme
import me.knighthat.kreate3.composeapp.resources.source_opensubsonic
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.composeapp.resources.status_checking_server
import me.knighthat.kreate3.composeapp.resources.status_granted
import me.knighthat.kreate3.composeapp.resources.status_signed_in
import me.knighthat.kreate3.composeapp.resources.status_unreachable
import me.knighthat.kreate3.composeapp.resources.wizard_backup_ready
import me.knighthat.kreate3.composeapp.resources.wizard_backup_ready_description
import me.knighthat.kreate3.composeapp.resources.wizard_dear_user
import me.knighthat.kreate3.composeapp.resources.wizard_distributed_under
import me.knighthat.kreate3.composeapp.resources.wizard_get_started
import me.knighthat.kreate3.composeapp.resources.wizard_import_entry
import me.knighthat.kreate3.composeapp.resources.wizard_import_intro
import me.knighthat.kreate3.composeapp.resources.wizard_install_updates
import me.knighthat.kreate3.composeapp.resources.wizard_install_updates_description
import me.knighthat.kreate3.composeapp.resources.wizard_intro
import me.knighthat.kreate3.composeapp.resources.wizard_microphone
import me.knighthat.kreate3.composeapp.resources.wizard_microphone_description
import me.knighthat.kreate3.composeapp.resources.wizard_music
import me.knighthat.kreate3.composeapp.resources.wizard_music_description
import me.knighthat.kreate3.composeapp.resources.wizard_notifications
import me.knighthat.kreate3.composeapp.resources.wizard_notifications_description
import me.knighthat.kreate3.composeapp.resources.wizard_permissions_intro
import me.knighthat.kreate3.composeapp.resources.wizard_profile_entry
import me.knighthat.kreate3.composeapp.resources.wizard_profile_intro_migrated
import me.knighthat.kreate3.composeapp.resources.wizard_quality_intro
import me.knighthat.kreate3.composeapp.resources.wizard_reading_the_backup
import me.knighthat.kreate3.composeapp.resources.wizard_restore_a_backup
import me.knighthat.kreate3.composeapp.resources.wizard_restore_a_backup_description
import me.knighthat.kreate3.composeapp.resources.wizard_sign_in_entry
import me.knighthat.kreate3.composeapp.resources.wizard_sign_in_intro
import me.knighthat.kreate3.composeapp.resources.wizard_sign_in_status_certificate_untrusted
import me.knighthat.kreate3.composeapp.resources.wizard_sign_in_tile_description
import me.knighthat.kreate3.composeapp.resources.wizard_start_listening
import me.knighthat.kreate3.constant.ContrastLevel
import me.knighthat.kreate3.constant.OpenSubsonicAuth
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.constant.ThemeMode
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.preferences.StagedOpenSubsonic
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.provider.HttpClientFactory
import me.knighthat.kreate3.provider.opensubsonic.CheckState
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.provider.jellyfin.JellyfinException
import me.knighthat.kreate3.provider.jellyfin.stagedJellyfinProvider
import me.knighthat.kreate3.provider.opensubsonic.stagedOpenSubsonicProvider
import me.knighthat.kreate3.ui.screen.settings.network.jellyfin.JellyfinSignInContent
import me.knighthat.kreate3.ui.screen.settings.network.jellyfin.signInMessage
import me.knighthat.kreate3.provider.youtube.YouTubeChannel
import me.knighthat.kreate3.provider.youtube.YouTubeException
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.TileButton
import me.knighthat.kreate3.ui.component.icon
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.labelsOf
import me.knighthat.kreate3.ui.component.openSubsonicLabelRes
import me.knighthat.kreate3.ui.component.themeModeLabels
import me.knighthat.kreate3.ui.component.youTubeLabelRes
import me.knighthat.kreate3.ui.screen.recognition.NO_PROMPT_MILLIS
import me.knighthat.kreate3.ui.screen.settings.StreamQualitySettings
import me.knighthat.kreate3.ui.screen.settings.network.opensubsonic.OpenSubsonicSignInContent
import me.knighthat.kreate3.ui.screen.settings.network.youtube.YouTubeChannelPicker
import me.knighthat.kreate3.ui.screen.settings.network.youtube.YouTubeSignInContent
import me.knighthat.kreate3.ui.screen.settings.network.youtube.keepYouTubeSession
import me.knighthat.kreate3.ui.theme.KreateTheme
import me.knighthat.kreate3.utils.AUDIO_PERMISSION
import me.knighthat.kreate3.utils.IS_ANDROID_8_AND_UP
import me.knighthat.kreate3.utils.hasAudioPermission
import me.knighthat.kreate3.utils.hasMicrophonePermission
import me.knighthat.kreate3.utils.hasNotificationPermission
import me.knighthat.kreate3.utils.verticalScrollbar
import okhttp3.OkHttpClient
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import java.io.FileNotFoundException
import java.io.IOException
import java.security.MessageDigest


// Same name the profile manager gives the profile it creates
private const val DEFAULT_PROFILE_NAME = "Default"

private const val LICENSE_URL = "https://opensource.org/license/gpl-3.0"

private const val LICENSE_NAME = "GPL 3.0 License"

private const val PAGE_WELCOME = 0
private const val PAGE_PERMISSIONS = 1
private const val PAGE_IMPORT = 2
private const val PAGE_SIGN_IN = 3
private const val PAGE_PROFILE = 4
private const val PAGE_TERMS = 5

private val PAGE_TITLES = listOf(
    R.string.screen_title_welcome,
    R.string.screen_title_permissions,
    R.string.screen_title_import,
    R.string.screen_title_sign_in,
    R.string.screen_title_basic_settings,
    R.string.screen_title_terms_of_service,
)

// The platforms with non-free services are the ones that update themselves. Before Android 8 there
// is no permission per app to grant
private val ASKS_TO_INSTALL = BuildConfig.NON_FREE_NET && IS_ANDROID_8_AND_UP

/** Whether the permission the wizard asks for to update automatically is granted. */
@SuppressLint("NewApi")
private fun Context.mayInstallUpdates(): Boolean =
    ASKS_TO_INSTALL && packageManager.canRequestPackageInstalls()

/**
 * @param message why the backup can't be restored, `null` when it will be
 * @param legacy whether it is the old app's archive, which brings no settings of its own
 * @param server the OpenSubsonic server the backup keeps, to fill in the sign in page
 */
private class ImportResult(
    val message: String?,
    val legacy: Boolean = false,
    val server: StagedOpenSubsonic? = null,
)

/** The sources the wizard signs in to, each on a page of its own over the wizard. */
private enum class WizardSource { YOUTUBE_MUSIC, OPEN_SUBSONIC, JELLYFIN }

/**
 * Keeps the backup at [uri], it is restored when the app starts after setup.
 */
private suspend fun Context.importBackup(uri: Uri): ImportResult =
    try {
        val input = withContext(Dispatchers.IO) { contentResolver.openInputStream(uri) }
            ?: throw FileNotFoundException()
        val isLegacy = input.use(LegacyBackup::isLegacy)
        val again = withContext(Dispatchers.IO) { contentResolver.openInputStream(uri) }
            ?: throw FileNotFoundException()
        again.use {
            if (isLegacy) LegacyBackup.stageWithoutRollback(
                this,
                it
            ) else Backup.stageWithoutRollback(this, it)
        }
        ImportResult(
            message = null,
            legacy = isLegacy,
            server = if (isLegacy) null else Backup.stagedOpenSubsonic(this),
        )
    } catch (e: BackupException) {
        ImportResult(e.describe(this))
    } catch (_: IOException) {
        ImportResult(getString(R.string.status_couldnt_read_backup))
    } catch (_: SecurityException) {
        ImportResult(getString(R.string.status_couldnt_read_backup))
    }

@Composable
private fun StepColumn(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) { content() }
}

@Composable
private fun ListEntryTitle(text: String) =
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium
    )

@Composable
private fun ListEntrySubtitle(text: String) =
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = ListItemDefaults.colors().supportingContentColor.copy(alpha = .7f)
    )

@Composable
private fun Welcome() {
    @Composable
    fun Entry(
        headline: String,
        supportingText: String
    ) {
        ListItem(
            content = { ListEntryTitle(headline) },
            supportingContent = {
                if (supportingText.isNotBlank())
                    ListEntrySubtitle(supportingText)
            },
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent
            ),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(Res.string.wizard_dear_user),
                style = MaterialTheme.typography.headlineMedium
            )
            Text(stringResource(Res.string.wizard_intro))

            Entry(
                stringResource(PAGE_TITLES[PAGE_PERMISSIONS]),
                stringResource(
                    R.string.wizard_permissions_entry,
                    stringResource(Res.string.app_name)
                )
            )
            Entry(
                stringResource(PAGE_TITLES[PAGE_IMPORT]),
                stringResource(Res.string.wizard_import_entry)
            )
            Entry(
                stringResource(PAGE_TITLES[PAGE_SIGN_IN]),
                stringResource(Res.string.wizard_sign_in_entry)
            )
            Entry(
                stringResource(PAGE_TITLES[PAGE_PROFILE]),
                stringResource(Res.string.wizard_profile_entry)
            )
            Entry(stringResource(PAGE_TITLES[PAGE_TERMS]), "")
        }
    }
}

/**
 * A runtime permission. Grant shows the system's prompt; a denial that came without one (denied
 * for good before) calls [onDeniedForGood], to open the settings page that can still allow it.
 */
@Composable
private fun PermissionItem(
    title: String,
    subtitle: String,
    permission: String,
    granted: Boolean,
    onDeniedForGood: () -> Unit
) {
    var granted by rememberSaveable(granted) { mutableStateOf(granted) }
    var askedAt by remember { mutableLongStateOf(0L) }
    val requestLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            granted = it
            if (!it && SystemClock.elapsedRealtime() - askedAt < NO_PROMPT_MILLIS)
                onDeniedForGood()
        }

    PermissionRow(title, subtitle, granted) {
        askedAt = SystemClock.elapsedRealtime()
        requestLauncher.launch(permission)
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    ListItem(
        content = { ListEntryTitle(title) },
        supportingContent = { ListEntrySubtitle(subtitle) },
        trailingContent = {
            val borderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            // Disable ripple effect, button is always guaranteed to do something, or visibly disabled
            CompositionLocalProvider(LocalRippleConfiguration provides null) {
                TextButton(
                    onClick = onGrant,
                    enabled = !granted,
                    modifier = Modifier
                        .fillMaxWidth(.28f)
                        .drawBehind {
                            // Draw a vertical divider with 2 fading ends
                            val width = 1.dp.toPx()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        borderColor,
                                        Color.Transparent
                                    )
                                ),
                                size = Size(width, size.height)
                            )
                        }
                ) {
                    Text(
                        if (granted) stringResource(Res.string.status_granted) else stringResource(
                            Res.string.action_grant
                        )
                    )
                }
            }
        }
    )
}

// POST_NOTIFICATIONS is only read when needsNotification (API 33+) is true, the page of unknown
// apps only on API 26+
@SuppressLint("InlinedApi", "NewApi")
@Composable
private fun Permissions() {
    val context = LocalContext.current

    var audioGranted by remember { mutableStateOf(context.hasAudioPermission()) }
    var notificationGranted by remember {
        mutableStateOf(context.hasNotificationPermission())
    }
    var microphoneGranted by remember { mutableStateOf(context.hasMicrophonePermission()) }
    var installGranted by remember { mutableStateOf(context.mayInstallUpdates()) }

    StepColumn {
        Text(
            stringResource(
                Res.string.wizard_permissions_intro,
                stringResource(Res.string.app_name)
            )
        )

        PermissionItem(
            title = stringResource(Res.string.wizard_music),
            subtitle = stringResource(Res.string.wizard_music_description),
            permission = AUDIO_PERMISSION,
            granted = audioGranted,
            onDeniedForGood = {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    .also(context::startActivity)
            }
        )
        PermissionItem(
            title = stringResource(Res.string.wizard_notifications),
            subtitle = stringResource(Res.string.wizard_notifications_description),
            permission = Manifest.permission.POST_NOTIFICATIONS,
            granted = notificationGranted,
            onDeniedForGood = {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .also(context::startActivity)
            }
        )
        // Only song recognition listens, which builds without non-free services leave out
        if (BuildConfig.NON_FREE_NET)
            PermissionItem(
                title = stringResource(Res.string.wizard_microphone),
                subtitle = stringResource(Res.string.wizard_microphone_description),
                permission = Manifest.permission.RECORD_AUDIO,
                granted = microphoneGranted,
                onDeniedForGood = {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        .also(context::startActivity)
                }
            )
        // Not a runtime permission, only the system's page grants it
        if (ASKS_TO_INSTALL)
            PermissionRow(
                title = stringResource(Res.string.wizard_install_updates),
                subtitle = stringResource(Res.string.wizard_install_updates_description),
                granted = installGranted,
                onGrant = {
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                        .setData(Uri.fromParts("package", context.packageName, null))
                        .also(context::startActivity)
                }
            )
    }

    // The user may flip the switch in system settings and come back
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event != Lifecycle.Event.ON_RESUME) return@LifecycleEventObserver

            notificationGranted = context.hasNotificationPermission()
            audioGranted = context.hasAudioPermission()
            microphoneGranted = context.hasMicrophonePermission()
            installGranted = context.mayInstallUpdates()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

/**
 * One tile per source to sign in to, the account is kept at once but only used after setup.
 *
 * @param youTubeSignedIn whether a YouTube Music session is kept
 * @param youTubeChannelChoice whether its account has several channels, a tap changes the one used
 * @param openSubsonicStatus how the sign in kept for OpenSubsonic went when its server was asked,
 * `null` while none is kept
 * @param jellyfinSignedIn whether a Jellyfin sign in is kept
 */
@Composable
private fun SignIn(
    youTubeSignedIn: Boolean,
    youTubeChannelChoice: Boolean,
    openSubsonicStatus: String?,
    jellyfinSignedIn: Boolean,
    onYouTube: () -> Unit,
    onOpenSubsonic: () -> Unit,
    onJellyfin: () -> Unit,
) {
    @Composable
    fun Tile(origin: Origin, name: String, status: String?, onClick: () -> Unit) =
        TileButton(
            icon = origin.icon,
            title = name,
            subtitle = status ?: stringResource(Res.string.wizard_sign_in_tile_description),
            onClick = onClick,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
            modifier = Modifier.fillMaxWidth(),
        )

    StepColumn {
        Text(stringResource(Res.string.wizard_sign_in_intro))
        Tile(
            Origin.YOUTUBE,
            stringResource(Res.string.source_ytm),
            when {
                !youTubeSignedIn -> null
                youTubeChannelChoice ->
                    stringResource(R.string.setting_description_tap_to_change_channel)

                else -> stringResource(Res.string.status_signed_in)
            },
            onYouTube,
        )
        Tile(
            Origin.OPEN_SUBSONIC,
            stringResource(Res.string.source_opensubsonic),
            openSubsonicStatus,
            onOpenSubsonic
        )
        Tile(
            Origin.JELLYFIN,
            stringResource(Res.string.source_jellyfin),
            if (jellyfinSignedIn) stringResource(Res.string.status_signed_in) else null,
            onJellyfin
        )
    }
}

/**
 * The sign in page of the Jellyfin settings. The server is asked here, with the address as it is
 * typed (the preferences are written after setup); the token it gives is kept at once and the
 * address goes to [onSaved]. The certificate can't be allowed in the wizard, the settings do it.
 */
@Composable
private fun JellyfinSignInStep(
    url: String,
    onSaved: (String) -> Unit,
    onSignedOut: () -> Unit,
    onBack: () -> Unit,
) {
    val username by Secrets.JELLYFIN_USERNAME.collectAsStateWithLifecycle()
    val base = koinInject<OkHttpClient>()
    val json = koinInject<Json>()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var signingIn by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<ServerCheck?>(null) }

    JellyfinSignInContent(
        url = url,
        username = username,
        signingIn = signingIn,
        failure = when (val check = failure) {
            null -> null
            is ServerCheck.UntrustedCertificate -> stringResource(
                Res.string.wizard_sign_in_status_certificate_untrusted,
                stringResource(Res.string.source_jellyfin)
            )

            else -> check.signInMessage()
        },
        onSignIn = { address, user, password ->
            signingIn = true
            failure = null
            scope.launch {
                val version = context.packageManager
                    .getPackageInfo(context.packageName, 0).versionName.orEmpty()
                val provider = stagedJellyfinProvider(base, json, address, Build.MODEL, version)
                try {
                    val session = provider.signIn(user, password)
                    if (session != null) {
                        Secrets.JELLYFIN_USERNAME.update(user)
                        Secrets.JELLYFIN_USER_ID.update(session.userId)
                        Secrets.JELLYFIN_TOKEN.update(session.token)
                        onSaved(address)
                    }
                } catch (e: JellyfinException) {
                    failure = provider.checkOf(e)
                } finally {
                    signingIn = false
                }
            }
        },
        onSignOut = {
            Secrets.JELLYFIN_USERNAME.clear()
            Secrets.JELLYFIN_USER_ID.clear()
            Secrets.JELLYFIN_TOKEN.clear()
            onSignedOut()
        },
        onBack = onBack,
    )
}

/**
 * What the server said to the sign in kept in the wizard, for its tile: signed in only once the
 * server took it, else why not. The certificate can't be allowed in the wizard, the settings do it.
 */
@Composable
private fun CheckState.wizardSummary(): String {
    val server = stringResource(Res.string.source_opensubsonic)
    return when (this) {
        CheckState.Idle, CheckState.Checking ->
            stringResource(Res.string.status_checking_server, server)

        is CheckState.Done -> when (val result = result) {
            is ServerCheck.Success, ServerCheck.Disabled ->
                stringResource(Res.string.status_signed_in)

            ServerCheck.NotConfigured -> stringResource(Res.string.wizard_sign_in_tile_description)
            is ServerCheck.Rejected -> when (result.code) {
                40 -> stringResource(Res.string.setting_description_sign_in_status_wrong_credentials)
                44 -> stringResource(Res.string.setting_description_sign_in_status_invalid_api_key)
                else -> stringResource(
                    R.string.setting_description_sign_in_status_refused,
                    server,
                    result.code
                )
            }

            is ServerCheck.Unreachable -> stringResource(Res.string.status_unreachable, server)
            is ServerCheck.UntrustedCertificate, is ServerCheck.CertificateChanged ->
                stringResource(Res.string.wizard_sign_in_status_certificate_untrusted, server)

            ServerCheck.NotSubsonic -> stringResource(
                R.string.setting_description_configure_opensubsonic_status_not_opensubsonic,
                server
            )
        }
    }
}

/**
 * The YouTube provider of the wizard. The account is off until setup is done, so it asks with the
 * session just kept as a secret.
 */
@Composable
private fun rememberWizardYouTubeProvider(): YouTubeProvider {
    val base = koinInject<OkHttpClient>()
    val factory = koinInject<HttpClientFactory>()
    val json = koinInject<Json>()
    return remember {
        YouTubeProvider(base, factory, json, null) { Secrets.YOUTUBE_COOKIES.current() }
    }
}

/** The channels of the signed in account, empty when they can't be read. */
private suspend fun YouTubeProvider.channelsOrNone(): List<YouTubeChannel> =
    try {
        channels().orEmpty()
    } catch (_: YouTubeException) {
        emptyList()
    }

/**
 * Google's sign in page, then the channel of the account to act as when there are several. The
 * session is kept as a secret and nothing else, the account is turned on after setup.
 *
 * @param onChannels the channels found after signing in
 */
@Composable
private fun YouTubeSignInStep(
    provider: YouTubeProvider,
    onChannels: (List<YouTubeChannel>) -> Unit,
    onSignedIn: () -> Unit,
    onBack: () -> Unit,
) = YouTubeSignInContent(
    onBack = onBack,
    onSignedIn = onSignedIn,
    signIn = ::keepYouTubeSession,
    channelsAfterSignIn = { provider.channelsOrNone().also(onChannels) },
    finishSignIn = { channel -> Secrets.YOUTUBE_PAGE_ID.update(channel?.pageId.orEmpty()) },
)

/** Changes the channel of the account signed in to, [channels] has several. */
@Composable
private fun YouTubeChannelStep(channels: List<YouTubeChannel>, onClose: () -> Unit) {
    val pageId by Secrets.YOUTUBE_PAGE_ID.collectAsStateWithLifecycle()

    YouTubeChannelPicker(
        channels = channels,
        pageId = pageId,
        onPick = {
            Secrets.YOUTUBE_PAGE_ID.update(it.pageId.orEmpty())
            onClose()
        },
        onDismiss = onClose,
    )
}

/**
 * The sign in page of the OpenSubsonic settings. The credentials are kept at once, the address
 * and the way to sign in go to [onSaved] to be written to the preferences after setup.
 */
@Composable
private fun OpenSubsonicSignInStep(
    url: String,
    auth: OpenSubsonicAuth,
    onSaved: (String, OpenSubsonicAuth) -> Unit,
    onSignedOut: () -> Unit,
    onBack: () -> Unit,
) {
    val username by Secrets.OPEN_SUBSONIC_USERNAME.collectAsStateWithLifecycle()
    val password by Secrets.OPEN_SUBSONIC_PASSWORD.collectAsStateWithLifecycle()
    val apiKey by Secrets.OPEN_SUBSONIC_API_KEY.collectAsStateWithLifecycle()

    OpenSubsonicSignInContent(
        server = stringResource(Res.string.source_opensubsonic),
        url = url,
        auth = auth,
        username = username,
        password = password,
        apiKey = apiKey,
        onSave = { address, method, user, secret, key ->
            when (method) {
                OpenSubsonicAuth.PASSWORD -> {
                    Secrets.OPEN_SUBSONIC_USERNAME.update(user)
                    Secrets.OPEN_SUBSONIC_PASSWORD.update(secret)
                }

                OpenSubsonicAuth.API_KEY -> Secrets.OPEN_SUBSONIC_API_KEY.update(key)
            }
            onSaved(address, method)
        },
        onSignOut = {
            Secrets.OPEN_SUBSONIC_USERNAME.clear()
            Secrets.OPEN_SUBSONIC_PASSWORD.clear()
            Secrets.OPEN_SUBSONIC_API_KEY.clear()
            onSignedOut()
        },
        onBack = onBack,
    )
}

/**
 * The quality sliders of the sources, the same preferences as their settings pages. YouTube Music
 * always shows, Original is its top step only while [youTubeSignedIn]. OpenSubsonic shows only
 * while [openSubsonicSignedIn].
 */
@Composable
private fun QualityChoices(
    youTubeSignedIn: Boolean,
    youTubeWifi: StreamQuality,
    youTubeMobile: StreamQuality,
    onYouTubeWifi: (StreamQuality) -> Unit,
    onYouTubeMobile: (StreamQuality) -> Unit,
    openSubsonicSignedIn: Boolean,
    openSubsonicWifi: StreamQuality,
    openSubsonicMobile: StreamQuality,
    onOpenSubsonicWifi: (StreamQuality) -> Unit,
    onOpenSubsonicMobile: (StreamQuality) -> Unit,
) {
    Text(stringResource(Res.string.wizard_quality_intro))

    Text(stringResource(Res.string.source_ytm), style = MaterialTheme.typography.titleMedium)
    StreamQualitySettings(
        wifi = youTubeWifi,
        mobile = youTubeMobile,
        label = labelsOf(StreamQuality.entries) { it.youTubeLabelRes },
        onWifiChange = onYouTubeWifi,
        onMobileChange = onYouTubeMobile,
        options = if (youTubeSignedIn)
            StreamQuality.entries
        else
            StreamQuality.entries - StreamQuality.ORIGINAL,
    )

    if (openSubsonicSignedIn) {
        Text(
            stringResource(Res.string.source_opensubsonic),
            style = MaterialTheme.typography.titleMedium
        )
        StreamQualitySettings(
            wifi = openSubsonicWifi,
            mobile = openSubsonicMobile,
            label = labelsOf(StreamQuality.entries) { it.openSubsonicLabelRes },
            onWifiChange = onOpenSubsonicWifi,
            onMobileChange = onOpenSubsonicMobile,
        )
    }
}

/**
 * @param imported whether a backup is kept to be restored
 * @param importing whether the chosen backup is being read
 * @param message why the last chosen backup can't be restored
 * @param onImport called with the backup the user chose
 */
@Composable
private fun Import(
    imported: Boolean,
    importing: Boolean,
    message: String?,
    onImport: (Uri) -> Unit,
) {
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let(onImport)
        }

    StepColumn {
        Text(stringResource(Res.string.wizard_import_intro, stringResource(Res.string.app_name)))

        val ready = imported && !importing
        // The theme has no green, so it is picked by how dark the theme is
        val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        TileButton(
            icon = if (ready) R.drawable.check else R.drawable.database,
            title = when {
                importing -> stringResource(Res.string.wizard_reading_the_backup)
                ready -> stringResource(Res.string.wizard_backup_ready)
                else -> stringResource(Res.string.wizard_restore_a_backup)
            },
            subtitle = if (ready)
                stringResource(Res.string.wizard_backup_ready_description)
            else
                stringResource(Res.string.wizard_restore_a_backup_description),
            onClick = { picker.launch(arrayOf("application/zip", "application/octet-stream")) },
            busy = importing,
            colors = if (ready) {
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (dark) Color(0xFF1E4D24) else Color(0xFFC6EFC0),
                    contentColor = if (dark) Color(0xFFB8F0B0) else Color(0xFF0A3A12),
                )
            } else {
                ButtonDefaults.filledTonalButtonColors()
            },
            modifier = Modifier.fillMaxWidth(),
        )

        message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Settings(
    name: String,
    onNameChange: (String) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    contrastLevel: ContrastLevel,
    onContrastLevelChange: (ContrastLevel) -> Unit,
    quality: @Composable () -> Unit,
    migrated: Boolean = false,
) {
    StepColumn {
        Text(
            if (migrated) {
                stringResource(Res.string.wizard_profile_intro_migrated)
            } else {
                stringResource(
                    R.string.wizard_profile_intro,
                    stringResource(Res.string.quoted, DEFAULT_PROFILE_NAME)
                )
            }
        )

        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.name)) },
            // The migrated profile has a name of its own, which the wizard can't know yet
            placeholder = { if (!migrated) Text(DEFAULT_PROFILE_NAME) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        val themeLabels = themeModeLabels()
        Text(
            stringResource(Res.string.setting_title_theme),
            style = MaterialTheme.typography.titleMedium
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // THUMBNAIL needs a playing song, it isn't a choice to make up front
            ThemeMode.entries.filter { it != ThemeMode.THUMBNAIL }.forEach {
                FilterChip(
                    selected = it == themeMode,
                    onClick = { onThemeModeChange(it) },
                    label = { Text(themeLabels(it)) },
                )
            }
        }

        Text(
            stringResource(Res.string.setting_title_contrast),
            style = MaterialTheme.typography.titleMedium
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ContrastLevel.entries.forEach {
                FilterChip(
                    selected = it == contrastLevel,
                    onClick = { onContrastLevelChange(it) },
                    label = { Text(stringResource(it.labelRes)) },
                )
            }
        }

        quality()
    }
}

@Composable
private fun TermOfService() {
    val resources = LocalResources.current
    val terms by produceState("") {
        value = withContext(Dispatchers.IO) {
            resources.openRawResource(R.raw.terms_of_service).bufferedReader().use { it.readText() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.weight(1f),
        ) {
            val scrollState = rememberScrollState()
            Text(
                text = terms,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .verticalScrollbar(scrollState)
                    .verticalScroll(scrollState)
                    .padding(12.dp),
            )
        }

        val distributed = stringResource(Res.string.wizard_distributed_under, LICENSE_NAME)
        Text(
            text = buildAnnotatedString {
                // The name of the license is the link, wherever the translation puts it
                val start = distributed.indexOf(LICENSE_NAME)
                if (start < 0) {
                    append(distributed)
                } else {
                    append(distributed.substring(0, start))
                    withLink(LinkAnnotation.Url(LICENSE_URL)) { append(LICENSE_NAME) }
                    append(distributed.substring(start + LICENSE_NAME.length))
                }
            },
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Two chevrons around the title of the current step, with the progress of the wizard below.
 * The title slides in the direction of travel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WizardTopBar(page: Int) {
    Surface(
        modifier = Modifier.padding(WindowInsets.statusBars.asPaddingValues()),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    targetState = page,
                    modifier = Modifier.weight(1f),
                    transitionSpec = {
                        val forward = targetState > initialState
                        (slideInHorizontally { if (forward) it else -it } + fadeIn() togetherWith
                                slideOutHorizontally { if (forward) -it else it } + fadeOut())
                            .using(SizeTransform(clip = true))
                    },
                    label = "wizard title",
                ) {
                    Text(
                        text = stringResource(PAGE_TITLES[it]),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            val progress by animateFloatAsState(
                targetValue = (page + 1f) / PAGE_TITLES.size,
                animationSpec = tween(durationMillis = 600, easing = LinearOutSlowInEasing)
            )
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun WizardBottomBar(
    page: Int,
    locked: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onSkip: () -> Unit,
    onDone: () -> Unit
) {
    Surface(
        modifier = Modifier.padding(WindowInsets.navigationBars.asPaddingValues()),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val canGoBack = page > 0
            val canGoForward = page != PAGE_TERMS

            OutlinedButton(
                onClick = if (canGoBack) onBack else onSkip,
                enabled = !locked,
                modifier = Modifier.weight(1f)
            ) {
                val text =
                    if (canGoBack) stringResource(Res.string.action_go_back) else stringResource(Res.string.action_skip)
                Text(text)
            }
            Button(
                onClick = if (canGoForward) onForward else onDone,
                enabled = !locked,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    when (page) {
                        PAGE_WELCOME -> stringResource(Res.string.wizard_get_started)
                        PAGE_TERMS -> stringResource(Res.string.wizard_start_listening)
                        else -> stringResource(Res.string.action_next)
                    }
                )
            }
        }
    }
}

private fun Context.termsChecksum(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    resources.openRawResource(R.raw.terms_of_service).use { input ->
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

/**
 * Asks the first questions of a new install: access to music, old data, signing in to the sources
 * (a backup's server address is filled in), profile name, stream quality, and the terms and license.
 *
 * Nothing is loaded or started while it is open: no preferences, no database, no music scan.
 * The answers are kept in memory and handed to [KreateActivity], which applies them under its
 * splash screen. Signing in is the one thing kept at once, as secrets: a restore leaves them, but
 * it replaces every preference, so the address and the switches of the sources are handed over
 * like the rest.
 */
@Composable
fun SetupWizardScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var profileName by rememberSaveable { mutableStateOf("") }
    var themeMode by rememberSaveable { mutableStateOf(ThemeMode.AUTOMATIC_DYNAMIC) }
    var contrastLevel by rememberSaveable { mutableStateOf(ContrastLevel.NORMAL) }
    var imported by rememberSaveable { mutableStateOf(false) }
    // The old app's data has no settings, so profile and quality are still asked
    var migrated by rememberSaveable { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var importMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var signingIn by rememberSaveable { mutableStateOf<WizardSource?>(null) }
    var youTubeSignedIn by rememberSaveable { mutableStateOf(false) }
    var youTubeChannelChoice by rememberSaveable { mutableStateOf(false) }
    var changingChannel by remember { mutableStateOf<List<YouTubeChannel>?>(null) }
    val youTubeProvider = rememberWizardYouTubeProvider()
    var openSubsonicSignedIn by rememberSaveable { mutableStateOf(false) }
    var openSubsonicUrl by rememberSaveable { mutableStateOf("") }
    var openSubsonicAuth by rememberSaveable { mutableStateOf(OpenSubsonicAuth.PASSWORD) }
    var openSubsonicCheck by remember { mutableStateOf<CheckState>(CheckState.Idle) }
    var jellyfinSignedIn by rememberSaveable { mutableStateOf(false) }
    var jellyfinUrl by rememberSaveable { mutableStateOf("") }
    val base = koinInject<OkHttpClient>()
    val json = koinInject<Json>()
    // The server is asked once the sign in is kept, its tile says whether it took it
    LaunchedEffect(openSubsonicSignedIn, openSubsonicUrl, openSubsonicAuth) {
        if (!openSubsonicSignedIn) {
            openSubsonicCheck = CheckState.Idle
            return@LaunchedEffect
        }
        openSubsonicCheck = CheckState.Checking
        val provider = stagedOpenSubsonicProvider(base, json, openSubsonicUrl, openSubsonicAuth)
        openSubsonicCheck = CheckState.Done(provider.checkCredentials())
    }
    var youTubeWifi by rememberSaveable { mutableStateOf(StreamQuality.HIGH) }
    var youTubeMobile by rememberSaveable { mutableStateOf(StreamQuality.MEDIUM) }
    var openSubsonicWifi by rememberSaveable { mutableStateOf(StreamQuality.ORIGINAL) }
    var openSubsonicMobile by rememberSaveable { mutableStateOf(StreamQuality.HIGH) }

    // Shown live, so the choices on the profile page can be judged right away
    KreateTheme(themeMode, contrastLevel, Color.Unspecified) {
        val state = rememberPagerState { PAGE_TITLES.size }
        val page = state.currentPage

        // A restored backup of this app brings its profile and settings, so that page is skipped
        val skipsSettings = imported && !migrated
        val next = if (page == PAGE_SIGN_IN && skipsSettings) PAGE_TERMS else page + 1
        val previous = if (page == PAGE_TERMS && skipsSettings) PAGE_SIGN_IN else page - 1

        fun goTo(target: Int) {
            scope.launch { state.animateScrollToPage(target) }
        }

        // Pages stay put while a backup is read, "next" depends on whether it can be restored
        BackHandler(enabled = signingIn == null && (page > PAGE_WELCOME || importing)) {
            if (!importing) goTo(previous)
        }
        BackHandler(enabled = signingIn != null) { signingIn = null }

        when (signingIn) {
            WizardSource.YOUTUBE_MUSIC -> {
                YouTubeSignInStep(
                    provider = youTubeProvider,
                    onChannels = { youTubeChannelChoice = it.size > 1 },
                    onSignedIn = {
                        youTubeSignedIn = true
                        signingIn = null
                    },
                    onBack = { signingIn = null },
                )
                return@KreateTheme
            }

            WizardSource.OPEN_SUBSONIC -> {
                OpenSubsonicSignInStep(
                    url = openSubsonicUrl,
                    auth = openSubsonicAuth,
                    onSaved = { address, method ->
                        openSubsonicUrl = address
                        openSubsonicAuth = method
                        openSubsonicSignedIn = true
                        signingIn = null
                    },
                    onSignedOut = {
                        openSubsonicSignedIn = false
                        signingIn = null
                    },
                    onBack = { signingIn = null },
                )
                return@KreateTheme
            }

            WizardSource.JELLYFIN -> {
                JellyfinSignInStep(
                    url = jellyfinUrl,
                    onSaved = { address ->
                        jellyfinUrl = address
                        jellyfinSignedIn = true
                        signingIn = null
                    },
                    onSignedOut = {
                        jellyfinSignedIn = false
                        signingIn = null
                    },
                    onBack = { signingIn = null },
                )
                return@KreateTheme
            }

            null -> {}
        }

        changingChannel?.let { YouTubeChannelStep(it) { changingChannel = null } }

        Scaffold(
            modifier = modifier,
            topBar = {
                WizardTopBar(page = page)
            },
            bottomBar = {
                WizardBottomBar(
                    page = page,
                    locked = importing,
                    onBack = { goTo(previous) },
                    onForward = { goTo(next) },
                    onSkip = { goTo(PAGE_TERMS) },
                    onDone = {
                        FileSystem.SYSTEM.write(context.setupCompletedFile()) {}

                        scope.launch {
                            val checksum = withContext(Dispatchers.IO) { context.termsChecksum() }
                            (context.applicationContext as KreateApplication).restart {
                                action = SETUP_WIZARD_DONE_ACTION
                                putExtra(SETUP_WIZARD_TOS_CHECKSUM, checksum)
                                // The restore replaces preferences, so the sources are turned on after it
                                if (youTubeSignedIn) putExtra(SETUP_WIZARD_YOUTUBE_SIGNED_IN, true)
                                if (openSubsonicSignedIn) {
                                    putExtra(SETUP_WIZARD_OPEN_SUBSONIC_URL, openSubsonicUrl)
                                    putExtra(SETUP_WIZARD_OPEN_SUBSONIC_AUTH, openSubsonicAuth.name)
                                }
                                if (jellyfinSignedIn)
                                    putExtra(SETUP_WIZARD_JELLYFIN_URL, jellyfinUrl)
                                if (context.mayInstallUpdates())
                                    putExtra(SETUP_WIZARD_AUTO_UPDATE, true)
                                // A restored backup brings its own profile and settings
                                if (skipsSettings) return@restart
                                putExtra(SETUP_WIZARD_PROFILE_NAME, profileName)
                                putExtra(SETUP_WIZARD_THEME_MODE, themeMode.name)
                                putExtra(SETUP_WIZARD_CONTRAST_LEVEL, contrastLevel.name)
                                // Original is only offered to a signed in account
                                fun youTubeQuality(quality: StreamQuality) =
                                    if (!youTubeSignedIn && quality == StreamQuality.ORIGINAL)
                                        StreamQuality.HIGH
                                    else
                                        quality
                                putExtra(
                                    SETUP_WIZARD_YOUTUBE_QUALITY_WIFI,
                                    youTubeQuality(youTubeWifi).name
                                )
                                putExtra(
                                    SETUP_WIZARD_YOUTUBE_QUALITY_MOBILE,
                                    youTubeQuality(youTubeMobile).name
                                )
                                if (openSubsonicSignedIn) {
                                    putExtra(
                                        SETUP_WIZARD_OPEN_SUBSONIC_QUALITY_WIFI,
                                        openSubsonicWifi.name
                                    )
                                    putExtra(
                                        SETUP_WIZARD_OPEN_SUBSONIC_QUALITY_MOBILE,
                                        openSubsonicMobile.name
                                    )
                                }
                            }
                        }
                    }
                )
            }
        ) { paddingValues ->
            HorizontalPager(
                state = state,
                // Where "next" leads depends on the answers, so only the buttons move the pages
                userScrollEnabled = false,
                modifier = Modifier.padding(paddingValues),
            ) { page ->
                when (page) {
                    PAGE_WELCOME -> Welcome()
                    PAGE_PERMISSIONS -> Permissions()
                    PAGE_SIGN_IN -> SignIn(
                        youTubeSignedIn = youTubeSignedIn,
                        youTubeChannelChoice = youTubeChannelChoice,
                        openSubsonicStatus = if (openSubsonicSignedIn)
                            openSubsonicCheck.wizardSummary()
                        else
                            null,
                        jellyfinSignedIn = jellyfinSignedIn,
                        onJellyfin = { signingIn = WizardSource.JELLYFIN },
                        onYouTube = {
                            if (youTubeSignedIn && youTubeChannelChoice) {
                                scope.launch {
                                    val channels = youTubeProvider.channelsOrNone()
                                    youTubeChannelChoice = channels.size > 1
                                    // A lookup that failed leaves the sign in to try again
                                    if (channels.size > 1)
                                        changingChannel = channels
                                    else
                                        signingIn = WizardSource.YOUTUBE_MUSIC
                                }
                            } else {
                                signingIn = WizardSource.YOUTUBE_MUSIC
                            }
                        },
                        onOpenSubsonic = { signingIn = WizardSource.OPEN_SUBSONIC },
                    )

                    PAGE_IMPORT -> Import(
                        imported = imported,
                        importing = importing,
                        message = importMessage,
                        onImport = { uri ->
                            importing = true
                            scope.launch {
                                val result = context.importBackup(uri)
                                importMessage = result.message
                                // A failed one leaves the backup chosen before in place
                                if (result.message == null) {
                                    imported = true
                                    migrated = result.legacy
                                    // What was typed stays, an account was signed in to it
                                    if (!openSubsonicSignedIn) {
                                        openSubsonicUrl = result.server?.url.orEmpty()
                                        openSubsonicAuth =
                                            result.server?.auth ?: OpenSubsonicAuth.PASSWORD
                                    }
                                }
                                importing = false
                            }
                        },
                    )
                    PAGE_PROFILE -> Settings(
                        name = profileName,
                        onNameChange = { profileName = it },
                        themeMode = themeMode,
                        onThemeModeChange = { themeMode = it },
                        contrastLevel = contrastLevel,
                        onContrastLevelChange = { contrastLevel = it },
                        migrated = migrated,
                        quality = {
                            QualityChoices(
                                youTubeSignedIn = youTubeSignedIn,
                                youTubeWifi = youTubeWifi,
                                youTubeMobile = youTubeMobile,
                                onYouTubeWifi = { youTubeWifi = it },
                                onYouTubeMobile = { youTubeMobile = it },
                                openSubsonicSignedIn = openSubsonicSignedIn,
                                openSubsonicWifi = openSubsonicWifi,
                                openSubsonicMobile = openSubsonicMobile,
                                onOpenSubsonicWifi = { openSubsonicWifi = it },
                                onOpenSubsonicMobile = { openSubsonicMobile = it },
                            )
                        },
                    )

                    PAGE_TERMS -> TermOfService()
                }
            }
        }
    }
}

fun Context.setupCompletedFile(): Path = filesDir.toOkioPath() / "setup_completed"

//<editor-fold defaultstate="collapsed" desc="Previews">
/** A page of the wizard between the bars it has on a device, [page] being its position. */
@Composable
private fun WizardPreview(page: Int, content: @Composable () -> Unit) = PreviewTheme {
    Scaffold(
        topBar = { WizardTopBar(page = page) },
        bottomBar = {
            WizardBottomBar(
                page = page,
                locked = false,
                onBack = {},
                onForward = {},
                onSkip = {},
                onDone = {},
            )
        },
    ) { padding -> Box(Modifier.padding(padding)) { content() } }
}

@ScreenPreviews
@Composable
private fun WizardWelcomePreview() = WizardPreview(PAGE_WELCOME) { Welcome() }

@ScreenPreviews
@Composable
private fun WizardPermissionsPreview() = WizardPreview(PAGE_PERMISSIONS) { Permissions() }

@ScreenPreviews
@Composable
private fun WizardSignInPreview() = WizardPreview(PAGE_SIGN_IN) {
    SignIn(
        youTubeSignedIn = true,
        youTubeChannelChoice = true,
        openSubsonicStatus = null,
        jellyfinSignedIn = false,
        onYouTube = {},
        onOpenSubsonic = {},
        onJellyfin = {},
    )
}

@ScreenPreviews
@Composable
private fun WizardImportPreview() = WizardPreview(PAGE_IMPORT) {
    Import(imported = false, importing = false, message = null, onImport = {})
}

/** Both sources signed in, as after a migration: the name is the imported profile's to change. */
@ScreenPreviews
@Composable
private fun WizardProfilePreview() = WizardPreview(PAGE_PROFILE) {
    Settings(
        name = "",
        onNameChange = {},
        themeMode = ThemeMode.AUTOMATIC_DYNAMIC,
        onThemeModeChange = {},
        contrastLevel = ContrastLevel.NORMAL,
        onContrastLevelChange = {},
        migrated = true,
        quality = {
            QualityChoices(
                youTubeSignedIn = true,
                youTubeWifi = StreamQuality.ORIGINAL,
                youTubeMobile = StreamQuality.MEDIUM,
                onYouTubeWifi = {},
                onYouTubeMobile = {},
                openSubsonicSignedIn = true,
                openSubsonicWifi = StreamQuality.ORIGINAL,
                openSubsonicMobile = StreamQuality.HIGH,
                onOpenSubsonicWifi = {},
                onOpenSubsonicMobile = {},
            )
        },
    )
}

@ScreenPreviews
@Composable
private fun WizardTermsPreview() = WizardPreview(PAGE_TERMS) { TermOfService() }
//</editor-fold>
