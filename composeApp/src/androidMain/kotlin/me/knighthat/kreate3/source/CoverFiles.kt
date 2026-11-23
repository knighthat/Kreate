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
import co.touchlab.kermit.Logger
import coil3.request.Options
import com.eygraber.uri.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.database.isFile
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.database.toFilePathOrNull
import me.knighthat.kreate3.database.toFileUri
import me.knighthat.kreate3.preferences.Profile
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import kotlin.time.Clock

/**
 * Covers kept as files on the device, which a user's song can have as its own
 * (`user_song.thumbnail`): the covers of downloaded songs, in [downloads], shared like the
 * downloads, and the ones a user picked, in their profile's folder ([custom]), which goes with the
 * profile. Both are left out of the system's and the cloud's backups; a backup the user exports
 * has [custom] ([backupFiles]), the downloads are fetched again.
 *
 * A downloaded cover is kept in the two sizes of the image cache, [SMALL_COVER] and [LARGE_COVER];
 * songs point at the large one, [Mapper] draws the small one where it is enough.
 */
class CoverFiles(context: Context) {

    /** The covers of downloaded songs. */
    val downloads: Path = context.noBackupFilesDir.toOkioPath() / "download_covers"

    /** Where the files of this device only are. */
    private val root: Path = context.noBackupFilesDir.toOkioPath()

    /** Where every profile's folder is, see [Profile.directory]. */
    private val profiles: Path? = Profile.directory(root, Profile.DEFAULT_ID).parent

    /** The covers the user with [profileId] picked for their songs (a profile's id is its user's). */
    fun custom(profileId: String): Path =
        Profile.directory(root, profileId) / CUSTOM_DIRECTORY

    /**
     * The files of [custom], of every profile, by their paths in a backup. The pictures a user
     * picked can't be found again, unlike [downloads].
     */
    fun backupFiles(): Map<String, Path> =
        profiles?.let { FileSystem.SYSTEM.listOrNull(it) }.orEmpty().flatMap { profile ->
            FileSystem.SYSTEM.listOrNull(profile / CUSTOM_DIRECTORY).orEmpty()
                .filter { FileSystem.SYSTEM.isFile(it) }
        }.associateBy { it.relativeTo(root).toString() }
            .filterKeys(::isBackupPath)

    /**
     * Replaces the files of [custom], of every profile, with the ones in [source], laid out by
     * their paths in a backup. A restore replaces everything, the covers of what was there are
     * gone with it.
     */
    fun restore(source: Path) {
        val fileSystem = FileSystem.SYSTEM
        profiles?.let(fileSystem::listOrNull).orEmpty()
            .forEach { fileSystem.deleteRecursively(it / CUSTOM_DIRECTORY) }
        fileSystem.listRecursively(source)
            .filter { fileSystem.isFile(it) }
            .forEach { file ->
                val path = file.relativeTo(source).toString()
                if (isBackupPath(path)) {
                    val target = root / path
                    target.parent?.let(fileSystem::createDirectories)
                    fileSystem.copy(file, target)
                }
            }
    }

    /**
     * A new file in [custom] for a picture the user picked for what [owner] names, like
     * `playlist-3`; only letters, digits, `_` and `-`. The name is never the one of an earlier
     * picture, so a picture that is replaced doesn't show from the cache.
     */
    fun newPicked(profileId: String, owner: String, extension: String): Path =
        custom(profileId) / "$owner-${Clock.System.now().toEpochMilliseconds()}.$extension"

    /** Whether [cover] is a file [newPicked] made for [owner]. */
    fun isPickedBy(profileId: String, owner: String, cover: Uri?): Boolean {
        val file = cover?.file() ?: return false
        return file.parent == custom(profileId) && file.name.startsWith("$owner-")
    }

    /** What a song's own [cover] is, [CoverKind.NONE] for none. */
    fun kindOf(cover: Uri?): CoverKind {
        val file = cover?.file() ?: return if (cover == null) CoverKind.NONE else CoverKind.OTHER
        val folder = file.parent
        return if (folder == downloads)
            CoverKind.DOWNLOADED
        else if (folder?.name == CUSTOM_DIRECTORY && folder.parent?.parent == profiles)
            CoverKind.CUSTOM
        else
            CoverKind.OTHER
    }

    /** The file of the cover downloaded from [address] in [size], see [SMALL_COVER]. */
    fun downloaded(address: String, size: Int): Path = downloads / "$address-$size.jpg"

    /** The large cover's file the same cover in [size] is next to, `null` for any other file. */
    fun sizedLike(large: Path, size: Int): Path? {
        if (large.parent != downloads) return null
        val address = large.name.removeSuffix("-$LARGE_COVER.jpg")
        if (address == large.name) return null
        return downloaded(address, size)
    }

    /**
     * Takes off every user's songs the covers of [downloads] and [custom] whose file is gone, like
     * after a backup was restored on another device: see [UserSongRepository.forgetThumbnail].
     */
    suspend fun forgetMissing(userSongs: UserSongRepository) {
        try {
            val missing = withContext(Dispatchers.IO) {
                userSongs.fileThumbnails().filter {
                    kindOf(it) in KEPT && it.file()
                        ?.let { file -> FileSystem.SYSTEM.exists(file) } != true
                }
            }
            missing.forEach { userSongs.forgetThumbnail(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't forget the covers that are gone" }
        }
    }

    /**
     * Draws the [SMALL_COVER] copy of a downloaded cover where [coverSize] says that is enough,
     * like the image cache does with the covers of sources.
     */
    class Mapper(private val files: CoverFiles) : coil3.map.Mapper<Uri, Uri> {

        override fun map(data: Uri, options: Options): Uri? {
            if (coverSize(options.size) != SMALL_COVER) return null
            val large = data.file() ?: return null
            return files.sizedLike(large, SMALL_COVER)?.toFileUri()
        }
    }

    companion object {
        private const val TAG = "CoverFiles"

        /** In each profile's folder. */
        private const val CUSTOM_DIRECTORY = "custom_thumbnails"

        /** The path of a [custom] file in a backup: `profiles/<profile id>/custom_thumbnails/<name>`. */
        private val BACKUP_PATH = Regex(
            "profiles/[A-Za-z0-9_-]+/$CUSTOM_DIRECTORY/[A-Za-z0-9._-]+"
        )

        /** Whether [path] is a path [backupFiles] can return. */
        fun isBackupPath(path: String): Boolean = BACKUP_PATH.matches(path)

        /** The kinds of covers this keeps the files of. */
        private val KEPT = setOf(CoverKind.DOWNLOADED, CoverKind.CUSTOM)
    }
}

/** What a song's own cover is, see [CoverFiles.kindOf]. */
enum class CoverKind {
    /** None, the shared cover shows. */
    NONE,

    /** The cover of a downloaded song, in [CoverFiles.downloads]. */
    DOWNLOADED,

    /** One a user picked, in their [CoverFiles.custom]. */
    CUSTOM,

    /** An address or a file from anywhere else. */
    OTHER,
}

/** The file [this] is the address of, `null` when it isn't a file's. */
private fun Uri.file(): Path? = toFilePathOrNull()
