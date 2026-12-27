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

import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction

/**
 * How the new cards of a session go to words not met yet and to words that come back in another of the
 * [directions], when there are [places] for both on study day [today].
 *
 * Yesterday's words come back in the other direction ahead of every word not met yet, so on their own they
 * would leave some days with hardly a new word. Each direction gets its turn. Nothing is moved unless a
 * word's second direction waits for a day after its first ([staggered]).
 */
internal class Turns(private val directions: Int, val staggered: Boolean, today: Long, places: Int) {
    /**
     * With fewer new cards than directions, a word not met yet opens some of the days instead, or the
     * hundreds of words that come back after moving up a level would take every one of them.
     */
    private val unmetOpens = places < directions && today % directions == 0L

    /** How many of the places words that come back can have when both kinds wait. */
    val forMet: Int = if (unmetOpens) (places - 1).coerceAtLeast(0) else (places * (directions - 1) + directions - 1) / directions

    /** [cards] with the two kinds in turn. */
    fun order(cards: List<CardEntity>): List<CardEntity> {
        if (!staggered) return cards
        val (unmet, met) = cards.partition { it.isFirstOfWord }
        return inTurn(unmet, met, metForEach = directions - 1, unmetOpens)
    }
}

/** A word is met in this direction first, when its directions come on different days. */
internal val CardEntity.isFirstOfWord: Boolean get() = direction == Direction.Recognition

/**
 * [metForEach] of [met], then one of [unmet], and so on; when one list runs out, the rest of the
 * other. Words already met open, unless [unmetOpens].
 */
internal fun <T> inTurn(unmet: List<T>, met: List<T>, metForEach: Int, unmetOpens: Boolean): List<T> {
    if (unmet.isEmpty() || met.isEmpty()) return unmet + met
    if (unmetOpens) return unmet.take(1) + inTurn(unmet.drop(1), met, metForEach, unmetOpens = false)
    val out = ArrayList<T>(unmet.size + met.size)
    var m = 0
    for (card in unmet) {
        repeat(metForEach) { if (m < met.size) out += met[m++] }
        out += card
    }
    while (m < met.size) out += met[m++]
    return out
}

/** The first item of each list, then the second of each, and so on, so several topics share the new cards evenly. */
internal fun <T> inTurn(lists: List<List<T>>): List<T> =
    (0 until (lists.maxOfOrNull { it.size } ?: 0)).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }
