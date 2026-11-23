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
import androidx.annotation.StringRes
import me.knighthat.kreate3.composeapp.R
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicServer

/** The name of the source an item comes from, as its own strings say it. */
@get:StringRes
val Origin.sourceRes: Int
    get() = when (this) {
        Origin.LOCAL -> R.string.source_local
        Origin.YOUTUBE -> R.string.source_ytm
        Origin.OPEN_SUBSONIC -> R.string.source_opensubsonic
    }

/**
 * What texts call the OpenSubsonic server: the name of its software, like "Navidrome", or the
 * source's name until the active profile's server said it.
 */
fun Resources.openSubsonicName(): String =
    OpenSubsonicServer.name ?: getString(R.string.source_opensubsonic)

/** What texts call [origin]'s source: [openSubsonicName] for OpenSubsonic, else its name. */
fun Resources.sourceName(origin: Origin): String =
    if (origin == Origin.OPEN_SUBSONIC) openSubsonicName() else getString(origin.sourceRes)

/** The name of a lyrics provider, as its source is called. */
@get:StringRes
val LyricsProvider.sourceRes: Int
    get() = when (this) {
        LyricsProvider.BETTER_LYRICS -> R.string.source_better_lyrics
        LyricsProvider.LYRICS_PLUS -> R.string.source_lyrics_plus
        LyricsProvider.LRCLIB -> R.string.source_lrclib
        LyricsProvider.YOUTUBE -> R.string.source_ytm
        LyricsProvider.FILE -> R.string.source_lyrics_file
    }
