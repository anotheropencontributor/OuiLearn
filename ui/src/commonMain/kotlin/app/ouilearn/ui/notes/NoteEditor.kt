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

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.notes.NoteLimits
import app.ouilearn.core.notes.NoteWord
import app.ouilearn.data.DataServices
import app.ouilearn.data.DraftNote
import app.ouilearn.data.NoteDraft
import app.ouilearn.data.NotePage
import app.ouilearn.ui.components.WordStatus
import app.ouilearn.ui.components.WordTools
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The word the line at the foot of a note is about, and where it stands in [text]. */
data class FoundWord(
    val found: NoteWord,
    val text: String,
    val term: String,
    val meaning: String,
    val status: WordStatus,
) {
    /** The word can still go to the learner's cards. A small grammar word never does. */
    val canAdd: Boolean get() = status == WordStatus.New || status == WordStatus.NotInDeck
    val inCards: Boolean get() = status == WordStatus.Queued || status == WordStatus.Learning || status == WordStatus.Mastered
}

/** What was too long to go into a note: its text or its title. */
enum class TooLong(val limit: Int) { Text(NoteLimits.TEXT), Title(NoteLimits.TITLE) }

/**
 * A note as it is written: its [draft], which saves each change, with the cursor and the word at it.
 * It works in [scope], on the main thread.
 */
@Stable
class NoteEditor(val draft: NoteDraft, private val data: DataServices, scope: CoroutineScope) {
    val id: String get() = draft.id

    var note by mutableStateOf(draft.state.value)
        private set
    var title by mutableStateOf(TextFieldValue(note.title))
        private set
    var text by mutableStateOf(TextFieldValue(note.text))
        private set

    /** The page the note is open beside: it belongs to the note once something is written there. */
    var page by mutableStateOf<NotePage?>(null)

    /** What the learner last tried to put in and didn't fit. */
    var tooLong by mutableStateOf<TooLong?>(null)
        private set
    var word by mutableStateOf<FoundWord?>(null)
        private set

    /** The learner has put the cursor in the text: a note only opened to read has no word marked. */
    var isWritten by mutableStateOf(false)

    /** The cursor goes into the text once it shows, as the learner asked for the note to write in it. */
    var wantsFocus by mutableStateOf(false)

    /** What a note made on this one's day is called until the learner names it. */
    var nameOfItsDay: String? = null

    /** The note wasn't there when it was opened. */
    private val isNew = draft.state.value.let { it.isRead && it.createdAt == null }

    /** It has been made since it was opened here. */
    val wasMadeHere: Boolean get() = isNew && note.createdAt != null && !note.isDeleted

    private val work = listOf(scope.launch { follow() }, scope.launch { findWords() })

    /** Ends what the editor does by itself. A note beside the pages is closed long before its scope is. */
    fun stop() = work.forEach { it.cancel() }

    private suspend fun follow(): Nothing = draft.state.collect { now ->
        note = now
        if (now.title != title.text) title = TextFieldValue(now.title, title.selection.within(now.title))
        if (now.text != text.text) text = TextFieldValue(now.text, text.selection.within(now.text))
    }

    fun type(value: TextFieldValue) {
        val new = value.withoutReturns()
        if (new.text.length > NoteLimits.TEXT && new.text.length > text.text.length) {
            tooLong = TooLong.Text
            return
        }
        if (!note.canChange) return
        if (new.text != text.text) tooLong = null
        text = new
        draft.write(title.text, new.text, page)
    }

    fun typeTitle(value: TextFieldValue) {
        val new = value.copy(text = value.text.replace('\n', ' ').replace('\r', ' '))
        if (new.text.length > NoteLimits.TITLE && new.text.length > title.text.length) {
            tooLong = TooLong.Title
            return
        }
        if (!note.canChange) return
        if (new.text != title.text) tooLong = null
        title = new
        draft.write(new.text, text.text, page)
    }

    /** Brings back what the note held before it was emptied. */
    fun putBack() {
        val before = note.beforeEmptied ?: return
        type(TextFieldValue(before, TextRange(before.length)))
    }

    /** Puts [found]'s word first among the new cards, and keeps in the note that it came from here. */
    fun add(found: FoundWord) {
        data.scope.launch {
            data.study.prioritise(found.found.word.id)
            // A note just begun is there once its first letters are saved.
            val saved = draft.state.first { it.createdAt != null || it.isDeleted }
            if (!saved.isDeleted) data.deck.notes.addWord(id, found.found.word.id)
        }
    }

    private suspend fun findWords() {
        data.deckReady.first { it }
        snapshotFlow { (if (isWritten) text.text else "") to text.selection }.distinctUntilChanged().collectLatest { (written, cursor) ->
            if (written.isBlank()) {
                word = null
                return@collectLatest
            }
            delay(PAUSE_MILLIS)
            val words = data.deck.finder.noteWords()
            val found = withContext(Dispatchers.Default) {
                if (cursor.collapsed) words.at(written, cursor.start) else words.selected(written, cursor.min, cursor.max)
            }
            if (found == null) {
                word = null
                return@collectLatest
            }
            if (found.word.grammar) {
                word = FoundWord(found, written, found.word.term, found.word.gloss, WordStatus.Grammar)
                return@collectLatest
            }
            val entry = data.deck.get(found.word.id)
            combine(data.study.observeCards(found.word.id), data.settings.settings.map { it.region }.distinctUntilChanged(), ::Pair).collect { (cards, region) ->
                word = FoundWord(
                    found, written,
                    entry?.let { Articles.withArticle(it, region) ?: it.shownTerm(region) } ?: found.word.term,
                    entry?.tapMeanings?.joinToString("; ") ?: found.word.gloss,
                    WordTools.statusOf(cards),
                )
            }
        }
    }

    private companion object {
        /** So that quick typing doesn't look up every letter. */
        const val PAUSE_MILLIS = 80L
    }
}

private val DraftNote.canChange: Boolean get() = isRead && !isDeleted

private fun TextRange.within(text: String) = TextRange(start.coerceAtMost(text.length), end.coerceAtMost(text.length))

/** The same text with a line feed alone at each line's end: a text copied on Windows has a carriage return too. */
private fun TextFieldValue.withoutReturns(): TextFieldValue {
    if ('\r' !in text) return this
    fun clean(part: String) = part.replace("\r\n", "\n").replace('\r', '\n')
    return TextFieldValue(clean(text), TextRange(clean(text.take(selection.start)).length, clean(text.take(selection.end)).length))
}
