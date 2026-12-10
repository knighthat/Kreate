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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import me.knighthat.kreate3.ui.component.KreateDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.BuildConfig
import me.knighthat.kreate3.R
import me.knighthat.kreate3.api.RemoteFile
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_check_again
import me.knighthat.kreate3.composeapp.resources.action_restore
import me.knighthat.kreate3.composeapp.resources.dialog_body_restore_a_backup
import me.knighthat.kreate3.composeapp.resources.dialog_title_restore_a_backup
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.setting_description_configure_patreon_status_signed_out
import me.knighthat.kreate3.composeapp.resources.status_deleting
import me.knighthat.kreate3.composeapp.resources.status_reading
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.Tooltip
import me.knighthat.kreate3.ui.component.asString
import me.knighthat.kreate3.ui.component.fileSize
import me.knighthat.kreate3.ui.component.rememberOpenLink
import me.knighthat.kreate3.ui.navigation.LocalNavigator
import me.knighthat.kreate3.ui.navigation.PatreonSettings
import me.knighthat.kreate3.ui.screen.settings.SettingsItem
import me.knighthat.kreate3.ui.screen.settings.backup.RemoteBackupsViewModel.Restoring.Step
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import java.text.DateFormat
import java.util.Date
import kotlin.time.Instant
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlowAsState
import me.knighthat.kreate3.composeapp.resources.action_sign_in

/** The Remote tab of the Backup page: the backups kept online with the Patreon account. */
@Composable
fun RemoteBackupsPage(
    contentPadding: PaddingValues,
    viewModel: RemoteBackupsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectFlowAsState()
    val checking by viewModel.checking.collectFlowAsState()
    val restoring by viewModel.restoring.collectFlowAsState()
    val deleting by viewModel.deleting.collectFlowAsState()
    val saving by viewModel.saving.collectFlowAsState()
    val saveTo = rememberLauncherForActivityResult(CreateDocument("application/zip")) { uri ->
        val file = viewModel.toSave
        viewModel.toSave = null
        if (uri != null && file != null) viewModel.save(file, uri)
    }
    val binarySizes by Preferences.BINARY_SIZES.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val openLink = rememberOpenLink()

    RemoteBackupsContent(
        state = state,
        checking = checking,
        restoring = restoring,
        deleting = deleting,
        saving = saving,
        binarySizes = binarySizes,
        contentPadding = contentPadding,
        onSignIn = { navigator?.open(PatreonSettings) },
        // The patreon build's homepage is its Patreon page, with the tiers
        onUpgrade = { openLink(BuildConfig.HOMEPAGE_URL) },
        onRetry = viewModel::retry,
        onCheckMembership = viewModel::checkMembership,
        onRestore = viewModel::restore,
        onDelete = viewModel::delete,
        onSave = {
            viewModel.toSave = it
            saveTo.launch(it.name)
        },
    )
}

/**
 * @param checking whether the membership is being asked again
 * @param restoring the backup being restored, see [RemoteBackupsViewModel.restore]
 * @param deleting the backup being deleted, see [RemoteBackupsViewModel.delete]
 * @param onRestore restores a backup, once the user agreed to replace everything
 * @param onDelete deletes a backup online, once the user agreed
 * @param saving the backup being saved to a file, see [RemoteBackupsViewModel.save]
 * @param onSave asks where to save a backup, without restoring it
 * @param binarySizes see [Preferences.BINARY_SIZES]
 */
@Composable
private fun RemoteBackupsContent(
    state: RemoteBackupsState,
    checking: Boolean,
    restoring: RemoteBackupsViewModel.Restoring?,
    deleting: RemoteFile?,
    saving: RemoteFile?,
    binarySizes: Boolean,
    contentPadding: PaddingValues,
    onSignIn: () -> Unit,
    onUpgrade: () -> Unit,
    onRetry: () -> Unit,
    onCheckMembership: () -> Unit,
    onRestore: (RemoteFile) -> Unit,
    onDelete: (RemoteFile) -> Unit,
    onSave: (RemoteFile) -> Unit,
) {
    var confirmRestore by remember { mutableStateOf<RemoteFile?>(null) }
    var confirmDelete by remember { mutableStateOf<RemoteFile?>(null) }
    // One restore, delete or save at a time
    val idle = restoring == null && deleting == null && saving == null

    when (state) {
        RemoteBackupsState.Loading -> Notice(contentPadding) { CircularProgressIndicator() }

        RemoteBackupsState.SignedOut -> Notice(contentPadding) {
            Message(stringResource(Res.string.setting_description_configure_patreon_status_signed_out))
            TextButton(onClick = onSignIn) { Text(stringResource(Res.string.action_sign_in)) }
        }

        RemoteBackupsState.Locked -> Notice(contentPadding) {
            Message(stringResource(R.string.status_remote_backups_not_in_tier))
            TextButton(onClick = onUpgrade) { Text(stringResource(R.string.action_upgrade)) }
            // The pledge may have just changed, or the token is older than its features
            TextButton(onClick = onCheckMembership, enabled = !checking) {
                Text(stringResource(Res.string.action_check_again))
            }
        }

        RemoteBackupsState.Failed -> Notice(contentPadding) {
            Message(stringResource(R.string.status_couldnt_load_remote_backups))
            TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        }

        is RemoteBackupsState.Loaded -> if (state.files.isEmpty()) {
            Notice(contentPadding) {
                Message(stringResource(R.string.status_no_remote_backups))
                Message(stringResource(R.string.status_remote_backups_kept))
            }
        } else {
            val resources = LocalResources.current
            val dateFormat = remember {
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            }
            LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
                item {
                    Text(
                        stringResource(R.string.status_remote_backups_kept),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                items(state.files, key = RemoteFile::name) { file ->
                    val size = fileSize(file.size, binarySizes).asString()
                    val step = restoring?.takeIf { it.file == file }?.step
                    val uploaded = file.lastModified
                    val summary = when {
                        deleting == file -> stringResource(Res.string.status_deleting)
                        saving == file -> stringResource(R.string.status_downloading)
                        step == Step.DOWNLOADING -> stringResource(R.string.status_downloading)
                        step == Step.READING ->
                            stringResource(Res.string.status_reading)

                        uploaded != null ->
                            "$size · ${dateFormat.format(Date(uploaded.toEpochMilliseconds()))}"

                        else -> size
                    }
                    SettingsItem(
                        title = file.name,
                        summary = summary,
                        onClick = if (idle) ({ confirmRestore = file }) else null,
                        trailing = {
                            Row {
                                RowButton(
                                    icon = R.drawable.download,
                                    description = stringResource(R.string.semantic_save_backup),
                                    onClick = { onSave(file) },
                                    enabled = idle,
                                )
                                RowButton(
                                    icon = R.drawable.close,
                                    description = stringResource(R.string.semantic_delete_backup),
                                    onClick = { confirmDelete = file },
                                    enabled = idle,
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    confirmDelete?.let { file ->
        KreateDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.dialog_title_delete_backup)) },
            text = {
                Text(
                    stringResource(
                        R.string.dialog_body_delete_backup,
                        stringResource(Res.string.quoted, file.name)
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = null
                        onDelete(file)
                    },
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            },
        )
    }

    confirmRestore?.let { file ->
        RestoreDialog(
            onRestore = {
                confirmRestore = null
                onRestore(file)
            },
            onDismiss = { confirmRestore = null },
        )
    }
}

/** An icon button at the end of a backup's row, named in its [Tooltip]. */
@Composable
private fun RowButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean,
) = Tooltip(description) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(painterResource(icon), description)
    }
}

@Composable
private fun RestoreDialog(onRestore: () -> Unit, onDismiss: () -> Unit) = KreateDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.dialog_title_restore_a_backup)) },
    text = { Text(stringResource(Res.string.dialog_body_restore_a_backup)) },
    confirmButton = {
        TextButton(onClick = onRestore) { Text(stringResource(Res.string.action_restore)) }
    },
    dismissButton = {
        TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
    },
)

@Composable
private fun Notice(contentPadding: PaddingValues, content: @Composable () -> Unit) = Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    modifier = Modifier
        .fillMaxSize()
        .padding(contentPadding)
        .padding(horizontal = 32.dp),
) { content() }

@Composable
private fun Message(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
)

@ScreenPreviews
@Composable
private fun RemoteBackupsPreview() = PreviewTheme {
    RemoteBackupsContent(
        checking = false,
        restoring = null,
        deleting = null,
        saving = null,
        state = RemoteBackupsState.Loaded(
            listOf(
                RemoteFile("kreate_20261115.zip", 4_812_000, Instant.parse("2026-11-15T09:30:00Z")),
                RemoteFile("kreate_20261015.zip", 4_506_000, Instant.parse("2026-10-15T09:30:00Z")),
                RemoteFile("kreate_20260915.zip", 4_120_000, null),
            )
        ),
        binarySizes = false,
        contentPadding = PaddingValues(),
        onSignIn = {},
        onUpgrade = {},
        onRetry = {},
        onCheckMembership = {},
        onRestore = {},
        onDelete = {},
        onSave = {},
    )
}
