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

package me.knighthat.kreate3.playback

import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.model.Origin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class JellyfinHlsTest {

    private val song = QueuedSong(Origin.JELLYFIN, "song1")
    private val playlist = HlsAddress.playlist(song, StreamQuality.MEDIUM)

    private val server = "https://media.example/Audio/song1/main.m3u8?ApiKey=secret"
    private val text = """
        #EXTM3U
        #EXT-X-PLAYLIST-TYPE:VOD
        #EXT-X-TARGETDURATION:3
        #EXTINF:3.000000, nodesc
        hls1/main/0.ts?PlaySessionId=a&ApiKey=secret
        #EXTINF:2.500000, nodesc
        hls1/main/1.ts?PlaySessionId=a&ApiKey=secret
        #EXT-X-ENDLIST
    """.trimIndent()

    private var asked = 0
    private var fetched = 0

    private val hls = JellyfinHls(
        url = { _, _ ->
            asked++
            server
        },
        fetch = {
            fetched++
            text
        },
    )

    @Test
    fun anAddressIsReadBackFromItsUri() {
        val segment = HlsAddress.segment(song, StreamQuality.LOW, 12)

        assertEquals(segment, HlsAddress.of(segment.uri))
        assertEquals(playlist, HlsAddress.of(playlist.uri))
        assertEquals(12, segment.index)
        assertNull(playlist.index)
    }

    @Test
    fun otherAddressesAreNotParts() {
        assertNull(HlsAddress.of(song.uri))
        assertNull(HlsAddress.of(song.copy(quality = StreamQuality.HIGH).uri))
        assertNull(HlsAddress.of(com.eygraber.uri.Uri.parse("kreate://JELLYFIN/song1/NOPE/index.m3u8")))
        assertNull(HlsAddress.of(com.eygraber.uri.Uri.parse("kreate://JELLYFIN/song1/LOW/notes.txt")))
    }

    @Test
    fun theQualityIsInTheAddressSoCopiesStayApart() {
        assertEquals(
            "kreate://JELLYFIN/song1/HIGH/3.ts",
            HlsAddress.segment(song, StreamQuality.HIGH, 3).uri.toString(),
        )
    }

    @Test
    fun segmentsAreListedByAddressesOfTheApp() {
        val rewritten = hls.playlist(playlist)!!.decodeToString()

        assertEquals(
            listOf(
                "#EXTM3U",
                "#EXT-X-PLAYLIST-TYPE:VOD",
                "#EXT-X-TARGETDURATION:3",
                "#EXTINF:3.000000, nodesc",
                "kreate://JELLYFIN/song1/MEDIUM/0.ts",
                "#EXTINF:2.500000, nodesc",
                "kreate://JELLYFIN/song1/MEDIUM/1.ts",
                "#EXT-X-ENDLIST",
            ),
            rewritten.lines(),
        )
        // The token stays out of what the player and the caches see
        assert("secret" !in rewritten)
    }

    @Test
    fun aSegmentIsReadFromWhereTheServerKeepsIt() {
        hls.playlist(playlist)

        assertEquals(
            "https://media.example/Audio/song1/hls1/main/1.ts?PlaySessionId=a&ApiKey=secret",
            hls.segment(HlsAddress.segment(song, StreamQuality.MEDIUM, 1)),
        )
        assertEquals(1, fetched)
    }

    @Test
    fun theServersPlaylistIsReadAgainWhenTheSegmentsAreNotKnown() {
        // The playlist the player has came from the cache, nothing was asked of the server
        val segment = HlsAddress.segment(song, StreamQuality.MEDIUM, 0)

        assertEquals(
            "https://media.example/Audio/song1/hls1/main/0.ts?PlaySessionId=a&ApiKey=secret",
            hls.segment(segment),
        )
        assertEquals(1, fetched)
        // Known now
        hls.segment(HlsAddress.segment(song, StreamQuality.MEDIUM, 1))
        assertEquals(1, fetched)
    }

    @Test
    fun aSegmentTheServerHasNoneOfIsNotFound() {
        hls.playlist(playlist)

        assertNull(hls.segment(HlsAddress.segment(song, StreamQuality.MEDIUM, 2)))
    }

    @Test
    fun theQualitiesOfASongAreKeptApart() {
        hls.playlist(playlist)

        // Another quality is another playlist
        hls.segment(HlsAddress.segment(song, StreamQuality.LOW, 0))
        assertEquals(2, asked)
    }

    @Test
    fun aServerThatIsOffGivesNothing() {
        val off = JellyfinHls(url = { _, _ -> null }, fetch = { error("Not asked") })

        assertNull(off.playlist(playlist))
        assertNull(off.segment(HlsAddress.segment(song, StreamQuality.MEDIUM, 0)))
    }

    @Test
    fun somethingThatIsNotAPlaylistIsRefused() {
        val html = JellyfinHls(url = { _, _ -> server }, fetch = { "<html></html>" })

        try {
            html.playlist(playlist)
            error("Read as a playlist")
        } catch (_: IllegalArgumentException) {
        }
    }
}
