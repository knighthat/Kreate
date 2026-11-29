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

import androidx.room.RoomDatabase
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import co.touchlab.kermit.Logger
import com.eygraber.uri.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.database.repository.CleanupRepository
import me.knighthat.kreate3.database.repository.CleanupRepositoryImpl
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import kotlin.time.Clock

private const val TAG = "DatabaseBackup"

/**
 * Takes the database out for a backup, and puts one back.
 */
class DatabaseBackup internal constructor(
    private val platform: DatabasePlatform,
    private val database: AppDatabase,
    // Tests open the copy with the framework's, the bundled one is built for devices only
    private val copyDriver: SQLiteDriver = BundledSQLiteDriver(),
) {

    /**
     * Writes a copy of the whole database to [target], replacing it. The copy is one file that
     * holds everything written so far, the database stays usable meanwhile.
     */
    suspend fun export(target: Path) {
        FileSystem.SYSTEM.delete(target, mustExist = false)
        database.useWriterConnection { connection ->
            connection.usePrepared("VACUUM INTO ?") {
                it.bindText(1, target.toString())
                it.step()
            }
        }
    }

    /**
     * Same as [export] for a backup that leaves this device: in the copy, songs lose the covers
     * that are files the backup doesn't carry, all but [files], like the downloaded ones. The
     * database in use keeps everything.
     *
     * @param cleanUp whether the copy is then cleaned up like [CleanupRepository.cleanUp] and
     *   compacted, for a smaller backup
     * @return the pictures of the playlists the clean up deleted, to leave them out too
     */
    suspend fun exportForBackup(
        target: Path,
        files: Set<Path>,
        cleanUp: Boolean = false,
    ): List<Uri> = withContext(Dispatchers.IO) {
        export(target)
        // One file when it's done, with no journal beside it
        val copy = platform.builderOf(target)
            .setDriver(copyDriver)
            .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        try {
            copy.forgetThumbnailsBut(files)
            if (!cleanUp) return@withContext emptyList()

            val result = CleanupRepositoryImpl(copy, copy.cleanupDao()).cleanUp()
            Logger.i(tag = TAG) { "Cleaned up the copy: $result" }
            result.playlists.mapNotNull { it.thumbnail }
        } finally {
            copy.close()
            FileSystem.SYSTEM.delete((target.toString() + "-journal").toPath(), mustExist = false)
        }
    }

    /**
     * Songs of every user whose cover is a file other than [files] go back to the shared one,
     * their library rows stay.
     */
    private suspend fun AppDatabase.forgetThumbnailsBut(files: Set<Path>) = inTransaction {
        val now = Clock.System.now()
        userSongDao().fileThumbnails()
            .filter { it.toFilePathOrNull() !in files }
            .forEach { userSongDao().clearThumbnail(it, null, now) }
    }

    companion object {

        /**
         * Schema version of the database this app opens. Older ones are migrated, newer ones
         * can't be opened.
         */
        const val VERSION = DATABASE_VERSION

        /**
         * Replaces the database with the file at [source], a copy made by [export].
         * Only call it before the database is opened in this process.
         */
        fun restore(platform: DatabasePlatform, source: Path) =
            restore(platform.databaseFile, source)

        internal fun restore(target: Path, source: Path) {
            val fileSystem = FileSystem.SYSTEM
            target.parent?.let(fileSystem::createDirectories)
            val temporary = (target.toString() + ".restore").toPath()
            fileSystem.copy(source, temporary)

            // A journal left by the old database would be applied to the new one
            listOf("-wal", "-shm", "-journal").forEach {
                fileSystem.delete((target.toString() + it).toPath(), mustExist = false)
            }
            fileSystem.delete(target, mustExist = false)
            try {
                fileSystem.atomicMove(temporary, target)
            } catch (e: okio.IOException) {
                throw IllegalStateException("Couldn't move the database in place", e)
            }
        }
    }
}
