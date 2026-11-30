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

/**
 * A kind of system notification, which the user can turn off or silence on its own in the
 * system's settings. The media notification isn't one, Media3 makes its own channel. What a platform
 * knows of one (its id, texts and importance) is in that platform's code, see `NotificationChannels.kt`.
 */
enum class AppChannel {
    PLAYBACK,

    /**
     * One-off notices, not something that happens again and again like each backup. Also the
     * moment music starts in the background (the last queue from headphones or the system's media
     * controls, a downloaded song from its notification) until the media notification takes over,
     * posted silent.
     */
    OTHER,

    LOCAL_SCAN,

    /** It stays while the timer runs. Silent, the user may be asleep. */
    SLEEP_TIMER,

    /**
     * The songs being downloaded, downloaded and failed, each group with a notification per song,
     * see [DownloadNotifications].
     */
    DOWNLOADS,

    /**
     * What a playlist file import does, then how each playlist went, see
     * [PlaylistImportNotifications].
     */
    PLAYLIST_IMPORT,

    /**
     * How backups went, for every build: for now the patreon build's cloud backups (a weekly
     * upload that can't be made, a restore or delete from the Remote tab told while no screen
     * shows), later the local ones too.
     */
    BACKUP,

    /**
     * What there is to say about the scrobbler, which sends what the user listens to to a
     * listening history service, while no screen shows.
     */
    SCROBBLER;

    /** The id of a [Message]'s notification, a new one replaces the one already showing. */
    val notificationId: Int
        // Clear of Media3's media notification, 1001, LocalScanNotifications' 3000s, the
        // sleep timer's 4000, DownloadNotifications' 6000s, PlaylistImportNotifications' 7000s and
        // Discord's signed out notice, 8000
        get() = 2000 + ordinal
}
