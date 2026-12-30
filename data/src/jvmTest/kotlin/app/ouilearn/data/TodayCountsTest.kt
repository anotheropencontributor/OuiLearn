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
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.OuiDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Today's new cards, which stop being counted once the number can't change what Today offers. */
class TodayCountsTest {
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var stats: StatsRepository

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        settings = SettingsRepository(testSettingsStore())
        settings.update { it.copy(onboarded = true, newPerDay = 10, dayStartHour = farHour()) }
        stats = StatsRepository(db, settings)
        val entries = (1..60).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A2, term = "mot$it", en = listOf("word $it")) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
    }

    @After
    fun tearDown() = db.close()

    private suspend fun introduce(count: Int) {
        val now = nowMillis()
        (1..count).forEach { n ->
            db.cards().upsert(db.cards().forEntry("w$n").first { it.direction == Direction.Recognition }.copy(introducedAt = now, state = app.ouilearn.core.srs.CardState.Learning, lastReview = now, due = now + 600_000))
        }
    }

    @Test
    fun manyNewWordsGiveTheDaysAllowanceAndOneBatchMore() = runBlocking {
        val start = stats.today().first()
        assertEquals(10, start.newAvailable)
        assertEquals(StudyRepository.MORE_NEW, start.newBeyond)
        assertEquals(Extra(), start.more())

        introduce(10)
        val done = stats.today().first()
        assertEquals(0, done.newAvailable)
        assertEquals(10, done.newToday)
        // Counted up to the day's allowance and one batch, whatever is left of today's.
        assertEquals(10 + StudyRepository.MORE_NEW, done.newBeyond)
        assertEquals(Extra(fresh = StudyRepository.MORE_NEW), done.copy(dueNow = 0, waiting = 0).more())
    }

    @Test
    fun fewNewWordsAreCountedExactly() = runBlocking {
        settings.update { it.copy(newPerDay = 100) }
        val today = stats.today().first()
        assertEquals(60, today.newAvailable)
        assertEquals(0, today.newBeyond)

        settings.update { it.copy(newPerDay = 57) }
        assertEquals(57, stats.today().first().newAvailable)
        assertEquals(3, stats.today().first().newBeyond)
    }

    /** A session gives a word one card a day, so with its review due, its new card waits for another day. */
    @Test
    fun wordsToReviewArentAmongTheNewCardsToo() = runBlocking {
        settings.update { it.copy(newPerDay = 100) }
        val now = nowMillis()
        val day = 86_400_000L
        val before = now - 3 * day
        db.cards().upsertAll(
            (1..55).map { n ->
                db.cards().forEntry("w$n").first { it.direction == Direction.Recognition }
                    .copy(state = CardState.Review, introducedAt = before, lastReview = before, due = now - day, reps = 2, stability = 2.0, difficulty = 5.0)
            },
        )
        val today = stats.today().first()
        val session = StudyRepository(db).buildSession(settings.current())
        assertEquals(55, session.cards.count { it.state == CardState.Review })
        assertEquals(session.cards.count { it.state == CardState.New }, today.newAvailable)
        assertEquals(5, today.newAvailable)
        assertEquals(0, today.newBeyond)
        // New cards alone can have them, and so can tomorrow.
        assertEquals(60, today.newAlone)
        assertEquals(60, StudyRepository(db).buildSession(settings.current(), mode = StudyMode.NewOnly).cards.size)
        assertEquals(60, today.newLeft)

        // Those that the daily maximum holds back aren't in the session, and their new cards are.
        settings.update { it.copy(maxReviewsPerDay = 20, pauseNewWhenBehind = false) }
        val held = StudyRepository(db).buildSession(settings.current()).cards
        assertEquals(40, held.count { it.state == CardState.New })
        assertEquals(40, stats.today().first().newAvailable)

        // With few new cards a day, the count has to go past the reviews that the session does hold.
        settings.update { it.copy(newPerDay = 15) }
        val few = StudyRepository(db).buildSession(settings.current()).cards
        assertEquals(15, few.count { it.state == CardState.New })
        val some = stats.today().first()
        assertEquals(listOf(15, StudyRepository.MORE_NEW), listOf(some.newAvailable, some.newBeyond))
    }

    /** With reviews held back, the count goes by all new cards less the session's reviews. Words in their steps are in neither. */
    @Test
    fun wordsInTheirStepsTakeNoNewCardFromTheCount() = runBlocking {
        settings.update { it.copy(newPerDay = 100, maxReviewsPerDay = 5, pauseNewWhenBehind = false) }
        val now = nowMillis()
        val before = now - 3 * 86_400_000L
        db.cards().upsertAll(
            (1..60).map { n ->
                db.cards().forEntry("w$n").first { it.direction == Direction.Recognition }
                    .copy(state = if (n <= 20) CardState.Learning else CardState.Review, introducedAt = before, lastReview = before, due = before + 600_000, reps = 2, stability = 2.0, difficulty = 5.0)
            },
        )
        val session = StudyRepository(db).buildSession(settings.current()).cards
        assertEquals(35, session.count { it.state == CardState.New })
        assertEquals(35, stats.today().first().newAvailable)
    }

    /**
     * Once every card in the learner's levels has been started, Today says so instead of promising
     * new cards tomorrow. A card held back only for today, as a word's second direction is, still
     * counts as left.
     */
    @Test
    fun aLearnerWhoStartedEveryCardInTheirLevelsHasNoneLeft() = runBlocking {
        assertEquals(false, stats.today().first().newNoneLeft)

        // Every word's first direction started today: the second ones wait for tomorrow, but are left.
        introduce(60)
        val waiting = stats.today().first()
        assertEquals(0, waiting.newAvailable)
        assertEquals(false, waiting.newNoneLeft)

        // A level with no words at all in it.
        settings.update { it.copy(levels = setOf(Level.A1)) }
        assertEquals(true, stats.today().first().newNoneLeft)

        // Back to the words' level, with both directions of every one started.
        settings.update { it.copy(levels = setOf(Level.A2)) }
        val now = nowMillis()
        db.cards().upsertAll(db.cards().all().map { it.copy(introducedAt = now, state = app.ouilearn.core.srs.CardState.Learning, lastReview = now, due = now + 600_000) })
        assertEquals(true, stats.today().first().newNoneLeft)
    }

    @Test
    fun aRoutineAsksForNoMoreNewWordsThanAreLeft() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val progress = testProgress(db)
        try {
            settings.update { it.copy(routine = Routine(items = listOf(RoutineItem(RoutineKind.NewWords)))) }
            val tracker = RoutineTracker(db, settings, progress.activity, progress.lessons, scope)
            fun target(t: RoutineToday?) = t?.status?.items?.single()?.item?.target
            assertEquals(10, target(withTimeout(30_000) { tracker.today.first { it != null } }))

            // Every word but three started on an earlier day: today can give three.
            val yesterday = nowMillis() - 86_400_000L
            db.cards().upsertAll(
                db.cards().all().filter { it.entryId !in setOf("w58", "w59", "w60") }
                    .map { it.copy(introducedAt = yesterday, state = CardState.Review, lastReview = yesterday, due = yesterday + 5 * 86_400_000L) },
            )
            val three = withTimeout(30_000) { tracker.today.first { target(it) == 3 } }!!
            assertFalse(three.status.complete)

            // Started: nothing is left today, and the routine is done.
            val now = nowMillis()
            db.cards().upsertAll(
                db.cards().all().filter { it.state == CardState.New && it.direction == Direction.Recognition }
                    .map { it.copy(introducedAt = now, state = CardState.Learning, lastReview = now, due = now + 600_000) },
            )
            assertTrue(withTimeout(30_000) { tracker.today.first { it?.status?.complete == true } }!!.status.complete)
        } finally {
            // Before the database closes, so no query of the tracker's is still running, nor a save it asked for.
            scope.coroutineContext.job.cancelAndJoin()
            progress.flush()
        }
    }
}
