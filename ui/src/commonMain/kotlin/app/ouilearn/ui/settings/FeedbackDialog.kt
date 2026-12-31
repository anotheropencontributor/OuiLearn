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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.MOST_IN_A_REPORT
import app.ouilearn.ui.components.MOST_LINES
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.arrowsMove
import app.ouilearn.ui.components.keepsTyped
import app.ouilearn.ui.components.tabLeavesField
import app.ouilearn.ui.components.within
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.feedback_bug
import app.ouilearn.ui.res.feedback_bug_body_hint
import app.ouilearn.ui.res.feedback_bug_title_hint
import app.ouilearn.ui.res.feedback_feature
import app.ouilearn.ui.res.feedback_feature_body_hint
import app.ouilearn.ui.res.feedback_feature_title_hint
import app.ouilearn.ui.res.report_send
import org.jetbrains.compose.resources.stringResource

/**
 * In-app form for reporting a bug or suggesting a feature. It does not send anything on its own:
 * tapping Send opens GitHub in the browser with the title, details and app version prefilled.
 */
@Composable
fun FeedbackDialog(
    featureRequest: Boolean,
    onDismiss: () -> Unit,
    onSend: (title: String, details: String) -> Unit,
) {
    var title by rememberSaveable(featureRequest) { mutableStateOf("") }
    var details by rememberSaveable(featureRequest) { mutableStateOf("") }
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = onDismiss,
        properties = keepsTyped(title.isNotBlank() || details.isNotBlank()),
        title = {
            Text(stringResource(if (featureRequest) Res.string.feedback_feature else Res.string.feedback_bug))
        },
        text = {
            val cueScroll = androidx.compose.foundation.rememberScrollState()
            ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.verticalScroll(cueScroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    app.ouilearn.ui.entry.GitHubAccountNote()
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.within(title) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = {
                            Text(stringResource(if (featureRequest) Res.string.feedback_feature_title_hint else Res.string.feedback_bug_title_hint))
                        },
                    )
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it.within(details, MOST_IN_A_REPORT) },
                        modifier = Modifier.fillMaxWidth().tabLeavesField(),
                        minLines = 3,
                        maxLines = MOST_LINES,
                        label = {
                            Text(stringResource(if (featureRequest) Res.string.feedback_feature_body_hint else Res.string.feedback_bug_body_hint))
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSend(title.trim(), details.trim()) }) {
                Text(stringResource(Res.string.report_send))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.action_cancel))
            }
        },
    )
}
