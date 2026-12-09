package com.metrolist.innertubex

import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.response.SearchResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.cookies.AcceptAllCookiesStorage
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.Cookie
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InnerTubeAuthorityTest {
    @Test
    fun signedInAndAnonymousTypedResponsesTolerateUnknownFields() =
        runBlocking {
            val engine =
                MockEngine {
                    respond(
                        """{"responseContext":{},"contents":{"sectionListRenderer":{},"futureField":true}}""",
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val client =
                HttpClient(engine) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube =
                InnerTube(client).also {
                    it.replaceSession("SAPISID=synthetic", "fixture-visitor", null, "0", true)
                }
            try {
                for (setLogin in listOf(false, true)) {
                    val response =
                        innerTube.search(YouTubeClient.WEB_REMIX, query = "synthetic", setLogin = setLogin).body<SearchResponse>()
                    assertEquals(JsonObject(emptyMap()), response.contents?.sectionListRenderer)
                }
                assertEquals(2, engine.requestHistory.size)
            } finally {
                innerTube.close()
                client.close()
                engine.close()
            }
        }

    @Test
    fun anonymousRequestsInheritNeitherHostDefaultsNorLatePlugins() =
        runBlocking {
            val storage = AcceptAllCookiesStorage()
            storage.addCookie(Url("https://music.youtube.com/"), Cookie("host-cookie", "private", domain = ".youtube.com", path = "/"))
            val lateAuth =
                createClientPlugin("LateHostAuth") {
                    onRequest { request, _ ->
                        request.headers.append("X-Host-Plugin", "installed")
                        if (request.headers[HttpHeaders.Authorization] == null) {
                            request.headers.append(HttpHeaders.Authorization, "Bearer late-host-secret")
                        }
                    }
                }
            val engine = MockEngine { respond("{}", headers = headersOf(HttpHeaders.ContentType, "application/json")) }
            val client =
                HttpClient(engine) {
                    install(ContentNegotiation) { json() }
                    install(HttpCookies) { this.storage = storage }
                    install(lateAuth)
                    defaultRequest {
                        header(HttpHeaders.Authorization, "Bearer default-host-secret")
                        header("X-Host-Default", "installed")
                    }
                }
            val innerTube =
                InnerTube(client).also {
                    it.replaceSession("SAPISID=account-secret", "visitor", "sync-secret", "2", true, "page-secret")
                }
            val isolated = innerTube.createIsolatedSession(includeAccount = false)
            try {
                innerTube.browse(YouTubeClient.WEB_REMIX, setLogin = true)
                val signedIn = engine.requestHistory.single()
                assertTrue(signedIn.headers[HttpHeaders.Cookie]?.contains("SAPISID=account-secret") == true)
                assertTrue(signedIn.headers[HttpHeaders.Authorization]?.startsWith("SAPISIDHASH ") == true)
                assertEquals("installed", signedIn.headers["X-Host-Default"])
                assertEquals("installed", signedIn.headers["X-Host-Plugin"])

                // Explicit anonymous calls must ignore the signed-in host's defaults and cookie store.
                innerTube.useLoginForBrowse = false
                innerTube.browse(YouTubeClient.WEB_REMIX)
                innerTube.search(YouTubeClient.WEB_REMIX, query = "synthetic", setLogin = false)
                innerTube.getSearchSuggestions(YouTubeClient.WEB_REMIX, "synthetic")
                innerTube.next(YouTubeClient.WEB_REMIX, videoId = "video")
                innerTube.getQueue(YouTubeClient.WEB_REMIX, listOf("video"), null)
                innerTube.getTranscript(YouTubeClient.WEB_REMIX, "video")
                innerTube.player(YouTubeClient.ANDROID_VR_NO_AUTH, "video")
                innerTube.playerTextWithSessionBound(
                    YouTubeClient.ANDROID_VR_NO_AUTH,
                    "video",
                    null,
                    null,
                    innerTube.sessionSnapshot(),
                    null,
                    1024,
                )
                innerTube.currentMusicVideoId("abcdefghijk")
                isolated.browse(YouTubeClient.WEB_REMIX).body<JsonObject>()
                isolated.player(YouTubeClient.WEB_REMIX, "video")
                isolated.playerTextWithSessionBound(YouTubeClient.WEB_REMIX, "video", null, null, isolated.sessionSnapshot(), null, 1024)
                isolated.fetchFreshVisitorData()

                for (request in engine.requestHistory.drop(1)) {
                    assertNull(request.headers[HttpHeaders.Authorization])
                    assertFalse(request.headers[HttpHeaders.Cookie].orEmpty().contains("host-cookie"))
                    assertFalse(request.headers[HttpHeaders.Cookie].orEmpty().contains("account-secret"))
                    assertNull(request.headers["X-Goog-AuthUser"])
                    assertNull(request.headers["X-Goog-PageId"])
                    assertNull(request.headers["X-Host-Default"])
                    assertNull(request.headers["X-Host-Plugin"])
                    val body = (request.body as? TextContent)?.text.orEmpty()
                    assertFalse(body.contains("sync-secret"))
                    assertFalse(body.contains("page-secret"))
                }

                isolated.close()
                innerTube.close()
                client.get("https://music.youtube.com/host")
                val hostRequest = engine.requestHistory.last()
                assertEquals("Bearer default-host-secret", hostRequest.headers[HttpHeaders.Authorization])
                assertTrue(hostRequest.headers[HttpHeaders.Cookie]?.contains("host-cookie=private") == true)
                assertEquals("installed", hostRequest.headers["X-Host-Plugin"])
            } finally {
                isolated.close()
                innerTube.close()
                client.close()
                storage.close()
            }
        }
}
