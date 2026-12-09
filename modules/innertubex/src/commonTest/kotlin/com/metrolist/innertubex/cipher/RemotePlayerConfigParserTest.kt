package com.metrolist.innertubex.cipher

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

class RemotePlayerConfigParserTest {
    @Test
    fun rejectsExcessiveDepthBeforeNormalAndLegacyParsing() {
        val nested = "[".repeat(16) + "0" + "]".repeat(16)
        assertIs<RemotePlayerConfigParser.ParseResult.Failure>(
            RemotePlayerConfigParser.parse("""{"schemaVersion":1,"players":{},"ignored":$nested}"""),
        )
        assertNull(
            RemotePlayerConfigParser.parseLegacySignatureTimestamp("""{"sts":20613,"ignored":$nested}""", "16ee6936"),
        )
    }

    @Test
    fun countsIgnoredArrayValuesAndObjectKeysBeforeParsing() {
        val array = List(16 * 1024) { "0" }.joinToString(",", "[", "]")
        val obj = List(8192) { "\"key$it\":0" }.joinToString(",", "{", "}")
        for (ignored in listOf(array, obj)) {
            assertIs<RemotePlayerConfigParser.ParseResult.Failure>(
                RemotePlayerConfigParser.parse("""{"schemaVersion":1,"players":{},"ignored":$ignored}"""),
            )
            assertNull(
                RemotePlayerConfigParser.parseLegacySignatureTimestamp("""{"sts":20613,"ignored":$ignored}""", "16ee6936"),
            )
        }
    }

    @Test
    fun boundsUtf8BytesForBothParserEntrypoints() {
        val ignored = "\u20ac".repeat(4 * 1024 * 1024 / 3)
        assertIs<RemotePlayerConfigParser.ParseResult.Failure>(
            RemotePlayerConfigParser.parse("""{"schemaVersion":1,"players":{},"ignored":"$ignored"}"""),
        )
        assertNull(
            RemotePlayerConfigParser.parseLegacySignatureTimestamp("""{"sts":20613,"ignored":"$ignored"}""", "16ee6936"),
        )
    }

    @Test
    fun acceptsBoundedIgnoredStructuresAndEscapedStringContents() {
        val ignored = """{"array":[true,null,0,{"string":"[{\\\"}]}\ud83d\ude00"}]}"""
        assertIs<RemotePlayerConfigParser.ParseResult.Success>(
            RemotePlayerConfigParser.parse("""{"schemaVersion":1,"players":{},"ignored":$ignored}"""),
        )
        assertEquals(
            20613,
            RemotePlayerConfigParser.parseLegacySignatureTimestamp("""{"sts":20613,"ignored":$ignored}""", "16ee6936"),
        )
    }

    @Test
    fun parsesZemerEntryAndAlias() {
        val result =
            assertIs<RemotePlayerConfigParser.ParseResult.Success>(
                RemotePlayerConfigParser.parse(
                    """
                    {
                      "schemaVersion": 1,
                      "players": {
                        "16ee6936": {
                          "sig": "mP(4,155,INPUT)",
                          "nClass": "Yx",
                          "sts": 20613,
                          "aliases": ["ca366632"]
                        }
                      }
                    }
                    """.trimIndent(),
                ),
            )

        val config = result.configs.getValue("16ee6936")
        assertSame(config, result.configs.getValue("ca366632"))
        assertEquals("mP(4,155,INPUT)", config.signatureExpression)
        assertEquals("Yx", config.nClass)
        assertEquals(20613, config.signatureTimestamp)
    }

    @Test
    fun rejectsFutureSchema() {
        assertIs<RemotePlayerConfigParser.ParseResult.Failure>(
            RemotePlayerConfigParser.parse("""{"schemaVersion":2,"players":{}}"""),
        )
    }

    @Test
    fun buildsFaradayCanonicalCipherPlayerUrl() {
        assertEquals(
            "https://www.youtube.com/s/player/66a6ea83/player_ias.vflset/en_GB/base.js",
            faradayCipherPlayerUrl(
                "https://www.youtube.com/s/player/66a6ea83/player_es6.vflset/pl_PL/base.js",
            ),
        )
    }

    @Test
    fun canonicalizesEveryVariantOfAPlayerBuild() {
        val ias = "https://www.youtube.com/s/player/66a6ea83/player_ias.vflset/en_GB/base.js"
        listOf(
            "player_ias.vflset/pl_PL/base.js",
            "player_ias.vflset/es_419/base.js",
            "player_es6.vflset/en_US/base.js",
            "player_embed_es6.vflset/en_US/base.js",
            "player_ias_tce.vflset/en_US/base.js",
            "tv-player-ias.vflset/tv-player-ias.js",
        ).forEach { assertEquals(ias, canonicalPlayerUrl("https://www.youtube.com/s/player/66a6ea83/$it")) }
        for (unknown in listOf(
            "https://www.youtube.com/s/player/not-a-hash/x.vflset/base.js",
            "https://www.youtube.com/s/player/66a6ea83/base.js",
        )) {
            assertEquals(unknown, canonicalPlayerUrl(unknown))
        }
    }

    @Test
    fun parsesLegacyNestedSignatureTimestamp() {
        assertEquals(
            20613,
            RemotePlayerConfigParser.parseLegacySignatureTimestamp(
                """{"playerHash":"16ee6936","player":{"sts":20613}}""",
                expectedPlayerHash = "16ee6936",
            ),
        )
    }
}
