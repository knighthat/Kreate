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
package me.knighthat.kreate3.ui.component

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.knighthat.kreate3.AppIcon
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.constant_album_list_sort_artists
import me.knighthat.kreate3.composeapp.resources.constant_album_list_sort_bookmarked_at
import me.knighthat.kreate3.composeapp.resources.constant_album_list_sort_explicit
import me.knighthat.kreate3.composeapp.resources.constant_album_list_sort_name
import me.knighthat.kreate3.composeapp.resources.constant_album_list_sort_origin
import me.knighthat.kreate3.composeapp.resources.constant_album_list_sort_song_count
import me.knighthat.kreate3.composeapp.resources.constant_album_list_sort_total_play_time
import me.knighthat.kreate3.composeapp.resources.constant_album_list_sort_year
import me.knighthat.kreate3.composeapp.resources.constant_artist_list_sort_follow_since
import me.knighthat.kreate3.composeapp.resources.constant_artist_list_sort_name
import me.knighthat.kreate3.composeapp.resources.constant_artist_list_sort_origin
import me.knighthat.kreate3.composeapp.resources.constant_artist_list_sort_song_count
import me.knighthat.kreate3.composeapp.resources.constant_artist_list_sort_total_play_time
import me.knighthat.kreate3.composeapp.resources.constant_contrast_level_high
import me.knighthat.kreate3.composeapp.resources.constant_contrast_level_medium
import me.knighthat.kreate3.composeapp.resources.constant_contrast_level_normal
import me.knighthat.kreate3.composeapp.resources.constant_default_repeat_all
import me.knighthat.kreate3.composeapp.resources.constant_default_repeat_off
import me.knighthat.kreate3.composeapp.resources.constant_default_repeat_one
import me.knighthat.kreate3.composeapp.resources.constant_downloaded_sort_downloaded_at
import me.knighthat.kreate3.composeapp.resources.constant_downloaded_sort_size
import me.knighthat.kreate3.composeapp.resources.constant_playback_failure_action_retry_then_skip
import me.knighthat.kreate3.composeapp.resources.constant_playback_failure_action_retry_then_stop
import me.knighthat.kreate3.composeapp.resources.constant_playback_failure_action_skip
import me.knighthat.kreate3.composeapp.resources.constant_playback_failure_action_stop
import me.knighthat.kreate3.composeapp.resources.constant_playlist_list_sort_created_at
import me.knighthat.kreate3.composeapp.resources.constant_playlist_list_sort_monthly
import me.knighthat.kreate3.composeapp.resources.constant_playlist_list_sort_name
import me.knighthat.kreate3.composeapp.resources.constant_playlist_list_sort_origin
import me.knighthat.kreate3.composeapp.resources.constant_playlist_list_sort_song_count
import me.knighthat.kreate3.composeapp.resources.constant_playlist_list_sort_updated_at
import me.knighthat.kreate3.composeapp.resources.constant_playlist_song_sort_album
import me.knighthat.kreate3.composeapp.resources.constant_playlist_song_sort_album_position
import me.knighthat.kreate3.composeapp.resources.constant_playlist_song_sort_artists
import me.knighthat.kreate3.composeapp.resources.constant_playlist_song_sort_duration
import me.knighthat.kreate3.composeapp.resources.constant_playlist_song_sort_explicit
import me.knighthat.kreate3.composeapp.resources.constant_playlist_song_sort_liked_at
import me.knighthat.kreate3.composeapp.resources.constant_playlist_song_sort_name
import me.knighthat.kreate3.composeapp.resources.constant_playlist_song_sort_origin
import me.knighthat.kreate3.composeapp.resources.constant_playlist_song_sort_position
import me.knighthat.kreate3.composeapp.resources.constant_playlist_song_sort_relative_play_time
import me.knighthat.kreate3.composeapp.resources.constant_playlist_song_sort_total_play_time
import me.knighthat.kreate3.composeapp.resources.constant_preset_brightness_auto
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_automatic
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_automatic_dynamic
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_dark
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_dark_dynamic
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_light
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_light_dynamic
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_presets
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_thumbnail
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_thumbnail_dark
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_thumbnail_light
import me.knighthat.kreate3.composeapp.resources.constant_theme_preset_amethyst
import me.knighthat.kreate3.composeapp.resources.constant_theme_preset_blush
import me.knighthat.kreate3.composeapp.resources.constant_theme_preset_bubblegum
import me.knighthat.kreate3.composeapp.resources.constant_theme_preset_ember
import me.knighthat.kreate3.composeapp.resources.constant_theme_preset_indigo
import me.knighthat.kreate3.composeapp.resources.constant_theme_preset_lagoon
import me.knighthat.kreate3.composeapp.resources.constant_theme_preset_neon
import me.knighthat.kreate3.composeapp.resources.constant_theme_preset_peacock
import me.knighthat.kreate3.composeapp.resources.constant_theme_preset_tangerine
import me.knighthat.kreate3.composeapp.resources.constant_theme_preset_violet
import me.knighthat.kreate3.constant.AutoTapAction
import me.knighthat.kreate3.constant.AutoUpdateMode
import me.knighthat.kreate3.constant.ContrastLevel
import me.knighthat.kreate3.constant.DefaultRepeat
import me.knighthat.kreate3.constant.LogLevel
import me.knighthat.kreate3.constant.PlaybackFailureAction
import me.knighthat.kreate3.constant.PlaybackLogin
import me.knighthat.kreate3.constant.PlaylistButton
import me.knighthat.kreate3.constant.PresetBrightness
import me.knighthat.kreate3.constant.QueueAction
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.constant.SyncMode
import me.knighthat.kreate3.constant.ThemeMode
import me.knighthat.kreate3.constant.ThemePreset
import me.knighthat.kreate3.constant.UpdateChannel
import me.knighthat.kreate3.database.model.ReleaseType
import me.knighthat.kreate3.model.AlbumListSort
import me.knighthat.kreate3.model.ArtistListSort
import me.knighthat.kreate3.model.PlaylistListSort
import me.knighthat.kreate3.model.PlaylistSongSort
import me.knighthat.kreate3.playlist.ImportStep
import me.knighthat.kreate3.provider.youtube.PlaylistPrivacy
import me.knighthat.kreate3.ui.screen.account.DownloadedSort
import me.knighthat.kreate3.ui.screen.account.HistoryRangePreset
import me.knighthat.kreate3.ui.screen.account.StatisticsPeriod
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The texts of [options] for a choice, read from [res] once so a non-composable `label` can look
 * them up.
 */
@Composable
fun <T> labelsOf(options: Iterable<T>, res: (T) -> Int): (T) -> String {
    val labels = options.associateWith { stringResource(res(it)) }
    return { labels.getValue(it) }
}

/** [labelsOf] for compose resources. */
@Composable
fun <T> labelsOfResources(options: Iterable<T>, res: (T) -> StringResource): (T) -> String {
    val labels = options.associateWith { org.jetbrains.compose.resources.stringResource(res(it)) }
    return { labels.getValue(it) }
}

@get:StringRes
val HistoryRangePreset.labelRes: Int
    get() = when (this) {
        HistoryRangePreset.ALL_TIME -> R.string.constant_history_range_all_time
        HistoryRangePreset.TODAY -> R.string.constant_history_range_today
        HistoryRangePreset.LAST_7_DAYS -> R.string.constant_history_range_last_7_days
        HistoryRangePreset.LAST_30_DAYS -> R.string.constant_history_range_last_30_days
        HistoryRangePreset.THIS_YEAR -> R.string.constant_history_range_this_year
    }

@get:StringRes
val StatisticsPeriod.labelRes: Int
    get() = when (this) {
        StatisticsPeriod.ALL_TIME -> R.string.constant_statistics_period_all_time
        StatisticsPeriod.THIS_MONTH -> R.string.constant_statistics_period_this_month
        StatisticsPeriod.LAST_3_MONTHS -> R.string.constant_statistics_period_last_3_months
        StatisticsPeriod.LAST_6_MONTHS -> R.string.constant_statistics_period_last_6_months
        StatisticsPeriod.THIS_YEAR -> R.string.constant_statistics_period_this_year
    }

/**
 * The texts of every [ThemeMode]: the four the TV offers too are shared compose resources, the
 * dynamic and thumbnail ones are the phone's own.
 */
@Composable
fun themeModeLabels(): (ThemeMode) -> String {
    val labels = ThemeMode.entries.associateWith {
        when (it) {
            ThemeMode.AUTOMATIC ->
                org.jetbrains.compose.resources.stringResource(Res.string.constant_theme_mode_automatic)

            ThemeMode.AUTOMATIC_DYNAMIC -> stringResource(Res.string.constant_theme_mode_automatic_dynamic)
            ThemeMode.LIGHT ->
                org.jetbrains.compose.resources.stringResource(Res.string.constant_theme_mode_light)

            ThemeMode.LIGHT_DYNAMIC -> stringResource(Res.string.constant_theme_mode_light_dynamic)
            ThemeMode.DARK ->
                org.jetbrains.compose.resources.stringResource(Res.string.constant_theme_mode_dark)

            ThemeMode.DARK_DYNAMIC -> stringResource(Res.string.constant_theme_mode_dark_dynamic)
            ThemeMode.THUMBNAIL -> stringResource(Res.string.constant_theme_mode_thumbnail)
            ThemeMode.THUMBNAIL_LIGHT -> stringResource(Res.string.constant_theme_mode_thumbnail_light)
            ThemeMode.THUMBNAIL_DARK -> stringResource(Res.string.constant_theme_mode_thumbnail_dark)
            ThemeMode.PRESETS -> stringResource(Res.string.constant_theme_mode_presets)
        }
    }
    return { labels.getValue(it) }
}

/** The name of a field the Downloaded page sorts by. */
val DownloadedSort.labelRes: StringResource
    get() = when (this) {
        DownloadedSort.DOWNLOADED_AT -> Res.string.constant_downloaded_sort_downloaded_at
        DownloadedSort.NAME -> Res.string.constant_playlist_song_sort_name
        DownloadedSort.ARTISTS -> Res.string.constant_playlist_song_sort_artists
        DownloadedSort.ALBUM -> Res.string.constant_playlist_song_sort_album
        DownloadedSort.DURATION -> Res.string.constant_playlist_song_sort_duration
        DownloadedSort.ORIGIN -> Res.string.constant_playlist_song_sort_origin
        DownloadedSort.SIZE -> Res.string.constant_downloaded_sort_size
    }

val PlaylistSongSort.labelRes: StringResource
    get() = when (this) {
        PlaylistSongSort.POSITION -> Res.string.constant_playlist_song_sort_position
        PlaylistSongSort.NAME -> Res.string.constant_playlist_song_sort_name
        PlaylistSongSort.ARTISTS -> Res.string.constant_playlist_song_sort_artists
        PlaylistSongSort.ALBUM -> Res.string.constant_playlist_song_sort_album
        PlaylistSongSort.ALBUM_POSITION -> Res.string.constant_playlist_song_sort_album_position
        PlaylistSongSort.DURATION -> Res.string.constant_playlist_song_sort_duration
        PlaylistSongSort.EXPLICIT -> Res.string.constant_playlist_song_sort_explicit
        PlaylistSongSort.ORIGIN -> Res.string.constant_playlist_song_sort_origin
        PlaylistSongSort.LIKED_AT -> Res.string.constant_playlist_song_sort_liked_at
        PlaylistSongSort.TOTAL_PLAY_TIME -> Res.string.constant_playlist_song_sort_total_play_time
        PlaylistSongSort.RELATIVE_PLAY_TIME ->
            Res.string.constant_playlist_song_sort_relative_play_time
    }

val AlbumListSort.labelRes: StringResource
    get() = when (this) {
        AlbumListSort.NAME -> Res.string.constant_album_list_sort_name
        AlbumListSort.ARTISTS -> Res.string.constant_album_list_sort_artists
        AlbumListSort.YEAR -> Res.string.constant_album_list_sort_year
        AlbumListSort.SONG_COUNT -> Res.string.constant_album_list_sort_song_count
        AlbumListSort.EXPLICIT -> Res.string.constant_album_list_sort_explicit
        AlbumListSort.ORIGIN -> Res.string.constant_album_list_sort_origin
        AlbumListSort.BOOKMARKED_AT -> Res.string.constant_album_list_sort_bookmarked_at
        AlbumListSort.TOTAL_PLAY_TIME -> Res.string.constant_album_list_sort_total_play_time
    }

val ArtistListSort.labelRes: StringResource
    get() = when (this) {
        ArtistListSort.NAME -> Res.string.constant_artist_list_sort_name
        ArtistListSort.SONG_COUNT -> Res.string.constant_artist_list_sort_song_count
        ArtistListSort.ORIGIN -> Res.string.constant_artist_list_sort_origin
        ArtistListSort.FOLLOW_SINCE -> Res.string.constant_artist_list_sort_follow_since
        ArtistListSort.TOTAL_PLAY_TIME -> Res.string.constant_artist_list_sort_total_play_time
    }

val PlaylistListSort.labelRes: StringResource
    get() = when (this) {
        PlaylistListSort.NAME -> Res.string.constant_playlist_list_sort_name
        PlaylistListSort.ORIGIN -> Res.string.constant_playlist_list_sort_origin
        PlaylistListSort.MONTHLY -> Res.string.constant_playlist_list_sort_monthly
        PlaylistListSort.CREATED_AT -> Res.string.constant_playlist_list_sort_created_at
        PlaylistListSort.UPDATED_AT -> Res.string.constant_playlist_list_sort_updated_at
        PlaylistListSort.SONG_COUNT -> Res.string.constant_playlist_list_sort_song_count
    }

val ContrastLevel.labelRes: StringResource
    get() = when (this) {
        ContrastLevel.NORMAL -> Res.string.constant_contrast_level_normal
        ContrastLevel.MEDIUM -> Res.string.constant_contrast_level_medium
        ContrastLevel.HIGH -> Res.string.constant_contrast_level_high
    }

@get:StringRes
val AppIcon.labelRes: Int
    get() = when (this) {
        AppIcon.BLACK -> R.string.constant_app_icon_black
        AppIcon.GRADIENT -> R.string.constant_app_icon_gradient
    }

@get:StringRes
val SyncMode.labelRes: Int
    get() = when (this) {
        SyncMode.OFF -> R.string.constant_sync_mode_off
        SyncMode.LIKED -> R.string.constant_sync_mode_liked
        SyncMode.ALL -> R.string.constant_sync_mode_all
    }

@get:StringRes
val ReleaseType.labelRes: Int
    get() = when (this) {
        ReleaseType.ALBUM -> R.string.constant_release_type_album
        ReleaseType.EP -> R.string.constant_release_type_ep
        ReleaseType.SINGLE -> R.string.constant_release_type_single
    }

@get:StringRes
val AutoTapAction.labelRes: Int
    get() = when (this) {
        AutoTapAction.OPEN -> R.string.constant_auto_tap_action_open
        AutoTapAction.PLAY_FROM_START -> R.string.constant_auto_tap_action_play_from_start
        AutoTapAction.PLAY_RANDOMLY -> R.string.constant_auto_tap_action_play_randomly
    }

@get:StringRes
val QueueAction.labelRes: Int
    get() = when (this) {
        QueueAction.PLAY -> R.string.constant_queue_action_play
        QueueAction.SHUFFLE -> R.string.constant_queue_action_shuffle
        QueueAction.ENQUEUE -> R.string.constant_queue_action_enqueue
        QueueAction.PLAY_NEXT -> R.string.constant_queue_action_play_next
    }

@get:StringRes
val PlaylistButton.labelRes: Int
    get() = when (this) {
        PlaylistButton.PLAY -> R.string.constant_playlist_button_play
        PlaylistButton.SHUFFLE -> R.string.constant_playlist_button_shuffle
        PlaylistButton.PLAY_NEXT -> R.string.constant_playlist_button_play_next
        PlaylistButton.ENQUEUE -> R.string.constant_playlist_button_enqueue
        PlaylistButton.SHARE -> R.string.constant_playlist_button_share
    }

@get:StringRes
val PlaylistPrivacy.labelRes: Int
    get() = when (this) {
        PlaylistPrivacy.PUBLIC -> R.string.constant_playlist_privacy_public
        PlaylistPrivacy.UNLISTED -> R.string.constant_playlist_privacy_unlisted
        PlaylistPrivacy.PRIVATE -> R.string.constant_playlist_privacy_private
    }

@get:StringRes
val LogLevel.labelRes: Int
    get() = when (this) {
        LogLevel.VERBOSE -> R.string.constant_log_level_verbose
        LogLevel.DEBUG -> R.string.constant_log_level_debug
        LogLevel.INFO -> R.string.constant_log_level_info
        LogLevel.WARNING -> R.string.constant_log_level_warning
        LogLevel.ERROR -> R.string.constant_log_level_error
    }

val DefaultRepeat.labelRes: StringResource
    get() = when (this) {
        DefaultRepeat.OFF -> Res.string.constant_default_repeat_off
        DefaultRepeat.ALL -> Res.string.constant_default_repeat_all
        DefaultRepeat.ONE -> Res.string.constant_default_repeat_one
    }

val PlaybackFailureAction.labelRes: StringResource
    get() = when (this) {
        PlaybackFailureAction.SKIP -> Res.string.constant_playback_failure_action_skip
        PlaybackFailureAction.RETRY_THEN_SKIP -> Res.string.constant_playback_failure_action_retry_then_skip
        PlaybackFailureAction.RETRY_THEN_STOP -> Res.string.constant_playback_failure_action_retry_then_stop
        PlaybackFailureAction.STOP -> Res.string.constant_playback_failure_action_stop
    }

@get:StringRes
val AutoUpdateMode.labelRes: Int
    get() = when (this) {
        AutoUpdateMode.OFF -> R.string.constant_auto_update_mode_off
        AutoUpdateMode.AUTOMATIC -> R.string.constant_auto_update_mode_automatic
        AutoUpdateMode.ASK -> R.string.constant_auto_update_mode_ask
    }

@get:StringRes
val UpdateChannel.labelRes: Int
    get() = when (this) {
        UpdateChannel.STABLE -> R.string.constant_update_channel_stable
        UpdateChannel.BETA -> R.string.constant_update_channel_beta
        UpdateChannel.ALPHA -> R.string.constant_update_channel_alpha
    }

@get:StringRes
val PlaybackLogin.labelRes: Int
    get() = when (this) {
        PlaybackLogin.NEVER -> R.string.constant_playback_login_never
        PlaybackLogin.ON_FAILURE -> R.string.constant_playback_login_on_failure
        PlaybackLogin.ALWAYS -> R.string.constant_playback_login_always
    }

/** What an import of a playlist file is doing, under its placeholder's name. */
@get:StringRes
val ImportStep.labelRes: Int
    get() = when (this) {
        ImportStep.READING -> R.string.constant_import_step_reading
        ImportStep.WAITING -> R.string.constant_import_step_waiting
        ImportStep.SEARCHING -> R.string.constant_import_step_searching
        ImportStep.SAVING -> R.string.constant_import_step_saving
    }

/** How good a song of YouTube is, what each quality means there. */
@get:StringRes
val StreamQuality.youTubeLabelRes: Int
    get() = when (this) {
        StreamQuality.LOW -> R.string.constant_stream_quality_ytm_low
        StreamQuality.MEDIUM -> R.string.constant_stream_quality_ytm_medium
        StreamQuality.HIGH -> R.string.constant_stream_quality_ytm_high
        StreamQuality.ORIGINAL -> R.string.constant_stream_quality_ytm_original
    }

/** How good a song of the OpenSubsonic server is, what each quality means there. */
@get:StringRes
val StreamQuality.openSubsonicLabelRes: Int
    get() = when (this) {
        StreamQuality.LOW -> R.string.constant_stream_quality_opensubsonic_low
        StreamQuality.MEDIUM -> R.string.constant_stream_quality_opensubsonic_medium
        StreamQuality.HIGH -> R.string.constant_stream_quality_opensubsonic_high
        StreamQuality.ORIGINAL -> R.string.constant_stream_quality_opensubsonic_original
    }

val ThemePreset.labelRes: StringResource
    get() = when (this) {
        ThemePreset.EMBER -> Res.string.constant_theme_preset_ember
        ThemePreset.LAGOON -> Res.string.constant_theme_preset_lagoon
        ThemePreset.AMETHYST -> Res.string.constant_theme_preset_amethyst
        ThemePreset.TANGERINE -> Res.string.constant_theme_preset_tangerine
        ThemePreset.INDIGO -> Res.string.constant_theme_preset_indigo
        ThemePreset.BUBBLEGUM -> Res.string.constant_theme_preset_bubblegum
        ThemePreset.PEACOCK -> Res.string.constant_theme_preset_peacock
        ThemePreset.NEON -> Res.string.constant_theme_preset_neon
        ThemePreset.BLUSH -> Res.string.constant_theme_preset_blush
        ThemePreset.VIOLET -> Res.string.constant_theme_preset_violet
    }

val PresetBrightness.labelRes: StringResource
    get() = when (this) {
        PresetBrightness.LIGHT -> Res.string.constant_theme_mode_light
        PresetBrightness.AUTO -> Res.string.constant_preset_brightness_auto
        PresetBrightness.DARK -> Res.string.constant_theme_mode_dark
    }
