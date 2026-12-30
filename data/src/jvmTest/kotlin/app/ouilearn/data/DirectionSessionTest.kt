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

import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A session that asks one direction is a part of the day's session, and free practice of one leaves the day's words alone. */
class DirectionSessionTest {
    private lateinit var db: OuiDatabase
    private lateinit var repo: StudyRepository

    private val minute = 60_000L
    private val day = 86_400_000L
    private val noon = LocalDate.of(2026, 3, 10).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val both = Settings(newPerDay = 6, mixEasierWords = false, region = Region.France, studyOtherRegion = false)
    private val toEnglish = both.copy(directions = StudyDirections.FrenchToEnglish)

    @Before
    fun setUp(): Unit = runBlocking {
        db = memoryDatabase()
        repo = StudyRepository(db)
        val entries = (1..40).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A1, term = "mot$it", en = listOf("word $it"), rank = it) } +
            Entry(id = "s1", type = EntryType.Sentence, level = Level.A1, term = "Il pleut.", en = listOf("It’s raining."), rank = 41)
        DeckInstaller(db).install(Deck(id = "frequency", version = 1, name = "Words", license = "CC BY-SA 4.0", entries = entries))
    }

    @After
    fun tearDown() = db.close()

    private suspend fun card(id: String, direction: Direction) = db.cards().forEntry(id).first { it.direction == direction }

    private suspend fun started(id: String, direction: Direction, last: Long = noon - 9 * day, due: Long = noon - day, state: CardState = CardState.Review) =
        db.cards().upsert(card(id, direction).copy(state = state, stability = 5.0, difficulty = 5.0, due = due, lastReview = last, reps = 3, introducedAt = noon - 20 * day))

    private suspend fun session(only: Direction?, settings: Settings = both, mode: StudyMode = StudyMode.All, now: Long = noon) =
        repo.buildSession(settings, mode = mode, now = now, only = only).cards

    private suspend fun practised(direction: Direction = Direction.Production, settings: Settings = both, now: Long = noon) =
        repo.practiceDirection(settings, direction, now).onEach { assertEquals(direction, it.direction) }.map { it.entryId }.toSet()

    @Test
    fun aSessionInOneDirectionAsksOnlyThat() = runBlocking {
        started("w1", Direction.Recognition)
        started("w2", Direction.Production)
        started("w3", Direction.Recognition)
        started("w3", Direction.Production)
        val reviews = { cards: List<app.ouilearn.data.db.CardEntity> -> cards.filter { it.state == CardState.Review }.map { it.entryId }.toSet() }
        assertEquals(setOf("w2", "w3"), reviews(session(Direction.Production)))
        assertEquals(setOf("w1", "w3"), reviews(session(Direction.Recognition)))
        for (way in listOf(Direction.Production, Direction.Recognition)) {
            assertTrue(session(way).all { it.direction == way })
            assertEquals(session(way).size, repo.sessionSize(both, way, now = noon))
        }
        assertEquals(0, repo.sessionSize(toEnglish, Direction.Production, now = noon))
    }

    @Test
    fun reviewsOrNewCardsAloneStaySo() = runBlocking {
        started("w1", Direction.Recognition)
        started("w2", Direction.Production)
        started("w3", Direction.Recognition, last = noon - 2 * day, due = noon + 9 * day)
        for ((mode, new) in listOf(StudyMode.ReviewsOnly to false, StudyMode.NewOnly to true)) for (way in listOf(Direction.Recognition, Direction.Production)) {
            val cards = session(way, mode = mode)
            assertTrue("$mode, $way: $cards", cards.isNotEmpty() && cards.all { it.direction == way && (it.state == CardState.New) == new })
            assertEquals(cards.size, repo.sessionSize(both, way, mode, noon))
        }
    }

    /** On the first day every word is still to be seen in French. Marking one as known changes nothing about that, and an answer from English ends it for good. */
    @Test
    fun englishWaitsUntilTheDayAfterTheFirst() = runBlocking {
        assertTrue(repo.englishWaits(both, noon))
        assertFalse(repo.englishWaits(both.copy(staggerDirections = false), noon))
        assertFalse(repo.englishWaits(toEnglish, noon))
        repo.setFlag("w1", Flag.Mastered, both, noon)
        val first = session(null).first()
        repo.grade(first, Rating.Easy, both, 1_000, noon)
        assertTrue(repo.englishWaits(both, noon + minute))
        assertFalse(repo.englishWaits(both, noon + day))
        repo.grade(session(Direction.Production, now = noon + day).first(), Rating.Easy, both, 1_000, noon + day)
        assertEquals(0, repo.sessionSize(both, Direction.Production, now = noon + day + minute))
        assertFalse(repo.englishWaits(both, noon + day + minute))
    }

    /** The other cards are neither moved nor used up: only the word answered waits, as after any answer. */
    @Test
    fun theOtherDirectionStaysDue() = runBlocking {
        started("w1", Direction.Recognition)
        started("w2", Direction.Production)
        started("w3", Direction.Recognition)
        started("w3", Direction.Production)
        for (c in session(Direction.Production, mode = StudyMode.ReviewsOnly)) repo.grade(c, Rating.Good, both, 1_000, noon)
        assertEquals(listOf("w1"), session(null, mode = StudyMode.ReviewsOnly, now = noon + minute).map { it.entryId })
        assertEquals(setOf("w1", "w3"), session(Direction.Recognition, mode = StudyMode.ReviewsOnly, now = noon + day).map { it.entryId }.toSet())
    }

    /** « chat » is in its steps in French, so "cat" can't come between them. */
    @Test
    fun aWordInItsStepsInTheOtherDirectionStaysOut() = runBlocking {
        started("w1", Direction.Recognition, last = noon - minute, due = noon + minute, state = CardState.Relearning)
        started("w1", Direction.Production)
        started("w2", Direction.Production)
        assertEquals(listOf("w2"), session(Direction.Production, mode = StudyMode.ReviewsOnly).map { it.entryId })
    }

    /** Words are still met in French first, and one direction gets no more new cards than its part of the day's. */
    @Test
    fun newCardsAreThoseOfTheWholeSession() = runBlocking {
        for (n in 1..10) started("w$n", Direction.Recognition, last = noon - 2 * day, due = noon + 9 * day)
        val whole = session(null).groupBy { it.direction }
        assertEquals(6, whole.values.sumOf { it.size })
        val toFrench = session(Direction.Production)
        assertEquals(whole.getValue(Direction.Production).size, toFrench.size)
        assertTrue(toFrench.all { it.entryId in (1..10).map { n -> "w$n" } })
        assertEquals(whole.getValue(Direction.Recognition).size, session(Direction.Recognition).size)
    }

    @Test
    fun practiceTakesKnownWordsThatDontComeToday() = runBlocking {
        started("w1", Direction.Recognition, due = noon + 9 * day)
        started("w2", Direction.Recognition)
        started("w3", Direction.Recognition, due = noon + 9 * day)
        started("w3", Direction.Production)
        started("w4", Direction.Recognition, last = noon - day, due = noon + 9 * day, state = CardState.Learning)
        started("s1", Direction.Recognition, due = noon + 9 * day)
        repo.setFlag("w5", Flag.Mastered, both, now = noon - 9 * day)
        started("w6", Direction.Recognition, due = noon + 9 * day)
        repo.setFlag("w6", Flag.Ignored, both, now = noon)
        assertEquals("not one that is due, being learned, a sentence, ignored, or never met", setOf("w1", "w5"), practised(settings = both.copy(newPerDay = 0)))
        // The production card of w3 isn't asked with that direction off, so practising it gives nothing away.
        assertEquals(setOf("w1", "w3", "w5"), practised(settings = toEnglish))
    }

    /** A known word's first card in the other direction is a new card, and practice before it would give its answer away. */
    @Test
    fun practiceLeavesOutTheNewCardsOfToday() = runBlocking {
        for (n in 1..10) started("w$n", Direction.Recognition, last = noon - 2 * day, due = noon + 9 * day)
        val coming = session(null).map { it.entryId }.toSet()
        val known = (1..10).map { "w$it" }.toSet()
        assertTrue(coming.any { it in known })
        val free = practised()
        assertTrue(free.isNotEmpty() && free.none { it in coming })
        assertEquals(known, practised(settings = both.copy(newPerDay = 0)))
    }

    /** One order for the whole day: a session counted in the menu is the one that opens, and practice knows which words come. */
    @Test
    fun randomOrderStaysTheSameAllDay() = runBlocking {
        val random = both.copy(newCardOrder = NewCardOrder.Random)
        for (n in 1..20) started("w$n", Direction.Recognition, last = noon - 2 * day, due = noon + 9 * day)
        val first = session(null, random).map { it.entryId to it.direction }
        assertEquals(first, session(null, random, now = noon + 60 * minute).map { it.entryId to it.direction })
        assertTrue("another order each day", (1..5).map { session(null, random, now = noon + it * day).map { c -> c.entryId } }.distinct().size > 1)
        // Three met words of twenty come today, and up to nine are looked at.
        val free = practised(settings = random)
        assertTrue("$free", free.size >= 8)
        var now = noon
        repeat(6) {
            for (way in listOf(Direction.Production, Direction.Recognition)) assertEquals(session(way, random, now = now).size, repo.sessionSize(random, way, now = now))
            val cards = session(Direction.Production, random, now = now)
            assertTrue("${cards.map { it.entryId }} and $free", cards.none { it.entryId in free })
            for (c in cards) repo.grade(c, Rating.Easy, random, 1_000, now)
            now += minute
        }
    }

    /** Easier words take most of these places. Turned off in Study after the practice, they leave them to the words of the learner's level. */
    @Test
    fun wordsPractisedDontComeOnceEasierWordsAreOff() = runBlocking {
        val a2 = (1..60).map { Entry(id = "h$it", type = EntryType.Word, level = Level.A2, term = "dur$it", en = listOf("hard $it"), rank = it) }
        DeckInstaller(db).install(Deck(id = "topics", version = 1, name = "Topics", license = "CC BY-SA 4.0", topics = listOf(Topic("health", "Health", "Words for health", entries = a2.map { it.id })), entries = a2))
        val mixed = both.copy(startLevel = Level.A2, newPerDay = 15, mixEasierWords = true, easierPerDay = 30, easierFollowsPace = false, topics = setOf("health"))
        for (n in 1..30) started("h$n", Direction.Recognition, last = noon - 2 * day, due = noon + 9 * day)
        val free = practised(settings = mixed)
        assertTrue(free.isNotEmpty())
        val off = mixed.copy(mixEasierWords = false)
        var now = noon
        repeat(8) {
            val cards = session(Direction.Production, off, StudyMode.NewOnly, now)
            assertTrue("${cards.map { it.entryId }} and $free", cards.none { it.entryId in free })
            for (c in cards) repo.grade(c, Rating.Easy, off, 1_000, now)
            now += minute
        }
    }

    /** « week-end » comes while « fin de semaine » is only reviewed, so free practice leaves it to the session. */
    @Test
    fun aWordThatComesBesideTheReviewOfItsPairStaysOutOfPractice() = runBlocking {
        val pair = Entry(id = "w1", type = EntryType.Word, level = Level.A1, term = "mot1", en = listOf("word 1"), rank = 1, synonyms = listOf(Alternative("mot2", card = "w2")))
        db.entries().upsert(listOf(pair.toEntity("frequency", custom = false, noon)))
        for (n in 1..30) started("w$n", Direction.Recognition, last = noon - 2 * day, due = if (n == 2) noon - day else noon + 9 * day)
        assertTrue(session(null).any { it.entryId == "w1" })
        assertTrue(session(null, mode = StudyMode.NewOnly).any { it.entryId == "w1" })
        val free = practised(now = noon)
        assertTrue("$free", free.isNotEmpty() && "w1" !in free)
    }

    /** Over the maximum, the reviews taken decide which new cards wait, so they are the same ones in the count and in the session. */
    @Test
    fun theCountHoldsWithReviewsOverTheMaximum() = runBlocking {
        val s = both.copy(maxReviewsPerDay = 5, pauseNewWhenBehind = false, staggerDirections = false)
        for (n in 1..20) started("w$n", if (n % 2 == 0) Direction.Recognition else Direction.Production)
        for (way in listOf(null, Direction.Recognition, Direction.Production)) {
            val sizes = List(12) { session(way, s).size } + repo.sessionSize(s, way, now = noon)
            assertEquals("$way", 1, sizes.distinct().size)
        }
    }

    /** Reviews over the maximum pause new cards, which a session of new cards alone still has. */
    @Test
    fun practiceLeavesOutPausedNewCardsToo() = runBlocking {
        val busy = both.copy(maxReviewsPerDay = 2)
        for (n in 1..10) started("w$n", Direction.Recognition, last = noon - 2 * day, due = noon + 9 * day)
        for (n in 11..30) for (way in listOf(Direction.Recognition, Direction.Production)) started("w$n", way)
        assertTrue(session(null, busy).none { it.state == CardState.New })
        val alone = session(null, busy, StudyMode.NewOnly).map { it.entryId }
        assertTrue(alone.any { it in (1..10).map { n -> "w$n" } })
        val free = practised(settings = busy)
        assertTrue(free.isNotEmpty() && free.none { it in alone })
    }

    /** After the day's new cards in one direction, the places left go to more of that direction than the whole session had. */
    @Test
    fun wordsPractisedDontComeAfterASessionInOneDirection() = runBlocking {
        for (n in 1..10) started("w$n", Direction.Recognition, last = noon - 2 * day, due = noon + 9 * day)
        val free = practised()
        assertTrue(free.isNotEmpty())
        var now = noon
        repeat(6) {
            val cards = session(Direction.Production, mode = StudyMode.NewOnly, now = now)
            assertTrue("${cards.map { it.entryId }} and $free", cards.none { it.entryId in free })
            for (c in cards) repo.grade(c, Rating.Easy, both, 1_000, now)
            now += minute
        }
        for (c in session(null, mode = StudyMode.NewOnly, now = now)) repo.grade(c, Rating.Easy, both, 1_000, now)
        // None is left today, so every word whose first card comes another day can be practised.
        assertEquals((6..10).map { "w$it" }.toSet(), practised(now = now))
    }

    @Test
    fun practiceWaitsTenMinutesAfterAnAnswer() = runBlocking {
        started("w1", Direction.Recognition)
        started("w1", Direction.Production)
        repo.grade(card("w1", Direction.Recognition), Rating.Good, both, 1_000, noon)
        assertEquals(emptySet<String>(), practised(now = noon + 9 * minute))
        // Its other card is due too, and comes tomorrow.
        assertEquals(setOf("w1"), practised(now = noon + 11 * minute))
        // Missed, it comes back today, so it stays out for longer.
        started("w2", Direction.Recognition)
        repo.grade(card("w2", Direction.Recognition), Rating.Again, both, 1_000, noon)
        assertEquals(setOf("w1"), practised(now = noon + 11 * minute))
    }

    @Test
    fun practiceIsShortAndWritesNothing() = runBlocking {
        for (n in 1..40) started("w$n", Direction.Recognition, due = noon + 9 * day)
        val before = db.cards().touched()
        assertEquals(StudyRepository.PRACTICE_WORDS, practised().size)
        assertEquals(before, db.cards().touched())
    }
}
