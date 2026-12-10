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

package me.knighthat.kreate3.playback

import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import me.knighthat.kreate3.constant.DefaultRepeat
import me.knighthat.kreate3.preferences.Preferences
import kotlin.math.roundToInt

/**
 * Gives a new [player] the default repeat, shuffle, volume, speed and pitch. It saves what is changed on the player as the new defaults while
 * [Preferences.PLAYBACK_REMEMBER_MODES] is on, whichever control changed it.
 *
 * @param scope the session's, on the main thread like the player
 */
internal class PlayerModes(
    private val player: KreatePlayer,
    private val lifecycle: PlaybackLifecycle,
    scope: CoroutineScope,
) {

    /** Set while the defaults are put on the player, they are not a change to remember. */
    private var applying = false

    init {
        player.onRepeatChosen = ::remember
        player.onShuffleChosen = ::remember
        player.addListener(object : Player.Listener {
            override fun onVolumeChanged(volume: Float) = rememberSound()

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) =
                rememberSound()
        })
        // A service just started may not have read the settings yet
        if (Preferences.isLoaded)
            applyDefaults()
        else
            scope.launch {
                Preferences.awaitLoaded()
                applyDefaults()
            }
    }

    private fun applyDefaults() {
        val repeat = Preferences.PLAYBACK_DEFAULT_REPEAT.value
        val shuffle = Preferences.PLAYBACK_DEFAULT_SHUFFLE.value
        applySound()
        // Not over what was chosen while the settings were read
        if (!player.modesChosen) player.applyModes(repeat.toPlayerMode(), shuffle)
        lifecycle.modesTaken { it.copy(repeat = repeat, shuffle = shuffle) }
    }

    private fun applySound() {
        applying = true
        try {
            player.volume = Preferences.PLAYBACK_DEFAULT_VOLUME.value / 100f
            player.playbackParameters = PlaybackParameters(
                Preferences.PLAYBACK_DEFAULT_SPEED.value / 100f,
                Preferences.PLAYBACK_DEFAULT_PITCH.value / 100f,
            )
        } finally {
            applying = false
        }
    }

    private fun rememberSound() {
        if (applying || !Preferences.PLAYBACK_REMEMBER_MODES.value) return

        Preferences.PLAYBACK_DEFAULT_VOLUME.update((player.volume * 100).roundToInt())
        Preferences.PLAYBACK_DEFAULT_SPEED.update((player.playbackParameters.speed * 100).roundToInt())
        Preferences.PLAYBACK_DEFAULT_PITCH.update((player.playbackParameters.pitch * 100).roundToInt())
    }

    private fun remember(@Player.RepeatMode repeatMode: Int) {
        if (!Preferences.PLAYBACK_REMEMBER_MODES.value) return

        val repeat = when (repeatMode) {
            Player.REPEAT_MODE_ALL -> DefaultRepeat.ALL
            Player.REPEAT_MODE_ONE -> DefaultRepeat.ONE
            else -> DefaultRepeat.OFF
        }
        DefaultModes.setRepeat(repeat)
        // This player has them already, no restart is needed for them
        lifecycle.modesTaken { it.copy(repeat = repeat) }
    }

    private fun remember(shuffle: Boolean) {
        if (!Preferences.PLAYBACK_REMEMBER_MODES.value) return

        DefaultModes.setShuffle(shuffle)
        lifecycle.modesTaken {
            it.copy(repeat = Preferences.PLAYBACK_DEFAULT_REPEAT.value, shuffle = shuffle)
        }
    }

    private fun DefaultRepeat.toPlayerMode(): @Player.RepeatMode Int = when (this) {
        DefaultRepeat.OFF -> Player.REPEAT_MODE_OFF
        DefaultRepeat.ALL -> Player.REPEAT_MODE_ALL
        DefaultRepeat.ONE -> Player.REPEAT_MODE_ONE
    }
}
