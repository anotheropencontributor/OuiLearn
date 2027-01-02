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

import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineInUse
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.WeeksOff
import app.ouilearn.core.routine.status
import app.ouilearn.data.ReminderSchedule.Says
import app.ouilearn.data.ReminderSchedule.Slot
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.toInstant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderScheduleTest {
    private val zone = TimeZoneContext.System.get("America/Toronto")

    private fun at(text: String): Long = LocalDateTime.parse(text).toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE).toEpochMilliseconds()

    private fun progress(reviewed: Int = 0, due: Int = 0, fresh: Int = 0) =
        TodayProgress(reviewedToday = reviewed, dueNow = due, newAvailable = fresh, newToday = 0, streak = Streak(0, 0, false))

    // 16 December 2026 is a Wednesday (ISO day 3).
    private val wednesday = StudyDay(4, zone).dayNumber(at("2026-12-16T12:00"))

    private fun today(routine: Routine, counts: Map<RoutineStep, Int> = emptyMap()) =
        RoutineToday(routine, routine.status(counts, 3), wednesday, 3, emptySet(), 0)

    @Test
    fun twoWeeksOfRemindersStartAfterNow() {
        val slots = ReminderSchedule.slots(at("2026-12-16T09:00"), listOf(19 * 60, 8 * 60, 8 * 60), dayStartHour = 4, zone = zone)
        assertEquals(27, slots.size)
        assertEquals(at("2026-12-16T19:00"), slots.first().at)
        assertEquals(at("2026-12-17T08:00"), slots[1].at)
        assertEquals(at("2026-12-29T19:00"), slots.last().at)
        assertTrue(slots.first().today)
        assertEquals(wednesday, slots.first().day)
        assertEquals(listOf(wednesday + 1, wednesday + 1), slots.subList(1, 3).map { it.day })
        assertTrue(slots.drop(1).none { it.today })
    }

    @Test
    fun aReminderBeforeTheDayStartsBelongsToTheDayBefore() {
        val slots = ReminderSchedule.slots(at("2026-12-16T23:00"), listOf(60), dayStartHour = 4, zone = zone)
        assertEquals(at("2026-12-17T01:00"), slots.first().at)
        assertTrue(slots.first().today)
        assertEquals(wednesday + 1, slots[1].day)
    }

    @Test
    fun noMoreRemindersThanTheSystemKeeps() {
        val five = listOf(7, 9, 12, 18, 21).map { it * 60 }
        val slots = ReminderSchedule.slots(at("2026-12-16T06:00"), five, dayStartHour = 4, zone = zone)
        assertEquals(ReminderSchedule.MAX, slots.size)
        assertEquals(slots.sortedBy { it.at }, slots)
        assertEquals(at("2026-12-27T21:00"), slots.last().at)
    }

    @Test
    fun aTimeTheClocksSkipStillComes() {
        // Toronto's clocks go from 2 AM to 3 AM on 8 March 2026.
        val slots = ReminderSchedule.slots(at("2026-03-07T12:00"), listOf(2 * 60 + 30), dayStartHour = 4, zone = zone)
        assertEquals(ReminderSchedule.DAYS - 1, slots.size)
        assertEquals(at("2026-03-08T03:30"), slots.first().at)
        assertEquals(at("2026-03-09T02:30"), slots[1].at)
    }

    @Test
    fun todaysReminderSaysWhatIsLeftOfTheRoutine() {
        val routine = Routine(items = listOf(RoutineItem(RoutineKind.Reviews, 25), RoutineItem(RoutineKind.LeOuLa, 15)))
        val settings = Settings(routine = routine, dailyGoal = 25)
        val slot = Slot(at("2026-12-16T19:00"), wednesday, today = true)
        val left = ReminderSchedule.says(slot, settings, today(routine, mapOf(RoutineStep(RoutineKind.Reviews) to 25, RoutineStep(RoutineKind.LeOuLa) to 5)), progress(), 0)
        assertEquals(listOf(RoutineKind.LeOuLa to 10), (left as Says.RoutineLeft).items.map { it.item.kind to it.left })
        val done = today(routine, mapOf(RoutineStep(RoutineKind.Reviews) to 25, RoutineStep(RoutineKind.LeOuLa) to 15))
        assertNull(ReminderSchedule.says(slot, settings, done, progress(), 0))
        // Until the routine has been read there is nothing to say.
        assertNull(ReminderSchedule.says(slot, settings, null, progress(due = 9), 0))
    }

    /** With every card of the day answered before the goal, Today says that the day is done, and so does the widget. */
    @Test
    fun theGoalIsNotAskedForWithoutCardsToReachIt() {
        val routine = Routine(items = listOf(RoutineItem(RoutineKind.Reviews, 25), RoutineItem(RoutineKind.LeOuLa, 15)))
        val cards = routine.copy(items = routine.items.take(1))
        fun says(routine: Routine, progress: TodayProgress) = ReminderSchedule.saysNow(Settings(routine = routine, dailyGoal = 25), today(routine, mapOf(RoutineStep(RoutineKind.Reviews) to 12)), progress)
        assertNull(says(cards, progress(reviewed = 12)))
        fun kinds(says: Says?) = (says as Says.RoutineLeft).items.map { it.item.kind }
        assertEquals(listOf(RoutineKind.LeOuLa), kinds(says(routine, progress(reviewed = 12))))
        for (ready in listOf(progress(reviewed = 12, due = 3), progress(reviewed = 12, fresh = 3))) assertEquals(listOf(RoutineKind.Reviews), kinds(says(cards, ready)))
    }

    @Test
    fun aRestDayStaysQuietOrGoesByTheCards() {
        // Wednesday isn't one of the routine's days.
        val routine = Routine(days = setOf(1, 2), items = listOf(RoutineItem(RoutineKind.Reviews, 25)))
        val quiet = Settings(routine = routine, dailyGoal = 20)
        assertNull(ReminderSchedule.saysNow(quiet, today(routine), progress(due = 12)))
        val everyDay = quiet.copy(routine = routine.copy(remindOnRoutineDaysOnly = false))
        assertEquals(Says.Due(12), ReminderSchedule.saysNow(everyDay, today(routine), progress(due = 12)))
        assertNull(ReminderSchedule.saysNow(everyDay, today(routine), progress(reviewed = 20, due = 12)))
    }

    /** A reminder names only the first few steps, and those of the first routine would leave no word of the others. */
    @Test
    fun ofSeveralRoutinesTheNextStepOfEachComesFirst() {
        fun plan(name: String, vararg kinds: RoutineKind) = Routine(name = name, items = kinds.map { RoutineItem(it, 5) })
        val own = plan("Mine", RoutineKind.LeOuLa, RoutineKind.SmallWords, RoutineKind.Expressions)
        val besides = listOf(plan("A", RoutineKind.LinkingWords, RoutineKind.LeOuLa).copy(beside = 1), plan("B", RoutineKind.Constructions).copy(beside = 2))
        val settings = Settings(routine = own, besideRoutines = besides)
        val inUse = settings.routinesInUse.map { RoutineInUse(it) }
        val standing = today(settings.allRoutines).copy(status = inUse.status(emptyMap(), 3, day = wednesday), inUse = inUse)
        val turns = listOf(RoutineKind.LeOuLa, RoutineKind.LinkingWords, RoutineKind.Constructions, RoutineKind.SmallWords, RoutineKind.Expressions)
        fun kinds(says: Says?) = (says as Says.RoutineLeft).items.map { it.item.kind }
        assertEquals(turns, kinds(ReminderSchedule.saysNow(settings, standing, progress())))
        assertEquals(turns, kinds(ReminderSchedule.says(Slot(at("2026-12-17T19:00"), wednesday + 1, today = false), settings, standing, progress(), 0)))
    }

    @Test
    fun aRoutineWithoutStepsIsRemindedOfItsCards() {
        val routine = Routine(items = emptyList())
        val settings = Settings(routine = routine, dailyGoal = 20)
        assertEquals(Says.Due(12), ReminderSchedule.saysNow(settings, today(routine), progress(due = 12)))
        assertNull(ReminderSchedule.saysNow(settings, today(routine), progress(reviewed = 20, due = 12)))
        assertEquals(Says.Due(40), ReminderSchedule.says(Slot(at("2026-12-17T19:00"), wednesday + 1, today = false), settings, today(routine), progress(), 40))
    }

    /** An iPhone is handed two weeks of reminders at once, so it has to know of the week off before it comes. */
    @Test
    fun aWeekOffIsAsQuietAsARestDay() {
        val lesson = RoutineItem(RoutineKind.NamedLesson, of = "a1-cafe")
        for (items in listOf(listOf(RoutineItem(RoutineKind.LeOuLa, 15)), listOf(lesson))) {
            val routine = Routine(items = items, course = "c", week = 1)
            val before = today(routine).copy(inUse = listOf(RoutineInUse(routine, WeeksOff(mapOf(wednesday + 5..wednesday + 11 to 2)))))
            fun later(settings: Settings) = (1L..13L).filter {
                ReminderSchedule.says(Slot(at("2026-12-16T19:00"), wednesday + it, today = false), settings, before, progress(), 40) is Says.RoutineLeft
            }
            assertEquals(listOf(1L, 2, 3, 4, 12, 13), later(Settings(routine = routine)))
            val everyDay = Settings(routine = routine.copy(remindOnRoutineDaysOnly = false))
            assertEquals(listOf(1L, 2, 3, 4, 12, 13), later(everyDay))
            assertEquals(Says.Due(40), ReminderSchedule.says(Slot(at("2026-12-22T19:00"), wednesday + 6, today = false), everyDay, before, progress(), 40))
        }
    }

    @Test
    fun reminderTimesAreAtMostFiveInOrder() {
        assertEquals(listOf(8 * 60, 19 * 60), ReminderSchedule.times(Settings(reminderTimes = listOf(19 * 60, 8 * 60, 8 * 60))))
        assertEquals(listOf(0, 60, 120, 180, 240), ReminderSchedule.times(Settings(reminderTimes = (6 downTo 0).map { it * 60 })))
        assertEquals(listOf(7 * 60), ReminderSchedule.times(Settings(reminderMinutes = 7 * 60, reminderTimes = emptyList())))
        assertEquals(listOf(0, 24 * 60 - 1), ReminderSchedule.times(Settings(reminderTimes = listOf(-5, 5_000))))
    }

    @Test
    fun aLaterDayHasItsWholeRoutineAndRestDaysStayQuiet() {
        val routine = Routine(days = setOf(1, 2, 3, 4, 5), items = listOf(RoutineItem(RoutineKind.Reviews, 1), RoutineItem(RoutineKind.LeOuLa, 15)))
        val settings = Settings(routine = routine, dailyGoal = 30)
        val thursday = Slot(at("2026-12-17T19:00"), wednesday + 1, today = false)
        val says = ReminderSchedule.says(thursday, settings, today(routine), progress(), 0)
        // Reviews follow the daily goal, as on the routine card.
        assertEquals(listOf(RoutineKind.Reviews to 30, RoutineKind.LeOuLa to 15), (says as Says.RoutineLeft).items.map { it.item.kind to it.left })
        val words = settings.copy(newPerDay = 15, routine = routine.copy(items = listOf(RoutineItem(RoutineKind.Reviews, 1), RoutineItem(RoutineKind.NewWords, 15))))
        fun newWords(most: Int) = (ReminderSchedule.says(thursday, words, today(routine), progress(), 0, newLater = most) as Says.RoutineLeft).items.find { it.item.kind == RoutineKind.NewWords }?.left
        assertEquals("while they wait after a break, a few, and on other days", listOf(null, 2, 15), listOf(0, 2, 15).map { newWords(it) })
        val saturday = Slot(at("2026-12-19T19:00"), wednesday + 3, today = false)
        assertNull(ReminderSchedule.says(saturday, settings, today(routine), progress(), 40))
        val everyDay = settings.copy(routine = routine.copy(remindOnRoutineDaysOnly = false))
        assertEquals(Says.Due(40), ReminderSchedule.says(saturday, everyDay, today(routine), progress(), 40))
    }

    @Test
    fun namedLessonsAreRemindedOfUntilTheyAreDone() {
        val lesson = RoutineStep(RoutineKind.NamedLesson, "a2-doctor")
        val named = Routine(days = setOf(3, 4), items = listOf(RoutineItem(lesson.kind, of = lesson.of)))
        val settings = Settings(routine = named, dailyGoal = 20)
        val slots = listOf(
            Slot(at("2026-12-16T19:00"), wednesday, today = true),
            Slot(at("2026-12-17T19:00"), wednesday + 1, today = false),
            Slot(at("2026-12-18T19:00"), wednesday + 2, today = false),
        )
        fun says(done: Set<RoutineStep>, with: Settings = settings) = slots.map { slot ->
            val today = RoutineToday(named, named.status(emptyMap(), 3, done), wednesday, 3, emptySet(), 0, done = done)
            ReminderSchedule.says(slot, with, today, progress(due = 12), 30)
        }
        // On its days, and quiet on Friday.
        assertEquals(listOf(1, 1, null), says(emptySet()).map { (it as? Says.RoutineLeft)?.items?.single()?.left })
        // With nothing left to name, the reminders go by the cards, still on the learner's own days.
        assertEquals(listOf(Says.Due(12), Says.Due(30), null), says(setOf(lesson)))
        val everyDay = settings.copy(routine = named.copy(remindOnRoutineDaysOnly = false))
        assertEquals(listOf(Says.Due(12), Says.Due(30), Says.Due(30)), says(setOf(lesson), everyDay))
    }

    @Test
    fun aLaterDayHasOnlyItsOwnSteps() {
        val routine = Routine(
            items = listOf(RoutineItem(RoutineKind.LeOuLa, 15, days = setOf(3, 5)), RoutineItem(RoutineKind.Conjugation, 10, of = "Imparfait", days = setOf(4, 5))),
        )
        val settings = Settings(routine = routine)
        fun steps(days: Int) = (ReminderSchedule.says(Slot(at("2026-12-16T19:00"), wednesday + days, today = false), settings, today(routine), progress(), 9) as? Says.RoutineLeft)
            ?.items?.map { it.item.step.key }
        assertEquals(listOf("Conjugation:Imparfait"), steps(1))
        assertEquals(listOf("LeOuLa", "Conjugation:Imparfait"), steps(2))
        assertEquals(null, steps(3))
    }

    /** The 14 days an iPhone is given, over the night of 1 November 2026 when Toronto's clocks go back. */
    @Test
    fun twoWeeksOfDifferentStepsKeepTheirDaysWhenTheClocksChange() {
        val now = at("2026-10-27T10:00")
        val today = StudyDay(4, zone).dayNumber(now)
        assertEquals("a Tuesday", 2, Routine.isoDayOf(today))
        val lesson = RoutineItem(RoutineKind.NamedLesson, of = "a2-doctor", days = setOf(6)).acceptedOn(today)
        val routine = Routine(
            items = listOf(RoutineItem(RoutineKind.LeOuLa, 15, days = setOf(1, 3)), RoutineItem(RoutineKind.Conjugation, 10, of = "Imparfait", days = setOf(3, 7)), lesson),
        ).sanitized()
        val settings = Settings(routine = routine)
        val standing = RoutineToday(routine, routine.status(emptyMap(), 2, day = today), today, 2, emptySet(), 0)
        val slots = ReminderSchedule.slots(now, listOf(19 * 60), dayStartHour = 4, zone = zone)
        assertEquals(ReminderSchedule.DAYS, slots.size)
        assertEquals((0L until ReminderSchedule.DAYS).map { today + it }, slots.map { it.day })
        val said = slots.map { slot ->
            (ReminderSchedule.says(slot, settings, standing, progress(due = 3), 9) as? Says.RoutineLeft)?.items?.joinToString(" ") { it.item.kind.name }.orEmpty()
        }
        val week = listOf("", "LeOuLa Conjugation", "", "", "NamedLesson", "Conjugation NamedLesson", "LeOuLa NamedLesson")
        // Rest days stay quiet. The lesson has a reminder on its Saturday, and is named on the days after it that have one.
        assertEquals(week + listOf("", "LeOuLa Conjugation NamedLesson", "", "", "NamedLesson", "Conjugation NamedLesson", "LeOuLa NamedLesson"), said)
    }

    @Test
    fun withoutARoutineTheReminderGoesByTheCardsAndTheGoal() {
        val settings = Settings(routine = Routine(enabled = false), dailyGoal = 20, newPerDay = 10)
        val now = Slot(at("2026-12-16T19:00"), wednesday, today = true)
        assertEquals(Says.Due(12), ReminderSchedule.says(now, settings, null, progress(reviewed = 5, due = 12), 0))
        assertEquals(Says.Goal(15), ReminderSchedule.says(now, settings, null, progress(reviewed = 5, fresh = 10), 0))
        assertNull(ReminderSchedule.says(now, settings, null, progress(reviewed = 20, due = 12), 0))
        assertNull(ReminderSchedule.says(now, settings, null, progress(reviewed = 5), 0))

        val later = Slot(at("2026-12-17T19:00"), wednesday + 1, today = false)
        // Today's goal being met says nothing about tomorrow.
        assertEquals(Says.Due(8), ReminderSchedule.says(later, settings, null, progress(reviewed = 20), 8))
        assertEquals(Says.Goal(20), ReminderSchedule.says(later, settings, null, progress(reviewed = 20, fresh = 3), 0))
        assertNull(ReminderSchedule.says(later, settings, null, progress(reviewed = 20), 0))
        assertNull(ReminderSchedule.says(later, settings.copy(newPerDay = 0), null, progress(fresh = 3), 0))
    }
}
