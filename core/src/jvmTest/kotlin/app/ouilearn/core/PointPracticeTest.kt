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

import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.PointPractice
import app.ouilearn.core.mistakes.Mistakes
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PointPracticeTest {
    private val dir = generateSequence(File("").absoluteFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }.first { it.isDirectory }
    private val lessons = Lessons.parse(File(dir, "lessons.json").readText()).lessons.associateBy { it.id }
    private val mistakes = Mistakes.parse(File(dir, "mistakes.json").readText()).mistakes
    private val points = GrammarPoints.parse(File(dir, "points.json").readText()).points

    private fun questions(id: String) = points.first { it.id == id }.let { point ->
        PointPractice.questions(point.lessons.map(lessons::getValue), mistakes.filter { it.id in point.mistakes })
    }

    @Test
    fun everyPointHasARound() {
        for (point in points) {
            val all = questions(point.id)
            assertEquals(all.size, all.distinctBy { it.key }.size, point.id)
            val round = PointPractice.round(all, emptySet(), Random(1))
            assertTrue(round.size >= PointPractice.FEWEST, point.id)
            assertEquals(PointPractice.sizeWith(all.size), round.size, "${point.id}, as its page says")
        }
    }

    @Test
    fun noQuestionComesTwiceAndNoneIsLeftOut() {
        for (point in points) {
            val all = questions(point.id)
            val asked = LinkedHashSet<String>()
            while (true) {
                val round = PointPractice.round(all, asked, Random(asked.size))
                if (round.isEmpty()) break
                assertTrue(round.size in PointPractice.FEWEST..PointPractice.SIZE + PointPractice.FEWEST, "${point.id}: ${round.size}")
                for (q in round) assertTrue(asked.add(q.key), "${point.id} asks ${q.key} again")
            }
            assertEquals(all.map { it.key }.toSet(), asked, point.id)
        }
    }

    @Test
    fun tooFewQuestionsMakeNoRound() {
        val few = questions("imparfait").take(PointPractice.FEWEST - 1)
        assertEquals(emptyList(), PointPractice.round(few, emptySet(), Random(1)))
    }
}
