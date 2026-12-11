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


package me.knighthat.kreate3.scrobble

import kotlinx.coroutines.runBlocking
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.provider.opensubsonic.ServerException
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Instant

/** What [JellyfinScrobbleService] tells the queue about each answer of the server. */
class JellyfinScrobbleServiceTest {

    private val track = ScrobbleTrack("Song", "Artist", null, null, Origin.JELLYFIN, "s1")
    private val listen = QueuedListen("u", 100, "Song", "Artist", songId = "s1")

    private fun service(result: () -> Boolean) = JellyfinScrobbleService { _, _ -> result() }

    private fun refusing(check: ServerCheck) =
        JellyfinScrobbleService { _, _ -> throw ServerException(check) }

    @Test
    fun theSongPlayingNowAndAPlayAreSentWithTheirTime() = runBlocking<Unit> {
        val sent = mutableListOf<Pair<String, Instant?>>()
        val service = JellyfinScrobbleService { id, at -> sent += id to at; true }

        assertEquals(SendResult.Accepted, service.nowPlaying("", track))
        assertEquals(SendResult.Accepted, service.submit("", listOf(listen)))
        assertEquals(listOf("s1" to null, "s1" to Instant.fromEpochSeconds(100)), sent)
    }

    @Test
    fun aServerThatIsOffKeepsTheListenWaiting() = runBlocking<Unit> {
        assertEquals(SendResult.Unreachable, service { false }.submit("", listOf(listen)))
    }

    @Test
    fun answersBecomeResults() = runBlocking<Unit> {
        assertEquals(
            SendResult.SignInRejected,
            refusing(ServerCheck.Rejected(401, "")).submit("", listOf(listen)),
        )
        assertEquals(
            SendResult.Rejected,
            refusing(ServerCheck.Rejected(404, "")).submit("", listOf(listen)),
        )
        assertEquals(
            SendResult.Refused,
            refusing(ServerCheck.Rejected(500, "")).submit("", listOf(listen)),
        )
    }
}
