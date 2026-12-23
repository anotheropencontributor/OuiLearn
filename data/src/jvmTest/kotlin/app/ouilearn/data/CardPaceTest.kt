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
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.AnswerTime
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.OuiDatabase
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** How long Today says the cards take, and what it knows of the days before. */
class CardPaceTest {
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository

    @Before
    fun setUp() {
        db = memoryDatabase()
        settings = SettingsRepository(testSettingsStore())
    }

    @After
    fun tearDown() = db.close()

    private val day = StudyDay(4)

    private fun answer(on: Int, entry: String, seconds: Int, state: String = "Review") =
        AnswerTime(entry, Direction.Recognition, day.start(1_700_000_000_000) + on * DAY_MS + 3_600_000, state, seconds * 1_000L)

    @Test
    fun aGuessNeedsThreeDays() {
        val two = listOf(answer(0, "a", 5), answer(1, "a", 5), answer(1, "b", 5))
        assertNull(CardPace.of(two, day))
        // A card brought in from another app has no time, and says nothing.
        assertNull(CardPace.of(two + answer(2, "a", 0), day))
        assertNotNull(CardPace.of(two + answer(2, "a", 5), day))
    }

    @Test
    fun newCardsCountWithAllTheirStepsOfTheDay() {
        val answers = (0..2).flatMap { on ->
            listOf(
                answer(on, "known$on", 6),
                answer(on, "new$on", 10, "New"), answer(on, "new$on", 8, "Learning"), answer(on, "new$on", 2, "Learning"),
            )
        }
        assertEquals(CardPace(review = 6_000, fresh = 20_000), CardPace.of(answers, day))
    }

    @Test
    fun oneLongPauseChangesNothing() {
        val answers = (0..4).map { answer(it, "card$it", if (it == 2) 600 else 6) }
        assertEquals(6_000L, CardPace.of(answers, day)?.review)
        // With no new card yet, one is taken to be as long as a review.
        assertEquals(6_000L, CardPace.of(answers, day)?.fresh)
    }

    @Test
    fun minutesAreRoundedAsTheyGrow() {
        val pace = CardPace(review = 10_000, fresh = 30_000)
        assertEquals(1, pace.minutes(1, 0))
        assertEquals(7, pace.minutes(24, 6))
        assertEquals(10, pace.minutes(66, 0))
        assertEquals(15, pace.minutes(60, 10))
    }

    @Test
    fun theDaysBeforeTodayAreTheOnesThatCount() = runBlocking {
        settings.update { it.copy(onboarded = true, newPerDay = 2, dayStartHour = farHour()) }
        val stats = StatsRepository(db, settings)
        val entries = (1..40).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A1, term = "mot$it", en = listOf("word $it")) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
        val study = StudyRepository(db)
        val now = nowMillis()
        val s = settings.current()

        suspend fun studyOn(daysAgo: Int) = study.buildQueue(s, now = now - daysAgo * DAY_MS).take(2).forEach { study.grade(it, Rating.Good, s, 6_000, now - daysAgo * DAY_MS) }
        studyOn(0)
        assertEquals(0, stats.daysStudiedBefore().first())
        assertNull(stats.pace().first())
        for (ago in 3 downTo 1) studyOn(ago)
        assertEquals(3, stats.daysStudiedBefore().first())
        assertEquals(6_000L, stats.pace().first()?.fresh)
    }

    /** A page collects these on the main thread, and with a long history they take longer than a frame. */
    @Test
    fun theNumbersAreWorkedOutAwayFromThePage() = runBlocking {
        val used = AtomicInteger()
        val away = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                used.incrementAndGet()
                Dispatchers.Default.dispatch(context, block)
            }
        }
        val stats = StatsRepository(db, settings, away)
        for ((name, numbers) in listOf("today" to stats.today(), "pace" to stats.pace(), "overview" to stats.overview())) {
            used.set(0)
            numbers.first()
            assertTrue(name, used.get() > 0)
        }
    }

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
