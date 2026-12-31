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

package app.ouilearn.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.ouilearn.data.Settings
import app.ouilearn.ui.about.LATEST_URL
import app.ouilearn.ui.about.rememberLinkOpener
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.arrowsMove
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.update_reminder_body
import app.ouilearn.ui.res.update_reminder_open
import app.ouilearn.ui.res.update_reminder_portable
import app.ouilearn.ui.res.update_reminder_stop
import app.ouilearn.ui.res.update_reminder_title
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Says that the app hasn't been updated for [months], and that it can't know whether there is a newer version,
 * with a link to the latest one ([app.ouilearn.data.UpdateReminder]). [onShown] is called as it opens, since it
 * comes once a month whatever the learner presses.
 */
@Composable
internal fun UpdateReminderDialog(settings: Settings, months: Int?, portable: Boolean, onShown: () -> Unit) {
    // Kept apart from [months], which goes as soon as it counts as said.
    var shown by rememberSaveable { mutableStateOf<Int?>(null) }
    val opens = months != null && nothingElseAsks(settings)
    LaunchedEffect(opens) {
        if (opens && shown == null) {
            shown = months
            onShown()
        }
    }
    val said = shown ?: return
    val open = rememberLinkOpener()
    val close = { shown = null }
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = close,
        icon = { Icon(Icons.Outlined.Update, contentDescription = null) },
        title = { Text(stringResource(Res.string.update_reminder_title)) },
        text = {
            val scroll = rememberScrollState()
            ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    Text(pluralStringResource(Res.plurals.update_reminder_body, said, said))
                    if (portable) Text(stringResource(Res.string.update_reminder_portable))
                    Text(stringResource(Res.string.update_reminder_stop))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                close()
                open(LATEST_URL)
            }) { Text(stringResource(Res.string.update_reminder_open)) }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(Res.string.action_close)) } },
    )
}
