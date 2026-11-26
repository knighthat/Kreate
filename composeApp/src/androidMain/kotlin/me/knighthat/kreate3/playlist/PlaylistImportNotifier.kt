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

package me.knighthat.kreate3.playlist

/** What an import of playlists tells the user while it runs. The app binds the one that does. */
interface PlaylistImportNotifier {

    /**
     * Shows what the import [importId] of the playlists [names] does: [step], or [searched] songs
     * of how many while searching.
     */
    fun progress(importId: Long, names: List<String>, step: ImportStep, searched: SearchCount?)

    /** Takes the progress of the import [importId] away, it ended or was dropped. */
    fun cancelProgress(importId: Long)

    /** Shows how the playlist [key] of an import went, see [PlaylistOutcome]. */
    fun result(key: Long, outcome: PlaylistOutcome)
}
