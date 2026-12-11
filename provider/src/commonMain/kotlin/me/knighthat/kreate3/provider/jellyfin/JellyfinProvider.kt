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

package me.knighthat.kreate3.provider.jellyfin

import com.eygraber.uri.Uri
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.database.model.Album
import me.knighthat.kreate3.database.model.Artist
import me.knighthat.kreate3.database.model.Song
import me.knighthat.kreate3.database.model.SongFormat
import me.knighthat.kreate3.database.model.UserPlaylist
import me.knighthat.kreate3.database.repository.RemoteSong
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.Provider
import me.knighthat.kreate3.provider.SearchResults
import me.knighthat.kreate3.provider.StreamClient
import me.knighthat.kreate3.provider.isTlsFailure
import me.knighthat.kreate3.provider.opensubsonic.CertificateChangedException
import me.knighthat.kreate3.provider.opensubsonic.CertificatePin
import me.knighthat.kreate3.provider.opensubsonic.SelfSignedCertificate
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.provider.opensubsonic.ServerException
import me.knighthat.kreate3.provider.opensubsonic.ServerInfo
import me.knighthat.kreate3.provider.opensubsonic.UntrustedSelfSignedException
import kotlin.time.Instant

/**
 * One page of a list.
 *
 * @property listed how many items the server sent
 * @property total how many it has
 */
data class JellyfinList<T>(val items: List<T>, val listed: Int, val total: Int)

/** An [item] of the server and whether the user marked it as a favorite. */
data class Favorited<T>(val item: T, val isFavorite: Boolean)

/**
 * The Jellyfin server of the active profile as a [Provider]. Everything answers empty while it is
 * off or signed out. A request the server can't or won't answer throws [JellyfinException].
 */
class JellyfinProvider(
    private val client: JellyfinClient,
    private val settings: JellyfinSettings,
    private val streamClientOf: suspend () -> StreamClient = { error("No client to stream with") },
) : Provider {

    override val origin = Origin.JELLYFIN

    /** Address of the server, `null` while off or not set. */
    val serverUrl: String?
        get() = client.serverUrl

    /** What the player reads [playbackUri] with: the server's proxy and trusted certificate. */
    suspend fun streamClient(): StreamClient = streamClientOf()

    suspend fun findSongs(
        search: String? = null,
        albumId: String? = null,
        artistId: String? = null,
        ids: List<String> = emptyList(),
        offset: Int = 0,
        limit: Int? = null,
    ): JellyfinList<RemoteSong> {
        val page = client.items(
            JellyfinType.SONG,
            search = search,
            albumId = albumId,
            artistId = artistId,
            ids = ids,
            offset = offset,
            limit = limit,
        )

        return list(page) { it.toRemoteSong(client::imageUrl) }
    }

    /**
     * The songs the user marked as favorites, all of them.
     *
     * @return `null` while the server is off or signed out
     * @throws JellyfinException
     */
    suspend fun favoriteSongs(): List<RemoteSong>? {
        val page = client.items(JellyfinType.SONG, favoritesOnly = true) ?: return null
        return page.items.map { it.toRemoteSong(client::imageUrl) }
    }

    /**
     * Marks [songId] as a favorite on the server, or takes the mark away. The API has no dislike,
     * a favorite is all the server keeps of what the user thinks of a song.
     *
     * @return `false` while the server is off or signed out, nothing is sent then
     * @throws JellyfinException
     */
    suspend fun setFavorite(songId: String, favorite: Boolean): Boolean =
        client.setFavorite(songId, favorite)

    /**
     * The albums of the library, only the favorites when [favoritesOnly], all of them.
     *
     * @return `null` while the server is off or signed out
     * @throws JellyfinException
     */
    suspend fun libraryAlbums(favoritesOnly: Boolean): List<Favorited<Album>>? {
        val page = client.items(JellyfinType.ALBUM, favoritesOnly = favoritesOnly) ?: return null
        return page.items.map { Favorited(it.toAlbum(client::imageUrl), it.isFavorite) }
    }

    /**
     * The artists who have albums, only the favorites when [favoritesOnly], all of them.
     *
     * @return `null` while the server is off or signed out
     * @throws JellyfinException
     */
    suspend fun libraryArtists(favoritesOnly: Boolean): List<Favorited<Artist>>? {
        val page = client.albumArtists(favoritesOnly = favoritesOnly) ?: return null
        return page.items.map { Favorited(it.toArtist(client::imageUrl), it.isFavorite) }
    }

    /**
     * The album with whether it is a favorite.
     *
     * @return `null` while the server is off or signed out, or when it has no such album
     * @throws JellyfinException
     */
    suspend fun albumWithFavorite(albumId: String): Favorited<Album>? =
        client.items(JellyfinType.ALBUM, ids = listOf(albumId))?.items?.firstOrNull()
            ?.let { Favorited(it.toAlbum(client::imageUrl), it.isFavorite) }

    /**
     * The artist with whether they are a favorite.
     *
     * @return `null` while the server is off or signed out, or when it has no such artist
     * @throws JellyfinException
     */
    suspend fun artistWithFavorite(artistId: String): Favorited<Artist>? =
        client.items(JellyfinType.ARTIST, ids = listOf(artistId))?.items?.firstOrNull()
            ?.let { Favorited(it.toArtist(client::imageUrl), it.isFavorite) }

    /**
     * Marks [itemId], an album or an artist, as a favorite on the server, or takes the mark away.
     *
     * @throws ServerException when the server can't be used or refuses, also while it is off or
     * signed out
     */
    suspend fun markFavorite(itemId: String, favorite: Boolean) {
        val sent = try {
            client.setFavorite(itemId, favorite)
        } catch (e: JellyfinException) {
            throw ServerException(checkOf(e))
        }
        if (!sent) throw ServerException(ServerCheck.Disabled)
    }

    /**
     * The playlists of the user.
     *
     * @return `null` while the server is off or signed out
     * @throws JellyfinException
     */
    suspend fun libraryPlaylists(): List<UserPlaylist>? =
        client.items(JellyfinType.PLAYLIST)?.items?.map { it.toPlaylist(client::imageUrl) }

    /** The playlists of the user whose name matches [search]. */
    suspend fun findPlaylists(
        search: String,
        offset: Int = 0,
        limit: Int? = null,
    ): JellyfinList<UserPlaylist> {
        val page = client.items(JellyfinType.PLAYLIST, search = search, offset = offset, limit = limit)

        return list(page) { it.toPlaylist(client::imageUrl) }
    }

    /**
     * The playlist with its songs, in its order.
     *
     * @return `null` while the server is off or signed out, or when it has no such playlist
     * @throws JellyfinException
     */
    suspend fun playlistWithSongs(playlistId: String): Pair<UserPlaylist, List<RemoteSong>>? {
        val playlist = client.items(JellyfinType.PLAYLIST, ids = listOf(playlistId))
            ?.items?.firstOrNull() ?: return null
        val songs = client.playlistSongs(playlistId) ?: return null

        return playlist.toPlaylist(client::imageUrl) to
                songs.items.map { it.toRemoteSong(client::imageUrl) }
    }

    /**
     * Adds the song [songId] to the end of the playlist [playlistId], unless it is in already.
     *
     * @return `true` when it was added, `false` when the playlist had it, `null` while the server
     * is off or signed out
     * @throws ServerException when the server can't be used or refuses, like for a playlist of
     * another user
     */
    suspend fun addToPlaylist(playlistId: String, songId: String): Boolean? = serverCall {
        val songs = client.playlistSongs(playlistId) ?: return@serverCall null
        if (songs.items.any { it.id == songId }) return@serverCall false
        if (!client.addToPlaylist(playlistId, songId)) return@serverCall null
        true
    }

    /**
     * Makes a playlist.
     *
     * @return the id of the new playlist, `null` while the server is off or signed out
     * @throws ServerException when the server can't be used or refuses
     */
    suspend fun createPlaylist(name: String, songIds: List<String>): String? = serverCall {
        client.createPlaylist(name, songIds)
    }

    /**
     * Reports a play to the server: the song playing now when [playedAt] is `null`, else one
     * that was played from then on, which the server counts.
     *
     * @return `false` while the server is off or signed out, nothing is sent then
     * @throws ServerException when the server can't be used or refuses
     */
    suspend fun scrobble(songId: String, playedAt: Instant?): Boolean = serverCall {
        if (playedAt == null)
            client.reportPlaying(songId)
        else
            client.markPlayed(songId, playedAt.toString())
    }

    private suspend fun <T> serverCall(block: suspend () -> T): T =
        try {
            block()
        } catch (e: JellyfinException) {
            throw ServerException(checkOf(e))
        }

    suspend fun findAlbums(
        search: String? = null,
        artistId: String? = null,
        ids: List<String> = emptyList(),
        offset: Int = 0,
        limit: Int? = null,
    ): JellyfinList<Album> {
        val page = client.items(
            JellyfinType.ALBUM,
            search = search,
            artistId = artistId,
            ids = ids,
            sortBy =
                if (artistId == null)
                    "SortName"
                else
                    "ProductionYear,SortName",
            offset = offset,
            limit = limit,
        )

        return list(page) { it.toAlbum(client::imageUrl) }
    }

    /** Songs like [songId] for a radio, it may be among them. */
    suspend fun similarSongs(songId: String, limit: Int): List<RemoteSong> =
        list(client.instantMix(songId, limit)) { it.toRemoteSong(client::imageUrl) }.items

    /** The artists who have albums. */
    suspend fun findArtists(
        search: String? = null,
        offset: Int = 0,
        limit: Int? = null,
    ): JellyfinList<Artist> =
        list(client.albumArtists(search, offset = offset, limit = limit)) { it.toArtist(client::imageUrl) }

    override suspend fun search(query: String, limit: Int, offset: Int): SearchResults {
        if (query.isBlank() || limit <= 0) return SearchResults.EMPTY
        val most = limit.takeIf { it != Provider.DEFAULT_LIMIT }

        return SearchResults(
            songs = findSongs(search = query, offset = offset, limit = most).items.map { it.song },
            albums = findAlbums(search = query, offset = offset, limit = most).items,
            artists = findArtists(query, offset, most).items,
        )
    }

    /**
     * The format of the song's file on the server, with its normalization gain.
     *
     * @return `null` while the server is off or signed out, or without such a song
     * @throws JellyfinException
     */
    suspend fun format(songId: String): SongFormat? =
        client.items(JellyfinType.SONG, ids = listOf(songId))?.items?.firstOrNull()
            ?.toSongFormat()

    /** The song with its album and artists, to store it. */
    suspend fun songDetails(songId: String): RemoteSong? =
        findSongs(ids = listOf(songId)).items.firstOrNull()

    override suspend fun song(songId: String): Song? = songDetails(songId)?.song

    override suspend fun album(albumId: String): Album? =
        findAlbums(ids = listOf(albumId)).items.firstOrNull()

    override suspend fun artist(artistId: String): Artist? {
        val page = client.items(JellyfinType.ARTIST, ids = listOf(artistId))

        return list(page) { it.toArtist(client::imageUrl) }.items.firstOrNull()
    }

    override suspend fun songsOf(albumId: String): List<Song> =
        findSongs(albumId = albumId).items.map { it.song }

    override suspend fun albumsOf(artistId: String): List<Album> =
        findAlbums(artistId = artistId).items

    override suspend fun playbackUri(songId: String): Uri? =
        client.streamUrl(songId)?.let { Uri.parse(it) }

    /**
     * The playlist of the song converted to [quality], which isn't [StreamQuality.ORIGINAL], read
     * as segments. The address carries the token, it must not be stored or logged.
     *
     * @return `null` while the server is off or signed out
     */
    suspend fun hlsUrl(songId: String, quality: StreamQuality): String? =
        client.hlsUrl(songId, quality.hlsBitrate ?: return null)

    override fun artworkUri(artworkId: String, size: Int?): Uri? =
        client.imageUrl(artworkId, size = size)?.let { Uri.parse(it) }

    /** Whether [uri] is a picture of the server, to load it with [image]. */
    fun isImageUri(uri: Uri): Boolean = client.isImageUrl(uri.toString())

    /**
     * The picture at [uri], scaled by the server to at most [size] pixels.
     *
     * @return `null` while the server is off
     */
    suspend fun image(uri: Uri, size: Int): ByteArray? {
        val address = uri.toString()
        val joined =
            if ('?' in address)
                "&"
            else
                "?"

        return client.image("$address${joined}maxWidth=$size&maxHeight=$size")
    }

    /**
     * Asks the server who it is, and whether it still takes the sign in when there is one.
     *
     * @return what was found, [ServerCheck.Rejected] when the sign in no longer works
     */
    suspend fun check(): ServerCheck {
        if (!settings.enabled) return ServerCheck.Disabled
        if (settings.url.isBlank()) return ServerCheck.NotConfigured

        return try {
            val version = client.serverVersion() ?: return ServerCheck.Disabled
            if (settings.session() != null) client.items(JellyfinType.ALBUM, limit = 1)
            ServerCheck.Success(ServerInfo(version, "Jellyfin", version, isOpenSubsonic = false))
        } catch (e: JellyfinException) {
            checkOf(e)
        }
    }

    /**
     * @return the session to keep, `null` while the server is off or not set
     * @throws JellyfinException
     */
    suspend fun signIn(username: String, password: String): JellyfinSession? =
        client.signIn(username, password)

    /** What [e] says is wrong with the server. */
    fun checkOf(e: JellyfinException): ServerCheck = when (e) {
        is JellyfinException.Unauthorized -> ServerCheck.Rejected(401, "")
        is JellyfinException.Refused -> ServerCheck.Rejected(e.status, "")
        is JellyfinException.NotJellyfin -> ServerCheck.NotSubsonic
        is JellyfinException.Unreachable -> failureOf(e)
    }

    fun trust(change: ServerCheck.CertificateChanged) =
        settings.pin(CertificatePin(change.host, change.fingerprint))

    fun trust(certificate: SelfSignedCertificate) =
        settings.pin(CertificatePin(certificate.host, certificate.fingerprint))

    fun forgetCertificate() = settings.pin(null)

    /** Looks through causes and suppressed failures, a host can have several addresses. */
    private fun failureOf(e: Throwable): ServerCheck {
        val failures = mutableListOf<Throwable>()
        val pending = ArrayDeque(listOf(e))
        while (pending.isNotEmpty()) {
            val failure = pending.removeFirst()
            if (failures.any { it === failure }) continue
            failures += failure
            failure.cause?.let(pending::add)
            pending += failure.suppressedExceptions
        }

        failures.firstNotNullOfOrNull { it as? CertificateChangedException }?.let {
            return ServerCheck.CertificateChanged(it.host, it.fingerprint, it.pinnedFingerprint)
        }
        failures.firstNotNullOfOrNull { it as? UntrustedSelfSignedException }?.let {
            return ServerCheck.UntrustedCertificate(it.message.orEmpty(), it.certificate)
        }
        failures.firstOrNull { it.isTlsFailure() }?.let {
            return ServerCheck.UntrustedCertificate(it.message ?: it::class.simpleName.orEmpty())
        }
        val reason = failures.last()
        return ServerCheck.Unreachable(reason.message ?: reason::class.simpleName.orEmpty())
    }

    private fun <T> list(page: JellyfinPage?, map: (JellyfinItem) -> T): JellyfinList<T> =
        if (page == null)
            JellyfinList(emptyList(), 0, 0)
        else
            JellyfinList(page.items.map(map), page.items.size, page.total)
}

/** In bps, `null` for the file as it is: only the lower ones are converted. */
private val StreamQuality.hlsBitrate: Int?
    get() = when (this) {
        StreamQuality.LOW -> 64_000
        StreamQuality.MEDIUM -> 128_000
        StreamQuality.HIGH -> 320_000
        StreamQuality.ORIGINAL -> null
    }
