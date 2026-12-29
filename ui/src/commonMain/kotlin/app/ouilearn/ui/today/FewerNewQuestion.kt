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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.arrowsMove
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.fewer_new_body
import app.ouilearn.ui.res.fewer_new_no
import app.ouilearn.ui.res.fewer_new_title
import app.ouilearn.ui.res.fewer_new_yes
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Whether a question can come over Today now. The tour, the page about what has moved, the offer of backups,
 * and what was shared with the app all come first.
 */
@Composable
internal fun nothingElseAsks(settings: Settings): Boolean {
    val container = appContainer()
    val notes = LocalOpenNotes.current
    val waiting by container.waitingTexts.current.collectAsStateWithLifecycle()
    val backups = container.backupOffer?.answered?.collectAsStateWithLifecycle()?.value ?: true
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    // Resumed is a page that has come in whole and has nothing over it.
    return settings.tutorialSeen && settings.movedSeen && backups && waiting.isEmpty() && notes?.shared == null && notes?.notRead == null &&
        lifecycle.isAtLeast(Lifecycle.State.RESUMED)
}

/**
 * Asks someone with more reviews than their daily maximum whether they want only [fewer] new words a day, or
 * nothing for null ([app.ouilearn.data.FewerNew]). Closing the dialog keeps the number, and it isn't asked again.
 */
@Composable
internal fun FewerNewQuestion(settings: Settings, fewer: Int?, onAnswer: (perDay: Int?) -> Unit) {
    var answered by rememberSaveable { mutableStateOf(false) }
    if (fewer == null || answered || !nothingElseAsks(settings)) return
    val answer = { perDay: Int? ->
        answered = true
        onAnswer(perDay)
    }
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = { answer(null) },
        icon = { Icon(Icons.Outlined.Style, contentDescription = null) },
        title = { Text(stringResource(Res.string.fewer_new_title)) },
        text = {
            val scroll = rememberScrollState()
            ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.verticalScroll(scroll)) {
                    Text(pluralStringResource(Res.plurals.fewer_new_body, fewer, fewer, settings.newPerDay, grouped(settings.maxReviewsPerDay)))
                }
            }
        },
        confirmButton = { TextButton(onClick = { answer(fewer) }) { Text(stringResource(Res.string.fewer_new_yes, fewer)) } },
        dismissButton = { TextButton(onClick = { answer(null) }) { Text(stringResource(Res.string.fewer_new_no, settings.newPerDay)) } },
    )
}
