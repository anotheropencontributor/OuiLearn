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

import app.ouilearn.core.deck.Level
import app.ouilearn.core.notes.LearnerNotes
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.reading.OwnParagraph
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.reading.OwnTextForm
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnTextsTest {
    private val db = memoryDatabase()
    private val settings = SettingsRepository(testSettingsStore())
    private val notes = Notes(db, Saver.Once) { IdChanges() }
    private val texts = OwnTexts(notes, settings)

    @After
    fun tearDown() = db.close()

    private val poem = OwnText("Un poème", listOf(OwnParagraph("Un vers\nUn autre", "A line\nAnother"), OwnParagraph("level | B3")), level = Level.B2, from = "Moi")

    @Test
    fun aTextIsKeptAsItWasAndIsNoNote() = runBlocking {
        val note = notes.add("Cours", "le subjonctif")
        val id = texts.add(poem)
        assertTrue(isOwnText(id))
        assertEquals(poem, texts.get(id)?.own)
        assertEquals(listOf(note), notes.observeFree().first().map { it.id })
        assertEquals(listOf(id), texts.all().map { it.id })
        assertNull(texts.get(note))
        assertNull(texts.get("note-gone"))
        // My notes in 2.0.0-beta.1 shows it like this.
        val row = db.readNotes(setOf(id)).free.single()
        assertEquals("Un poème" to "level | B2\nfrom | Moi\nfr | Un vers\n| Un autre\nen | A line\n| Another\nfr | level | B3", row.title to row.text)
        assertEquals("Text", row.kind)
    }

    @Test
    fun aChangedTextKeepsItsIdAndPlace() = runBlocking {
        val first = texts.add(poem)
        Thread.sleep(5)
        val second = texts.add(poem.copy(title = "Un autre"))
        val before = texts.all()
        assertEquals(listOf(second, first), before.map { it.id })
        assertEquals(first, texts.change(first, poem.copy(title = "Changé"), poem))
        val after = texts.all()
        assertEquals(listOf(second to "Un autre", first to "Changé"), after.map { it.id to it.title })
        assertSame("one that didn't change isn't read again", before[0], after[0])
    }

    /** Someone was changing a text while a backup brought another version of it, or while it was deleted. */
    @Test
    fun aTextChangedMeanwhileIsKeptBesideTheNewOne() = runBlocking {
        val id = texts.add(poem)
        val restored = poem.copy(title = "D’une copie")
        texts.change(id, restored, poem)
        val mine = poem.copy(title = "Le mien")
        val beside = texts.change(id, mine, poem)
        assertEquals(mapOf(id to restored, beside to mine), texts.all().associate { it.id to it.own })
        assertEquals("the same change twice adds nothing", id, texts.change(id, restored, poem))
        texts.delete(id)
        val again = texts.change(id, poem, restored)
        assertEquals(mapOf(again to poem, beside to mine), texts.all().associate { it.id to it.own })
    }

    /** A routine kept for later whose only step was the text is gone with it, and Undo brings that back too. */
    @Test
    fun undoBringsBackARoutineThatHadOnlyTheText() = runBlocking {
        val id = texts.add(poem)
        val only = Routine(name = "Un texte", items = listOf(RoutineItem(RoutineKind.NamedText, of = id)))
        val other = Routine(name = "Autre", items = listOf(RoutineItem(RoutineKind.Situations)))
        settings.update { it.copy(savedRoutines = listOf(only, other)) }
        val undo = texts.delete(id)
        assertEquals(listOf(other), settings.current().savedRoutines)
        undo()
        assertEquals(listOf(only, other), settings.current().savedRoutines)

        val again = texts.delete(id)
        val third = other.copy(name = "Encore")
        settings.update { it.copy(savedRoutines = listOf(third) + it.savedRoutines) }
        again()
        assertEquals(listOf(third, other, only), settings.current().savedRoutines)
    }

    /** A step that names a text goes with it, from the routine in use and from those kept, and Undo brings all of it back. */
    @Test
    fun aDeletedTextTakesItsStepsAlongAndBack() = runBlocking {
        val id = texts.add(poem)
        val named = RoutineItem(RoutineKind.NamedText, of = id, days = setOf(3), from = 20_811)
        val mine = Routine(name = "Moi", items = listOf(RoutineItem(RoutineKind.Reviews), named, RoutineItem(RoutineKind.LeOuLa)))
        val saved = Routine(name = "Avant", items = listOf(named, RoutineItem(RoutineKind.Mistakes)))
        val other = Routine(name = "Autre", items = listOf(RoutineItem(RoutineKind.Situations)))
        settings.update { it.copy(routine = mine, savedRoutines = listOf(other, saved)) }
        val before = settings.current()

        val undo = texts.delete(id)
        val step = RoutineStep(RoutineKind.NamedText, id)
        val without = settings.current()
        assertEquals(emptyList<String>(), texts.all().map { it.id })
        assertTrue((without.savedRoutines + without.routine).none { routine -> routine.items.any { it.step == step } })
        assertEquals(listOf(1, 1), without.savedRoutines.map { it.items.size })
        undo()
        assertEquals(poem, texts.get(id)?.own)
        assertEquals(before.routine to before.savedRoutines, settings.current().routine to settings.current().savedRoutines)

        // What the learner did meanwhile stays.
        val again = texts.delete(id)
        settings.update { it.copy(routine = it.routine.copy(items = it.routine.items.drop(1)), savedRoutines = listOf(other)) }
        again()
        assertEquals(listOf(RoutineKind.LeOuLa, RoutineKind.NamedText), settings.current().routine.items.map { it.kind })
        assertEquals(listOf(other.name), settings.current().savedRoutines.map { it.name })
    }

    /** The texts of a message go to the steps in their order. One that is here already isn't added again, and one that isn't whole doesn't count. */
    @Test
    fun aRoutineFindsItsTextsInItsMessage() = runBlocking {
        fun step(id: String) = RoutineItem(RoutineKind.NamedText, of = id)
        val here = texts.add(poem)
        val new = OwnText("Nouveau", listOf(OwnParagraph("Bonjour.")))
        val sent = Routine(name = "Semaine", items = listOf(step("note-a"), RoutineItem(RoutineKind.Mistakes), step("note-b"), step("la-parure"), step("note-c"), step("note-d")))
        val message = listOf(poem, new, OwnText("Un autre", listOf(OwnParagraph("Salut.")))).joinToString("\n\n") { OwnTextForm.write(it) }
        val arriving = texts.arriving(sent, message.replace("fr | Salut.", "fr | Salut.\nlevel | B3"))
        assertEquals(listOf(here, null, "note-b", "la-parure", "note-c", "note-d"), arriving.routine.items.map { it.of })
        assertEquals(mapOf(RoutineStep(RoutineKind.NamedText, "note-b") to new), arriving.texts)
        assertEquals("one with an error, one that never came", 2, arriving.missing)

        // The learner left out the steps that have nothing to open.
        val plan = arriving.routine.copy(items = arriving.routine.items.take(4))
        var used: Routine? = null
        val undo = texts.addWith(plan, arriving.texts) { routine -> used = routine; suspend { used = null } }
        val added = texts.all().first().id
        assertEquals(listOf(here, null, added, "la-parure"), used?.items?.map { it.of })
        assertEquals(new, texts.get(added)?.own)
        assertEquals("a second time nothing is new", 0, texts.arriving(plan, message).texts.size)
        undo!!()
        assertNull(used)
        assertEquals(listOf(here), texts.all().map { it.id })

        // Nothing is left behind where the routine wasn't used, or no longer has the step.
        assertNull(texts.addWith(plan, arriving.texts) { null })
        texts.addWith(plan.copy(items = plan.items.take(2)), arriving.texts) { suspend { } }
        assertEquals(listOf(here), texts.all().map { it.id })
    }

    /** Texts from two devices that were both changed are both kept, as notes are. */
    @Test
    fun aTextChangedOnTwoDevicesBecomesTwo() = runBlocking {
        val id = texts.add(poem)
        val theirs = db.readNotes().let { n -> n.copy(free = n.free.map { it.copy(title = "Là-bas", updatedAt = it.updatedAt + 50) }) }
        texts.change(id, poem.copy(title = "Ici"), poem)
        db.writeNotes(LearnerNotes(free = db.readNotes().free.map { it.copy(updatedAt = it.updatedAt + 90) }))
        notes.take(NotesInBackup(theirs, madeAt = nowMillis()))
        assertEquals(setOf("Ici", "Là-bas"), texts.all().map { it.title }.toSet())
        assertTrue(texts.all().all { it.own!!.paragraphs == poem.paragraphs })
    }
}
