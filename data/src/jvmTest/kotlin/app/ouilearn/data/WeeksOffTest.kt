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
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.progress.IdChanges
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseForm
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.routineStreak
import java.util.TimeZone
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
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

/** The days of a week off in a course neither break the routine's streak nor add to it. */
class WeeksOffTest {
    private val db = memoryDatabase()
    private val settings = SettingsRepository(testSettingsStore())
    private val notes = Notes(db, Saver.Once) { IdChanges() }
    private val courses = Courses(notes, OwnTexts(notes, settings), ContentRepository(SourceAssets()), settings, ::now)
    private val progress = testProgress(db) { today }
    private val activity get() = progress.activity
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val looks = MutableSharedFlow<Unit>()

    /** 7 December 2026, the Monday of week 1. Week 3 is off. */
    private val monday = 20_794L
    private val off = monday + 14..monday + 20

    @Volatile
    private var today = monday

    @Volatile
    private var hour = 12

    /** The zone of the device, so that a study day is the same day wherever the test runs. */
    private fun now(): Long = (today * 24 + hour) * 3_600_000L - TimeZone.getDefault().getOffset(today * 86_400_000L)

    private val drill = RoutineItem(RoutineKind.LeOuLa, 5, days = Routine.ALL_DAYS)
    private val course = Course("French 102", (1..5).map { CourseWeek(it, monday + 7 * (it - 1), items = if (it == 3) emptyList() else listOf(drill)) })
    private lateinit var id: String

    @Before
    fun setUp() = runBlocking {
        settings.update { it.copy(onboarded = true, dayStartHour = 4) }
        id = courses.keep(course).id
        use(1)
    }

    @After
    fun tearDown() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        progress.flush()
        db.close()
    }

    private suspend fun use(week: Int) = courses.get(id)!!.week(week)!!.toUse(course.name, id).let { plan -> settings.update { it.copy(routine = plan) } }

    private val tracker by lazy { RoutineTracker(db, settings, activity, progress.lessons, scope, clock = ::now, looks = looks) }

    /** The app as it is opened on [day]. */
    private suspend fun open(day: Long): RoutineToday {
        today = day
        val now = scope.async { shown { it.today == day } }
        // A look can come while the tracker starts again for a change of the settings, and be missed.
        while (!now.isCompleted) {
            looks.emit(Unit)
            delay(5)
        }
        return now.await()
    }

    private suspend fun shown(ready: (RoutineToday) -> Boolean): RoutineToday =
        withTimeout(30_000) { tracker.today.first { it != null && it.restDays.checked >= today - 1 && ready(it) } }!!

    private suspend fun finish(day: Long): RoutineToday {
        open(day)
        repeat(5) { activity.recordGenderRight() }
        return shown { day in it.doneDays }
    }

    /** The two weeks before the week off, done every day. */
    private suspend fun twoWeeks() {
        progress.replacing { activity.replace(BackupActivity(routineDays = (monday..monday + 12).toList(), restDays = emptyList(), restDaysThrough = monday + 12)) }
        use(2)
        assertEquals(14, finish(monday + 13).streak)
    }

    @Test
    fun aWeekOffKeepsTheStreakWhetherTheAppIsOpenedOrNot() = runBlocking {
        for (opened in listOf(true, false)) {
            twoWeeks()
            if (opened) for (day in off) {
                val now = open(day)
                assertEquals(14, now.streak)
                assertTrue(now.isWeekOff() && !now.status.routineDay && !now.status.reminds)
                assertFalse(now.isRoutineDay(day))
            }
            // The first day back counts like any other, and one that is missed after it ends the streak.
            assertEquals(14, open(off.last + 1).streak)
            assertEquals(off.toSet(), activity.restDays.value.days)
            use(4)
            assertEquals(15, finish(off.last + 1).streak)
            assertEquals(0, open(off.last + 3).streak)
        }
    }

    /** One line for the two weeks of winter holidays: the next week begins on 4 January. */
    @Test
    fun aHolidayLastsUntilTheNextWeek() = runBlocking {
        courses.replace(id, course.copy(weeks = course.weeks.map { if (it.number > 3) it.copy(start = it.start!! + 7) else it }))
        twoWeeks()
        assertTrue(open(off.first + 8).isWeekOff())
        assertEquals(14, open(off.last + 8).streak)
        assertFalse(shown { true }.isWeekOff())
        assertEquals(0, open(off.last + 9).streak)
    }

    @Test
    fun aDayOfAWeekOffAddsNothing() = runBlocking {
        twoWeeks()
        open(off.first)
        repeat(5) { activity.recordGenderRight() }
        val now = shown { it.status.items.single().complete }
        assertFalse(now.status.complete)
        assertEquals(14, open(off.first + 1).streak)
        assertFalse(off.first in activity.routineDays.value)
    }

    /** Someone who updates in the middle of a week off, having done the routine on its first days. */
    @Test
    fun daysOfAWeekOffThatCountedStillDo() = runBlocking {
        val done = (monday..off.first + 2).toList()
        progress.replacing { activity.replace(BackupActivity(routineDays = done, restDays = emptyList(), restDaysThrough = off.first + 1)) }
        use(2)
        assertEquals(17, open(off.first + 2).streak)
        assertEquals(17, open(off.first + 3).streak)
        assertEquals(17, open(off.last + 1).streak)
    }

    /** Whoever begins the next week early does its steps, and loses nothing by waiting for its date. */
    @Test
    fun theNextWeekUsedEarlyCountsAndMissesNothing() = runBlocking {
        twoWeeks()
        open(off.first + 2)
        use(4)
        shown { it.routine.week == 4 && it.status.routineDay }
        assertEquals(15, finish(off.first + 2).streak)
        assertEquals(15, open(off.last + 1).streak)
        assertFalse(off.first + 2 in activity.restDays.value.days)
    }

    /** The routine that takes the place of the course has its own days from the next one on. */
    @Test
    fun anotherRoutineInTheMiddleOfAWeekOffAsksForItsOwnDays() = runBlocking {
        twoWeeks()
        open(off.first + 1)
        settings.update { it.copy(routine = Routine(items = listOf(drill))) }
        assertEquals(14, shown { it.routine.course == null }.streak)
        assertEquals("the day it changed began as a rest day", 14, open(off.first + 2).streak)
        assertEquals(0, open(off.first + 3).streak)
    }

    /** A course that is only saved, or was deleted, says nothing about the routine in use. */
    @Test
    fun onlyTheCourseInUseHasWeeksOff() = runBlocking {
        val other = course.copy(name = "Other", weeks = course.weeks.map { if (it.number == 3) it.copy(items = listOf(drill)) else it })
        twoWeeks()
        val otherId = courses.keep(other).id
        settings.update { it.copy(routine = other.week(2)!!.toUse(other.name, otherId)) }
        assertFalse(shown { it.routine.course == otherId }.isWeekOff(off.first))
        use(2)
        assertTrue(shown { it.routine.course == id && it.isWeekOff(off.first) }.isWeekOff(off.last))
        val back = courses.delete(id)
        shown { !it.isWeekOff(off.first) }
        back()
        shown { it.isWeekOff(off.first) }
        assertEquals(14, open(off.last + 1).streak)
    }

    /** Deleted on Wednesday, a course no longer says that the rest of the week is off. The days gone by stay as they were. */
    @Test
    fun aCourseDeletedInItsWeekOffIsOverTheNextDay() = runBlocking {
        for (studies in listOf(false, true)) {
            id = courses.keep(course).id
            twoWeeks()
            open(off.first + 2)
            courses.delete(id)
            val deleted = shown { !it.isWeekOff() }
            assertEquals(14, deleted.streak)
            assertFalse(deleted.isWeekOff(off.last))
            assertTrue(open(off.first + 3).status.routineDay)
            assertEquals("the day it was deleted began as a rest day", 14, tracker.today.value!!.streak)
            if (studies) assertEquals(15, finish(off.first + 3).streak)
            assertEquals(if (studies) 15 else 0, open(off.first + 4).streak)
            assertEquals(0, open(off.last + 1).streak)
            assertEquals((off.first..off.first + 2).toSet(), activity.restDays.value.days)
        }
    }

    /** The teacher says on Wednesday that the week is off after all: the days gone by stay as they were. */
    @Test
    fun aWeekThatBecomesOneOffIsOffFromThatDayOn() = runBlocking {
        for ((missed, streak) in listOf(false to 16, true to 0)) {
            courses.replace(id, course.with(course.week(3)!!.copy(items = listOf(drill))))
            twoWeeks()
            open(off.first)
            use(3)
            shown { it.routine.week == 3 }
            finish(off.first)
            if (!missed) finish(off.first + 1)
            open(off.first + 2)
            courses.replace(id, course)
            assertTrue(shown { it.isWeekOff() }.routine.week == 3)
            assertEquals(streak, open(off.last + 1).streak)
        }
    }

    /** A week without a date is off only when the learner gets to it, which the calendar can't tell. */
    @Test
    fun aWeekOffWithoutADateChangesNothing() = runBlocking {
        courses.replace(id, course.copy(weeks = course.weeks.map { it.copy(start = null) }))
        twoWeeks()
        assertFalse(open(off.first).isWeekOff())
        assertEquals(0, open(off.first + 1).streak)
    }

    /** The week begins and ends with the study day, at 4 in the morning. */
    @Test
    fun theNightBelongsToTheDayBefore() = runBlocking {
        twoWeeks()
        hour = 25
        assertFalse(open(off.first - 1).isWeekOff())
        assertTrue(open(off.last).isWeekOff())
        hour = 5
        assertFalse(open(off.last + 1).isWeekOff())
    }

    @Test
    fun aClockSetAheadForgivesNothing() = runBlocking {
        progress.replacing { activity.replace(BackupActivity(routineDays = listOf(monday, monday + 1), restDays = emptyList(), restDaysThrough = monday)) }
        assertEquals(2, open(monday + 1).streak)
        open(off.last)
        assertEquals(2, open(monday + 2).streak)
        assertTrue(activity.restDays.value.days.isEmpty())
        assertEquals("missed", 0, open(monday + 4).streak)
        for (day in monday + 4 until off.first) finish(day)
        assertEquals(10, open(off.first + 3).streak)
        // West across midnight and back.
        assertEquals(10, open(off.first + 2).streak)
        assertEquals(10, open(off.first + 4).streak)
        assertEquals(10, open(off.last + 1).streak)
    }

    /** The routine in use until a restore must not say which days of the backup were rest days. */
    @Test
    fun aRestoreGoesByItsOwnWeeksOff() = runBlocking {
        settings.update { it.copy(routine = Routine(days = setOf(1), items = listOf(drill.copy(days = null)), course = id, week = 1)) }
        open(off.last + 1)
        tracker.beforeRestore()
        progress.replacing { activity.replace(BackupActivity(routineDays = (monday..monday + 12).toList(), restDays = emptyList(), restDaysThrough = monday + 11)) }
        val moved = course.copy(weeks = course.weeks.map { if (it.number == 5) it.copy(items = emptyList()) else it })
        notes.edit(id, moved.name.orEmpty(), CourseForm.saved(moved, courses.names()))
        looks.emit(Unit)
        assertEquals("nothing is worked out before the settings are in", monday + 11, activity.restDays.value.checked)
        use(2)
        tracker.catchUpDays()
        assertTrue(shown { it.isWeekOff(monday + 28) }.routine.week == 2)
        assertEquals(off.toSet(), activity.restDays.value.days)
        assertEquals(NoteKind.Course.name, notes.get(id)!!.kind)
    }

    /** Whatever a learner did under 2.1.0, the streak on the day of the update is at least what it was. */
    @Test
    fun theUpdateShortensNoStreak() = runBlocking {
        val random = Random(5)
        var longer = 0
        repeat(400) {
            val weeks = Course("A", (1..30).map { n -> CourseWeek(n, monday + 7 * (n - 1), items = if (random.nextInt(4) == 0) emptyList() else listOf(drill)) })
            val routine = Routine(days = (1..7).filter { random.nextInt(4) > 0 }.toSet().ifEmpty { setOf(1) }, items = listOf(drill.copy(days = null)), course = "a", week = random.nextInt(1, 31))
            val now = monday + random.nextLong(7, 200)
            val often = random.nextInt(2, 20)
            val done = (monday - 20..now).filter { random.nextInt(often) > 0 }
            // Opened today already, not for some days, or with a backup from before rest days were kept.
            val checked = listOf(now - 1, now - 1 - random.nextLong(1, 20), null).random(random)
            progress.replacing { activity.replace(BackupActivity(routineDays = done)) }
            if (checked != null) activity.catchUpRestDays(checked + 1, routine)
            fun streak() = activity.restDays.value.let { rest -> routineStreak(done.toSet(), now) { rest.isRest(it, routine) } }
            val saved = activity.export()
            activity.catchUpRestDays(now, routine)
            val before = streak()
            progress.replacing { activity.replace(saved) }
            activity.catchUpRestDays(now, routine, weeks.weeksOff)
            assertTrue("$it: ${streak()} after $before", streak() >= before)
            if (streak() > before) longer++
            assertTrue(done.none { day -> day in activity.restDays.value.days && routine.isRoutineDay(Routine.isoDayOf(day)) })
        }
        assertTrue("$longer", longer > 10)
    }
}
