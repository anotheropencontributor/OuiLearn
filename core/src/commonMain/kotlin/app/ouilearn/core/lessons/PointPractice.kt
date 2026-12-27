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

package app.ouilearn.core.lessons

import app.ouilearn.core.mistakes.Drill
import app.ouilearn.core.mistakes.Mistake
import kotlin.random.Random

/** A question on a point of grammar, taken from one of its lessons or of its common mistakes. */
sealed interface PointQuestion {
    /** Tells it from every other question of the point. */
    val key: String

    data class OfLesson(val lesson: Lesson, val exercise: Exercise, override val key: String) : PointQuestion

    data class OfMistake(val mistake: Mistake, val drill: Drill, override val key: String) : PointQuestion
}

/**
 * Rounds on one point of grammar, made of the exercises and drills written for it. No question comes
 * twice until all have been asked: a point with few of them has fewer rounds, not the same one again.
 */
object PointPractice {
    /** The most questions in a round. */
    const val SIZE = 12

    /** The fewest questions worth calling a round. */
    const val FEWEST = 5

    fun questions(lessons: List<Lesson>, mistakes: List<Mistake>): List<PointQuestion> =
        lessons.flatMap { l -> l.exercises.mapIndexed { i, e -> PointQuestion.OfLesson(l, e, "l-${l.id}-$i") } } +
            mistakes.flatMap { m -> m.drills.mapIndexed { i, d -> PointQuestion.OfMistake(m, d, "m-${m.id}-$i") } }

    /** The next round, without the questions [asked] before, or an empty one when too few are left. */
    fun round(all: List<PointQuestion>, asked: Set<String>, random: Random): List<PointQuestion> {
        val left = all.filter { it.key !in asked }
        if (left.size < FEWEST) return emptyList()
        return left.shuffled(random).take(sizeWith(left.size))
    }

    /** How many questions a round takes while [left] of them haven't been asked. */
    fun sizeWith(left: Int): Int =
        // A handful left over by a full round would be too few for the next one, so this one takes them too.
        if (left - SIZE in 1 until FEWEST) left else minOf(left, SIZE)
}
