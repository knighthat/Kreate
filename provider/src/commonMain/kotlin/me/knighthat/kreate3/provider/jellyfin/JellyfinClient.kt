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

import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import io.ktor.http.takeFrom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlin.random.Random

private const val CLIENT_NAME = "Kreate"
private const val SONG_FIELDS = "MediaSources"

/** The kinds of items the app lists. */
enum class JellyfinType(internal val apiName: String) {
    SONG("Audio"),
    ALBUM("MusicAlbum"),
    ARTIST("MusicArtist"),
    PLAYLIST("Playlist"),
}

/**
 * The HTTP API of a Jellyfin server.
 *
 * It is set up by [JellyfinSettings]. While they are off nothing is sent to the server and no
 * address is built. The token travels in the `Authorization` header, only the addresses handed to
 * the player carry it. Every request is main safe.
 */
class JellyfinClient(
    private val client: suspend () -> HttpClient,
    private val json: Json,
    private val settings: JellyfinSettings,
    private val device: suspend () -> JellyfinDevice,
) {

    /** Address of the server without a trailing `/`, `null` while off or not set. */
    val serverUrl: String?
        get() = settings.url.trim().trimEnd('/').takeIf { settings.enabled && it.isNotEmpty() }

    /**
     * What the server says about itself, no sign in needed.
     *
     * @return its version, `null` while the server is off or not set
     * @throws JellyfinException
     */
    suspend fun serverVersion(): String? {
        val url = serverUrl ?: return null
        val info = answerOf(url, listOf("System", "Info", "Public"), token = null)

        return (info["Version"] as? JsonPrimitive)?.contentOrNull
            ?: throw JellyfinException.NotJellyfin()
    }

    /**
     * Signs [username] in. The password is only sent, the caller keeps the session.
     *
     * @return `null` while the server is off or not set
     * @throws JellyfinException.Unauthorized when the server refuses them
     * @throws JellyfinException
     */
    suspend fun signIn(username: String, password: String): JellyfinSession? {
        val url = serverUrl ?: return null
        val body = buildJsonObject {
            put("Username", username)
            put("Pw", password)
        }
        val answer = answerOf(
            url,
            listOf("Users", "AuthenticateByName"),
            token = null,
            body = body.toString(),
        )

        val token = (answer["AccessToken"] as? JsonPrimitive)?.contentOrNull
        val userId = ((answer["User"] as? JsonObject)?.get("Id") as? JsonPrimitive)?.contentOrNull
        if (token == null || userId == null) throw JellyfinException.NotJellyfin()

        return JellyfinSession(userId, token)
    }

    /**
     * Songs or albums of the library, sorted by name unless [sortBy] says otherwise.
     *
     * @param search only the items matching it
     * @param albumId only the songs of this album, in its order
     * @param artistId only what this artist made
     * @param ids only these items
     * @param limit most items to answer, `null` for all
     * @return `null` while the server is off or signed out
     * @throws JellyfinException
     */
    suspend fun items(
        type: JellyfinType,
        search: String? = null,
        albumId: String? = null,
        artistId: String? = null,
        ids: List<String> = emptyList(),
        favoritesOnly: Boolean = false,
        sortBy: String = "SortName",
        offset: Int = 0,
        limit: Int? = null,
    ): JellyfinPage? {
        val url = serverUrl ?: return null
        val session = settings.session() ?: return null
        val order =
            if (albumId != null)
                "ParentIndexNumber,IndexNumber,SortName"
            else
                sortBy
        val parameters = buildList {
            add("userId" to session.userId)
            add("IncludeItemTypes" to type.apiName)
            add("Recursive" to "true")
            if (type == JellyfinType.SONG) add("Fields" to SONG_FIELDS)
            add("SortBy" to order)
            search?.let { add("SearchTerm" to it) }
            albumId?.let { add("ParentId" to it) }
            artistId?.let { add("AlbumArtistIds" to it) }
            if (ids.isNotEmpty()) add("Ids" to ids.joinToString(","))
            if (favoritesOnly) add("Filters" to "IsFavorite")
            if (offset > 0) add("StartIndex" to offset.toString())
            limit?.let { add("Limit" to it.toString()) }
        }

        return pageOf(answerOf(url, listOf("Items"), session.token, parameters))
    }

    /**
     * Says the song [songId] started playing.
     *
     * @return `false` while the server is off or signed out, nothing is sent then
     * @throws JellyfinException
     */
    suspend fun reportPlaying(songId: String): Boolean {
        val url = serverUrl ?: return false
        val session = settings.session() ?: return false
        val body = buildJsonObject { put("ItemId", songId) }.toString()
        answerOf(url, listOf("Sessions", "Playing"), session.token, body = body, allowEmpty = true)
        return true
    }

    /**
     * Counts a play of the song [songId] that began at [playedAt] (ISO 8601).
     *
     * @return `false` while the server is off or signed out, nothing is sent then
     * @throws JellyfinException
     */
    suspend fun markPlayed(songId: String, playedAt: String): Boolean {
        val url = serverUrl ?: return false
        val session = settings.session() ?: return false
        answerOf(
            url, listOf("Users", session.userId, "PlayedItems", songId), session.token,
            query = listOf("datePlayed" to playedAt), method = HttpMethod.Post, allowEmpty = true,
        )
        return true
    }

    /**
     * The songs of the playlist [playlistId], in its order.
     *
     * @return `null` while the server is off or signed out
     * @throws JellyfinException
     */
    suspend fun playlistSongs(playlistId: String): JellyfinPage? {
        val url = serverUrl ?: return null
        val session = settings.session() ?: return null
        val parameters = listOf("userId" to session.userId, "Fields" to SONG_FIELDS)

        return pageOf(
            answerOf(url, listOf("Playlists", playlistId, "Items"), session.token, parameters)
        )
    }

    /**
     * Adds the song [songId] to the end of the playlist [playlistId].
     *
     * @return `false` while the server is off or signed out, nothing is sent then
     * @throws JellyfinException
     */
    suspend fun addToPlaylist(playlistId: String, songId: String): Boolean {
        val url = serverUrl ?: return false
        val session = settings.session() ?: return false
        val parameters = listOf("ids" to songId, "userId" to session.userId)
        answerOf(
            url, listOf("Playlists", playlistId, "Items"), session.token, parameters,
            method = HttpMethod.Post, allowEmpty = true,
        )
        return true
    }

    /**
     * Makes a playlist of music.
     *
     * @return the id of the new playlist, `null` while the server is off or signed out
     * @throws JellyfinException
     */
    suspend fun createPlaylist(name: String, songIds: List<String>): String? {
        val url = serverUrl ?: return null
        val session = settings.session() ?: return null
        val body = buildJsonObject {
            put("Name", name)
            put("UserId", session.userId)
            put("MediaType", "Audio")
            put("Ids", buildJsonArray { songIds.forEach { add(JsonPrimitive(it)) } })
        }.toString()
        val answer = answerOf(url, listOf("Playlists"), session.token, body = body)

        return (answer["Id"] as? JsonPrimitive)?.contentOrNull
            ?: throw JellyfinException.NotJellyfin()
    }

    /**
     * Songs like [songId], the server's instant mix.
     *
     * @return `null` while the server is off or signed out
     * @throws JellyfinException
     */
    suspend fun instantMix(songId: String, limit: Int): JellyfinPage? {
        val url = serverUrl ?: return null
        val session = settings.session() ?: return null
        val parameters = listOf(
            "userId" to session.userId,
            "Fields" to SONG_FIELDS,
            "Limit" to limit.toString(),
        )

        return pageOf(
            answerOf(url, listOf("Items", songId, "InstantMix"), session.token, parameters)
        )
    }

    /**
     * The artists who have albums.
     *
     * @return `null` while the server is off or signed out
     * @throws JellyfinException
     */
    suspend fun albumArtists(
        search: String? = null,
        favoritesOnly: Boolean = false,
        offset: Int = 0,
        limit: Int? = null,
    ): JellyfinPage? {
        val url = serverUrl ?: return null
        val session = settings.session() ?: return null
        val parameters = buildList {
            add("userId" to session.userId)
            search?.let { add("SearchTerm" to it) }
            if (favoritesOnly) add("isFavorite" to "true")
            if (offset > 0) add("StartIndex" to offset.toString())
            limit?.let { add("Limit" to it.toString()) }
        }

        return pageOf(answerOf(url, listOf("Artists", "AlbumArtists"), session.token, parameters))
    }

    /**
     * Marks [itemId], a song, album or artist, as a favorite of the signed in user, or takes the
     * mark away.
     *
     * @return `false` while the server is off or signed out, nothing is sent then
     * @throws JellyfinException
     */
    suspend fun setFavorite(itemId: String, favorite: Boolean): Boolean {
        val url = serverUrl ?: return false
        val session = settings.session() ?: return false

        answerOf(
            url,
            listOf("Users", session.userId, "FavoriteItems", itemId),
            session.token,
            method = if (favorite) HttpMethod.Post else HttpMethod.Delete,
        )
        return true
    }

    /**
     * The file of the song as it is on the server, no transcoding. The address carries the token,
     * so it must not be stored or logged.
     *
     * @return `null` while the server is off or signed out
     */
    suspend fun streamUrl(songId: String): String? {
        val url = serverUrl ?: return null
        val session = settings.session() ?: return null

        return urlOf(
            url,
            listOf("Audio", songId, "stream"),
            listOf("static" to "true", "ApiKey" to session.token),
        )
    }

    /**
     * The playlist of the song the server converts to AAC at [bitrate] bps and sends in segments
     * (HLS). The playlist and the segments it lists carry the token, so none of them may be
     * stored or logged.
     *
     * @return `null` while the server is off or signed out
     */
    suspend fun hlsUrl(songId: String, bitrate: Int): String? {
        val url = serverUrl ?: return null
        val session = settings.session() ?: return null

        return urlOf(
            url,
            listOf("Audio", songId, "main.m3u8"),
            listOf(
                "DeviceId" to device().deviceId,
                // The server keeps a conversion for as long as a session asks for its segments
                "PlaySessionId" to Random.nextLong().toULong().toString(16),
                "AudioCodec" to "aac",
                "AudioBitRate" to bitrate.toString(),
                "SegmentContainer" to "ts",
                "MaxAudioChannels" to "2",
                "TranscodingMaxAudioChannels" to "2",
                "ApiKey" to session.token,
            ),
        )
    }

    /**
     * Address of the item's picture, which the server gives without a sign in.
     *
     * @param tag version of the picture, a new one gets a new address
     * @param size longest edge in pixels, `null` for the original
     * @return `null` while the server is off or not set
     */
    fun imageUrl(itemId: String, tag: String? = null, size: Int? = null): String? {
        val url = serverUrl ?: return null
        val parameters = buildList {
            tag?.let { add("tag" to it) }
            size?.let {
                add("maxWidth" to it.toString())
                add("maxHeight" to it.toString())
            }
        }

        return urlOf(url, listOf("Items", itemId, "Images", "Primary"), parameters)
    }

    /**
     * What an address [imageUrl] built answers with, through the client that trusts what the user
     * chose to trust.
     *
     * @return `null` while the server is off or [address] isn't one of its pictures
     * @throws JellyfinException
     */
    suspend fun image(address: String): ByteArray? = withContext(Dispatchers.Default) {
        if (serverUrl == null || !isImageUrl(address)) return@withContext null
        val self = device()
        val (status, bytes) = try {
            val response = client().get(address) { authorize(self, token = null) }
            response.status to response.readRawBytes()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw JellyfinException.Unreachable(e)
        }
        if (!status.isSuccess()) throw JellyfinException.Refused(status.value)

        bytes
    }

    /** Whether [address] is a picture of the server as it is set up, even while it is off. */
    fun isImageUrl(address: String): Boolean {
        val base = settings.url.trim().trimEnd('/')
        return base.isNotEmpty() && address.startsWith("$base/Items/") && "/Images/" in address
    }

    private fun urlOf(
        base: String,
        path: List<String>,
        query: List<Pair<String, String>>,
    ): String =
        URLBuilder().takeFrom(base)
            .appendPathSegments(path, encodeSlash = true)
            .apply { query.forEach { (name, value) -> parameters.append(name, value) } }
            .buildString()

    private fun HttpRequestBuilder.authorize(device: JellyfinDevice, token: String?) {
        val values = buildList {
            add("Client" to CLIENT_NAME)
            add("Device" to device.name)
            add("DeviceId" to device.deviceId)
            add("Version" to device.version)
            token?.let { add("Token" to it) }
        }
        header(
            HttpHeaders.Authorization,
            // A quote or a control character would break out of the header's value
            "MediaBrowser " + values.joinToString { (name, value) ->
                val safe = value.filter { it in ' '..'~' && it != '"' }
                "$name=\"$safe\""
            },
        )
    }

    /**
     * Sends [method] when it is given, else a `POST` when there is a [body] and a `GET` otherwise.
     */
    private suspend fun answerOf(
        base: String,
        path: List<String>,
        token: String?,
        query: List<Pair<String, String>> = emptyList(),
        body: String? = null,
        method: HttpMethod? = null,
        allowEmpty: Boolean = false,
    ): JsonObject = withContext(Dispatchers.Default) {
        val self = device()
        val (status, text) = try {
            // Inside: an address the user mistyped, like a port that isn't a number, throws here
            val address = urlOf(base, path, query)
            val response = when {
                method != null -> client().request(address) {
                    this.method = method
                    authorize(self, token)
                }

                body == null -> client().get(address) { authorize(self, token) }
                else -> client().post(address) {
                    authorize(self, token)
                    setBody(TextContent(body, ContentType.Application.Json))
                }
            }
            response.status to response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw JellyfinException.Unreachable(e)
        }

        if (status.value == 401) throw JellyfinException.Unauthorized()
        if (!status.isSuccess()) throw JellyfinException.Refused(status.value)
        // Some changes answer with nothing, "No Content"
        if (allowEmpty && text.isBlank()) return@withContext JsonObject(emptyMap())

        try {
            json.parseToJsonElement(text) as? JsonObject ?: throw JellyfinException.NotJellyfin()
        } catch (e: IllegalArgumentException) {
            // What SerializationException is
            throw JellyfinException.NotJellyfin(e)
        }
    }

    private fun pageOf(answer: JsonObject): JellyfinPage {
        val list = answer["Items"] as? JsonArray ?: throw JellyfinException.NotJellyfin()
        val items = list.mapNotNull { (it as? JsonObject)?.toJellyfinItem() }
        val total = (answer["TotalRecordCount"] as? JsonPrimitive)?.intOrNull

        return JellyfinPage(items, total ?: items.size)
    }
}
