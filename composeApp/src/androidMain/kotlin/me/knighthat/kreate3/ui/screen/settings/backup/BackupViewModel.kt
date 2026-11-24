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

package me.knighthat.kreate3.ui.screen.settings.backup

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.knighthat.kreate3.AppRestarter
import me.knighthat.kreate3.backup.Backup
import me.knighthat.kreate3.backup.BackupException
import me.knighthat.kreate3.backup.LegacyBackup
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.setting_description_backup_status_default_profile_only
import me.knighthat.kreate3.composeapp.resources.status_backup_saved
import me.knighthat.kreate3.composeapp.resources.status_couldnt_read_backup
import me.knighthat.kreate3.composeapp.resources.status_couldnt_save_backup
import me.knighthat.kreate3.database.repository.UserRepository
import me.knighthat.kreate3.notification.AppChannel
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.preferences.Profile
import me.knighthat.kreate3.preferences.ProfileManager
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import java.io.FileNotFoundException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What [BackupViewModel] is doing. */
enum class BackupTask { EXPORT, RESTORE }

/**
 * Saves a backup to a file the user picked, and restores one. The work runs on [scope], so it
 * finishes even when the screen is left.
 *
 * A backup holds every profile, so only the default profile may save or restore one.
 */
class BackupViewModel(
    private val context: Context,
    private val backup: Backup,
    private val legacyBackup: LegacyBackup,
    private val scope: CoroutineScope,
    private val profileManager: ProfileManager,
    private val userRepository: UserRepository,
    private val notifier: Notifier,
    private val restarter: AppRestarter,
) : ViewModel() {

    private val _working = MutableStateFlow<BackupTask?>(null)

    /** What is being done now, `null` when nothing. */
    val working: StateFlow<BackupTask?> = _working.asStateFlow()

    /** Name suggested for a new backup, like `kreate_backup_1.0_2026-10-14_16-44-05.zip`. */
    fun fileName(): String {
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        val time = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(Date())
        return "kreate_backup_${version}_$time.zip"
    }

    fun export(uri: Uri) = run(
        BackupTask.EXPORT,
        Res.string.status_couldnt_save_backup
    ) {
        backup.export(openStream { context.contentResolver.openOutputStream(uri, "wt") })
        notifier.post(getString(Res.string.status_backup_saved))
    }

    /**
     * Restores the backup at [uri], the app restarts when it can be restored. A zip from the old
     * Kreate app is told by its manifest and imported instead.
     */
    fun restore(uri: Uri) = run(
        BackupTask.RESTORE,
        Res.string.status_couldnt_read_backup,
        AppChannel.OTHER,
    ) {
        val isLegacy = openStream { context.contentResolver.openInputStream(uri) }
            .use(LegacyBackup::isLegacy)
        val input = openStream { context.contentResolver.openInputStream(uri) }
        input.use { if (isLegacy) legacyBackup.stage(it) else backup.stage(it) }
        restarter.restartApp()
    }

    private fun <T> openStream(open: () -> T?): T =
        open() ?: throw FileNotFoundException()

    /**
     * @param channel where [failure] goes while no screen shows messages, see `Message.channel`
     */
    private fun run(
        task: BackupTask,
        failure: StringResource,
        channel: AppChannel? = null,
        work: suspend () -> Unit,
    ) {
        if (_working.value != null) return
        if (profileManager.activeId.value != Profile.DEFAULT_ID) {
            viewModelScope.launch {
                val name = userRepository.find(Profile.DEFAULT_ID).first()?.name ?: return@launch
                notifier.post(
                    getString(
                        Res.string.setting_description_backup_status_default_profile_only,
                        getString(Res.string.quoted, name)
                    )
                )
            }
            return
        }
        _working.value = task

        viewModelScope.launch {
            try {
                scope.async { work() }.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                notifier.post(e.describe(context), channel)
            } catch (_: IOException) {
                notifier.post(getString(failure), channel)
            } catch (_: SecurityException) {
                notifier.post(getString(failure), channel)
            } finally {
                _working.value = null
            }
        }
    }
}
