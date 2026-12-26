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
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** When fewer new words a day are offered, and what the answer changes. */
class FewerNewTest {
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var stats: StatsRepository

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        settings = SettingsRepository(testSettingsStore())
        settings.update { it.copy(onboarded = true, maxReviewsPerDay = 10, dailyGoal = 5, dayStartHour = farHour()) }
        stats = StatsRepository(db, settings)
        val entries = (1..60).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A2, term = "mot$it", en = listOf("word $it")) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
    }

    @After
    fun tearDown() = db.close()

    private suspend fun due(count: Int) {
        val now = nowMillis()
        for (n in 1..count) {
            val card = db.cards().forEntry("w$n").first { it.direction == Direction.Recognition }
            db.cards().upsert(card.copy(state = CardState.Review, stability = 5.0, difficulty = 5.0, reps = 3, introducedAt = now - 20 * DAY, lastReview = now - 5 * DAY, due = now - DAY))
        }
    }

    /** An answer to a word that isn't due. */
    private suspend fun studied(daysAgo: Int) {
        db.reviews().insert(ReviewEntity(entryId = "w60", direction = Direction.Recognition, reviewedAt = nowMillis() - daysAgo * DAY, rating = 3, stateBefore = CardState.Learning, intervalMinutes = 10, durationMs = 2_000))
    }

    private suspend fun offered(): Int? = stats.today().first().fewerNew

    @Test
    fun halfAreOffered() {
        assertEquals(listOf(4, 8, 15), listOf(8, 15, 30).map(FewerNew::of))
        assertEquals(listOf(1, 2, 2, 30, 500), listOf(2, 3, 4, 60, 1_000).map(FewerNew::of))
        assertNull(FewerNew.of(1))
        assertNull(FewerNew.of(0))
    }

    @Test
    fun theDailyMaximumIsThePointWhereItIsAsked() = runBlocking {
        studied(1)
        studied(0)
        due(10)
        assertNull(offered())
        due(11)
        assertEquals(8, offered())
    }

    @Test
    fun itWaitsForAnAnswerToday() = runBlocking {
        studied(1)
        due(11)
        assertNull(offered())
        studied(0)
        assertEquals(8, offered())
    }

    /** After a few days away it is the days that made the pile, and after a week there are other questions. */
    @Test
    fun reviewsFromDaysAwayAreNoReasonToAsk() = runBlocking {
        due(30)
        studied(0)
        assertNull("the first day of all", offered())
        for (ago in listOf(20, 8, 7, 4, 3)) {
            studied(ago)
            assertNull("$ago", offered())
        }
        studied(2)
        assertEquals(8, offered())
    }

    /** Four days away or more can leave a pile for longer than the first day back. */
    @Test
    fun theDaysAfterTheReturnAreNoReasonEither() = runBlocking {
        due(30)
        for (ago in listOf(0, 1, 2)) studied(ago)
        assertEquals("with no day before them", 8, offered())
        studied(6)
        assertNull("three days without an answer", offered())
        studied(5)
        assertEquals("a weekend without one", 8, offered())
        for (ago in listOf(8, 7, 30)) studied(ago)
        assertEquals("a return a week ago", 8, offered())
    }

    @Test
    fun loweringTheNumberWhileNewWordsArePausedIsAnAnswer() = runBlocking {
        val study = StudyRepository(db)
        studied(1)
        studied(0)
        settings.update { it.withNewPerDay(12) }
        FewerNew.lowered(settings, study)
        assertEquals("nothing is paused yet", emptySet<String>(), settings.current().declinedOffers)
        due(30)
        assertEquals(6, offered())
        settings.update { it.withNewPerDay(10) }
        FewerNew.lowered(settings, study)
        assertNull(offered())
        assertEquals(10, settings.current().newPerDay)
    }

    @Test
    fun duringABreakItIsntAsked() = runBlocking {
        studied(12)
        val last = db.reviews().last(before = nowMillis())!!
        for (ago in 0..7) studied(ago)
        due(30)
        settings.update { it.copy(afterBreak = last) }
        assertNull(offered())
        assertEquals(30, stats.today().first().back?.left)
        settings.update { it.copy(afterBreak = null) }
        assertEquals(8, offered())
    }

    @Test
    fun nothingIsAskedWhereItWouldChangeNothing() = runBlocking {
        studied(1)
        studied(0)
        due(30)
        settings.update { it.copy(newPerDay = 1) }
        assertNull(offered())
        settings.update { it.copy(newPerDay = 15, pauseNewWhenBehind = false) }
        assertNull("new words don't pause by the learner's own choice", offered())
        settings.update { it.copy(pauseNewWhenBehind = true) }
        assertEquals(8, offered())
        // Every word is started.
        for (n in 1..60) db.cards().forEntry("w$n").filter { it.state == CardState.New }.forEach { db.cards().upsert(it.copy(state = CardState.Review, stability = 50.0, due = nowMillis() + 30 * DAY)) }
        assertNull(offered())
    }

    @Test
    fun eitherAnswerIsFinalAndOnlyAYesChangesTheNumber() = runBlocking {
        studied(1)
        studied(0)
        due(30)
        val before = settings.current()
        settings.update { FewerNew.choose(it, perDay = null) }
        assertEquals(before.copy(declinedOffers = setOf("fewer-new")), settings.current())
        assertNull(offered())

        settings.update { before }
        val fewer = offered()
        settings.update { FewerNew.choose(it, fewer) }
        assertEquals(8, settings.current().newPerDay)
        assertNull(offered())
        // As in Settings: easier words follow the number of new ones.
        assertEquals(before.withNewPerDay(8).copy(declinedOffers = setOf("fewer-new")), settings.current())
    }

    private companion object {
        const val DAY = 86_400_000L
    }
}
