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

package me.knighthat.kreate3.ui.screen.player

import androidx.media3.common.MediaItem
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.source_lyrics_embedded
import me.knighthat.kreate3.database.model.Lyrics
import me.knighthat.kreate3.lyrics.FoundLyrics
import me.knighthat.kreate3.lyrics.LyricsContent
import me.knighthat.kreate3.lyrics.LyricsFinder
import me.knighthat.kreate3.lyrics.LyricsQuery
import me.knighthat.kreate3.lyrics.coarsenedTo
import me.knighthat.kreate3.lyrics.parseLyrics
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.model.LyricsSync
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.ui.component.UiText
import me.knighthat.kreate3.ui.component.get
import me.knighthat.kreate3.ui.component.origin
import me.knighthat.kreate3.ui.component.sourceName
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "LyricsPage"

/** What the lyrics page shows. */
sealed interface LyricsState {

    data object Loading : LyricsState

    /**
     * @property text as the source gave it
     * @property content [text] read, timed no more finely than the user wants
     * @property source name of the source that found them
     * @property credit who the source names as the provider of the lyrics
     */
    data class Found(
        val text: String,
        val content: LyricsContent,
        val source: String,
        val credit: String?,
    ) : LyricsState

    /** The source asked has no lyrics for the song, the others may have. */
    data class Unavailable(val source: String) : LyricsState

    /** No source has lyrics for the song. */
    data object Missing : LyricsState

    /** A source couldn't be reached. */
    data object Failed : LyricsState
}

/**
 * The lyrics settings, read when the page loads.
 *
 * @property source the provider whose lyrics show, see [Preferences.LYRICS_SOURCE]
 * @property sync the timing the user wants, see [Preferences.LYRICS_SYNC]
 * @property alwaysLive see [Preferences.LYRICS_ALWAYS_LIVE]
 */
data class LyricsSettings(
    val source: LyricsProvider,
    val sync: LyricsSync,
    val alwaysLive: Boolean,
) {

    companion object {

        fun current() = LyricsSettings(
            Preferences.LYRICS_SOURCE.value,
            Preferences.LYRICS_SYNC.value,
            Preferences.LYRICS_ALWAYS_LIVE.value,
        )
    }
}

/**
 * Lyrics the user asked for with the buttons of the page, instead of the ones of the source of the
 * settings.
 *
 * @property provider whose lyrics show, the one of the settings when `null`; unused by a search
 * @property title what the song is called in the search, the song's own title when `null`
 * @property artist who sings it in the search, the song's own artists when `null`, none when blank
 */
data class LyricsRequest(
    val provider: LyricsProvider? = null,
    val title: String? = null,
    val artist: String? = null,
) {

    /** Whether the user typed what to search, the song's own words aren't used then. */
    val isSearch: Boolean
        get() = title != null || artist != null

    /** [query] as the user changed it. Its album goes with words the user typed, it came with
     * the song's own. */
    fun applyTo(query: LyricsQuery): LyricsQuery {
        if (title == null && artist == null) return query
        return query.copy(
            title = title ?: query.title,
            artists = artist?.let { listOf(it.trim()).filter(String::isNotEmpty) } ?: query.artists,
            album = null,
        )
    }
}

/** What lyrics sources are told about the item, `null` when it has no origin or title. */
fun MediaItem.lyricsQuery(): LyricsQuery? {
    val origin = origin ?: return null
    val title = mediaMetadata.title?.toString()?.takeIf { it.isNotBlank() } ?: return null
    return LyricsQuery(
        songId = mediaId,
        origin = origin,
        title = title,
        artists = listOfNotNull(mediaMetadata.artist?.toString()?.takeIf { it.isNotBlank() }),
        album = mediaMetadata.albumTitle?.toString()?.takeIf { it.isNotBlank() },
        duration = mediaMetadata.durationMs?.milliseconds,
    )
}

/**
 * Lyrics of the song of [query] from one source: the one [request] picked, the one of the settings
 * otherwise.
 *
 * 0. Lyrics the user imported from a file ([LyricsProvider.FILE]) come before any source's, even
 *    when the settings say to always fetch, unless [request] picked a source or typed words.
 * 1. The [stored] ones, whatever their timing, unless [remote] asks to fetch them again or the
 *    settings say to always fetch. With no source picked, any source's stored lyrics show, the
 *    settings' source first, then the others in the order sources are asked; the settings' source
 *    only decides what is fetched when none are stored. A picked source shows its own.
 * 2. Otherwise the ones that source finds, [LyricsState.Unavailable] when it has none.
 *
 * A [request] with typed words always fetches, the first lyrics timed as the user wants of every
 * source.
 *
 * A song on the device ([Origin.LOCAL]) with no source picked ignores the settings' source and
 * [LyricsSettings.alwaysLive]: the stored lyrics (the imported file's first), then the ones
 * [embedded] reads from the song's file, come before the fetch. The file's lyrics are never
 * saved, the file is read each time. [remote] skips both, it fetches the source again.
 *
 * Lyrics shown are read with [parseLyrics] and timed no more finely than the user wants. Lyrics
 * fetched are given to [save], replacing the stored ones of their source.
 */
suspend fun loadLyrics(
    query: LyricsQuery,
    request: LyricsRequest?,
    settings: LyricsSettings,
    remote: Boolean,
    finder: LyricsFinder,
    stored: suspend (LyricsProvider) -> Lyrics?,
    save: (Lyrics) -> Unit,
    embedded: (suspend () -> String?)? = null,
): LyricsState {
    val search = request?.takeIf { it.isSearch }
    val picked = request?.provider
    if (search == null && (picked == null || picked == LyricsProvider.FILE)) {
        stored(LyricsProvider.FILE)?.let { return it.toState(settings) }
        // Removed since they were picked
        if (picked == LyricsProvider.FILE) return LyricsState.Missing
    }

    val source = finder.source(picked ?: settings.source) ?: finder.sources.first()
    val onDevice = query.origin == Origin.LOCAL && picked == null
    if (search == null && !remote && (!settings.alwaysLive || onDevice)) {
        val providers = if (picked != null)
            listOf(source.provider)
        else if (onDevice)
            LyricsProvider.entries
        else
            (listOf(source.provider) + LyricsProvider.entries).distinct()
        for (provider in providers)
            stored(provider)?.let { return it.toState(settings) }
    }

    if (search == null && !remote && onDevice && embedded != null) {
        val text = embedded()?.trim()
        if (!text.isNullOrEmpty()) {
            val content = parseLyrics(text)
            if (content.text.isNotBlank()) {
                val name = UiText.Res(Res.string.source_lyrics_embedded).get()
                return shown(text, name, null, settings)
            }
        }
    }

    val found: FoundLyrics = try {
        if (search == null) {
            val name = source.provider.sourceName().get()
            source.find(query) ?: return LyricsState.Unavailable(name)
        } else {
            finder.find(search.applyTo(query), settings.sync) ?: return LyricsState.Missing
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Logger.w(e, TAG) { "Couldn't look up the lyrics of ${query.songId}" }
        return LyricsState.Failed
    }

    save(Lyrics(query.songId, found.text, found.sync, found.source, found.credit))
    return shown(found.text, found.source.sourceName().get(), found.credit, settings)
}

private suspend fun Lyrics.toState(settings: LyricsSettings) =
    shown(lyrics, source.sourceName().get(), credit, settings)

suspend fun shown(text: String, source: String, credit: String?, settings: LyricsSettings) =
    LyricsState.Found(text, parseLyrics(text).coarsenedTo(settings.sync), source, credit)
