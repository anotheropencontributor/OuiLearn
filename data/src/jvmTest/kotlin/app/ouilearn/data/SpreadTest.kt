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
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The reviews of a long break, spread over several days at the learner's word: when that is asked, what a day shows, and how it ends. */
class SpreadTest {
    private lateinit var db: OuiDatabase
    private lateinit var repo: StudyRepository
    private val scope = CoroutineScope(SupervisorJob() + Watched)

    private val hour = farHour()
    private val now = nowMillis()
    private val before = now - 20 * DAY
    private val settings = Settings(onboarded = true, dailyGoal = 5, newPerDay = 4, dayStartHour = hour, routine = Routine(enabled = false))

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        repo = StudyRepository(db)
        val entries = (1..120).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A1, term = "mot$it", en = listOf("word $it")) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
    }

    @After
    fun tearDown() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    /** Back after 20 days with [count] words due. */
    private suspend fun waiting(count: Int) {
        for (n in 1..count) {
            val card = db.cards().forEntry("w$n").first { it.direction == Direction.Recognition }
            db.cards().upsert(card.copy(state = CardState.Review, stability = n * 2.0, difficulty = 5.0, reps = 3, lastReview = now - 30 * DAY, due = now - 10 * DAY - n * 60_000L, introducedAt = now - 60 * DAY))
        }
        answered(before)
    }

    private suspend fun answered(at: Long) = db.reviews().insert(
        ReviewEntity(entryId = "w120", direction = Direction.Recognition, reviewedAt = at, rating = 3, stateBefore = CardState.New, intervalMinutes = 1, durationMs = 1),
    )

    private suspend fun due(settings: Settings, at: Long = now) = repo.observeDue(settings, at).first()

    private suspend fun store(settings: Settings) = SettingsRepository(testSettingsStore()).also { it.update { settings } }

    private suspend fun today(settings: Settings) = StatsRepository(db, store(settings)).today().first()

    private fun spread(perDay: Int = 10) = Spread.choose(settings, before, perDay, now)

    @Test
    fun aPlanHasTheGoalADayOrANinthOfThePile() {
        assertNull("two days' work", Spread.offer(waiting = 74, dailyGoal = 25, most = 200))
        assertEquals(Spread(perDay = 25, days = 8), Spread.offer(waiting = 75, dailyGoal = 25, most = 200))
        assertEquals(Spread(perDay = 75, days = 22), Spread.offer(waiting = 645, dailyGoal = 25, most = 200))
        assertEquals("in fives", Spread(perDay = 25, days = 20), Spread.offer(waiting = 200, dailyGoal = 17, most = 200))
        assertNull("the daily maximum spreads them already", Spread.offer(waiting = 3_000, dailyGoal = 25, most = 200))
        assertNull(Spread.offer(waiting = 0, dailyGoal = 0, most = 200))
    }

    /** The first bar of the next days on Progress is the number on Today, and what today has no room for comes after it. */
    @Test
    fun theNextDaysBeginWithTheReviewsOnToday() = runBlocking {
        suspend fun forecast(settings: Settings) = StatsRepository(db, store(settings)).overview().first().forecast
        waiting(24)
        // The other direction of the first word is due too, and has to wait for a day without it.
        val other = db.cards().forEntry("w1").first { it.direction == Direction.Production }
        db.cards().upsert(other.copy(state = CardState.Review, stability = 5.0, difficulty = 5.0, reps = 3, lastReview = now - 9 * DAY, due = now - DAY, introducedAt = now - 60 * DAY))

        val open = forecast(settings)
        assertEquals(today(settings).dueNow, open.first())
        assertEquals(listOf(24, 1, 0), open.take(3))
        assertEquals("the daily maximum", listOf(10, 10, 5, 0), forecast(settings.copy(maxReviewsPerDay = 10)).take(4))
        assertEquals("spread over the days", listOf(5, 5, 5, 5, 5, 0), forecast(spread(5)).take(6))

        val card = db.cards().forEntry("w1").first { it.direction == Direction.Recognition }
        repo.grade(card, Rating.Easy, settings, 1_000, now)
        assertEquals(today(settings).dueNow, forecast(settings).first())
        assertEquals("the word answered comes back the other way round tomorrow", listOf(23, 1), forecast(settings).take(2))
    }

    @Test
    fun itIsAskedOnceForABreak() = runBlocking {
        waiting(60)
        assertEquals(Spread(perDay = 10, days = 15), today(settings).back!!.askSpread)
        assertEquals(before, today(settings).back!!.from)
        assertNull("said yes", today(spread()).back!!.askSpread)
        val no = Spread.choose(settings, before, perDay = null, now)
        assertNull("said no", today(no).back!!.askSpread)
        assertNull(today(no).back!!.spread)
        assertEquals("all of them stay ready", 60, due(no).count)
        assertNotNull("an answer for an earlier break", today(no.copy(spreadAfter = before - DAY)).back!!.askSpread)
        // Once an answer has followed, the break goes by the one that was noted.
        answered(now - 1_000)
        assertNotNull(today(settings.copy(afterBreak = before)).back!!.askSpread)
        assertNull(today(no.copy(afterBreak = before)).back!!.askSpread)
        assertNull("no break", today(settings).back)
    }

    /** The number Today, the widget, and the reminder show is the number a session holds, before, during, and after the day's part. */
    @Test
    fun aDayShowsItsPartAndTheRestCanBeAskedFor() = runBlocking {
        waiting(60)
        val s = spread().copy(afterBreak = before)
        val first = today(s)
        assertEquals(Offered(10, 0), first.offered)
        assertEquals(listOf(10, 50, 0), listOf(first.dueNow, first.reviewsHeld, first.newAvailable))
        assertEquals(Spread(perDay = 10, days = 13), first.back!!.spread)
        assertTrue("new words wait, whatever the settings say of them", today(s.copy(pauseNewWhenBehind = false, newWaitAfterBreak = false)).newPaused)
        assertTrue(repo.observeBehind(s.copy(pauseNewWhenBehind = false), now).first())
        assertEquals(0, repo.observeNewPerDay(s.copy(newWaitAfterBreak = false), now).first())
        assertEquals("one tap away all the same", 4, first.newAlone)

        val session = repo.buildSession(s, now = now)
        assertEquals(10, session.cards.size)
        assertFalse(session.inBatches)
        val untouched = (1..60).map { "w$it" }.toSet() - session.cards.map { it.entryId }.toSet()
        val held = untouched.associateWith { db.cards().forEntry(it) }
        session.cards.forEach { repo.grade(it, Rating.Good, s, 1_000, now) }
        val done = today(s)
        assertEquals(listOf(0, 50), listOf(done.dueNow, done.reviewsHeld))
        assertEquals("the same number all day", first.back!!.spread, done.back!!.spread)
        assertEquals(Extra(reviews = 20), done.more())
        assertEquals(20, repo.buildSession(s, now = now, extra = done.more()).cards.size)
        assertEquals("the cards held back are as they were", held, untouched.associateWith { db.cards().forEntry(it) })

        assertEquals("the next day has as many", 10, due(s, now + DAY).count)
        assertEquals("and so has one after a week without study", 10, due(s, now + 6 * DAY).count)
        assertEquals("stopped, all are ready", 50, due(Spread.choose(s, before, null, now)).count)
        assertEquals("a goal raised since", 12, due(s.copy(dailyGoal = 12), now + DAY).count)
        assertEquals("a lower maximum", 3, due(s.copy(maxReviewsPerDay = 3), now + DAY).count)
    }

    @Test
    fun itEndsWhenWhatWaitsFitsInADay() = runBlocking {
        waiting(16)
        val store = store(spread())
        BreakTracker(repo, store, scope)
        withTimeout(30_000) { store.settings.first { it.afterBreak == before } }
        assertEquals("noting the break keeps what was chosen for it", 10, store.current().spreadPerDay)
        repo.buildQueue(store.current(), now = now).take(5).forEach { repo.grade(it, Rating.Easy, store.current(), 1_000, now) }
        Watched.quiet()
        assertEquals("still on the day it began", 5, due(store.current()).count)
        scope.coroutineContext.job.children.forEach { it.cancelAndJoin() }

        // Eleven are left the next day, one too many. With ten the spread is over.
        assertEquals(listOf(10, 1), due(store.current(), now + DAY).let { listOf(it.count, it.held) })
        val last = repo.buildQueue(store.current(), now = now).first()
        db.cards().upsert(last.copy(due = now + 30 * DAY))
        val over = due(store.current(), now + DAY)
        assertFalse(over.onBreak || over.behind)
        assertEquals(10, over.count)
        BreakTracker(repo, store, scope, clock = { now + DAY })
        withTimeout(30_000) { store.settings.first { it.afterBreak == null } }
        assertNull(store.current().spreadAfter)
        assertNull(store.current().spreadPerDay)
    }

    /** Away again before the pile is down: that break asks anew, and the old answer goes with the first card after it. */
    @Test
    fun anotherBreakIsAskedAboutAnew() = runBlocking {
        waiting(60)
        answered(now - 12 * DAY)
        val s = spread().copy(afterBreak = before)
        assertNull(due(s).spread)
        assertEquals(now - 12 * DAY, today(s).back!!.from)
        assertNotNull(today(s).back!!.askSpread)
        val store = store(Spread.choose(s, now - 12 * DAY, 15, now))
        BreakTracker(repo, store, scope)
        Watched.quiet()
        assertEquals(15, due(store.current()).spread)
        repo.grade(repo.buildQueue(store.current(), now = now).first(), Rating.Good, store.current(), 1_000, now)
        withTimeout(30_000) { store.settings.first { it.afterBreak == now - 12 * DAY } }
        assertEquals(15, due(store.current()).spread)
    }

    @Test
    fun whatIsStoredStaysInRange() {
        assertEquals(1, settings.copy(spreadPerDay = -4).sanitized().spreadPerDay)
        assertNull(settings.sanitized().spreadPerDay)
    }

    private companion object {
        const val DAY = 86_400_000L
    }
}
