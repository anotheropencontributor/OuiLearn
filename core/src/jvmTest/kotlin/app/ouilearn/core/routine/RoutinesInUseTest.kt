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

package app.ouilearn.core.routine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Several routines in use at once: what a day asks for, when it is done, and when it is one of rest. */
class RoutinesInUseTest {
    private val cards = RoutineItem(RoutineKind.Reviews)
    private val verbs = RoutineStep(RoutineKind.Conjugation)
    private val gender = RoutineStep(RoutineKind.LeOuLa)
    private val lesson = RoutineStep(RoutineKind.NamedLesson, "a1-cafe")

    /** 1970-01-05 was a Monday. */
    private val monday = 4L

    private fun use(vararg items: RoutineItem, off: LongRange? = null) =
        RoutineInUse(Routine(items = items.toList(), course = "note-${items.size}".takeIf { off != null }, week = 1.takeIf { off != null }).sanitized(), WeeksOff(off?.let { mapOf(it to 1) }.orEmpty()))

    private fun List<RoutineInUse>.on(day: Long, vararg counts: Pair<RoutineStep, Int>, done: Set<RoutineStep> = emptySet()) =
        status(counts.toMap(), Routine.isoDayOf(day), done, day)

    @Test
    fun oneRoutineIsLeftAsItIs() {
        val one = Routine(name = "Mine", days = setOf(1, 3), items = listOf(cards, RoutineItem(RoutineKind.LeOuLa, 10)), goals = listOf(LongGoal(GoalKind.Lessons)))
        assertSame(one, together(listOf(one)))
        for (day in monday..monday + 6) {
            assertEquals(one.status(mapOf(gender to 4), Routine.isoDayOf(day), day = day), listOf(RoutineInUse(one)).on(day, gender to 4))
        }
    }

    @Test
    fun aSharedStepAsksForTheMostThatOneOfThemDoesOnThatDay() {
        val both = listOf(use(RoutineItem(RoutineKind.Conjugation, 5)), use(RoutineItem(RoutineKind.Conjugation, 10, days = setOf(1)), RoutineItem(RoutineKind.LeOuLa, 10, days = setOf(1))))
        assertEquals(listOf(10, 10), both.on(monday).items.map { it.item.target })
        assertEquals(listOf(5), both.on(monday + 1).items.map { it.item.target })
        assertFalse(both.on(monday, verbs to 5, gender to 10).complete)
        assertTrue(both.on(monday, verbs to 10, gender to 10).complete)
        assertTrue(both.on(monday + 1, verbs to 5).complete)
    }

    @Test
    fun aDayIsOneOfRestOnlyWhenAllOfThemRest() {
        val both = listOf(use(RoutineItem(RoutineKind.LeOuLa, 10, days = setOf(1, 3))), use(RoutineItem(RoutineKind.Conjugation, 10, days = setOf(3, 5))))
        assertEquals(listOf(true, false, true, false, true, false, false), (monday..monday + 6).map { both.on(it).routineDay })
        assertEquals(listOf(true, false, true, false, true, false, false), (1..7).map { together(both.map { use -> use.routine }).isRoutineDay(it) })
        // The one that rests has no say in a day of the other.
        assertEquals(listOf(gender), both.on(monday).items.map { it.item.step })
        assertTrue(both.on(monday, gender to 10).complete)
        assertFalse(both.on(monday + 2, gender to 10).complete)
    }

    @Test
    fun aWeekOffInOneCourseLeavesTheOtherAsItIs() {
        val both = listOf(use(RoutineItem(RoutineKind.LeOuLa, 10), off = monday..monday + 6), use(RoutineItem(RoutineKind.Conjugation, 10)))
        val status = both.on(monday, verbs to 10)
        assertEquals(listOf(verbs), status.items.map { it.item.step })
        assertTrue(status.complete)
        assertFalse(both.on(monday + 7, verbs to 10).complete)
        val allOff = both.map { it.copy(routine = it.routine.copy(course = "note", week = 1), weeksOff = both.first().weeksOff) }
        assertFalse(allOff.on(monday).routineDay)
        assertFalse(allOff.on(monday).reminds)
    }

    @Test
    fun aLessonBothAskForIsDoneOnceForBoth() {
        val both = listOf(use(RoutineItem(RoutineKind.NamedLesson, of = "a1-cafe")), use(RoutineItem(RoutineKind.LeOuLa, 10), RoutineItem(RoutineKind.NamedLesson, of = "a1-cafe", days = setOf(4), from = monday + 3)))
        // Asked for by the first of the two that does.
        assertEquals(listOf(lesson, gender), both.on(monday).items.map { it.item.step })
        val after = both.on(monday, lesson to 1, gender to 10, done = setOf(lesson))
        assertEquals(listOf(true, true), after.items.map { it.complete })
        assertTrue(after.namedDone)
        assertFalse(after.finished)
        assertEquals(null, together(both.map { it.routine }).items.first { it.step == lesson }.from)
    }

    @Test
    fun aLessonThatOneWantsAgainIsNotDoneYet() {
        val both = listOf(use(RoutineItem(RoutineKind.NamedLesson, of = "a1-cafe", again = true)), use(RoutineItem(RoutineKind.NamedLesson, of = "a1-cafe"), RoutineItem(RoutineKind.LeOuLa, 10)))
        val before = both.on(monday, done = setOf(lesson))
        assertFalse(before.items.first { it.item.step == lesson }.complete)
        assertTrue(before.items.first { it.item.step == lesson }.item.again)
        assertTrue(both.on(monday, lesson to 1, done = setOf(lesson)).items.first { it.item.step == lesson }.complete)
    }

    @Test
    fun theFirstRoutinesSwitchAndGoalsHoldForAll() {
        val first = Routine(enabled = false, goals = listOf(LongGoal(GoalKind.Lessons)), confetti = false, remindOnRoutineDaysOnly = false)
        val all = together(listOf(first, use(RoutineItem(RoutineKind.LeOuLa, 10)).routine))
        assertEquals(listOf(false, false, false), listOf(all.enabled, all.confetti, all.remindOnRoutineDaysOnly))
        assertEquals(first.goals, all.goals)
        assertFalse(listOf(RoutineInUse(first), use(RoutineItem(RoutineKind.LeOuLa, 10))).on(monday).routineDay)
    }

    @Test
    fun theOneInUseBesideIsReadAsSavedByAVersionThatDoesNotKnowOfIt() {
        val beside = Routine(name = "French 102", items = listOf(cards), beside = 1)
        val text = Routine.encodeAll(listOf(beside, Routine(name = "Later", items = listOf(cards))))
        assertEquals(listOf(1, null), Routine.decodeAll(text).map { it.beside })
        assertTrue("\"beside\":1" in text)
        // An empty one is still in use, and one with nothing but steps of a later version isn't.
        assertEquals(listOf(emptyList()), Routine.decodeAll("""[{"name":"New","items":[],"beside":2}]""").map { it.items })
        assertEquals(emptyList(), Routine.decodeAll("""[{"name":"New","items":[{"kind":"Dictation"}],"beside":2}]"""))
        assertEquals(emptyList(), Routine.decodeAll("""[{"name":"New","items":[]}]"""))
    }

    @Test
    fun oneWithoutStepsYetKeepsNothingOpen() {
        val both = listOf(use(), use(RoutineItem(RoutineKind.LeOuLa, 10, days = setOf(1))))
        assertTrue(both.on(monday, gender to 10).complete)
        assertFalse(both.on(monday + 1).reminds)
    }

    @Test
    fun theFullestDayCountsAStepTheyShareOnce() {
        val mine = Routine(items = listOf(cards, RoutineItem(RoutineKind.LeOuLa, 10), RoutineItem(RoutineKind.Conjugation, 5, days = setOf(1))))
        val course = Routine(items = listOf(cards, RoutineItem(RoutineKind.LeOuLa, 15, days = setOf(2)), RoutineItem(RoutineKind.Mistakes, 1, days = setOf(2)), RoutineItem(RoutineKind.NamedLesson, of = "a1-cafe")))
        assertEquals(2, fullestDay(listOf(mine), emptySet()))
        assertEquals(3, fullestDay(listOf(mine, course), emptySet()))
        assertEquals(2, fullestDay(listOf(mine, course), setOf(lesson)))
    }

    @Test
    fun onlySeveralWithoutANameHaveNumbers() {
        val (a, b) = List(2) { Routine(items = listOf(cards)) }
        val named = Routine(name = "French 102", items = listOf(cards))
        assertEquals(listOf(1, null, 2), listOf(a, named, b).numbers())
        assertEquals(listOf(null, null), listOf(named, b).numbers())
    }
}
