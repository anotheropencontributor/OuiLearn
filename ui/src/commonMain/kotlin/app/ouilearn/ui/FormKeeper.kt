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

package app.ouilearn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.notes.noteStart
import app.ouilearn.data.FormDraft
import app.ouilearn.data.FormDrafts
import app.ouilearn.data.FormKind
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.NoteMessage
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.notes.noteDay
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_discard
import app.ouilearn.ui.res.draft_changed_line
import app.ouilearn.ui.res.draft_discarded
import app.ouilearn.ui.res.draft_kept
import app.ouilearn.ui.res.draft_line
import app.ouilearn.ui.res.draft_show
import app.ouilearn.ui.res.draft_title
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** What the page in front does before a tab takes its place, for the tabs that stand beside it in the folded sidebar. */
class Leaving {
    internal var action: (() -> Unit)? = null

    fun leave() = action?.invoke() ?: Unit
}

val LocalLeaving = staticCompositionLocalOf<Leaving?> { null }

/** What is on a page and not saved: its [name], its [fields], and in [base] those of the saved card or text it changes. */
data class Written(val name: String, val fields: Map<String, String>, val base: Map<String, String>? = null)

/**
 * The draft of a page that saves with a button. The page asks [begin] what to fill its fields with,
 * [keep]s them as they change, and says when they are [done]. [id] is that of the page's draft before
 * the system closed the app over it, and then nothing is said about it: the page is as it was left.
 */
class FormKeeper(private val forms: FormDrafts, kind: FormKind, of: String? = null, given: String? = null, id: String? = null) {
    private var page by mutableStateOf(forms.open(kind, of, given, id))

    /** The draft the page opened with, which it shows or offers. */
    internal val found: String? = page.found?.id
    private var base: Map<String, String>? = null
    private var olderGone: FormDraft? = null
    private var begun = false

    /** Puts a draft's fields on the page, or null while the page isn't on the screen, as when another tab took its place. */
    internal var fill by mutableStateOf<((Map<String, String>) -> Unit)?>(null)

    /** The system closed the app over the page, which is now made again. */
    val again = page.found?.let { it.id == id } == true

    val id: String get() = page.id

    /** The draft the page was filled with, until it is saved or thrown away. */
    var shown by mutableStateOf<FormDraft?>(null)
        private set

    /** A draft of a card or text that was saved with other changes since. The page shows what was saved. */
    var older by mutableStateOf<FormDraft?>(null)
        private set

    /**
     * What to fill the fields with, or null to leave them, as each time after the first. [base] has the
     * fields of the card or text the page changes, as it is saved now.
     */
    fun begin(base: Map<String, String>? = null): Map<String, String>? {
        if (begun) return null
        begun = true
        this.base = base
        val found = page.found ?: return null
        if (base != null && found.base != base) {
            page = page.setAside()
            older = found
            return null
        }
        if (!again) shown = found
        return found.fields
    }

    /** Keeps what is [written], which is null when there is nothing to lose. */
    fun keep(written: Written?) {
        if (written != null) return page.write(noteStart(written.name, LONGEST_NAME), written.fields, written.base)
        page.drop()
        shown = null
    }

    /** Takes what the [older] draft has for the page. What was written there since stays as a draft of its own. */
    fun useOlder(): Map<String, String>? {
        val draft = older ?: return null
        if (page.draft != null) page = page.setAside()
        page.write(draft.name, draft.fields, base)
        forms.remove(draft)
        older = null
        shown = draft
        return draft.fields
    }

    fun discardOlder(): FormDraft? = older?.also {
        forms.remove(it)
        older = null
        olderGone = it
    }

    /** Throws the draft away. The page then empties its fields, or puts back what is saved. */
    fun discard(): FormDraft? = page.draft.also {
        page.drop()
        shown = null
    }

    /**
     * Brings back a [draft] that was thrown away, on the page if that is still on the screen and nothing was written
     * on it since. Otherwise the draft waits for the next page, and not on Today: the learner was just here.
     */
    fun putBack(draft: FormDraft) {
        val fill = fill
        if (fill == null || !page.isOpen || page.draft != null || draft.id != page.id) {
            val waiting = draft.copy(left = true)
            forms.putBack(waiting)
            if (page.isOpen && draft === olderGone) older = waiting
            return
        }
        shown = draft
        fill(draft.fields)
    }

    /** The draft as it is now, or null while there is nothing to keep. */
    val draft: FormDraft? get() = page.draft

    fun leave(): FormDraft? = page.leave()

    /** Runs [save], which saves what is on the page. The draft goes with it, also when the page closed meanwhile. */
    suspend fun <T> saving(save: suspend () -> T): T = page.saving(save)

    fun done() = page.done()

    fun close() = page.close()

    private companion object {
        /** Today shows the name in large letters. */
        const val LONGEST_NAME = 60
    }
}

/** Holds a page's [keeper] while the window is turned or resized, for a page whose fields are not in a view model of its own. */
class HeldKeeper(val keeper: FormKeeper) : ViewModel() {
    override fun onCleared() = keeper.close()
}

/** Says that [draft] stays, with **Discard** to throw it away. */
fun OpenNotes.sayKept(forms: FormDrafts, draft: FormDraft) = say(
    NoteMessage(Res.string.draft_kept, Res.string.action_discard, about = draft.id) {
        forms.remove(draft)
        sayDiscarded { forms.putBack(draft) }
    },
)

fun OpenNotes.sayDiscarded(undo: suspend () -> Unit) = say(Res.string.draft_discarded, undo)

/**
 * Keeps what is [written] on a page in [keeper] once the page is [ready], and puts a draft's fields on
 * the page with [fill]. Returns what to do as the learner leaves by the page's own button. A tab that
 * takes the page's place does it too: the draft stays, and a message says so.
 */
@Composable
fun rememberKeeping(keeper: FormKeeper, fill: (Map<String, String>) -> Unit, ready: Boolean = true, written: () -> Written?): () -> Unit {
    val forms = appContainer().forms
    val scope = appContainer().scope
    val open = LocalOpenNotes.current
    val read by rememberUpdatedState(written)
    val put by rememberUpdatedState(fill)
    val leave by rememberUpdatedState {
        if (ready) keeper.keep(read())
        keeper.leave()?.let { open?.sayKept(forms, it) } ?: Unit
    }
    DisposableEffect(keeper) {
        val fills = { fields: Map<String, String> -> put(fields) }
        keeper.fill = fills
        onDispose { if (keeper.fill === fills) keeper.fill = null }
    }
    LaunchedEffect(keeper, ready) { if (ready) snapshotFlow { read() }.collect(keeper::keep) }
    // What was said about this draft would now throw away what is on the page.
    LaunchedEffect(keeper) { open?.message?.value?.let { if (it.about != null && it.about == keeper.found) open.said(it) } }
    // The system may close an app in the background without a word.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { scope.launch { forms.saveNow() } }
    val leaving = LocalLeaving.current
    val inFront = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value.isAtLeast(Lifecycle.State.RESUMED)
    DisposableEffect(leaving, inFront) {
        if (leaving == null || !inFront) return@DisposableEffect onDispose {}
        val action = { leave() }
        leaving.action = action
        onDispose { if (leaving.action === action) leaving.action = null }
    }
    return { leave() }
}

/**
 * Says at the top of a page that it goes on with a draft, with **Discard** to throw it away, or that
 * there is an older one. [reset] puts on the page what it has without a draft.
 */
@Composable
fun DraftBar(keeper: FormKeeper, modifier: Modifier = Modifier, reset: () -> Unit) {
    val open = LocalOpenNotes.current
    val older = keeper.older
    val draft = older ?: keeper.shown ?: return
    val day = noteDay(draft.changedAt)
    Panel(modifier.fillMaxWidth()) {
        EndOrUnder(
            end = {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    if (older != null) {
                        TextButton({ keeper.useOlder()?.let { keeper.fill?.invoke(it) } }, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.draft_show)) }
                    }
                    TextButton(
                        onClick = {
                            val gone = if (older != null) keeper.discardOlder() else keeper.discard().also { reset() }
                            if (gone != null) open?.sayDiscarded { keeper.putBack(gone) }
                        },
                        shapes = pressShapes(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(stringResource(Res.string.action_discard)) }
                }
            },
            modifier = Modifier.padding(start = Spacing.l, end = Spacing.s, top = Spacing.s, bottom = Spacing.s),
        ) {
            // Said by a screen reader too, which may start in a field further down.
            Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Text(stringResource(Res.string.draft_title), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(if (older != null) Res.string.draft_changed_line else Res.string.draft_line, day),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
