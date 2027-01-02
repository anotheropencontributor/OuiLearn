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

package app.ouilearn.ui.notes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.ouilearn.core.notes.NoteLimits
import app.ouilearn.core.notes.noteStart
import app.ouilearn.core.wordlist.ListFile
import app.ouilearn.core.wordlist.WordList
import app.ouilearn.ui.components.LocalPageFoot
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.MessageHost
import app.ouilearn.ui.components.PageFoot
import app.ouilearn.ui.components.arrowsMove
import app.ouilearn.ui.components.followsTabs
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.hasFoot
import app.ouilearn.ui.platform.rememberFullDay
import app.ouilearn.ui.platform.screenReaderOn
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.keep_text_cards
import app.ouilearn.ui.res.keep_text_confirm
import app.ouilearn.ui.res.keep_text_title
import app.ouilearn.ui.res.keep_text_too_long
import app.ouilearn.ui.res.list_file_empty
import app.ouilearn.ui.res.list_file_failed
import app.ouilearn.ui.res.list_file_large
import app.ouilearn.ui.res.note_too_long
import app.ouilearn.ui.res.own_add_button
import app.ouilearn.ui.res.shared_file_kind
import kotlin.uuid.Uuid
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.firstOrNull
import org.jetbrains.compose.resources.stringResource

/**
 * Asks what to keep a text shared from another app as: a note, which [onOpen] opens by its ID, or a text to
 * read. One that looks like a list of words can become cards instead. [onRead] and [onCards] open the page for it.
 */
@Composable
fun KeepTextDialog(notes: OpenNotes, onCards: () -> Unit, onRead: () -> Unit, onOpen: (String) -> Unit) {
    // Android may close the app while the learner copies something elsewhere, and the question then comes back
    // with the page. What is too long for a note isn't kept: there is nothing to answer about it.
    var saved by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(notes) {
        if (notes.shared == null) notes.shared = saved
        snapshotFlow { notes.shared }.collect { asked -> saved = asked?.takeIf { it.length <= NoteLimits.TEXT } }
    }
    val text = notes.shared ?: return
    val name = rememberFullDay()
    val close = { notes.shared = null }
    if (text.length > NoteLimits.TEXT) {
        AlertDialog(
            modifier = Modifier.arrowsMove(),
            onDismissRequest = close,
            text = { Text(stringResource(Res.string.keep_text_too_long, grouped(text.length), grouped(NoteLimits.TEXT))) },
            confirmButton = { TextButton(onClick = close) { Text(stringResource(Res.string.action_close)) } },
        )
        return
    }
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = close,
        title = { Text(stringResource(Res.string.keep_text_title)) },
        text = { Text(noteStart(text, SHOWN, between = "\n")) },
        confirmButton = {
            TextButton(
                onClick = {
                    close()
                    notes.keepText(text, name, onOpen)
                },
            ) { Text(stringResource(Res.string.keep_text_confirm), textAlign = TextAlign.Center) }
        },
        dismissButton = {
            val list = remember(text) { WordList.isLikely(text) }
            TextButton(
                onClick = {
                    close()
                    notes.receive(text)
                    if (list) onCards() else onRead()
                },
            ) { Text(stringResource(if (list) Res.string.keep_text_cards else Res.string.own_add_button), textAlign = TextAlign.Center) }
            // Large text stacks the buttons in this order, and Cancel comes last.
            TextButton(onClick = close) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}

private const val SHOWN = 240

/** Says why a file shared from another app gives nothing to open. */
@Composable
fun NotReadDialog(notes: OpenNotes) {
    val file = notes.notRead ?: return
    val close = { notes.notRead = null }
    val why = when (file.why) {
        ListFile.OtherKind -> Res.string.shared_file_kind
        ListFile.Empty -> Res.string.list_file_empty
        is ListFile.TooLarge -> Res.string.list_file_large
        else -> Res.string.list_file_failed
    }
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = close,
        text = { Text(stringResource(why)) },
        confirmButton = { TextButton(onClick = close) { Text(stringResource(Res.string.action_close)) } },
    )
}

/** Under a field for the note on a word, when what was put in it didn't fit. */
@Composable
fun NoteTooLong() = Text(stringResource(Res.string.note_too_long, grouped(NoteLimits.TEXT)))

/** [content], a page, with what [OpenNotes] has to say at its foot while it is the page in front. */
@Composable
fun NoteMessages(content: @Composable () -> Unit) {
    val open = LocalOpenNotes.current
    val foot = remember { PageFoot() }
    Box(Modifier.fillMaxSize().hasFoot(foot)) {
        CompositionLocalProvider(LocalPageFoot provides foot, content = content)
        if (open == null) return@Box
        val message by open.message.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val unhurried = screenReaderOn()
        val page = rememberSaveable { Uuid.random().toString() }
        val text = message?.let { said -> said.of?.let { stringResource(said.text, stringResource(it)) } ?: stringResource(said.text) }
        val action = message?.action?.let { stringResource(it) }
        LaunchedEffect(message) {
            val now = message ?: return@LaunchedEffect
            now.fits?.firstOrNull { !it } ?: return@LaunchedEffect
            open.said(now)
        }
        LaunchedEffect(message, lifecycle) {
            val now = message ?: return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                if (!open.belongsOn(page, now)) return@repeatOnLifecycle
                launch {
                    delay(SEEN)
                    now.wasSeen = true
                }
                val answer = snackbar.showSnackbar(
                    text.orEmpty(),
                    action,
                    withDismissAction = unhurried,
                    duration = if (unhurried) SnackbarDuration.Indefinite else SnackbarDuration.Long,
                )
                if (answer == SnackbarResult.ActionPerformed) open.act(now)
                open.said(now)
            }
        }
        val above = with(LocalDensity.current) { foot.height.toDp() }
        MessageHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).then(
                if (above > 0.dp) {
                    Modifier.padding(bottom = above)
                } else {
                    Modifier.navigationBarsPadding().imePadding().padding(bottom = LocalTabBarClearance.current).followsTabs()
                },
            ),
            shared = true,
        )
    }
}

/** How long a message is there before it counts as seen: longer than a page takes to close after what it speaks of. */
private const val SEEN = 1_000L
