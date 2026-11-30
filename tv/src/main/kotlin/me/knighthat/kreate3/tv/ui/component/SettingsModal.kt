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

package me.knighthat.kreate3.tv.ui.component

import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.semantic_settings
import me.knighthat.kreate3.composeapp.resources.setting_description_report_plays_off
import me.knighthat.kreate3.composeapp.resources.setting_description_report_plays_on
import me.knighthat.kreate3.composeapp.resources.setting_title_report_plays
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.composeapp.resources.status_not_signed_in
import me.knighthat.kreate3.composeapp.resources.status_signed_in
import me.knighthat.kreate3.constant.OpenSubsonicAuth
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.provider.youtube.isYouTubeSession
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.tv.ui.navigation.OpenSubsonicSignIn
import me.knighthat.kreate3.tv.ui.navigation.Route
import me.knighthat.kreate3.tv.ui.navigation.YouTubeSignIn
import me.knighthat.kreate3.ui.component.asString
import me.knighthat.kreate3.ui.component.openSubsonicName
import org.jetbrains.compose.resources.stringResource

/**
 * The settings, a panel sliding in from the end over a dimmed screen. It is a window of its own
 * so the cursor stays in it, and Back or a tap outside slides it out. Its entries sign in to YouTube
 * Music and to the OpenSubsonic server, each on a screen of its own; the cursor starts on the first.
 * Under them, Background playback flips where it is.
 *
 * @param onDismiss called once the panel has slid out
 * @param onOpen called with the screen an entry opens, after [onDismiss], so the screen gets the
 * cursor back from this window
 */
@Composable
fun SettingsModal(onDismiss: () -> Unit, onOpen: (Route) -> Unit) {
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    var opening by remember { mutableStateOf<Route?>(null) }
    val close = { visibility.targetState = false }
    val firstEntry = remember { FocusRequester() }

    // Shown for the first time (current false, target true) is not the end of the exit
    LaunchedEffect(visibility.currentState, visibility.targetState) {
        if (!visibility.currentState && !visibility.targetState) {
            onDismiss()
            opening?.let(onOpen)
        }
    }

    val cookies by Secrets.YOUTUBE_COOKIES.collectAsStateWithLifecycle()
    val youTubeEnabled by Preferences.YOUTUBE_ACCOUNT_ENABLED.collectAsStateWithLifecycle()
    val serverEnabled by Preferences.OPEN_SUBSONIC_ENABLED.collectAsStateWithLifecycle()
    val auth by Preferences.OPEN_SUBSONIC_AUTH.collectAsStateWithLifecycle()
    val username by Secrets.OPEN_SUBSONIC_USERNAME.collectAsStateWithLifecycle()
    val password by Secrets.OPEN_SUBSONIC_PASSWORD.collectAsStateWithLifecycle()
    val apiKey by Secrets.OPEN_SUBSONIC_API_KEY.collectAsStateWithLifecycle()
    val backgroundPlayback by Preferences.TV_BACKGROUND_PLAYBACK.collectAsStateWithLifecycle()
    val reportPlays by Preferences.OPEN_SUBSONIC_REPORT_PLAYS.collectAsStateWithLifecycle()

    // Signed in = the source is in use with a session or every credential of the way chosen
    val youTubeSignedIn = youTubeEnabled && isYouTubeSession(cookies)
    val serverSignedIn = serverEnabled && when (auth) {
        OpenSubsonicAuth.PASSWORD -> username.isNotEmpty() && password.isNotEmpty()
        OpenSubsonicAuth.API_KEY -> apiKey.isNotEmpty()
    }

    fun open(route: Route) {
        opening = route
        close()
    }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // The window's own opening animation scales it in both directions and dims it at once,
        // only the panel's slide and the scrim's fade below should show
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setWindowAnimations(-1)
            window?.setDimAmount(0f)
            window?.setLayout(MATCH_PARENT, MATCH_PARENT)
        }

        Box(Modifier.fillMaxSize()) {
            AnimatedVisibility(visibility, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .pointerInput(Unit) { detectTapGestures { close() } }
                )
            }
            AnimatedVisibility(
                visibleState = visibility,
                modifier = Modifier.align(Alignment.CenterEnd),
                enter = slideInHorizontally { it },
                exit = slideOutHorizontally { it }
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(420.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.semantic_settings),
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                        SettingsEntry(
                            title = stringResource(Res.string.source_ytm),
                            summary = signInStatus(youTubeSignedIn),
                            onClick = { open(YouTubeSignIn) },
                            modifier = Modifier.focusRequester(firstEntry)
                        )
                        SettingsEntry(
                            title = openSubsonicName().asString(),
                            summary = signInStatus(serverSignedIn),
                            onClick = { open(OpenSubsonicSignIn) }
                        )
                        // Means nothing while the server isn't used
                        if (serverEnabled) SettingsSwitch(
                            title = stringResource(Res.string.setting_title_report_plays),
                            summary = stringResource(
                                if (reportPlays)
                                    Res.string.setting_description_report_plays_on
                                else
                                    Res.string.setting_description_report_plays_off,
                                openSubsonicName().asString()
                            ),
                            checked = reportPlays,
                            onCheckedChange = Preferences.OPEN_SUBSONIC_REPORT_PLAYS::update
                        )
                        SettingsSwitch(
                            title = androidx.compose.ui.res.stringResource(
                                R.string.setting_title_background_playback
                            ),
                            summary = androidx.compose.ui.res.stringResource(
                                if (backgroundPlayback)
                                    R.string.setting_description_background_playback_on
                                else
                                    R.string.setting_description_background_playback_off
                            ),
                            checked = backgroundPlayback,
                            onCheckedChange = Preferences.TV_BACKGROUND_PLAYBACK::update
                        )
                    }
                    LaunchedEffect(Unit) {
                        withFrameNanos { }
                        runCatching { firstEntry.requestFocus() }
                    }
                }
            }
        }
    }
}

@Composable
private fun signInStatus(signedIn: Boolean): String =
    stringResource(if (signedIn) Res.string.status_signed_in else Res.string.status_not_signed_in)

/**
 * A setting that is on or off: like [SettingsEntry], with a switch at its end drawn in the
 * surface's own colors; the whole row takes the cursor and flips it.
 */
@Composable
private fun SettingsSwitch(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val outline by animateColorAsState(if (isFocused) colors.onSurface else Color.Transparent)
    val text by animateColorAsState(
        if (isFocused) colors.onSurface else colors.onSurface.copy(alpha = UNSELECTED_ALPHA)
    )
    val shape = RoundedCornerShape(12.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(2.dp, outline, shape)
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = text, style = MaterialTheme.typography.titleMedium)
            Text(summary, color = text, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(
            checked = checked,
            // The row flips it
            onCheckedChange = null,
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
 * A row of the settings: its [title] over its [summary], without a fill. It gets an outline and
 * its text brightens while it has the cursor.
 */
@Composable
private fun SettingsEntry(
    title: String,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val outline by animateColorAsState(if (isFocused) colors.onSurface else Color.Transparent)
    val text by animateColorAsState(
        if (isFocused) colors.onSurface else colors.onSurface.copy(alpha = UNSELECTED_ALPHA)
    )
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(2.dp, outline, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(title, color = text, style = MaterialTheme.typography.titleMedium)
        Text(summary, color = text, style = MaterialTheme.typography.bodyMedium)
    }
}
