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

import androidx.compose.runtime.Composable
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.source_better_lyrics
import me.knighthat.kreate3.composeapp.resources.source_jellyfin
import me.knighthat.kreate3.composeapp.resources.source_local
import me.knighthat.kreate3.composeapp.resources.source_lrclib
import me.knighthat.kreate3.composeapp.resources.source_lyrics_file
import me.knighthat.kreate3.composeapp.resources.source_lyrics_plus
import me.knighthat.kreate3.composeapp.resources.source_opensubsonic
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.lyrics.LyricsSource
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicServer
import org.jetbrains.compose.resources.StringResource

/** The name of the source an item comes from, as its own strings say it. */
val Origin.sourceRes: StringResource
    get() = when (this) {
        Origin.LOCAL -> Res.string.source_local
        Origin.YOUTUBE -> Res.string.source_ytm
        Origin.OPEN_SUBSONIC -> Res.string.source_opensubsonic
        Origin.JELLYFIN -> Res.string.source_jellyfin
    }

/**
 * What texts call the OpenSubsonic server: the name of its software, like "Navidrome", or the
 * source's name until the active profile's server said it.
 */
fun openSubsonicName(): UiText =
    OpenSubsonicServer.name?.let(UiText::Plain) ?: UiText.Res(Res.string.source_opensubsonic)

/** What texts call [origin]'s source: [openSubsonicName] for OpenSubsonic, else its name. */
fun sourceName(origin: Origin): UiText =
    if (origin == Origin.OPEN_SUBSONIC) openSubsonicName() else UiText.Res(origin.sourceRes)

/** The name of a lyrics provider, as its source is called. */
val LyricsProvider.sourceRes: StringResource
    get() = when (this) {
        LyricsProvider.BETTER_LYRICS -> Res.string.source_better_lyrics
        LyricsProvider.LYRICS_PLUS -> Res.string.source_lyrics_plus
        LyricsProvider.LRCLIB -> Res.string.source_lrclib
        LyricsProvider.YOUTUBE -> Res.string.source_ytm
        LyricsProvider.OPEN_SUBSONIC -> Res.string.source_opensubsonic
        LyricsProvider.FILE -> Res.string.source_lyrics_file
    }

/** What texts call a lyrics provider: [openSubsonicName] for the server's, else [sourceRes]. */
fun LyricsProvider.sourceName(): UiText =
    if (this == LyricsProvider.OPEN_SUBSONIC) openSubsonicName() else UiText.Res(sourceRes)

/** The name of the source, as its provider is called. */
val LyricsSource.name: String
    @Composable
    get() = provider.sourceName().asString()
