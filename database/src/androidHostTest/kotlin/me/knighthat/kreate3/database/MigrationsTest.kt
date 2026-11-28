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
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.knighthat.kreate3.database.entity.LyricsText
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.model.LyricsSync
import okio.Path
import okio.Path.Companion.toPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.time.Instant

private const val SCHEMAS = "schemas/me.knighthat.kreate3.database.AppDatabase"

/** The migrations written by hand, each run on a database made from the exported schema. */
@RunWith(RobolectricTestRunner::class)
internal class MigrationsTest {

    private val directory = tempDirectory("migrations")

    @After
    fun deleteFiles() {
        directory.deleteRecursively()
    }

    /** An empty database of [version] in [file], as the app of that version made it. */
    private fun create(file: Path, version: Int, fill: SQLiteConnection.() -> Unit) {
        val schema = Json.parseToJsonElement(("$SCHEMAS/$version.json").toPath().readText())
            .jsonObject.getValue("database").jsonObject

        fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

        fun JsonObject.objects(key: String) = get(key)?.jsonArray.orEmpty().map { it.jsonObject }

        AndroidSQLiteDriver().open(file.toString()).use { connection ->
            schema.objects("entities").forEach { entity ->
                val table = entity.text("tableName")
                (listOf(entity) + entity.objects("indices")).forEach {
                    connection.execSQL(it.text("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            schema.objects("views").forEach {
                val view = it.text("viewName")
                connection.execSQL(it.text("createSql").replace("\${VIEW_NAME}", view))
            }
            schema.getValue("setupQueries").jsonArray.forEach {
                connection.execSQL(it.jsonPrimitive.content)
            }
            connection.fill()
            connection.execSQL("PRAGMA user_version = $version")
        }
    }

    private fun open(file: Path) =
        Room.databaseBuilder<AppDatabase>(RuntimeEnvironment.getApplication(), file.toString())
            .setDriver(AndroidSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .addMigrations(CompressLyrics)
            .build()

    @Test
    fun lyricsAreCompressedWithEverythingElseKept() = runBlocking<Unit> {
        val file = directory / "kreate.db"
        val timed = "[00:01.00] 名前 🎵 it's\n".repeat(200)
        create(file, 6) {
            execSQL(
                """
                INSERT INTO song (id, origin, created_at, updated_at)
                VALUES ('s1', 'YOUTUBE', 0, 0)
                """
            )
            prepare("INSERT INTO lyrics VALUES ('s1', ?, ?, ?, ?, ?, ?)").use {
                it.bindText(1, "LRCLIB")
                it.bindText(2, timed)
                it.bindText(3, "LINE")
                it.bindText(4, "Source: someone")
                it.bindLong(5, 1_000)
                it.bindLong(6, 2_000)
                it.step()
                it.reset()
                it.bindText(1, "YOUTUBE")
                it.bindText(2, "")
                it.bindText(3, "NONE")
                it.bindNull(4)
                it.step()
            }
        }

        val database = open(file)
        try {
            // Room checks the migrated tables against the entities as it opens
            val first = database.lyricsDao().get("s1", LyricsProvider.LRCLIB)!!
            assertEquals(LyricsText(timed), first.lyrics)
            assertEquals(LyricsSync.LINE, first.sync)
            assertEquals("Source: someone", first.credit)
            assertEquals(Instant.fromEpochMilliseconds(1_000), first.createdAt)
            assertEquals(Instant.fromEpochMilliseconds(2_000), first.updatedAt)
            val second = database.lyricsDao().get("s1", LyricsProvider.YOUTUBE)!!
            assertEquals(LyricsText(""), second.lyrics)
            assertNull(second.credit)

            database.useReaderConnection { connection ->
                connection.usePrepared(
                    """
                    SELECT typeof(lyrics), LENGTH(lyrics)
                    FROM lyrics
                    WHERE source = 'LRCLIB'
                    """
                ) {
                    it.step()
                    assertEquals("blob", it.getText(0))
                    assertTrue(it.getLong(1) < timed.encodeToByteArray().size / 10)
                }
            }

            // The lyrics still go with their song
            database.songDao().delete("s1")
            assertNull(database.lyricsDao().get("s1", LyricsProvider.LRCLIB))
        } finally {
            database.close()
        }
    }
}
