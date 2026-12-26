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

import androidx.datastore.core.IOException
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.notes.NoteLinkKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Notes saved as they are typed, whatever happens around them. */
class NoteDraftsTest {
    private val folder = tempDir()
    private val file = java.io.File(folder, "notes.db")
    private var db = fileDatabase(file)
    private val scope = CoroutineScope(SupervisorJob() + Watched)
    private var full = false

    /** Fails before each change while the disk is [full], as the transaction would. */
    private val writer = ProgressWriter(scope)
    private val saver = object : Saver {
        override suspend fun <R> save(block: suspend (again: Boolean) -> R): R = writer.save { again ->
            if (full) throw IOException("full")
            block(again)
        }
    }
    private val notes = Notes(db, saver) { app.ouilearn.core.progress.IdChanges() }
    private val drafts = NoteDrafts(notes, scope)

    @After
    fun tearDown() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    private suspend fun NoteDraft.saved() = withTimeout(30_000) { state.first { it.isRead && it.isSaved } }
    private suspend fun saved(id: String) = db.freeNotes().get(id)
    private suspend fun row() = db.freeNotes().all().single()

    @Test
    fun aNoteIsMadeWithTheFirstThingWritten() = runBlocking {
        val draft = drafts.new("Tuesday 22 December")
        draft.write("Tuesday 22 December", "", NotePage(NoteLinkKind.Lesson, "a1-cafe"))
        draft.saved()
        assertNull(saved(draft.id))
        val lesson = NotePage(NoteLinkKind.Lesson, "a1-cafe")
        "un accord".indices.forEach { draft.write("Tuesday 22 December", "un accord".take(it + 1), lesson) }
        draft.saved()
        assertEquals("un accord", saved(draft.id)?.text)
        assertEquals("Written", saved(draft.id)?.kind)
        assertEquals(listOf(lesson), notes.observePages(draft.id).first())
        assertEquals(listOf(draft.id), notes.observeOn(lesson).first().map { it.id })
        // Written beside another page too, which then belongs to it as well.
        val text = NotePage(NoteLinkKind.Reading, "cigale-fourmi-simple")
        draft.write("Tuesday 22 December", "un accord,", text)
        draft.saved()
        assertEquals(listOf(lesson, text), notes.observePages(draft.id).first())
    }

    @Test
    fun whatIsTypedWhileASaveFailsIsKept() = runBlocking {
        val draft = drafts.new("Cours")
        draft.write("Cours", "un")
        draft.saved()
        full = true
        "un accord du participe".let { all -> (3..all.length).forEach { draft.write("Cours", all.take(it)); delay(5) } }
        withTimeout(30_000) { writer.unsaved.first { it } }
        assertEquals("un accord du participe", draft.state.value.text)
        assertFalse(draft.state.value.isSaved)
        // Its page closes while the disk is still full.
        drafts.close(draft)
        Watched.quiet()
        full = false
        assertTrue(writer.retry())
        draft.saved()
        assertEquals("un accord du participe", row().text)
    }

    @Test
    fun theLastLetterIsSavedAsTheAppCloses() = runBlocking {
        val draft = drafts.new("Cours")
        repeat(200) { draft.write("Cours", "a".repeat(it + 1)) }
        drafts.close(draft)
        drafts.flush()
        // The note is still followed for a moment after its page closed, so the database may be being read.
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
        db = fileDatabase(file)
        assertEquals(200, row().text.length)
    }

    @Test
    fun aNoteOpenTwiceIsOneDraft() = runBlocking {
        val id = notes.add("Cours", "un")
        val beside = drafts.open(id)
        beside.saved()
        // Its page closes and another opens it while the last change still waits to be saved.
        full = true
        beside.write("Cours", "un deux")
        withTimeout(30_000) { writer.unsaved.first { it } }
        drafts.close(beside)
        val page = drafts.open(id)
        assertSame(beside, page)
        full = false
        assertTrue(writer.retry())
        page.write("Cours", "un deux trois")
        page.saved()
        Watched.quiet()
        assertEquals("un deux trois", row().text)
        page.write("Leçon 4", "un deux trois")
        page.saved()
        assertEquals("Leçon 4", row().title)
        drafts.close(page)
        Watched.quiet()
        val later = drafts.open(id)
        assertEquals("un deux trois", later.saved().text)
    }

    @Test
    fun aTextThatArrivesFromElsewhereIsNeverLost() = runBlocking {
        val id = notes.add("Cours", "un")
        val draft = drafts.open(id)
        draft.saved()
        // A restore puts another text there while the note is open and nothing is being typed.
        notes.edit(id, "Cours", "un, une")
        withTimeout(30_000) { draft.state.first { it.text == "un, une" } }
        // And one arrives just as the learner types.
        draft.write("Cours", "un, une, des")
        draft.saved()
        assertEquals("un, une, des", row().text)
        val old = draft.state.value
        notes.write(id, "Cours", "le, la", old.base, NoteKind.Written, emptyList())
        notes.write(id, "Cours", "un, une, des, du", old.base, NoteKind.Written, emptyList())
        assertEquals("le, la\n\nun, une, des, du", row().text)
    }

    @Test
    fun anEmptiedNoteCanBePutBack() = runBlocking {
        val id = notes.add("Cours", "un accord")
        val draft = drafts.open(id)
        draft.saved()
        (8 downTo 0).forEach { draft.write("Cours", "un accord".take(it)) }
        assertEquals("un accord", draft.state.value.beforeEmptied)
        // A new name doesn't take that away.
        draft.write("Cours du soir", "")
        assertEquals("un accord", draft.state.value.beforeEmptied)
        draft.write("Cours", draft.state.value.beforeEmptied!!)
        assertNull(draft.saved().beforeEmptied)
        assertEquals("un accord", row().text)
    }

    @Test
    fun aDeletedNoteStaysDeletedUntilThatIsUndone() = runBlocking {
        val id = notes.add("Cours", "un")
        val draft = drafts.open(id)
        draft.saved()
        val change = notes.delete(setOf(id))
        withTimeout(30_000) { draft.state.first { it.isDeleted } }
        draft.write("Cours", "un deux")
        draft.saved()
        assertNull(saved(id))
        notes.undo(change)
        withTimeout(30_000) { draft.state.first { !it.isDeleted } }
        draft.write("Cours", "un deux")
        draft.saved()
        assertEquals("un deux", row().text)
    }

    @Test
    fun aKeptSentenceIsOneNoteOnEveryDevice() = runBlocking {
        val page = NotePage(NoteLinkKind.Lesson, "a1-cafe")
        repeat(2) { notes.keep("Un café, s’il vous plaît.", "A coffee, please.", page) }
        val kept = row()
        assertEquals(listOf("Kept", "Un café, s’il vous plaît.", "A coffee, please."), listOf(kept.kind, kept.title, kept.text))
        assertTrue(notes.isKept("Un café, s’il vous plaît.", page).first())
        assertFalse(notes.isKept("Un café, s’il vous plaît.", NotePage(NoteLinkKind.Lesson, "a1-gare")).first())
        // Let go and kept again: later than its deletion, which is forgotten.
        val change = notes.letGo("Un café, s’il vous plaît.", page)
        val deletedAt = db.freeNotes().deletedAt(kept.id)!!
        notes.keep("Un café, s’il vous plaît.", "A coffee, please.", page)
        assertEquals(kept.id, row().id)
        assertTrue(row().updatedAt > deletedAt)
        assertNull(db.freeNotes().deletedAt(kept.id))
        notes.undo(change)
        assertEquals(1, db.freeNotes().all().size)
        // The page got another ID in an update, and the note is still the one that keeps the sentence.
        db.freeNotes().copyLinks("Lesson", "a1-cafe", "a1-bistro")
        db.freeNotes().deleteLinksTo("Lesson", "a1-cafe")
        assertTrue(notes.isKept("Un café, s’il vous plaît.", NotePage(NoteLinkKind.Lesson, "a1-bistro")).first())
        notes.letGo("Un café, s’il vous plaît.", NotePage(NoteLinkKind.Lesson, "a1-bistro"))
        assertEquals(0, db.freeNotes().all().size)
    }

    @Test
    fun aWordLeadsToTheNotesItWasAddedFrom() = runBlocking {
        val first = notes.add("Lundi", "l’accord")
        val second = notes.add("Mardi", "un accord")
        notes.addWord(first, "accord")
        aLaterTime()
        notes.addWord(second, "accord")
        notes.addWord(second, "règle")
        assertEquals(listOf(first, second), notes.observeWithWord("accord").first().map { it.id })
        assertEquals(listOf("accord", "règle"), notes.observeWords(second).first())
    }
}
