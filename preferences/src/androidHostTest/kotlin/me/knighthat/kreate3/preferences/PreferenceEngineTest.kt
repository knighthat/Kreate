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

package me.knighthat.kreate3.preferences

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okio.Path
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * [PreferenceEngine] together with the [Preference]s it serves.
 */
class PreferenceEngineTest {

    private class MemoryStorage : PreferenceStorage {
        val profiles = ConcurrentHashMap<String, Map<String, Any>>()
        val writes: MutableList<Pair<String, Map<String, Any?>>> =
            Collections.synchronizedList(mutableListOf())
        var failReads = false

        /** How many write attempts fail from now on */
        val failingWrites = AtomicInteger()
        val writeAttempts = AtomicInteger()

        override suspend fun read(profileId: String): Map<String, Any> {
            if (failReads) throw IllegalStateException("Unreadable")
            return profiles[profileId].orEmpty()
        }

        override suspend fun write(profileId: String, changes: Map<String, Any?>) {
            writeAttempts.incrementAndGet()
            if (failingWrites.getAndDecrement() > 0) throw IOException("Full")
            writes += profileId to changes
            val current = profiles[profileId].orEmpty().toMutableMap()
            changes.forEach { (name, value) ->
                if (value == null) current -= name else current[name] = value
            }
            profiles[profileId] = current
        }

        override suspend fun delete(profileId: String) {
            profiles -= profileId
        }

        override fun reasonOf(error: Exception): PreferenceFailure.Reason =
            if (error is IOException) PreferenceFailure.Reason.STORAGE else PreferenceFailure.Reason.UNKNOWN
    }

    private lateinit var root: Path
    private lateinit var scope: CoroutineScope
    private val storage = MemoryStorage()
    private lateinit var profiles: ProfileManager
    private lateinit var engine: PreferenceEngine

    private fun eventually(check: () -> Boolean) = runBlocking {
        withTimeout(5.seconds) { while (!check()) delay(10.milliseconds) }
    }

    private fun volume() = Preference("volume", 5, codec<Int, Int>({ it }, { it }), engine)

    private fun nextFailure(): PreferenceFailure =
        runBlocking { withTimeout(5.seconds) { engine.failures.first() } }

    private fun start() {
        profiles = ProfileManager(scope, root, storage)
        engine = PreferenceEngine(profiles, scope)
        runBlocking { withTimeout(5.seconds) { engine.awaitLoaded() } }
    }

    @Before
    fun setUp() {
        root = tempDirectory("engine")
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    @After
    fun tearDown() {
        scope.cancel()
        root.deleteRecursively()
    }

    @Test
    fun theValueOfTheActiveProfileIsLoaded() {
        storage.profiles[Profile.DEFAULT_ID] = mapOf("volume" to 7)
        start()

        assertEquals(7, volume().value)
    }

    @Test
    fun itIsLoadedOnceAProfileIs() {
        // No profile yet, nothing loads
        val waiting =
            PreferenceEngine(
                storage,
                flowOf(null),
                FailureReports(),
                PreferenceFailure.Store.SETTINGS,
                scope
            )
        start()

        assertFalse(waiting.isLoaded)
        assertTrue(engine.isLoaded)
    }

    @Test
    fun anUnreadableValueFallsBackToTheDefault() {
        storage.profiles[Profile.DEFAULT_ID] = mapOf("volume" to "loud")
        start()

        assertEquals(5, volume().value)
    }

    @Test
    fun anUnreadableFileGivesDefaults() {
        storage.failReads = true
        start()

        assertEquals(5, volume().value)
    }

    @Test
    fun anUnreadableFileIsReported() {
        storage.failReads = true
        start()

        val failure = nextFailure()
        assertEquals(PreferenceFailure.Store.SETTINGS, failure.store)
        assertEquals(false, failure.saving)
        assertEquals(PreferenceFailure.Reason.UNKNOWN, failure.reason)
    }

    @Test
    fun aFailedWriteIsTriedAgain() {
        start()
        val volume = volume()
        storage.failingWrites.set(2)

        volume.update(8)
        runBlocking { engine.flush() }

        assertEquals(3, storage.writeAttempts.get())
        assertEquals(8, volume.value)
        assertEquals(mapOf("volume" to 8), storage.profiles[Profile.DEFAULT_ID])
    }

    @Test
    fun aWriteFailingEveryAttemptGoesBackToTheStoredValue() {
        storage.profiles[Profile.DEFAULT_ID] = mapOf("volume" to 7)
        start()
        val volume = volume()
        storage.failingWrites.set(Int.MAX_VALUE)

        volume.update(8)
        val failure = nextFailure()

        assertEquals(true, failure.saving)
        assertEquals(PreferenceFailure.Reason.STORAGE, failure.reason)
        assertEquals(3, storage.writeAttempts.get())
        assertEquals(7, volume.value)
    }

    @Test
    fun aChangeMadeWhileAWriteFailsIsKept() {
        storage.profiles[Profile.DEFAULT_ID] = mapOf("volume" to 7)
        start()
        val volume = volume()
        storage.failingWrites.set(Int.MAX_VALUE)

        volume.update(8)
        eventually { storage.writeAttempts.get() > 0 }
        volume.update(9)
        nextFailure()

        assertEquals(9, volume.value)
    }

    @Test
    fun aChangeShowsAtOnceAndIsSavedLater() {
        start()
        val volume = volume()

        volume.update(8)

        assertEquals(8, volume.value)
        eventually { storage.profiles[Profile.DEFAULT_ID] == mapOf("volume" to 8) }
    }

    @Test
    fun rapidChangesAreSavedOnce() {
        start()
        val volume = volume()

        volume.update(6)
        volume.update { it + 1 }
        volume.update(8)
        eventually { storage.writes.isNotEmpty() }
        Thread.sleep(400)

        assertEquals(listOf(Profile.DEFAULT_ID to mapOf("volume" to 8)), storage.writes.toList())
    }

    @Test
    fun flushingSavesWithoutWaiting() {
        start()
        val volume = volume()

        volume.update(9)
        runBlocking { engine.flush() }

        assertEquals(mapOf("volume" to 9), storage.profiles[Profile.DEFAULT_ID])
    }

    @Test
    fun theDefaultIsNotStored() {
        storage.profiles[Profile.DEFAULT_ID] = mapOf("volume" to 7)
        start()
        val volume = volume()

        volume.reset()
        runBlocking { engine.flush() }

        assertEquals(listOf(Profile.DEFAULT_ID to mapOf("volume" to null)), storage.writes.toList())
        assertEquals(emptyMap<String, Any>(), storage.profiles[Profile.DEFAULT_ID])
    }

    @Test
    fun settingTheSameValueSavesNothing() {
        start()
        val volume = volume()

        volume.update(5)
        volume.update { it }
        runBlocking { engine.flush() }

        assertTrue(storage.writes.isEmpty())
    }

    @Test
    fun aChangeMadeBeforeASwitchIsSavedToItsProfile() {
        storage.profiles["other"] = mapOf("volume" to 2)
        start()
        val volume = volume()

        volume.update(9)
        runBlocking {
            profiles.add("other")
            profiles.switchTo("other")
        }

        eventually { volume.value == 2 }
        assertEquals(mapOf("volume" to 9), storage.profiles[Profile.DEFAULT_ID])
        assertEquals(listOf(Profile.DEFAULT_ID), storage.writes.map { it.first })
    }

    @Test
    fun aProfileWithoutTheValueShowsTheDefault() {
        storage.profiles[Profile.DEFAULT_ID] = mapOf("volume" to 7)
        start()
        val volume = volume()

        runBlocking {
            profiles.add("other")
            profiles.switchTo("other")
        }

        eventually { volume.value == 5 }
    }

    @Test
    fun resetTakesSettingsBackToDefaultsAndKeepsTheNamedOnes() {
        storage.profiles[Profile.DEFAULT_ID] = mapOf("volume" to 7, "kept" to "yes")
        start()
        val volume = volume()
        val kept = Preference("kept", "", codec<String, String>({ it }, { it }), engine)

        assertTrue(runBlocking { withTimeout(5.seconds) { engine.reset(setOf("kept")) } })

        assertEquals(5, volume.value)
        assertEquals("yes", kept.value)
        assertEquals(mapOf("kept" to "yes"), storage.profiles[Profile.DEFAULT_ID])
    }

    @Test
    fun resetSavesPendingChangesFirst() {
        start()
        val volume = volume()
        volume.update(9)

        runBlocking { withTimeout(5.seconds) { engine.reset(emptySet()) } }

        assertEquals(5, volume.value)
        assertEquals(emptyMap<String, Any>(), storage.profiles[Profile.DEFAULT_ID].orEmpty())
    }

    @Test
    fun aFailedResetChangesNothing() {
        storage.profiles[Profile.DEFAULT_ID] = mapOf("volume" to 7)
        start()
        val volume = volume()
        storage.failingWrites.set(10)

        assertFalse(runBlocking { withTimeout(5.seconds) { engine.reset(emptySet()) } })

        assertEquals(7, volume.value)
        assertEquals(PreferenceFailure.Store.SETTINGS, nextFailure().store)
    }
}
