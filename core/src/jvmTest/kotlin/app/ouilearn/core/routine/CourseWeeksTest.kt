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

import app.ouilearn.core.lessons.GrammarPointFile
import app.ouilearn.core.lessons.GrammarPoints
import java.time.LocalDate
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CourseWeeksTest {
    private val monday = LocalDate.of(2027, 1, 25).toEpochDay()

    /** A course of the weeks named in [weeks], with a dot for a week off and a space for a week that isn't there. */
    private fun course(weeks: String, dated: Boolean = true) = Course(
        "French 102",
        weeks.withIndex().filter { it.value != ' ' }.map { (i, name) ->
            CourseWeek(i + 1, if (dated) monday + 7 * i else null, name.toString(), if (name == '.') emptyList() else listOf(RoutineItem(RoutineKind.Topic, 10, "$name")))
        },
    )

    /** The weeks as [course] takes them, once their numbers and dates agree. A new one is a plus. */
    private fun Course.said(): String {
        val first = weeks.first()
        weeks.forEach { if (it.start != null) assertEquals((it.number - first.number) * 7L, it.start!! - first.start!!, "week ${it.number}") }
        return (1..weeks.last().number).joinToString("") { week(it)?.let { week -> week.about ?: "+" } ?: " " }
    }

    private fun ChangedWeeks?.said() = this?.course?.said()

    @Test
    fun aNewWeekMovesThoseAfterItOnButNoWeekOff() {
        assertEquals("ab+c", course("abc").adding(2).said())
        assertEquals("abc+", course("abc").adding(3).said())
        assertEquals("ab.+cd", course("ab.cd").adding(2).said(), "after the week off that follows")
        assertEquals("a+.bc", course("ab.c").adding(1).said(), "past the week off")
        assertEquals("ab.+", course("ab.").adding(2).said())
        assertEquals("ab.+c", course("ab.c").adding(3).said())
        assertEquals("aabc", course("abc").adding(1, copy = true).said())
        assertEquals("ab.bc", course("ab.c").adding(2, copy = true).said())
        assertEquals("ab+ d", course("ab  d").adding(2).said(), "where the dates leave a week free nothing else moves")
        val added = course("abc").adding(1)!!
        assertEquals(2 to mapOf(1 to 1, 2 to 3, 3 to 4), added.added to added.numbers)
        assertNull(course("abc").adding(4))
        assertNull(course("a".repeat(Course.MAX_WEEKS)).adding(1))
    }

    @Test
    fun withoutDatesAWeekOffMovesLikeAnyOther() {
        assertEquals("ab+.cd", course("ab.cd", dated = false).adding(2).said())
        assertEquals("a.cd", course("ab.cd", dated = false).removing(2, monday).said())
        assertEquals("ac.b", course("a.cb", dated = false).moving(2, later = true).said())
        assertEquals("a.bc", course("ab.c", dated = false).moving(2, later = true).said())
    }

    @Test
    fun theWeeksAfterOneThatIsRemovedMoveUp() {
        val before = monday - 1
        assertEquals("acd", course("abcd").removing(2, before).said())
        assertEquals("ac.d", course("ab.cd").removing(2, before).said())
        assertEquals("abcd", course("ab.cd").removing(3, before).said(), "the week off itself")
        assertEquals("abc", course("abcd").removing(4, before).said())
        assertEquals("a cd", course("abcd").removing(2, monday + 14).said(), "over, so the others keep their time")
        assertEquals("acd", course("abcd").removing(2, monday + 13).said(), "on its last day")
        assertEquals(mapOf(1 to 1, 3 to 2, 4 to 3), course("abcd").removing(2, before)!!.numbers)
        assertNull(course("a").removing(1, before), "the only one")
        assertNull(course("ab").removing(3, before))
    }

    /** One line can stand for a holiday of two weeks. */
    @Test
    fun aLongWeekOffKeepsItsLength() {
        val long = course("ab").let { it.copy(weeks = listOf(it.weeks[0], CourseWeek(2, monday + 7), it.weeks[1].copy(number = 3, start = monday + 21))) }
        fun ChangedWeeks?.starts() = this!!.course.weeks.map { (it.about ?: "-") to (it.start!! - monday) }
        assertEquals(listOf("a" to 0L, "b" to 7L, "-" to 14L), long.moving(2, later = true).starts())
        assertEquals(listOf("-" to 0L, "a" to 14L, "b" to 21L), long.moving(2, later = false).starts())
        assertEquals(listOf("b" to 0L, "-" to 7L, "a" to 21L), long.moving(1, later = true).starts())
        assertEquals(listOf("a" to 0L, "b" to 7L), long.removing(2, monday).starts())
        assertEquals(listOf("a" to 0L, "b" to 14L), long.removing(2, monday + 14).starts(), "its first week is over")
    }

    @Test
    fun aWeekChangesPlacesWithTheNextOneThatHasSteps() {
        assertEquals("bacd", course("abcd").moving(1, later = true).said())
        assertEquals("abdc", course("abcd").moving(4, later = false).said())
        assertEquals("ac.bd", course("ab.cd").moving(2, later = true).said())
        assertEquals("a.bcd", course("ab.cd").moving(3, later = false).said())
        assertEquals("bcda", course("abcd").moving(1, 3).said())
        assertEquals("bc.da", course("ab.cd").moving(1, 3).said())
        assertEquals(course("abcd"), course("abcd").moving(2, 0)?.course)
        assertNull(course("abcd").moving(1, later = false))
        assertNull(course("ab.").moving(2, later = true), "only a week off follows")
        assertNull(course("abcd").moving(2, 3))
        assertNull(course("abcd").moving(5, 1))
    }

    @Test
    fun whateverIsDoneTheWeeksStayInOrderAndCanBePutBack() {
        val random = Random(230)
        repeat(3_000) {
            val length = random.nextInt(2, 12)
            val names = ('a'..'z').take(length).map { if (random.nextInt(4) == 0) '.' else it }.joinToString("").let { if (random.nextInt(3) == 0) it.replaceRange(1, 1, " ") else it }
            val course = course(names, dated = random.nextInt(4) > 0)
            val number = course.weeks.random(random).number
            val changed = when (random.nextInt(3)) {
                0 -> course.adding(number, copy = random.nextBoolean())
                1 -> course.removing(number, monday + random.nextInt(-10, 90))
                else -> course.moving(number, random.nextInt(-4, 5))
            } ?: return@repeat
            val weeks = changed.course.weeks
            assertTrue(weeks.zipWithNext().all { (a, b) -> a.number < b.number && (a.start == null || a.start!! < b.start!!) }, "$names $number: $weeks")
            changed.numbers.forEach { (old, new) -> assertEquals(course.week(old)!!.items, changed.course.week(new)!!.items) }
            assertEquals(weeks.map { it.number }.toSet(), changed.numbers.values.toSet() + listOfNotNull(changed.added))
            assertEquals(course, changed.undone(course, changed.course))
        }
    }

    @Test
    fun whatWasChangedSinceStaysWhenAWeekGoesBack() {
        val course = course("abc")
        val changed = course.removing(1, monday)!!
        val since = changed.course.with(changed.course.week(1)!!.copy(about = "new"))
        assertEquals("anc", changed.undone(course, since)!!.weeks.joinToString("") { it.about!!.take(1) })
        assertEquals(course.weeks.map { it.start }, changed.undone(course, since)!!.weeks.map { it.start })
        assertNull(changed.undone(course, changed.course.adding(1)!!.course), "another week came since")
    }

    /** A message has no higher number than 99. */
    @Test
    fun theNumbersStayInTheirForm() {
        val course = Course(null, listOf(CourseWeek(98), CourseWeek(99)))
        val added = course.adding(99)!!
        assertEquals(listOf(97, 98, 99), added.course.weeks.map { it.number })
        assertEquals(mapOf(98 to 97, 99 to 98) to 99, added.numbers to added.added)
    }

    @Test
    fun withoutDatesAWeekIsFoundByWhatItHolds() {
        val course = course("abc", dated = false)
        fun of(newer: Course) = course.numbersIn(newer).values.toList()
        assertEquals(listOf(1, 3, 4), of(course.adding(1)!!.course))
        assertEquals(listOf(1, 1, 2), of(course.removing(1, monday)!!.course))
        assertEquals(listOf(1, 2, 3), of(course.adding(3, copy = true)!!.course))
        assertEquals(listOf(1, 2, 3), of(course.with(course.week(2)!!.copy(about = "new"))), "a week that changed keeps its number")
        assertEquals(listOf(1, 2, 3), course("abc").numbersIn(course("xabc")).values.toList(), "with dates the calendar tells")
    }

    @Test
    fun aNewStartMovesEveryWeekByAsMuch() {
        val course = course("ab.d")
        val later = course.startingOn(monday + 357)
        assertEquals(listOf(357L, 364L, 371L, 378L), later.weeks.map { it.start!! - monday })
        assertEquals(monday + 357 to monday + 384, later.start to later.end)
        assertEquals(course, later.startingOn(monday))
        val plain = course("ab.d", dated = false)
        assertEquals(plain, course.startingOn(null))
        assertEquals(course, plain.startingOn(monday))
        assertEquals(null to null, plain.start to plain.end)
        assertEquals(course("ab  d").weeks.map { it.start }, course("ab  d", dated = false).startingOn(monday).weeks.map { it.start }, "a number that is left out is a week")
        // A holiday of two weeks stays that long.
        val long = course("abc").let { it.copy(weeks = it.weeks.map { week -> if (week.number == 3) week.copy(start = monday + 28) else week }) }
        assertEquals(listOf(7L, 14L, 35L), long.startingOn(monday + 7).weeks.map { it.start!! - monday })
    }

    /** The plan for the first weeks starts on the day the learner begins, and its lessons come in their order. */
    @Test
    fun aPlanFromTheMiddleOfAWeekCanMoveToAMonday() {
        fun lesson(name: String, day: Int) = RoutineItem(RoutineKind.NamedLesson, of = name, days = setOf(day))
        val plan = Course("A", listOf(CourseWeek(1, monday + 3, items = listOf(lesson("first", 4), lesson("second", 1))), CourseWeek(2, monday + 10)))
        val moved = plan.startingOn(monday + 7)
        assertEquals(listOf(monday + 7, monday + 14), moved.weeks.map { it.start })
        assertEquals(listOf("first" to setOf(1), "second" to setOf(4)), moved.weeks[0].items.map { it.of to it.days })
    }

    @Test
    fun aMessageSaysWhetherItHasEveryWeek() {
        val names = RoutineNames(emptyList(), GrammarPoints(GrammarPointFile(1, emptyList(), emptyList())), emptyList(), emptyList())
        val course = Course("A", listOf(CourseWeek(1, about = "One", items = listOf(RoutineItem(RoutineKind.Reviews, days = Routine.ALL_DAYS))), CourseWeek(2, about = "Two")))
        fun read(message: String) = assertNotNull(CourseForm.read(message, names))
        val message = CourseForm.write(course, names, whole = true)
        assertTrue(message.endsWith("\n:end\n+ weeks | 2"))
        for (sent in listOf(message, message.prependIndent("> "), message.replace("\n", "\r\n"), message.replace("+ weeks", "+ Weeks"), "$message\n\nSee you Monday!")) {
            assertEquals(ReadCourse(course, whole = true), read(sent), sent)
        }
        // Someone took a week out, or wrote one more, and left the last line as it was.
        for (sent in listOf(CourseForm.write(course, names), message.replace("| 2", "| 3"), message.replace("| 2", "|"), message.replace("\nweek 2 | Two", ""))) {
            assertEquals(false, read(sent).whole, sent)
            assertEquals(emptyList(), read(sent).errors, sent)
        }
    }

    @Test
    fun aRoutineReplacedByAWholeMessageHasNoOtherWeeks() {
        val course = course("abcd").copy(later = listOf("+ x | y"))
        assertEquals(course("abc").copy(later = course.later), course.replacedBy(course("abc")))
        assertEquals("abcd", course.updatedBy(course("abc")).said())
        assertEquals("French 102", course.replacedBy(course("a").copy(name = null)).name)
    }

    /** A teacher can say that the dates are the class's. It goes with the message and stays in the note. */
    @Test
    fun datesCanBelongToAClass() {
        val names = RoutineNames(emptyList(), GrammarPoints(GrammarPointFile(1, emptyList(), emptyList())), emptyList(), emptyList())
        val course = Course("A", listOf(CourseWeek(1, 20_465L, "One", listOf(RoutineItem(RoutineKind.Reviews, days = Routine.ALL_DAYS))), CourseWeek(2, 20_472L, "Two")), ofClass = true)
        val message = CourseForm.write(course, names, whole = true)
        assertTrue(message.endsWith("\n:end\n+ weeks | 2\n+ dates | class"))
        for (sent in listOf(message, message.prependIndent("> "), message.replace("\n", "\r\n"), message.replace("+ dates", "+ Dates"), "$message\n\nSee you Monday!")) {
            assertEquals(ReadCourse(course, whole = true), CourseForm.read(sent, names), sent)
        }
        assertEquals(course, CourseForm.read(CourseForm.write(course, names), names)!!.course)
        assertEquals(course.copy(later = listOf("+ x | y")), CourseForm.ofSaved("A", CourseForm.saved(course.copy(later = listOf("+ x | y")), names)))
        assertEquals(false, CourseForm.read(CourseForm.write(course.startingOn(null), names), names)!!.course!!.ofClass)
        // One week of it that comes later says nothing else about the rest, and the whole of it does.
        assertTrue(course.updatedBy(course.copy(ofClass = false)).ofClass)
        assertEquals(false, course.replacedBy(course.copy(ofClass = false)).ofClass)
    }

    @Test
    fun aNewerCopyCanKeepTheDatesOfTheLearner() {
        val monday = 20_465L
        val theirs = course("abc").startingOn(monday)
        val mine = theirs.startingOn(monday + 21)
        assertEquals(mine, mine.datesKeptIn(theirs))
        assertEquals(listOf(monday + 28), mine.datesKeptIn(theirs.copy(weeks = theirs.weeks.subList(1, 2)))!!.weeks.map { it.start })
        assertEquals(null, theirs.datesKeptIn(theirs))
        assertEquals(theirs.startingOn(null), theirs.startingOn(null).datesKeptIn(theirs))
        assertEquals(null, mine.datesKeptIn(theirs.startingOn(null)))
        // The dates are the learner's own, so they aren't those of a class.
        assertEquals(mine, mine.datesKeptIn(theirs.copy(ofClass = true)))
        assertEquals(theirs.startingOn(null), theirs.startingOn(null).datesKeptIn(theirs.copy(ofClass = true)))
    }

    /** A teacher whose class has begun can send only the weeks to come. */
    @Test
    fun aCourseCanBeginAtALaterWeek() {
        val monday = 20_465L
        val late = course("abc").let { it.copy(weeks = it.weeks.map { week -> week.copy(number = week.number + 4) }) }
        val dated = late.startingOn(monday)
        assertEquals(listOf(5 to monday, 6 to monday + 7, 7 to monday + 14), dated.weeks.map { it.number to it.start })
        assertTrue(dated.isUnderWay(monday + 8))
        assertEquals(listOf(5 to monday + 7, 6 to monday + 14, 7 to monday + 21), dated.startingOn(Routine.mondayFor(monday + 8)).weeks.map { it.number to it.start })
        assertEquals(false, dated.copy(weeks = dated.weeks.take(1)).isUnderWay(monday + 8))
    }

    @Test
    fun whoeverHasGoneAheadStaysThere() {
        val monday = 20_465L
        val dated = course("abc").startingOn(monday)
        assertEquals(3, dated.nextFor(monday + 1, inUse = 3)?.number)
        assertEquals(2, dated.nextFor(monday + 8, inUse = 1)?.number)
        assertEquals(2, dated.startingOn(null).nextFor(monday, inUse = 1)?.number)
        // The course is taught again a year later, or only begins a week late.
        val again = dated.startingOn(monday + 364)
        for (day in listOf(monday + 1, monday + 350, monday + 364)) assertEquals(1, again.nextFor(day, inUse = 3, before = dated)?.number)
        assertEquals(3, dated.startingOn(monday + 7).nextFor(monday + 1, inUse = 3, before = dated)?.number)
        assertEquals(listOf(false, false, true, true), listOf(monday - 1, monday + 5, monday + 6, monday + 100).map { dated.isUnderWay(it) })
        assertEquals(listOf(monday, monday, monday + 7), listOf(monday, monday + 5, monday + 6).map(Routine::mondayFor))
    }

    /** A correction to a week that isn't the learner's turn leaves them in the one they are in. */
    @Test
    fun aCorrectedWeekIsOfferedOnlyWhenItIsTheOneToUse() {
        val monday = 20_465L
        val dated = course("abcde").startingOn(monday)
        for (all in listOf(dated, dated.startingOn(null))) {
            fun offered(number: Int, inUse: Int?) = Course(all.name, listOf(all.week(number)!!)).let { all.nextOf(it, all.updatedBy(it), monday + 15, inUse)?.number }
            assertEquals(listOf(null, null, 3, null), listOf(1, 2, 3, 5).map { offered(it, inUse = 3) })
            assertEquals(3, offered(3, inUse = 2))
        }
        // Who uses none of it yet begins where the calendar is, and a week they didn't have is one to go on to.
        val fifth = Course(dated.name, listOf(dated.week(5)!!))
        assertEquals(5, dated.nextOf(fifth, dated, monday + 15, inUse = null)?.number)
        val four = dated.copy(weeks = dated.weeks.take(4))
        assertEquals(5, four.nextOf(fifth, four.updatedBy(fifth), monday + 25, inUse = 4)?.number)
    }
}
