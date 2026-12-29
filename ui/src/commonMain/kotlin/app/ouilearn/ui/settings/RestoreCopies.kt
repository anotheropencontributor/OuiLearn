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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.data.RestoreCopies
import app.ouilearn.data.RestoreCopy
import app.ouilearn.ui.components.ConfirmDialog
import app.ouilearn.ui.components.OptionRow
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.arrowsMove
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.restore_copy_body
import app.ouilearn.ui.res.restore_copy_failed_body
import app.ouilearn.ui.res.restore_copy_failed_confirm
import app.ouilearn.ui.res.restore_copy_failed_title
import app.ouilearn.ui.res.restore_copy_go_back
import app.ouilearn.ui.res.restore_copy_last
import app.ouilearn.ui.res.restore_copy_title
import app.ouilearn.ui.res.restore_copy_words
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The way back to the progress there was before a restore. It is there once a restore has made a copy. */
@Composable
internal fun GoBackRow(vm: SettingsViewModel) {
    val copies by vm.restoreCopies.collectAsStateWithLifecycle()
    var choosing by rememberSaveable { mutableStateOf(false) }
    val newest = copies.firstOrNull() ?: return
    ActionRow(stringResource(Res.string.restore_copy_title), stringResource(Res.string.restore_copy_last, dateTimeLabel(newest.madeAt))) { choosing = true }
    if (choosing) {
        GoBackDialog(
            copies,
            onDismiss = { choosing = false },
            onConfirm = { copy ->
                choosing = false
                vm.goBack(copy)
            },
        )
    }
}

/** Says what going back does, so it asks nothing more after this: what is here now is copied first, and can be gone back to as well. */
@Composable
private fun GoBackDialog(copies: List<RestoreCopy>, onDismiss: () -> Unit, onConfirm: (RestoreCopy) -> Unit) {
    var picked by rememberSaveable { mutableStateOf(copies.first().madeAt) }
    val chosen = copies.firstOrNull { it.madeAt == picked } ?: copies.first()
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.arrowsMove(),
        title = { Text(stringResource(Res.string.restore_copy_title)) },
        text = {
            val scroll = rememberScrollState()
            ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // First, so that they are in sight on a small phone with large text.
                    Column(Modifier.selectableGroup()) {
                        copies.forEach { copy ->
                            OptionRow(
                                dateTimeLabel(copy.madeAt),
                                pluralStringResource(Res.plurals.restore_copy_words, copy.words, grouped(copy.words)),
                                selected = copy == chosen,
                                onSelect = { picked = copy.madeAt },
                            )
                        }
                    }
                    Text(stringResource(Res.string.restore_copy_body, RestoreCopies.KEEP))
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(chosen) }) { Text(stringResource(Res.string.restore_copy_go_back)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    )
}

/** Asks whether to restore although the progress here couldn't be copied first. */
@Composable
internal fun NoCopyDialog(onConfirm: () -> Unit, onCancel: () -> Unit) = ConfirmDialog(
    stringResource(Res.string.restore_copy_failed_title),
    stringResource(Res.string.restore_copy_failed_body),
    stringResource(Res.string.restore_copy_failed_confirm),
    stringResource(Res.string.action_cancel),
    onConfirm,
    onCancel,
    destructive = true,
)
