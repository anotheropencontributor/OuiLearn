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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.notes.LocalOpenNotes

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
            Snackbar(data, actionOnNewLine = visuals.actionLabel != null && word + button + AROUND + (if (visuals.withDismissAction) CLOSE else 0.dp) > maxWidth)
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
