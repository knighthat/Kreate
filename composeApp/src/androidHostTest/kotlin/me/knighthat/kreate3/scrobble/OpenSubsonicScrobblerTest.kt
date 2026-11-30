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

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.provider.opensubsonic.ServerException
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** [QueuedScrobbler] as it reports plays to an OpenSubsonic server. */
class OpenSubsonicScrobblerTest {

    @get:Rule
    val folder = TemporaryFolder()

    /** Every request made: the song's id and when it was played, `null` for playing now. */
    private val sent = mutableListOf<Pair<String, Instant?>>()

    /** What the server answers a request about a song, accepting it when `null`. */
    private var refusal: (String) -> ServerCheck? = { null }
    private var isOn = true
    private var retries = 0
    private val job = Job()

    private val queue by lazy { ListenQueue(folder.root.toOkioPath(), "queue.json") }
    private val scrobbler by lazy {
        QueuedScrobbler(
            name = "OpenSubsonic",
            service = OpenSubsonicScrobbleService { songId, playedAt ->
                sent += songId to playedAt
                refusal(songId)?.let { throw ServerException(it) }
                isOn
            },
            queue = queue,
            settings = FakeSettings(),
            retries = { retries++ },
            failures = { _, _ -> },
            network = { true },
            scope = CoroutineScope(job + Dispatchers.Default),
        )
    }

    private val startedAt = Instant.fromEpochSeconds(1_700_000_000)

    /** Waits for what the scrobbler does on its own. */
    private suspend fun settle() = job.job.children.toList().joinAll()

    private fun track(songId: String) = ScrobbleTrack(
        title = "Neon Coast",
        artist = "Aurora",
        album = null,
        duration = 20.seconds,
        origin = Origin.OPEN_SUBSONIC,
        songId = songId,
    )

    private suspend fun listen(songId: String, at: Long = 0) {
        scrobbler.listened(track(songId), startedAt + at.seconds)
        settle()
    }

    private suspend fun waiting() = queue.list(PROFILE).map { it.songId }

    /** Fills the queue while the server can't be reached. */
    private suspend fun listenOffline(vararg songIds: String) {
        refusal = { ServerCheck.Unreachable("away") }
        songIds.forEachIndexed { index, id -> listen(id, at = index * 300L) }
        refusal = { null }
        sent.clear()
    }

    @Test
    fun theSongPlayingNowIsToldById() = runBlocking {
        scrobbler.nowPlaying(track("s1"))
        settle()

        assertEquals(listOf("s1" to null), sent)
    }

    @Test
    fun waitingPlaysGoOneByOneWithTheirOwnTimes() = runBlocking {
        listenOffline("s1", "s2")

        assertEquals(FlushResult.DONE, scrobbler.flush())
        assertEquals(listOf("s1" to startedAt, "s2" to startedAt + 300.seconds), sent)
        assertEquals(emptyList<String?>(), waiting())
    }

    @Test
    fun aPlayWaitsWhileTheServerCannotBeReached() = runBlocking {
        refusal = { ServerCheck.Unreachable("away") }
        listen("s1")

        assertEquals(listOf<String?>("s1"), waiting())
        assertEquals(1, retries)
    }

    @Test
    fun aPlayWaitsWhenTheServerIsTurnedOffMeanwhile() = runBlocking {
        isOn = false
        listen("s1")

        assertEquals(listOf<String?>("s1"), waiting())
    }

    @Test
    fun aSongTheServerNoLongerHasIsDroppedAlone() = runBlocking {
        listenOffline("gone", "s2")
        refusal = { if (it == "gone") ServerCheck.Rejected(70, "Not found") else null }

        assertEquals(FlushResult.DONE, scrobbler.flush())
        assertEquals(listOf("gone", "s2"), sent.map { it.first })
        assertEquals(emptyList<String?>(), waiting())
    }

    @Test
    fun aRefusedSignInKeepsThePlaysAndIsNotTriedAgain() = runBlocking {
        refusal = { ServerCheck.Rejected(40, "Wrong username or password") }
        listen("s1")
        listen("s2", at = 300)

        assertEquals(1, sent.size)
        assertEquals(listOf<String?>("s1", "s2"), waiting())
        assertEquals(0, retries)
    }

    @Test
    fun anyOtherRefusalIsTriedAgainLater() = runBlocking {
        refusal = { ServerCheck.Rejected(0, "Busy") }
        listen("s1")

        assertEquals(listOf<String?>("s1"), waiting())
        assertEquals(1, retries)
    }

    private class FakeSettings : ScrobblerSettings {

        override val signedIn = flowOf(PROFILE to "account")

        override suspend fun isEnabled() = true

        override suspend fun allows(origin: Origin) = origin == Origin.OPEN_SUBSONIC

        override suspend fun profileId() = PROFILE

        override suspend fun account() = ScrobblerAccount(PROFILE, "account", "signature")

        override suspend fun signIn(user: String, token: String) = Unit

        override suspend fun signOut() = Unit
    }

    private companion object {

        const val PROFILE = "profile"
    }
}
