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

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_close
import org.jetbrains.compose.resources.stringResource

/**
 * A page's short messages. The button goes under the text where the two side by side would break a word of it.
 * The messages that all pages share ([shared]) come up in the same place, so the newer of the two takes the other away.
 */
@Composable
fun MessageHost(messages: SnackbarHostState, modifier: Modifier = Modifier, shared: Boolean = false) {
    val others = LocalOpenNotes.current.takeUnless { shared }
    if (others != null) {
        LaunchedEffect(others, messages) { others.message.collect { if (it != null) messages.currentSnackbarData?.dismiss() } }
        LaunchedEffect(others, messages.currentSnackbarData) { if (messages.currentSnackbarData != null) others.unsay() }
    }
    SnackbarHost(messages, modifier) { data ->
        BoxWithConstraints {
            val visuals = data.visuals
            val word = longestWord(listOf(visuals.message), MaterialTheme.typography.bodyMedium)
            val button = visuals.actionLabel?.let { labelWidths(listOf(it), MaterialTheme.typography.labelLarge).single() } ?: 0.dp
            Snackbar(
                Modifier.padding(12.dp),
                action = visuals.actionLabel?.let { label ->
                    { TextButton(onClick = data::performAction, colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor)) { Text(label) } }
                },
                dismissAction = if (!visuals.withDismissAction) null else {
                    { IconButton(onClick = data::dismiss) { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.action_close)) } }
                },
                actionOnNewLine = visuals.actionLabel != null && word + button + AROUND + (if (visuals.withDismissAction) CLOSE else 0.dp) > maxWidth,
                // Material leaves 6 dp over and under several lines, where the sides have 16.
                content = { Text(visuals.message, Modifier.padding(vertical = 6.dp)) },
            )
        }
    }
}

/** Shows [message] in place of the one before it, which would otherwise keep it waiting. */
suspend fun SnackbarHostState.showNow(message: String, action: String? = null, duration: SnackbarDuration = SnackbarDuration.Short): SnackbarResult {
    currentSnackbarData?.dismiss()
    return showSnackbar(message, action, duration = duration)
}

/** The space Material leaves around the message, the text, and the button. */
private val AROUND = 84.dp
private val CLOSE = 48.dp
