package com.metrolist.innertubex

import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.YouTubeLocale
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRedirect
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CommentMutationTest {
    @Test
    fun mutationsSendBodiesAndSelectedAccountWithBothOverloads() =
        runBlocking {
            for (pageId in listOf(null, "brand-page")) {
                for (dataSyncId in listOf(null, "sync-id")) {
                    val engine = MockEngine { respond("{}") }
                    val client = HttpClient(engine) { install(ContentNegotiation) { json() } }
                    val innerTube = InnerTube(client)
                    try {
                        innerTube.locale = YouTubeLocale(gl = "PL", hl = "pl")
                        innerTube.replaceSession("SAPISID=test-value", "visitor", dataSyncId, "2", false, pageId)
                        for (explicitSession in listOf(false, true)) {
                            mutateComments(innerTube, explicitSession)
                        }
                        assertEquals(6, engine.requestHistory.size)
                        engine.requestHistory.forEachIndexed { index, request ->
                            assertEquals(HttpMethod.Post, request.method)
                            assertEquals("www.youtube.com", request.url.host)
                            assertEquals("2", request.headers["X-Goog-AuthUser"])
                            assertEquals(pageId, request.headers["X-Goog-PageId"])
                            assertTrue(request.headers[HttpHeaders.Cookie]?.contains("SAPISID=test-value") == true)
                            assertTrue(request.headers[HttpHeaders.Authorization]?.startsWith("SAPISIDHASH ") == true)
                            val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                            val context = body.getValue("context").jsonObject
                            assertEquals(
                                "pl",
                                context
                                    .getValue("client")
                                    .jsonObject
                                    .getValue("hl")
                                    .jsonPrimitive.content,
                            )
                            assertEquals(
                                dataSyncId,
                                context["user"]
                                    ?.jsonObject
                                    ?.get("onBehalfOfUser")
                                    ?.jsonPrimitive
                                    ?.contentOrNull,
                            )
                            when (index % 3) {
                                0 -> {
                                    assertEquals("/youtubei/v1/comment/perform_comment_action", request.url.encodedPath)
                                    assertEquals(
                                        "opaque-action",
                                        body
                                            .getValue("actions")
                                            .jsonArray
                                            .single()
                                            .jsonPrimitive.content,
                                    )
                                }

                                1 -> {
                                    assertEquals("/youtubei/v1/comment/create_comment", request.url.encodedPath)
                                    assertEquals("Comment text", body.getValue("commentText").jsonPrimitive.content)
                                    assertEquals("EgthQjBfLTEyMzQ1Ng", body.getValue("createCommentParams").jsonPrimitive.content)
                                }

                                2 -> {
                                    assertEquals("/youtubei/v1/comment/create_comment_reply", request.url.encodedPath)
                                    assertEquals("Reply text", body.getValue("commentText").jsonPrimitive.content)
                                    assertEquals("opaque-reply", body.getValue("createReplyParams").jsonPrimitive.content)
                                }
                            }
                        }
                    } finally {
                        innerTube.close()
                        client.close()
                    }
                }
            }
        }

    @Test
    fun signedOutMutationsDoNotSendDelegatedAccountHeaders() =
        runBlocking {
            val engine = MockEngine { respond("{}") }
            val client = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val innerTube = InnerTube(client)
            try {
                innerTube.replaceSession(null, null, null, "2", false, "brand-page")
                mutateComments(innerTube, explicitSession = true)
                assertEquals(3, engine.requestHistory.size)
                engine.requestHistory.forEach { request ->
                    assertNull(request.headers["X-Goog-PageId"])
                    assertNull(request.headers["X-Goog-AuthUser"])
                    assertNull(request.headers[HttpHeaders.Authorization])
                }
            } finally {
                innerTube.close()
                client.close()
            }
        }

    @Test
    fun authenticatedMutationsRejectCallerEnabledRedirects() =
        runBlocking {
            for (status in listOf(HttpStatusCode.TemporaryRedirect, HttpStatusCode.PermanentRedirect)) {
                val engine =
                    MockEngine { request ->
                        if (request.url.host == "www.example.test") {
                            respond("{}")
                        } else {
                            respond("", status, headersOf(HttpHeaders.Location, "https://www.example.test/collect"))
                        }
                    }
                val client =
                    HttpClient(engine) {
                        install(ContentNegotiation) { json() }
                        install(HttpRedirect) { checkHttpMethod = false }
                    }
                val innerTube = InnerTube(client).also { it.cookie = "SAPISID=test-value" }
                try {
                    for (explicitSession in listOf(false, true)) {
                        mutateComments(innerTube, explicitSession).forEach { assertEquals(status, it.status) }
                    }
                    assertEquals(6, engine.requestHistory.size)
                    assertTrue(engine.requestHistory.all { it.url.host == "www.youtube.com" })
                } finally {
                    innerTube.close()
                    client.close()
                }
            }
        }

    @Test
    fun invalidVideoIdsFailBeforeSendingARequestWithBothOverloads() =
        runBlocking {
            val engine = MockEngine { error("Invalid video IDs must not send requests") }
            val client = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val innerTube = InnerTube(client)
            try {
                for (videoId in listOf("", " ", "short", "aB0_-1234567", "aB0_-12345/", "aB0_-12345é", "a".repeat(128))) {
                    assertFailsWith<IllegalArgumentException> {
                        innerTube.createComment(YouTubeClient.WEB, videoId, "Comment text")
                    }
                    assertFailsWith<IllegalArgumentException> {
                        innerTube.createComment(YouTubeClient.WEB, videoId, "Comment text", innerTube.sessionSnapshot())
                    }
                }
                assertTrue(engine.requestHistory.isEmpty())
            } finally {
                innerTube.close()
                client.close()
            }
        }

    @Test
    fun mutationsDoNotRetryServerFailures() =
        runBlocking {
            val engine = MockEngine { respond("{}", HttpStatusCode.ServiceUnavailable) }
            val client = HttpClient(engine) { install(ContentNegotiation) { json() } }
            val innerTube = InnerTube(client).also { it.cookie = "SAPISID=test-value" }
            try {
                mutateComments(innerTube, explicitSession = true).forEach { assertEquals(HttpStatusCode.ServiceUnavailable, it.status) }
                assertEquals(3, engine.requestHistory.size)
            } finally {
                innerTube.close()
                client.close()
            }
        }

    private suspend fun mutateComments(
        innerTube: InnerTube,
        explicitSession: Boolean,
    ) = if (explicitSession) {
        val session = innerTube.sessionSnapshot()
        listOf(
            innerTube.performCommentAction(YouTubeClient.WEB, "opaque-action", session),
            innerTube.createComment(YouTubeClient.WEB, "aB0_-123456", "Comment text", session),
            innerTube.createCommentReply(YouTubeClient.WEB, "opaque-reply", "Reply text", session),
        )
    } else {
        listOf(
            innerTube.performCommentAction(YouTubeClient.WEB, "opaque-action"),
            innerTube.createComment(YouTubeClient.WEB, "aB0_-123456", "Comment text"),
            innerTube.createCommentReply(YouTubeClient.WEB, "opaque-reply", "Reply text"),
        )
    }
}
