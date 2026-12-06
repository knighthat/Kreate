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

package me.knighthat.kreate3.provider.opensubsonic

/**
 * The lyrics a server has for a song, one of the `structuredLyrics` of `getLyricsBySongId`.
 *
 * @property synced whether the lines have a time, else [LyricsLine.start] is `null` for all
 * @property language ISO 639 code the server gave, `und` or `xxx` when it doesn't know
 * @property lines in the order to show them
 */
data class ServerLyrics(
    val synced: Boolean,
    val language: String,
    val lines: List<LyricsLine>,
) {

    /**
     * @property start milliseconds from the start of the song, with the lyrics' offset applied;
     * `null` for lyrics that aren't synced
     */
    data class LyricsLine(val start: Long?, val text: String)
}
