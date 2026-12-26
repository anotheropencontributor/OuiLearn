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

import app.ouilearn.core.deck.Level

/**
 * What the app suggests doing next. Learn and Today both ask here, so they never suggest two
 * different things.
 */
object NextStep {
    /** From this level, a text comes up more often than a lesson. */
    private val MORE_TEXTS_FROM = Level.B2

    /** The lesson that fits the learner best, or null once every lesson is done. */
    fun lesson(lessons: List<Lesson>, learner: Level, done: Set<String>, startedShare: (Lesson) -> Float): Lesson? =
        Lessons.suggest(lessons, learner, done, startedShare, limit = 1).firstOrNull()

    /**
     * Whether someone has barely begun: at A1, with fewer than [BEGUN] lessons and texts [done] in all. A lesson
     * then helps more than anything else, since a text of a hundred words has little in it they can know.
     */
    fun beginning(learner: Level, done: Int): Boolean = learner == Level.A1 && done < BEGUN

    private const val BEGUN = 3

    /**
     * Whether Today suggests a text rather than a lesson on the study day numbered [day]: one day in three, or
     * two from B2, but none while the learner is [beginning]. [done] is as for that.
     */
    fun textDay(learner: Level, day: Long, done: Int): Boolean = when {
        beginning(learner, done) -> false
        learner >= MORE_TEXTS_FROM -> day.mod(3) != 0
        else -> day.mod(3) == 0
    }

    /**
     * The lesson whose grammar or phrases to practise: the last one [finished] (when, by lesson id)
     * that a trainer has something for. Topics alone don't count, as their words aren't what the
     * lesson taught. Lessons with no date go last, the latest in the library first.
     */
    fun practice(lessons: List<Lesson>, finished: Map<String, Long>): Lesson? =
        lessons.filter { it.id in finished && it.practice.hasTrainer }.asReversed().maxByOrNull { finished.getValue(it.id) }
}
