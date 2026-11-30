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

package me.knighthat.kreate3.scrobble

import co.touchlab.kermit.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import me.knighthat.kreate3.preferences.Profile
import okio.FileSystem
import okio.Path

private const val TAG = "ListenQueue"

/**
 * A listen waiting to be sent.
 *
 * @property user the account it is for, it is never sent to another one
 * @property listenedAt when playback began, in seconds since the epoch
 * @property songId id of the song at its source, for a service that knows it by that
 */
@Serializable
data class QueuedListen(
    val user: String,
    val listenedAt: Long,
    val track: String,
    val artist: String,
    val album: String? = null,
    val durationMs: Long? = null,
    val songId: String? = null,
)

/**
 * The listens each profile hasn't sent to one service yet, kept in `profiles/<id>/[fileName]`
 * under [root], the app's no-backup folder: they never leave the device through a backup, and go
 * with their profile.
 *
 * @param capacity most listens kept for one profile, the oldest make room
 */
class ListenQueue(
    private val root: Path,
    private val fileName: String,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
    private val capacity: Int = 10_000,
) {

    private val lock = Mutex()
    private val _changes = MutableStateFlow(0)

    /** Goes up whenever a profile's listens change. */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    /** The listens of [profileId], oldest first. */
    suspend fun list(profileId: String): List<QueuedListen> = locked { read(fileOf(profileId)) }

    suspend fun add(profileId: String, listen: QueuedListen) = change(profileId) {
        (it + listen).sortedBy(QueuedListen::listenedAt).takeLast(capacity)
    }

    suspend fun remove(profileId: String, listens: Collection<QueuedListen>) {
        val removed = listens.toSet()
        change(profileId) { all -> all.filterNot { it in removed } }
    }

    /** Drops the listens of every account but [user]'s. */
    suspend fun retain(profileId: String, user: String) =
        change(profileId) { all -> all.filter { it.user == user } }

    suspend fun clear(profileId: String) = change(profileId) { emptyList() }

    private suspend fun change(
        profileId: String,
        transform: (List<QueuedListen>) -> List<QueuedListen>,
    ) = locked {
        val file = fileOf(profileId)
        val old = read(file)
        val new = transform(old)
        if (new != old) {
            write(file, new)
            _changes.update { it + 1 }
        }
    }

    private suspend fun <T> locked(block: () -> T): T =
        lock.withLock { withContext(Dispatchers.IO) { block() } }

    private fun fileOf(profileId: String): Path =
        Profile.directory(root, profileId) / fileName

    private fun read(file: Path): List<QueuedListen> {
        if (!fileSystem.exists(file)) return emptyList()
        return try {
            Json.decodeFromString(fileSystem.read(file) { readUtf8() })
        } catch (e: SerializationException) {
            Logger.w(e, TAG) { "The waiting listens can't be read, they are dropped" }
            emptyList()
        }
    }

    /** Replaces the file in one step, a process killed meanwhile leaves the old one. */
    private fun write(file: Path, listens: List<QueuedListen>) {
        if (listens.isEmpty()) {
            fileSystem.delete(file, mustExist = false)
            return
        }
        val folder = checkNotNull(file.parent)
        fileSystem.createDirectories(folder)
        val partial = folder / "$fileName.partial"
        fileSystem.write(partial) { writeUtf8(Json.encodeToString(listens)) }
        fileSystem.atomicMove(partial, file)
    }
}
