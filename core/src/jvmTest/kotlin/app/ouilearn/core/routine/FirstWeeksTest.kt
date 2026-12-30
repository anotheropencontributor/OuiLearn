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

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.NextStep
import app.ouilearn.core.reading.Reading
import app.ouilearn.core.reading.ReadingLibrary
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.text.VerbTense
import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FirstWeeksTest {
    private fun read(name: String) =
        generateSequence(File("").canonicalFile) { it.parentFile }.map { File(it, "app/src/main/assets/deck/$name.json") }.first { it.isFile }.readText()

    private val lessons by lazy { Lessons.parse(read("lessons")).lessons }
    private val texts by lazy { Reading.parse(read("reading")).texts }
    private val names by lazy { RoutineNames(lessons, GrammarPoints.parse(read("points")), texts, DeckParser.parse(read("topics")).topics, emptyMap()) }
    private val monday = LocalDate.of(2027, 1, 25).toEpochDay()
    private val about = listOf("Finding a rhythm", "A little more")

    private fun plan(level: Level, today: Long = monday, done: Set<String> = emptySet(), read: Set<String> = emptySet(), region: Region = Region.France): Course =
        FirstWeeks(level, region, lessons, texts, done, read) { 0f }.startingOn(today, "Two weeks to get going", about)

    /** What each day of [week] asks for besides the cards, from the day it starts on. */
    private fun days(week: CourseWeek): List<List<RoutineKind>> = (0..6L).map { day ->
        val iso = Routine.isoDayOf(week.start!! + day)
        week.items.filter { it.kind != RoutineKind.Reviews && iso in it.days.orEmpty() }.map { it.kind }
    }

    private fun practice(course: Course): List<Pair<RoutineKind, String?>> =
        course.weeks.map { week -> week.items.single { !it.kind.named && !it.kind.linked }.let { it.kind to it.of } }

    @Test
    fun theCardsAreOnEveryDayAndMostDaysAddOneThing() {
        for (level in Level.entries) for (start in monday..monday + 6) {
            val course = plan(level, start)
            assertEquals(listOf(start, start + 7), course.weeks.map { it.start })
            for (week in course.weeks) {
                assertEquals(RoutineItem(RoutineKind.Reviews, days = Routine.ALL_DAYS), week.items.first())
                val days = days(week)
                assertTrue(days.all { it.size <= 1 }, "$level: $days")
                assertTrue(days.zipWithNext().none { (a, b) -> a.isNotEmpty() && a == b }, "$level: $days")
                assertTrue(week.items.size <= Routine.MAX_ITEMS)
                // The steps are in the order of the days.
                val first = week.items.drop(1).map { item -> (0..6L).first { Routine.isoDayOf(week.start!! + it) in item.days.orEmpty() } }
                assertEquals(first.sorted(), first)
            }
            assertEquals(listOf(6, 7), course.weeks.map { week -> days(week).count { it.isNotEmpty() } })
            assertEquals(course.weeks.flatMap { it.items }.filter { it.kind.named }.distinctBy { it.step }.size, course.weeks.sumOf { week -> week.items.count { it.kind.named } })
        }
    }

    @Test
    fun itSuitsTheLevel() {
        fun kinds(level: Level) = plan(level).weeks.map { days(it).flatten().groupingBy { kind -> kind }.eachCount() }
        assertEquals(listOf(3 to 1, 3 to 2), kinds(Level.A1).map { it[RoutineKind.NamedLesson] to it[RoutineKind.NamedText] })
        assertEquals(listOf(2 to 2, 2 to 3), kinds(Level.B2).map { it[RoutineKind.NamedLesson] to it[RoutineKind.NamedText] })
        // Nobody conjugates before the lesson that shows how.
        val present = Lessons.teaching(VerbTense.Present, lessons)!!.id
        val conjugation = RoutineKind.Conjugation to VerbTense.Present.name
        assertEquals(listOf(RoutineKind.LeOuLa to null, RoutineKind.Expressions to null), practice(plan(Level.A1)))
        assertEquals(listOf(RoutineKind.LeOuLa to null, conjugation), practice(plan(Level.A1, done = setOf(present))))
        assertEquals(listOf(RoutineKind.Conjugation to null, RoutineKind.SmallWords to null), practice(plan(Level.A2)))
        val inTheFirstWeek = generateSequence(emptySet<String>()) { done -> done + NextStep.lesson(lessons, Level.A1, done) { 0f }!!.id }
            .map { plan(Level.A1, done = it) }.first { course -> course.weeks.first().items.any { it.of == present } }
        assertEquals(conjugation, practice(inTheFirstWeek).last())
        for (level in Level.entries - Level.C2) {
            val named = plan(level).weeks.flatMap { it.items }
            assertTrue(named.filter { it.kind == RoutineKind.NamedText }.all { item -> texts.single { it.id == item.of }.let { it.level == level && !it.paged } }, "$level")
            assertTrue(named.filter { it.kind == RoutineKind.NamedLesson }.all { item -> lessons.single { it.id == item.of }.level == level }, "$level")
        }
    }

    @Test
    fun oneTextAWeekIsAboutCulture() {
        for (level in Level.entries - Level.C1 - Level.C2) for (region in listOf(Region.France, Region.Quebec)) {
            val perWeek = plan(level, region = region).weeks.map { week -> week.items.filter { it.kind == RoutineKind.NamedText }.map { item -> texts.single { it.id == item.of } } }
            // The first text a beginner is asked to read is one of the shortest.
            val (easy, withCulture) = if (level == Level.A1) perWeek.take(1) to perWeek.drop(1) else emptyList<List<ReadingText>>() to perWeek
            assertTrue(easy.flatten().all { it.culture == null && it.minutes <= 1 }, "$level, $region")
            assertTrue(withCulture.all { week -> week.last().culture != null && ReadingLibrary.suits(week.last(), region) }, "$level, $region")
        }
    }

    @Test
    fun itGoesOnFromWhatIsDone() {
        val first = plan(Level.A1).weeks.flatMap { it.items }
        val lesson = first.first { it.kind == RoutineKind.NamedLesson }.of!!
        val text = first.first { it.kind == RoutineKind.NamedText }.of!!
        assertEquals(NextStep.lesson(lessons, Level.A1, emptySet()) { 0f }?.id, lesson)
        val later = plan(Level.A1, done = setOf(lesson), read = setOf(text)).weeks.flatMap { it.items }
        assertTrue(later.none { it.of == lesson || it.of == text })
        assertEquals(first.size, later.size)
        // An everyday text of the learner's own region comes first.
        for (region in listOf(Region.France, Region.Quebec)) {
            val read = plan(Level.B1, region = region).weeks.flatMap { it.items }.filter { it.kind == RoutineKind.NamedText }.map { item -> texts.single { it.id == item.of } }
            assertTrue(read.all { ReadingLibrary.suits(it, region) }, "$region")
        }
        // With everything done, only the practice is left.
        val all = FirstWeeks(Level.B1, Region.France, lessons, texts, lessons.map { it.id }.toSet(), texts.map { it.id }.toSet()) { 1f }.startingOn(monday, "", about)
        assertTrue(all.weeks.all { week -> week.items.map { it.kind.named }.none { it } && week.items.size == 2 })
    }

    @Test
    fun aWeekStartsOnAnyDay() {
        for (start in monday..monday + 6) {
            val course = plan(Level.A2, start)
            for (week in course.weeks) {
                val used = week.toUse(course.name, "note-1")
                val from = used.items.filter { it.kind.named }.map { it.from!! }
                assertEquals(from.sorted(), from)
                assertTrue(from.all { it in week.start!!..week.start + 6 }, "$start: $from")
                assertTrue(used.items.filter { it.kind.named }.all { it.days == setOf(Routine.isoDayOf(it.from!!)) })
                assertTrue(week.has(used))
            }
            assertEquals(listOf(1, 1, 2, 2, null), listOf(0, 6, 7, 13, 14).map { course.weekAt(start + it)?.number })
            assertEquals(null, course.started(start + 6, inUse = 1)?.number)
            assertEquals(2, course.started(start + 7, inUse = 1)?.number)
        }
    }

    /** It is kept with its dates, and sent without them unless it starts on a Monday, since a message says only those. */
    @Test
    fun itIsKeptAndSentWhole() {
        for (start in monday..monday + 6) {
            val course = plan(Level.B2, start)
            assertEquals(course, CourseForm.ofSaved(course.name.orEmpty(), CourseForm.saved(course, names)))
            val read = assertNotNull(CourseForm.read(CourseForm.write(course, names), names))
            assertEquals(emptyList(), read.errors)
            if (start == monday) assertEquals(course, read.course) else {
                assertEquals(listOf(null, null), read.course!!.weeks.map { it.start })
                // The same steps on the same days, but whoever gets it begins with the first lesson and the first text.
                for ((sent, got) in course.weeks zip read.course!!.weeks) {
                    assertEquals(sent.items.map { it.step }, got.items.map { it.step })
                    assertEquals(sent.items.mapNotNull { it.days }.flatten().sorted(), got.items.mapNotNull { it.days }.flatten().sorted())
                    for (same in got.items.filter { it.kind.named }.groupBy { it.kind }.values) assertEquals(same.map { it.days!!.single() }.sorted(), same.map { it.days!!.single() })
                }
            }
        }
    }
}
