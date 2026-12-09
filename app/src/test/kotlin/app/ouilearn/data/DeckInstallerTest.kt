/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.data

import android.app.Application
import androidx.room.Room
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.NoteEntity
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class DeckInstallerTest {
    private lateinit var db: OuiDatabase
    private lateinit var installer: DeckInstaller

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), OuiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        installer = DeckInstaller(db)
    }

    @After
    fun tearDown() = db.close()

    private fun entry(id: String, term: String = id) =
        Entry(id = id, type = EntryType.Word, level = Level.A2, term = term, en = listOf("$id in English"))

    private fun deck(version: Int, vararg entries: Entry, topics: List<Topic> = emptyList()) =
        Deck(id = "test", version = version, name = "Test", license = "CC BY-SA 4.0", entries = entries.toList(), topics = topics)

    private suspend fun study(entryId: String) {
        val card = db.cards().forEntry(entryId).first { it.direction == Direction.Recognition }
        db.cards().upsert(card.copy(state = CardState.Review, stability = 12.5, difficulty = 4.0, reps = 3, flag = Flag.Shaky))
        db.reviews().insert(
            ReviewEntity(entryId = entryId, direction = Direction.Recognition, reviewedAt = 1L, rating = 3,
                stateBefore = CardState.Learning, intervalMinutes = 1440, durationMs = 4000),
        )
    }

    @Test
    fun updatingADeckKeepsProgress() = runBlocking {
        installer.install(deck(1, entry("kept"), entry("dropped-new"), entry("dropped-studied")))
        study("kept")
        study("dropped-studied")

        installer.install(deck(2, entry("kept", term = "kept, corrected"), entry("added")))

        val kept = db.cards().forEntry("kept").first { it.direction == Direction.Recognition }
        assertEquals(CardState.Review, kept.state)
        assertEquals(12.5, kept.stability, 0.0)
        assertEquals(Flag.Shaky, kept.flag)
        assertEquals("kept, corrected", db.entries().get("kept")?.term)

        assertNull("an unstudied entry that left the deck is removed", db.entries().get("dropped-new"))
        assertNotNull("a studied entry is never removed", db.entries().get("dropped-studied"))
        assertEquals(CardState.Review, db.cards().forEntry("dropped-studied").first { it.direction == Direction.Recognition }.state)

        assertEquals(2, db.cards().forEntry("added").size)
        assertTrue(db.cards().forEntry("added").all { it.state == CardState.New })
        assertEquals(2, db.reviews().all().size)
    }

    @Test
    fun aDeckUpdateCanDropThousandsOfEntries() = runBlocking {
        // More than one query may hold on Android 11 and older (999 values), so the clean-up is chunked.
        val many = (1..1_200).map { entry("old$it") }.toTypedArray()
        installer.install(deck(1, *many))
        study("old700")
        installer.install(deck(2, entry("new")))
        assertEquals(listOf("new", "old700"), db.entries().idsInDeck("test").sorted())
        assertEquals(4, db.cards().all().size)
    }

    @Test
    fun reinstallingTheSameDeckChangesNothing() = runBlocking {
        val v1 = deck(1, entry("a"), entry("b"))
        installer.install(v1)
        study("a")
        val before = db.cards().all().sortedBy { it.entryId + it.direction }
        installer.install(v1)
        assertEquals(before, db.cards().all().sortedBy { it.entryId + it.direction })
    }

    @Test
    fun topicLinksAreReplacedOnUpdate() = runBlocking {
        installer.install(deck(1, entry("a"), entry("b"), topics = listOf(Topic("work", "Work", "", listOf("a", "b")))))
        installer.install(deck(2, entry("a"), entry("b"), topics = listOf(Topic("work", "Work", "", listOf("b")))))
        val counts = db.topics().observeCounts(listOf("All")).first()
        assertEquals(1, counts.single { it.topic == "work" }.total)
    }

    @Test
    fun aTopicTakenOutLeavesNoLinks() = runBlocking {
        val topics = listOf(Topic("work", "Work", "", listOf("a")), Topic("gone", "Gone", "", listOf("b")))
        installer.install(deck(1, entry("a"), entry("b"), topics = topics))
        installer.install(deck(2, entry("a"), entry("b"), topics = listOf(Topic("work", "Work", "", listOf("a")))))
        val counts = db.topics().observeCounts(listOf("All")).first()
        assertEquals(listOf("work"), counts.map { it.topic })
    }

    @Test
    fun removalKeepsWordsTheLearnerSortedButNeverStudied() = runBlocking {
        installer.install(deck(1, entry("ignored"), entry("learn-first"), entry("untouched")))
        db.cards().setFlag("ignored", Flag.Ignored)
        db.cards().setPriority("learn-first", 1)
        installer.install(deck(2))
        assertNotNull(db.entries().get("ignored"))
        assertNotNull(db.entries().get("learn-first"))
        assertNull(db.entries().get("untouched"))
    }

    @Test
    fun removalKeepsWordsWithANote() = runBlocking {
        installer.install(deck(1, entry("noted"), entry("untouched")))
        db.notes().upsert(listOf(NoteEntity("noted", "remember this", 1L)))
        installer.install(deck(2))
        assertNotNull(db.entries().get("noted"))
        assertEquals("remember this", db.notes().forEntries(listOf("noted")).single().text)
        assertNull(db.entries().get("untouched"))
    }
}
