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

package me.knighthat.kreate3.logging

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.R
import me.knighthat.kreate3.notification.Notifier
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What the Logging settings do with the log files, each tells the user how it went. */
internal object LogActions {

    /** Name suggested for an export, like `kreate_log_2026-11-04_16-44-05.log`. */
    fun exportName(): String =
        "kreate_log_${SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(Date())}.log"

    /** Copies the latest part of the log, see [LogFiles.latest], to the clipboard, under a header. */
    suspend fun copy(context: Context, notifier: Notifier) {
        AppLog.flush()
        val log = withContext(Dispatchers.IO) { LogFiles.latest(LogFiles.logDirectory(context)) }
        if (log.isEmpty()) {
            notifier.post(context.getString(R.string.snackbar_log_empty))
            return
        }
        val text = LogHeader.build(context, Date()) + "\n" + log

        context.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("Kreate log", text))
        notifier.post(context.getString(R.string.snackbar_log_copied))
    }

    /** Writes the latest log file to [uri], under a header. */
    suspend fun export(context: Context, uri: Uri, notifier: Notifier) {
        AppLog.flush()
        val saved = try {
            // False when there is no log file at all
            withContext(Dispatchers.IO) {
                val output = context.contentResolver.openOutputStream(uri, "wt")
                    ?: throw IOException("No stream for the file")
                val header = LogHeader.build(context, Date())
                output.use { LogFiles.write(LogFiles.logDirectory(context), header, it) }
            }
        } catch (e: IOException) {
            co.touchlab.kermit.Logger.w(e, "LogActions") { "Couldn't export the log files" }
            false
        }
        // The file picker just closed, the screen listens again only a moment later
        notifier.awaitScreen()
        notifier.post(
            context.getString(if (saved) R.string.snackbar_log_saved else R.string.snackbar_log_save_failed)
        )
    }
}
