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

package me.knighthat.kreate3.update

import java.io.IOException

/** The APK a release attaches for each architecture, like `kreate-arm64.apk`. */
internal fun apkName(abi: String): String = "kreate-$abi.apk"

/**
 * The architecture in the name of the APK whose version code is [versionCode], told by its last
 * digit: the index in [names] (`BuildConfig.ABIS`, universal first). `null` for a digit no APK has.
 */
internal fun abiOf(versionCode: Long, names: List<String>): String? =
    names.getOrNull((versionCode % 10).toInt())

/**
 * A check the account can't have, told to the user as [refusal]; [answered] when the server was
 * asked, so the next check on its own waits as after any other answer.
 */
class UpdateRefusedException(val refusal: UpdateRefusal, val answered: Boolean) :
    IOException(if (answered) "The server refused" else "Not signed in")
