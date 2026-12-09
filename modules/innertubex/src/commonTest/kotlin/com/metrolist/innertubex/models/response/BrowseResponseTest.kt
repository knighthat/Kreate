package com.metrolist.innertubex.models.response

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class BrowseResponseTest {
    @Test
    fun decodesResponseContextWithoutIncludingVisitorInDiagnostics() {
        // Reduced from the first and continuation responses recorded for Metrolist #5395.
        for (payload in listOf(
            """
            {
              "responseContext": {"visitorData": "page-visitor"},
              "contents": {"twoColumnBrowseResultsRenderer": {}}
            }
            """.trimIndent(),
            """
            {
              "responseContext": {"visitorData": "page-visitor"},
              "onResponseReceivedActions": [
                {"appendContinuationItemsAction": {"continuationItems": []}}
              ]
            }
            """.trimIndent(),
        )) {
            val response = Json.decodeFromString<BrowseResponse>(payload)

            assertEquals(
                "page-visitor",
                response.responseContext
                    ?.get("visitorData")
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals(response.responseContext, Json.encodeToJsonElement(response).jsonObject["responseContext"])
            assertFalse(response.toString().contains("page-visitor"))
        }
        assertNull(Json.decodeFromString<BrowseResponse>("{}").responseContext)
        assertNull(Json.decodeFromString<BrowseResponse>("""{"responseContext":null}""").responseContext)
    }

    @Test
    fun decodesResponsivePlaylistHeaderAndMicroformatDescription() {
        val response =
            Json.decodeFromString<BrowseResponse>(
                """
                {
                  "header": {
                    "musicResponsiveHeaderRenderer": {
                      "description": {"runs": [{"text": "Header description"}]}
                    }
                  },
                  "microformat": {
                    "microformatDataRenderer": {"description": "Microformat description"}
                  }
                }
                """.trimIndent(),
            )

        val headerDescription =
            response.header
                ?.musicResponsiveHeaderRenderer
                ?.get("description")
                ?.jsonObject
                ?.get("runs")
                ?.jsonArray
                ?.first()
                ?.jsonObject
                ?.get("text")
                ?.jsonPrimitive
                ?.content
        val microformatDescription =
            response.microformat
                ?.get("microformatDataRenderer")
                ?.jsonObject
                ?.get("description")
                ?.jsonPrimitive
                ?.content

        assertEquals("Header description", headerDescription)
        assertEquals("Microformat description", microformatDescription)
    }
}
