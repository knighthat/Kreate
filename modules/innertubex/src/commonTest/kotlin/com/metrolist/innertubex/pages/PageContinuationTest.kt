package com.metrolist.innertubex.pages

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.models.YouTubeLocale
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

class PageContinuationTest {
    @Test
    fun allContinuationRequestsKeepResponseVisitorWithoutChangingSession() =
        runBlocking {
            for (regionOverride in listOf(false, true)) {
                for (kind in listOf("sections", "items", "episodes", "search", "queue")) {
                    var initialPages = 0
                    var continuations = 0
                    val engine =
                        MockEngine { request ->
                            val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                            val token = body["continuation"]?.jsonPrimitive?.contentOrNull ?: request.url.parameters["continuation"]
                            val client =
                                body
                                    .getValue("context")
                                    .jsonObject
                                    .getValue("client")
                                    .jsonObject
                            val expectedVisitor =
                                if (token == null) {
                                    if (regionOverride && kind != "queue") null else "session-visitor"
                                } else {
                                    listOf("page-1", "page-2", "page-2")[continuations++]
                                }
                            assertEquals(expectedVisitor, request.headers["X-Goog-Visitor-Id"])
                            assertEquals(expectedVisitor, client["visitorData"]?.jsonPrimitive?.contentOrNull)
                            assertEquals("FR", client.getValue("gl").jsonPrimitive.content)
                            assertEquals("fr-FR", client.getValue("hl").jsonPrimitive.content)
                            val context =
                                when (token) {
                                    null -> "\"responseContext\":{\"visitorData\":\"page-${++initialPages}\"},"
                                    "first" -> ""
                                    else -> "\"responseContext\":{\"visitorData\":\"rotated-visitor\"},"
                                }
                            val next = if (token == null) "first" else "second"
                            respond(response(context, next), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                        }
                    val httpClient =
                        HttpClient(engine) {
                            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                        }
                    val innerTube =
                        InnerTube(httpClient, retryDelay = {}).also {
                            it.locale = YouTubeLocale(gl = "FR", hl = "fr-FR")
                            it.visitorData = "session-visitor"
                            it.regionOverrideActive = regionOverride
                        }

                    suspend fun loadFirst(): PageContinuation =
                        assertNotNull(
                            when (kind) {
                                "sections" -> innerTube.home().continuation
                                "items" -> innerTube.playlistPage("PLtest")!!.items.continuation
                                "episodes" -> innerTube.podcastPage("MPSPshow")!!.episodes.continuation
                                "search" -> innerTube.searchPage("query", SearchFilter.SONGS).continuation
                                else -> innerTube.watchQueue(videoId = "video").items.continuation
                            },
                        )

                    suspend fun loadMore(cursor: PageContinuation): PageContinuation =
                        assertNotNull(
                            when (kind) {
                                "sections" -> {
                                    innerTube.moreSections(cursor).continuation
                                }

                                "items" -> {
                                    innerTube.moreItems(cursor).continuation
                                }

                                "episodes" -> {
                                    innerTube
                                        .moreEpisodes(cursor)
                                        .also {
                                            assertEquals(
                                                listOf("episode"),
                                                it.items.map { item ->
                                                    item.id
                                                },
                                            )
                                        }.continuation
                                }

                                "search" -> {
                                    innerTube.moreSearchResults(cursor).continuation
                                }

                                else -> {
                                    innerTube.moreQueue(cursor).continuation
                                }
                            },
                        )
                    try {
                        val session = innerTube.sessionSnapshot()
                        val first = loadFirst()
                        val second = loadFirst()
                        assertEquals(PageContinuation("first", "page-1"), first)
                        assertEquals(PageContinuation("first", "page-2"), second)
                        assertEquals(PageContinuation("second", "page-1"), loadMore(first))
                        val secondNext = loadMore(second)
                        assertEquals(PageContinuation("second", "page-2"), secondNext)
                        assertEquals(PageContinuation("second", "rotated-visitor"), loadMore(secondNext))
                        assertEquals(session, innerTube.sessionSnapshot())
                    } finally {
                        innerTube.close()
                        httpClient.close()
                    }
                }
            }
        }

    @Test
    fun cursorDiagnosticsDoNotExposeTokensOrVisitors() {
        val cursor = PageContinuation("private-token", "private-visitor")
        assertFalse(cursor.toString().contains("private-token"))
        assertFalse(cursor.toString().contains("private-visitor"))
    }

    private fun response(
        context: String,
        next: String,
    ): String =
        """{
          $context
          "header":{"musicResponsiveHeaderRenderer":{"title":{"simpleText":"Page"}}},
          "contents":{"sectionListRenderer":{
            "contents":[{"musicShelfRenderer":{
              "contents":[{"musicResponsiveListItemRenderer":{
                "title":{"simpleText":"Episode"},
                "navigationEndpoint":{"watchEndpoint":{"videoId":"episode","watchEndpointMusicSupportedConfigs":{
                  "watchEndpointMusicConfig":{"musicVideoType":"MUSIC_VIDEO_TYPE_PODCAST_EPISODE"}}}}
              }}],
              "continuations":[{"nextContinuationData":{"continuation":"$next"}}]
            }}],
            "continuations":[{"nextContinuationData":{"continuation":"$next"}}]
          }},
          "playlistPanelRenderer":{"contents":[],"continuations":[{"nextRadioContinuationData":{"continuation":"$next"}}]}
        }"""
}
