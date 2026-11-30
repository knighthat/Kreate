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

package me.knighthat.kreate3.patreon

import android.content.Context
import co.touchlab.kermit.Logger
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.BuildConfig
import me.knighthat.kreate3.R
import me.knighthat.kreate3.api.PatreonSignedOutException
import me.knighthat.kreate3.api.PatreonTierException
import me.knighthat.kreate3.api.PatreonUpdates
import me.knighthat.kreate3.constant.UpdateChannel
import me.knighthat.kreate3.preferences.GlobalPreferences
import me.knighthat.kreate3.ui.navigation.PatreonSettings
import me.knighthat.kreate3.update.ApkUpdater
import me.knighthat.kreate3.update.AppRelease
import me.knighthat.kreate3.update.AppVersion
import me.knighthat.kreate3.update.UpdateRefusal
import me.knighthat.kreate3.update.UpdateRefusedException
import me.knighthat.kreate3.update.apkName
import me.knighthat.kreate3.update.parseReleaseNotes
import java.io.File
import java.io.IOException

private const val TAG = "PatreonUpdater"

/** In `noBackupFilesDir`: there once [PatreonUpdater] put the update mode back to its default. */
private const val MODE_RESTORED_FILE = "update_mode_restored"

/**
 * The patreon build's updates, from Kreate's API for the paying patron signed in: nothing is asked
 * while signed out, and the API refuses other accounts. Its links last 10 minutes, one that ran
 * out (an update offered long ago) is asked for again. Releases come from the channel the user
 * picked, else the installed version's.
 */
class PatreonUpdater internal constructor(
    context: Context,
    client: HttpClient,
    scope: CoroutineScope,
    private val account: PatreonAccount,
    private val updates: PatreonUpdates,
) : ApkUpdater(context, client, scope) {

    override val installedChannel: UpdateChannel =
        AppVersion.parse(BuildConfig.VERSION_NAME)?.channel ?: UpdateChannel.STABLE

    override suspend fun findUpdate(abi: String): AppRelease? {
        val channel = GlobalPreferences.UPDATE_CHANNEL.value ?: installedChannel
        val latest = try {
            account.withToken { updates.latest(it, channel.name.lowercase()) }
        } catch (_: PatreonSignedOutException) {
            throw UpdateRefusedException(
                UpdateRefusal(
                    text = R.string.error_update_signed_out,
                    service = R.string.patreon,
                    action = R.string.action_sign_in,
                    route = PatreonSettings,
                ),
                answered = false,
            )
        } catch (_: PatreonTierException) {
            throw UpdateRefusedException(
                UpdateRefusal(
                    text = R.string.error_update_not_a_patron,
                    service = R.string.patreon,
                    action = R.string.action_upgrade,
                    link = BuildConfig.HOMEPAGE_URL,
                ),
                answered = true,
            )
        } ?: return null

        val version = AppVersion.parse(latest.tag) ?: return null
        val installed = AppVersion.parse(BuildConfig.VERSION_NAME) ?: return null
        val apk = apkName(abi)
        if (version <= installed || apk !in latest.files) return null

        val name = latest.tag.trim().removePrefix("v")
        return AppRelease(
            version = name,
            notes = parseReleaseNotes(name, latest.notes),
            apkUrl = latest.linkTo(apk),
            // The API names neither, the system still checks the APK's signature
            size = 0,
            sha256 = null,
        )
    }

    // A newer release published meanwhile isn't installed in its place, the next check offers it
    override suspend fun renew(release: AppRelease, abi: String): AppRelease? =
        findUpdate(abi)?.takeIf { it.version == release.version }

    /**
     * Once: earlier patreon builds didn't update themselves and stored the mode as Off, which
     * nobody chose.
     */
    override suspend fun prepare() = withContext(Dispatchers.IO) {
        val restored = File(context.noBackupFilesDir, MODE_RESTORED_FILE)
        if (restored.exists()) return@withContext
        GlobalPreferences.AUTO_UPDATE_MODE.reset()
        try {
            restored.createNewFile()
        } catch (e: IOException) {
            Logger.w(e, TAG) { "Couldn't note that the update mode was restored" }
        }
        Unit
    }
}
