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

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import me.knighthat.kreate3.listenbrainz.ListenBrainzClient
import me.knighthat.kreate3.model.Origin
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** [QueuedScrobbler] as it sends to ListenBrainz. */
class ListenBrainzScrobblerTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val settings = FakeSettings()
    private val sent = mutableListOf<String>()
    private var status = HttpStatusCode.OK
    private var answer = """{"status":"ok"}"""
    private var retries = 0
    private val failures = mutableListOf<FlushResult>()
    private val replies = mutableListOf<FlushResult>()
    private var isOnline = true
    private val job = Job()

    private val queue by lazy { ListenQueue(folder.root.toOkioPath(), "queue.json") }
    private val client by lazy {
        val engine = MockEngine { request ->
            sent += (request.body as? TextContent)?.text.orEmpty()
            respond(answer, status)
        }
        ListenBrainzClient(HttpClient(engine), "1.0", minInterval = Duration.ZERO)
    }
    private val scrobbler by lazy {
        QueuedScrobbler(
            name = "ListenBrainz",
            service = ListenBrainzService(client),
            queue = queue,
            settings = settings,
            retries = { retries++ },
            failures = { failure, isReply -> (if (isReply) replies else failures) += failure },
            network = { isOnline },
            scope = CoroutineScope(job + Dispatchers.Default),
        )
    }

    private val track = ScrobbleTrack("Aurora", "Neon Coast", null, 200.seconds, Origin.YOUTUBE)
    private val startedAt = Instant.fromEpochSeconds(1_700_000_000)

    /** Waits for what the scrobbler does on its own. */
    private suspend fun settle() = job.job.children.toList().joinAll()

    private suspend fun listen(at: Long = 0) {
        scrobbler.listened(track, startedAt + at.seconds)
        settle()
    }

    @Test
    fun aListenIsSentAndLeavesTheQueue() = runBlocking {
        listen()

        assertTrue("\"single\"" in sent.single())
        assertEquals(emptyList<QueuedListen>(), queue.list(PROFILE))
        assertEquals(0, retries)
    }

    @Test
    fun listensWaitWhileTheServerFailsThenGoTogether() = runBlocking {
        status = HttpStatusCode.ServiceUnavailable
        listen(0)
        listen(300)

        assertEquals(2, queue.list(PROFILE).size)
        assertEquals(2, retries)

        status = HttpStatusCode.OK
        sent.clear()
        assertEquals(FlushResult.DONE, scrobbler.flush())
        assertTrue("\"import\"" in sent.single())
        assertEquals(emptyList<QueuedListen>(), queue.list(PROFILE))
    }

    @Test
    fun aRejectedTokenKeepsTheListensAndIsNotTriedAgain() = runBlocking {
        status = HttpStatusCode.Unauthorized
        listen(0)
        listen(300)

        assertEquals(1, sent.size)
        assertEquals(2, queue.list(PROFILE).size)
        assertEquals("token", scrobbler.rejectedToken.value)
        // Told once, not for each listen after
        assertEquals(listOf(FlushResult.SIGN_IN_REJECTED), failures)
        assertEquals(0, retries)
    }

    @Test
    fun anUnverifiedEmailKeepsTheListensAndTheNextOneTriesAgain() = runBlocking {
        status = HttpStatusCode.Unauthorized
        answer = """{"code":401,"error":"No verified email address"}"""
        listen(0)
        listen(300)

        assertEquals(2, sent.size)
        assertEquals(List(2) { FlushResult.EMAIL_NOT_VERIFIED }, failures)
        assertEquals(null, scrobbler.rejectedToken.value)
        assertEquals(2, queue.list(PROFILE).size)

        // Verified meanwhile
        status = HttpStatusCode.OK
        answer = """{"status":"ok"}"""
        listen(600)

        assertEquals(emptyList<QueuedListen>(), queue.list(PROFILE))
    }

    @Test
    fun aSongPlayingNowOnlyReportsWhatIsWrongWithTheAccount() = runBlocking {
        status = HttpStatusCode.ServiceUnavailable
        scrobbler.nowPlaying(track)
        settle()
        assertEquals(emptyList<FlushResult>(), failures)

        status = HttpStatusCode.Unauthorized
        scrobbler.nowPlaying(track)
        settle()
        assertEquals(listOf(FlushResult.SIGN_IN_REJECTED), failures)
    }

    @Test
    fun nothingIsSentOfflineAndOnlyAUserAskingHearsOfIt() = runBlocking {
        isOnline = false
        scrobbler.nowPlaying(track)
        listen()

        assertTrue(sent.isEmpty())
        assertEquals(1, queue.list(PROFILE).size)
        assertEquals(1, retries)
        assertEquals(emptyList<FlushResult>(), failures + replies)

        assertEquals(FlushResult.NO_NETWORK, scrobbler.sendNow())
        assertEquals(listOf(FlushResult.NO_NETWORK), replies)
        assertTrue(sent.isEmpty())
    }

    @Test
    fun aUserAskingIsAnsweredEveryTime() = runBlocking {
        status = HttpStatusCode.Unauthorized
        listen()
        repeat(2) { scrobbler.sendNow() }

        assertEquals(List(2) { FlushResult.SIGN_IN_REJECTED }, replies)
    }

    @Test
    fun aRejectedListenIsDropped() = runBlocking {
        status = HttpStatusCode.BadRequest
        listen()

        assertEquals(emptyList<QueuedListen>(), queue.list(PROFILE))
    }

    @Test
    fun nothingIsKeptForASourceThatIsNotSent() = runBlocking {
        settings.origins = emptySet()
        listen()
        scrobbler.nowPlaying(track)
        settle()

        assertTrue(sent.isEmpty())
        assertEquals(emptyList<QueuedListen>(), queue.list(PROFILE))
    }

    @Test
    fun nothingIsKeptWhileSignedOut() = runBlocking {
        settings.user.value = null
        listen()

        assertEquals(emptyList<QueuedListen>(), queue.list(PROFILE))
    }

    @Test
    fun signingInAsSomeoneElseDropsWhatWaited() = runBlocking {
        status = HttpStatusCode.ServiceUnavailable
        listen()
        status = HttpStatusCode.OK
        answer = """{"valid":true,"user_name":"other"}"""

        ListenBrainz(client, scrobbler).signIn(" next ")
        settle()

        assertEquals("other", settings.user.value)
        assertEquals(emptyList<QueuedListen>(), queue.list(PROFILE))
    }

    @Test
    fun signingOutDropsWhatWaited() = runBlocking {
        status = HttpStatusCode.ServiceUnavailable
        listen()

        scrobbler.signOut()

        assertEquals(emptyList<QueuedListen>(), queue.list(PROFILE))
        assertEquals(null, settings.signedIn.first())
    }

    private class FakeSettings : ScrobblerSettings {

        val user = MutableStateFlow<String?>("coast")
        var token = "token"
        var origins = Origin.entries.toSet()

        override val signedIn
            get() = MutableStateFlow(user.value?.let { PROFILE to it })

        override suspend fun isEnabled() = true

        override suspend fun allows(origin: Origin) = origin in origins

        override suspend fun profileId() = PROFILE

        override suspend fun account() =
            user.value?.let { ScrobblerAccount(PROFILE, it, token) }

        override suspend fun signIn(user: String, token: String) {
            this.user.value = user.ifEmpty { null }
            this.token = token
        }

        override suspend fun signOut() = signIn("", "")
    }

    private companion object {

        const val PROFILE = "profile"
    }
}
