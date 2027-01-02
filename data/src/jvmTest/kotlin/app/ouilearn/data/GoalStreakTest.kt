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

import app.ouilearn.core.backup.BackupActivity
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The streak counts each day by the daily goal of that day, not by the goal as it is now. */
class GoalStreakTest {
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var progress: Progress
    private lateinit var stats: StatsRepository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val hour = farHour()
    private val day = StudyDay(hour)
    private val today get() = day.date(nowMillis())

    @Before
    fun setUp() = runBlocking {
        db = memoryDatabase()
        settings = SettingsRepository(testSettingsStore())
        settings.update { it.copy(onboarded = true, dayStartHour = hour, dailyGoal = 2) }
        progress = testProgress(db) { day.dayNumber(nowMillis()) }
        stats = StatsRepository(db, settings)
    }

    // Progress is written in the background; closing the database under a write crashes SQLite.
    @After
    fun tearDown() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        progress.flush()
        db.close()
    }

    /** [count] reviews in the study day [back] days before today. */
    private suspend fun reviews(back: Int, count: Int) {
        val at = day.startOf(today.minus(back, DateTimeUnit.DAY)) + 2 * 3_600_000L
        repeat(count) {
            db.reviews().insert(
                ReviewEntity(
                    entryId = "w$back-$it", direction = Direction.Recognition, reviewedAt = at + it, rating = 3,
                    stateBefore = CardState.Review, intervalMinutes = 1_440, durationMs = 1_000,
                ),
            )
        }
    }

    private suspend fun streak() = stats.today().first().streak

    // A tracker left running also catches up by itself once its settings load, which a busy machine
    // can delay until after a test has replaced the days. This one is stopped once it has caught up.
    private suspend fun catchUp() {
        val once = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            RoutineTracker(db, settings, progress.activity, progress.lessons, once).catchUpDays()
        } finally {
            once.coroutineContext.job.cancelAndJoin()
        }
        progress.flush()
    }

    /** The tracker's minute timer stops while a phone sleeps, so a reminder can't go by what it said last. */
    @Test
    fun aReminderAsksAboutTheDayItIsNow() = runBlocking {
        settings.update { it.copy(routine = Routine(items = listOf(RoutineItem(RoutineKind.Reviews)))) }
        reviews(0, 2)
        var clock = nowMillis()
        val tracker = RoutineTracker(db, settings, progress.activity, progress.lessons, scope, clock = { clock })
        val evening = withTimeout(30_000) { tracker.today.first { it?.status?.complete == true } }!!
        assertEquals(evening.status, tracker.now()!!.status)

        clock += 86_400_000L
        assertEquals(evening.today, tracker.today.value!!.today)
        val morning = tracker.now()!!
        assertEquals(evening.today + 1, morning.today)
        assertEquals(listOf(2), morning.status.remaining.map { it.left })

        settings.update { it.copy(onboarded = false) }
        assertNull(tracker.now())
    }

    /** Opened in the morning, the app has yesterday's routine until it looks at the clock. */
    @Test
    fun theNewDayIsThereAsSoonAsTheAppIsOpened() = runBlocking {
        settings.update { it.copy(routine = Routine(items = listOf(RoutineItem(RoutineKind.Reviews)))) }
        reviews(0, 2)
        val clock = MutableStateFlow(nowMillis())
        val looks = MutableSharedFlow<Unit>()
        val tracker = RoutineTracker(db, settings, progress.activity, progress.lessons, scope, clock = { clock.value }, looks = looks)
        val evening = withTimeout(30_000) { tracker.today.first { it?.status?.complete == true } }!!

        clock.value += 86_400_000L
        looks.emit(Unit)
        // Well before the minute after which it would look by itself.
        val morning = withTimeout(30_000) { tracker.today.first { it?.today == evening.today + 1 } }!!
        assertFalse(morning.status.complete)
    }

    /** The calendar marks a day by the goal it had, not by today's. */
    @Test
    fun theCalendarKeepsTheDaysTheGoalWasMet() = runBlocking {
        reviews(4, 1)
        (1..3).forEach { reviews(it, 2) }
        catchUp()
        val met = (1..3).map { today.minus(it, DateTimeUnit.DAY) }.toSet()
        for (goal in listOf(5, 1)) {
            settings.update { it.copy(dailyGoal = goal) }
            assertEquals(met, stats.overview().first().goalDays)
            val week = stats.daysStudied().first()
            assertEquals(met, week.goalDays)
            assertEquals(3, week.streak)
            assertEquals(met + today.minus(4, DateTimeUnit.DAY), week.studied)
            assertEquals(today.minus(4, DateTimeUnit.DAY), week.first)
        }
    }

    /** The calendar shows the first month of study, however long ago, and five months at least. */
    @Test
    fun theCalendarGoesBackToTheFirstMonth() = runBlocking {
        fun monthsAgo(months: Int) = LocalDate(today.year, today.month, 1).minus(months, DateTimeUnit.MONTH)
        reviews(1, 1)
        assertEquals(monthsAgo(StatsRepository.CALENDAR_MONTHS), stats.overview().first().calendar.first().first)
        reviews(400, 2)
        val first = today.minus(400, DateTimeUnit.DAY)
        val calendar = stats.overview().first().calendar
        assertEquals(LocalDate(first.year, first.month, 1), calendar.first().first)
        assertEquals(2, calendar.toMap()[first])
        assertEquals(today, calendar.last().first)
    }

    /** A learner back after half a year has an empty calendar, and isn't offered the plan for the first two weeks. */
    @Test
    fun someoneBackAfterHalfAYearIsNotNew() = runBlocking {
        (200..228).forEach { reviews(it, 1) }
        assertTrue(stats.overview().first().isNew)
        reviews(229, 1)
        val back = stats.overview().first()
        assertFalse(back.isNew)
        assertEquals(today.minus(229, DateTimeUnit.DAY), back.firstDay)
        assertTrue(back.calendar.takeLast(100).none { it.second > 0 })
    }

    /** A page opened from Progress has its numbers at once, and nothing is kept once no page shows them. */
    @Test
    fun theNumbersAreThereWhileAPageShowsThem() = runBlocking {
        assertNull(stats.overviewNow)
        stats.overview().first { first ->
            assertEquals(first, stats.overviewNow)
            stats.overview().first()
            assertEquals(first, stats.overviewNow)
            true
        }
        assertNull(stats.overviewNow)
    }

    /** Someone who goes back to the calendar's oldest month sees all of it. */
    @Test
    fun theOldestMonthOfTheCalendarIsWhole() = runBlocking {
        val first = stats.overview().first().calendar.first().first
        assertEquals(1, first.day)
        reviews(first.daysUntil(today), 2)
        assertEquals(first to 2, stats.overview().first().calendar.first())
    }

    @Test
    fun changingTheGoalKeepsTheDaysAlreadyCounted() = runBlocking {
        // Three days met at a goal of 2, and one day before them with a single review.
        reviews(4, 1)
        (1..3).forEach { reviews(it, 2) }
        // Before the days are recorded, the streak is worked out from the reviews.
        assertEquals(3, streak().current)
        catchUp()
        assertEquals((1L..3L).map { day.dayNumber(today) - it }.toSet(), progress.activity.export().goalDays!!.toSet())

        settings.update { it.copy(dailyGoal = 5) }
        assertEquals(3, streak().current)
        assertEquals(3, streak().best)
        // A lower goal doesn't make the day with one review a day it was met.
        settings.update { it.copy(dailyGoal = 1) }
        assertEquals(3, streak().current)
        assertEquals(3, streak().best)
    }

    @Test
    fun todayAndProgressCountTheSameStreak() = runBlocking {
        // Today reads only the reviews after the last day checked; Progress reads them all.
        (40 downTo 31).forEach { reviews(it, 2) }
        reviews(30, 1)
        (12 downTo 1).forEach { reviews(it, 3) }
        catchUp()
        settings.update { it.copy(dailyGoal = 3) }
        reviews(0, 2)
        val today = stats.today().first().streak
        assertEquals(stats.overview().first().streak, today)
        assertEquals(12, today.best)
        assertEquals(12, today.current)
        assertFalse(today.goalMetToday)
        reviews(0, 1)
        assertEquals(Streak(current = 13, best = 13, goalMetToday = true), stats.today().first().streak)
        assertEquals(stats.overview().first().streak, stats.today().first().streak)
    }

    @Test
    fun todayFollowsTheGoalUntilItIsMetAndThenStaysMet() = runBlocking {
        catchUp()
        reviews(0, 2)
        assertTrue(streak().goalMetToday)
        // The tracker records the day as soon as the reviews reach the goal.
        RoutineTracker(db, settings, progress.activity, progress.lessons, scope)
        assertTrue(recorded(true))
        settings.update { it.copy(dailyGoal = 10) }
        assertTrue(streak().goalMetToday)
        assertEquals(1, streak().current)
    }

    @Test
    fun daysTheAppMissedAreCaughtUpOnceAndThenKept() = runBlocking {
        val activity = progress.activity
        val asked = mutableListOf<Long?>()
        // The first time, the whole history; days from today on are left to the live count.
        activity.catchUpGoalDays(100) { after -> asked += after; setOf(90L, 98L, 99L, 100L) }
        assertEquals(setOf(90L, 98L, 99L), activity.export().goalDays!!.toSet())
        assertEquals(99L, activity.export().goalDaysThrough)
        // The same day again reads nothing.
        activity.catchUpGoalDays(100) { after -> asked += after; setOf(95L) }
        // Two days later, only the days since the last check: 100 and 101, not 95 again.
        activity.catchUpGoalDays(102) { after -> asked += after; setOf(95L, 100L, 101L, 102L) }
        assertEquals(listOf(null, 99L), asked)
        assertEquals(setOf(90L, 98L, 99L, 100L, 101L), activity.export().goalDays!!.toSet())
        progress.flush()
        assertEquals(setOf(90L, 98L, 99L, 100L, 101L), testProgress(db).also { it.load() }.activity.export().goalDays!!.toSet())
    }

    @Test
    fun aBackupCarriesTheDaysAndAnOlderOneHasThemWorkedOutAgain() = runBlocking {
        (1..2).forEach { reviews(it, 2) }
        catchUp()
        val exported = progress.activity.export()
        val through = day.dayNumber(today) - 1
        assertEquals(through, exported.goalDaysThrough)

        // A backup from before 1.0.1 has none: they are worked out again from its reviews.
        progress.replacing { progress.activity.replace(BackupActivity()) }
        assertNull(progress.activity.export().goalDays)
        assertNull(progress.activity.export().goalDaysThrough)

        progress.replacing { progress.activity.replace(exported) }
        assertEquals(exported.goalDays, progress.activity.export().goalDays)
        assertEquals(through, progress.activity.export().goalDaysThrough)

        // So does one with no practice counts at all, from before 1.0.0-rc.11.
        progress.replacing { progress.activity.replace(null) }
        assertNull(progress.activity.export().goalDaysThrough)
        catchUp()
        assertEquals(exported.goalDays, progress.activity.export().goalDays)
        assertFalse(streak().goalMetToday)
    }

    @Test
    fun anUndoneReviewTakesTodayBackBelowTheGoal() = runBlocking {
        catchUp()
        reviews(0, 1)
        val last = db.reviews().insert(
            ReviewEntity(
                entryId = "last", direction = Direction.Recognition, reviewedAt = day.startOf(today) + 3 * 3_600_000L,
                rating = 3, stateBefore = CardState.Review, intervalMinutes = 1_440, durationMs = 1_000,
            ),
        )
        RoutineTracker(db, settings, progress.activity, progress.lessons, scope)
        assertTrue(recorded(true))
        // Undo deletes the review that reached the goal.
        db.reviews().delete(last)
        assertTrue(recorded(false))
        assertFalse(streak().goalMetToday)
    }

    @Test
    fun aDayCheckedAheadOfTodayGoesBackToYesterday() = runBlocking {
        val activity = progress.activity
        val asked = mutableListOf<Long?>()
        // The clock was a month ahead when the app went through the reviews.
        activity.catchUpGoalDays(130) { after -> asked += after; setOf(90L, 120L) }
        assertEquals(129L, activity.export().goalDaysThrough)
        // Put right, today is day 100: the days from yesterday on are checked again as they end, and
        // recorded days stay.
        activity.catchUpGoalDays(100) { after -> asked += after; emptySet() }
        assertEquals(99L, activity.export().goalDaysThrough)
        assertEquals(setOf(90L, 120L), activity.export().goalDays!!.toSet())
        activity.catchUpGoalDays(101) { after -> asked += after; setOf(100L) }
        assertEquals(listOf(null, 99L), asked)
        assertEquals(setOf(90L, 100L, 120L), activity.export().goalDays!!.toSet())
        progress.flush()
        assertEquals(100L, testProgress(db).also { it.load() }.activity.export().goalDaysThrough)
    }

    @Test
    fun aBackupCheckedAheadOfTodayStillCountsTodayFromTheReviews() = runBlocking {
        catchUp()
        reviews(0, 2)
        // A backup from a device whose clock was ahead, restored here (the restore then catches up).
        val ahead = day.dayNumber(today) + 30
        progress.replacing { progress.activity.replace(BackupActivity(goalDays = emptyList(), goalDaysThrough = ahead)) }
        catchUp()
        assertEquals(day.dayNumber(today) - 1, progress.activity.export().goalDaysThrough)
        assertTrue(streak().goalMetToday)
    }

    @Test
    fun aClockSetBehindKeepsTheDaysRecordedAfterIt() = runBlocking {
        val activity = progress.activity
        activity.catchUpGoalDays(100) { setOf(97L, 98L, 99L) }
        // The clock goes back a year (a flat battery, or a date set by hand), then is put right.
        activity.catchUpGoalDays(-265) { emptySet() }
        assertEquals(setOf(97L, 98L, 99L), activity.export().goalDays!!.toSet())
        progress.flush()
        assertEquals(setOf(97L, 98L, 99L), testProgress(db).also { it.load() }.activity.export().goalDays!!.toSet())
        activity.catchUpGoalDays(101) { emptySet() }
        assertEquals(setOf(97L, 98L, 99L), activity.export().goalDays!!.toSet())
    }

    @Test
    fun daysRecordedAheadOfTodayAreKeptButDontCountForTheBestStreakYet() = runBlocking {
        catchUp()
        val todayNumber = day.dayNumber(nowMillis())
        // Three days met in a row with a clock a month ahead, recorded or restored from a backup.
        (30L..32L).forEach { progress.activity.recordGoalMet(todayNumber + it) }
        progress.flush()
        reviews(0, 2)
        assertEquals(1, streak().current)
        assertEquals(1, streak().best)
        catchUp()
        assertTrue(progress.activity.export().goalDays!!.containsAll(listOf(todayNumber + 30, todayNumber + 31, todayNumber + 32)))
    }

    @Test
    fun reviewsDatedAfterTodayDontCountForTheBestStreakYet() = runBlocking {
        // A week of reviews dated a month ahead, by a clock that was wrong then.
        (30..36).forEach { reviews(-it, 2) }
        reviews(1, 2)
        assertEquals(1, streak().current)
        assertEquals(1, streak().best)
    }

    /** Waits until today is [met] in the saved days the goal was met, and says whether it got there. */
    private suspend fun recorded(met: Boolean): Boolean = withTimeoutOrNull {
        db.progress().observeGoalDays().first { (day.dayNumber(today) in it) == met }
    } != null

    private suspend fun <T> withTimeoutOrNull(block: suspend () -> T): T? = kotlinx.coroutines.withTimeoutOrNull(10_000) { block() }
}
