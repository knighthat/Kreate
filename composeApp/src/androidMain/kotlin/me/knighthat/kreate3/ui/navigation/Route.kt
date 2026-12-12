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

package me.knighthat.kreate3.ui.navigation

import android.os.Bundle
import androidx.annotation.DrawableRes
import androidx.media3.common.MediaItem
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import me.knighthat.kreate3.composeapp.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.screen_search_results_status_none_albums
import me.knighthat.kreate3.composeapp.resources.screen_search_results_status_none_artists
import me.knighthat.kreate3.composeapp.resources.screen_search_results_status_none_playlists
import me.knighthat.kreate3.composeapp.resources.screen_search_results_status_none_songs
import me.knighthat.kreate3.composeapp.resources.tab_albums
import me.knighthat.kreate3.composeapp.resources.tab_artists
import me.knighthat.kreate3.composeapp.resources.tab_playlists
import me.knighthat.kreate3.composeapp.resources.tab_songs
import me.knighthat.kreate3.composeapp.resources.unit_album
import me.knighthat.kreate3.composeapp.resources.unit_artist
import me.knighthat.kreate3.composeapp.resources.unit_playlist
import me.knighthat.kreate3.composeapp.resources.unit_song
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.youtube.YouTubeBrowse
import me.knighthat.kreate3.ui.component.origin
import me.knighthat.kreate3.ui.component.remoteId
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource

/**
 * Every screen the app can show. Entries on the back stack are instances of this.
 */
@Serializable
sealed interface Route : NavKey {

    /**
     * What the screen's ViewModel reads from its `SavedStateHandle`, see [routeViewModel].
     */
    val arguments: Bundle get() = Bundle.EMPTY

    /**
     * Which page this is: two routes with the same screen show the same page, see
     * [TopLevelBackStack.push]. The route itself unless it carries what is only shown while the
     * page loads, like the name and picture it was opened with.
     */
    val screen: Any get() = this
}

@Serializable
data object Songs : Route

@Serializable
data object Albums : Route

@Serializable
data object Artists : Route

@Serializable
data object Playlists : Route

@Serializable
data object Search : Route

/**
 * Makes a playlist, opened from the Playlists tab and the song menu. With [songId] of a song from
 * [songOrigin] the playlist starts with that song.
 */
@Serializable
data class CreatePlaylist(val songId: String? = null, val songOrigin: Origin? = null) : Route

/** The list of settings pages. */
@Serializable
data object Settings : Route

@Serializable
data object GeneralSettings : Route

/** Caches and downloads, the room they take and their sizes. */
@Serializable
data object DataSettings : Route

@Serializable
data object PlayerSettings : Route

/** Where a voice request searches, opened from [PlayerSettings]. */
@Serializable
data object VoiceSearchSettings : Route

@Serializable
data object UiSettings : Route

/** The app's theme, opened from [UiSettings]. */
@Serializable
data object ThemeSettings : Route

/** The color schemes of the presets theme, opened from [UiSettings]. */
@Serializable
data object ThemePresets : Route

/** The app's language, opened from [UiSettings]. */
@Serializable
data object LanguageSettings : Route

@Serializable
data object NetworkSettings : Route

/** The YouTube account, opened from [NetworkSettings]. */
@Serializable
data object YouTubeSettings : Route

/** The OpenSubsonic server, opened from [NetworkSettings]. */
@Serializable
data object OpenSubsonicSettings : Route

/** Discord's Rich Presence, opened from [NetworkSettings]. */
@Serializable
data object DiscordSettings : Route

/** Sending listens to ListenBrainz, opened from [NetworkSettings]. */
@Serializable
data object ListenBrainzSettings : Route

/** Scrobbling to Last.fm, opened from [NetworkSettings]; patreon build only. */
@Serializable
data object LastFmSettings : Route

/** The Patreon account and cloud backup, opened from [NetworkSettings]; patreon build only. */
@Serializable
data object PatreonSettings : Route

/** The OpenSubsonic server's credentials, opened from [OpenSubsonicSettings]. */
@Serializable
data object OpenSubsonicSignIn : Route

@Serializable
data object BackupSettings : Route

/** The app's version and license, the last of the settings pages. */
@Serializable
data object About : Route

/** The libraries the app is built with, opened from [About]. */
@Serializable
data object OpenSourceLicenses : Route

/** What the active profile has done and kept, opened from the profile button. */
@Serializable
data object Account : Route

/** The songs the profile played, opened from [Account]. */
@Serializable
data object History : Route

/** How the profile listens, opened from [Account]. */
@Serializable
data object Statistics : Route

/** How the profile listens to the song [songId], opened from [Statistics]. */
@Serializable
data class SongStatistics(val songId: String) : Route {

    override val arguments: Bundle get() = Bundle().apply { putString(ID, songId) }

    companion object {
        const val ID = "songId"
    }
}

/**
 * What MusicBrainz knows about the song [songId], opened from the song menu. [title], [artist]
 * and [durationMs] are what it is searched by, they come with the menu's song: one fetched live
 * isn't in the database.
 */
@Serializable
data class SongDetails(
    val songId: String,
    val title: String,
    val artist: String?,
    val durationMs: Long?,
) : Route {

    override val arguments: Bundle
        get() = Bundle().apply {
            putString(ID, songId)
            putString(TITLE, title)
            putString(ARTIST, artist)
            durationMs?.let { putLong(DURATION, it) }
        }

    companion object {
        const val ID = "songId"
        const val TITLE = "title"
        const val ARTIST = "artist"
        const val DURATION = "durationMs"
    }
}

/**
 * What MusicBrainz knows about the artist named [name], opened from an artist's page. The name is
 * what they are searched by.
 */
@Serializable
data class ArtistDetails(val name: String) : Route {

    override val arguments: Bundle get() = Bundle().apply { putString(NAME, name) }

    companion object {
        const val NAME = "artistName"
    }
}

/**
 * What MusicBrainz knows about the album called [title], opened from an album's menu. The title
 * and [artist] (the album's credit as a line, if it has one) are what it is searched by.
 */
@Serializable
data class AlbumDetails(val title: String, val artist: String?) : Route {

    override val arguments: Bundle
        get() = Bundle().apply {
            putString(TITLE, title)
            putString(ARTIST, artist)
        }

    companion object {
        const val TITLE = "albumTitle"
        const val ARTIST = "albumArtist"
    }
}

/** How the profile listens to the songs of the album [albumId], opened from [Statistics]. */
@Serializable
data class AlbumStatistics(val albumId: String) : Route {

    override val arguments: Bundle get() = Bundle().apply { putString(ID, albumId) }

    companion object {
        const val ID = "albumId"
    }
}

/** How the profile listens to the songs of the artist [artistId], opened from [Statistics]. */
@Serializable
data class ArtistStatistics(val artistId: String) : Route {

    override val arguments: Bundle get() = Bundle().apply { putString(ID, artistId) }

    companion object {
        const val ID = "artistId"
    }
}

/** The songs the profile liked, opened from [Account]. */
@Serializable
data object Liked : Route

/** The songs the profile disliked, opened from [Account]. */
@Serializable
data object Disliked : Route

/** The songs the profile downloaded to this device, opened from [Account]. */
@Serializable
data object Downloaded : Route

/** The songs the old app had downloaded, to pick which to download, opened from the dialog asking. */
@Serializable
data object LegacyDownloadsSelect : Route

/** The profile's downloads that aren't whole yet, opened from [Downloaded]. */
@Serializable
data object DownloadQueue : Route

/**
 * Where a proxy is and how to sign in to it, opened for an answer by [rememberRouteResult] under
 * [key]; the values themselves never go on the back stack, the password is one of them.
 */
@Serializable
data class ProxyEditor(val key: String) : Route

/** Google's sign in page, the session it leaves is kept for YouTube. */
@Serializable
data object YouTubeSignIn : Route

/**
 * What [origin] found for [query], by kind. The screen opens on the [tab] of one of them.
 */
@Serializable
data class SearchResults(val query: String, val origin: Origin, val tab: Tab) : Route {

    override val arguments: Bundle
        get() = Bundle().apply {
            putString(QUERY, query)
            putString(ORIGIN, origin.name)
        }

    companion object {
        const val QUERY = "query"
        const val ORIGIN = "origin"
    }
}

/**
 * An album of the device's library. Opened from a card or a row, the album's screen shows the
 * [name] and [picture] it had there until it has its own, the same for every album screen.
 *
 * @param picture the address of the picture as the card loaded it
 */
@Serializable
data class LocalAlbum(
    val id: String,
    val name: String? = null,
    val picture: String? = null,
) : Route {

    override val arguments: Bundle get() = openedArguments(ID, id, name, picture)

    override val screen: Any get() = copy(name = null, picture = null)

    companion object {
        const val ID = "albumId"
    }
}

/**
 * An artist of the device's library. Opened from a card or a row, the artist's screen shows the
 * [name] and [picture] it had there until it has its own, the same for every artist screen.
 *
 * @param picture the address of the picture as the card loaded it
 */
@Serializable
data class LocalArtist(
    val id: String,
    val name: String? = null,
    val picture: String? = null,
) : Route {

    override val arguments: Bundle get() = openedArguments(ID, id, name, picture)

    override val screen: Any get() = copy(name = null, picture = null)

    companion object {
        const val ID = "artistId"
    }
}

/** The argument with the name an artist or album was shown with where it was opened. */
const val OPENED_NAME = "openedName"

/** The argument with the address of the picture an artist or album was shown with there. */
const val OPENED_PICTURE = "openedPicture"

/** What the screen of an artist or album reads: its id under [idKey], and what it was shown with. */
private fun openedArguments(idKey: String, id: String, name: String?, picture: String?): Bundle =
    Bundle().apply {
        putString(idKey, id)
        putString(OPENED_NAME, name)
        putString(OPENED_PICTURE, picture)
    }

@Serializable
data class LocalPlaylist(val id: Long) : Route {

    override val arguments: Bundle get() = Bundle().apply { putLong(ID, id) }

    companion object {
        const val ID = "playlistId"
    }
}

/** Changes the name, picture and pin of a playlist of this device, opened from its page. */
@Serializable
data class EditPlaylist(val id: Long) : Route {

    override val arguments: Bundle get() = Bundle().apply { putLong(LocalPlaylist.ID, id) }
}

/**
 * The screens that change what the user keeps about a song, an album or an artist: title (name),
 * artists and picture. [id] is the item's id at its [origin]; a remote item that isn't stored yet
 * is fetched from its source when the screen opens and stored once the changes are applied.
 */
@Serializable
sealed interface EditItem : Route {
    val id: String
    val origin: Origin

    override val arguments: Bundle
        get() = Bundle().apply {
            putString(EDIT_ITEM_ID, id)
            putString(EDIT_ITEM_ORIGIN, origin.name)
        }
}

/** The arguments of an [EditItem]: the item's id and its [Origin]'s name. */
const val EDIT_ITEM_ID = "editItemId"
const val EDIT_ITEM_ORIGIN = "editItemOrigin"

@Serializable
data class EditSong(override val id: String, override val origin: Origin) : EditItem

@Serializable
data class EditAlbum(override val id: String, override val origin: Origin) : EditItem

@Serializable
data class EditArtist(override val id: String, override val origin: Origin) : EditItem

/**
 * Changes the name, description and visibility of a playlist of YouTube Music or of the
 * OpenSubsonic server that the user may change; sent to the source when applied.
 */
@Serializable
data class EditOnlinePlaylist(override val id: String, override val origin: Origin) : EditItem

/**
 * An album of the OpenSubsonic server, fetched when it opens and never stored. Its screen reads
 * the album id from the same argument as [LocalAlbum].
 */
@Serializable
data class OpenSubsonicAlbum(
    val id: String,
    val name: String? = null,
    val picture: String? = null,
) : Route {

    override val arguments: Bundle get() = openedArguments(LocalAlbum.ID, id, name, picture)

    override val screen: Any get() = copy(name = null, picture = null)
}

/** The Jellyfin server: whether it is used, where it is and how to reach it. */
@Serializable
data object JellyfinSettings : Route

/** The Jellyfin server's address and sign in, opened from [JellyfinSettings]. */
@Serializable
data object JellyfinSignIn : Route

/**
 * An album of the Jellyfin server, fetched when it opens and never stored.
 */
@Serializable
data class JellyfinAlbum(
    val id: String,
    val name: String? = null,
    val picture: String? = null,
) : Route {

    override val arguments: Bundle get() = openedArguments(LocalAlbum.ID, id, name, picture)

    override val screen: Any get() = copy(name = null, picture = null)
}

/**
 * A playlist of the Jellyfin server, fetched when it opens and never stored.
 */
@Serializable
data class JellyfinPlaylist(
    val id: String,
    val name: String? = null,
    val picture: String? = null,
) : Route {

    override val arguments: Bundle get() = openedArguments(ID, id, name, picture)

    override val screen: Any get() = copy(name = null, picture = null)

    companion object {
        const val ID = "jellyfinPlaylistId"
    }
}

/**
 * An artist of the Jellyfin server, fetched when they open and never stored.
 */
@Serializable
data class JellyfinArtist(
    val id: String,
    val name: String? = null,
    val picture: String? = null,
) : Route {

    override val arguments: Bundle get() = openedArguments(LocalArtist.ID, id, name, picture)

    override val screen: Any get() = copy(name = null, picture = null)
}

/**
 * An artist of the OpenSubsonic server, fetched when they open and never stored.
 */
@Serializable
data class OpenSubsonicArtist(
    val id: String,
    val name: String? = null,
    val picture: String? = null,
) : Route {

    override val arguments: Bundle get() = openedArguments(LocalArtist.ID, id, name, picture)

    override val screen: Any get() = copy(name = null, picture = null)
}

/**
 * Every song of the OpenSubsonic artist [id] named [name], fetched when they open and never stored.
 *
 * @param picture the address of the artist's picture as their screen had it
 */
@Serializable
data class OpenSubsonicArtistSongs(
    val id: String,
    val name: String?,
    val picture: String? = null,
) : Route {

    override val arguments: Bundle
        get() = Bundle().apply {
            putString(LocalArtist.ID, id)
            putString(NAME, name)
            putString(OPENED_PICTURE, picture)
        }

    override val screen: Any get() = copy(picture = null)

    companion object {
        const val NAME = "artistName"
    }
}

/**
 * A playlist of the OpenSubsonic server by its id there, fetched when it opens and never stored.
 * It shows [name] and [picture], from where it was opened, until it has its own.
 */
@Serializable
data class OpenSubsonicPlaylist(
    val id: String,
    val name: String? = null,
    val picture: String? = null,
) : Route {

    override val arguments: Bundle get() = openedArguments(ID, id, name, picture)

    override val screen: Any get() = copy(name = null, picture = null)

    companion object {
        const val ID = "remotePlaylistId"
    }
}

/**
 * An album of YouTube, fetched when it opens and never stored. Its screen reads the album id from
 * the same argument as [LocalAlbum].
 */
@Serializable
data class YouTubeAlbum(
    val id: String,
    val name: String? = null,
    val picture: String? = null,
) : Route {

    override val arguments: Bundle get() = openedArguments(LocalAlbum.ID, id, name, picture)

    override val screen: Any get() = copy(name = null, picture = null)
}

/**
 * An artist of YouTube, fetched when they open and never stored.
 */
@Serializable
data class YouTubeArtist(
    val id: String,
    val name: String? = null,
    val picture: String? = null,
) : Route {

    override val arguments: Bundle get() = openedArguments(LocalArtist.ID, id, name, picture)

    override val screen: Any get() = copy(name = null, picture = null)
}

/**
 * A playlist of YouTube by its id there, fetched when it opens and never stored. It shows [name]
 * and [picture], from where it was opened, until it has its own.
 */
@Serializable
data class YouTubePlaylist(
    val id: String,
    val name: String? = null,
    val picture: String? = null,
) : Route {

    override val arguments: Bundle get() = openedArguments(ID, id, name, picture)

    override val screen: Any get() = copy(name = null, picture = null)

    companion object {
        const val ID = "remotePlaylistId"
    }
}

/**
 * Every item of a row of YouTube titled [title], like all the singles of an artist, from the page
 * [browseId] with [params]. Fetched as it scrolls and never stored.
 */
@Serializable
data class YouTubeMore(val title: String, val browseId: String, val params: String?) : Route {

    override val arguments: Bundle
        get() = Bundle().apply {
            putString(TITLE, title)
            putString(BROWSE_ID, browseId)
            putString(PARAMS, params)
        }

    companion object {
        const val TITLE = "title"
        const val BROWSE_ID = "browseId"
        const val PARAMS = "params"
    }
}

/**
 * The screen with every item of a YouTube row titled [title]. A row whose items are a playlist,
 * like an artist's videos, opens that playlist.
 */
fun youTubeMoreRoute(title: String, more: YouTubeBrowse): Route =
    if (more.browseId.startsWith(PLAYLIST_PREFIX)) {
        YouTubePlaylist(
            more.browseId.removePrefix(
                PLAYLIST_PREFIX
            )
        )
    } else {
        YouTubeMore(title, more.browseId, more.params)
    }

/** Browse id of a YouTube playlist is this followed by the playlist's id. */
private const val PLAYLIST_PREFIX = "VL"

/**
 * The screen of an album, by where it comes from.
 */
fun albumRoute(item: MediaItem): Route {
    val name = item.mediaMetadata.title?.toString()
    val picture = item.mediaMetadata.artworkUri?.toString()
    return when (item.origin) {
        Origin.OPEN_SUBSONIC -> OpenSubsonicAlbum(item.mediaId, name, picture)
        Origin.JELLYFIN -> JellyfinAlbum(item.mediaId, name, picture)
        Origin.YOUTUBE -> YouTubeAlbum(item.mediaId, name, picture)
        else -> LocalAlbum(item.mediaId, name, picture)
    }
}

/** The screen of the album [id] of [origin], like the album of a song. */
fun albumRoute(origin: Origin?, id: String): Route = when (origin) {
    Origin.OPEN_SUBSONIC -> OpenSubsonicAlbum(id)
    Origin.JELLYFIN -> JellyfinAlbum(id)
    Origin.YOUTUBE -> YouTubeAlbum(id)
    else -> LocalAlbum(id)
}

/**
 * The screen of an artist, by where they come from. It shows the name and picture of [item] until
 * it has its own.
 */
fun artistRoute(item: MediaItem): Route {
    val name = item.mediaMetadata.title?.toString()
    val picture = item.mediaMetadata.artworkUri?.toString()
    return when (item.origin) {
        Origin.OPEN_SUBSONIC -> OpenSubsonicArtist(item.mediaId, name, picture)
        Origin.JELLYFIN -> JellyfinArtist(item.mediaId, name, picture)
        Origin.YOUTUBE -> YouTubeArtist(item.mediaId, name, picture)
        else -> LocalArtist(item.mediaId, name, picture)
    }
}

/** The screen of the artist [id] of [origin], like an artist of a song. */
fun artistRoute(origin: Origin?, id: String): Route = when (origin) {
    Origin.OPEN_SUBSONIC -> OpenSubsonicArtist(id)
    Origin.JELLYFIN -> JellyfinArtist(id)
    Origin.YOUTUBE -> YouTubeArtist(id)
    else -> LocalArtist(id)
}

/**
 * The screen of a playlist, by where it comes from. A playlist of an external source opens by its
 * id there, showing the name and picture of [item] until it has its own.
 */
fun playlistRoute(item: MediaItem): Route {
    val name = item.mediaMetadata.title?.toString()
    val picture = item.mediaMetadata.artworkUri?.toString()
    return when (item.origin) {
        Origin.OPEN_SUBSONIC -> OpenSubsonicPlaylist(item.remoteId ?: item.mediaId, name, picture)
        Origin.JELLYFIN -> JellyfinPlaylist(item.remoteId ?: item.mediaId, name, picture)
        Origin.YOUTUBE -> YouTubePlaylist(item.remoteId ?: item.mediaId, name, picture)
        else -> LocalPlaylist(item.mediaId.toLong())
    }
}

/**
 * The screen of an item of a [tab], `null` for a song which has none.
 */
fun itemRoute(tab: Tab, item: MediaItem): Route? = when (tab) {
    Tab.SONGS -> null
    Tab.ALBUMS -> albumRoute(item)
    Tab.ARTISTS -> artistRoute(item)
    Tab.PLAYLISTS -> playlistRoute(item)
}

/**
 * The destinations that share the library bottom bar, in the order they appear on it.
 */
enum class Tab(
    val route: Route,
    val title: StringResource,
    val noun: PluralStringResource,
    val noResults: StringResource,
    @param:DrawableRes val icon: Int,
) {
    SONGS(
        Songs, Res.string.tab_songs, Res.plurals.unit_song,
        Res.string.screen_search_results_status_none_songs, R.drawable.music_note
    ),
    ALBUMS(
        Albums, Res.string.tab_albums, Res.plurals.unit_album,
        Res.string.screen_search_results_status_none_albums, R.drawable.album
    ),
    ARTISTS(
        Artists, Res.string.tab_artists, Res.plurals.unit_artist,
        Res.string.screen_search_results_status_none_artists, R.drawable.mic
    ),
    PLAYLISTS(
        Playlists, Res.string.tab_playlists, Res.plurals.unit_playlist,
        Res.string.screen_search_results_status_none_playlists, R.drawable.queue_music
    );

    companion object {

        /** The tab that owns [route], or `null` for screens outside the library. */
        fun of(route: Route?): Tab? = entries.firstOrNull { it.route == route }
    }
}

/**
 * A font the user picked, shown in sample text for an answer (Save keeps it), opened by
 * [rememberRouteResult] under [key]; the file itself never goes on the back stack.
 */
@Serializable
data class FontPreview(val key: String) : Route
