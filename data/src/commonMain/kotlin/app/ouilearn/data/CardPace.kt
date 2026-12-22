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

package app.ouilearn.data

import app.ouilearn.data.db.AnswerTime
import kotlin.math.roundToInt

/**
 * How long one card takes this learner in a day, in milliseconds: one to [review], and a [fresh] one
 * with the steps it goes through on its first day.
 */
data class CardPace(val review: Long, val fresh: Long) {
    /** How long the cards take, in whole minutes and at least one. From ten up it is rounded to five, as it is only a guess. */
    fun minutes(reviews: Int, fresh: Int): Int {
        val minutes = (reviews * review + fresh * this.fresh) / 60_000.0
        return if (minutes < 10) minutes.roundToInt().coerceAtLeast(1) else (minutes / 5).roundToInt() * 5
    }

    companion object {
        /** The answers of fewer days than this say too little. */
        const val DAYS = 3

        /**
         * The pace in [answers]: the median time a card took in a day, all its answers together, for
         * new cards and the others apart. Null before there are [DAYS] days of answers.
         */
        fun of(answers: List<AnswerTime>, day: StudyDay): CardPace? {
            val timed = answers.filter { it.durationMs > 0 }.map { day.dayNumber(it.reviewedAt) to it }
            if (timed.distinctBy { it.first }.size < DAYS) return null
            val (fresh, known) = timed.groupBy { (on, answer) -> Triple(on, answer.entryId, answer.direction) }.values
                .map { card -> card.any { it.second.stateBefore == "New" } to card.sumOf { it.second.durationMs } }
                .partition { it.first }
            val review = median(known.map { it.second })
            val start = median(fresh.map { it.second })
            return CardPace(review ?: start ?: return null, start ?: review ?: return null)
        }

        private fun median(times: List<Long>): Long? {
            if (times.isEmpty()) return null
            val sorted = times.sorted()
            return (sorted[(sorted.size - 1) / 2] + sorted[sorted.size / 2]) / 2
        }
    }
}
