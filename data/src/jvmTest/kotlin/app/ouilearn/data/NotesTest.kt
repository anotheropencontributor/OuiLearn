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

import app.ouilearn.core.backup.BackupNote
import app.ouilearn.core.backup.BackupNoteLink
import app.ouilearn.core.backup.BackupNoteWord
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.notes.NoteText
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.progress.IdTable
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Writing, deleting, and taking notes. Restores are in BackupManagerTest, and the rules for joining in NoteMergeTest. */
class NotesTest {
    private val db = memoryDatabase()
    private val settings = SettingsRepository(testSettingsStore())
    private val deck = DeckRepository(db, settings, ContentRepository(SourceAssets()))
    private var ids = IdChanges()
    private val notes = Notes(db, Saver.Once) { ids }

    @After
    fun tearDown() = db.close()

    private suspend fun install(vararg ids: String) = DeckInstaller(db).install(
        Deck("core", 1, "Core", "CC BY-SA 4.0", ids.map { Entry(id = it, type = EntryType.Word, level = Level.A1, term = it, en = listOf(it)) }),
    )

    private suspend fun OuiDatabase.free() = readNotes().free.single()
    private suspend fun onWord(id: String) = db.readNotes().onWords.getValue(id)

    @Test
    fun aFreeNoteKeepsItsTextLinksAndWords() = runBlocking {
        val id = notes.add("Cours", "le subjonctif", links = listOf(NoteLinkKind.Lesson to "b1-subjonctif"))
        notes.link(id, NoteLinkKind.Tense, "SubjonctifPresent")
        notes.link(id, NoteLinkKind.Reading, "gone")
        notes.unlink(id, NoteLinkKind.Reading, "gone")
        repeat(2) { notes.addWord(id, "bus") }
        notes.addWord(id, "chat")
        notes.removeWord(id, "chat")
        val note = db.free()
        assertTrue(note.id.startsWith("note-"))
        assertEquals("Written", note.kind)
        assertEquals(listOf(BackupNoteLink("Lesson", "b1-subjonctif"), BackupNoteLink("Tense", "SubjonctifPresent")), note.links)
        assertEquals(listOf("bus"), note.words.map { it.entryId })

        notes.edit(id, "Cours 2", "le subjonctif ")
        val edited = notes.observeFree(id).first()!!
        assertEquals("Cours 2" to "le subjonctif ", edited.title to edited.text)
        assertTrue(edited.updatedAt > note.updatedAt)
        assertEquals(note.createdAt, edited.createdAt)
        assertEquals(2, db.free().links.size)
        assertEquals("Kept", notes.add("Bonjour", "", NoteKind.Kept).let { notes.observeFree().first().first { n -> n.id == it }.kind })
    }

    /** The time of a text tells it from the others, so it only moves with the text, and always forwards. */
    @Test
    fun everyNewTextHasALaterTime() = runBlocking {
        install("bus")
        val ahead = nowMillis() + 1_000_000
        db.notes().upsert(listOf(NoteEntity("bus", "un", ahead)))
        notes.saveOnWord("bus", " un ")
        assertEquals(ahead, onWord("bus").updatedAt)
        notes.saveOnWord("bus", "deux")
        val second = onWord("bus").updatedAt!!
        assertTrue(second > ahead)
        notes.saveOnWord("bus", "")
        notes.saveOnWord("bus", "trois")
        assertTrue(onWord("bus").updatedAt!! > second)
        assertTrue("the text it replaces", second in onWord("bus").versions)
        assertEquals(emptyMap<String, Long>(), db.deletedNotes())

        val id = notes.add("", "a")
        db.freeNotes().upsert(listOf(db.freeNotes().get(id)!!.copy(updatedAt = ahead)))
        notes.edit(id, "", "a")
        assertEquals(ahead, db.free().updatedAt)
        notes.edit(id, "", "b")
        assertTrue(db.free().updatedAt > ahead)
    }

    /** Android's cloud backup copies the database without a word to it, so a text that stood is one to remember. */
    @Test
    fun aTextThatStoodForAWhileIsRemembered() = runBlocking {
        install("bus")
        db.notes().upsert(listOf(NoteEntity("bus", "un", 5)))
        notes.saveOnWord("bus", "deux")
        notes.saveOnWord("bus", "trois")
        assertEquals(setOf(5L), onWord("bus").versions)
    }

    @Test
    fun deletingAndUndoingLeavesEverythingAsItWas() = runBlocking {
        install("bus", "chat")
        val id = notes.add("Cours", "un", links = listOf(NoteLinkKind.Lesson to "a1-cafe"))
        notes.addWord(id, "bus")
        notes.saveOnWord("bus", "deux")
        db.recordVersions(db.readNotes())
        val before = db.readNotes()

        val change = notes.delete(setOf(id, "bus", "chat"))
        assertEquals(LearnerNotes(), db.readNotes())
        assertEquals("chat had no note", setOf(id, "bus"), db.deletedNotes().keys)
        assertEquals(emptyList<Any>(), db.freeNotes().links() + db.freeNotes().words())
        notes.edit(id, "Cours", "saved as its page closed")
        notes.link(id, NoteLinkKind.Lesson, "a1-gare")
        assertEquals(LearnerNotes(), db.readNotes())
        assertEquals(0, db.freeNotes().links().size)

        repeat(2) { notes.undo(change) }
        assertEquals(before, db.readNotes())
        assertEquals(emptyMap<String, Long>(), db.deletedNotes())
    }

    @Test
    fun undoLeavesWhatWasWrittenSince() = runBlocking {
        install("bus")
        notes.saveOnWord("bus", "un")
        val change = notes.delete(setOf("bus"))
        notes.saveOnWord("bus", "deux")
        notes.undo(change)
        assertEquals("deux", onWord("bus").text)
    }

    @Test
    fun aDeletedOwnCardComesBackWithItsNote() = runBlocking {
        val id = deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.B1, term = "zorglub", en = listOf("gizmo")))
        db.cards().upsertAll(db.cards().forEntry(id).map { it.copy(reps = 3, flag = Flag.Shaky) })
        deck.saveNote(id, "from a comic")
        val cards = db.cards().forEntry(id)
        val deleted = deck.own.delete(id)
        assertTrue(deck.own.all().isEmpty() && db.notes().all().isEmpty() && db.cards().forEntry(id).isEmpty())

        repeat(2) { deck.own.undelete(deleted) }
        assertEquals("zorglub", deck.own.all().single().term)
        assertEquals(cards, db.cards().forEntry(id))
        assertEquals(mapOf(id to "from a comic"), deck.notesFor(listOf(id)))

        // One made again since stays as it is.
        val again = deck.own.delete(id)
        deck.own.save(Entry(id = id, type = EntryType.Word, level = Level.B1, term = "zorglub", en = listOf("gadget")))
        deck.own.undelete(again)
        assertEquals(listOf("gadget"), deck.own.all().single().en)
    }

    private fun backup(onWords: Map<String, NoteText> = emptyMap(), vararg free: BackupNote, madeAt: Long = nowMillis()) =
        NotesInBackup(LearnerNotes(onWords, free.toList()), madeAt)

    @Test
    fun takingTheNotesOfABackup() = runBlocking {
        install("bus", "chat", "new", "gone")
        val written = nowMillis() - 10_000
        db.writeNotes(LearnerNotes(
            mapOf("bus" to NoteText("un", written), "chat" to NoteText("ici", written), "gone" to NoteText("effacé", written)),
            listOf(BackupNote("note-here", text = "ici", updatedAt = written), BackupNote("note-both", text = "ici", updatedAt = written), BackupNote("note-gone", text = "effacé", updatedAt = written)),
        ))
        notes.delete(setOf("gone", "note-gone"))
        ids = IdChanges(entries = IdTable(renamed = mapOf("old" to "new")))
        val before = db.readNotes()
        val deletedBefore = db.deletedNotes()
        val file = backup(
            mapOf(
                "bus" to NoteText("un et deux", written + 5, setOf(written)), "old" to NoteText("nouveau", written),
                "gone" to NoteText("effacé", written), "user-1" to NoteText("sur une carte", written),
            ),
            BackupNote("note-both", text = "là-bas", updatedAt = written + 5), BackupNote("note-new", text = "trois", updatedAt = written),
            BackupNote("note-gone", text = "effacé", updatedAt = written),
        )

        fun TakenNotes.counts() = listOf(added, changed, doubled, leftDeleted, withoutWord)
        val counts = listOf(2, 1, 1, 2, 1)
        assertEquals(counts, notes.preview(file).counts())
        assertEquals("looking changes nothing", before, db.readNotes())
        val taken = notes.take(file)
        assertEquals(counts, taken.counts())
        val after = db.readNotes()
        assertEquals(mapOf("bus" to "un et deux", "chat" to "ici", "new" to "nouveau"), after.onWords.mapValues { it.value.text })
        assertEquals(mapOf("note-both" to "ici", "note-both.2" to "là-bas", "note-here" to "ici", "note-new" to "trois"), after.free.associate { it.id to it.text })

        assertEquals(listOf(0, 0, 0, 2, 1), notes.take(file).counts())
        assertEquals(after, db.readNotes())

        notes.edit("note-new", "", "quatre")
        notes.undo(taken.change)
        assertEquals("changed since", mapOf("note-both" to "ici", "note-here" to "ici", "note-new" to "quatre"), db.readNotes().free.associate { it.id to it.text })
        assertEquals(before.onWords, db.readNotes().onWords)
        assertEquals(deletedBefore, db.deletedNotes())
    }

    /** Links and words this version can't name stay with the note, for the version that can. */
    @Test
    fun kindsFromALaterVersionAreKept() = runBlocking {
        val note = BackupNote("note-1", "t", "x", "Drawing", 1, 2, listOf(1), listOf(BackupNoteLink("Podcast", "p-1")), listOf(BackupNoteWord("bus", 3)))
        notes.take(backup(free = arrayOf(note)))
        assertEquals(note.copy(versions = listOf(1, 2)), db.free())
    }

    @Test
    fun aBlankFreeNoteIsNothingToBackUp() = runBlocking {
        val id = notes.add(" ", "")
        assertEquals(false, db.freeNotes().any())
        notes.edit(id, "", "a")
        assertEquals(true, db.freeNotes().any())
        assertNull(db.freeNotes().get("note-other"))
    }
}
