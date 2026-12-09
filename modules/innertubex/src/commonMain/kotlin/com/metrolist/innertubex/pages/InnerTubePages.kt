package com.metrolist.innertubex.pages

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.bodyAsJsonObjectLimited
import com.metrolist.innertubex.models.YouTubeClient
import io.ktor.client.statement.HttpResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** YouTube Music search filters, passed as the search `params`. */
public enum class SearchFilter(
    public val params: String,
) {
    SONGS("EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"),
    VIDEOS("EgWKAQIQAWoKEAkQChAFEAMQBA%3D%3D"),
    ALBUMS("EgWKAQIYAWoKEAkQChAFEAMQBA%3D%3D"),
    ARTISTS("EgWKAQIgAWoKEAkQChAFEAMQBA%3D%3D"),
    FEATURED_PLAYLISTS("EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ%3D"),
    COMMUNITY_PLAYLISTS("EgeKAQQoAEABagoQAxAEEAoQCRAF"),
    PODCASTS("EgWKAQJQAWoKEAkQChAFEAMQBA%3D%3D"),
    EPISODES("EgWKAQJIAWoKEAkQChAFEAMQBA%3D%3D"),
    PROFILES("EgWKAQJYAWoSEAUQCRADEAQQEBAVEAoQDhAR"),
}

/** Any shelf-based browse page. Library pages (`FEmusic_library_*`, `FEmusic_liked_*`) need [setLogin]. */
public suspend fun InnerTube.browsePage(
    browseId: String,
    params: String? = null,
    setLogin: Boolean = false,
): BrowsePage = parse(PageParser::browsePage) { browse(YouTubeClient.WEB_REMIX, browseId = browseId, params = params, setLogin = setLogin) }

/** Pass a chip's [BrowseLink.params] to open that chip. */
public suspend fun InnerTube.home(params: String? = null): BrowsePage = browsePage("FEmusic_home", params)

public suspend fun InnerTube.charts(params: String? = null): BrowsePage = browsePage("FEmusic_charts", params)

public suspend fun InnerTube.moodsAndGenres(): BrowsePage = browsePage("FEmusic_moods_and_genres")

public suspend fun InnerTube.moreSections(
    continuation: PageContinuation,
    setLogin: Boolean = false,
): BrowsePage =
    parse(PageParser::browsePage, continuation) {
        browse(
            YouTubeClient.WEB_REMIX,
            continuation = continuation.token,
            setLogin = setLogin,
            requestVisitorData = continuation.visitorData,
        )
    }

public suspend fun InnerTube.artistPage(browseId: String): ArtistPage? =
    parse({ PageParser.artistPage(it, browseId) }) { browse(YouTubeClient.WEB_REMIX, browseId = browseId) }

public suspend fun InnerTube.albumPage(browseId: String): AlbumPage? =
    parse({ PageParser.albumPage(it, browseId) }) { browse(YouTubeClient.WEB_REMIX, browseId = browseId) }

/** Takes the ID with or without the `VL` prefix. Private playlists need [setLogin]. */
public suspend fun InnerTube.playlistPage(
    playlistId: String,
    setLogin: Boolean = false,
): PlaylistPage? {
    val browseId = if (playlistId.startsWith("VL")) playlistId else "VL$playlistId"
    return parse({ PageParser.playlistPage(it, browseId) }) { browse(YouTubeClient.WEB_REMIX, browseId = browseId, setLogin = setLogin) }
}

public suspend fun InnerTube.podcastPage(
    browseId: String,
    setLogin: Boolean = false,
): PodcastPage? =
    parse({ PageParser.podcastPage(it, browseId) }) {
        browse(YouTubeClient.WEB_REMIX, browseId = browseId, setLogin = setLogin)
    }

public suspend fun InnerTube.moreItems(
    continuation: PageContinuation,
    setLogin: Boolean = false,
): ItemsPage<YTItem> =
    parse(PageParser::itemsPage, continuation) {
        browse(
            YouTubeClient.WEB_REMIX,
            continuation = continuation.token,
            setLogin = setLogin,
            requestVisitorData = continuation.visitorData,
        )
    }

public suspend fun InnerTube.moreEpisodes(
    continuation: PageContinuation,
    setLogin: Boolean = false,
): ItemsPage<EpisodeItem> = moreItems(continuation, setLogin).let { ItemsPage(it.items.filterIsInstance<EpisodeItem>(), it.continuation) }

public suspend fun InnerTube.searchPage(
    query: String,
    filter: SearchFilter? = null,
): SearchPage = parse(PageParser::searchPage) { search(YouTubeClient.WEB_REMIX, query = query, params = filter?.params) }

public suspend fun InnerTube.moreSearchResults(continuation: PageContinuation): ItemsPage<YTItem> =
    parse(PageParser::itemsPage, continuation) {
        search(YouTubeClient.WEB_REMIX, continuation = continuation.token, requestVisitorData = continuation.visitorData)
    }

public suspend fun InnerTube.watchQueue(
    videoId: String? = null,
    playlistId: String? = null,
    params: String? = null,
): WatchQueue {
    require(videoId != null || playlistId != null) { "A video or playlist ID is required" }
    return parse(PageParser::watchQueue) { next(YouTubeClient.WEB_REMIX, videoId = videoId, playlistId = playlistId, params = params) }
}

public suspend fun InnerTube.moreQueue(
    continuation: PageContinuation,
    playlistId: String? = null,
): ItemsPage<SongItem> =
    parse(PageParser::watchQueue, continuation) {
        next(
            YouTubeClient.WEB_REMIX,
            playlistId = playlistId,
            continuation = continuation.token,
            requestVisitorData = continuation.visitorData,
        )
    }.items

/** [browseId] is a [WatchQueue.lyricsBrowseId]. Returns null when the song has no lyrics. */
public suspend fun InnerTube.lyrics(browseId: String): Lyrics? =
    parse(PageParser::lyrics) { browse(YouTubeClient.WEB_REMIX, browseId = browseId) }

public suspend fun InnerTube.lyricsForVideo(videoId: String): Lyrics? = watchQueue(videoId = videoId).lyricsBrowseId?.let { lyrics(it) }

/** Returns null when the song only has plain [lyrics]. Only the iOS app gets timed lyrics. */
public suspend fun InnerTube.syncedLyrics(browseId: String): SyncedLyrics? =
    parse(PageParser::syncedLyrics) { browse(YouTubeClient.IOS_MUSIC, browseId = browseId) }

public suspend fun InnerTube.syncedLyricsForVideo(videoId: String): SyncedLyrics? =
    watchQueue(videoId = videoId).lyricsBrowseId?.let { syncedLyrics(it) }

/**
 * Emits every page until the list ends. YouTube sometimes repeats the last token instead of
 * ending a list, so a repeated token also stops it.
 *
 * ```
 * continuationFlow(page.items) { innerTube.moreItems(it) }.collect { show(it) }
 * ```
 */
public fun <T> continuationFlow(
    first: ItemsPage<T>,
    maxPages: Int = 100,
    next: suspend (continuation: PageContinuation) -> ItemsPage<T>,
): Flow<List<T>> =
    flow {
        require(maxPages > 0) { "maxPages must be positive" }
        val seen = mutableSetOf<String>()
        var page = first
        var pages = 1
        while (true) {
            emit(page.items)
            val token = page.continuation ?: break
            if (!seen.add(token.token) || pages >= maxPages) break
            page = next(token)
            pages++
        }
    }

// Keep a continuation response on its original visitor when YouTube omits responseContext.
private suspend fun <T> InnerTube.parse(
    block: (JsonObject) -> T,
    continuation: PageContinuation? = null,
    request: suspend InnerTube.() -> HttpResponse,
): T {
    if (continuation == null) fetchFreshVisitorData(sessionSnapshot())
    val response = request()
    return withContext(Dispatchers.Default) {
        val root = response.bodyAsJsonObjectLimited(MAX_PAGE_BYTES)
        val context = root["responseContext"] as? JsonObject
        val visitor =
            (context?.get("visitorData") as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.takeIf(String::isNotBlank)
                ?: continuation?.visitorData
        val contextWithVisitor = context.orEmpty() + listOfNotNull(visitor?.let { "visitorData" to JsonPrimitive(it) })
        block(JsonObject(root + ("responseContext" to JsonObject(contextWithVisitor))))
    }
}

private const val MAX_PAGE_BYTES = 4 * 1024 * 1024
