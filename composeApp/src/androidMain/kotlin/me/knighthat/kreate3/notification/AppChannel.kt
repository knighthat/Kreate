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
 * A kind of system notification, which the user can turn off or silence on its own in the
 * system's settings. The media notification isn't one, Media3 makes its own channel.
 *
 * Renaming [id] makes a new channel and leaves the old one, with its settings, behind.
 *
 * @param importance one of the `NotificationManagerCompat.IMPORTANCE_*`, only the first time
 * the channel is made, the user's choice wins after that
 * @param isSilent whether its notifications never make a sound or vibrate, whatever the user
 * sets the channel to, see [notificationBuilder]
 */
enum class AppChannel(
    val id: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
    val importance: Int,
    val isSilent: Boolean = false,
) {
    PLAYBACK(
        id = "playback",
        titleRes = R.string.notification_playback_title_channel,
        descriptionRes = R.string.notification_playback_subtitle_channel,
        importance = NotificationManagerCompat.IMPORTANCE_DEFAULT,
    ),

    /**
     * One-off notices, not something that happens again and again like each backup. Also the
     * moment music starts in the background (the last queue from headphones or the system's media
     * controls, a downloaded song from its notification) until the media notification takes over,
     * posted silent.
     */
    OTHER(
        id = "other",
        titleRes = R.string.notification_other_title_channel,
        descriptionRes = R.string.notification_other_subtitle_channel,
        importance = NotificationManagerCompat.IMPORTANCE_DEFAULT,
    ),

    LOCAL_SCAN(
        id = "local_scan",
        titleRes = R.string.notification_local_scan_title_channel,
        descriptionRes = R.string.notification_local_scan_subtitle_channel,
        importance = NotificationManagerCompat.IMPORTANCE_LOW,
    ),

    /** It stays while the timer runs. Silent, the user may be asleep. */
    SLEEP_TIMER(
        id = "sleep_timer",
        titleRes = R.string.notification_sleep_timer_title_channel,
        descriptionRes = R.string.notification_sleep_timer_subtitle_channel,
        importance = NotificationManagerCompat.IMPORTANCE_LOW,
        isSilent = true,
    ),

    /**
     * The songs being downloaded, downloaded and failed, each group with a notification per song,
     * see [DownloadNotifications].
     */
    DOWNLOADS(
        id = "downloads",
        titleRes = R.string.notification_downloads_title_channel,
        descriptionRes = R.string.notification_downloads_subtitle_channel,
        importance = NotificationManagerCompat.IMPORTANCE_LOW,
    ),

    /**
     * What a playlist file import does, then how each playlist went, see
     * [PlaylistImportNotifications].
     */
    PLAYLIST_IMPORT(
        id = "playlist_import",
        titleRes = R.string.notification_playlist_import_title_channel,
        descriptionRes = R.string.notification_playlist_import_subtitle_channel,
        importance = NotificationManagerCompat.IMPORTANCE_LOW,
    ),

    /**
     * How backups went, for every build: for now the patreon build's cloud backups (a weekly
     * upload that can't be made, a restore or delete from the Remote tab told while no screen
     * shows), later the local ones too.
     */
    BACKUP(
        id = "backup",
        titleRes = R.string.notification_backup_title_channel,
        descriptionRes = R.string.notification_backup_subtitle_channel,
        importance = NotificationManagerCompat.IMPORTANCE_DEFAULT,
    );

    /** The id of a [Message]'s notification, a new one replaces the one already showing. */
    val notificationId: Int
        // Clear of Media3's media notification, 1001, LocalScanNotifications' 3000s, the
        // sleep timer's 4000, DownloadNotifications' 6000s, PlaylistImportNotifications' 7000s and
        // Discord's signed out notice, 8000
        get() = 2000 + ordinal
}

/** Ids of channels merged into another, deleted so the system's settings stop listing them. */
private val REMOVED_CHANNEL_IDS = listOf("resume")

/** Makes every [AppChannel], or updates their names. Safe to call at every start. */
fun Context.createNotificationChannels() = with(NotificationManagerCompat.from(this)) {
    REMOVED_CHANNEL_IDS.forEach(::deleteNotificationChannel)
    createNotificationChannelsCompat(
        AppChannel.entries.map {
            NotificationChannelCompat.Builder(it.id, it.importance)
                .setName(getString(it.titleRes))
                .setDescription(getString(it.descriptionRes))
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
