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

package me.knighthat.kreate3.database

import androidx.room.Room
import androidx.room.useReaderConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.eygraber.uri.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import me.knighthat.kreate3.database.entity.UserPlaylistEntity
import me.knighthat.kreate3.database.entity.UserSongEntity
import me.knighthat.kreate3.model.Origin
import okio.Path
import okio.Path.Companion.toPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import kotlin.time.Instant

internal class DatabaseBackupTest : DatabaseTest() {

    private val directory: Path = tempDirectory("backup")

    private val backup by lazy {
        DatabaseBackup(
            DatabasePlatform(RuntimeEnvironment.getApplication()),
            database,
            AndroidSQLiteDriver()
        )
    }

    private suspend fun playlists(of: AppDatabase): Long =
        of.useReaderConnection { connection ->
            connection.usePrepared("SELECT COUNT(*) FROM user_playlist") {
                it.step()
                it.getLong(0)
            }
        }

    @After
    fun deleteDirectory() {
        directory.deleteRecursively()
    }

    @Test
    fun restoredCopyHoldsWhatWasWritten() = runBlocking<Unit> {
        addUser(name = "Kept")
        val copy = (directory / "copy.db")
        backup.export(copy)

        val target = (directory / "kreate.db")
        ("${target}" + "-wal").toPath().writeText("stale")
        DatabaseBackup.restore(target, copy)
        assertFalse(("${target}" + "-wal").toPath().exists())

        val restored =
            Room.databaseBuilder<AppDatabase>(
                RuntimeEnvironment.getApplication(),
                target.toString()
            )
                .setDriver(AndroidSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()
        try {
            assertEquals("Kept", restored.userDao().get(USER)?.name)
        } finally {
            restored.close()
        }
    }

    @Test
    fun exportReplacesAnOldFile() = runBlocking<Unit> {
        val copy = (directory / "copy.db").apply { writeText("old") }
        backup.export(copy)

        assertEquals("SQLite format 3", copy.readBytes().copyOf(15).decodeToString())
    }

    @Test
    fun backupCopyDropsTheCoversOfFilesItDoesNotCarry() = runBlocking<Unit> {
        addUser()
        val covers = mapOf(
            "carried" to "file:///files/custom_thumbnails/a.jpg",
            "downloaded" to "file:///files/download_covers/b-1440.jpg",
            "remote" to "https://example.invalid/c.jpg",
        ).mapValues { Uri.parse(it.value) }
        covers.forEach { (id, cover) ->
            addSong(id)
            database.userSongDao().upsert(
                UserSongEntity(USER, id, thumbnail = cover, createdAt = EPOCH, updatedAt = EPOCH)
            )
        }
        val copy = (directory / "copy.db")

        backup.exportForBackup(copy, setOf("/files/custom_thumbnails/a.jpg".toPath()))

        val exported =
            Room.databaseBuilder<AppDatabase>(RuntimeEnvironment.getApplication(), copy.toString())
                .setDriver(AndroidSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()
        try {
            val dao = exported.userSongDao()
            assertEquals(covers["carried"], dao.get(USER, "carried")?.thumbnail)
            assertEquals(covers["remote"], dao.get(USER, "remote")?.thumbnail)
            // The row stays, only its cover goes
            val downloaded = dao.get(USER, "downloaded")
            assertNotNull(downloaded)
            assertNull(downloaded?.thumbnail)
        } finally {
            exported.close()
        }
        assertEquals(
            covers["downloaded"],
            database.userSongDao().get(USER, "downloaded")?.thumbnail
        )
    }

    @Test
    fun cleanedCopyLeavesTheDatabaseInUseAlone() = runBlocking<Unit> {
        addUser()
        val picture = Uri.parse("file:///covers/playlist-1.jpg")
        database.userPlaylistDao().upsert(
            UserPlaylistEntity(
                userId = USER,
                origin = Origin.LOCAL,
                name = "empty",
                thumbnail = picture,
                createdAt = Instant.fromEpochMilliseconds(0),
                updatedAt = Instant.fromEpochMilliseconds(0),
            )
        )
        val copy = (directory / "copy.db")

        assertEquals(
            listOf(picture),
            backup.exportForBackup(copy, files = emptySet(), cleanUp = true)
        )
        assertFalse(("${copy}" + "-journal").toPath().exists())

        val cleaned =
            Room.databaseBuilder<AppDatabase>(RuntimeEnvironment.getApplication(), copy.toString())
                .setDriver(AndroidSQLiteDriver())
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()
        try {
            assertEquals(0L, playlists(cleaned))
        } finally {
            cleaned.close()
        }
        assertEquals(1L, playlists(database))
    }
}
