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

@file:OptIn(UnstableApi::class)

package me.knighthat.kreate3.export

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceInputStream
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.playback.HlsAddress
import me.knighthat.kreate3.playback.QueuedSong
import me.knighthat.kreate3.playback.ReadOnlyCache
import me.knighthat.kreate3.playback.SongCaches
import me.knighthat.kreate3.utils.IS_ANDROID_10_AND_UP
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID

private const val TAG = "SongExporter"

/** Where files are put together, in the cache folder. */
private const val WORK_DIRECTORY = "song_export"

/** Characters of the suggested name before its extension, file systems cap a name's bytes. */
private const val NAME_LENGTH = 80

private val UNSAFE_FILE_NAME = Regex("""[\\/:*?"<>|\u0000-\u001f]""")

/**
 * A downloaded song that can be written to a file, see [SongExporter.plan].
 *
 * @property fileName the name suggested for the file, with the extension of what is written
 * @property mimeType the type to make the file with
 */
class SongExport internal constructor(
    internal val song: QueuedSong,
    internal val source: AudioContainer,
    internal val target: AudioContainer,
    val fileName: String,
    val mimeType: String,
)

/**
 * Writes downloaded songs to files of the user's, with the app's values in their tags, see
 * [SongTags]. A song is written as it was downloaded, but Opus in WebM or Matroska moves into an
 * Ogg file from Android 10 on, older versions can't write one.
 */
class SongExporter(
    private val context: Context,
    private val caches: SongCaches,
    private val tags: SongTagsReader,
    private val tagger: AudioTagger,
) {

    /**
     * Finds what file the song [queued] makes.
     *
     * @throws IOException when it isn't downloaded or isn't a kind of file that is known
     */
    suspend fun plan(queued: QueuedSong): SongExport {
        val song = queued.song
        val header = withContext(Dispatchers.IO) {
            open(song).use { it.readUpTo(CONTAINER_HEADER_BYTES) }
        }
        val source = audioContainerOf(header)
            ?: throw IOException("Unknown kind of file")
        val matroska = source == AudioContainer.WEBM || source == AudioContainer.MATROSKA
        val target = if (IS_ANDROID_10_AND_UP && matroska && holdsOpus(header))
            AudioContainer.OPUS
        else
            source
        val known = tags.of(song)
        val values = known.known + known.edits
        val name = fileName(
            values[TagKeys.ARTIST].orEmpty(),
            values[TagKeys.TITLE]?.firstOrNull() ?: song.id,
        )
        return SongExport(
            song = song,
            source = source,
            target = target,
            fileName = "$name.${target.extension}",
            // The type the system gives the extension, so the place making the file doesn't
            // add another one
            mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(target.extension)
                ?: "application/octet-stream",
        )
    }

    /**
     * Writes the song of [export] to [file], a document made for it, which is deleted when that
     * fails.
     *
     * @return whether the file was written
     */
    suspend fun write(export: SongExport, file: Uri): Boolean = withContext(Dispatchers.IO) {
        val work = File(File(context.cacheDir, WORK_DIRECTORY), UUID.randomUUID().toString())
        try {
            if (!work.mkdirs()) throw IOException("No folder to work in")
            val finished = tagged(export, work)
            val output = context.contentResolver.openOutputStream(file, "wt")
                ?: throw IOException("No stream for the file")
            output.use { target -> finished.inputStream().use { it.copyTo(target) } }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't export ${export.song.id}" }
            discard(file)
            false
        } finally {
            work.deleteRecursively()
        }
    }

    /** Deletes the document [file], like one made for a song that couldn't be written. */
    private fun discard(file: Uri) {
        try {
            DocumentsContract.deleteDocument(context.contentResolver, file)
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't delete the unfinished file" }
        }
    }

    /** The file of [export] with its tags, made in [work]. */
    private suspend fun tagged(export: SongExport, work: File): File {
        val copy = File(work, "source.${export.source.extension}")
        open(export.song).use { input -> copy.outputStream().use { input.copyTo(it) } }
        val song = tags.of(export.song)

        if (export.target == export.source) {
            val before = tagger.read(copy)
            val after = before.with(song)
            tagger.write(
                copy,
                after.properties,
                after.pictures.takeIf { it !== before.pictures },
            )
            return copy
        }

        // Only reached with a target of Opus, which `plan` picks from Android 10 on
        check(IS_ANDROID_10_AND_UP) { "Can't make an Ogg file" }
        val converted = File(work, "converted.${export.target.extension}")
        remuxToOgg(copy, converted)
        // Moving the audio leaves the tags behind, what the download had is carried over
        val carried = try {
            tagger.read(copy)
        } catch (e: IOException) {
            Logger.w(e, TAG) { "Couldn't read the tags of ${export.song.id}" }
            FileTags()
        }
        val made = tagger.read(converted)
        val after = FileTags(made.properties + carried.properties, carried.pictures).with(song)
        tagger.write(converted, after.properties, after.pictures)
        return converted
    }

    /**
     * The downloaded file of [song], read from the downloads without ever changing them.
     *
     * @throws IOException when it isn't downloaded whole
     */
    private fun open(song: QueuedSong): InputStream {
        val quality = caches.downloaded(song) ?: throw IOException("Not downloaded")
        // Its segments aren't a file yet
        if (HlsAddress.converts(song.origin, quality))
            throw IOException("Downloaded in segments")
        val source = CacheDataSource.Factory()
            .setCache(ReadOnlyCache(caches.downloads))
            .setCacheWriteDataSinkFactory(null)
            // Nothing is ever asked of the source
            .setUpstreamDataSourceFactory(null)
            .createDataSource()
        val dataSpec = DataSpec.Builder()
            .setUri(song.uri.toString())
            .setKey(song.copy(quality = quality).cacheKey)
            .build()
        return DataSourceInputStream(source, dataSpec)
    }
}

/** Reads [length] bytes, fewer only when the stream ends before. */
private fun InputStream.readUpTo(length: Int): ByteArray {
    val bytes = ByteArray(length)
    var filled = 0
    while (filled < length) {
        val read = read(bytes, filled, length - filled)
        if (read < 0) break
        filled += read
    }
    return bytes.copyOf(filled)
}

/** `Artist, Other - Title` without what file names can't hold, the title alone without artists. */
internal fun fileName(artists: List<String>, title: String): String {
    val credit = artists.joinToString(", ")
    val name = if (credit.isBlank())
        title
    else
        "$credit - $title"
    return name.replace(UNSAFE_FILE_NAME, "_")
        .take(NAME_LENGTH)
        // Not half of a character written as two
        .dropLastWhile { it.isHighSurrogate() }
        .trim()
        // A leading dot would hide the file
        .trimStart('.')
        .ifEmpty { "song" }
}
