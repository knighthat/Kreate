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

package me.knighthat.kreate3.source

import me.knighthat.kreate3.database.repository.RemoteSong
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.youtube.YouTubeProvider

/**
 * What [origin] has now about the song [songId], to store it, see
 * `RemoteCatalogRepository.savePlayedSong`.
 *
 * @return `null` when the source doesn't know the song, or for a song of the device
 */
suspend fun songDetails(
    origin: Origin,
    songId: String,
    youTube: YouTubeProvider,
    openSubsonic: OpenSubsonicProvider,
    jellyfin: JellyfinProvider,
): RemoteSong? = when (origin) {
    Origin.YOUTUBE -> youTube.songDetails(songId)
    Origin.OPEN_SUBSONIC -> openSubsonic.songDetails(songId)
    Origin.JELLYFIN -> jellyfin.songDetails(songId)
    Origin.LOCAL -> null
}
