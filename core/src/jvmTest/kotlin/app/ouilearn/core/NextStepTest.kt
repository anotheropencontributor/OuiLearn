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

package app.ouilearn.core

import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.NextStep
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.text.VerbTense
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NextStepTest {
    private fun lesson(id: String, level: Level = Level.A1, practice: Practice = Practice()) =
        Lesson(id = id, level = level, title = id, goal = id, tip = id, practice = practice)

    private val lessons = listOf(
        lesson("hello"),
        lesson("gender", practice = Practice(gender = true)),
        lesson("food", practice = Practice(topics = listOf("food"))),
        lesson("past", Level.A2, Practice(tenses = listOf(VerbTense.PasseCompose.name))),
        lesson("linking", Level.B1, Practice(linking = listOf("some-id"))),
    )

    @Test
    fun theNextLessonIsOneAtTheLearnersLevelUntilAllAreDone() {
        assertEquals("hello", NextStep.lesson(lessons, Level.A1, emptySet()) { 0f }?.id)
        assertEquals("past", NextStep.lesson(lessons, Level.A2, setOf("hello")) { 0f }?.id)
        assertNull(NextStep.lesson(lessons, Level.A1, lessons.map { it.id }.toSet()) { 0f })
    }

    @Test
    fun practiceIsTheLastFinishedLessonATrainerHasSomethingFor() {
        assertNull(NextStep.practice(lessons, emptyMap()))
        assertNull(NextStep.practice(lessons, mapOf("hello" to 5, "food" to 6)))
        assertEquals("gender", NextStep.practice(lessons, mapOf("gender" to 4, "past" to 3, "food" to 9))?.id)
        assertEquals("linking", NextStep.practice(lessons, mapOf("gender" to 4, "linking" to 5))?.id)
    }

    @Test
    fun aLessonWithNoDateComesAfterThoseWithOne() {
        assertEquals("gender", NextStep.practice(lessons, mapOf("gender" to 1, "past" to 0, "linking" to 0))?.id)
        assertEquals("linking", NextStep.practice(lessons, mapOf("gender" to 0, "past" to 0, "linking" to 0))?.id)
    }

    /** A tense this version doesn't know is no practice: Conjugation would open on nothing. */
    @Test
    fun anUnknownTenseIsNothingToPractise() {
        assertNull(NextStep.practice(listOf(lesson("new", practice = Practice(tenses = listOf("Unheard")))), mapOf("new" to 1)))
    }

    @Test
    fun fromB2ATextComesUpMoreOftenThanALesson() {
        fun texts(level: Level) = (0L until 30L).count { NextStep.textDay(level, it, done = 3) }
        assertEquals(listOf(10, 10, 10, 20, 20, 20), Level.entries.map(::texts))
        // A clock set before 1970 has days below zero.
        assertEquals(10, (-30L until 0L).count { NextStep.textDay(Level.A1, it, done = 3) })
    }

    @Test
    fun theFirstThreeThingsAtA1AreLessons() {
        for (done in 0..2) assertTrue((0L until 30L).none { NextStep.textDay(Level.A1, it, done) }, "$done done")
        // At any other level the learner can read something already.
        assertEquals(10, (0L until 30L).count { NextStep.textDay(Level.A2, it, done = 0) })
        assertFalse(NextStep.beginning(Level.A1, done = 3))
    }
}
