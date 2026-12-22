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
 * What changes for a learner who is back from a break: a study day after at least [DAYS] whole
 * ones without an answer, with more than twice their daily goal waiting. Until what waits is down to the
 * goal, the app offers as many cards as the goal at a time, the likeliest to be remembered first, and
 * new words can wait ([Settings.newWaitAfterBreak]).
 */
object AfterBreak {
    /**
     * Whole study days without an answer that make a break. Someone who studies every Saturday has six
     * of them each week, and isn't away.
     */
    const val DAYS = 7

    /** Whether [days] study days since the last answer make a break, today being one of them. */
    fun away(days: Long): Boolean = days > DAYS

    /**
     * Whether the break still holds with [waiting] cards. The first answer after it makes the last one
     * recent again, so from then on it goes by what was [noted] ([Settings.afterBreak]).
     */
    fun holds(waiting: Int, dailyGoal: Int, noted: Boolean, away: Boolean): Boolean {
        val goal = dailyGoal.coerceAtLeast(1)
        return (noted && waiting > goal) || (away && waiting > goal * 2L)
    }

    /**
     * The first [goal] cards of a session with this many cards in their [learning] steps, [reviews], and
     * [fresh] new cards.
     */
    fun batch(learning: Int, reviews: Int, fresh: Int, goal: Int): Offered {
        val size = goal.coerceAtLeast(1)
        val rest = (size - learning).coerceAtLeast(0)
        val new = interleave(List(reviews) { false }, List(fresh) { true }).take(rest).count { it }
        return Offered(due = minOf(size, learning + reviews + fresh) - new, fresh = new)
    }
}

/** The last study day with an answer before today: how long ago it was, and how many [cards] were answered. */
data class StudiedDay(val daysAgo: Int, val cards: Int)

/** [fresh] spread evenly among [reviews], as a session shows them. */
internal fun <T> interleave(reviews: List<T>, fresh: List<T>): List<T> {
    if (fresh.isEmpty()) return reviews
    if (reviews.isEmpty()) return fresh
    val gap = (reviews.size / (fresh.size + 1)).coerceAtLeast(1)
    val out = ArrayList<T>(reviews.size + fresh.size)
    var f = 0
    reviews.forEachIndexed { i, card ->
        if (i > 0 && i % gap == 0 && f < fresh.size) out += fresh[f++]
        out += card
    }
    while (f < fresh.size) out += fresh[f++]
    return out
}
