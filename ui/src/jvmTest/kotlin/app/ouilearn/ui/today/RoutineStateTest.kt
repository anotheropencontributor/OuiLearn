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

package app.ouilearn.ui.today

import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineInUse
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.WeeksOff
import app.ouilearn.core.routine.status
import app.ouilearn.core.routine.together
import app.ouilearn.data.KeptCourse
import app.ouilearn.data.RoutineToday
import app.ouilearn.data.Settings
import app.ouilearn.ui.share.routineOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** What the routine's card on Today says on each kind of day. */
class RoutineStateTest {
    private val cards = RoutineItem(RoutineKind.Reviews)
    private val verbs = RoutineItem(RoutineKind.Conjugation, target = 10)
    private val gender = RoutineItem(RoutineKind.LeOuLa, target = 15)
    private val lesson = RoutineItem(RoutineKind.NamedLesson, of = "hello")

    /** [day] is Tuesday unless said otherwise. */
    private fun state(routine: Routine, counts: Map<RoutineStep, Int> = emptyMap(), day: Int = 2, done: Set<RoutineStep> = emptySet(), streak: Int = 0) =
        routineState(RoutineToday(routine, routine.status(counts, day, done, day = 0), today = 0, isoDay = day, doneDays = emptySet(), streak = streak, done = done))

    @Test
    fun flashcardsAndNewWordsAreNoStepsOfTheirOwn() {
        assertEquals(RoutineState.OnlyCards((1..7).toSet()), state(Routine()))
        assertEquals(RoutineState.OnlyCards(setOf(1, 3)), state(Routine(days = setOf(1, 3), items = listOf(cards, RoutineItem(RoutineKind.NewWords)))))
        assertEquals(RoutineState.OnlyCards(emptySet()), state(Routine(items = emptyList())))
    }

    @Test
    fun turnedOffItLeavesThePage() = assertNull(state(Routine(enabled = false, items = listOf(cards, verbs))))

    @Test
    fun stepsStillToDoComeFirst() {
        val routine = Routine(items = listOf(cards, gender, verbs, RoutineItem(RoutineKind.Mistakes), RoutineItem(RoutineKind.Lessons)))
        val left = assertIs<RoutineState.StepsLeft>(state(routine, mapOf(gender.step to 15)))
        assertEquals(4, left.steps.size)
        assertEquals(listOf(RoutineKind.Conjugation, RoutineKind.Mistakes, RoutineKind.Lessons), left.shown().map { it.item.kind })
    }

    @Test
    fun theStepsAreDoneWhileCardsStillWait() {
        assertEquals(RoutineState.StepsDone(1, streak = 6), state(Routine(items = listOf(cards, verbs)), mapOf(verbs.step to 10), streak = 6))
    }

    @Test
    fun aDayWithoutStepsNamesTheNextOne() {
        val routine = Routine(items = listOf(cards, verbs.copy(days = setOf(1, 4)), gender.copy(days = setOf(6))))
        assertEquals(RoutineState.NoSteps(cards = true, verbs.step, 4), state(routine))
        assertEquals(RoutineState.NoSteps(cards = true, verbs.step, 1), state(routine, day = 7))
        // A rest day has no steps either, though the routine's page still lists them.
        assertEquals(RoutineState.NoSteps(cards = false, verbs.step, 3), state(Routine(days = setOf(3), items = listOf(cards, verbs))))
    }

    @Test
    fun aWeekOffHasNoStepsToday() {
        val routine = Routine(items = listOf(cards, verbs, lesson), course = "c", week = 1)
        fun on(today: Long, weekOff: Long) = WeeksOff(mapOf(weekOff..weekOff + 6 to 2)).let { off ->
            val day = Routine.isoDayOf(today)
            routineState(RoutineToday(routine, routine.status(emptyMap(), day, off = off.rests(today, routine.week)), today, day, emptySet(), 0, inUse = listOf(RoutineInUse(routine, off))))
        }
        assertEquals(RoutineState.WeekOff, on(today = 4, weekOff = 4))
        assertEquals(RoutineState.WeekOff, on(today = 10, weekOff = 4))
        assertIs<RoutineState.StepsLeft>(on(today = 11, weekOff = 4))
        // The days before it don't promise a step in it.
        val weekdays = routine.copy(items = listOf(verbs.copy(days = setOf(1, 2, 3, 4, 5))))
        val sunday = RoutineToday(weekdays, weekdays.status(emptyMap(), 7), today = 3, isoDay = 7, doneDays = emptySet(), streak = 0, inUse = listOf(RoutineInUse(weekdays, WeeksOff(mapOf(4L..10L to 2)))))
        assertEquals(RoutineState.NoSteps(cards = false, null, null), routineState(sunday))
    }

    @Test
    fun aLessonThatWaitsIsTheNextStepOnItsDay() {
        // Day 0 of the test is a Tuesday, and the lesson comes on Friday.
        val friday = lesson.copy(days = setOf(5), from = 3)
        val state = state(Routine(items = listOf(cards, friday)))
        assertEquals(RoutineState.NoSteps(cards = true, lesson.step, 5), state)
        assertEquals(RoutineState.NoSteps(cards = true, verbs.step, 4), state(Routine(items = listOf(cards, friday, verbs.copy(days = setOf(4))))))
        // On a rest day, a lesson asked for since Monday is there again on the next day with steps.
        val monday = lesson.copy(days = setOf(1), from = -1)
        assertEquals(RoutineState.NoSteps(cards = false, lesson.step, 3), state(Routine(days = setOf(3, 5), items = listOf(monday, verbs))))
    }

    @Test
    fun aRoutineOfNamedStepsEndsOnceTheyAreDone() {
        val routine = Routine(items = listOf(cards, lesson))
        assertIs<RoutineState.StepsLeft>(state(routine))
        assertEquals(RoutineState.Finished, state(routine, mapOf(lesson.step to 1), done = setOf(lesson.step)))
        assertIs<RoutineState.StepsLeft>(state(routine.copy(items = routine.items + verbs), done = setOf(lesson.step)))
        // A lesson done long ago that is to be done again.
        val again = Routine(items = listOf(cards, lesson.copy(again = true)))
        assertIs<RoutineState.StepsLeft>(state(again, done = setOf(lesson.step)))
    }

    /** Opening a short text shows its end, which reads it. Before its day that can't be what the routine asks for. */
    @Test
    fun aTextToReadAgainOnADayIsNotDoneBeforeIt() {
        val text = RoutineItem(RoutineKind.NamedText, of = "candide", days = setOf(5), from = 3)
        val read = mapOf(text.step to 1)
        val again = Routine(items = listOf(cards, text.copy(again = true)))
        assertEquals(listOf(cards.step), again.status(read, isoDay = 2, done = setOf(text.step), day = 0).items.map { it.item.step })
        assertEquals(false, again.status(emptyMap(), isoDay = 5, done = setOf(text.step), day = 3).items.last().complete)
        assertEquals(true, again.status(read, isoDay = 5, done = setOf(text.step), day = 3).items.last().complete)
        // One to read for the first time can be done early.
        assertEquals(true, Routine(items = listOf(cards, text)).status(read, isoDay = 2, done = setOf(text.step), day = 0).items.last().complete)
    }

    @Test
    fun aWeekThatWaitsSaysWhatItStillAsksFor() {
        // Day 0 is a Thursday here, the first of January 1970.
        val course = Course("French 102", listOf(CourseWeek(1, -10, "", listOf(gender)), CourseWeek(2, -3, "", listOf(cards, verbs.copy(days = setOf(4)), lesson, gender.copy(days = setOf(6))))))
        val kept = listOf(KeptCourse("c", course))
        fun left(today: Long = 0, enabled: Boolean = true, counts: Map<RoutineStep, Int> = emptyMap(), done: Set<RoutineStep> = emptySet()): List<RoutineKind> {
            val routine = course.weeks.first().toUse(course.name, "c").copy(enabled = enabled)
            val day = RoutineToday(routine, routine.status(counts, Routine.isoDayOf(today)), today, Routine.isoDayOf(today), emptySet(), 0)
            return startedWeek(day, kept)!!.left(day, counts, done).map { it.item.kind }
        }
        assertEquals(listOf(RoutineKind.Conjugation, RoutineKind.NamedLesson), left())
        assertEquals(listOf(RoutineKind.NamedLesson), left(counts = mapOf(verbs.step to 10)))
        assertEquals(listOf(RoutineKind.Conjugation), left(done = setOf(lesson.step)))
        assertEquals(listOf(RoutineKind.NamedLesson), left(today = 1))
        assertEquals(emptyList(), left(enabled = false))
    }

    /** Several in use on [today], counted as the app does. */
    private fun several(vararg routines: Routine, today: Long = 0, counts: Map<RoutineStep, Int> = emptyMap(), done: Set<RoutineStep> = emptySet()): RoutineToday {
        val inUse = routines.map { RoutineInUse(it) }
        val day = Routine.isoDayOf(today)
        return RoutineToday(together(routines.toList()), inUse.status(counts, day, done, today), today, day, emptySet(), 0, done = done, inUse = inUse)
    }

    @Test
    fun oneRoutineSaysNothingOfWhoseItsStepsAre() {
        assertNull(assertIs<RoutineState.StepsLeft>(state(Routine(items = listOf(cards, verbs)))).whose)
    }

    @Test
    fun theFirstStepsShownAreOneOfEachRoutineInUse() {
        val expressions = RoutineItem(RoutineKind.Expressions)
        val today = several(Routine(items = listOf(cards, verbs, gender, expressions)), Routine(name = "French 102", items = listOf(cards, lesson, gender.copy(target = 20))))
        val state = assertIs<RoutineState.StepsLeft>(routineState(today))
        assertEquals(listOf(verbs.step, lesson.step, gender.step), state.shown().map { it.item.step })
        val whose = state.whose!!
        assertEquals(listOf(null, "French 102"), whose.names)
        assertEquals(listOf(0, 1), whose.asked[gender.step])
        assertEquals(listOf(1), whose.asked[lesson.step])
        // The larger of the two amounts, once.
        assertEquals(20, state.steps.single { it.item.step == gender.step }.item.target)
        // Next for you goes in the same order.
        assertEquals(listOf(verbs.step, lesson.step), dayPlan(today, state).left.take(2).map { it.item.step })
    }

    @Test
    fun eachOfFiveRoutinesHasItsNextStepInTheFirstRound() {
        fun plan(name: String, vararg items: RoutineItem) = Routine(name = name, items = listOf(cards) + items)
        val phrases = RoutineItem(RoutineKind.Expressions)
        val texts = RoutineItem(RoutineKind.Readings, 1)
        val five = arrayOf(plan("A", verbs, gender), plan("B", gender), plan("C", lesson, gender), plan("D", phrases), plan("E", texts, verbs))
        val state = assertIs<RoutineState.StepsLeft>(routineState(several(*five)))
        assertEquals(5, state.whose!!.round)
        assertEquals(setOf(verbs.step, gender.step, lesson.step, phrases.step, texts.step), state.shown(5).mapTo(HashSet()) { it.item.step })
        assertEquals(listOf(0, 1, 2), state.whose.asked[gender.step])
        // One that is done for today needs no line, nor does a second one that asks for the same step next.
        assertEquals(3, assertIs<RoutineState.StepsLeft>(routineState(several(*five.copyOf().also { it[1] = plan("B", verbs) }, counts = mapOf(phrases.step to 100)))).whose!!.round)
    }

    @Test
    fun aRestDayIsOneOnlyWhenEveryRoutineRests() {
        // Day 0 is a Thursday.
        val own = Routine(items = listOf(cards, verbs), days = setOf(1))
        assertEquals(listOf<String?>("French 102"), assertIs<RoutineState.StepsLeft>(routineState(several(own, Routine(name = "French 102", items = listOf(gender))))).whose!!.names)
        // Two of three ask for something, so “both” would be wrong.
        val three = several(own, Routine(name = "French 102", items = listOf(gender))).let { it.copy(inUse = it.inUse + it.inUse.last()) }
        assertEquals(2 to 3, assertIs<RoutineState.StepsLeft>(routineState(three)).whose!!.let { it.names.size to it.inUse })
        assertEquals(RoutineState.NoSteps(cards = false, verbs.step, 1), routineState(several(own, Routine(name = "French 102", items = listOf(gender), days = setOf(2)))))
    }

    @Test
    fun eachRoutineInUseHasItsOwnNewWeek() {
        fun course(name: String) = Course(name, listOf(CourseWeek(1, -10, "", listOf(gender)), CourseWeek(2, -3, "", listOf(verbs))))
        val kept = listOf(KeptCourse("a", course("A")), KeptCourse("b", course("B")))
        fun day(a: Int, b: Int, today: Long = 0) = several(Routine(items = listOf(cards, lesson)), course("A").week(a)!!.toUse("A", "a"), course("B").week(b)!!.toUse("B", "b"), today = today)
        assertEquals("a", startedWeek(day(1, 1), kept)?.kept?.id)
        assertEquals("b", startedWeek(day(2, 1), kept)?.kept?.id)
        assertNull(startedWeek(day(2, 2), kept))
        // What is left once it is used has the steps of the other routines too.
        val before = day(2, 1)
        assertEquals(setOf(lesson.step, verbs.step), startedWeek(before, kept)!!.left(before, emptyMap(), emptySet()).mapTo(HashSet()) { it.item.step })
        assertNull(endedRoutine(day(2, 2, today = 3), kept))
        assertEquals("a", endedRoutine(day(2, 2, today = 4), kept)?.course)
        assertEquals("b", endedRoutine(day(1, 2, today = 4), kept)?.course)
    }

    /** What a learner shares of a course goes by the week they use of it, wherever that stands. */
    @Test
    fun theWeekToShareIsThatOfItsOwnRoutine() {
        val course = CourseWeek(2, null, "", listOf(verbs)).toUse("A", "a").copy(beside = 1)
        val settings = Settings(routine = Routine(items = listOf(gender)), besideRoutines = listOf(course))
        assertEquals(2, settings.routineOf("a")?.week)
        assertNull(settings.routineOf("b"))
        assertNull(settings.copy(routine = settings.routine.copy(enabled = false)).routineOf("a"))
    }
}
