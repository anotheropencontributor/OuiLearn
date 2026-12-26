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
import app.ouilearn.core.deck.Level
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Taking back a mark leaves every card of the word exactly as it was. */
class MarkUndoTest {
    private lateinit var db: OuiDatabase
    private lateinit var repo: StudyRepository
    private val settings = Settings()

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        repo = StudyRepository(db)
        DeckInstaller(db).install(
            Deck(
                id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0",
                entries = listOf(Entry(id = "w1", type = EntryType.Word, level = Level.A1, term = "mot", en = listOf("word"))),
            ),
        )
        db.cards().addListeningCards()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun cards() = db.cards().forEntry("w1")

    @Test
    fun everyMarkOnEveryKindOfCardGoesBack() = runBlocking {
        val new = cards()
        assertEquals(Direction.entries.size, new.size)
        val learning = new.map { if (it.direction == Direction.Recognition) it.copy(state = CardState.Learning, step = 1, stability = 1.2, difficulty = 4.0, due = 9_000, lastReview = 5_000, reps = 1, introducedAt = 5_000) else it }
        val review = learning.map { if (it.direction == Direction.Recognition) it.copy(state = CardState.Review, step = 0, stability = 40.0, reps = 6, lapses = 2, flag = Flag.Mastered) else it.copy(priority = 1) }
        for ((name, before) in listOf("new" to new, "learning" to learning, "review" to review)) {
            for (flag in listOf(Flag.Mastered, Flag.Shaky, Flag.Ignored)) {
                db.cards().upsertAll(before)
                val undo = repo.mark("w1", flag, settings, now = 10_000)
                // Not sure leaves a word nobody has heard yet to be heard once it has settled.
                val marked = cards().filter { flag != Flag.Shaky || it.direction != Direction.Listening }
                assertTrue("$flag on $name", marked.all { it.flag == flag })
                assertTrue(repo.undoMark(undo))
                assertEquals("$flag on $name", before, cards())
            }
        }
    }

    @Test
    fun aMarkDoesWhatItDoesOutsideASession() = runBlocking {
        val before = cards()
        for (flag in Flag.entries) {
            repo.setFlag("w1", flag, settings, now = 10_000)
            val outside = cards()
            db.cards().upsertAll(before)
            assertEquals(outside, repo.mark("w1", flag, settings, now = 10_000).after)
            db.cards().upsertAll(before)
        }
    }

    /** An answer, a mark, and another mark go back one after the other, to the very start. */
    @Test
    fun marksAndAnswersGoBackInTheirOrder() = runBlocking {
        val before = cards()
        val answer = repo.grade(before.first { it.direction == Direction.Recognition }, Rating.Good, settings, 1_000, now = 10_000).second
        val answered = cards()
        val shaky = repo.mark("w1", Flag.Shaky, settings, now = 11_000)
        assertFalse("the answer has to wait for its turn", repo.undo(answer))
        assertTrue(repo.undoMark(shaky))
        assertEquals(answered, cards())
        assertTrue(repo.undo(answer))
        assertEquals(before, cards())
        assertEquals(0, db.reviews().all().size)
    }

    /** A failure can come after a save went in, and the same change then runs a second time. */
    @Test
    fun aMarkAndItsUndoThatRunTwiceCountOnce() = runBlocking {
        val twice = StudyRepository(
            db,
            object : Saver {
                override suspend fun <R> save(block: suspend (again: Boolean) -> R): R {
                    val _ = block(false)
                    return block(true)
                }
            },
        )
        val before = cards()
        for (flag in listOf(Flag.Mastered, Flag.Shaky, Flag.Ignored)) {
            val undo = twice.mark("w1", flag, settings, now = 10_000)
            assertEquals(before, undo.before)
            assertEquals(cards(), undo.after)
            assertTrue(twice.undoMark(undo))
            assertEquals(before, cards())
        }
    }

    /** Listening cards turned on between a mark and Undo give the word one more card, with the mark on it. */
    @Test
    fun aListeningCardAddedSinceDoesNotStopUndo() = runBlocking {
        val before = cards()
        for (flag in listOf(Flag.Mastered, Flag.Shaky, Flag.Ignored)) {
            db.cards().deleteFor(listOf("w1"))
            db.cards().upsertAll(before.filter { it.direction != Direction.Listening })
            val undo = repo.mark("w1", flag, settings, now = 10_000)
            repo.addListeningCards()
            assertTrue(repo.undoMark(undo))
            assertEquals(before.toSet(), cards().toSet())
        }
    }

    @Test
    fun aWordChangedSinceKeepsItsMark() = runBlocking {
        val undo = repo.mark("w1", Flag.Shaky, settings, now = 10_000)
        repo.setFlag("w1", Flag.Ignored, settings, now = 11_000)
        val now = cards()
        assertNotEquals(undo.after, now)
        assertFalse(repo.undoMark(undo))
        assertEquals(now, cards())
        // Nor does it bring back a word deleted since, or one that wasn't there.
        db.cards().deleteFor(listOf("w1"))
        assertFalse(repo.undoMark(undo))
        assertFalse(repo.undoMark(repo.mark("gone", Flag.Shaky, settings)))
        assertEquals(0, db.cards().count())
    }
}
