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

package me.knighthat.kreate3.download

import android.app.Notification
import androidx.media3.exoplayer.offline.Download

/** What [SongDownloads] tells the user while songs download. The app binds the one that does. */
interface DownloadNotifier {

    /**
     * The notification of the download service's foreground, after showing one for each of the
     * first [downloads].
     *
     * @param notMetRequirements what the downloads wait for, like Wi-Fi, see `Requirements`
     * @param waitingForBattery whether the downloads wait for the battery
     */
    fun downloading(
        downloads: List<Download>,
        notMetRequirements: Int,
        waitingForBattery: Boolean,
    ): Notification

    /** The song of [download] was saved. */
    fun downloaded(download: Download)

    /** The song of [download] couldn't be saved. */
    fun failed(download: Download)

    /** The song with [id] is queued to try again. */
    fun retrying(id: String)

    /** The song with [id] is no longer downloading, saved or failed. */
    fun removed(id: String)
}
