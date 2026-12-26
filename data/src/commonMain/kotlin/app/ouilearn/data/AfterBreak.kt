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
 * new words can wait ([Settings.newWaitAfterBreak]). A learner can still take them in a session of
 * new cards alone, and is asked after [ASK_DAYS] whether a few a day should come back.
 */
object AfterBreak {
    /**
     * Whole study days without an answer that make a break. Someone who studies every Saturday has six
     * of them each week, and isn't away.
     */
    const val DAYS = 7

    /**
     * Study days after the return, or after the learner last let new words wait, until Today asks whether
     * they should come back. With a large pile, getting down to the goal can take months.
     */
    const val ASK_DAYS = 14

    /** The most new cards a day that come back at the learner's word. */
    private const val NEW_PER_DAY = 5

    /**
     * How many new cards a day come back at the learner's word: two for each 25 of the [dailyGoal], and no
     * more than the [usual] number. Each new card brings about ten answers in the months after it. For
     * someone who does as many cards as their goal, more than this makes the pile grow again.
     */
    fun few(usual: Int, dailyGoal: Int): Int = minOf(usual, ((dailyGoal * 2L + 12) / 25).toInt().coerceIn(1, NEW_PER_DAY))

    /**
     * Whether the learner has asked for new words again after the break that [settings] have noted. Someone
     * who is [away] again is coming back from another one.
     */
    fun newWordsBack(settings: Settings, away: Boolean): Boolean =
        !away && settings.afterBreak != null && settings.newWordsBack == settings.afterBreak

    /** Whether new words wait during a break, all but the [few] a learner has asked for. Those last until it ends. */
    fun newWait(settings: Settings, away: Boolean): Boolean =
        settings.pauseNewWhenBehind && settings.newWaitAfterBreak ?: newWordsBack(settings, away)

    /**
     * The new cards of a study day, fewer or none while they wait after a break. They always do while the
     * reviews are [spread]. The daily maximum's pause isn't counted.
     */
    fun newPerDay(settings: Settings, onBreak: Boolean, away: Boolean, spread: Boolean): Int {
        val usual = settings.newPerDay.coerceAtLeast(0)
        return when {
            !onBreak || !spread && !newWait(settings, away) -> usual
            newWordsBack(settings, away) -> few(usual, settings.dailyGoal)
            else -> 0
        }
    }

    /**
     * [settings] with the learner's choice whether new words [wait] after a break. Someone who has just
     * chosen that isn't asked at once whether they should come back.
     */
    fun choose(settings: Settings, wait: Boolean, now: Long): Settings = settings.copy(
        newWaitAfterBreak = wait,
        newWordsBack = null,
        newWordsLater = if (wait && settings.afterBreak != null) now else settings.newWordsLater,
    )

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
     * [fresh] new cards, which all come in it when they are only a [few].
     */
    fun batch(learning: Int, reviews: Int, fresh: Int, goal: Int, few: Boolean = false): Offered {
        val size = goal.coerceAtLeast(1)
        val rest = (size - learning).coerceAtLeast(0)
        val new = order(List(reviews) { false }, List(fresh) { true }, rest.takeIf { few }).take(rest).count { it }
        return Offered(due = minOf(size, learning + reviews + fresh) - new, fresh = new)
    }

    /**
     * [fresh] spread among [reviews], or among the first [within] cards alone. Spread over hundreds of
     * reviews, a few new cards would come long after the learner has stopped.
     */
    fun <T> order(reviews: List<T>, fresh: List<T>, within: Int?): List<T> {
        val first = if (within == null) reviews.size else (within - fresh.size).coerceIn(0, reviews.size)
        return interleave(reviews.take(first), fresh) + reviews.drop(first)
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
