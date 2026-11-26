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

import kotlinx.coroutines.runBlocking
import me.knighthat.kreate3.database.DatabaseBackup
import me.knighthat.kreate3.delete
import me.knighthat.kreate3.deleteRecursively
import me.knighthat.kreate3.exists
import me.knighthat.kreate3.isFile
import me.knighthat.kreate3.mkdirs
import me.knighthat.kreate3.preferences.PreferencesBackup
import me.knighthat.kreate3.readText
import me.knighthat.kreate3.tempDirectory
import me.knighthat.kreate3.writeBytes
import me.knighthat.kreate3.writeText
import okio.Path
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class BackupTest {

    private val context = RuntimeEnvironment.getApplication()
    private val preferences = PreferencesBackup(context.filesDir.toOkioPath())
    private val target: Path = tempDirectory("restore")
    private val pending = (context.noBackupFilesDir.toOkioPath() / Backup.PENDING_DIRECTORY)
    private val rollback = (context.cacheDir.toOkioPath() / Backup.ROLLBACK_FILE)

    private val manifest = """
        {"format":1,"appVersion":1,"database":${DatabaseBackup.VERSION},
        "globalPreferences":${PreferencesBackup.GLOBAL_VERSION},
        "profilePreferences":${PreferencesBackup.PROFILE_VERSION},"later":"ignored"}
    """.trimIndent()

    private val complete = mapOf(
        "manifest.json" to manifest,
        "kreate.db" to "SQLite format 3\u0000rest",
        "global.preferences_pb" to "global",
        "profiles/default/preferences.preferences_pb" to "default",
    )

    private fun zip(entries: Map<String, String>) =
        ByteArrayOutputStream().also { bytes ->
            ZipOutputStream(bytes).use { zip ->
                entries.forEach { (path, text) ->
                    zip.putNextEntry(ZipEntry(path))
                    zip.write(text.toByteArray())
                    zip.closeEntry()
                }
            }
        }.toByteArray().inputStream()

    private fun unpack(entries: Map<String, String>) =
        Backup.unpack(zip(entries), target, preferences)

    private fun assertRefused(entries: Map<String, String>) {
        assertThrows(BackupException::class.java) { unpack(entries) }
    }

    /** A restore kept for the next start that fails, it has no database to move in place. */
    private fun keepBrokenRestore() {
        pending.mkdirs()
        (pending / "global.preferences_pb").writeText("broken")
    }

    @After
    fun tearDown() {
        target.deleteRecursively()
        pending.deleteRecursively()
        rollback.delete()
    }

    @Test
    fun unpacksACompleteBackup() {
        unpack(complete)

        assertEquals(
            "default",
            (target / "profiles/default/preferences.preferences_pb").readText()
        )
        assertTrue((target / "kreate.db").isFile)
    }

    @Test
    fun unpacksThePicturesUsersPicked() {
        unpack(complete + ("profiles/default/custom_thumbnails/playlist-1-5.jpg" to "picture"))

        assertEquals(
            "picture",
            (target / "profiles/default/custom_thumbnails/playlist-1-5.jpg").readText()
        )
    }

    @Test
    fun unpacksTheFontsUsersPicked() {
        unpack(complete + ("profiles/default/fonts/app-1730990000000.font" to "font"))

        assertEquals(
            "font",
            (target / "profiles/default/fonts/app-1730990000000.font").readText()
        )
    }

    @Test
    fun refusesPathsOutsideOfTheBackup() {
        val outside = (target.parent!! / "outside.txt")
        assertRefused(complete + ("../outside.txt" to "x"))
        assertRefused(complete + ("profiles/default/secrets.preferences_pb" to "x"))
        assertFalse(outside.exists())
    }

    @Test
    fun refusesWhatIsNotABackup() {
        assertRefused(emptyMap())
        assertRefused(complete - "manifest.json")
        assertRefused(complete + ("manifest.json" to "not json"))
        assertRefused(complete - "kreate.db")
        assertRefused(complete + ("kreate.db" to "not a database"))
        assertRefused(complete - "global.preferences_pb")
        assertThrows(BackupException::class.java) {
            Backup.unpack("not a zip".byteInputStream(), target, preferences)
        }
    }

    @Test
    fun refusesBackupsOfNewerVersions() {
        assertRefused(
            complete + ("manifest.json" to manifest.replace(
                "\"format\":1",
                "\"format\":2"
            ))
        )
        assertRefused(
            complete + ("manifest.json" to manifest.replace(
                "\"database\":${DatabaseBackup.VERSION}",
                "\"database\":${DatabaseBackup.VERSION + 1}",
            ))
        )
    }

    @Test
    fun failedRestoreRollsBackOnTheNextStart() {
        keepBrokenRestore()
        rollback.writeBytes(zip(complete).readBytes())

        Backup.applyPendingRestore(context)
        assertFalse(rollback.exists())
        assertEquals("global", (pending / "global.preferences_pb").readText())

        Backup.applyPendingRestore(context)
        assertFalse(pending.exists())
        assertEquals("global", (context.filesDir.toOkioPath() / "global.preferences_pb").readText())
        assertEquals(
            "default",
            (context.filesDir.toOkioPath() / "profiles/default/preferences.preferences_pb").readText(),
        )
        assertTrue(context.getDatabasePath("kreate.db").readText().startsWith("SQLite format 3"))
    }

    @Test
    fun failedRollBackIsNotTriedAgain() {
        keepBrokenRestore()

        Backup.applyPendingRestore(context)

        assertFalse(pending.exists())
    }

    @Test
    fun rollbackWithoutARestoreIsDeleted() {
        rollback.writeText("left by a stage that didn't finish")

        Backup.applyPendingRestore(context)

        assertFalse(rollback.exists())
        assertFalse(pending.exists())
    }

    @Test
    fun restoreKeepsTheDownloadsOfTheOldAppAndDropsStaleOnes() = runBlocking<Unit> {
        val kept = (context.noBackupFilesDir.toOkioPath() / "legacy_downloads.json")
        kept.writeText("[\"stale\"]")

        // A restore of anything else drops a list left from before
        Backup.stageWithoutRollback(context, zip(complete))
        Backup.applyPendingRestore(context)
        assertFalse(kept.exists())

        Backup.stageBuiltWithoutRollback(context) { partial ->
            Backup.unpack(zip(complete), partial, preferences)
            (partial / "legacy_downloads.json").writeText("[\"dQw4w9WgXcQ\"]")
        }
        Backup.applyPendingRestore(context)
        assertEquals("[\"dQw4w9WgXcQ\"]", kept.readText())
        kept.delete()
    }
}
