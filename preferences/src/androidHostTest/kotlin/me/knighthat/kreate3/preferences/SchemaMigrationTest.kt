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

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SchemaMigrationTest {

    private val version = intPreferencesKey(SCHEMA_VERSION_NAME)
    private val name = stringPreferencesKey("name")
    private val ran = mutableListOf<Int>()

    /** Three steps, each records itself and appends its number to `name`. */
    private val migration = SchemaMigration(
        List(3) { step ->
            SchemaStep {
                ran += step
                it[name] = it[name].orEmpty() + step
            }
        },
        "test",
    )

    @Test
    fun aNewFileIsStampedWithoutRunningSteps() = runBlocking {
        assertTrue(migration.shouldMigrate(emptyPreferences()))

        val migrated = migration.migrate(emptyPreferences())

        assertEquals(3, migrated[version])
        assertTrue(ran.isEmpty())
        assertNull(migrated[name])
    }

    @Test
    fun aFileWithoutVersionRunsEveryStepInOrder() = runBlocking {
        val migrated = migration.migrate(preferencesOf(name to ">"))

        assertEquals(listOf(0, 1, 2), ran)
        assertEquals(">012", migrated[name])
        assertEquals(3, migrated[version])
    }

    @Test
    fun onlyTheMissingStepsRun() = runBlocking {
        val old = preferencesOf(version to 1, name to ">")
        assertTrue(migration.shouldMigrate(old))

        val migrated = migration.migrate(old)

        assertEquals(listOf(1, 2), ran)
        assertEquals(">12", migrated[name])
    }

    @Test
    fun anUpToDateFileIsLeftAlone() = runBlocking {
        assertFalse(migration.shouldMigrate(preferencesOf(version to 3)))
    }

    @Test
    fun aFileFromANewerAppIsLeftAlone() = runBlocking {
        assertFalse(migration.shouldMigrate(preferencesOf(version to 7, name to "future")))
    }

    @Test
    fun openSubsonicSyncSwitchesBecomeModes() = runBlocking {
        val songs = booleanPreferencesKey("open_subsonic_sync_songs")
        val albums = booleanPreferencesKey("open_subsonic_sync_albums")
        val artists = booleanPreferencesKey("open_subsonic_sync_artists")
        val playlists = booleanPreferencesKey("open_subsonic_sync_playlists")
        val old = preferencesOf(
            songs to false, albums to true, artists to false, playlists to false, name to "kept",
        )

        val migrated = SchemaMigration(PROFILE_STEPS.take(1), "test").migrate(old)

        // Off stays off, on falls back to the default of the mode
        assertFalse(migrated.contains(albums))
        assertEquals("OFF", migrated[stringPreferencesKey("open_subsonic_sync_artists")])
        // Songs and playlists are still switches
        assertEquals(false, migrated[songs])
        assertEquals(false, migrated[playlists])
        assertEquals("kept", migrated[name])
    }

    @Test
    fun loadAheadMovesOntoItsNewSteps() = runBlocking {
        val ahead = intPreferencesKey("playback_buffer_ahead_seconds")
        val steps = PROFILE_STEPS.take(2)
        fun migrated(seconds: Int) = runBlocking {
            SchemaMigration(steps, "test").migrate(
                preferencesOf(
                    version to 1,
                    ahead to seconds
                )
            )[ahead]
        }

        // The whole song becomes 5 minutes, the rest the nearest step from 30 seconds
        assertEquals(300, migrated(0))
        assertEquals(30, migrated(5))
        assertEquals(40, migrated(44))
        assertEquals(50, migrated(45))
        assertEquals(50, migrated(50))
        assertEquals(60, migrated(60))
        assertEquals(300, migrated(400))

        // Never set, the default stays the default
        val unset = SchemaMigration(steps, "test").migrate(preferencesOf(version to 1, name to "x"))
        assertFalse(unset.contains(ahead))
    }

    @Test
    fun pitchBlackBecomesDark() = runBlocking {
        val theme = stringPreferencesKey("theme_mode")
        fun migrated(stored: String) = runBlocking {
            SchemaMigration(PROFILE_STEPS.take(3), "test").migrate(
                preferencesOf(version to 2, theme to stored)
            )[theme]
        }

        assertEquals("DARK", migrated("PITCH_BLACK"))
        assertEquals("PRESETS", migrated("PRESETS"))
    }

    @Test
    fun withoutStepsAFileIsOnlyStamped() = runBlocking {
        val migrated = SchemaMigration(emptyList(), "test").migrate(preferencesOf(name to "kept"))

        assertEquals(0, migrated[version])
        assertEquals("kept", migrated[name])
    }
}
