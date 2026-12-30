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

import org.junit.Assert.assertEquals
import org.junit.Test

class CourseDoneTest {
    private fun lesson(id: String, again: Boolean = false) = RoutineItem(RoutineKind.NamedLesson, of = id, again = again)
    private fun text(id: String) = RoutineItem(RoutineKind.NamedText, of = id)
    private fun steps(vararg items: RoutineItem) = items.mapTo(HashSet()) { it.step }

    private val course = Course(
        "French 102",
        listOf(
            CourseWeek(1, items = listOf(RoutineItem(RoutineKind.Reviews), lesson("a"), text("t"))),
            CourseWeek(2, items = listOf(RoutineItem(RoutineKind.Topic, of = "food"), lesson("b"))),
            CourseWeek(3),
            CourseWeek(4, items = listOf(RoutineItem(RoutineKind.Topic, of = "food"), RoutineItem(RoutineKind.Topic, of = "health"), lesson("a", again = true), lesson("c"))),
        ),
    )

    private fun inUse(week: Int) = course.week(week)!!.toUse(course.name, "id")

    private fun CourseDone.numbers() = listOf(done(RoutineKind.NamedLesson), asked(RoutineKind.NamedLesson), done(RoutineKind.NamedText), asked(RoutineKind.NamedText))

    @Test
    fun aLessonInTwoWeeksCountsOnce() {
        assertEquals(listOf(0, 3, 0, 1), course.done(emptySet(), null).numbers())
        assertEquals(listOf(1, 3, 1, 1), course.done(steps(lesson("a"), text("t"), lesson("elsewhere")), inUse(1)).numbers())
    }

    @Test
    fun aLessonDoneBeforeItsWeekCounts() {
        assertEquals(listOf(1, 3, 0, 1), course.done(steps(lesson("c")), inUse(1)).numbers())
    }

    @Test
    fun aLessonToDoAgainWaitsUntilItIs() {
        val done = steps(lesson("a"))
        val week = listOf(course.week(4)!!)
        assertEquals("a later week", 0, course.done(done, inUse(2), week).done.size)
        assertEquals("its week", 0, course.done(done, inUse(4), week).done.size)
        val since = inUse(4).let { routine -> routine.copy(items = routine.items.map { it.copy(again = false) }) }
        assertEquals("done again", 1, course.done(done, since, week).done.size)
        assertEquals("a routine that is over", 1, course.done(done, null, week).done.size)
        // The first time still counts for the whole.
        assertEquals(1, course.done(done, inUse(2)).done.size)
    }

    @Test
    fun aTextThatWasDeletedIsInNeitherNumber() {
        assertEquals(listOf(1, 3, 0, 0), course.done(steps(lesson("a"), text("t")), null) { it.of != "t" }.numbers())
    }

    @Test
    fun eachTopicIsThereOnce() {
        assertEquals(listOf("food", "health"), course.topics())
        assertEquals(emptyList<String>(), course.topics(listOf(course.week(1)!!)))
    }
}
