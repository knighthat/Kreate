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

import androidx.annotation.StringRes
import me.knighthat.kreate3.composeapp.R
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.download.DownloadStage

/** How good a song is, in a word, see [youTubeLabelRes] for what it means there. */
@get:StringRes
val StreamQuality.labelRes: Int
    get() = when (this) {
        StreamQuality.LOW -> R.string.constant_stream_quality_low
        StreamQuality.MEDIUM -> R.string.constant_stream_quality_medium
        StreamQuality.HIGH -> R.string.constant_stream_quality_high
        StreamQuality.ORIGINAL -> R.string.constant_stream_quality_original
    }

@get:StringRes
val DownloadStage.labelRes: Int
    get() = when (this) {
        DownloadStage.DOWNLOADING -> R.string.constant_download_stage_downloading
        DownloadStage.QUEUED -> R.string.constant_download_stage_queued
        DownloadStage.PAUSED -> R.string.constant_download_stage_paused
        DownloadStage.FAILED -> R.string.constant_download_stage_failed
    }
