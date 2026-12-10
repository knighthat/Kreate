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
package me.knighthat.kreate3.provider.youtube

import com.eygraber.uri.Uri
import me.knighthat.kreate3.database.model.Album
import me.knighthat.kreate3.database.model.Artist
import me.knighthat.kreate3.database.model.SongFormat
import me.knighthat.kreate3.database.model.UserPlaylist
import me.knighthat.kreate3.database.repository.RemoteSong
import kotlin.time.Instant

/**
 * A page of YouTube Music that isn't one of the kinds this provider knows, like the list behind
 * "See all". Open it with [YouTubeProvider.browse].
 */
data class YouTubeBrowse(val browseId: String, val params: String? = null)

/**
 * A part of a longer list.
 *
 * @property continuation hands out the next part to the method that gave this one, `null` when
 * this is the last part. It is only good for a while, don't keep it.
 * @property background address of a wide picture (16:9) the page comes with, only the first page of
 * [YouTubeProvider.home] has one, `null` for any other page
 */
data class YouTubePage<T>(
    val items: List<T>,
    val continuation: String?,
    val background: String? = null,
)

/**
 * Anything a list of YouTube Music can hold. A song is a [RemoteSong] that is never starred,
 * nobody is signed in.
 */
sealed interface YouTubeItem {

    /**
     * @property isVideo whether it is a music video or any other video instead of a song
     * published as audio
     * @property setVideoId what names this place in a playlist, see [YouTubePlaylistEntry]; only
     * on the rows of a playlist's page
     */
    data class SongItem(
        val song: RemoteSong,
        val isVideo: Boolean = false,
        val setVideoId: String? = null,
    ) : YouTubeItem

    data class AlbumItem(val album: Album) : YouTubeItem

    data class ArtistItem(val artist: Artist) : YouTubeItem

    /** Its id on YouTube is [UserPlaylist.remoteId], it isn't saved. */
    data class PlaylistItem(val playlist: UserPlaylist) : YouTubeItem
}

/** What YouTube has for one song id asked with [YouTubeProvider.lookUpSongs]. */
sealed interface SongLookup {

    /** YouTube plays it: [song] holds its current details. */
    data class Found(val song: RemoteSong) : SongLookup

    /**
     * YouTube knows the id but doesn't play it: taken down, published again under another id, or
     * blocked in the region. The answer says "[Video blocked in country]" for all of them.
     */
    data object Unplayable : SongLookup
}

/**
 * A row of items with a title, like "Quick picks" on the home page or "Singles & EPs" of an artist.
 *
 * @property strapline small text above the title, like "MORE FROM"
 * @property more the page with every item of the row, `null` when the row already holds all of them
 */
data class YouTubeSection(
    val title: String?,
    val items: List<YouTubeItem>,
    val strapline: String? = null,
    val more: YouTubeBrowse? = null,
)

/**
 * Kinds of items [YouTubeProvider.search] can be limited to.
 */
enum class YouTubeSearchFilter(internal val params: String) {
    SONGS("EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"),
    VIDEOS("EgWKAQIQAWoKEAkQChAFEAMQBA%3D%3D"),
    ALBUMS("EgWKAQIYAWoKEAkQAxAEEAkQBQ%3D%3D"),
    ARTISTS("EgWKAQIgAWoKEAkQAxAEEAkQBQ%3D%3D"),

    /** Playlists made by YouTube Music. */
    FEATURED_PLAYLISTS("EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ%3D"),

    /** Playlists made by users. */
    COMMUNITY_PLAYLISTS("EgeKAQQoAEABagwQDhAKEAMQBRAJEAQ%3D"),
}

/** What the user thinks of a song on YouTube, see [YouTubeProvider.rate]. */
enum class LikeStatus { LIKE, DISLIKE, INDIFFERENT }

/**
 * What YouTube Music suggests for a search being typed.
 *
 * @property queries whole searches that start like the text typed
 * @property items items it matched already
 */
data class YouTubeSuggestions(val queries: List<String>, val items: List<YouTubeItem>)

/**
 * @property songs the songs in the album's order, each with the album and its artists
 * @property playlistId id of the playlist that holds the album's songs, its radio is
 * [YouTubeProvider.upNext] of it
 * @property sections rows shown below the songs, like "Other versions"
 * @property saved whether the album is in the user's library, only meaningful for a page asked
 * in the session. [YouTubeProvider.saveAlbum] saves it by [playlistId].
 */
data class YouTubeAlbumPage(
    val album: Album,
    val artists: List<Artist>,
    val songs: List<RemoteSong>,
    val playlistId: String?,
    val description: String?,
    val sections: List<YouTubeSection>,
    val saved: Boolean = false,
)

/**
 * @property topSongs the artist's most played songs, a few of them
 * @property songsPlaylistId id of the playlist with every song of the artist, open it with
 * [YouTubeProvider.playlistPage]
 * @property sections rows of the page, like "Albums", "Singles & EPs" and "Fans might also like".
 * Albums with no artist named on them are given the artist.
 * @property channelId the channel subscribed to with [YouTubeProvider.subscribe], which may not be
 * the artist's id, `null` when the page has no subscribe button
 * @property subscribed whether the user is subscribed to [channelId], only meaningful for a page
 * asked in the session
 * @property audience how many listen to them a month, as YouTube words it in the page's language,
 * like "75.1M monthly audience", `null` when the page doesn't say
 */
data class YouTubeArtistPage(
    val artist: Artist,
    val description: String?,
    val topSongs: List<RemoteSong>,
    val songsPlaylistId: String?,
    val sections: List<YouTubeSection>,
    val channelId: String? = null,
    val subscribed: Boolean = false,
    val audience: String? = null,
)

/**
 * @property author who made the playlist, like "YouTube Music"
 * @property summary the views, how many songs and how long, as YouTube words it in the page's
 * language, like "68 views • 35 tracks • 1 hour, 8 minutes" (a made playlist has no views),
 * `null` when the page doesn't say
 * @property entries the first places of the playlist, in its order
 * @property continuation gives the next songs to [YouTubeProvider.playlistSongs], `null` when
 * [entries] are all of them
 * @property saved whether the playlist is in the user's library, only meaningful for a page asked
 * in the session; `null` when the page has no library button, like the user's own playlists
 * @property editable whether the signed in user may change or delete the playlist: YouTube gives
 * the page its editing header only to the owner
 * @property privacy who can see the playlist, `null` when the page doesn't say, which it does only
 * to the owner
 */
data class YouTubePlaylistPage(
    val playlist: UserPlaylist,
    val author: String?,
    val description: String?,
    val entries: List<YouTubePlaylistEntry>,
    val continuation: String?,
    val summary: String? = null,
    val saved: Boolean? = null,
    val editable: Boolean = false,
    val privacy: PlaylistPrivacy? = null,
    /** What the page's "Shuffle play" plays, in an order YouTube picks; `null` when it has none. */
    val shuffle: YouTubeQueueStart? = null,
) {

    /** The songs of [entries]. */
    val songs: List<RemoteSong> get() = entries.map { it.song }
}

/**
 * Where YouTube Music starts a queue, like a playlist's "Shuffle play": the songs come from
 * [YouTubeProvider.queue] part after part, in the order YouTube gives.
 *
 * @property params YouTube's own words for how to play it, like shuffled
 * @property videoId the song it starts with, `null` for the list's choice
 */
data class YouTubeQueueStart(
    val playlistId: String,
    val params: String? = null,
    val videoId: String? = null,
)

/**
 * A place in a playlist.
 *
 * @property setVideoId what names the place: a song a playlist holds twice has one each, and
 * changes to the playlist are sent by it. `null` when YouTube didn't give it.
 */
data class YouTubePlaylistEntry(val song: RemoteSong, val setVideoId: String?)

/**
 * @property text the lyrics, without timing
 * @property credit who provides the lyrics, like "Source: Musixmatch", which should be shown
 * with them
 */
data class YouTubeLyrics(val text: String, val credit: String?)

/**
 * The account of the user signed in to YouTube.
 *
 * @property handle the `@name` of their channel, `null` when they have none
 */
data class YouTubeAccount(val name: String, val handle: String?, val photo: Uri?)

/**
 * A channel of the signed in user's Google account, which they can act as on YouTube.
 *
 * @property pageId what requests send to act as the channel, `null` for the account's own channel
 * @property isSelected whether YouTube says it is the one in use
 */
data class YouTubeChannel(
    val name: String,
    val handle: String?,
    val photo: Uri?,
    val pageId: String?,
    val isSelected: Boolean,
)

/**
 * Audio of a song to play.
 *
 * @property url the address to stream it from. It only works for the address the request came
 * from and until [expiresAt], ask again instead of keeping it.
 * @property headers to send with every request for [url]
 * @property mimeType like `audio/webm; codecs="opus"`, `null` when YouTube didn't say
 * @property bitrate in bits per second, `null` when YouTube didn't say
 * @property contentLength size in bytes, `null` when YouTube didn't say
 * @property loudnessDb how much louder than YouTube's reference loudness the song is, negative
 * when it is quieter, `null` when YouTube didn't say
 * @property rangeSize when not `null`, [url] only answers requests for a range of bytes, of at
 * most this many each
 * @property client the client that found it, like `VISIONOS_0_1__nopo`. When YouTube refuses
 * [url], ask again with it in `refused`.
 * @property itag YouTube's id of the format, like `251` for Opus in WebM
 * @property sabr how to read a song YouTube sends in parts, [url] is no address then
 */
data class YouTubeStream(
    val url: String,
    val headers: Map<String, String>,
    val mimeType: String?,
    val bitrate: Int?,
    val contentLength: Long?,
    val loudnessDb: Double?,
    val expiresAt: Instant?,
    val rangeSize: Long?,
    val client: String,
    val itag: Int,
    val sabr: SabrSource? = null,
) {

    /**
     * The format to store for [songId], tagged with [itag]. [loudnessDb] is already relative to
     * the reference loudness of a gain.
     */
    fun toSongFormat(songId: String): SongFormat = SongFormat(
        songId = songId,
        tag = itag.toString(),
        mimetype = mimeType ?: "audio/*",
        bitrate = bitrate,
        length = contentLength,
        gain = loudnessDb?.toFloat(),
    )
}

/** Who can see a playlist on YouTube; the names are what the API takes. */
enum class PlaylistPrivacy {
    /** Anyone can find it. */
    PUBLIC,

    /** Anyone with the link can see it. */
    UNLISTED,

    /** Only its owner. */
    PRIVATE,
}

/** How a result's title is to a song's, by [YouTubeProvider.replacementOf], closest first. */
internal enum class TitleMatch(val text: String) {
    /** The same text. */
    AS_WRITTEN("as written"),

    /** The same words, folded. */
    FOLDED("the same folded"),

    /** Holds the song's words in order, like "Megalovania (feat. ThunderScott)". */
    HOLDING("holding it"),

    /** Shares at least half of the shorter title's words. */
    SHARING("sharing words"),
}
