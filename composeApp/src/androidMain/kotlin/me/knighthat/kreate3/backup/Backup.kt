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

package me.knighthat.kreate3.backup

import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import androidx.annotation.StringRes
import androidx.core.content.pm.PackageInfoCompat
import co.touchlab.kermit.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import me.knighthat.kreate3.composeapp.R
import me.knighthat.kreate3.database.DatabaseBackup
import me.knighthat.kreate3.database.DatabasePlatform
import me.knighthat.kreate3.database.isDirectory
import me.knighthat.kreate3.database.isFile
import me.knighthat.kreate3.download.LegacyDownloads
import me.knighthat.kreate3.font.FontFiles
import me.knighthat.kreate3.preferences.PreferencesBackup
import me.knighthat.kreate3.preferences.StagedOpenSubsonic
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicServer
import me.knighthat.kreate3.source.CoverFiles
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import okio.buffer
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * What a backup holds, so a restore can refuse what this app can't read.
 *
 * @param format version of the zip layout
 * @param appVersion version code of the app that made it
 * @param database schema version of the database
 * @param globalPreferences schema version of the global preferences file
 * @param profilePreferences schema version of the profile preferences files
 */
@Serializable
data class BackupManifest(
    val format: Int,
    val appVersion: Long,
    val database: Int,
    val globalPreferences: Int,
    val profilePreferences: Int,
)

/**
 * A backup that can't be restored, [messageRes] tells the user why, with the strings of
 * [argsRes] in its placeholders.
 */
class BackupException(
    @param:StringRes val messageRes: Int,
    @param:StringRes private vararg val argsRes: Int,
) : Exception() {

    fun describe(context: Context): String =
        context.getString(messageRes, *argsRes.map(context::getString).toTypedArray())
}

/**
 * Saves the library and the preferences of every profile to a zip, and restores them from one.
 * Secrets stay on the device and are never in a backup.
 *
 * Layout of the zip: `manifest.json`, `kreate.db`, then the preference files by their paths in
 * [PreferencesBackup], then the pictures users picked ([CoverFiles.backupFiles]) and their fonts
 * ([FontFiles.backupFiles]).
 *
 * A restore takes two steps. [stage] checks the zip, unpacks it beside the app's data and backs up
 * what is there now to the cache folder. Then [applyPendingRestore] moves it in place on the next
 * start of the process, before anything opens the files, or rolls back to that backup on the start
 * after when it fails.
 */
class Backup(
    private val context: Context,
    private val database: DatabaseBackup,
    private val preferences: PreferencesBackup,
) {

    // One export at a time: they share the database snapshot (the user's and the cloud backup's)
    private val exporting = Mutex()

    /**
     * Writes a backup to [output] and closes it, after an export running already. Its songs lose
     * the covers that are files it doesn't carry, like the downloaded ones.
     *
     * @param cleanUp whether the backup's database is cleaned up first, like Clean up database
     *   does, for a smaller file (the cloud backup's); the database in use keeps everything
     */
    suspend fun export(output: OutputStream, cleanUp: Boolean = false) =
        exporting.withLock { exportNow(output, cleanUp, rollback = false) }

    /**
     * @param rollback whether this is the backup to roll back to: it stays on this device, so
     *   its database is copied as it is, the downloaded covers too
     */
    private suspend fun exportNow(output: OutputStream, cleanUp: Boolean, rollback: Boolean) =
        withContext(Dispatchers.IO) {
            Logger.i(tag = TAG) { "Exporting a backup" }
            val snapshot = context.cacheDir.toOkioPath() / "backup_$DATABASE_ENTRY"
            try {
                // Pictures the user picked, kept outside of the system's backups
                val pictures = CoverFiles(context).backupFiles()
                // The pictures of playlists the clean up deleted go nowhere
                val removed = if (rollback) {
                    database.export(snapshot)
                    emptySet()
                } else {
                    database.exportForBackup(snapshot, pictures.values.toSet(), cleanUp)
                        .mapNotNullTo(mutableSetOf()) { it.path }
                }
                ZipOutputStream(output.buffered()).use { zip ->
                    zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                    zip.write(JSON.encodeToString(currentManifest(context)).toByteArray())
                    zip.closeEntry()

                    zip.putFile(DATABASE_ENTRY, snapshot)
                    preferences.files().forEach { (path, file) -> zip.putFile(path, file) }
                    pictures.filterValues { it.toString() !in removed }
                        .forEach { (path, file) -> zip.putFile(path, file) }
                    // The fonts users picked, kept outside of the system's backups too
                    FontFiles(context).backupFiles()
                        .forEach { (path, file) -> zip.putFile(path, file) }
                }
                Logger.i(tag = TAG) { "The backup was exported" }
            } catch (e: Exception) {
                Logger.e(e, TAG) { "Exporting the backup failed" }
                throw e
            } finally {
                FileSystem.SYSTEM.delete(snapshot, mustExist = false)
            }
        }

    /**
     * Checks the backup in [input], closes it, and keeps it for [applyPendingRestore], with a
     * backup of what is there now to roll back to. A backup kept before is replaced.
     *
     * @throws BackupException when it is not a backup, or one this app can't read
     */
    suspend fun stage(input: InputStream) =
        stageBuilt { partial ->
            unpack(input, partial, preferences)
            // Also while the server hasn't answered, only a missing or refused sign in leaves
            // its songs out
            offerDownloads(partial, openSubsonic = !OpenSubsonicServer.isLoggedOut)
        }

    /**
     * Same as [stage] for a restore the caller makes: [fill] gets an empty folder to write it to,
     * laid out like an unpacked backup (`kreate.db` and the preference files), and throws
     * [BackupException] when it can't.
     */
    suspend fun stageBuilt(fill: suspend (Path) -> Unit) = withContext(Dispatchers.IO) {
        val rollback = context.cacheDir.toOkioPath() / ROLLBACK_FILE
        Logger.i(tag = TAG) { "Staging a backup to restore" }
        try {
            keep(context) { partial ->
                fill(partial)
                val output = FileSystem.SYSTEM.sink(rollback).buffer().outputStream()
                exporting.withLock { exportNow(output, cleanUp = false, rollback = true) }
            }
            Logger.i(tag = TAG) { "The backup is staged, it is restored on the next start" }
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Staging the backup failed" }
            FileSystem.SYSTEM.delete(rollback, mustExist = false)
            throw e
        }
    }

    companion object {

        private const val TAG = "Backup"

        private const val FORMAT = 1

        private const val MANIFEST_ENTRY = "manifest.json"
        private const val DATABASE_ENTRY = "kreate.db"

        const val PENDING_DIRECTORY = "restore"

        /** Backup of what was there before a restore, in the cache folder. */
        const val ROLLBACK_FILE = "rollback.zip"

        private val NOT_A_BACKUP = R.string.error_backup_not_a_backup

        private val JSON = Json { ignoreUnknownKeys = true }

        val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray()

        /**
         * Same as [stage] without a backup to roll back to, for an install with nothing to lose
         * yet, like during setup. It opens neither the database nor the preferences.
         *
         * @throws BackupException when it is not a backup, or one this app can't read
         */
        suspend fun stageWithoutRollback(context: Context, input: InputStream) {
            val preferences = PreferencesBackup(context.filesDir.toOkioPath())
            stageBuiltWithoutRollback(context) {
                unpack(input, it, preferences)
                // Nobody is signed in during setup
                offerDownloads(it, openSubsonic = false)
            }
        }

        /** [stageBuilt] without a backup to roll back to, see [stageWithoutRollback]. */
        suspend fun stageBuiltWithoutRollback(
            context: Context,
            fill: suspend (Path) -> Unit
        ) =
            withContext(Dispatchers.IO) { keep(context) { fill(it) } }

        /**
         * The OpenSubsonic server of the backup kept by [stageWithoutRollback], `null` when there
         * is none or it can't be read. Opens nothing of the app, for the setup wizard.
         */
        suspend fun stagedOpenSubsonic(context: Context): StagedOpenSubsonic? =
            try {
                PreferencesBackup(context.filesDir.toOkioPath())
                    .stagedOpenSubsonic(context.noBackupFilesDir.toOkioPath() / PENDING_DIRECTORY)
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't read the staged OpenSubsonic server" }
                null
            }

        /**
         * Moves a backup kept by [stage] in place. Call it when the process starts, before the
         * database or any preference is opened.
         *
         * When that fails, the backup made by [stage] is kept in its place, so the next start
         * rolls back to what was there before. A failed roll back is not tried again.
         */
        fun applyPendingRestore(context: Context) {
            val fileSystem = FileSystem.SYSTEM
            val noBackup = context.noBackupFilesDir.toOkioPath()
            val pending = noBackup / PENDING_DIRECTORY
            val rollback = context.cacheDir.toOkioPath() / ROLLBACK_FILE
            if (!fileSystem.isDirectory(pending)) {
                // Left by a stage that didn't finish
                fileSystem.delete(rollback, mustExist = false)
                return
            }

            Logger.i(tag = TAG) { "Restoring the staged backup" }
            try {
                DatabaseBackup.restore(DatabasePlatform(context), pending / DATABASE_ENTRY)
                PreferencesBackup(context.filesDir.toOkioPath()).restore(pending)
                CoverFiles(context).restore(pending)
                FontFiles(context).restore(pending)
                // Songs of the old app to download, a restore of anything else drops a list left
                val downloads = noBackup / LegacyDownloads.FILE_NAME
                fileSystem.delete(downloads, mustExist = false)
                (pending / LegacyDownloads.FILE_NAME).takeIf { fileSystem.isFile(it) }
                    ?.let { fileSystem.copy(it, downloads) }
                fileSystem.deleteRecursively(pending)
                Logger.i(tag = TAG) { "The backup was restored" }
            } catch (e: Exception) {
                Logger.e(e, TAG) { "Restoring the backup failed" }

                // Deleted first, so a failure here can't restart the app into the same failure
                fileSystem.deleteRecursively(pending)
                if (fileSystem.isFile(rollback))
                    try {
                        val preferences = PreferencesBackup(context.filesDir.toOkioPath())
                        keep(context) {
                            unpack(
                                fileSystem.source(rollback).buffer().inputStream(),
                                it,
                                preferences
                            )
                        }
                    } catch (e: Exception) {
                        Logger.e(e, TAG) { "Keeping the roll back failed" }
                    }
            } finally {
                fileSystem.delete(rollback, mustExist = false)
            }
        }

        fun currentManifest(context: Context) = BackupManifest(
            format = FORMAT,
            appVersion = PackageInfoCompat.getLongVersionCode(
                context.packageManager.getPackageInfo(context.packageName, 0)
            ),
            database = DatabaseBackup.VERSION,
            globalPreferences = PreferencesBackup.GLOBAL_VERSION,
            profilePreferences = PreferencesBackup.PROFILE_VERSION,
        )

        /**
         * A backup carries no downloaded files, so the YouTube Music songs, and the OpenSubsonic
         * ones when [openSubsonic], that the unpacked database in [staged]
         * marks as downloaded are put on the list [LegacyDownloads] asks the user
         * about after the restart, and unmarked there: the start-up sweep forgets marks with no
         * file, and takes the rows that keep nothing else with them. Songs of other origins are
         * left as they are. Nothing is offered when the database can't be read.
         */
        private fun offerDownloads(staged: Path, openSubsonic: Boolean) {
            val origins = buildList {
                add("'YOUTUBE'")
                if (openSubsonic) add("'OPEN_SUBSONIC'")
            }.joinToString()
            try {
                val ids = SQLiteDatabase.openDatabase(
                    (staged / DATABASE_ENTRY).toString(),
                    null,
                    SQLiteDatabase.OPEN_READWRITE,
                    // The default one deletes a database it finds corrupt, this one must not
                    DatabaseErrorHandler { }
                ).use { db ->
                    val ids = db.rawQuery(
                        """
                        SELECT DISTINCT u.song_id FROM user_song u JOIN song s ON s.id = u.song_id
                        WHERE u.downloaded_at IS NOT NULL AND s.origin IN ($origins)
                        """.trimIndent(),
                        null
                    ).use { cursor ->
                        buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
                    }
                    if (ids.isNotEmpty())
                        db.execSQL(
                            """
                            UPDATE user_song SET downloaded_at = NULL WHERE downloaded_at IS NOT NULL
                            AND song_id IN (SELECT id FROM song WHERE origin IN ($origins))
                            """.trimIndent()
                        )
                    ids
                }
                if (ids.isEmpty()) return
                FileSystem.SYSTEM.write(staged / LegacyDownloads.FILE_NAME) {
                    writeUtf8(JSON.encodeToString(ids))
                }
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't list the downloads of the backup" }
            }
        }

        /**
         * Unpacks the backup in [input] to [target], and checks it can be restored.
         * [target] is emptied first, and left with whatever was unpacked when it throws.
         */
        fun unpack(input: InputStream, target: Path, preferences: PreferencesBackup) {
            val fileSystem = FileSystem.SYSTEM
            fileSystem.deleteRecursively(target)
            fileSystem.createDirectories(target)

            ZipInputStream(input.buffered()).use { zip ->
                generateSequence { zip.nextEntry }
                    .filterNot(ZipEntry::isDirectory)
                    .forEach { entry ->
                        // Only known paths, so nothing is written outside of target
                        val path = entry.name
                        if (path != MANIFEST_ENTRY && path != DATABASE_ENTRY && !preferences.isBackupPath(
                                path
                            ) && !CoverFiles.isBackupPath(path) && !FontFiles.isBackupPath(path)
                        )
                            throw BackupException(NOT_A_BACKUP, R.string.app_name)

                        val file = target / path
                        file.parent?.let(fileSystem::createDirectories)
                        fileSystem.sink(file).buffer().outputStream().use { zip.copyTo(it) }
                    }
            }

            val manifest = (target / MANIFEST_ENTRY)
                .takeIf { fileSystem.isFile(it) }
                ?.let {
                    runCatching {
                        JSON.decodeFromString<BackupManifest>(fileSystem.read(it) { readUtf8() })
                    }.getOrNull()
                }
                ?: throw BackupException(NOT_A_BACKUP, R.string.app_name)
            if (manifest.format > FORMAT
                || manifest.database > DatabaseBackup.VERSION
                || manifest.globalPreferences > PreferencesBackup.GLOBAL_VERSION
                || manifest.profilePreferences > PreferencesBackup.PROFILE_VERSION
            )
                throw BackupException(R.string.error_backup_newer_version)

            val database = target / DATABASE_ENTRY
            val header = ByteArray(SQLITE_HEADER.size)
            val read = database.takeIf { fileSystem.isFile(it) }
                ?.let {
                    fileSystem.source(it).buffer().inputStream().use { input -> input.read(header) }
                }
            if (read != header.size || !header.contentEquals(SQLITE_HEADER) || !preferences.isRestorable(
                    target
                )
            )
                throw BackupException(R.string.error_backup_damaged)
        }

        /**
         * Runs [fill] on an empty folder, then keeps that folder for [applyPendingRestore] in
         * place of the one kept before.
         */
        private inline fun keep(context: Context, fill: (Path) -> Unit) {
            val fileSystem = FileSystem.SYSTEM
            val noBackup = context.noBackupFilesDir.toOkioPath()
            val partial = noBackup / "$PENDING_DIRECTORY.partial"
            val pending = noBackup / PENDING_DIRECTORY
            try {
                fill(partial)
                fileSystem.deleteRecursively(pending)
                fileSystem.atomicMove(partial, pending)
            } finally {
                fileSystem.deleteRecursively(partial)
            }
        }

        private fun ZipOutputStream.putFile(path: String, file: Path) {
            putNextEntry(ZipEntry(path))
            FileSystem.SYSTEM.source(file).buffer().inputStream().use { it.copyTo(this) }
            closeEntry()
        }
    }
}
