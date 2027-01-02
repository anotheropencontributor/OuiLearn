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

import app.ouilearn.data.db.Upcoming

/**
 * How many reviews each of the coming days offers, as the cards stand now. It goes by the rules of a
 * session, so its first day is the number on Today: one direction of a word a day, and no more than the
 * daily maximum. What a day has no room for stands on the next.
 */
internal object Forecast {
    /**
     * The reviews of [days] days from today, which still has [today]. [cards] are in the order they come
     * due, [most] is how many a day can have, and [dayOf] says how many days from today a time is.
     */
    fun of(cards: List<Upcoming>, today: Due, most: Int, days: Int, dayOf: (Long) -> Long): List<Int> {
        val coming = IntArray(days)
        val free = HashMap<String, Int>()
        for (card in cards) {
            val first = maxOf(if (card.busy) 1 else 0, free[card.entryId] ?: 0)
            val on = dayOf(card.due).coerceIn(first.toLong(), Int.MAX_VALUE - 1L).toInt()
            free[card.entryId] = on + 1
            if (on < days) coming[on]++
        }
        var held = today.held
        return List(days) { day ->
            if (day == 0) return@List today.count
            val waiting = held + coming[day]
            val shown = minOf(waiting, most.coerceAtLeast(0))
            held = waiting - shown
            shown
        }
    }
}
