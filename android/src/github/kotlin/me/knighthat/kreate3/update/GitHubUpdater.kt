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

import android.content.Context
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CoroutineScope
import me.knighthat.kreate3.BuildConfig
import java.io.IOException

/** The latest stable release of the official repository; GitHub leaves out drafts and betas. */
private const val LATEST_URL = "https://api.github.com/repos/knighthat/kreate/releases/latest"

/** The github build's updates, from the releases of the official repository. */
class GitHubUpdater internal constructor(
    context: Context,
    private val client: HttpClient,
    scope: CoroutineScope,
) : ApkUpdater(context, client, scope) {

    override suspend fun findUpdate(abi: String): AppRelease? {
        val response = client.get(LATEST_URL) {
            header(HttpHeaders.Accept, "application/vnd.github+json")
        }
        if (!response.status.isSuccess())
            throw IOException("GitHub answered ${response.status.value}")
        return response.body<GitHubRelease>().updateFor(BuildConfig.VERSION_NAME, abi)
    }
}
