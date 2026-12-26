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
import app.ouilearn.core.deck.Region
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.LISTED
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Cards that an update gave to the other region before 2.1.0, when that paused them without a word. */
class PausedCardsTest {
    private val db = memoryDatabase()
    private val settings = SettingsRepository(testSettingsStore())
    private var changes = """{"format": 1, "entries": {"renamed": {"old-meuf": "meuf"}}, "regional": ["canoe", "gosse", "nouba", "old-meuf", "tire"]}"""
    private val deck = DeckRepository(db, settings, ContentRepository(object : AssetLoader {
        override fun read(path: String) = if (path == "deck/ids.json") changes else error("No $path here")
    }))
    private val paused = deck.paused

    @After
    fun tearDown() = db.close()

    /** A learner in Québec who doesn't study the words of France, and has started those [started]. */
    private suspend fun learner(vararg started: String) {
        settings.update { it.copy(region = Region.Quebec, studyOtherRegion = false) }
        val regions = mapOf("canoe" to Region.France, "gosse" to Region.France, "nouba" to Region.France, "meuf" to Region.France, "tire" to Region.Quebec, "week-end" to Region.France)
        val entries = regions.map { (id, region) -> Entry(id = id, type = EntryType.Word, level = Level.B1, term = id, en = listOf("the $id"), gender = Gender.Masculine, pos = "nom", region = region) }
        DeckInstaller(db).install(Deck("core", 1, "Core", "CC BY-SA 4.0", entries))
        started.forEach { start(it) }
    }

    private suspend fun start(id: String, change: (CardEntity) -> CardEntity = { it }) {
        val card = CardEntity(id, Direction.Recognition, CardState.Review, stability = 20.0, difficulty = 5.0, due = 1, lastReview = 1, reps = 4, introducedAt = 1)
        db.cards().upsertAll(listOf(change(card)))
    }

    private suspend fun asked() = paused.offer()?.cards?.map { it.id }

    private suspend fun due() = db.cards().due(StudyScope(settings.current()), until = 10, dayStart = 5, limit = 10).map { it.entryId }.sorted()

    @Test
    fun onlyStartedCardsThatAnUpdateMovedAreAskedAbout() = runBlocking {
        learner("canoe", "meuf", "tire", "week-end")
        assertEquals("« week-end » was always marked France, and « tire » is Québec's", listOf("canoe", "meuf"), asked())
        assertEquals(PausedCard("canoe", "un canoe", "the canoe"), paused.offer()!!.cards.first())
        assertEquals(listOf("tire"), due())
    }

    @Test
    fun nobodyIsAskedWithoutAReason() = runBlocking {
        learner()
        assertNull("nothing started", paused.offer())
        start("canoe") { it.copy(flag = Flag.Ignored) }
        start("gosse") { it.copy(priority = LISTED) }
        assertNull("ignored, and included already", paused.offer())
        start("nouba")
        settings.update { it.copy(studyOtherRegion = true) }
        assertNull("they study both regions", paused.offer())
        settings.update { it.copy(studyOtherRegion = false, region = Region.France) }
        assertNull("France is their region", paused.offer())
    }

    @Test
    fun keptOnesComeBackWithTheirMemory() = runBlocking {
        learner("canoe", "gosse")
        val before = db.cards().forEntry("canoe").single { it.state == CardState.Review }
        paused.review(paused.offer()!!.cards.map { it.id })
        assertEquals(listOf("canoe", "gosse"), due())
        assertEquals(before.copy(priority = LISTED), db.cards().forEntry("canoe").single { it.state == CardState.Review })
        assertNull(paused.offer())
    }

    /** Each card is asked about once, and a card that an earlier backup brings is a new question. */
    @Test
    fun anAnswerIsKeptForEachCard() = runBlocking {
        learner("canoe", "gosse")
        val offer = paused.offer()!!
        assertEquals("stored, so it never changes", listOf("paused-canoe", "paused-gosse"), offer.answers)
        settings.update { it.copy(declinedOffers = it.declinedOffers + offer.answers) }
        assertNull(paused.offer())
        assertEquals(emptyList<String>(), due())
        start("nouba")
        assertEquals(listOf("nouba"), asked())
    }

    @Test
    fun cardsTheLearnerPausedThemselvesAreNoNews() = runBlocking {
        learner("canoe", "gosse")
        paused.pausedByLearner(only = "canoe")
        assertEquals(listOf("gosse"), asked())
        paused.pausedByLearner(only = "week-end")
        assertEquals(setOf("paused-canoe"), settings.current().declinedOffers)
        paused.pausedByLearner()
        assertNull(paused.offer())
    }
}
