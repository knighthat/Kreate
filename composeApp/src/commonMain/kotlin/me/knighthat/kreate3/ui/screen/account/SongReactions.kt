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

package me.knighthat.kreate3.ui.screen.account

import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.snackbar_this_song
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.jellyfin.JellyfinLibrary
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicLibrary
import me.knighthat.kreate3.provider.opensubsonic.ServerException
import me.knighthat.kreate3.provider.youtube.YouTubeException
import me.knighthat.kreate3.provider.youtube.YouTubeLibrary
import me.knighthat.kreate3.ui.component.UiText
import me.knighthat.kreate3.ui.component.sourceName
import me.knighthat.kreate3.ui.screen.detail.itemName
import me.knighthat.kreate3.ui.screen.detail.serverFailure
import me.knighthat.kreate3.ui.screen.detail.youTubeFailure
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Instant

private const val TAG = "SongReactions"

/**
 * Changes the reaction to [songId] to what [change] makes of its `likedAt`, at its source too,
 * like the song menu does. A source that doesn't take it gets the reaction put back. [asked] is
 * the text for when the song can't be saved, "Couldn't remove the dislike from …".
 *
 * @return what to say when it failed, `null` once it's done
 */
suspend fun reactToSong(
    songRepository: UserSongRepository,
    openSubsonicLibrary: OpenSubsonicLibrary,
    jellyfinLibrary: JellyfinLibrary,
    youTubeLibrary: YouTubeLibrary,
    songId: String,
    origin: Origin,
    name: String?,
    asked: StringResource,
    change: (Instant?) -> Instant?,
): UiText? {
    val song = itemName(name, Res.string.snackbar_this_song)
    return try {
        when (origin) {
            Origin.OPEN_SUBSONIC -> openSubsonicLibrary.react(songId, change)
            Origin.JELLYFIN -> jellyfinLibrary.react(songId, change)
            Origin.YOUTUBE -> youTubeLibrary.react(songId, change)
            else -> songRepository.update(songId) { it.copy(likedAt = change(it.likedAt)) }
        }
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: ServerException) {
        e.serverFailure(song, sourceName(origin))
    } catch (e: YouTubeException) {
        e.youTubeFailure(song)
    } catch (e: Exception) {
        Logger.w(e, TAG) { "Couldn't change the reaction to $songId" }
        UiText.Res(asked, song)
    }
}
