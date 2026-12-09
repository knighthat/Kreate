package com.metrolist.innertubex.extraction

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.cipher.getTextOnDirectClient
import com.metrolist.innertubex.cipher.getTextWithoutRedirects
import com.metrolist.innertubex.d
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.w
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.http.isSuccess
import io.ktor.http.takeFrom
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json

public class YtConfigParserImpl(
    private val httpClient: HttpClient,
    private val innerTube: InnerTube,
    private val remotePlayerConfigStore: RemotePlayerConfigStore? = null,
    private val logger: InnerTubeLogger = InnerTubeLogger.NONE,
    /** When set, the signature-timestamp fallback reuses the cipher service's player download. */
    private val cipherService: YouTubeCipherService? = null,
) : YtConfigParser {
    override suspend fun fetchConfig(
        videoId: String,
        useLoginCookies: Boolean,
    ): PlayerConfig {
        require(SAFE_VIDEO_ID.matches(videoId)) { "Invalid video ID" }
        return fetchConfigPage(
            videoId,
            useLoginCookies,
            "https://www.youtube.com/watch?v=$videoId&bpctr=9999999999&has_verified=1",
            "watch",
        )
    }

    override suspend fun fetchEmbeddedConfig(
        videoId: String,
        useLoginCookies: Boolean,
    ): PlayerConfig {
        require(SAFE_VIDEO_ID.matches(videoId)) { "Invalid video ID" }
        return fetchConfigPage(
            videoId,
            useLoginCookies,
            "https://www.youtube.com/embed/$videoId?html5=1",
            "embed",
            "https://www.reddit.com/",
        )
    }

    private suspend fun fetchConfigPage(
        videoId: String,
        useLoginCookies: Boolean,
        pageUrl: String,
        pageKind: String,
        referer: String? = null,
    ): PlayerConfig {
        val cookie =
            innerTube.cookie
                ?.takeIf { useLoginCookies }
                ?.split(';')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && !it.startsWith("PREF=", ignoreCase = true) }
                ?.joinToString("; ")
                ?.takeIf { it.isNotEmpty() }

        data class FetchedConfigPage(
            val html: String,
            val timestamp: Int?,
            val playerUrl: String?,
            val visitorData: String?,
            val clientVersion: String?,
            val encryptedHostFlags: String?,
            val stoppedEarly: Boolean,
        )

        suspend fun fetchHtml(requestCookie: String?): FetchedConfigPage {
            // Reuse completed-script progress, and accept only delimited timestamps from an unfinished script.
            val timestampScan = SignatureTimestampScan()
            var playerUrl: String? = null
            var visitorData: String? = null
            var clientVersion: String? = null
            var encryptedHostFlags: String? = null
            var storeStsPlayerUrl: String? = null
            var storeSts: Int? = null
            var prefixTimestamp: Int? = null
            var stoppedEarly = false
            val hasConfig: suspend (String) -> Boolean = hasConfig@{ html ->
                visitorData = visitorData ?: extractVisitorData(html)
                clientVersion = clientVersion ?: extractClientVersion(html)
                if (visitorData == null || clientVersion == null) return@hasConfig false
                if (pageKind == "embed") {
                    encryptedHostFlags = encryptedHostFlags ?: extractEncryptedHostFlags(html)
                    if (encryptedHostFlags == null) return@hasConfig false
                }
                // A later prefix can contain a higher-priority player URL. Match the final parse.
                val url = extractPlayerUrl(html) ?: return@hasConfig false
                playerUrl = url
                prefixTimestamp = timestampScan.scanPrefix(html)
                if (prefixTimestamp != null) {
                    stoppedEarly = true
                    return@hasConfig true
                }
                if (storeStsPlayerUrl != url) {
                    storeStsPlayerUrl = url
                    storeSts = remotePlayerConfigStore?.getCachedSignatureTimestamp(url)
                }
                (storeSts != null).also { stoppedEarly = it }
            }
            val html =
                getText(Url(pageUrl), PAGE_MAX_BYTES, hasConfig) {
                    header(HttpHeaders.UserAgent, YouTubeClient.USER_AGENT_WEB)
                    header(HttpHeaders.Accept, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    referer?.let { header("Referer", it) }
                    requestCookie?.let { header(HttpHeaders.Cookie, it) }
                    header(HttpHeaders.AcceptLanguage, innerTube.locale.acceptLanguageHeader())
                    timeout {
                        requestTimeoutMillis = PAGE_TIMEOUT_MS
                        connectTimeoutMillis = PAGE_TIMEOUT_MS
                        socketTimeoutMillis = PAGE_TIMEOUT_MS
                    }
                }
            // A prefix accepted via cache may end in a partial number. Only natural EOF delimits it.
            val timestamp = if (stoppedEarly) prefixTimestamp else timestampScan.scan(html, final = true)
            return FetchedConfigPage(
                html = html,
                timestamp = timestamp,
                playerUrl = playerUrl,
                visitorData = visitorData,
                clientVersion = clientVersion,
                encryptedHostFlags = encryptedHostFlags,
                stoppedEarly = stoppedEarly,
            )
        }
        val fetched =
            try {
                fetchHtml(cookie)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (cookie == null) throw error
                logger.w(
                    TAG,
                    "authenticated config page unavailable; retrying without cookies",
                    details = mapOf("exceptionType" to (error::class.simpleName ?: "Exception")),
                )
                fetchHtml(null)
            }
        val html = fetched.html
        val playerUrl =
            (if (fetched.stoppedEarly) fetched.playerUrl else null)
                ?: extractPlayerUrl(html)
                ?: fetchIframePlayerUrl()
                ?: error("Unable to parse YouTube player JavaScript URL")
        val resolvedSts =
            fetched.timestamp ?: remotePlayerConfigStore?.getSignatureTimestamp(playerUrl) ?: fetchPlayerSignatureTimestamp(playerUrl)
        val visitorData = fetched.visitorData ?: extractVisitorData(html)
        val clientVersion = fetched.clientVersion ?: extractClientVersion(html)
        val encryptedHostFlags =
            if (pageKind == "embed") fetched.encryptedHostFlags ?: extractEncryptedHostFlags(html) else null
        logger.d(
            TAG,
            "fetchConfig parsed page=$pageKind htmlSize=${html.length} " +
                "hasSts=${resolvedSts != null} hasVisitorData=${visitorData != null} " +
                "hasEncryptedHostFlags=${encryptedHostFlags != null}",
        )
        return PlayerConfig(playerUrl, resolvedSts, visitorData, clientVersion, encryptedHostFlags)
    }

    private suspend fun fetchPlayerSignatureTimestamp(playerUrl: String): Int? =
        try {
            val js =
                cipherService?.playerCode(playerUrl) ?: getText(Url(playerUrl), PLAYER_JS_MAX_BYTES) {
                    header(HttpHeaders.UserAgent, YouTubeClient.USER_AGENT_WEB)
                    timeout {
                        requestTimeoutMillis = PLAYER_TIMEOUT_MS
                        connectTimeoutMillis = PLAYER_TIMEOUT_MS
                        socketTimeoutMillis = PLAYER_TIMEOUT_MS
                    }
                }
            extractSignatureTimestamp(js)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logger.d(TAG, "player JS timestamp unavailable type=${error::class.simpleName ?: "Exception"}")
            null
        }

    private suspend fun fetchIframePlayerUrl(): String? =
        try {
            val api =
                getText(Url("https://www.youtube.com/iframe_api"), IFRAME_MAX_BYTES) {
                    header(HttpHeaders.UserAgent, YouTubeClient.USER_AGENT_WEB)
                    timeout {
                        requestTimeoutMillis = PLAYER_TIMEOUT_MS
                        connectTimeoutMillis = PLAYER_TIMEOUT_MS
                        socketTimeoutMillis = PLAYER_TIMEOUT_MS
                    }
                }
            extractPlayerId(api)?.let { validatePlayerUrl("https://www.youtube.com/s/player/$it/player_ias.vflset/en_GB/base.js") }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            logger.d(TAG, "iframe player URL unavailable type=${error::class.simpleName ?: "Exception"}")
            null
        }

    internal fun extractPlayerUrl(html: String): String? {
        for (key in PLAYER_URL_KEYS) {
            var match = html.indexOf(key)
            while (match >= 0) {
                val start = match + key.length
                val end = html.indexOf('"', start)
                if (end < 0) break
                if (end > start) playerUrlFromPath(html.substring(start, end).unescapeJs())?.let { return it }
                match = html.indexOf(key, end)
            }
        }
        val unescaped = html.unescapeJs()
        var position = 0
        while (true) {
            val start = unescaped.indexOf(PLAYER_PATH_PREFIX, position)
            if (start < 0) return null
            if (start > 0 && unescaped[start - 1] in PLAYER_URL_BOUNDARY_CHARACTERS) {
                position = start + 1
                continue
            }
            var end = start
            var lastScriptSuffix = -1
            while (end < unescaped.length && unescaped[end] !in "\"'\\") {
                if (unescaped.regionMatches(end, ".js", 0, 3)) lastScriptSuffix = end
                end++
            }
            var candidate = start
            while (candidate >= 0 && candidate < end) {
                var hashEnd = candidate + PLAYER_PATH_PREFIX.length
                val hashStart = hashEnd
                while (hashEnd < end && unescaped[hashEnd] in PLAYER_HASH_CHARACTERS) hashEnd++
                if (hashEnd > hashStart && unescaped.getOrNull(hashEnd) == '/' &&
                    (candidate == start || unescaped[candidate - 1] !in PLAYER_URL_BOUNDARY_CHARACTERS)
                ) {
                    // Every later candidate shares this suffix, so search it only once.
                    if (lastScriptSuffix > hashEnd) {
                        playerUrlFromPath(unescaped.substring(candidate, end))?.let { return it }
                    }
                    break
                }
                candidate = unescaped.indexOf(PLAYER_PATH_PREFIX, maxOf(candidate + PLAYER_PATH_PREFIX.length, hashEnd))
            }
            position = end.coerceAtLeast(start + 1)
        }
    }

    private fun playerUrlFromPath(path: String): String? =
        validatePlayerUrl(if (path.startsWith("http")) path else "https://www.youtube.com${if (path.startsWith('/')) path else "/$path"}")

    private fun String.unescapeJs(): String = replace("\\/", "/").replace("\\u0026", "&")

    internal fun extractPlayerId(script: String): String? = PLAYER_ID_REGEX.find(script.replace("\\/", "/"))?.groupValues?.get(1)

    internal fun extractSignatureTimestamp(html: String): Int? = SignatureTimestampScan().scan(html, final = true)

    internal inner class SignatureTimestampScan {
        private var position = 0
        private var bodyStart = -1
        private var closingPosition = 0
        private var timestamp: Int? = null

        fun scanPrefix(html: String): Int? =
            scan(html) ?: if (bodyStart >= 0) {
                scanSignatureTimestamp(html.substring(bodyStart), allowEndOfInput = false)
            } else {
                null
            }

        fun scan(
            html: String,
            final: Boolean = false,
        ): Int? {
            timestamp?.let { return it }
            if (!html.trimStart().startsWith('<')) return scanSignatureTimestamp(html, allowEndOfInput = final)
            while (true) {
                if (bodyStart < 0) {
                    val start = html.indexOf("<script", position, ignoreCase = true)
                    if (start < 0) {
                        position = maxOf(position, html.length - 6)
                        return null
                    }
                    val boundary = html.getOrNull(start + 7) ?: return null
                    if (boundary.isLetterOrDigit() || boundary == '_') {
                        position = start + 7
                        continue
                    }
                    val end = html.indexOf('>', start + 7)
                    if (end < 0) {
                        position = start
                        return null
                    }
                    bodyStart = end + 1
                    closingPosition = bodyStart
                }
                var close = html.indexOf("</script", closingPosition, ignoreCase = true)
                var end = -1
                while (close >= 0) {
                    end = close + 8
                    while (html.getOrNull(end)?.let { it in " \t\r\n\u000B\u000C" } == true) end++
                    if (html.getOrNull(end) == '>') break
                    if (end == html.length) {
                        closingPosition = close
                        if (!final) return null
                        close = -1
                        break
                    }
                    close = html.indexOf("</script", close + 8, ignoreCase = true)
                }
                if (close < 0 && !final) {
                    closingPosition = maxOf(closingPosition, html.length - 8)
                    return null
                }
                timestamp = scanSignatureTimestamp(html.substring(bodyStart, if (close < 0) html.length else close))
                if (timestamp != null || close < 0) return timestamp
                position = end + 1
                bodyStart = -1
            }
        }
    }

    private fun scanSignatureTimestamp(
        html: String,
        allowEndOfInput: Boolean = true,
    ): Int? {
        var position = 0
        while (position < html.length) {
            val start = position
            val char = html[position++]
            val keyStart: Int
            val keyEnd: Int
            when {
                char == '/' && html.getOrNull(position) == '/' -> {
                    position = html.indexOf('\n', position + 1).takeIf { it >= 0 } ?: html.length
                    continue
                }

                char == '/' && html.getOrNull(position) == '*' -> {
                    position = html.indexOf("*/", position + 1).takeIf { it >= 0 }?.plus(2) ?: html.length
                    continue
                }

                char == '/' -> {
                    var previous = start - 1
                    while (previous >= 0 && html[previous].isWhitespace()) previous--
                    // shortcut: recognizes regexes at expression starts, extend only for observed player syntax.
                    if (previous < 0 || html[previous] in "=(:,[!&|?;{}") {
                        var inClass = false
                        while (position < html.length && html[position] != '\n' && html[position] != '\r') {
                            when (html[position++]) {
                                '\\' -> position++
                                '[' -> inClass = true
                                ']' -> inClass = false
                                '/' -> if (!inClass) break
                            }
                        }
                    }
                    continue
                }

                char == '"' || char == '\'' || char == '`' -> {
                    while (position < html.length && html[position] != char) {
                        if (html[position] == '\\') position++
                        position++
                    }
                    if (position >= html.length) break
                    keyStart = start + 1
                    keyEnd = position
                    position++
                }

                char.isLetter() || char == '_' || char == '$' -> {
                    while (position < html.length &&
                        (html[position].isLetterOrDigit() || html[position] == '_' || html[position] == '$')
                    ) {
                        position++
                    }
                    keyStart = start
                    keyEnd = position
                }

                else -> {
                    continue
                }
            }
            if (!isTimestampKey(html, keyStart, keyEnd)) continue
            while (position < html.length && html[position].isWhitespace()) position++
            if (html.getOrNull(position) != ':') continue
            position++
            while (position < html.length && html[position].isWhitespace()) position++
            val numberStart = position
            while (position < html.length && html[position] in '0'..'9') position++
            val next = html.getOrNull(position)
            // A streamed chunk can split a UTF-8 character and decode its partial bytes as replacement text.
            val hasBoundary =
                when (next) {
                    null, '\uFFFD', '$' -> allowEndOfInput
                    else -> !next.isLetterOrDigit() && next != '.' && next != '_'
                }
            if (position - numberStart == 5 && hasBoundary) {
                var value = 0
                for (index in numberStart until position) {
                    value = value * 10 + (html[index] - '0')
                }
                return value
            }
        }
        return null
    }

    private fun isTimestampKey(
        html: String,
        start: Int,
        end: Int,
    ): Boolean {
        val len = end - start
        return when (len) {
            3 -> {
                (html[start] == 's' && html[start + 1] == 't' && html[start + 2] == 's') ||
                    (html[start] == 'S' && html[start + 1] == 'T' && html[start + 2] == 'S')
            }

            18 -> {
                html[start] == 's' && html.regionMatches(start, "signatureTimestamp", 0, 18)
            }

            else -> {
                false
            }
        }
    }

    internal fun extractClientVersion(html: String): String? = extractConfigString(html, CLIENT_VERSION_KEYS)

    internal fun extractEncryptedHostFlags(html: String): String? = extractConfigString(html, ENCRYPTED_HOST_FLAGS_KEYS)

    private fun extractVisitorData(html: String): String? = extractConfigString(html, VISITOR_DATA_KEYS)

    private fun extractConfigString(
        html: String,
        keys: List<String>,
    ): String? {
        val nextMatches = IntArray(keys.size) { html.indexOf(keys[it]) }
        while (true) {
            var bestIndex = -1
            var bestKey = -1
            for (key in keys.indices) {
                val found = nextMatches[key]
                if (found >= 0 && (bestIndex < 0 || found < bestIndex)) {
                    bestIndex = found
                    bestKey = key
                }
            }
            if (bestIndex < 0) break
            var start = bestIndex + keys[bestKey].length
            nextMatches[bestKey] = html.indexOf(keys[bestKey], start)
            while (html.getOrNull(start)?.let { it in " \t\r\n\u000B\u000C" } == true) start++
            if (html.getOrNull(start++) != ':') continue
            while (html.getOrNull(start)?.let { it in " \t\r\n\u000B\u000C" } == true) start++
            if (html.getOrNull(start) != '"') continue
            var position = start + 1
            val limit = minOf(html.length, start + MAX_CONFIG_STRING_LENGTH)
            while (position < limit) {
                when (html[position++]) {
                    '\\' -> {
                        position++
                    }

                    '"' -> {
                        val value = runCatching { CONFIG_JSON.decodeFromString<String>(html.substring(start, position)) }.getOrNull()
                        if (!value.isNullOrEmpty()) return value
                        break
                    }
                }
            }
        }
        return null
    }

    private fun validatePlayerUrl(value: String): String? =
        runCatching { Url(value) }
            .getOrNull()
            ?.takeIf {
                it.protocol.name == "https" && it.port == 443 && approvedYouTubeHost(it.host) && it.user == null && it.password == null &&
                    PLAYER_PATH.matches(it.encodedPath)
            }?.toString()

    private suspend fun getText(
        url: Url,
        maxBytes: Int,
        stopWhen: (suspend (String) -> Boolean)? = null,
        configure: io.ktor.client.request.HttpRequestBuilder.() -> Unit,
    ): String {
        var currentUrl = url
        repeat(MAX_REDIRECTS + 1) { redirectCount ->
            val response =
                if (httpClient === innerTube.httpClient) {
                    innerTube.noRedirectClient.getTextOnDirectClient(currentUrl, maxBytes, stopWhen, configure)
                } else {
                    httpClient.getTextWithoutRedirects(currentUrl, maxBytes, stopWhen, configure)
                }
            if (response.status.isSuccess()) return requireNotNull(response.body)

            val redirectUrl =
                response.headers[HttpHeaders.Location]
                    ?.takeIf { response.status.value in REDIRECT_STATUS_CODES && redirectCount < MAX_REDIRECTS }
                    ?.let { location -> runCatching { URLBuilder(currentUrl).takeFrom(location).build() }.getOrNull() }
                    ?.takeIf(::approvedYouTubeUrl)
                    ?: error("HTTP ${response.status.value}")
            currentUrl = redirectUrl
        }
        error("Too many redirects")
    }

    private fun approvedYouTubeUrl(url: Url): Boolean =
        url.protocol.name == "https" &&
            url.port == 443 &&
            approvedYouTubeHost(url.host) &&
            url.user == null &&
            url.password == null &&
            (
                url.encodedPath == "/watch" ||
                    url.encodedPath == "/iframe_api" ||
                    EMBED_PATH.matches(url.encodedPath) ||
                    PLAYER_PATH.matches(url.encodedPath)
            )

    private fun approvedYouTubeHost(host: String): Boolean =
        host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtube-nocookie.com" || host.endsWith(".youtube-nocookie.com")

    private companion object {
        private const val TAG = "YtConfigParser"
        private const val PAGE_TIMEOUT_MS = 10_000L
        private const val PLAYER_TIMEOUT_MS = 8_000L
        private const val PAGE_MAX_BYTES = 4 * 1024 * 1024
        private const val PLAYER_JS_MAX_BYTES = 8 * 1024 * 1024
        private const val IFRAME_MAX_BYTES = 1 * 1024 * 1024
        private const val MAX_REDIRECTS = 3
        private val REDIRECT_STATUS_CODES = setOf(301, 302, 303, 307, 308)
        private val SAFE_VIDEO_ID = Regex("[A-Za-z0-9_-]{1,64}")
        private val EMBED_PATH = Regex("/embed/[A-Za-z0-9_-]{1,64}")
        private val PLAYER_PATH = Regex("/s/player/[A-Za-z0-9_-]+/.+\\.js")
        private const val PLAYER_PATH_PREFIX = "/s/player/"
        private const val PLAYER_HASH_CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_-"
        private const val PLAYER_URL_BOUNDARY_CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789:/"
        private val PLAYER_ID_REGEX = Regex("/s/player/([a-zA-Z0-9_-]+)/")
        private val PLAYER_URL_KEYS = listOf("\"PLAYER_JS_URL\":\"", "\"jsUrl\":\"")
        private const val MAX_CONFIG_STRING_LENGTH = 64 * 1024

        @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
        private val CONFIG_JSON = Json { exceptionsWithDebugInfo = false }
        private val CLIENT_VERSION_KEYS = listOf("\"INNERTUBE_CLIENT_VERSION\"")
        private val ENCRYPTED_HOST_FLAGS_KEYS = listOf("\"encryptedHostFlags\"")
        private val VISITOR_DATA_KEYS = listOf("\"VISITOR_DATA\"", "\"visitorData\"")
    }
}
