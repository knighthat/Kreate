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

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import me.knighthat.kreate3.database.entity.LyricsText

/**
 * Version 7 keeps `lyrics.lyrics` compressed, see [LyricsText]. SQLite can't change the type of a
 * column, so the table is made again and every row moved over, its text compressed.
 */
internal object CompressLyrics : Migration(6, 7) {

    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE `lyrics_compressed` (
                `song_id` TEXT NOT NULL,
                `source` TEXT NOT NULL,
                `lyrics` BLOB NOT NULL,
                `sync` TEXT NOT NULL,
                `credit` TEXT,
                `created_at` INTEGER NOT NULL,
                `updated_at` INTEGER NOT NULL,
                PRIMARY KEY(`song_id`, `source`),
                FOREIGN KEY(`song_id`) REFERENCES `song`(`id`)
                    ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        copyCompressed(connection)
        connection.execSQL("DROP TABLE `lyrics`")
        connection.execSQL("ALTER TABLE `lyrics_compressed` RENAME TO `lyrics`")
    }

    /** One row at a time, a library may hold more lyrics than fit in memory comfortably. */
    private fun copyCompressed(connection: SQLiteConnection) {
        val select = """
            SELECT song_id, source, lyrics, sync, credit, created_at, updated_at
            FROM lyrics
            """.trimIndent()
        val insert = """
            INSERT INTO lyrics_compressed
                (song_id, source, lyrics, sync, credit, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        connection.prepare(select).use { old ->
            connection.prepare(insert).use { new ->
                while (old.step()) {
                    new.bindText(1, old.getText(0))
                    new.bindText(2, old.getText(1))
                    new.bindBlob(3, LyricsText(old.getText(2)).toBlob())
                    new.bindText(4, old.getText(3))
                    if (old.isNull(4))
                        new.bindNull(5)
                    else
                        new.bindText(5, old.getText(4))
                    new.bindLong(6, old.getLong(5))
                    new.bindLong(7, old.getLong(6))
                    new.step()
                    new.reset()
                }
            }
        }
    }
}
