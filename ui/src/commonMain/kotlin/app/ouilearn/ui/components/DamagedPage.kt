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

package app.ouilearn.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.ouilearn.data.Settings
import app.ouilearn.ui.platform.folderLabel
import app.ouilearn.ui.platform.rememberOpenDocument
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.backup_unreadable
import app.ouilearn.ui.res.damaged_advice
import app.ouilearn.ui.res.damaged_afresh
import app.ouilearn.ui.res.damaged_afresh_body
import app.ouilearn.ui.res.damaged_afresh_confirm
import app.ouilearn.ui.res.damaged_afresh_title
import app.ouilearn.ui.res.damaged_backups
import app.ouilearn.ui.res.damaged_body
import app.ouilearn.ui.res.damaged_choose
import app.ouilearn.ui.res.damaged_not_moved
import app.ouilearn.ui.res.damaged_still
import app.ouilearn.ui.res.damaged_title
import app.ouilearn.ui.res.damaged_trying
import app.ouilearn.ui.res.unsaved_retry
import org.jetbrains.compose.resources.stringResource

/**
 * The [ProblemPage] for a database that is damaged. Nothing happens to it until the learner chooses.
 * [replace] sets it aside and opens a new one, for the backup file it is given, or to start afresh
 * without one. [retry] opens the old one after all, if it can be read again. Both say whether the app
 * could open, and the caller then shows it, with the backup in Settings.
 */
@Composable
fun DamagedPage(settings: Settings, retry: suspend () -> Boolean, replace: suspend (backup: String?) -> Boolean) {
    val attempts = rememberAttempts()
    val notMoved = stringResource(Res.string.damaged_not_moved)
    val picker = rememberOpenDocument { file -> if (file != null) attempts.make(notMoved) { replace(file) } }
    var asks by rememberSaveable { mutableStateOf(false) }

    ProblemPage(
        settings,
        Icons.Outlined.Storage,
        stringResource(Res.string.damaged_title),
        listOfNotNull(
            stringResource(Res.string.damaged_body),
            stringResource(Res.string.damaged_advice),
            settings.autoBackupFolder.takeIf { it.isNotEmpty() }?.let { stringResource(Res.string.damaged_backups, folderLabel(it)) },
        ),
    ) {
        val still = stringResource(Res.string.damaged_still)
        val noPicker = stringResource(Res.string.backup_unreadable)
        AttemptLine(attempts, stringResource(Res.string.damaged_trying))
        AttemptButton(stringResource(Res.string.damaged_choose), attempts.running) {
            if (!attempts.running && !picker.launch(listOf("*/*"))) attempts.say(noPicker)
        }
        OtherWay(stringResource(Res.string.unsaved_retry)) { attempts.make(still, retry) }
        OtherWay(stringResource(Res.string.damaged_afresh)) { if (!attempts.running) asks = true }
    }

    if (asks) {
        ConfirmDialog(
            title = stringResource(Res.string.damaged_afresh_title),
            text = stringResource(Res.string.damaged_afresh_body),
            confirm = stringResource(Res.string.damaged_afresh_confirm),
            cancel = stringResource(Res.string.action_cancel),
            onConfirm = {
                asks = false
                attempts.make(notMoved) { replace(null) }
            },
            onCancel = { asks = false },
        )
    }
}
