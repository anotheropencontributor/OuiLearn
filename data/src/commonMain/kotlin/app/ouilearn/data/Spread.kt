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

/**
 * The reviews that wait after a break, spread over the coming study days: at most [perDay] of them a day,
 * for about [days] days. It only holds back what a day shows, like the daily maximum, so no card's
 * schedule changes and the reviews still held can be had at any time. The number a day stays as it was
 * chosen. A day missed or cut short makes the spread longer, never the next day larger.
 */
data class Spread(val perDay: Int, val days: Int) {
    companion object {
        /** With fewer reviews than this many times the daily goal, a few days are enough without a plan. */
        private const val WORTH_IT = 3

        /**
         * A day has at least a ninth of what waits. Reviews done come back within days or weeks, so with
         * fewer the pile hardly shrinks: at a twentieth a day it takes two months, and at a ninth three weeks.
         */
        private const val SHARES = 9

        /** The reviews it takes to get through one that waits, with those that come due meanwhile, as simulated learners had them. */
        private const val EACH = 2.5

        /** Tidier to read than 27 or 53 a day, and the count of days is a guess anyway. */
        private const val STEP = 5

        /**
         * The spread to offer for [waiting] reviews, or null when it would change nothing: with too few of
         * them, or when the [most] a day has room for is no more than that.
         */
        fun offer(waiting: Int, dailyGoal: Int, most: Int): Spread? {
            val goal = dailyGoal.coerceAtLeast(1)
            if (waiting < goal.toLong() * WORTH_IT) return null
            val perDay = (maxOf(goal, ceil(waiting.toDouble() / SHARES)) + STEP - 1) / STEP * STEP
            if (perDay >= most) return null
            return Spread(perDay, days(waiting, perDay))
        }

        /** About how many study days [waiting] reviews take at [perDay]. */
        fun days(waiting: Int, perDay: Int): Int = ceil(waiting * EACH / perDay.coerceAtLeast(1))

        /** The most reviews of a day: the daily maximum, or the day's part of those that are [spread]. */
        internal fun mostReviews(settings: Settings, spread: Int?): Int = minOf(settings.maxReviewsPerDay, spread ?: Int.MAX_VALUE)

        /** What the learner has settled on for the break after the answer at [from], or null when they haven't been asked or said no. */
        internal fun chosen(settings: Settings, from: Long?): Int? =
            settings.spreadPerDay?.takeIf { from != null && settings.spreadAfter == from }?.let { maxOf(it, settings.dailyGoal) }

        /**
         * [settings] with [perDay] reviews a day for the break after the answer at [from], or with everything
         * ready at once for null. New words wait meanwhile, and nobody is asked at once whether they should come back.
         */
        fun choose(settings: Settings, from: Long, perDay: Int?, now: Long): Settings =
            if (perDay == null) settings.copy(spreadAfter = from, spreadPerDay = null)
            else settings.copy(spreadAfter = from, spreadPerDay = perDay, newWordsBack = null, newWordsLater = now)

        private fun ceil(value: Double): Int = kotlin.math.ceil(value).toInt()
    }
}
