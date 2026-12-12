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

import androidx.media3.common.MediaItem
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.constant.SyncMode
import me.knighthat.kreate3.preferences.Preference
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.LibrarySection
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.provider.youtube.youTubeSyncSetting
import me.knighthat.kreate3.source.youtube.CARD_ARTWORK
import me.knighthat.kreate3.source.youtube.artwork
import me.knighthat.kreate3.ui.component.origin
import me.knighthat.kreate3.ui.component.toLiveMediaItem

/*
 * The albums, artists and playlists of the user's library on each external source, fetched each
 * time they show and never stored. A source that is off, signed out or fails adds nothing, the
 * others still show. The OpenSubsonic server comes first, then Jellyfin, then YouTube.
 */

private const val TAG = "LiveLibrary"

/** Whether a source's albums, artists or playlists are fetched at all: some setting is on. */
fun albumsSynced(): Boolean =
    Preferences.OPEN_SUBSONIC_SYNC_ALBUMS.value != SyncMode.OFF ||
            Preferences.JELLYFIN_SYNC_ALBUMS.value != SyncMode.OFF ||
            LibrarySection.ALBUMS.youTubeSyncSetting.value

/** See [albumsSynced]. */
fun artistsSynced(): Boolean =
    Preferences.OPEN_SUBSONIC_SYNC_ARTISTS.value != SyncMode.OFF ||
            Preferences.JELLYFIN_SYNC_ARTISTS.value != SyncMode.OFF ||
            LibrarySection.ARTISTS.youTubeSyncSetting.value

/** See [albumsSynced]. */
fun playlistsSynced(): Boolean =
    Preferences.OPEN_SUBSONIC_SYNC_PLAYLISTS.value ||
            Preferences.JELLYFIN_SYNC_PLAYLISTS.value ||
            LibrarySection.PLAYLISTS.youTubeSyncSetting.value

/**
 * The albums saved on each source.
 *
 * @param jellyfin the Jellyfin server, `null` where its albums can't be used (Android Auto)
 */
suspend fun liveAlbums(
    openSubsonic: OpenSubsonicProvider,
    youTube: YouTubeProvider,
    jellyfin: JellyfinProvider? = null,
) = fetchEach(
    modeSection(Preferences.OPEN_SUBSONIC_SYNC_ALBUMS) { starredOnly ->
        openSubsonic.libraryAlbums(starredOnly)?.map {
            it.item.toLiveMediaItem(isBookmarked = it.starredAt != null)
        }
    },
    modeSection(Preferences.JELLYFIN_SYNC_ALBUMS) { favoritesOnly ->
        jellyfin?.libraryAlbums(favoritesOnly)?.map {
            it.item.toLiveMediaItem(isBookmarked = it.isFavorite)
        }
    },
    // Saved to the library is YouTube's bookmark
    youTubeSection(LibrarySection.ALBUMS) {
        youTube.libraryAlbums()?.map {
            it.toLiveMediaItem(youTube.artwork(it.thumbnail, CARD_ARTWORK), isBookmarked = true)
        }
    },
)

/**
 * The artists followed on each source.
 *
 * @param jellyfin the Jellyfin server, `null` where its artists can't be used (Android Auto)
 */
suspend fun liveArtists(
    openSubsonic: OpenSubsonicProvider,
    youTube: YouTubeProvider,
    jellyfin: JellyfinProvider? = null,
) = fetchEach(
    modeSection(Preferences.OPEN_SUBSONIC_SYNC_ARTISTS) { starredOnly ->
        openSubsonic.libraryArtists(starredOnly)?.map {
            it.item.toLiveMediaItem(isFollowed = it.starredAt != null)
        }
    },
    modeSection(Preferences.JELLYFIN_SYNC_ARTISTS) { favoritesOnly ->
        jellyfin?.libraryArtists(favoritesOnly)?.map {
            it.item.toLiveMediaItem(isFollowed = it.isFavorite)
        }
    },
    // A subscription is YouTube's follow
    youTubeSection(LibrarySection.ARTISTS) {
        youTube.libraryArtists()?.map {
            it.toLiveMediaItem(youTube.artwork(it.thumbnail, CARD_ARTWORK), isFollowed = true)
        }
    },
)

/** The playlists of the user on each source. */
suspend fun livePlaylists(
    openSubsonic: OpenSubsonicProvider,
    youTube: YouTubeProvider,
    jellyfin: JellyfinProvider? = null,
) = fetchEach(
    {
        if (Preferences.OPEN_SUBSONIC_SYNC_PLAYLISTS.value)
            openSubsonic.libraryPlaylists()?.map { it.toLiveMediaItem() }
        else
            null
    },
    {
        if (Preferences.JELLYFIN_SYNC_PLAYLISTS.value)
            jellyfin?.libraryPlaylists()?.map { it.toLiveMediaItem() }
        else
            null
    },
    youTubeSection(LibrarySection.PLAYLISTS) {
        youTube.libraryPlaylists()?.map {
            it.toLiveMediaItem(youTube.artwork(it.thumbnail, CARD_ARTWORK))
        }
    },
)

/**
 * [fetch], unless [setting] turns this part of the server's library off.
 *
 * @param fetch gets whether only the starred or favorite items show, [SyncMode.LIKED]
 */
private fun modeSection(
    setting: Preference<SyncMode>,
    fetch: suspend (starredOnly: Boolean) -> List<MediaItem>?,
): suspend () -> List<MediaItem>? = {
    when (setting.value) {
        SyncMode.OFF -> null
        SyncMode.LIKED -> fetch(true)
        SyncMode.ALL -> fetch(false)
    }
}

/** [fetch], unless [section] of the YouTube library is turned off. */
private fun youTubeSection(
    section: LibrarySection,
    fetch: suspend () -> List<MediaItem>?,
): suspend () -> List<MediaItem>? = { if (section.youTubeSyncSetting.value) fetch() else null }

/**
 * Every source at once, their items in the order of [sources], each item once. Called from a
 * screen, so the lists are built off the main thread: a large library takes long.
 *
 * @param sources each gives `null` while it is off or nobody is signed in
 */
private suspend fun fetchEach(
    vararg sources: suspend () -> List<MediaItem>?,
): List<MediaItem> = withContext(Dispatchers.Default) {
    sources.map { source ->
        async {
            try {
                source().orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't fetch a library" }
                emptyList()
            }
        }
    }.awaitAll().flatten().distinctBy { it.origin to it.mediaId }
}
