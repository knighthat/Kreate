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

import android.content.Context
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import me.knighthat.kreate3.BuildConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The lines that say where a log came from, at the top of a crash log and of a copied/exported log. */
internal object LogHeader {

    /** `Time`, `App`, `Android`, `Device` and `ABIs`, one per line, each ending with a line break. */
    fun build(context: Context, time: Date): String {
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.ROOT)
        // The installed APK's: every APK of a release shares BuildConfig's, the universal one's
        val versionCode = runCatching {
            PackageInfoCompat.getLongVersionCode(
                context.packageManager.getPackageInfo(context.packageName, 0)
            )
        }.getOrDefault(BuildConfig.VERSION_CODE.toLong())
        return buildString {
            appendLine("Time: ${format.format(time)}")
            appendLine("App: ${BuildConfig.VERSION_NAME} ($versionCode), ${BuildConfig.BUILD_TYPE}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("ABIs: ${Build.SUPPORTED_ABIS.joinToString()}")
        }
    }
}
