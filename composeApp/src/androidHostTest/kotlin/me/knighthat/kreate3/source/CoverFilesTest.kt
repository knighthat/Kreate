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

package me.knighthat.kreate3.source

import android.content.Context
import coil3.request.Options
import coil3.size.Size
import com.eygraber.uri.Uri
import me.knighthat.kreate3.database.toFileUri
import me.knighthat.kreate3.deleteRecursively
import me.knighthat.kreate3.exists
import me.knighthat.kreate3.mkdirs
import me.knighthat.kreate3.tempDirectory
import me.knighthat.kreate3.writeText
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Covers kept as files: what kind a song's own cover is, and the size drawn. */
@RunWith(RobolectricTestRunner::class)
class CoverFilesTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val files = CoverFiles(context)
    private val large = files.downloaded("abc", LARGE_COVER)

    @Test
    fun coversAreToldApartByFolder() {
        assertEquals(CoverKind.NONE, files.kindOf(null))
        assertEquals(CoverKind.DOWNLOADED, files.kindOf(large.toFileUri()))
        assertEquals(
            CoverKind.CUSTOM,
            files.kindOf((files.custom("default") / "x.jpg").toFileUri()),
        )
        // Only in a profile's folder
        assertEquals(
            CoverKind.OTHER,
            files.kindOf((context.noBackupFilesDir.toOkioPath() / "custom_thumbnails/x.jpg").toFileUri()),
        )
        assertEquals(
            CoverKind.OTHER,
            files.kindOf((context.filesDir.toOkioPath() / "x.jpg").toFileUri())
        )
        assertEquals(CoverKind.OTHER, files.kindOf(Uri.parse("https://example.com/c.jpg")))
    }

    @Test
    fun pickedCoversGoInAndOutOfABackup() {
        val picked = (files.custom("default") / "playlist-1-5.jpg").apply {
            parent?.mkdirs()
            writeText("picture")
        }
        val path = "profiles/default/custom_thumbnails/playlist-1-5.jpg"
        try {
            assertEquals(mapOf(path to picked), files.backupFiles())
            assertTrue(CoverFiles.isBackupPath(path))
            assertFalse(CoverFiles.isBackupPath("profiles/default/custom_thumbnails/../x.jpg"))
            assertFalse(CoverFiles.isBackupPath("profiles/default/download_covers/x.jpg"))

            val source = tempDirectory("covers")
            (source / "profiles/other/custom_thumbnails").mkdirs()
            (source / "profiles/other/custom_thumbnails/b.jpg").writeText("other")
            files.restore(source)

            // Replaced, not merged
            assertFalse(picked.exists())
            assertEquals(setOf("profiles/other/custom_thumbnails/b.jpg"), files.backupFiles().keys)
        } finally {
            (context.noBackupFilesDir.toOkioPath() / "profiles").deleteRecursively()
        }
    }

    @Test
    fun smallCopyIsDrawnWhereItIsEnough() {
        val mapper = CoverFiles.Mapper(files)
        val cover = large.toFileUri()

        assertEquals(
            files.downloaded("abc", SMALL_COVER).toFileUri(),
            mapper.map(cover, Options(context, size = Size(200, 200))),
        )
        assertNull(mapper.map(cover, Options(context, size = Size(1000, 1000))))
        assertNull(mapper.map(cover, Options(context, size = Size.ORIGINAL)))
        // Only downloaded covers have copies
        assertNull(
            mapper.map(
                (files.custom("default") / "x.jpg").toFileUri(),
                Options(context, size = Size(200, 200)),
            )
        )
    }
}
