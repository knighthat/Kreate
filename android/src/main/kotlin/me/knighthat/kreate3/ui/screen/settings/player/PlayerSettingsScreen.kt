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

package me.knighthat.kreate3.ui.screen.settings.player

import android.content.res.Resources
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.knighthat.kreate3.R
import me.knighthat.kreate3.auto.voiceSearchOrigins
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_ok
import me.knighthat.kreate3.composeapp.resources.dialog_body_restart_the_player_1
import me.knighthat.kreate3.composeapp.resources.dialog_body_restart_the_player_2
import me.knighthat.kreate3.composeapp.resources.dialog_title_restart_the_player
import me.knighthat.kreate3.composeapp.resources.minute
import me.knighthat.kreate3.composeapp.resources.screen_title_player
import me.knighthat.kreate3.composeapp.resources.screen_title_voice_search
import me.knighthat.kreate3.composeapp.resources.second
import me.knighthat.kreate3.composeapp.resources.setting_description_allow_change_in_player_off
import me.knighthat.kreate3.composeapp.resources.setting_description_allow_change_in_player_on
import me.knighthat.kreate3.composeapp.resources.setting_description_always_fetch_lyrics_off
import me.knighthat.kreate3.composeapp.resources.setting_description_always_fetch_lyrics_on
import me.knighthat.kreate3.composeapp.resources.setting_description_center_lyrics_ends
import me.knighthat.kreate3.composeapp.resources.setting_description_centered_lyrics
import me.knighthat.kreate3.composeapp.resources.setting_description_default_shuffle
import me.knighthat.kreate3.composeapp.resources.setting_description_even_out_loudness
import me.knighthat.kreate3.composeapp.resources.setting_description_give_up_loading_after_off
import me.knighthat.kreate3.composeapp.resources.setting_description_keep_the_queue
import me.knighthat.kreate3.composeapp.resources.setting_description_pause_history_off
import me.knighthat.kreate3.composeapp.resources.setting_description_pause_history_on
import me.knighthat.kreate3.composeapp.resources.setting_description_radio_from_tap_off
import me.knighthat.kreate3.composeapp.resources.setting_description_radio_from_tap_on
import me.knighthat.kreate3.composeapp.resources.setting_description_target_loudness_status_disabled
import me.knighthat.kreate3.composeapp.resources.setting_header_android_auto
import me.knighthat.kreate3.composeapp.resources.setting_header_buffering
import me.knighthat.kreate3.composeapp.resources.setting_header_history
import me.knighthat.kreate3.composeapp.resources.setting_header_lyrics
import me.knighthat.kreate3.composeapp.resources.setting_header_playback
import me.knighthat.kreate3.composeapp.resources.setting_header_queue
import me.knighthat.kreate3.composeapp.resources.setting_header_sleep_timer
import me.knighthat.kreate3.composeapp.resources.setting_header_sound
import me.knighthat.kreate3.composeapp.resources.setting_title_add_button
import me.knighthat.kreate3.composeapp.resources.setting_title_allow_change_in_player
import me.knighthat.kreate3.composeapp.resources.setting_title_always_fetch_lyrics
import me.knighthat.kreate3.composeapp.resources.setting_title_center_lyrics_ends
import me.knighthat.kreate3.composeapp.resources.setting_title_centered_lyrics
import me.knighthat.kreate3.composeapp.resources.setting_title_default_pitch
import me.knighthat.kreate3.composeapp.resources.setting_title_default_player_volume
import me.knighthat.kreate3.composeapp.resources.setting_title_default_repeat
import me.knighthat.kreate3.composeapp.resources.setting_title_default_shuffle
import me.knighthat.kreate3.composeapp.resources.setting_title_default_speed
import me.knighthat.kreate3.composeapp.resources.setting_title_even_out_loudness
import me.knighthat.kreate3.composeapp.resources.setting_title_fetch_more_songs
import me.knighthat.kreate3.composeapp.resources.setting_title_give_up_loading_after
import me.knighthat.kreate3.composeapp.resources.setting_title_keep_the_queue
import me.knighthat.kreate3.composeapp.resources.setting_title_keep_what_was_played
import me.knighthat.kreate3.composeapp.resources.setting_title_load_ahead
import me.knighthat.kreate3.composeapp.resources.setting_title_load_before_playing
import me.knighthat.kreate3.composeapp.resources.setting_title_lyrics_source
import me.knighthat.kreate3.composeapp.resources.setting_title_minimum_play_time
import me.knighthat.kreate3.composeapp.resources.setting_title_pause_history
import me.knighthat.kreate3.composeapp.resources.setting_title_preferred_timing
import me.knighthat.kreate3.composeapp.resources.setting_title_radio_from_search
import me.knighthat.kreate3.composeapp.resources.setting_title_radio_from_songs
import me.knighthat.kreate3.composeapp.resources.setting_title_remove_button
import me.knighthat.kreate3.composeapp.resources.setting_title_save_interval
import me.knighthat.kreate3.composeapp.resources.setting_title_tapping_a_playlist
import me.knighthat.kreate3.composeapp.resources.setting_title_tapping_an_album
import me.knighthat.kreate3.composeapp.resources.setting_title_tapping_an_artist
import me.knighthat.kreate3.composeapp.resources.setting_title_target_loudness
import me.knighthat.kreate3.composeapp.resources.setting_title_text_size
import me.knighthat.kreate3.composeapp.resources.setting_title_when_a_song_fails
import me.knighthat.kreate3.composeapp.resources.sleep_timer_to_end_of_song
import me.knighthat.kreate3.composeapp.resources.song
import me.knighthat.kreate3.composeapp.resources.status_off
import me.knighthat.kreate3.composeapp.resources.unit_song
import me.knighthat.kreate3.constant.AutoTapAction
import me.knighthat.kreate3.constant.DefaultRepeat
import me.knighthat.kreate3.constant.PlaybackFailureAction
import me.knighthat.kreate3.constant.SleepTimerStep
import me.knighthat.kreate3.lyrics.LyricsFinder
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.model.LyricsSync
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.playback.DefaultModes
import me.knighthat.kreate3.playback.MAX_SPEED_PITCH
import me.knighthat.kreate3.playback.MIN_SPEED_PITCH
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.playback.PlaybackLifecycle
import me.knighthat.kreate3.playback.PlayerBuild
import me.knighthat.kreate3.playback.SongLoadControl
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.KreateDialog
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.RestartPlayerButton
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.asString
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.labelsOf
import me.knighthat.kreate3.ui.component.labelsOfResources
import me.knighthat.kreate3.ui.component.name
import me.knighthat.kreate3.ui.component.sourceName
import me.knighthat.kreate3.ui.component.sourceRes
import me.knighthat.kreate3.ui.screen.player.LYRICS_TEXT_SIZES
import me.knighthat.kreate3.ui.screen.player.labelRes
import me.knighthat.kreate3.ui.screen.settings.ChoiceSetting
import me.knighthat.kreate3.ui.screen.settings.CountSetting
import me.knighthat.kreate3.ui.screen.settings.LufsSetting
import me.knighthat.kreate3.ui.screen.settings.NumberSetting
import me.knighthat.kreate3.ui.screen.settings.PercentSetting
import me.knighthat.kreate3.ui.screen.settings.SecondSetting
import me.knighthat.kreate3.ui.screen.settings.SettingsItem
import me.knighthat.kreate3.ui.screen.settings.SettingsPage
import me.knighthat.kreate3.ui.screen.settings.SettingsSection
import me.knighthat.kreate3.ui.screen.settings.SwitchSetting
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

/**
 * How the player behaves and looks, what it keeps of the songs played, where its lyrics come
 * from, and what tapping an item in Android Auto does and where its voice requests search.
 */
@Composable
fun PlayerSettingsScreen(
    onBack: () -> Unit,
    onOpenVoiceSearch: () -> Unit,
    modifier: Modifier = Modifier,
    lyrics: LyricsFinder = koinInject(),
    playback: PlaybackLifecycle = koinInject(),
    controller: PlaybackController = koinInject(),
) {
    val restartNeeded by playback.restartNeeded.collectAsStateWithLifecycle(false)
    val sleepTimer by controller.sleepTimer.collectAsStateWithLifecycle()
    val historyPaused by Preferences.PLAYBACK_HISTORY_PAUSED.collectAsStateWithLifecycle()
    val historyMinSeconds by Preferences.PLAYBACK_HISTORY_MIN_SECONDS.collectAsStateWithLifecycle()
    val homeTapRadio by Preferences.HOME_SONGS_TAP_RADIO.collectAsStateWithLifecycle()
    val searchTapRadio by Preferences.SEARCH_SONGS_TAP_RADIO.collectAsStateWithLifecycle()
    val queuePersisted by Preferences.PERSISTENT_QUEUE_ENABLED.collectAsStateWithLifecycle()
    val queueSaveInterval by Preferences.PERSISTENT_QUEUE_SAVE_INTERVAL.collectAsStateWithLifecycle()
    val queueFetchAhead by Preferences.QUEUE_FETCH_AHEAD_SONGS.collectAsStateWithLifecycle()
    val failureAction by Preferences.PLAYBACK_FAILURE_ACTION.collectAsStateWithLifecycle()
    val defaultRepeat by Preferences.PLAYBACK_DEFAULT_REPEAT.collectAsStateWithLifecycle()
    val defaultShuffle by Preferences.PLAYBACK_DEFAULT_SHUFFLE.collectAsStateWithLifecycle()
    val rememberModes by Preferences.PLAYBACK_REMEMBER_MODES.collectAsStateWithLifecycle()
    val defaultVolume by Preferences.PLAYBACK_DEFAULT_VOLUME.collectAsStateWithLifecycle()
    val defaultSpeed by Preferences.PLAYBACK_DEFAULT_SPEED.collectAsStateWithLifecycle()
    val defaultPitch by Preferences.PLAYBACK_DEFAULT_PITCH.collectAsStateWithLifecycle()
    val stallSeconds by Preferences.PLAYBACK_STALL_SECONDS.collectAsStateWithLifecycle()
    val loudnessNormalization by Preferences.LOUDNESS_NORMALIZATION.collectAsStateWithLifecycle()
    val loudnessTarget by Preferences.LOUDNESS_TARGET_LUFS.collectAsStateWithLifecycle()
    val bufferAhead by Preferences.PLAYBACK_BUFFER_AHEAD_SECONDS.collectAsStateWithLifecycle()
    val bufferToStart by Preferences.PLAYBACK_BUFFER_TO_START_SECONDS.collectAsStateWithLifecycle()
    val keepPlayed by Preferences.PLAYBACK_KEEP_PLAYED.collectAsStateWithLifecycle()
    val lyricsSource by Preferences.LYRICS_SOURCE.collectAsStateWithLifecycle()
    val lyricsSync by Preferences.LYRICS_SYNC.collectAsStateWithLifecycle()
    val lyricsAlwaysLive by Preferences.LYRICS_ALWAYS_LIVE.collectAsStateWithLifecycle()
    val lyricsTextSize by Preferences.LYRICS_TEXT_SIZE.collectAsStateWithLifecycle()
    val lyricsCenterEnds by Preferences.LYRICS_CENTER_ENDS.collectAsStateWithLifecycle()
    val lyricsCentered by Preferences.LYRICS_CENTERED.collectAsStateWithLifecycle()
    val sleepTimerRemove by Preferences.SLEEP_TIMER_REMOVE_STEP.collectAsStateWithLifecycle()
    val sleepTimerAdd by Preferences.SLEEP_TIMER_ADD_STEP.collectAsStateWithLifecycle()
    val autoAlbumTap by Preferences.AUTO_ALBUM_TAP.collectAsStateWithLifecycle()
    val autoArtistTap by Preferences.AUTO_ARTIST_TAP.collectAsStateWithLifecycle()
    val autoPlaylistTap by Preferences.AUTO_PLAYLIST_TAP.collectAsStateWithLifecycle()
    val voiceSearchOrder by Preferences.AUTO_VOICE_SEARCH_ORDER.collectAsStateWithLifecycle()
    val voiceSearchSkipped by Preferences.AUTO_VOICE_SEARCH_SKIPPED.collectAsStateWithLifecycle()
    val openSubsonicOn by Preferences.OPEN_SUBSONIC_ENABLED.collectAsStateWithLifecycle()

    PlayerSettingsContent(
        historyPaused = historyPaused,
        historyMinSeconds = historyMinSeconds,
        homeTapRadio = homeTapRadio,
        searchTapRadio = searchTapRadio,
        queuePersisted = queuePersisted,
        queueSaveInterval = queueSaveInterval,
        queueFetchAhead = queueFetchAhead,
        failureAction = failureAction,
        defaultRepeat = defaultRepeat,
        defaultShuffle = defaultShuffle,
        rememberModes = rememberModes,
        defaultVolume = defaultVolume,
        defaultSpeed = defaultSpeed,
        defaultPitch = defaultPitch,
        stallSeconds = stallSeconds,
        loudnessNormalization = loudnessNormalization,
        loudnessTarget = loudnessTarget,
        bufferAhead = bufferAhead,
        bufferToStart = bufferToStart,
        keepPlayed = keepPlayed,
        lyricsSource = (lyrics.source(lyricsSource) ?: lyrics.sources.first()).provider,
        lyricsSources = lyrics.sources.associate { it.provider to it.name },
        lyricsSync = lyricsSync,
        lyricsAlwaysLive = lyricsAlwaysLive,
        lyricsTextSize = lyricsTextSize,
        lyricsCenterEnds = lyricsCenterEnds,
        lyricsCentered = lyricsCentered,
        sleepTimerRemove = sleepTimerRemove,
        sleepTimerAdd = sleepTimerAdd,
        autoAlbumTap = autoAlbumTap,
        autoArtistTap = autoArtistTap,
        autoPlaylistTap = autoPlaylistTap,
        voiceSearchOrigins = voiceSearchOrigins(voiceSearchOrder, voiceSearchSkipped)
            .filter { (origin, searched) ->
                searched && (openSubsonicOn || origin != Origin.OPEN_SUBSONIC)
            }
            .map { it.first },
        restartNeeded = restartNeeded,
        sleepTimerOn = sleepTimer != null,
        onRestartPlayer = { playback.restartPlayer() },
        onOpenVoiceSearch = onOpenVoiceSearch,
        onBack = onBack,
        modifier = modifier,
    )
}

/**
 * @param lyricsSource the provider used, one of [lyricsSources]
 * @param lyricsSources the name of each provider there is a source for, in the order they show
 * @param restartNeeded whether a setting changed applies only to a new player, see [PlayerBuild]
 * @param sleepTimerOn whether the sleep timer is on, a restart stops it
 * @param voiceSearchOrigins the origins a voice request searches, in their order
 */
@Composable
private fun PlayerSettingsContent(
    historyPaused: Boolean,
    historyMinSeconds: Int,
    homeTapRadio: Boolean,
    searchTapRadio: Boolean,
    queuePersisted: Boolean,
    queueSaveInterval: Int,
    queueFetchAhead: Int,
    failureAction: PlaybackFailureAction,
    defaultRepeat: DefaultRepeat,
    defaultShuffle: Boolean,
    rememberModes: Boolean,
    defaultVolume: Int,
    defaultSpeed: Int,
    defaultPitch: Int,
    stallSeconds: Int,
    loudnessNormalization: Boolean,
    loudnessTarget: Float,
    bufferAhead: Int,
    bufferToStart: Int,
    keepPlayed: Boolean,
    lyricsSource: LyricsProvider,
    lyricsSources: Map<LyricsProvider, String>,
    lyricsSync: LyricsSync,
    lyricsAlwaysLive: Boolean,
    lyricsTextSize: Int,
    lyricsCenterEnds: Boolean,
    lyricsCentered: Boolean,
    sleepTimerRemove: SleepTimerStep,
    sleepTimerAdd: SleepTimerStep,
    autoAlbumTap: AutoTapAction,
    autoArtistTap: AutoTapAction,
    autoPlaylistTap: AutoTapAction,
    voiceSearchOrigins: List<Origin>,
    restartNeeded: Boolean,
    sleepTimerOn: Boolean,
    onRestartPlayer: () -> Unit,
    onOpenVoiceSearch: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmRestart by remember { mutableStateOf(false) }
    if (confirmRestart)
        RestartPlayerDialog(
            sleepTimerOn = sleepTimerOn,
            onRestart = {
                confirmRestart = false
                onRestartPlayer()
            },
            onDismiss = { confirmRestart = false },
        )

    SettingsPage(
        title = stringResource(Res.string.screen_title_player),
        onBack = onBack,
        modifier = modifier,
        actions = { RestartPlayerButton({ confirmRestart = true }, enabled = restartNeeded) },
    ) {
        SettingsSection(stringResource(Res.string.setting_header_queue))
        SwitchSetting(
            title = stringResource(Res.string.setting_title_radio_from_songs),
            checked = homeTapRadio,
            onCheckedChange = { Preferences.HOME_SONGS_TAP_RADIO.update(it) },
            summary = if (homeTapRadio)
                stringResource(Res.string.setting_description_radio_from_tap_on)
            else
                stringResource(Res.string.setting_description_radio_from_tap_off),
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_radio_from_search),
            checked = searchTapRadio,
            onCheckedChange = { Preferences.SEARCH_SONGS_TAP_RADIO.update(it) },
            summary = if (searchTapRadio)
                stringResource(Res.string.setting_description_radio_from_tap_on)
            else
                stringResource(Res.string.setting_description_radio_from_tap_off),
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_keep_the_queue),
            checked = queuePersisted,
            onCheckedChange = { Preferences.PERSISTENT_QUEUE_ENABLED.update(it) },
            summary = stringResource(Res.string.setting_description_keep_the_queue),
        )
        CountSetting(
            title = stringResource(Res.string.setting_title_fetch_more_songs),
            value = queueFetchAhead,
            range = 1..20,
            unit = { pluralStringResource(Res.plurals.unit_song, it) },
            onSelect = { Preferences.QUEUE_FETCH_AHEAD_SONGS.update(it) },
            summary = stringResource(
                R.string.setting_description_fetch_more_songs,
                pluralStringResource(Res.plurals.song, queueFetchAhead, queueFetchAhead),
            ),
        )
        if (queuePersisted)
            SecondSetting(
                title = stringResource(Res.string.setting_title_save_interval),
                value = queueSaveInterval,
                range = 1..5 * 60,
                summary = stringResource(
                    R.string.setting_description_save_interval,
                    pluralStringResource(Res.plurals.second, queueSaveInterval, queueSaveInterval)
                ),
                onSelect = { Preferences.PERSISTENT_QUEUE_SAVE_INTERVAL.update(it) },
            )
        val resources = LocalResources.current
        // Always a line under these titles, so the row keeps its height as the value changes
        val seconds = { it: Int -> resources.getQuantityString(R.plurals.second, it, it) }
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_when_a_song_fails),
            value = failureAction,
            options = PlaybackFailureAction.entries,
            label = labelsOfResources(PlaybackFailureAction.entries) { it.labelRes },
            onSelect = { Preferences.PLAYBACK_FAILURE_ACTION.update(it) },
        )
        SecondSetting(
            title = stringResource(Res.string.setting_title_give_up_loading_after),
            value = stallSeconds,
            range = 0..MAX_SECONDS,
            summary = if (stallSeconds == 0) {
                stringResource(Res.string.setting_description_give_up_loading_after_off)
            } else {
                stringResource(
                    R.string.setting_description_give_up_loading_after,
                    seconds(stallSeconds)
                )
            },
            onSelect = { Preferences.PLAYBACK_STALL_SECONDS.update(it) },
        )

        SettingsSection(stringResource(Res.string.setting_header_playback))
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_default_repeat),
            value = defaultRepeat,
            options = DefaultRepeat.entries,
            label = labelsOfResources(DefaultRepeat.entries) { it.labelRes },
            onSelect = DefaultModes::setRepeat,
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_default_shuffle),
            checked = defaultShuffle,
            onCheckedChange = DefaultModes::setShuffle,
            summary = stringResource(Res.string.setting_description_default_shuffle),
        )
        PercentSetting(
            title = stringResource(Res.string.setting_title_default_player_volume),
            value = defaultVolume,
            range = 0..100,
            onSelect = { Preferences.PLAYBACK_DEFAULT_VOLUME.update(it) },
        )
        PercentSetting(
            title = stringResource(Res.string.setting_title_default_speed),
            value = defaultSpeed,
            range = (MIN_SPEED_PITCH * 100).roundToInt()..(MAX_SPEED_PITCH * 100).roundToInt(),
            onSelect = { Preferences.PLAYBACK_DEFAULT_SPEED.update(it) },
        )
        PercentSetting(
            title = stringResource(Res.string.setting_title_default_pitch),
            value = defaultPitch,
            range = (MIN_SPEED_PITCH * 100).roundToInt()..(MAX_SPEED_PITCH * 100).roundToInt(),
            onSelect = { Preferences.PLAYBACK_DEFAULT_PITCH.update(it) },
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_allow_change_in_player),
            checked = rememberModes,
            onCheckedChange = { Preferences.PLAYBACK_REMEMBER_MODES.update(it) },
            summary = stringResource(
                if (rememberModes)
                    Res.string.setting_description_allow_change_in_player_on
                else
                    Res.string.setting_description_allow_change_in_player_off
            ),
        )

        SettingsSection(stringResource(Res.string.setting_header_sound))
        SwitchSetting(
            title = stringResource(Res.string.setting_title_even_out_loudness),
            checked = loudnessNormalization,
            onCheckedChange = { Preferences.LOUDNESS_NORMALIZATION.update(it) },
            summary = stringResource(Res.string.setting_description_even_out_loudness),
        )
        LufsSetting(
            title = stringResource(Res.string.setting_title_target_loudness),
            value = loudnessTarget,
            onSelect = { Preferences.LOUDNESS_TARGET_LUFS.update(it) },
            summary = stringResource(Res.string.setting_description_target_loudness_status_disabled)
                .takeUnless { loudnessNormalization },
            enabled = loudnessNormalization,
        )

        SettingsSection(stringResource(Res.string.setting_header_buffering))
        // What the player loads for a value off the slider, see SongLoadControl
        val aheadRange = SongLoadControl.MIN_AHEAD_SECONDS..SongLoadControl.MAX_AHEAD_SECONDS
        val ahead = bufferAhead.coerceIn(aheadRange)
        SecondSetting(
            title = stringResource(Res.string.setting_title_load_ahead),
            value = ahead,
            range = aheadRange,
            step = SongLoadControl.AHEAD_STEP_SECONDS,
            summary = stringResource(
                R.string.setting_description_load_ahead,
                resources.span(ahead)
            ),
            onSelect = { Preferences.PLAYBACK_BUFFER_AHEAD_SECONDS.update(it) },
        )
        SecondSetting(
            title = stringResource(Res.string.setting_title_load_before_playing),
            value = bufferToStart,
            range = 1..MAX_SECONDS,
            onSelect = { Preferences.PLAYBACK_BUFFER_TO_START_SECONDS.update(it) },
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_keep_what_was_played),
            checked = keepPlayed,
            onCheckedChange = { Preferences.PLAYBACK_KEEP_PLAYED.update(it) },
            summary = SongLoadControl.KEPT_PLAYED.inWholeSeconds.toInt().let {
                stringResource(
                    R.string.setting_description_keep_what_was_played,
                    pluralStringResource(Res.plurals.second, it, it)
                )
            },
        )

        SettingsSection(stringResource(Res.string.setting_header_sleep_timer))
        val sleepTimerLabels = SleepTimerStep.entries.associateWith { step ->
            step.minutes?.let { pluralStringResource(Res.plurals.minute, it, it) }
                ?: stringResource(Res.string.sleep_timer_to_end_of_song)
        }
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_remove_button),
            value = sleepTimerRemove,
            options = SleepTimerStep.entries,
            label = { sleepTimerLabels.getValue(it) },
            onSelect = { Preferences.SLEEP_TIMER_REMOVE_STEP.update(it) },
        )
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_add_button),
            value = sleepTimerAdd,
            options = SleepTimerStep.entries,
            label = { sleepTimerLabels.getValue(it) },
            onSelect = { Preferences.SLEEP_TIMER_ADD_STEP.update(it) },
        )

        SettingsSection(stringResource(Res.string.setting_header_history))
        SwitchSetting(
            title = stringResource(Res.string.setting_title_pause_history),
            checked = historyPaused,
            onCheckedChange = { Preferences.PLAYBACK_HISTORY_PAUSED.update(it) },
            summary = stringResource(
                if (historyPaused)
                    Res.string.setting_description_pause_history_on
                else
                    Res.string.setting_description_pause_history_off
            ),
        )
        NumberSetting(
            title = stringResource(Res.string.setting_title_minimum_play_time),
            value = historyMinSeconds.toLong(),
            min = 1,
            max = 10 * 60,
            onSave = { Preferences.PLAYBACK_HISTORY_MIN_SECONDS.update(it.toInt()) },
            note = {
                stringResource(
                    R.string.setting_description_minimum_play_time,
                    pluralStringResource(Res.plurals.second, it.toInt(), it)
                )
            },
        )

        SettingsSection(stringResource(Res.string.setting_header_lyrics))
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_lyrics_source),
            value = lyricsSource,
            options = lyricsSources.keys.toList(),
            label = { lyricsSources.getValue(it) },
            onSelect = { Preferences.LYRICS_SOURCE.update(it) },
        )
        val syncLabels = LyricsSync.entries.associateWith { stringResource(it.labelRes) }
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_preferred_timing),
            value = lyricsSync,
            options = LyricsSync.entries.reversed(),
            label = { syncLabels.getValue(it) },
            onSelect = { Preferences.LYRICS_SYNC.update(it) },
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_always_fetch_lyrics),
            checked = lyricsAlwaysLive,
            onCheckedChange = { Preferences.LYRICS_ALWAYS_LIVE.update(it) },
            summary = if (lyricsAlwaysLive)
                stringResource(Res.string.setting_description_always_fetch_lyrics_on)
            else
                stringResource(Res.string.setting_description_always_fetch_lyrics_off),
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_center_lyrics_ends),
            checked = lyricsCenterEnds,
            onCheckedChange = { Preferences.LYRICS_CENTER_ENDS.update(it) },
            summary = stringResource(Res.string.setting_description_center_lyrics_ends),
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_centered_lyrics),
            checked = lyricsCentered,
            onCheckedChange = { Preferences.LYRICS_CENTERED.update(it) },
            summary = stringResource(Res.string.setting_description_centered_lyrics),
        )
        PercentSetting(
            title = stringResource(Res.string.setting_title_text_size),
            value = lyricsTextSize,
            // Every percent here, the player's buttons step by LYRICS_TEXT_SIZES' step
            range = LYRICS_TEXT_SIZES.first..LYRICS_TEXT_SIZES.last,
            onSelect = { Preferences.LYRICS_TEXT_SIZE.update(it) },
            // Smaller and larger text, in boxes of one size so the track stays centered
            leadingIcon = {
                Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.format_size), null, Modifier.size(18.dp))
                }
            },
            trailingIcon = {
                Icon(painterResource(R.drawable.format_size), null, Modifier.size(28.dp))
            },
        )

        SettingsSection(stringResource(Res.string.setting_header_android_auto))
        val autoTapLabels = labelsOf(AutoTapAction.entries) { it.labelRes }
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_tapping_an_album),
            value = autoAlbumTap,
            options = AutoTapAction.entries,
            label = autoTapLabels,
            onSelect = { Preferences.AUTO_ALBUM_TAP.update(it) },
        )
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_tapping_an_artist),
            value = autoArtistTap,
            options = AutoTapAction.entries,
            label = autoTapLabels,
            onSelect = { Preferences.AUTO_ARTIST_TAP.update(it) },
        )
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_tapping_a_playlist),
            value = autoPlaylistTap,
            options = AutoTapAction.entries,
            label = autoTapLabels,
            onSelect = { Preferences.AUTO_PLAYLIST_TAP.update(it) },
        )
        SettingsItem(
            title = stringResource(Res.string.screen_title_voice_search),
            summary = voiceSearchOrigins.takeIf { it.isNotEmpty() }
                ?.map { sourceName(it).asString() }
                ?.joinToString(", ")
                ?: stringResource(Res.string.status_off),
            onClick = onOpenVoiceSearch,
        )
    }
}

/**
 * Asks whether to restart the player, with a warning while the sleep timer is on.
 */
@Composable
private fun RestartPlayerDialog(
    sleepTimerOn: Boolean,
    onRestart: () -> Unit,
    onDismiss: () -> Unit
) =
    KreateDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.dialog_title_restart_the_player)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.dialog_body_restart_the_player_1))
                if (sleepTimerOn)
                    Text(
                        text = stringResource(Res.string.dialog_body_restart_the_player_2),
                        color = MaterialTheme.colorScheme.error,
                    )
            }
        },
        confirmButton = { TextButton(onClick = onRestart) { Text(stringResource(Res.string.action_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    )

@ScreenPreviews
@Composable
private fun PlayerSettingsPreview() = PreviewTheme {
    PlayerSettingsContent(
        historyPaused = false,
        historyMinSeconds = 1,
        homeTapRadio = false,
        searchTapRadio = false,
        queuePersisted = true,
        queueSaveInterval = 10,
        queueFetchAhead = 5,
        failureAction = PlaybackFailureAction.SKIP,
        defaultRepeat = DefaultRepeat.OFF,
        defaultShuffle = false,
        rememberModes = false,
        defaultVolume = 100,
        defaultSpeed = 100,
        defaultPitch = 100,
        stallSeconds = 15,
        loudnessNormalization = true,
        loudnessTarget = -13.5f,
        bufferAhead = 50,
        bufferToStart = 1,
        keepPlayed = false,
        lyricsSource = LyricsProvider.LRCLIB,
        lyricsSources = LyricsProvider.entries
            .filter { it != LyricsProvider.FILE }
            .associateWith { stringResource(it.sourceRes) },
        lyricsSync = LyricsSync.WORD,
        lyricsAlwaysLive = false,
        lyricsTextSize = 100,
        lyricsCenterEnds = false,
        lyricsCentered = false,
        sleepTimerRemove = SleepTimerStep.FIVE_MINUTES,
        sleepTimerAdd = SleepTimerStep.FIVE_MINUTES,
        autoAlbumTap = AutoTapAction.OPEN,
        autoArtistTap = AutoTapAction.OPEN,
        autoPlaylistTap = AutoTapAction.OPEN,
        voiceSearchOrigins = listOf(Origin.LOCAL, Origin.OPEN_SUBSONIC, Origin.YOUTUBE),
        restartNeeded = true,
        sleepTimerOn = false,
        onRestartPlayer = {},
        onOpenVoiceSearch = {},
        onBack = {},
    )
}

/**
 * The most seconds the seconds settings go to: loading the next song ahead, giving up loading
 * (both from `0`, off) and loading ahead or before playing (from 1).
 */
private const val MAX_SECONDS = 60

/** `1 minute, 30 seconds`: [seconds] in the locale's own words, in whole minutes and seconds. */
private fun Resources.span(seconds: Int): String =
    seconds.seconds.toComponents { minutes, rest, _ ->
        val parts = listOf(
            Measure(minutes, MeasureUnit.MINUTE),
            Measure(rest, MeasureUnit.SECOND),
        ).filter { it.number.toLong() > 0 }
        MeasureFormat.getInstance(configuration.locales[0], MeasureFormat.FormatWidth.WIDE)
            .formatMeasures(*parts.ifEmpty { listOf(Measure(0, MeasureUnit.SECOND)) }
                .toTypedArray())
    }
