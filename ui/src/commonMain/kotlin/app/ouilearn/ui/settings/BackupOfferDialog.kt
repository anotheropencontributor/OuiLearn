/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
 *
 * Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
 * the GPL allows.
 */

package app.ouilearn.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.arrowsMove
import app.ouilearn.ui.platform.BackupOffer
import app.ouilearn.ui.platform.rememberBackupFolderPicker
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.store_backup_body
import app.ouilearn.ui.res.store_backup_choose
import app.ouilearn.ui.res.store_backup_later
import app.ouilearn.ui.res.store_backup_title
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The one-time offer of daily backups, for a copy of the app whose progress goes with it when it is
 * uninstalled. A chosen folder turns automatic backups on there and gets its first backup at once,
 * as in Settings. Either answer, or closing the dialog, ends the offer for good.
 */
@Composable
fun BackupOfferDialog(offer: BackupOffer) {
    val container = appContainer()
    val picker = rememberBackupFolderPicker(
        previous = { container.settingsState.value?.autoBackupFolder.orEmpty() },
        onPicked = { folder, lost ->
            offer.answer()
            // On the app's scope, so the first backup finishes after the dialog has gone.
            container.scope.launch {
                container.settings.update { it.withAutoBackupIn(folder, lost) }
                container.autoBackupNow()
            }
        },
        // The dialog stays, so another folder can be chosen or the offer declined.
        onFailed = {},
    )
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = offer::answer,
        icon = { Icon(Icons.Outlined.Backup, contentDescription = null) },
        title = { Text(stringResource(Res.string.store_backup_title)) },
        text = {
            val scroll = rememberScrollState()
            ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(Res.string.store_backup_body))
                }
            }
        },
        confirmButton = { TextButton(onClick = { picker.launch(Unit) }) { Text(stringResource(Res.string.store_backup_choose)) } },
        dismissButton = { TextButton(onClick = offer::answer) { Text(stringResource(Res.string.store_backup_later)) } },
    )
}
