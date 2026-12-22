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

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.ReminderSchedule.Says
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import java.io.File
import java.time.LocalTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A learner back from a break: when it starts and ends, what they are offered, and that nothing changes for anyone else. */
class AfterBreakTest {
    private lateinit var db: OuiDatabase
    private lateinit var repo: StudyRepository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The study day starts twelve hours from now, so no test crosses into the next one. */
    private val hour = (LocalTime.now().hour + 12) % 24
    private val now = nowMillis()
    private val settings = Settings(onboarded = true, dailyGoal = GOAL, newPerDay = 4, dayStartHour = hour, routine = Routine(enabled = false))

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        repo = StudyRepository(db)
        val entries = (1..80).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A1, term = "mot$it", en = listOf("word $it")) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
    }

    @After
    fun tearDown() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    /** The words w1 to w[count] in review and due, the ones with the higher number better remembered. */
    private suspend fun waiting(count: Int, from: Int = 1) {
        for (n in from until from + count) {
            db.cards().upsert(
                card(n).copy(state = CardState.Review, stability = n * 2.0, difficulty = 5.0, reps = 3, lastReview = now - 20 * DAY, due = now - 10 * DAY - n * 60_000L, introducedAt = now - 60 * DAY),
            )
        }
    }

    private suspend fun card(n: Int): CardEntity = db.cards().forEntry("w$n").first { it.direction == Direction.Recognition }

    private suspend fun answered(at: Long, word: String = "w80") = db.reviews().insert(
        ReviewEntity(entryId = word, direction = Direction.Recognition, reviewedAt = at, rating = 3, stateBefore = CardState.Review, intervalMinutes = 1, durationMs = 1),
    )

    private suspend fun due(settings: Settings = this.settings, at: Long = now) = repo.observeDue(settings, at).first()

    private suspend fun store(settings: Settings = this.settings) = SettingsRepository(testSettingsStore()).also { it.update { settings } }

    @Test
    fun aWeekWithoutAnAnswerAndMoreThanTwiceTheGoalIsABreak() = runBlocking {
        waiting(2 * GOAL + 1)
        assertFalse("nobody comes back who never studied", due().onBreak)
        answered(now - 8 * DAY)
        assertTrue(due().onBreak)
        assertTrue(due().away)
        assertFalse("twice the goal is still a day or two's work", due(settings.copy(dailyGoal = GOAL + 1)).onBreak)
        answered(now - 7 * DAY)
        assertFalse("someone who studies once a week", due().onBreak)
        assertTrue("one more day without an answer", due(at = now + DAY).onBreak)
    }

    /** One held back by the daily maximum waits as well, and an answer dated ahead by a wrong clock doesn't count. */
    @Test
    fun theDailyMaximumAndAWrongClockHideNoBreak() = runBlocking {
        waiting(2 * GOAL + 1)
        answered(now - 8 * DAY)
        answered(now + 3 * DAY)
        val due = due(settings.copy(maxReviewsPerDay = 3))
        assertEquals(listOf(3, 2 * GOAL - 2, 2 * GOAL + 1), listOf(due.count, due.held, due.waiting))
        assertTrue(due.onBreak)
    }

    @Test
    fun onceNotedItLastsUntilTheGoalIsLeft() = runBlocking {
        waiting(GOAL + 1)
        answered(now - 60_000)
        assertFalse(due().onBreak)
        val noted = settings.copy(afterBreak = now - 9 * DAY)
        assertTrue(due(noted).onBreak)
        assertFalse(due(noted).away)
        assertTrue("across midnight", due(noted, at = now + DAY).onBreak)
        assertFalse(due(noted.copy(dailyGoal = GOAL + 1)).onBreak)
    }

    /** Study days count, by the hour they start at: an answer at two at night belongs to the day before. */
    @Test
    fun theDaysAreStudyDays() = runBlocking {
        waiting(2 * GOAL + 1)
        val midnight = StudyDay(0)
        val noon = midnight.start(now) + 12 * HOUR
        answered(StudyDay(0).start(noon - 7 * DAY) + 2 * HOUR)
        assertFalse(due(settings.copy(dayStartHour = 0), at = noon).onBreak)
        assertTrue(due(settings.copy(dayStartHour = 4), at = noon).onBreak)
        // One in the morning is still the day before.
        val early = midnight.start(noon) + HOUR
        assertFalse(due(settings.copy(dayStartHour = 4), at = early).onBreak)
    }

    @Test
    fun theLikeliestToBeRememberedComeFirst() = runBlocking {
        waiting(60)
        answered(now - 9 * DAY)
        val order = repo.buildQueue(settings, now = now, mode = StudyMode.ReviewsOnly).map { it.entryId }
        assertEquals((60 downTo 1).map { "w$it" }, order)
        // The daily maximum holds, and keeps the likeliest rather than the ones due longest.
        val limited = repo.buildQueue(settings.copy(maxReviewsPerDay = 8), now = now, mode = StudyMode.ReviewsOnly).map { it.entryId }
        assertEquals((60 downTo 53).map { "w$it" }, limited)
        // And counts what was answered today, whatever the batch.
        repeat(3) { answered(now - 1_000 - it) }
        assertEquals(5, repo.buildQueue(settings.copy(maxReviewsPerDay = 8, afterBreak = now - 9 * DAY), now = now, mode = StudyMode.ReviewsOnly).size)
    }

    @Test
    fun aWordStillComesOnceADay() = runBlocking {
        waiting(12)
        answered(now - 9 * DAY)
        val both = db.cards().forEntry("w1").first { it.direction == Direction.Production }
        db.cards().upsert(both.copy(state = CardState.Review, stability = 500.0, difficulty = 5.0, reps = 3, lastReview = now - 20 * DAY, due = now - DAY))
        val queue = repo.buildQueue(settings, now = now)
        assertEquals("w1" to Direction.Production, queue.first().let { it.entryId to it.direction })
        assertEquals(1, queue.count { it.entryId == "w1" })
        assertEquals(due().count, queue.size)
    }

    /** With a pile just as large, someone who studied a week ago gets the cards due longest, shuffled, as ever. */
    @Test
    fun nothingChangesForAnyoneElse() = runBlocking {
        waiting(60)
        answered(now - 7 * DAY)
        val most = settings.copy(maxReviewsPerDay = 20)
        val queue = repo.buildQueue(most, now = now)
        assertEquals(20, queue.size)
        // Picked from the cards due longest, twice as many as the day takes, since a word can have two of them.
        assertTrue(queue.all { it.entryId.drop(1).toInt() > 20 })
        val orders = List(4) { repo.buildQueue(settings, now = now).map { it.entryId } }
        assertEquals("shuffled each time", 4, orders.toSet().size)
        assertEquals(4, repo.buildQueue(settings, now = now).count { it.state == CardState.New })
        val stats = StatsRepository(db, store())
        val today = stats.today().first()
        assertNull(today.back)
        assertEquals(Offered(60, 4), today.offered)
        assertEquals(60, WidgetDays.today(0, settings, today).due)
        assertEquals(Says.Due(60), ReminderSchedule.saysNow(settings, null, today))
    }

    @Test
    fun newWordsWaitOnlyForThoseWhoWantIt() = runBlocking {
        waiting(60)
        answered(now - 8 * DAY)
        suspend fun fresh(s: Settings) = repo.buildQueue(s, now = now).count { it.state == CardState.New }
        assertEquals(0, fresh(settings))
        assertEquals("not asked yet", 4, fresh(settings.copy(newWaitAfterBreak = null)))
        assertEquals("said no", 4, fresh(settings.copy(newWaitAfterBreak = false)))
        assertEquals("Pause new cards is off", 4, fresh(settings.copy(pauseNewWhenBehind = false)))
        assertEquals("the maximum still pauses them", 0, fresh(settings.copy(newWaitAfterBreak = false, maxReviewsPerDay = 50)))
        assertEquals("asked for alone", 4, repo.buildQueue(settings, mode = StudyMode.NewOnly, now = now).size)

        suspend fun asks(s: Settings) = StatsRepository(db, store(s)).today().first().back!!.askNewWait
        assertTrue(asks(settings.copy(newWaitAfterBreak = null)))
        assertFalse("the maximum pauses them already", asks(settings.copy(newWaitAfterBreak = null, maxReviewsPerDay = 50)))
        for (s in listOf(settings, settings.copy(newWaitAfterBreak = false), settings.copy(newWaitAfterBreak = null, pauseNewWhenBehind = false), settings.copy(newWaitAfterBreak = null, newPerDay = 0))) {
            assertFalse(asks(s))
        }
    }

    /** A learner whose [settings] noted a break of 30 days, back for [days] days, and who studied yesterday. */
    private suspend fun backFor(days: Int): Settings {
        waiting(60)
        answered(now - (days + 30) * DAY)
        answered(now - days * DAY)
        answered(now - DAY)
        return settings.copy(newPerDay = 15, afterBreak = now - (days + 30) * DAY)
    }

    @Test
    fun afterTwoWeeksOfWaitingNewWordsAreOffered() = runBlocking {
        val s = backFor(14)
        suspend fun asks(s: Settings) = StatsRepository(db, store(s)).today().first().back?.askNewBack
        assertEquals(true, asks(s))
        assertEquals(60, StatsRepository(db, store(s)).today().first().back!!.left)
        assertEquals("back since yesterday", false, asks(s.copy(afterBreak = now - 14 * DAY)))
        assertEquals("said yes", false, asks(s.copy(newWordsBack = s.afterBreak)))
        assertEquals("a yes of an earlier break", true, asks(s.copy(newWordsBack = s.afterBreak!! - DAY)))
        assertEquals("said not yet", false, asks(s.copy(newWordsLater = now - 13 * DAY)))
        assertEquals("two weeks ago", true, asks(s.copy(newWordsLater = now - 14 * DAY)))
        assertEquals("new words don't wait", false, asks(s.copy(newWaitAfterBreak = false)))
        assertEquals("nor with the pause off", false, asks(s.copy(pauseNewWhenBehind = false)))
        assertEquals("no new words wanted", false, asks(s.copy(newPerDay = 0)))
        assertEquals("the maximum pauses them too", true, asks(s.copy(maxReviewsPerDay = 50)))
        assertEquals("no break", null, asks(s.copy(afterBreak = null)))
    }

    /** They come in the first batch, whose number stays the same, and the reviews and their order don't change. */
    @Test
    fun aYesBringsAFewNewWordsADayInTheFirstBatch() = runBlocking {
        val s = backFor(14)
        val yes = s.copy(newWordsBack = s.afterBreak)
        fun List<CardEntity>.fresh() = count { it.state == CardState.New }
        suspend fun queue(s: Settings) = repo.buildQueue(s, now = now)
        assertEquals(0, queue(s).fresh())
        val all = queue(yes.copy(dailyGoal = 20))
        assertEquals("two for a goal of 20", 2, all.fresh())
        assertEquals(2, all.take(20).fresh())
        assertEquals(queue(s).map { it.entryId }, all.filter { it.state != CardState.New }.map { it.entryId })
        assertEquals("their own number when it is lower", 1, queue(yes.copy(newPerDay = 1, dailyGoal = 20)).fresh())
        assertEquals("past the daily maximum too", 2, queue(yes.copy(maxReviewsPerDay = 50, dailyGoal = 20)).fresh())
        assertEquals("a yes of an earlier break", 0, queue(yes.copy(newWordsBack = s.afterBreak!! - DAY)).fresh())
        assertEquals("the whole number once the break is over", 15, queue(yes.copy(dailyGoal = 60)).fresh())

        val today = StatsRepository(db, store(yes.copy(dailyGoal = 20))).today().first()
        assertEquals(Offered(18, 2), today.offered)
        assertEquals(listOf(2, 13, 15, 0), listOf(today.newAvailable, today.newWaiting, today.newAlone, today.newMore))
        assertFalse(today.newPaused)
    }

    @Test
    fun aFewGoesByTheGoalAndIsNeverMoreThanUsual() {
        assertEquals(listOf(1, 1, 2, 2, 2, 3, 4, 5, 5), listOf(5, 10, 20, 25, 30, 40, 50, 60, 200).map { AfterBreak.few(15, it) })
        assertEquals(3, AfterBreak.few(3, 60))
        assertEquals(0, AfterBreak.few(0, 50))
    }

    /** New cards alone are there on any day, and leave the wait as it is. */
    @Test
    fun newCardsAloneDontWait() = runBlocking {
        val s = backFor(1)
        suspend fun today(s: Settings) = StatsRepository(db, store(s)).today().first()
        val today = today(s)
        assertEquals(listOf(0, 15, 15, 0), listOf(today.newAvailable, today.newWaiting, today.newAlone, today.newMore))
        assertTrue(today.newPaused)
        assertEquals(15, repo.buildQueue(s, mode = StudyMode.NewOnly, now = now).size)
        repo.buildQueue(s, mode = StudyMode.NewOnly, now = now).forEach { repo.grade(it, Rating.Easy, s, 1_000, now) }
        val then = today(s)
        assertEquals(listOf(0, 0, 0, StudyRepository.MORE_NEW), listOf(then.newAvailable, then.newWaiting, then.newAlone, then.newMore))
        assertTrue(then.back != null && then.newPaused)
        assertFalse(today(s.copy(newPerDay = 0)).newPaused)
        assertEquals(Extra(fresh = StudyRepository.MORE_NEW), then.more(StudyMode.NewOnly))
        assertEquals("the day's session has none", 0, repo.buildQueue(s, now = now).count { it.state == CardState.New })
        assertEquals(StudyRepository.MORE_NEW, repo.buildQueue(s, mode = StudyMode.NewOnly, extra = then.more(StudyMode.NewOnly), now = now).size)
    }

    /** Going away again before the pile is down is another break, with its own two weeks and its own answer. */
    @Test
    fun aSecondBreakAsksAnew() = runBlocking {
        waiting(60)
        answered(now - 40 * DAY)
        answered(now - 9 * DAY)
        val store = store(settings.copy(afterBreak = now - 40 * DAY, newWordsBack = now - 40 * DAY, newWordsLater = now - 20 * DAY))
        BreakTracker(repo, store, scope)
        delay(300)
        val before = store.current()
        assertEquals("not before the first answer", now - 40 * DAY, before.afterBreak)
        assertEquals("the old yes doesn't hold", 0, repo.buildQueue(before, now = now).count { it.state == CardState.New })
        assertTrue(due(before).behind)
        answered(now)
        val s = withTimeout(10_000) { store.settings.first { it.afterBreak == now - 9 * DAY } }
        assertNull(s.newWordsBack)
        assertNull(s.newWordsLater)
        assertEquals(0, repo.buildQueue(s, now = now).count { it.state == CardState.New })
    }

    /** On a full device the first answer can be saved before the break is, and the break still counts. */
    @Test
    fun aBreakThatCouldNotBeNotedIsNotedAfterTheFirstAnswer() = runBlocking {
        waiting(60)
        answered(now - 9 * DAY)
        val disk = testSettingsStore()
        var full = false
        val tried = CompletableDeferred<Unit>()
        val store = SettingsRepository(
            object : DataStore<Preferences> by disk {
                override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
                    if (full) throw IOException("No space left on device").also { tried.complete(Unit) }
                    return disk.updateData(transform)
                }
            },
        )
        store.update { settings }
        full = true
        BreakTracker(repo, store, scope)
        withTimeout(10_000) { tried.await() }
        full = false
        answered(now)
        val s = withTimeout(10_000) { store.settings.first { it.afterBreak != null } }
        assertEquals(now - 9 * DAY, s.afterBreak)
        assertTrue(due(s).onBreak)
    }

    /** Someone in the middle of a break whose clock is a month ahead for a while keeps the break and their yes. */
    @Test
    fun aClockThatIsAheadEndsNoBreak() = runBlocking {
        waiting(60)
        answered(now - 40 * DAY)
        answered(now - DAY)
        val yes = settings.copy(afterBreak = now - 40 * DAY, newWordsBack = now - 40 * DAY)
        val store = store(yes)
        var time = now + 30 * DAY
        val both = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        BreakTracker(repo, store, both, clock = { time })
        delay(300)
        assertEquals(yes.afterBreak, store.current().afterBreak)
        time = now
        // Any change of the settings reads the clock again.
        store.update { it.copy(newPerDay = 5) }
        delay(300)
        answered(now)
        delay(300)
        both.coroutineContext.job.cancelAndJoin()
        assertEquals(yes.afterBreak, store.current().afterBreak)
        assertEquals(yes.newWordsBack, store.current().newWordsBack)
        assertTrue(due(store.current()).onBreak)
    }

    /** Someone who was never asked about the wait, and says yes to a few a day, has a few until the break is over. */
    @Test
    fun aYesHoldsOnceTheMaximumPausesNothing() = runBlocking {
        val s = backFor(14).copy(newWaitAfterBreak = null, dailyGoal = 25)
        val yes = s.copy(newWordsBack = s.afterBreak)
        suspend fun fresh(s: Settings) = repo.buildQueue(s, now = now).count { it.state == CardState.New }
        assertEquals("not asked", 15, fresh(s))
        for (most in listOf(50, 200)) {
            assertEquals("a maximum of $most", 2, fresh(yes.copy(maxReviewsPerDay = most)))
            assertFalse(StatsRepository(db, store(yes.copy(maxReviewsPerDay = most))).today().first().back!!.askNewWait)
        }
        assertEquals(2, repo.observeNewPerDay(yes, now).first())
        assertEquals("new words were to stay", 15, fresh(yes.copy(newWaitAfterBreak = false)))
    }

    /** Someone who has just let new words wait isn't asked in the same minute whether they should come back. */
    @Test
    fun choosingTheWaitStartsItsTwoWeeks() = runBlocking {
        val s = backFor(20).copy(newWaitAfterBreak = null)
        suspend fun back(s: Settings) = StatsRepository(db, store(s)).today().first().back!!
        assertTrue(back(s).askNewWait)
        val waits = AfterBreak.choose(s, wait = true, now)
        assertEquals(true, waits.newWaitAfterBreak)
        assertFalse(back(waits).askNewWait || back(waits).askNewBack)
        assertTrue(back(waits.copy(newWordsLater = now - 14 * DAY)).askNewBack)
        assertNull("without a break", AfterBreak.choose(settings, wait = true, now).newWordsLater)
    }

    /** Today's button, the session, Android's widget, the iPhone's prepared days, and the reminder. */
    @Test
    fun everyPlaceShowsTheSameNumber() = runBlocking {
        waiting(60)
        db.cards().upsert(card(1).copy(state = CardState.Relearning, due = now + 600_000))
        answered(now - 8 * DAY)
        for (s in listOf(settings, settings.copy(newWaitAfterBreak = null), settings.copy(maxReviewsPerDay = 4), settings.copy(dailyGoal = 25, newPerDay = 20, newWaitAfterBreak = false), settings.copy(dailyGoal = 25, newPerDay = 20, afterBreak = now - 8 * DAY, newWordsBack = now - 8 * DAY))) {
            if (s.newWordsBack != null) answered(now - DAY)
            val today = StatsRepository(db, store(s)).today().first()
            val offered = today.offered
            val batch = repo.buildSession(s, now = now).cards.take(s.dailyGoal)
            if (s.newWordsBack != null) assertEquals("a few after a yes", 2, offered.fresh)
            assertEquals(Offered(batch.count { it.state != CardState.New }, batch.count { it.state == CardState.New }), offered)
            assertEquals(minOf(s.dailyGoal, s.maxReviewsPerDay + 1), offered.cards)
            assertEquals(offered.cards, WidgetDays.today(0, s, today).left)
            assertEquals(Says.Due(offered.cards), ReminderSchedule.saysNow(s, null, today))
            // The next day, with nothing answered in between.
            val then = repo.observeDue(s, now + DAY).first()
            val later = WidgetDays.later(1, 0, s, today, then)
            val tomorrow = repo.buildSession(s, now = now + DAY).cards.take(s.dailyGoal)
            assertEquals(tomorrow.size, later.left)
            assertEquals(later.left, ReminderSchedule.cardsLater(s, today, then))
            assertEquals(later.left, StatsRepository(db, store(s)).cardsTomorrow().first())
        }
    }

    /** The iPhone's widget keeps its last day, so for someone who studied today that one is after the break. */
    @Test
    fun theLastDayTheIPhoneHasIsThatOfABreak() = runBlocking {
        waiting(60)
        answered(now)
        val today = StatsRepository(db, store()).today().first()
        val left = WidgetDays.starts(now, hour).drop(1).mapIndexed { i, from -> WidgetDays.later(i + 1, from, settings, today, due(at = from)).left }
        assertEquals(List(left.size - 1) { 64 } + GOAL, left)
    }

    @Test
    fun aBatchIsTheFirstPartOfTheSession() {
        assertEquals(Offered(20, 0), AfterBreak.batch(learning = 0, reviews = 184, fresh = 0, goal = 20))
        assertEquals(Offered(19, 1), AfterBreak.batch(learning = 0, reviews = 184, fresh = 15, goal = 20))
        assertEquals(Offered(20, 0), AfterBreak.batch(learning = 30, reviews = 10, fresh = 15, goal = 20))
        assertEquals(Offered(5, 3), AfterBreak.batch(learning = 1, reviews = 4, fresh = 3, goal = 20))
        assertEquals(Offered(0, 0), AfterBreak.batch(learning = 0, reviews = 0, fresh = 0, goal = 20))
    }

    @Test
    fun todayTellsTheFirstDayBackFromTheNext() = runBlocking {
        waiting(60)
        repeat(3) { answered(now - 9 * DAY - it) }
        val store = store()
        val stats = StatsRepository(db, store)
        val first = stats.today().first().back!!
        assertEquals(StudiedDay(daysAgo = 9, cards = 3), first.lastStudied)
        assertTrue(first.away && first.firstDay)
        store.update { it.copy(afterBreak = now - 9 * DAY) }
        answered(now - 1_000)
        val later = stats.today().first().back!!
        assertTrue("still the first day after an answer", later.firstDay && !later.away)
        repeat(2) { answered(now - DAY - it) }
        val second = stats.today().first().back!!
        assertEquals(StudiedDay(daysAgo = 1, cards = 2), second.lastStudied)
        assertFalse(second.firstDay)
    }

    /** The first answer makes the last one recent, so the break is noted before it, and until the goal is left. */
    @Test
    fun aBreakIsNotedAndEndsWithItsLastCard() = runBlocking {
        waiting(2 * GOAL + 1)
        answered(now - 8 * DAY)
        val store = store()
        BreakTracker(repo, store, scope)
        suspend fun noted(value: Boolean) = withTimeout(10_000) { store.settings.first { (it.afterBreak != null) == value } }
        noted(true)
        var left = 2 * GOAL + 1
        var last: Undo? = null
        while (left > GOAL) {
            val s = store.current()
            assertTrue("$left left", due(s).onBreak)
            last = repo.grade(repo.buildQueue(s).first(), Rating.Easy, s, 1_000).second
            left--
        }
        noted(false)
        assertEquals(4, repo.buildQueue(store.current()).count { it.state == CardState.New })
        // An answer taken back doesn't bring the break back once it is over.
        assertTrue(repo.undo(last!!))
        delay(300)
        assertNull(store.current().afterBreak)
    }

    /** A clock set a month ahead makes yesterday look long ago. The break it brings goes once the clock is right. */
    @Test
    fun aBreakOfAWrongClockIsForgotten() = runBlocking {
        waiting(2 * GOAL + 1)
        answered(now - DAY)
        val store = store()
        val ahead = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        BreakTracker(repo, store, ahead, clock = { now + 30 * DAY })
        withTimeout(10_000) { store.settings.first { it.afterBreak != null } }
        // An answer given by that clock is dated a month from now.
        answered(now + 30 * DAY)
        delay(300)
        ahead.coroutineContext.job.cancelAndJoin()

        assertFalse(due(store.current()).onBreak)
        BreakTracker(repo, store, scope)
        withTimeout(10_000) { store.settings.first { it.afterBreak == null } }
        answered(now)
        delay(300)
        assertFalse(due(store.current()).onBreak)
    }

    /** A clock that starts in the past, as after an empty battery, sees no cards waiting. The break goes on once it is right. */
    @Test
    fun aClockInThePastEndsNoBreak() = runBlocking {
        waiting(2 * GOAL + 1)
        answered(now - 8 * DAY)
        val store = store()
        val first = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        BreakTracker(repo, store, first)
        withTimeout(10_000) { store.settings.first { it.afterBreak != null } }
        first.coroutineContext.job.cancelAndJoin()
        answered(now - 1_000)
        assertTrue(due(store.current()).onBreak)
        BreakTracker(repo, store, scope, clock = { now - 400 * DAY })
        delay(300)
        assertTrue(due(store.current()).onBreak)
    }

    /** With a running app, a week can pass without a start. */
    @Test
    fun aBreakIsNotedWhenItsDayComes() = runBlocking {
        waiting(2 * GOAL + 1)
        answered(now - 8 * DAY)
        val store = store()
        BreakTracker(repo, store, scope, clock = { now - DAY })
        delay(300)
        assertNull(store.current().afterBreak)
    }

    @Test
    fun aRestoreBringsTheBreakOfItsOwnReviews() = runBlocking {
        fun open(folder: File) = AppData(
            database = memoryDatabase(),
            settingsStore = testSettingsStore(),
            assets = object : AssetLoader {
                override fun read(path: String) = when (path) {
                    "deck/ids.json" -> """{"format": 1}"""
                    "deck/differences.json" -> """{"differences": []}"""
                    else -> error("No $path here")
                }
            },
            files = PathFiles,
            versionName = "test",
            store = { name -> FileKeyValueStore(File(folder, "$name.json").path) },
            log = { _, _ -> },
        )
        val folder = tempDir()
        val app = open(folder)
        try {
            app.deckReady.value = true
            app.settings.update { settings.copy(newWaitAfterBreak = null) }
            suspend fun noted(value: Boolean) = withTimeout(10_000) { app.settings.settings.first { (it.afterBreak != null) == value } }
            suspend fun fill(cards: Int, answeredAt: Long) {
                app.database.reviews().deleteAll()
                repeat(cards) {
                    val id = app.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "mot$it", en = listOf("word $it")))
                    app.database.cards().upsertAll(app.database.cards().forEntry(id).map { c -> c.copy(state = CardState.Review, stability = 5.0, difficulty = 5.0, reps = 1, lastReview = 1, due = 1) })
                    app.database.reviews().insert(ReviewEntity(entryId = id, direction = Direction.Recognition, reviewedAt = answeredAt, rating = 3, stateBefore = CardState.Review, intervalMinutes = 1, durationMs = 1))
                }
            }
            // A backup from someone who studies every day.
            fill(2 * GOAL + 1, answeredAt = now)
            val daily = File(folder, "daily.ouilearn").path
            app.backups.export(daily, null)
            // One made halfway through a break.
            app.settings.update { it.copy(afterBreak = now - 9 * DAY, newWaitAfterBreak = true) }
            val halfway = File(folder, "halfway.ouilearn").path
            app.backups.export(halfway, null)

            app.restore(daily, null)
            noted(false)
            delay(300)
            assertNull(app.settings.current().afterBreak)
            assertNull("asked again: the backup has no answer", app.settings.current().newWaitAfterBreak)

            app.restore(halfway, null)
            noted(true)
            delay(300)
            assertEquals(now - 9 * DAY, app.settings.current().afterBreak)
            assertEquals(true, app.settings.current().newWaitAfterBreak)
        } finally {
            app.finish()
            Thread.sleep(200)
            app.database.close()
        }
    }

    /** New words that wait would leave a routine open for days. */
    @Test
    fun theRoutineAsksForNoNewWordsWhileTheyWait() = runBlocking {
        waiting(60)
        answered(now - 8 * DAY)
        val routine = Routine(items = listOf(RoutineItem(RoutineKind.Reviews, GOAL), RoutineItem(RoutineKind.NewWords, 4)))
        val store = store(settings.copy(routine = routine))
        val progress = testProgress(db)
        val tracker = RoutineTracker(db, store, progress.activity, progress.lessons, scope)
        suspend fun newWords() = tracker.now()!!.status.items.firstOrNull { it.item.kind == RoutineKind.NewWords }?.left ?: 0
        assertEquals(0, newWords())
        store.update { it.copy(newWaitAfterBreak = false) }
        assertEquals(4, newWords())
        // At the learner's word, a few a day come back, and the routine asks for those.
        answered(now - DAY)
        store.update { it.copy(newWaitAfterBreak = true, newPerDay = 15, dailyGoal = 40, afterBreak = now - 8 * DAY, newWordsBack = now - 8 * DAY, routine = routine.copy(items = routine.items.map { i -> if (i.kind == RoutineKind.NewWords) i.copy(target = 15) else i })) }
        assertEquals(3, newWords())
        scope.coroutineContext.job.cancelAndJoin()
        progress.flush()
    }

    private companion object {
        const val GOAL = 5
        const val HOUR = 3_600_000L
        const val DAY = 24 * HOUR
    }
}
