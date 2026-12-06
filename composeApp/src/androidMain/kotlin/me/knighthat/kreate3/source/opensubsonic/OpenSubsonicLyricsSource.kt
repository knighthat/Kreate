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

package me.knighthat.kreate3.source.opensubsonic

import me.knighthat.kreate3.lyrics.FoundLyrics
import me.knighthat.kreate3.lyrics.LyricsQuery
import me.knighthat.kreate3.lyrics.LyricsSource
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.model.LyricsSync
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.opensubsonic.ServerLyrics

/**
 * The lyrics the OpenSubsonic server has for its own songs, from `getLyricsBySongId`. Songs of
 * other origins have none here. Synced lyrics are kept as LRC, timed by line.
 *
 * It lives in the app, which knows both the lyrics and the providers, so neither module has to
 * know the other.
 */
class OpenSubsonicLyricsSource(private val server: OpenSubsonicProvider) : LyricsSource {

    override val provider: LyricsProvider = LyricsProvider.OPEN_SUBSONIC

    override suspend fun find(query: LyricsQuery): FoundLyrics? {
        if (query.origin != Origin.OPEN_SUBSONIC) return null

        val lyrics = server.lyrics(query.songId) ?: return null
        return FoundLyrics(
            text = lyrics.toText(),
            sync = if (lyrics.synced) LyricsSync.LINE else LyricsSync.NONE,
            source = provider,
        )
    }
}

/** The lyrics as LRC (`[mm:ss.xx]line`) while synced, else one line of text for each line. */
internal fun ServerLyrics.toText(): String = lines.joinToString("\n") { line ->
    val start = line.start ?: return@joinToString line.text
    val minutes = start / 60_000
    val seconds = start % 60_000 / 1000
    val hundredths = start % 1000 / 10
    "[%02d:%02d.%02d]%s".format(minutes, seconds, hundredths, line.text)
}
