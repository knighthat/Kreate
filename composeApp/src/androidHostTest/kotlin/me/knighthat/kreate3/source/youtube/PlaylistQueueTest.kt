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

package me.knighthat.kreate3.source.youtube

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import me.knighthat.kreate3.constant.QueueAction
import me.knighthat.kreate3.playback.QueueContinuation
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.provider.youtube.YouTubeQueueStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Collections

@RunWith(RobolectricTestRunner::class)
class PlaylistQueueTest {

    private val requests: MutableList<String> = Collections.synchronizedList(mutableListOf())

    // Every request is refused, what is queued without one is what counts here
    private val provider = YouTubeProvider(
        HttpClient(MockEngine { request ->
            requests += request.body.toByteArray().decodeToString()
            respond(content = "{}", status = HttpStatusCode.TooManyRequests)
        }),
        Json,
        // Nobody is signed in
        cookies = { "" },
        pageId = { "" },
        // The setting needs Koin, which tests don't start
        region = { "US" },
    )

    private val songs = listOf("v1", "v2").map { id ->
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(MediaMetadata.Builder().setIsPlayable(true).build())
            .build()
    }

    private fun queue(action: QueueAction, shuffle: YouTubeQueueStart? = null) = runBlocking {
        provider.playlistQueue(
            playlistId = "PL1",
            action = action,
            shuffle = shuffle,
            disliked = { emptySet() },
            songs = { songs },
            continuation = { "T" },
        )
    }

    @Test
    fun shuffleWithoutShufflePlayTakesOnlyTheSongsAtHand() {
        val (played, part) = queue(QueueAction.SHUFFLE)

        assertEquals(QueueAction.SHUFFLE, played)
        assertEquals(songs, part.items)
        assertNull(part.next)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun shuffleThatYouTubeCantGiveTakesTheSongsAtHand() {
        val start = YouTubeQueueStart(playlistId = "PL1", params = "shuffled")

        val (played, part) = queue(QueueAction.SHUFFLE, start)

        assertEquals(QueueAction.SHUFFLE, played)
        assertEquals(songs, part.items)
        assertNull(part.next)
        assertTrue(requests.single().contains("\"params\":\"shuffled\""))
    }

    @Test
    fun otherActionsGoOnWithTheRestOfThePlaylist() {
        val (played, part) = queue(QueueAction.PLAY, YouTubeQueueStart("PL1", "shuffled"))

        assertEquals(QueueAction.PLAY, played)
        assertEquals(songs, part.items)
        assertEquals(QueueContinuation.YouTubePlaylist("PL1", "T"), part.next)
        assertTrue(requests.isEmpty())
    }
}
