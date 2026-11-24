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

package me.knighthat.kreate3.ui.component

import android.content.res.Resources
import me.knighthat.kreate3.composeapp.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.source_better_lyrics
import me.knighthat.kreate3.composeapp.resources.source_lrclib
import me.knighthat.kreate3.composeapp.resources.source_lyrics_file
import me.knighthat.kreate3.composeapp.resources.source_lyrics_plus
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicServer
import org.jetbrains.compose.resources.getString

// The source names for code that reads Android resources, until it reads compose resources like
// SourceNames.kt does

/** What texts call the OpenSubsonic server, see [openSubsonicName]. */
fun Resources.openSubsonicName(): String =
    OpenSubsonicServer.name ?: getString(R.string.source_opensubsonic)

/** What texts call [origin]'s source, see [sourceName]. */
fun Resources.sourceName(origin: Origin): String = when (origin) {
    Origin.LOCAL -> getString(R.string.source_local)
    Origin.YOUTUBE -> getString(R.string.source_ytm)
    Origin.OPEN_SUBSONIC -> openSubsonicName()
}

/** The name of a lyrics provider's source, see [LyricsProvider.sourceRes]. */
suspend fun sourceName(provider: LyricsProvider): String = getString(
    when (provider) {
        LyricsProvider.BETTER_LYRICS -> Res.string.source_better_lyrics
        LyricsProvider.LYRICS_PLUS -> Res.string.source_lyrics_plus
        LyricsProvider.LRCLIB -> Res.string.source_lrclib
        LyricsProvider.YOUTUBE -> Res.string.source_ytm
        LyricsProvider.FILE -> Res.string.source_lyrics_file
    }
)
