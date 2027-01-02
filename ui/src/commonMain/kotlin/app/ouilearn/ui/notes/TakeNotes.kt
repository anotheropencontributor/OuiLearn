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

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.backup.BackupException
import app.ouilearn.data.DataServices
import app.ouilearn.data.NotesInBackup
import app.ouilearn.data.TakenNotes
import app.ouilearn.ui.components.ConfirmDialog
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.platform.Launcher
import app.ouilearn.ui.platform.rememberOpenDocument
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.action_undo
import app.ouilearn.ui.res.backup_damaged
import app.ouilearn.ui.res.backup_newer
import app.ouilearn.ui.res.backup_unreadable
import app.ouilearn.ui.res.backup_unsupported
import app.ouilearn.ui.res.notes_take_added
import app.ouilearn.ui.res.notes_take_changed
import app.ouilearn.ui.res.notes_take_confirm
import app.ouilearn.ui.res.notes_take_deleted
import app.ouilearn.ui.res.notes_take_doubled
import app.ouilearn.ui.res.notes_take_nothing
import app.ouilearn.ui.res.notes_take_only
import app.ouilearn.ui.res.notes_take_title
import app.ouilearn.ui.res.notes_take_wordless
import app.ouilearn.ui.res.notes_taken
import app.ouilearn.ui.res.notes_untaken
import app.ouilearn.ui.settings.PasswordDialog
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Where taking the notes of a backup is. */
sealed interface Taking {
    data class Password(val file: String, val wrong: Boolean) : Taking

    /** The learner reads what would be added before anything is. */
    class Ask(val backup: NotesInBackup, val would: TakenNotes) : Taking

    /** Done, and to be undone for as long as the page is open. */
    class Taken(val notes: TakenNotes) : Taking
    data class Told(val text: StringResource) : Taking
}

/** Takes the notes alone out of a backup, from another device say, and leaves the rest of it. */
class TakeNotesViewModel(private val data: DataServices) : ViewModel() {
    var state by mutableStateOf<Taking?>(null)
        private set
    private var busy = false

    fun picked(file: String) = work {
        if (data.backups.isEncrypted(file)) state = Taking.Password(file, wrong = false) else ask(file, null)
    }

    fun unlock(file: String, password: CharArray) = work {
        try {
            ask(file, password)
        } catch (_: BackupException.WrongPassword) {
            state = Taking.Password(file, wrong = true)
        } finally {
            password.fill(' ')
        }
    }

    private suspend fun ask(file: String, password: CharArray?) {
        val backup = data.backups.readNotes(file, password)
        // Before the cards are there, every note on a word would seem to have none.
        data.deckReady.first { it }
        val would = data.deck.notes.preview(backup)
        state = if (would.isNothing) Taking.Told(Res.string.notes_take_nothing) else Taking.Ask(backup, would)
    }

    fun take(ask: Taking.Ask) = work {
        // Closing the page doesn't stop it halfway.
        state = Taking.Taken(withContext(NonCancellable) { data.deck.notes.take(ask.backup) })
    }

    fun undo(taken: Taking.Taken) = work {
        withContext(NonCancellable) { data.deck.notes.undo(taken.notes.change) }
        state = Taking.Told(Res.string.notes_untaken)
    }

    fun noPicker() {
        state = Taking.Told(Res.string.backup_unreadable)
    }

    fun dismiss() {
        state = null
    }

    /** One at a time, so a second press of a button does nothing. */
    private fun work(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                state = null
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: BackupException.Newer) {
                state = Taking.Told(Res.string.backup_newer)
            } catch (_: BackupException.Damaged) {
                state = Taking.Told(Res.string.backup_damaged)
            } catch (_: BackupException) {
                state = Taking.Told(Res.string.backup_unsupported)
            } catch (_: Exception) {
                state = Taking.Told(Res.string.backup_unreadable)
            } finally {
                busy = false
            }
        }
    }
}

private val TakenNotes.isNothing: Boolean get() = added == 0 && changed == 0 && doubled == 0

/** Taking notes from a backup on this page: [pick] starts it, [TakeNotesDialogs] asks, and [TakenNotice] says how it went. */
@Stable
class TakeNotes internal constructor(internal val vm: TakeNotesViewModel, private val files: Launcher<List<String>>) {
    fun pick() {
        if (!files.launch(listOf("*/*"))) vm.noPicker()
    }
}

@Composable
fun rememberTakeNotes(): TakeNotes {
    val vm = appViewModel { TakeNotesViewModel(it) }
    val files = rememberOpenDocument { file -> file?.let(vm::picked) }
    return remember(vm, files) { TakeNotes(vm, files) }
}

@Composable
fun TakeNotesDialogs(taking: TakeNotes) {
    val vm = taking.vm
    when (val now = vm.state) {
        is Taking.Password -> PasswordDialog(now.wrong, onDismiss = vm::dismiss, onConfirm = { vm.unlock(now.file, it) })
        is Taking.Ask -> ConfirmDialog(
            title = stringResource(Res.string.notes_take_title),
            text = summary(now.would),
            confirm = stringResource(Res.string.notes_take_confirm),
            cancel = stringResource(Res.string.action_cancel),
            onConfirm = { vm.take(now) },
            onCancel = vm::dismiss,
        )
        else -> Unit
    }
}

/** What taking the notes would do, a line for each thing that happens. */
@Composable
private fun summary(notes: TakenNotes): String = listOf(
    Res.plurals.notes_take_added to notes.added,
    Res.plurals.notes_take_changed to notes.changed,
    Res.plurals.notes_take_doubled to notes.doubled,
    Res.plurals.notes_take_deleted to notes.leftDeleted,
    Res.plurals.notes_take_wordless to notes.withoutWord,
).filter { it.second > 0 }.map { (text, count) -> pluralStringResource(text, count, count) }.joinToString("\n") + "\n\n" + stringResource(Res.string.notes_take_only)

/** The line that says how taking the notes went, with **Undo** until the page closes. */
@Composable
fun TakenNotice(taking: TakeNotes, modifier: Modifier = Modifier) {
    val vm = taking.vm
    val now = vm.state
    val text = when (now) {
        is Taking.Taken -> Res.string.notes_taken
        is Taking.Told -> now.text
        else -> return
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        border = panelOutline(),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.heightIn(min = 56.dp).padding(start = Spacing.l, end = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = Spacing.s).semantics { liveRegion = LiveRegionMode.Polite })
            if (now is Taking.Taken) {
                TextButton(onClick = { vm.undo(now) }) { Text(stringResource(Res.string.action_undo)) }
            } else {
                TextButton(onClick = vm::dismiss) { Text(stringResource(Res.string.action_close)) }
            }
        }
    }
}
