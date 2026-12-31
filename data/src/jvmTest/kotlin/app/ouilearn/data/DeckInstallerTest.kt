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
import app.ouilearn.core.deck.Example
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.LISTED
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

class DeckInstallerTest {
    private lateinit var db: OuiDatabase
    private lateinit var installer: DeckInstaller

    @Before
    fun setUp() {
        db = memoryDatabase()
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

    /** « Il fait beau » was a card of its topic, and is a card for every beginner now. */
    @Test
    fun aCardThatMovesToAnotherDeckKeepsItsProgress() = runBlocking {
        val topic = Topic(id = "weather", title = "Weather", summary = "", entries = listOf("moved", "new", "stays"))
        fun core(vararg entries: Entry) = deck(1, *entries).copy(id = "core")
        fun topics(vararg entries: Entry) = deck(1, *entries, topics = listOf(topic)).copy(id = "topics")
        installer.install(core(entry("other")))
        installer.install(topics(entry("moved"), entry("new"), entry("stays")))
        study("moved")
        val before = db.cards().forEntry("moved")

        installer.install(core(entry("other"), entry("moved"), entry("new")).copy(version = 2))
        installer.install(topics(entry("stays")).copy(version = 2))

        assertEquals(before, db.cards().forEntry("moved"))
        assertEquals(1, db.reviews().all().size)
        assertEquals(listOf("core", "core", "topics"), listOf("moved", "new", "stays").map { db.entries().get(it)?.deck })
        assertEquals(2, db.cards().forEntry("new").size)
    }

    /** A word the learner has begun goes on when an update says it belongs to the region they don't study. */
    @Test
    fun aStartedWordStaysWhenItsRegionChanges() = runBlocking {
        val france = listOf(Region.All, Region.France).map { it.name }
        fun entries(region: Region) = listOf("started", "new", "ignored").map { entry(it).copy(region = region) }.toTypedArray()
        installer.install(deck(1, *entries(Region.All)), regions = france)
        study("started")
        study("ignored")
        db.cards().upsertAll(db.cards().forEntry("ignored").map { it.copy(flag = Flag.Ignored) })
        val before = db.cards().forEntry("started")

        installer.install(deck(2, *entries(Region.Quebec)), regions = france)
        assertEquals(before.map { it.copy(priority = LISTED) }, db.cards().forEntry("started"))
        for (id in listOf("new", "ignored")) assertTrue(id, db.cards().forEntry(id).all { it.priority == 0 })

        // One already of the other region when it was begun was asked for or paused then, and stays so.
        study("new")
        installer.install(deck(3, *entries(Region.Quebec)), regions = france)
        assertTrue(db.cards().forEntry("new").all { it.priority == 0 })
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
    fun anUpdateCarriesEveryChangeToAnEntry() = runBlocking {
        val before = listOf(
            entry("term"), entry("meaning"), entry("level"), entry("gender"), entry("region"), entry("rank"),
            entry("note"), entry("example"), entry("moved"), entry("same"),
        )
        installer.install(deck(1, *before.toTypedArray()), now = 1)
        val after = listOf(
            entry("term", term = "term, corrected"),
            entry("meaning").copy(en = listOf("another meaning")),
            entry("level").copy(level = Level.B1),
            entry("gender").copy(gender = Gender.Feminine),
            entry("region").copy(region = Region.Quebec),
            entry("rank").copy(rank = 12),
            entry("note").copy(notes = "A note."),
            entry("example").copy(examples = listOf(Example("Un exemple.", "An example."))),
            entry("same"),
        )
        // An entry can move to another deck, as words do between the core and frequency decks.
        installer.install(Deck(id = "other", version = 1, name = "Other", license = "CC BY-SA 4.0", entries = listOf(entry("moved"))), now = 2)
        installer.install(deck(2, *after.toTypedArray()), now = 2)

        for (e in after) assertEquals(e.id, e.toEntity("test", custom = false, now = 0), db.entries().get(e.id)?.copy(updatedAt = 0))
        assertEquals(entry("moved").toEntity("other", custom = false, now = 0), db.entries().get("moved")?.copy(updatedAt = 0))
    }

    @Test
    fun anUpdateLeavesTheEntriesThatDidNotChange() = runBlocking {
        installer.install(deck(1, entry("same"), entry("changed")), now = 1)
        installer.install(deck(2, entry("same"), entry("changed", term = "changed, corrected"), entry("added")), now = 2)
        assertEquals(1L, db.entries().get("same")?.updatedAt)
        assertEquals(2L, db.entries().get("changed")?.updatedAt)
        assertEquals(2L, db.entries().get("added")?.updatedAt)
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
