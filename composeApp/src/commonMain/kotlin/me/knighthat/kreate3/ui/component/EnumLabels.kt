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

@file:JvmName("SharedEnumLabels")

package me.knighthat.kreate3.ui.component

import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.constant_opensubsonic_auth_api_key
import me.knighthat.kreate3.composeapp.resources.constant_opensubsonic_auth_password
import me.knighthat.kreate3.composeapp.resources.constant_stream_quality_high
import me.knighthat.kreate3.composeapp.resources.constant_stream_quality_low
import me.knighthat.kreate3.composeapp.resources.constant_stream_quality_medium
import me.knighthat.kreate3.composeapp.resources.constant_stream_quality_original
import me.knighthat.kreate3.constant.OpenSubsonicAuth
import me.knighthat.kreate3.constant.StreamQuality
import org.jetbrains.compose.resources.StringResource

/** How good a song is, in a word, see [youTubeLabelRes] for what it means there. */
val StreamQuality.labelRes: StringResource
    get() = when (this) {
        StreamQuality.LOW -> Res.string.constant_stream_quality_low
        StreamQuality.MEDIUM -> Res.string.constant_stream_quality_medium
        StreamQuality.HIGH -> Res.string.constant_stream_quality_high
        StreamQuality.ORIGINAL -> Res.string.constant_stream_quality_original
    }

/** The way of signing in to the OpenSubsonic server, as its segment and chip say it. */
val OpenSubsonicAuth.labelRes: StringResource
    get() = when (this) {
        OpenSubsonicAuth.PASSWORD -> Res.string.constant_opensubsonic_auth_password
        OpenSubsonicAuth.API_KEY -> Res.string.constant_opensubsonic_auth_api_key
    }
