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

import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WordListsTest {
    private val db = memoryDatabase()
    private val store = SettingsRepository(testSettingsStore())
    private val deck = DeckRepository(db, store, ContentRepository(SourceAssets(SourceAssets.assetsFolder())))
    private val study = StudyRepository(db)
    private val settings = Settings(newPerDay = 10)
    private val gate = Entry("", EntryType.Word, Level.A1, "portillon", listOf("ticket gate"), Gender.Masculine, tags = listOf("custom"))

    @Before
    fun setUp() = runBlocking {
        install(deckWords)
    }

    private val deckWords = (1..30).map { Entry("w$it", EntryType.Word, Level.A1, "mot$it", listOf("word$it"), rank = it) }

    private suspend fun install(words: List<Entry>, version: Int = 1) = DeckInstaller(db).install(Deck("core", version, "Core", "CC BY-SA 4.0", words))

    @After
    fun tearDown() = db.close()

    private suspend fun words(vararg ids: String) = ids.map { deck.get(it)!! }

    private suspend fun queue() = study.buildQueue(settings).map { it.entryId }

    @Test
    fun aListIsAddedWithItsNote() = runBlocking {
        val list = deck.lists.add("Voyage", "mot25\nportillon = ticket gate", words("w25", "w26") + gate)
        val own = deck.own.all().single()
        assertEquals("portillon", own.term)
        assertEquals("the learner's own card, then the decks'", listOf(own.id, "w25", "w26", "w1"), queue().take(4))
        val note = deck.notes.observeFree(list.noteId).first()!!
        assertEquals(listOf("Voyage", "mot25\nportillon = ticket gate", "Pasted"), listOf(note.title, note.text, note.kind))
        assertEquals(listOf("w25", "w26", own.id), deck.notes.observeWords(list.noteId).first())
    }

    @Test
    fun aWordAddedLaterComesBeforeTheRestOfTheList() = runBlocking {
        deck.lists.add("", "", (10..25).flatMap { words("w$it") })
        study.prioritise("w30")
        study.prioritise("w20")
        assertEquals(listOf("w20", "w30", "w10"), queue().take(3))
        // A list that has it too doesn't send it back.
        deck.lists.add("", "", words("w30"))
        assertEquals(listOf("w20", "w30", "w10"), queue().take(3))
    }

    @Test
    fun anExpressionAddedLaterComesBeforeTheRestOfTheListToo() = runBlocking {
        val expression = Entry(id = "exp", type = EntryType.Expression, level = Level.B1, term = "avoir beau", en = listOf("to do in vain"), rank = 1)
        install(deckWords + expression, version = 2)
        deck.lists.add("", "", (1..25).flatMap { words("w$it") } + gate)
        study.prioritise("exp")
        study.prioritise("w30")
        assertEquals(setOf("exp", "w30"), queue().take(2).toSet())
    }

    @Test
    fun aWordThereAlreadyStaysAsItIsAndAnIgnoredOneComesBack() = runBlocking {
        study.grade(db.cards().forEntry("w1").first { it.direction == Direction.Recognition }, Rating.Good, settings, durationMs = 900)
        study.setFlag("w2", Flag.Mastered, settings)
        study.setFlag("w3", Flag.Ignored, settings)
        assertEquals(mapOf("w1" to WordPlace.Among, "w2" to WordPlace.Among, "w3" to WordPlace.Ignored, "w4" to WordPlace.New), deck.lists.places(listOf("w1", "w2", "w3", "w4")))
        val before = (1..3).associate { "w$it" to db.cards().forEntry("w$it") }
        val list = deck.lists.add("", "", words("w1", "w2", "w3"))
        assertEquals(before["w1"], db.cards().forEntry("w1"))
        assertEquals(before["w2"], db.cards().forEntry("w2"))
        assertTrue(db.cards().forEntry("w3").all { it.flag == Flag.None && it.priority > 0 })
        assertEquals(listOf("w1", "w2", "w3"), deck.notes.observeWords(list.noteId).first())
        deck.lists.undo(list)
        assertEquals(before["w3"], db.cards().forEntry("w3"))
    }

    @Test
    fun undoTakesTheWholeListBack() = runBlocking {
        study.prioritise("w12")
        val before = db.cards().all().toSet()
        val list = deck.lists.add("Voyage", "x", words("w11", "w12") + gate)
        deck.lists.undo(list)
        assertEquals(before, db.cards().all().toSet())
        assertEquals(emptyList<Entry>(), deck.own.all())
        assertNull(deck.notes.observeFree(list.noteId).first())
        assertEquals(emptyList<Any>(), db.freeNotes().words())
        deck.lists.undo(list)
        assertEquals("twice does nothing more", before, db.cards().all().toSet())
    }

    @Test
    fun undoLeavesWhatWasStudiedOrWrittenSince() = runBlocking {
        val list = deck.lists.add("Voyage", "x", words("w11", "w12") + gate + gate.copy(term = "guérite", gender = Gender.Feminine))
        val (first, second) = deck.own.all().sortedByDescending { it.term }
        for (id in listOf("w11", first.id)) study.grade(db.cards().forEntry(id).first { it.direction == Direction.Recognition }, Rating.Good, settings, durationMs = 900)
        deck.notes.edit(list.noteId, "Voyage", "y")
        deck.lists.undo(list)
        assertEquals(listOf(first.id), deck.own.all().map { it.id })
        assertTrue(db.cards().forEntry(second.id).isEmpty())
        assertTrue(db.cards().forEntry("w11").any { it.state != CardState.New })
        assertTrue(db.cards().forEntry("w12").all { it.priority == 0 })
        assertEquals("y", deck.notes.observeFree(list.noteId).first()?.text)
    }
}
