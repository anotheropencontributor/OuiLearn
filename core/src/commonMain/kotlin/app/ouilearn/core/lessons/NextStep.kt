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
    /** The lesson that fits the learner best, or null once every lesson is done. */
    fun lesson(lessons: List<Lesson>, learner: Level, done: Set<String>, startedShare: (Lesson) -> Float): Lesson? =
        Lessons.suggest(lessons, learner, done, startedShare, limit = 1).firstOrNull()

    /**
     * The lesson whose grammar or phrases to practise: the last one [finished] (when, by lesson id)
     * that a trainer has something for. Topics alone don't count, as their words aren't what the
     * lesson taught. Lessons with no date go last, the latest in the library first.
     */
    fun practice(lessons: List<Lesson>, finished: Map<String, Long>): Lesson? =
        lessons.filter { it.id in finished && it.practice.hasTrainer }.asReversed().maxByOrNull { finished.getValue(it.id) }
}
