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

package me.knighthat.kreate3.ui.screen.player

import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_close
import me.knighthat.kreate3.composeapp.resources.action_reset
import me.knighthat.kreate3.composeapp.resources.dialog_title_player_background
import me.knighthat.kreate3.composeapp.resources.dialog_title_player_sound
import me.knighthat.kreate3.composeapp.resources.setting_title_blur_backdrop
import me.knighthat.kreate3.composeapp.resources.setting_title_blur_strength
import me.knighthat.kreate3.composeapp.resources.setting_title_device_volume
import me.knighthat.kreate3.composeapp.resources.setting_title_playback_pitch
import me.knighthat.kreate3.composeapp.resources.setting_title_playback_speed
import me.knighthat.kreate3.composeapp.resources.setting_title_player_volume
import me.knighthat.kreate3.playback.MAX_SPEED_PITCH
import me.knighthat.kreate3.playback.MIN_SPEED_PITCH
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.Blur
import me.knighthat.kreate3.ui.component.PercentSlider
import me.knighthat.kreate3.ui.component.SliderIcon
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** What [Preferences.PLAYER_BLUR_STRENGTH] goes up to, in percent. */
private const val MAX_BLUR_STRENGTH = 200

/** What [Preferences.PLAYER_BLUR_BACKDROP] goes up to, in percent. */
private const val MAX_BLUR_BACKDROP = 80

/** The slowest and the fastest the speed and pitch sliders go, in percent. */
private val SPEED_PITCH_PERCENTS =
    (MIN_SPEED_PITCH * 100).roundToInt()..(MAX_SPEED_PITCH * 100).roundToInt()

/**
 * This blur at [strength] percent of its own: the more, the fewer pixels the cover is loaded at and
 * the wider the real blur over it. Nothing at `0` but the smallest of blurs.
 */
internal fun Blur.scaled(strength: Int): Blur {
    val percent = strength.coerceIn(0, MAX_BLUR_STRENGTH)
    return Blur(
        sampleSize = (sampleSize * 100f / percent.coerceAtLeast(5)).roundToInt(),
        radius = radius * (percent / 100f),
    )
}

/**
 * Opens something when the user holds this, with the buzz of a long press. A tap does nothing,
 * nor does it show a ripple.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.onHold(onHold: () -> Unit): Modifier {
    val haptics = LocalHapticFeedback.current
    return combinedClickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = {},
        onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onHold()
        },
    )
}

/**
 * Sets how the player sounds: its own volume, the device's volume, and the speed and pitch songs
 * play at, see [me.knighthat.kreate3.playback.PlayerSound]. Each change applies at once; reset
 * puts the player's own back to normal and leaves the device's volume.
 */
@Composable
internal fun PlayerSoundDialog(controller: PlaybackController, onDismiss: () -> Unit) {
    val sound by controller.sound.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painterResource(R.drawable.tune), contentDescription = null) },
        title = { Text(stringResource(Res.string.dialog_title_player_sound)) },
        text = {
            NoDim()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SliderRow(stringResource(Res.string.setting_title_player_volume)) {
                    PercentSlider(
                        value = (sound.volume * 100).roundToInt(),
                        onValueChange = { controller.setVolume(it / 100f) },
                        range = 0..100,
                        leadingIcon = { SliderIcon(R.drawable.volume_down) },
                        trailingIcon = { SliderIcon(R.drawable.volume_up) },
                    )
                }
                SliderRow(stringResource(Res.string.setting_title_device_volume)) {
                    DeviceVolumeSlider()
                }
                SliderRow(stringResource(Res.string.setting_title_playback_speed)) {
                    PercentSlider(
                        value = (sound.speed * 100).roundToInt(),
                        onValueChange = { controller.setSpeed(it / 100f) },
                        range = SPEED_PITCH_PERCENTS,
                        leadingIcon = { SliderIcon(R.drawable.speed, R.drawable.remove) },
                        trailingIcon = { SliderIcon(R.drawable.speed, R.drawable.add) },
                    )
                }
                SliderRow(stringResource(Res.string.setting_title_playback_pitch)) {
                    PercentSlider(
                        value = (sound.pitch * 100).roundToInt(),
                        onValueChange = { controller.setPitch(it / 100f) },
                        range = SPEED_PITCH_PERCENTS,
                        leadingIcon = { SliderIcon(R.drawable.music_note, R.drawable.remove) },
                        trailingIcon = { SliderIcon(R.drawable.music_note, R.drawable.add) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_close)) }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    controller.setVolume(1f)
                    controller.setSpeed(1f)
                    controller.setPitch(1f)
                },
            ) { Text(stringResource(Res.string.action_reset)) }
        },
    )
}

/**
 * The volume of the device's music, from none to the loudest, in percent. It follows the volume
 * buttons while it shows.
 */
@Composable
private fun DeviceVolumeSlider() {
    val context = LocalContext.current
    val audio = remember(context) { context.getSystemService(AudioManager::class.java) }
    val max =
        remember(audio) { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }

    DisposableEffect(context, audio) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            }
        }
        context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }

    PercentSlider(
        value = (volume * 100f / max).roundToInt(),
        onValueChange = {
            volume = (it * max / 100f).roundToInt()
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0)
        },
        range = 0..100,
        leadingIcon = { SliderIcon(R.drawable.volume_down) },
        trailingIcon = { SliderIcon(R.drawable.volume_up) },
    )
}

/**
 * Sets how the blurred cover behind the full player looks: how blurred it is and how dark.
 */
@Composable
internal fun PlayerBackgroundDialog(onDismiss: () -> Unit) {
    val strength by Preferences.PLAYER_BLUR_STRENGTH.collectAsStateWithLifecycle()
    val backdrop by Preferences.PLAYER_BLUR_BACKDROP.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painterResource(R.drawable.blur_on), contentDescription = null) },
        title = { Text(stringResource(Res.string.dialog_title_player_background)) },
        text = {
            NoDim()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SliderRow(stringResource(Res.string.setting_title_blur_strength)) {
                    PercentSlider(
                        value = strength,
                        onValueChange = { Preferences.PLAYER_BLUR_STRENGTH.update(it) },
                        range = 0..MAX_BLUR_STRENGTH,
                        leadingIcon = { SliderIcon(R.drawable.blur_on, R.drawable.remove) },
                        trailingIcon = { SliderIcon(R.drawable.blur_on, R.drawable.add) },
                    )
                }
                SliderRow(stringResource(Res.string.setting_title_blur_backdrop)) {
                    PercentSlider(
                        value = backdrop,
                        onValueChange = { Preferences.PLAYER_BLUR_BACKDROP.update(it) },
                        range = 0..MAX_BLUR_BACKDROP,
                        leadingIcon = { SliderIcon(R.drawable.contrast, R.drawable.remove) },
                        trailingIcon = { SliderIcon(R.drawable.contrast, R.drawable.add) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_close)) }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    Preferences.PLAYER_BLUR_STRENGTH.update(100)
                    Preferences.PLAYER_BLUR_BACKDROP.update(0)
                },
            ) { Text(stringResource(Res.string.action_reset)) }
        },
    )
}

/** Leaves the screen behind the dialog it is in as it is, not dimmed. */
@Composable
private fun NoDim() {
    (LocalView.current.parent as? DialogWindowProvider)?.window?.setDimAmount(0f)
}

/** A slider with its name above it. */
@Composable
private fun SliderRow(title: String, slider: @Composable () -> Unit) = Column {
    Text(text = title, style = MaterialTheme.typography.labelLarge)
    slider()
}
