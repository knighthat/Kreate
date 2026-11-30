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

package me.knighthat.kreate3.notification

import android.content.Context
import androidx.annotation.StringRes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import me.knighthat.kreate3.composeapp.R

/**
 * The system's id of the channel. Renaming it makes a new channel and leaves the old one, with its
 * settings, behind.
 */
val AppChannel.id: String
    get() = when (this) {
        AppChannel.PLAYBACK -> "playback"
        AppChannel.OTHER -> "other"
        AppChannel.LOCAL_SCAN -> "local_scan"
        AppChannel.SLEEP_TIMER -> "sleep_timer"
        AppChannel.DOWNLOADS -> "downloads"
        AppChannel.PLAYLIST_IMPORT -> "playlist_import"
        AppChannel.BACKUP -> "backup"
        AppChannel.SCROBBLER -> "scrobbler"
    }

@get:StringRes
val AppChannel.titleRes: Int
    get() = when (this) {
        AppChannel.PLAYBACK -> R.string.notification_playback_title_channel
        AppChannel.OTHER -> R.string.notification_other_title_channel
        AppChannel.LOCAL_SCAN -> R.string.notification_local_scan_title_channel
        AppChannel.SLEEP_TIMER -> R.string.notification_sleep_timer_title_channel
        AppChannel.DOWNLOADS -> R.string.notification_downloads_title_channel
        AppChannel.PLAYLIST_IMPORT -> R.string.notification_playlist_import_title_channel
        AppChannel.BACKUP -> R.string.notification_backup_title_channel
        AppChannel.SCROBBLER -> R.string.notification_scrobbler_title_channel
    }

/** What the system's settings say under the channel's name, `null` for nothing. */
@get:StringRes
val AppChannel.descriptionRes: Int?
    get() = when (this) {
        AppChannel.PLAYBACK -> R.string.notification_playback_subtitle_channel
        AppChannel.OTHER -> R.string.notification_other_subtitle_channel
        AppChannel.LOCAL_SCAN -> R.string.notification_local_scan_subtitle_channel
        AppChannel.SLEEP_TIMER -> R.string.notification_sleep_timer_subtitle_channel
        AppChannel.DOWNLOADS -> R.string.notification_downloads_subtitle_channel
        AppChannel.PLAYLIST_IMPORT -> R.string.notification_playlist_import_subtitle_channel
        AppChannel.BACKUP -> R.string.notification_backup_subtitle_channel
        AppChannel.SCROBBLER -> null
    }

/**
 * One of the `NotificationManagerCompat.IMPORTANCE_*`, only the first time the channel is made, the
 * user's choice wins after that.
 */
val AppChannel.importance: Int
    get() = when (this) {
        AppChannel.PLAYBACK -> NotificationManagerCompat.IMPORTANCE_DEFAULT
        AppChannel.OTHER -> NotificationManagerCompat.IMPORTANCE_DEFAULT
        AppChannel.LOCAL_SCAN -> NotificationManagerCompat.IMPORTANCE_LOW
        AppChannel.SLEEP_TIMER -> NotificationManagerCompat.IMPORTANCE_LOW
        AppChannel.DOWNLOADS -> NotificationManagerCompat.IMPORTANCE_LOW
        AppChannel.PLAYLIST_IMPORT -> NotificationManagerCompat.IMPORTANCE_LOW
        AppChannel.BACKUP -> NotificationManagerCompat.IMPORTANCE_DEFAULT
        // No sound over the music
        AppChannel.SCROBBLER -> NotificationManagerCompat.IMPORTANCE_LOW
    }

/**
 * Whether its notifications never make a sound or vibrate, whatever the user sets the channel to,
 * see [notificationBuilder].
 */
val AppChannel.isSilent: Boolean
    get() = this == AppChannel.SLEEP_TIMER

/** Ids of channels merged into another, deleted so the system's settings stop listing them. */
private val REMOVED_CHANNEL_IDS = listOf("resume")

/** Makes every [AppChannel], or updates their names. Safe to call at every start. */
fun Context.createNotificationChannels() = with(NotificationManagerCompat.from(this)) {
    REMOVED_CHANNEL_IDS.forEach(::deleteNotificationChannel)
    createNotificationChannelsCompat(
        AppChannel.entries.map {
            NotificationChannelCompat.Builder(it.id, it.importance)
                .setName(getString(it.titleRes))
                .setDescription(it.descriptionRes?.let(::getString))
                .apply {
                    if (it.isSilent) {
                        setSound(null, null)
                        setVibrationEnabled(false)
                    }
                }
                .build()
        }
    )
}
