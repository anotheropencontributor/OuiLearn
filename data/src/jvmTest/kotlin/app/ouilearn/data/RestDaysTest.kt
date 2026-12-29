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
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.routineStreak
import app.ouilearn.data.db.OuiDatabase
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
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

/** Rest days are kept as they pass, so the routine's streak doesn't depend on the routine in use now. */
class RestDaysTest {
    private lateinit var db: OuiDatabase
    private lateinit var progress: Progress
    private val activity get() = progress.activity
    private val hour = farHour()

    // 7 December 2026, a Monday.
    private val monday = 20_794L

    private val drill = RoutineItem(RoutineKind.LeOuLa, 5)
    private val everyDay = Routine(items = listOf(drill))
    private val threeDays = everyDay.copy(days = setOf(1, 3, 5))

    @Before
    fun setUp() {
        db = memoryDatabase()
        progress = testProgress(db)
    }

    @After
    fun tearDown() = runBlocking {
        progress.flush()
        db.close()
    }

    @Test
    fun aRoutineWithoutStepsLeavesTheStreakAlone() = runBlocking {
        for (day in monday..monday + 2) open(day, everyDay)
        val empty = Routine(items = emptyList())
        for (day in monday + 3..monday + 6) {
            open(day, empty)
            assertEquals(3, streak(day, empty))
        }
        // With a step again, it goes on from there.
        open(monday + 7, everyDay)
        assertEquals(4, streak(monday + 7, everyDay))
    }

    private fun Routine.restsOn(day: Long) = !isRoutineDay(Routine.isoDayOf(day))

    private fun streak(today: Long, routine: Routine): Int {
        val rest = activity.restDays.value
        return routineStreak(activity.routineDays.value, today) { rest.isRest(it, routine) }
    }

    /** What the app does with the routine on a day it is opened. */
    private suspend fun open(day: Long, routine: Routine, finish: Boolean = !routine.restsOn(day)) {
        activity.catchUpRestDays(day, routine)
        if (finish) activity.recordRoutineDone(day)
    }

    @Test
    fun aStreakOfTwelveStaysTwelveWhenThreeDaysAWeekBecomeSeven() = runBlocking {
        assertEquals(1, Routine.isoDayOf(monday))
        for (day in monday until monday + 28) open(day, threeDays)
        val now = monday + 28
        activity.catchUpRestDays(now, threeDays)
        assertEquals(12, streak(now, threeDays))
        assertEquals(12, streak(now, everyDay))
        // By the days of the new routine alone, as before, it would be one.
        assertEquals(1, routineStreak(activity.routineDays.value, monday + 26) { everyDay.restsOn(it) })
        open(now, everyDay)
        assertEquals(13, streak(now, everyDay))
        // A day missed under the new routine ends it.
        activity.catchUpRestDays(now + 2, everyDay)
        assertEquals(0, streak(now + 2, everyDay))
    }

    @Test
    fun changingTheRoutineOnARestDayDoesNotMakeItAMissedOne() = runBlocking {
        open(monday, threeDays)
        open(monday + 1, threeDays)
        // Tuesday evening the routine becomes one for every day, and nothing more is done.
        activity.catchUpRestDays(monday + 2, everyDay)
        assertEquals(1, streak(monday + 2, everyDay))
        // Doing it on the rest day after all makes it count.
        activity.recordRoutineDone(monday + 1)
        assertEquals(2, streak(monday + 2, everyDay))
        assertFalse(monday + 1 in activity.restDays.value.days)
    }

    /** A day counts as rest when it began or ended as one, not for a routine tried in between. */
    @Test
    fun aRoutineTriedForAMomentSavesNoMissedDay() = runBlocking {
        val clock = MutableStateFlow(nowMillis())
        withTracker(clock) { tracker, settings, today ->
            val weekday = Routine.isoDayOf(today)
            settings.update { it.copy(routine = everyDay) }
            withTimeout(30_000) { tracker.today.first { it?.routine?.days == Routine.ALL_DAYS && it.restDays.checked == today - 1 } }
            for (days in listOf(Routine.ALL_DAYS - weekday, Routine.ALL_DAYS)) {
                settings.update { it.copy(routine = everyDay.copy(days = days)) }
                withTimeout(30_000) { tracker.today.first { it?.routine?.days == days } }
            }
            assertFalse(today in activity.restDays.value.days)
            // Left as it is until the next day, it is a rest day.
            val rests = everyDay.copy(days = Routine.ALL_DAYS - weekday)
            settings.update { it.copy(routine = rests) }
            // Had the day passed before the tracker saw this, it would go by the routine from before, as it should.
            withTimeout(30_000) { tracker.today.first { it?.routine?.days == rests.days } }
            clock.value += 24 * 3_600_000L
            tracker.catchUpDays()
            assertTrue(today in activity.restDays.value.days)
        }
    }

    /** A computer that slept from Friday to Monday, and a new week chosen before the app has looked at the clock. */
    @Test
    fun aRoutineChangedOnWakingLeavesTheDaysSleptThroughAsTheyWere() = runBlocking {
        val clock = MutableStateFlow(nowMillis())
        withTracker(clock) { tracker, settings, today ->
            val weekend = setOf(Routine.isoDayOf(today + 1), Routine.isoDayOf(today + 2))
            settings.update { it.copy(routine = everyDay.copy(days = Routine.ALL_DAYS - weekend)) }
            withTimeout(30_000) { tracker.today.first { it?.routine?.days?.size == 5 && it.restDays.checked == today - 1 } }
            activity.recordRoutineDone(today)
            clock.value += 3 * 24 * 3_600_000L
            settings.update { it.copy(routine = everyDay) }
            val now = withTimeout(30_000) { tracker.today.first { it?.today == today + 3 && it.routine.days == Routine.ALL_DAYS && it.restDays.checked == today + 2 } }!!
            assertEquals(setOf(today + 1, today + 2), activity.restDays.value.days)
            assertEquals(1, now.streak)
        }
    }

    /** Tuesday rests, and the routine changes that day. A trip west makes it Monday again for a while. */
    @Test
    fun aRestDayStaysOneAfterATripWestAcrossMidnight() = runBlocking {
        open(monday, threeDays)
        open(monday + 1, threeDays)
        activity.catchUpRestDays(monday, everyDay)
        activity.catchUpRestDays(monday + 1, everyDay)
        open(monday + 2, everyDay)
        assertEquals(2, streak(monday + 2, everyDay))
    }

    /** The routine in use until a restore says nothing about the days of the one it brings. */
    @Test
    fun aRestoreLeavesTheOldRoutinesRestDayBehind() = runBlocking {
        withTracker(MutableStateFlow(nowMillis())) { tracker, settings, today ->
            settings.update { it.copy(routine = everyDay.copy(days = Routine.ALL_DAYS - Routine.isoDayOf(today))) }
            withTimeout(30_000) { tracker.today.first { it?.status?.routineDay == false && it.restDays.checked == today - 1 } }
            // The progress comes first and the settings after it, as in BackupManager.
            progress.replacing { activity.replace(BackupActivity(routineDays = listOf(today - 1), restDays = emptyList(), restDaysThrough = today - 1)) }
            withTimeout(30_000) { tracker.today.first { it?.doneDays == setOf(today - 1) } }
            settings.update { it.copy(routine = everyDay) }
            tracker.catchUpDays()
            assertEquals(emptySet<Long>(), activity.restDays.value.days)
        }
    }

    /** The card shows this week, and the days before the first one done are part of it. */
    @Test
    fun theWeekKeepsItsRestDaysBeforeTheFirstDayDone() = runBlocking {
        val sunday = monday + 6
        for (done in listOf(emptyList(), listOf(sunday - 2))) {
            progress.replacing { activity.replace(BackupActivity(routineDays = done)) }
            activity.catchUpRestDays(sunday, threeDays)
            val rest = (monday..sunday).filter { activity.restDays.value.isRest(it, threeDays) }
            assertEquals(listOf(monday + 1, monday + 3, monday + 5, monday + 6), rest)
        }
    }

    private suspend fun withTracker(clock: MutableStateFlow<Long>, block: suspend (RoutineTracker, SettingsRepository, Long) -> Unit) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val settings = SettingsRepository(testSettingsStore())
            settings.update { it.copy(onboarded = true, dayStartHour = hour) }
            val tracker = RoutineTracker(db, settings, activity, progress.lessons, scope, clock = { clock.value })
            val today = StudyDay(hour).dayNumber(clock.value)
            // The first look records the rest days of the week before, by the routine it finds.
            withTimeout(30_000) { tracker.today.first { it?.restDays?.checked == today - 1 } }
            block(tracker, settings, today)
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
        }
    }

    /** The first start after the update, and a backup made before it, on any history and any days. */
    @Test
    fun theUpdateMovesNoStreak() = runBlocking {
        val random = Random(3)
        repeat(40) {
            val routine = everyDay.copy(days = (1..7).filter { random.nextInt(3) > 0 }.toSet().ifEmpty { setOf(1) })
            val often = random.nextInt(1, 30)
            val done = (0L until random.nextLong(1, 400)).filter { random.nextInt(often) > 0 }.map { monday + it }
            val today = monday + 400 + random.nextLong(3)
            val recent = done + (monday + 380..today).filter { random.nextInt(often) > 0 && !(it == today && routine.restsOn(today)) }
            progress.replacing { activity.replace(BackupActivity(routineDays = recent)) }
            val before = streakIn120(recent.toSet(), today, routine.days)
            assertEquals(before, streak(today, routine))
            activity.catchUpRestDays(today, routine)
            assertEquals("${routine.days} $recent", before, streak(today, routine))
            progress.flush()
            progress.load()
            assertEquals(before, streak(today, routine))
        }
    }

    /** The same with a routine whose last step was taken out: its days done count, and the days between them don't become rest days. */
    @Test
    fun theUpdateMovesNoStreakOfARoutineWithoutSteps() = runBlocking {
        val empty = Routine(items = emptyList())
        val today = monday + 30
        for (done in listOf((monday + 20 until today).toList(), (monday until today step 3).toList())) {
            progress.replacing { activity.replace(BackupActivity(routineDays = done)) }
            activity.catchUpRestDays(today, empty)
            assertEquals(streakIn120(done.toSet(), today, empty.days), streak(today, empty))
            // From here on its days are rest days, and the streak goes on with the next step.
            val before = streak(today, empty)
            activity.catchUpRestDays(today + 3, empty)
            assertEquals(before, streak(today + 3, empty))
            open(today + 4, everyDay)
            assertEquals(before + 1, streak(today + 4, everyDay))
        }
    }

    /** The streak as 1.2.0 worked it out. */
    private fun streakIn120(doneDays: Set<Long>, today: Long, days: Set<Int>): Int {
        var cursor = if (today in doneDays) today else today - 1
        var run = 0
        var looked = 0
        while (looked < 3_660) {
            looked++
            if (Routine.isoDayOf(cursor) !in days) {
                cursor--
                continue
            }
            if (cursor !in doneDays) break
            run++
            cursor--
        }
        return run
    }

    /**
     * Four years of routines that change every few weeks, days without opening the app, a break of
     * four months, and steps with days of their own. The streak must be what someone with a calendar
     * on the wall would count.
     */
    @Test
    fun yearsOfChangesCountTheSameAsACalendar() = runBlocking {
        val random = Random(11)
        val calendar = HashMap<Long, Char>() // d: done, r: rest, m: missed
        fun counted(today: Long): Int {
            var run = 0
            var day = if (calendar[today] == 'd') today else today - 1
            while (true) {
                when (calendar[day--]) {
                    'd' -> run++
                    'r' -> Unit
                    else -> return run
                }
            }
        }
        fun other(): Routine {
            fun days() = (1..7).filter { random.nextInt(2) == 0 }.toSet().ifEmpty { setOf(1, 4) }
            val lesson = RoutineItem(RoutineKind.NamedLesson, of = "a1-cafe")
            return when (random.nextInt(6)) {
                0 -> everyDay
                4 -> Routine(items = emptyList())
                1 -> everyDay.copy(days = days())
                2 -> Routine(items = listOf(drill.copy(days = days()), RoutineItem(RoutineKind.Topic, 5, "tp-food", days = days()), lesson))
                3 -> Routine(items = listOf(lesson))
                else -> threeDays
            }
        }
        var routine: Routine = threeDays
        var longest = 0
        var today = monday
        repeat(1_460) {
            today++
            val away = it in 700..820 || random.nextInt(9) == 0
            if (away) {
                calendar[today] = if (routine.restsOn(today)) 'r' else 'm'
                return@repeat
            }
            activity.catchUpRestDays(today, routine)
            val finish = !routine.restsOn(today) && random.nextInt(25) > 0
            open(today, routine, finish)
            calendar[today] = if (finish) 'd' else if (routine.restsOn(today)) 'r' else 'm'
            assertEquals("day $it", counted(today), streak(today, routine))
            if (random.nextInt(20) == 0) {
                // Changed in the evening. A day that asked for nothing, before or after the change, is no missed day.
                routine = other()
                if (routine.restsOn(today) && calendar[today] == 'm') calendar[today] = 'r'
                assertEquals("day $it, changed", counted(today), streak(today, routine))
            }
            longest = maxOf(longest, counted(today))
        }
        assertTrue("longest $longest", longest > 12)
        // Kept in the database and in a backup.
        progress.flush()
        val backup = activity.export()
        progress.replacing { activity.clear(pairs = 0) }
        progress.replacing { activity.replace(backup) }
        activity.catchUpRestDays(today, routine)
        assertEquals(counted(today), streak(today, routine))
    }

    @Test
    fun aWrongClockLeavesTheStreakAlone() = runBlocking {
        for (day in monday until monday + 14) open(day, threeDays)
        val now = monday + 14
        open(now, everyDay)
        assertEquals(7, streak(now, everyDay))
        // Back in 1970 after a flat battery, and then right again.
        activity.catchUpRestDays(3, everyDay)
        activity.catchUpRestDays(now, everyDay)
        assertEquals(7, streak(now, everyDay))
        // A month ahead for a while: the days until then are looked at again as they pass.
        activity.catchUpRestDays(now + 30, everyDay)
        activity.catchUpRestDays(now + 1, threeDays)
        assertEquals(now, activity.restDays.value.checked)
        // Years ahead for a moment, and it goes on from yesterday all the same.
        activity.catchUpRestDays(now + 1_500, threeDays)
        activity.catchUpRestDays(now + 2, threeDays)
        open(now + 2, threeDays)
        assertEquals(8, streak(now + 2, threeDays))
        // The weekdays that rested in those years don't rest for a routine chosen since.
        activity.catchUpRestDays(now + 3, threeDays)
        for (day in now + 4..now + 7) open(day, everyDay)
        assertEquals(12, streak(now + 7, everyDay))
        // A Tuesday, opened and missed.
        open(now + 8, everyDay, finish = false)
        activity.catchUpRestDays(now + 9, everyDay)
        assertEquals(0, streak(now + 9, everyDay))
    }

    @Test
    fun aClockFromBeforeTheFirstDayForgivesNoMissedDay() = runBlocking {
        open(monday, everyDay)
        open(monday + 1, everyDay, finish = false)
        open(monday + 2, everyDay)
        assertEquals(1, streak(monday + 2, everyDay))
        // Tuesday is missed. The routine now rests on Tuesdays, and the clock goes to 1970 and back.
        val noTuesday = everyDay.copy(days = Routine.ALL_DAYS - 2)
        activity.catchUpRestDays(3, noTuesday)
        activity.catchUpRestDays(monday + 2, noTuesday)
        assertEquals(1, streak(monday + 2, noTuesday))
    }

    /** The whole way: the tracker sees the day, keeps it, and shows the same streak after the change. */
    @Test
    fun theTrackerKeepsRestDaysAsTheyPass() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val settings = SettingsRepository(testSettingsStore())
            val today = StudyDay(hour).dayNumber(nowMillis())
            val yesterday = Routine.isoDayOf(today - 1)
            val others = Routine.ALL_DAYS - yesterday - Routine.isoDayOf(today)
            settings.update { it.copy(onboarded = true, dayStartHour = hour, routine = everyDay.copy(days = others)) }
            progress.replacing { activity.replace(BackupActivity(routineDays = (today - 6..today - 2).toList())) }
            val tracker = RoutineTracker(db, settings, activity, progress.lessons, scope)
            withTimeout(30_000) { tracker.today.first { it != null && today in it.restDays.days } }
            assertEquals(setOf(today - 1, today), activity.restDays.value.days)
            settings.update { it.copy(routine = everyDay) }
            val changed = withTimeout(30_000) { tracker.today.first { it?.routine?.days == Routine.ALL_DAYS } }!!
            assertEquals(5, changed.streak)
            assertFalse(changed.isRoutineDay(today - 1))
            assertTrue(changed.isRoutineDay(today) && changed.isRoutineDay(today + 1))
            assertEquals(listOf(RoutineStep(RoutineKind.LeOuLa)), changed.status.remaining.map { it.item.step })
        } finally {
            scope.coroutineContext.job.cancelAndJoin()
        }
    }
}
