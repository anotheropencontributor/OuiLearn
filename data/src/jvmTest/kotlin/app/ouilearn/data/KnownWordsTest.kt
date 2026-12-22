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
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.EntryRow
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.WordCounts
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Which words count as known, and which have only been started. */
class KnownWordsTest {
    private lateinit var db: OuiDatabase
    private lateinit var deck: DeckRepository
    private lateinit var study: StudyRepository
    private val settings = Settings(levels = Level.entries.toSet(), newPerDay = 4)
    private val scope = StudyScope(settings)
    private val start = 1_750_000_000_000L

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        deck = DeckRepository(db, SettingsRepository(testSettingsStore()), ContentRepository(SourceAssets()))
        study = StudyRepository(db)
        val words = (1..WORDS).map { word("w$it", if (it % 2 == 0) Level.A2 else Level.A1) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = words))
    }

    @After
    fun tearDown() = db.close()

    private fun word(id: String, level: Level = Level.A1, region: Region = Region.All) =
        Entry(id = id, type = EntryType.Word, level = level, term = "mot$id", en = listOf("word $id"), region = region)

    private suspend fun row(id: String): EntryRow = db.entries().observeRows().first().single { it.id == id }

    /** Browse's rows, the query for some words, and Progress's totals must all say the same, and a word's page must show its mark. */
    private suspend fun known(): Set<String> {
        val rows = db.entries().observeRows().first()
        val known = rows.filter { it.known }.mapTo(HashSet()) { it.id }
        assertEquals(known, deck.knownAmong(rows.map { it.id }))
        val cards = db.cards().all().groupBy { it.entryId }
        for (row in rows) {
            assertEquals(row.id, row.flagRank, cards.getValue(row.id).mark().ordinal)
            assertEquals(row.id, row.known, cards.getValue(row.id).known())
        }
        assertEquals(known.size, db.cards().observeLevelProgress(scope).first().sumOf { it.known })
        assertTrue(deck.observeStartedIds().first().containsAll(known - ignored()))
        return known
    }

    private suspend fun ignored() = db.cards().touched().filter { it.flag == Flag.Ignored }.map { it.entryId }.toSet()

    private suspend fun answer(id: String, rating: Rating, at: Long, direction: Direction = Direction.Recognition) =
        study.grade(study.cards(id).single { it.direction == direction }, rating, settings, 1_000, at).first

    @Test
    fun aWordIsKnownOnceOneCardIsPastItsFirstSteps() = runBlocking {
        answer("w1", Rating.Good, start)
        assertEquals(CardState.Learning, study.cards("w1").single { it.direction == Direction.Recognition }.state)
        assertEquals(emptySet<String>(), known())
        assertEquals(setOf("w1"), deck.startedAmong(listOf("w1", "w2")))
        assertEquals(1, db.cards().observeLevelProgress(scope).first().single { it.level == "A1" }.learning)

        answer("w1", Rating.Easy, start + HOUR)
        assertEquals(setOf("w1"), known())
        // The other direction starting its own steps, or the card being forgotten, takes nothing away.
        answer("w1", Rating.Again, start + 5 * DAY, Direction.Production)
        assertEquals(setOf("w1"), known())
        assertEquals(CardState.Relearning, answer("w1", Rating.Again, start + 10 * DAY).state)
        assertEquals(setOf("w1"), known())

        study.reset("w1")
        assertEquals(emptySet<String>(), known())
        assertEquals(emptySet<String>(), deck.startedAmong(listOf("w1")))
    }

    @Test
    fun marksDecideBeforeAnswersDo() = runBlocking {
        answer("w1", Rating.Easy, start)
        answer("w2", Rating.Easy, start)
        study.setFlag("w3", Flag.Mastered, settings, start)
        study.setFlag("w4", Flag.Shaky, settings, start)
        study.setFlag("w5", Flag.Ignored, settings, start)
        assertEquals(setOf("w1", "w2", "w3"), known())
        // Words sorted as Not sure go straight to reviews: started, and still not known.
        assertEquals(setOf("w1", "w2", "w3", "w4"), deck.startedAmong((1..6).map { "w$it" }))

        study.setFlag("w1", Flag.Shaky, settings, start + DAY)
        study.setFlag("w2", Flag.Ignored, settings, start + DAY)
        assertEquals(setOf("w3"), known())
        study.setFlag("w2", Flag.None, settings, start + DAY)
        assertEquals(setOf("w2", "w3"), known())
        with(db.cards().observeLevelProgress(scope).first()) {
            assertEquals(1, sumOf { it.learned })
            assertEquals(1, sumOf { it.marked })
        }
    }

    /** A learner who studies one direction never answers the other card, so its mark would never go. */
    @Test
    fun aNotSureWordIsKnownOnceTheDirectionStudiedSettles() = runBlocking {
        study.setFlag("w1", Flag.Shaky, settings, start)
        var at = start
        var reviews = 0
        while (study.cards("w1").single { it.direction == Direction.Recognition }.flag == Flag.Shaky) {
            assertEquals(emptySet<String>(), known())
            at = maxOf(at + DAY, study.cards("w1").single { it.direction == Direction.Recognition }.due)
            answer("w1", Rating.Good, at)
            assertTrue("still Not sure after ${++reviews} good answers", reviews < 10)
        }
        assertEquals(Flag.Shaky, study.cards("w1").single { it.direction == Direction.Production }.flag)
        assertEquals(setOf("w1"), known())
        // Going on to the other direction takes nothing away, though its card still has the mark.
        assertEquals(Flag.Shaky, answer("w1", Rating.Again, at + HOUR, Direction.Production).flag)
        assertEquals(setOf("w1"), known())
        // The learner can say again that they aren't sure.
        study.setFlag("w1", Flag.Shaky, settings, at + DAY)
        assertEquals(emptySet<String>(), known())
    }

    /** Both cards were answered, and then the learner chose to study only one direction. */
    @Test
    fun aNotSureWordIsKnownWhenOneDirectionIsNoLongerStudied() = runBlocking {
        for (direction in listOf(Direction.Recognition, Direction.Production)) answer("w1", Rating.Easy, start, direction)
        assertEquals(setOf("w1"), known())
        study.setFlag("w1", Flag.Shaky, settings, start + DAY)
        assertEquals(emptySet<String>(), known())
        assertEquals(1, db.cards().observeLevelProgress(scope).first().sumOf { it.unsure })
        var at = start + DAY
        repeat(10) {
            val card = study.cards("w1").single { it.direction == Direction.Recognition }
            at = maxOf(at + DAY, card.due)
            if (card.flag == Flag.Shaky) answer("w1", Rating.Good, at)
        }
        assertEquals(setOf("w1"), known())
        assertEquals(0, db.cards().observeLevelProgress(scope).first().sumOf { it.unsure })
    }

    /** A mark puts a new word in review at once, and taking the mark off doesn't mean it was learned. */
    @Test
    fun aMarkTakenOffANewWordDoesNotMakeItKnown() = runBlocking {
        for ((id, mark) in listOf("w1" to Flag.Mastered, "w2" to Flag.Shaky)) {
            study.setFlag(id, mark, settings, start)
            study.setFlag(id, Flag.None, settings, start + HOUR)
        }
        assertEquals(emptySet<String>(), known())
        assertEquals(setOf("w1", "w2"), deck.startedAmong(listOf("w1", "w2")))
        assertEquals(2, db.cards().observeLevelProgress(scope).first().sumOf { it.learning })
        answer("w1", Rating.Good, start + 3 * DAY)
        assertEquals(setOf("w1"), known())
        assertEquals(emptyMap<String, Long>(), learned(0, 10))
    }

    @Test
    fun wordsFromOutsideTheListsCountOnceStarted() = runBlocking {
        val extra = listOf(word("quebec", region = Region.Quebec), word("france", region = Region.France))
        DeckInstaller(db).install(Deck(id = "topics", version = 1, name = "Topics", license = "CC BY-SA 4.0", entries = extra))
        val before = db.cards().observeLevelProgress(scope).first().sumOf { it.total }
        assertEquals(WORDS, before)
        answer("quebec", Rating.Easy, start)
        assertEquals(setOf("quebec"), known())
        assertEquals(WORDS + 1, db.cards().observeLevelProgress(scope).first().sumOf { it.total })
        // The offer to move up a level still goes by the level's own list.
        assertEquals(0, db.cards().levelStarted(scope, "A1").started)
        assertEquals(WORDS / 2, db.cards().levelStarted(scope, "A1").total)
    }

    /** Browse's four counts, with the sentences and ending rules its lists leave out. */
    @Test
    fun browseCountsTheWordsItsListsShow() = runBlocking {
        val sentence = Entry(id = "s1", type = EntryType.Sentence, level = Level.A1, term = "Il fait beau.", en = listOf("The weather is nice."))
        DeckInstaller(db).install(Deck(id = "lessons", version = 1, name = "Lessons", license = "CC BY-SA 4.0", entries = listOf(sentence)))
        suspend fun counts() = StatsRepository(db, SettingsRepository(testSettingsStore())).wordCounts().first()
        assertEquals(WordCounts(learning = 0, known = 0, unsure = 0, own = 0), counts())

        answer("w1", Rating.Good, start)
        answer("w2", Rating.Easy, start)
        answer("s1", Rating.Easy, start)
        study.setFlag("w3", Flag.Mastered, settings, start)
        study.setFlag("w4", Flag.Shaky, settings, start)
        study.setFlag("w5", Flag.Ignored, settings, start)
        assertEquals(WordCounts(learning = 1, known = 2, unsure = 1, own = 0), counts())

        val own = deck.own.save(word("").copy(term = "bidule"))
        val rule = deck.own.save(word("").copy(id = DeckRepository.endingRuleId("ence"), term = "-ence"))
        assertEquals(WordCounts(learning = 1, known = 2, unsure = 1, own = 2), counts())
        answer(rule, Rating.Easy, start)
        assertEquals(WordCounts(learning = 1, known = 2, unsure = 1, own = 2), counts())
        answer(own, Rating.Easy, start)
        assertEquals(WordCounts(learning = 1, known = 3, unsure = 1, own = 2), counts())
        assertEquals("as on Progress", counts().known, db.cards().observeLevelProgress(scope).first().sumOf { it.known })
    }

    /** The words learned on study days [from] to [to] after [start], as the page and the picture of progress get them. */
    private suspend fun learned(from: Long, to: Long): Map<String, Long> {
        val stats = StatsRepository(db, SettingsRepository(testSettingsStore()))
        val first = StudyDay(settings.dayStartHour).date(start)
        fun date(day: Long) = first.plus(day.toInt(), DateTimeUnit.DAY)
        return stats.learned(date(from), date(to)).first().associate { it.id to it.day.toEpochDays() - first.toEpochDays() }
    }

    @Test
    fun aWordIsLearnedOnTheDayItsFirstCardGotPastItsFirstSteps() = runBlocking {
        val week = start + 100 * DAY
        suspend fun lately() = learned(100, 106)
        // Known before the week, then forgotten in it, and one answered well both times.
        answer("w1", Rating.Easy, start)
        answer("w1", Rating.Again, week + DAY)
        answer("w2", Rating.Easy, start)
        answer("w2", Rating.Good, week + DAY)
        assertEquals(emptyMap<String, Long>(), lately())
        // Started before the week and learned in it, and one learned at its first answer.
        answer("w3", Rating.Good, week - DAY)
        answer("w3", Rating.Easy, week + HOUR)
        answer("w4", Rating.Easy, week + 2 * DAY)
        assertEquals(mapOf("w3" to 100L, "w4" to 102L), lately())
        // Answers after that, or in the other direction, don't move the day.
        answer("w3", Rating.Good, week + 9 * DAY)
        answer("w2", Rating.Easy, week + 2 * DAY, Direction.Production)
        assertEquals(mapOf("w3" to 100L, "w4" to 102L), lately())
        assertEquals(emptyMap<String, Long>(), learned(107, 120))
        assertEquals(mapOf("w1" to 0L, "w2" to 0L, "w3" to 100L, "w4" to 102L), learned(0, 200))
        // Marks have no date, and neither has the end of one.
        study.setFlag("w5", Flag.Mastered, settings, week + HOUR)
        study.setFlag("w6", Flag.Shaky, settings, week + HOUR)
        answer("w6", Rating.Easy, week + 3 * DAY)
        assertEquals(setOf("w3", "w4"), lately().keys)
        // Out while it is marked or new again, back on its own day once the mark is gone.
        study.setFlag("w4", Flag.Ignored, settings, week + 3 * DAY)
        assertEquals(setOf("w3"), lately().keys)
        study.setFlag("w4", Flag.None, settings, week + 3 * DAY)
        assertEquals(mapOf("w3" to 100L, "w4" to 102L), lately())
        study.reset("w3")
        assertEquals(setOf("w4"), lately().keys)
        // Learned again from the start, it belongs to that day and no longer to the first.
        answer("w3", Rating.Good, week + 20 * DAY)
        assertEquals(mapOf("w4" to 102L), learned(100, 200))
        answer("w3", Rating.Easy, week + 21 * DAY)
        assertEquals(mapOf("w4" to 102L, "w3" to 121L), learned(100, 200))
    }

    /** Sorted as Not sure in the directions there were, a word was past its first steps before listening came. */
    @Test
    fun aListeningCardAddedLaterDoesNotDateASortedWord() = runBlocking {
        study.setFlag("w1", Flag.Shaky, settings, start)
        answer("w1", Rating.Easy, start + 2 * DAY)
        answer("w2", Rating.Easy, start + 2 * DAY)
        study.addListeningCards()
        for (id in listOf("w1", "w2")) answer(id, Rating.Easy, start + 50 * DAY, Direction.Listening)
        // The mark goes card by card as each settles, which would take more reviews than this needs.
        for (card in db.cards().forEntry("w1")) db.cards().upsert(card.copy(flag = Flag.None))
        assertEquals(setOf("w1", "w2"), known())
        assertEquals(mapOf("w2" to 2L), learned(0, 100))
    }

    /**
     * Seven months with a break of three, sorted words, forgotten ones, marks, and resets. The days the
     * words were learned must be the ones a learner who wrote them down would have.
     */
    @Test
    fun aLongHistoryAddsUp() = runBlocking {
        val random = Random(7)
        val learnedOn = HashMap<String, Long>()
        // Marks and resets leave no date, or only a trace of one, so these words aren't compared.
        val touched = HashSet<String>()
        fun word() = "w${random.nextInt(1, WORDS)}".also { touched += it }
        study.setFlagAll((1..12).map { "w$it" }.onEach { touched += it }, Flag.Shaky, settings, start)
        study.setFlagAll((13..20).map { "w$it" }.onEach { touched += it }, Flag.Mastered, settings, start)
        var before = known()
        var forgotten = 0
        for (day in (0L..70L) + (160L..210L)) {
            val morning = start + day * DAY
            for (card in study.buildSession(settings, now = morning).cards.take(15)) {
                val rating = when (random.nextInt(10)) { 0, 1 -> Rating.Again; 2 -> Rating.Hard; in 3..7 -> Rating.Good; else -> Rating.Easy }
                val after = study.grade(card, rating, settings, 1_000, morning + random.nextLong(HOUR)).first
                if (after.state == CardState.Relearning) forgotten++
                if (after.state == CardState.Learning) study.grade(after, Rating.Easy, settings, 1_000, morning + 2 * HOUR)
            }
            when (day % 30) {
                5L -> study.setFlag(word(), Flag.Mastered, settings, morning + 3 * HOUR)
                15L -> study.setFlag(word(), Flag.Ignored, settings, morning + 3 * HOUR)
                25L -> study.reset(word())
            }
            val now = known()
            for (id in now - before) learnedOn[id] = day
            before = now
            if (day % 7 == 0L) {
                fun expected(from: Long) = learnedOn.filter { (id, on) -> on in from..day && id !in touched }
                for (from in listOf(day - 6, day - 29, 0L)) assertEquals("days $from to $day", expected(from), learned(from, day) - touched)
            }
        }
        assertTrue("$forgotten forgotten", forgotten > 10)
        assertTrue("${before.size} known", before.size > WORDS / 2)
        assertFalse(row("w1").newCards == 2)
    }

    private companion object {
        const val WORDS = 120
        const val HOUR = 3_600_000L
        const val DAY = 24 * HOUR
    }
}
