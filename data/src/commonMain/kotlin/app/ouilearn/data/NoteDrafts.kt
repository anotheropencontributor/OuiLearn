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

package app.ouilearn.data

import app.ouilearn.core.notes.FREE_NOTE_PREFIX
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.progress.ProgressMerge
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The free notes that are open in an editor. A note open in two places, beside a page and on its own
 * say, is one draft, so neither can save an older text over the other's.
 */
class NoteDrafts(private val notes: Notes, private val scope: CoroutineScope) {
    private class Held(val draft: NoteDraft, val times: Int)

    private val held = MutableStateFlow<Map<String, Held>>(emptyMap())

    /** The note with this [id], to read and write until [close]. */
    fun open(id: String): NoteDraft = hold(id) { NoteDraft(id, notes, scope, DraftNote()) }

    /**
     * A note that isn't there yet, under [title]. It is made with the first thing written in it, so one
     * opened and left leaves nothing behind.
     */
    fun new(title: String, kind: NoteKind = NoteKind.Written, id: String = newId()): NoteDraft =
        hold(id) { NoteDraft(id, notes, scope, DraftNote(title = title, isRead = true, kind = kind)) }

    private fun hold(id: String, make: () -> NoteDraft): NoteDraft {
        var made: NoteDraft? = null
        while (true) {
            val before = held.value
            val there = before[id]
            val draft = there?.draft ?: made ?: make().also { made = it }
            if (!held.compareAndSet(before, before + (id to Held(draft, (there?.times ?: 0) + 1)))) continue
            if (there == null) draft.start()
            return draft
        }
    }

    /** Lets go of a draft that [open] or [new] gave. What is written in it is still saved. */
    fun close(draft: NoteDraft) {
        held.update { all -> all[draft.id]?.takeIf { it.draft === draft }?.let { all + (draft.id to Held(draft, it.times - 1)) } ?: all }
        scope.launch {
            draft.flush()
            // It may have been opened again meanwhile, as when a page with a note beside it opens another.
            val before = held.getAndUpdate { all -> if (all[draft.id].let { it?.draft === draft && it.times == 0 }) all - draft.id else all }
            if (before[draft.id].let { it?.draft === draft && it.times == 0 }) draft.stop()
        }
    }

    /** A note the learner has begun that couldn't be saved yet, so that no list has it. */
    fun begun(): NoteDraft? = held.value.values.map { it.draft }.lastOrNull { draft ->
        draft.state.value.let { it.createdAt == null && !it.isSaved && !it.isDeleted && it.kind == NoteKind.Written && it.text.isNotBlank() }
    }

    /** Waits until everything written so far is saved, for an app that is quitting. */
    suspend fun flush() = held.value.values.forEach { it.draft.flush() }

    companion object {
        /** An ID for a note to come, for a page to keep until the note is there. */
        fun newId(): String = FREE_NOTE_PREFIX + Uuid.random()
    }
}

/** What an editor shows of a free note. */
data class DraftNote(
    val title: String = "",
    val text: String = "",
    /** False until the note has been read. */
    val isRead: Boolean = false,
    /** The note was deleted elsewhere, so there is nothing to write in any more. */
    val isDeleted: Boolean = false,
    /** What a note held before the learner emptied it, to put back. */
    val beforeEmptied: String? = null,
    /** When the note was made, or null until it is there. */
    val createdAt: Long? = null,
    val kind: NoteKind = NoteKind.Written,
    /** The time of the note's text that this one follows. */
    internal val base: Long? = null,
    /** How often it was changed here, and how many of those changes are saved. */
    internal val edits: Int = 0,
    internal val savedEdits: Int = 0,
    internal val shrinkingFrom: String? = null,
    internal val pages: Set<NotePage> = emptySet(),
) {
    val isSaved: Boolean get() = edits == savedEdits

    /** When the note was last changed, as far as it is saved; null until it is there. */
    val changedAt: Long? get() = base
}

/**
 * One free note in an editor. Every change is saved at once, one save after the other: while one runs,
 * or waits for room on a full disk, only the newest text waits behind it.
 */
class NoteDraft internal constructor(
    val id: String,
    private val notes: Notes,
    private val scope: CoroutineScope,
    private val start: DraftNote,
) {
    private val held = MutableStateFlow(start)
    val state: StateFlow<DraftNote> = held.asStateFlow()
    private val changed = Channel<Unit>(Channel.CONFLATED)

    /** Held while the note is read or written, so neither works from what the other is replacing. */
    private val storing = Mutex()
    private var watching: Job? = null

    internal fun start() {
        scope.launch { for (change in changed) store() }
        watching = scope.launch { notes.observeFree(id).collect { reread() } }
    }

    internal fun stop() {
        watching?.cancel()
        changed.close()
    }

    /** Takes a new [title] and [text], written beside [page] if one is given, and saves them. */
    fun write(title: String, text: String, page: NotePage? = null) {
        val before = held.getAndUpdate { it.written(title, text, page) }
        if (before != held.value) changed.trySend(Unit)
    }

    private fun DraftNote.written(newTitle: String, newText: String, page: NotePage?): DraftNote {
        if (!isRead || isDeleted || newTitle == title && newText == text) return this
        val from = when {
            newText == text -> shrinkingFrom
            newText.length < text.length -> shrinkingFrom ?: text
            else -> null
        }
        return copy(
            title = newTitle,
            text = newText,
            edits = edits + 1,
            shrinkingFrom = from,
            beforeEmptied = from.takeIf { newText.isBlank() && !it.isNullOrBlank() },
            // A page belongs to the note once something is written beside it.
            pages = if (page != null && newText.isNotBlank()) pages + page else pages,
        )
    }

    internal suspend fun flush() {
        held.first { it.isSaved || it.isDeleted }
    }

    private suspend fun store() {
        while (true) {
            val now = held.value
            if (now.isSaved || now.isDeleted) return
            // A new note with nothing in it, such as one whose first letter was taken back.
            if (now.base == null && now.text.isBlank() && now.title == start.title) {
                held.update { if (it.edits == now.edits) it.copy(savedEdits = now.edits) else it }
                continue
            }
            storing.withLock {
                val row = try {
                    notes.write(id, now.title, now.text, now.base, now.kind, now.pages)
                } catch (_: CancellationException) {
                    // A restore dropped what was waiting to be saved. The text is still here, so it goes in again.
                    currentCoroutineContext().ensureActive()
                    return@withLock
                }
                held.update {
                    when {
                        row == null -> it.copy(isDeleted = true)
                        it.edits == now.edits -> it.copy(text = row.text, base = row.updatedAt, createdAt = row.createdAt, savedEdits = now.edits)
                        // The note had another text as well, and more was typed meanwhile.
                        row.text != now.text -> it.copy(text = ProgressMerge.note(row.text, it.text), base = row.updatedAt, createdAt = row.createdAt, savedEdits = now.edits)
                        else -> it.copy(base = row.updatedAt, createdAt = row.createdAt, savedEdits = now.edits)
                    }
                }
            }
            delay(PAUSE_MILLIS)
        }
    }

    /** Takes in what changed the note from outside the editor: a backup's notes, a restore, a deletion. */
    private suspend fun reread() = storing.withLock {
        val row = notes.get(id)
        held.update {
            when {
                it.isRead && !it.isSaved && !it.isDeleted -> it
                row == null -> if (it.isRead && it.base == null) it else it.copy(isRead = true, isDeleted = true)
                row.updatedAt == it.base && !it.isDeleted -> it
                else -> it.copy(
                    title = row.title,
                    text = row.text,
                    isRead = true,
                    // Its deletion was undone.
                    isDeleted = false,
                    savedEdits = it.edits,
                    createdAt = row.createdAt,
                    kind = NoteKind.entries.firstOrNull { kind -> kind.name == row.kind } ?: NoteKind.Written,
                    base = row.updatedAt,
                    beforeEmptied = null,
                    shrinkingFrom = null,
                )
            }
        }
    }

    private companion object {
        /** Between two saves of one note, so that quick typing isn't a save for each letter. */
        const val PAUSE_MILLIS = 250L
    }
}
