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

import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.constant_download_stage_downloading
import me.knighthat.kreate3.composeapp.resources.constant_download_stage_failed
import me.knighthat.kreate3.composeapp.resources.constant_download_stage_paused
import me.knighthat.kreate3.composeapp.resources.constant_download_stage_queued
import me.knighthat.kreate3.download.DownloadStage
import org.jetbrains.compose.resources.StringResource

/** What a download is doing, in a word. */
val DownloadStage.labelRes: StringResource
    get() = when (this) {
        DownloadStage.DOWNLOADING -> Res.string.constant_download_stage_downloading
        DownloadStage.QUEUED -> Res.string.constant_download_stage_queued
        DownloadStage.PAUSED -> Res.string.constant_download_stage_paused
        DownloadStage.FAILED -> Res.string.constant_download_stage_failed
    }
