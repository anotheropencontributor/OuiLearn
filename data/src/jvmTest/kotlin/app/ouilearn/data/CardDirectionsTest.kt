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
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A study day never asks a word in two directions, whatever the learner does in between. */
class CardDirectionsTest {
    private lateinit var db: OuiDatabase
    private lateinit var repo: StudyRepository

    private val day = 86_400_000L
    private val noon = LocalDate.of(2026, 3, 10).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val both = Settings(newPerDay = 5, mixEasierWords = false, region = Region.France, studyOtherRegion = false)
    private val toEnglish = both.copy(directions = StudyDirections.FrenchToEnglish)
    private val toFrench = both.copy(directions = StudyDirections.EnglishToFrench)

    @Before
    fun setUp(): Unit = runBlocking {
        db = memoryDatabase()
        repo = StudyRepository(db)
        val entries = (1..20).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A1, term = "mot$it", en = listOf("word $it"), rank = it) }
        val topic = Topic(id = "food", title = "Food", summary = "", entries = entries.map { it.id })
        DeckInstaller(db).install(Deck(id = "frequency", version = 1, name = "Words", license = "CC BY-SA 4.0", entries = entries, topics = listOf(topic)))
    }

    @After
    fun tearDown() = db.close()

    private suspend fun card(id: String, direction: Direction) = db.cards().forEntry(id).first { it.direction == direction }

    private suspend fun started(id: String, direction: Direction, last: Long = noon - 9 * day, due: Long = noon - day, state: CardState = CardState.Review) =
        db.cards().upsert(card(id, direction).copy(state = state, stability = 5.0, difficulty = 5.0, due = due, lastReview = last, reps = 3, introducedAt = noon - 20 * day))

    private suspend fun answer(id: String, direction: Direction, rating: Rating = Rating.Good, now: Long = noon, settings: Settings = both) =
        repo.grade(card(id, direction), rating, settings, 1_000, now)

    private suspend fun asked(id: String, settings: Settings = both, now: Long = noon, topic: String? = null, mode: StudyMode = StudyMode.All) =
        repo.buildQueue(settings, topic, mode, now).filter { it.entryId == id }.map { it.direction }

    private suspend fun due(settings: Settings, now: Long) = repo.observeDueCount(settings, now).first()

    /** The words of the morning mustn't all come again the other way round because the setting was changed at noon. */
    @Test
    fun changingTheDirectionDoesntAskTodaysWordsTheOtherWayRound() = runBlocking {
        started("w1", Direction.Recognition)
        started("w1", Direction.Production)
        started("w2", Direction.Production)
        answer("w1", Direction.Recognition, settings = toEnglish)
        val later = noon + 60_000
        assertEquals(emptyList<Direction>(), asked("w1", toFrench, later))
        assertEquals(emptyList<Direction>(), asked("w1", toFrench, later, topic = "food"))
        assertEquals("w2 alone", 1, due(toFrench, later))
        assertEquals(listOf(Direction.Production), asked("w1", toFrench, noon + day))
    }

    /** A card left in its steps in a direction no longer studied never leaves them, so it only holds the word for the day. */
    @Test
    fun stepsInADirectionNoLongerStudiedHoldAWordForTheDayOnly() = runBlocking {
        started("w1", Direction.Production)
        started("w1", Direction.Recognition)
        answer("w1", Direction.Recognition, Rating.Again, settings = toEnglish)
        assertEquals(CardState.Relearning, card("w1", Direction.Recognition).state)
        assertEquals(emptyList<Direction>(), asked("w1", toFrench, noon + 60_000))
        assertEquals(listOf(Direction.Production), asked("w1", toFrench, noon + day))
    }

    @Test
    fun newCardsAloneDontStartAWordThatIsInItsSteps() = runBlocking {
        started("w1", Direction.Recognition, last = noon - day, state = CardState.Learning)
        db.cards().upsert(card("w1", Direction.Production).copy(priority = 2))
        assertEquals(emptyList<Direction>(), asked("w1", mode = StudyMode.NewOnly))
        assertEquals(19, repo.observeFreshCount(both, noon, limit = 100, besideReviews = false).first())
        assertEquals(listOf(Direction.Recognition), asked("w1"))
        // Its steps are over, so the other direction comes the day after.
        answer("w1", Direction.Recognition, Rating.Easy)
        assertEquals(listOf(Direction.Production), asked("w1", now = noon + day, mode = StudyMode.NewOnly))
    }

    /** Two devices joined, or a direction studied alone for a while, can leave both cards of a word in their steps. */
    @Test
    fun oneOfTwoCardsInTheirStepsComesADay() = runBlocking {
        started("w1", Direction.Recognition, last = noon - 2 * day, due = noon - 2 * day, state = CardState.Relearning)
        started("w1", Direction.Production, last = noon - day, state = CardState.Relearning)
        for (topic in listOf(null, "food")) assertEquals(1, asked("w1", topic = topic).size)
        assertEquals(1, due(both, noon))
        val first = asked("w1").single()
        answer("w1", first)
        assertEquals(emptyList<Direction>(), asked("w1", now = noon + 60_000))
        assertEquals(0, due(both, noon + 60_000))
        assertEquals(listOf(Direction.entries.first { it != first }), asked("w1", now = noon + day).take(1))
    }

    /** Moving up a level asks for the other direction alone, and the region can be left out after that. */
    @Test
    fun aCardThatCantComeHoldsNoOtherForEver() = runBlocking {
        val word = Entry(id = "q1", type = EntryType.Word, level = Level.A1, term = "chum", en = listOf("friend"), region = Region.Quebec, rank = 1)
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = listOf(word)))
        started("q1", Direction.Recognition, last = noon - 3 * day, state = CardState.Relearning)
        started("q1", Direction.Production)
        db.cards().upsert(card("q1", Direction.Production).copy(priority = 1))
        assertEquals(listOf(Direction.Production), asked("q1"))
    }

    /** « Not sure » dates the word's settled cards, but nobody was asked anything. */
    @Test
    fun aMarkDoesntSendACardInItsStepsAway() = runBlocking {
        started("w1", Direction.Recognition)
        started("w1", Direction.Production)
        db.cards().upsert(card("w1", Direction.Production).copy(stability = 20.0, due = noon + 9 * day))
        answer("w1", Direction.Recognition, Rating.Again)
        db.cards().upsert(card("w1", Direction.Recognition).copy(stability = 1.0))
        repo.setFlag("w1", Flag.Shaky, both, now = noon + 1_000)
        assertEquals(noon + 1_000, card("w1", Direction.Production).lastReview)
        assertEquals(listOf(Direction.Recognition), asked("w1", now = noon + 2_000))
        assertEquals(1, due(both, noon + 2_000))
    }

    /** Someone who studies one direction has never seen the other card, which the mark dates too. */
    @Test
    fun aMarkOnADirectionNotStudiedHoldsNothing() = runBlocking {
        started("w1", Direction.Production)
        db.cards().upsert(card("w1", Direction.Production).copy(stability = 1.0))
        repo.setFlag("w1", Flag.Shaky, toFrench, now = noon)
        assertEquals(CardState.Review, card("w1", Direction.Recognition).state)
        assertEquals(listOf(Direction.Production), asked("w1", toFrench, noon + 1_000))
        assertEquals(1, due(toFrench, noon + 1_000))
    }

    /** From a clock that was ahead, or put away on another device before their progress was joined. */
    @Test
    fun stepsThatNoSessionGoesOnWithHoldNothing() = runBlocking {
        started("w1", Direction.Recognition, last = noon + 300 * day, due = noon + 300 * day, state = CardState.Learning)
        started("w1", Direction.Production)
        started("w2", Direction.Recognition, last = noon - 3 * day, due = noon - 3 * day, state = CardState.Learning)
        started("w2", Direction.Production, state = CardState.Relearning)
        db.cards().upsert(card("w2", Direction.Recognition).copy(flag = Flag.Ignored))
        for (word in listOf("w1", "w2")) assertEquals(word, listOf(Direction.Production), asked(word))
        assertEquals(2, due(both, noon))
    }

    /** A word answered again while the clock was a day ahead has a later date, which mustn't hide the answer of today. */
    @Test
    fun aClockPutBackDoesntFreeTheWordsOfTheDay() = runBlocking {
        for (word in listOf("w1", "w2")) started(word, Direction.Recognition)
        started("w1", Direction.Production)
        db.cards().upsert(card("w2", Direction.Production).copy(priority = 2))
        for (word in listOf("w1", "w2")) for (now in listOf(noon, noon + day)) answer(word, Direction.Recognition, Rating.Again, now)
        val later = noon + 60_000
        for (word in listOf("w1", "w2")) assertEquals(word, emptyList<Direction>(), asked(word, now = later))
        assertEquals(0, due(both, later))
        assertEquals(18, repo.observeFreshCount(both, later, limit = 100, besideReviews = true).first())
    }

    /** As after a restore that was finished late: the reviews made meanwhile are there, but the card is as it was before them. */
    @Test
    fun anOpenSessionKeepsTheCardsItWasGiven() = runBlocking {
        started("w1", Direction.Recognition, last = noon - 3 * day, due = noon + 9 * day)
        started("w1", Direction.Production)
        db.reviews().insert(ReviewEntity(entryId = "w1", direction = Direction.Recognition, reviewedAt = noon - 1_000, rating = 3, stateBefore = CardState.Review, intervalMinutes = 1_440, durationMs = 1_000))
        val asked = repo.buildQueue(both, now = noon).first { it.entryId == "w1" }
        assertEquals(false, repo.answeredOtherWay(asked, repo.cards("w1"), both, noon))
    }

    /** Only the card asked for comes when its region is left out, so the other one in its steps takes nothing from the count. */
    @Test
    fun aNewCardAskedForCountsBesideOneThatCantCome() = runBlocking {
        val word = Entry(id = "q1", type = EntryType.Word, level = Level.A1, term = "chum", en = listOf("friend"), region = Region.Quebec, rank = 1)
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = listOf(word)))
        started("q1", Direction.Recognition, last = noon - 3 * day, state = CardState.Learning)
        db.cards().upsert(card("q1", Direction.Production).copy(priority = 1))
        for ((mode, beside) in listOf(StudyMode.All to true, StudyMode.NewOnly to false)) {
            assertEquals(listOf(Direction.Production), asked("q1", mode = mode))
            assertEquals(21, repo.observeFreshCount(both, noon, limit = 100, besideReviews = beside).first())
        }
    }

    @Test
    fun anAnswerTakenBackLetsTheOtherDirectionComeAgain() = runBlocking {
        started("w1", Direction.Production)
        started("w1", Direction.Recognition)
        val (_, undo) = answer("w1", Direction.Recognition)
        assertEquals(emptyList<Direction>(), asked("w1", now = noon + 1_000))
        assertTrue(repo.undo(undo))
        assertEquals(1, asked("w1", now = noon + 2_000).size)
    }

    @Test
    fun marksNeverPutTwoDirectionsOnADay() = runBlocking {
        for (n in 1..20) repo.setFlag("w$n", Flag.Shaky, both, now = noon)
        val coming = (0..12).map { n ->
            val now = noon + n * day
            repo.buildQueue(both, now = now).onEach { repo.grade(it, Rating.Good, both, 1_000, now) }
        }
        for (cards in coming) assertEquals(cards.size, cards.distinctBy { it.entryId }.size)
        assertEquals("each word came both ways", 40, coming.flatten().distinctBy { it.entryId to it.direction }.size)
    }

    /** A word nobody has met is asked in French first in free practice too, and never by ear. */
    @Test
    fun freePracticeShowsAnUnknownWordInFrenchFirst() = runBlocking {
        db.cards().addListeningCards()
        val s = both.copy(listeningCards = true)
        started("w1", Direction.Production)
        repeat(5) {
            val cards = repo.practiceSession(s, "food")
            assertEquals("every word of the topic, once", 20, cards.distinctBy { it.entryId }.size)
            assertEquals(20, cards.size)
            for (c in cards) assertEquals(c.entryId, if (c.entryId == "w1") Direction.Production else Direction.Recognition, c.direction)
            assertTrue(repo.practiceSession(s.copy(staggerDirections = false), "food").none { it.direction == Direction.Listening })
            assertTrue(repo.practiceSession(s.copy(directions = StudyDirections.EnglishToFrench), "food").all { it.direction == Direction.Production })
        }
    }

    /** **Practise these** on a list: words not met yet are asked as they would be met, and a known one in the direction forgotten most. */
    @Test
    fun practiceOfChosenWordsAsksUnknownOnesInFrenchFirst() = runBlocking {
        db.cards().addListeningCards()
        val s = both.copy(listeningCards = true)
        started("w1", Direction.Production)
        val missed = db.cards().forEntry("w2").first { it.direction == Direction.Production }
        started("w2", Direction.Recognition)
        db.cards().upsert(missed.copy(state = CardState.Review, lapses = 2, reps = 4))
        val ids = (1..12).map { "w$it" }
        val rounds = List(6) { repo.practiceWords(s, ids + "w3") }
        for (cards in rounds) {
            assertEquals(ids.sorted(), cards.map { it.entryId }.sorted())
            for (c in cards) assertEquals(c.entryId, if (c.entryId in setOf("w1", "w2")) Direction.Production else Direction.Recognition, c.direction)
        }
        assertTrue("not in the order of the list", rounds.distinctBy { cards -> cards.map { it.entryId } }.size > 1)
        assertTrue(repo.practiceWords(s.copy(directions = StudyDirections.EnglishToFrench), ids).all { it.direction == Direction.Production })
    }
}
