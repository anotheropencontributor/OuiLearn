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
import org.junit.Assert.assertEquals
import org.junit.Test

/** The steps of [SessionBuilder] that need no database. [SessionRulesTest] has whole sessions. */
class SessionStepsTest {
    private fun new(id: String) = CardEntity(id, Direction.Recognition)

    private fun back(id: String) = CardEntity(id, Direction.Production)

    private fun List<CardEntity>.ids() = map { it.entryId }

    @Test
    fun wordsThatComeBackHaveTheirShareOfThePlaces() {
        fun share(directions: Int, today: Long) = (0..6).map { Turns(directions, staggered = true, today, places = it).forMet }
        assertEquals("a new word opens the day with one place", listOf(0, 0, 1, 2, 2, 3, 3), share(directions = 2, today = 20))
        assertEquals("a word that comes back does", listOf(0, 1, 1, 2, 2, 3, 3), share(directions = 2, today = 21))
        assertEquals("with listening cards, every third day", listOf(0, 0, 1, 2, 3, 4, 4), share(directions = 3, today = 21))
        assertEquals(listOf(0, 1, 2, 2, 3, 4, 4), share(directions = 3, today = 22))
    }

    @Test
    fun theTwoKindsComeInTurn() {
        val cards = listOf("a", "b", "c").map(::new) + listOf("x", "y", "z").map(::back)
        fun order(directions: Int, places: Int, today: Long = 0, staggered: Boolean = true) = Turns(directions, staggered, today, places).order(cards).ids().joinToString("")
        assertEquals("xaybzc", order(directions = 2, places = 6))
        assertEquals("xyazbc", order(directions = 3, places = 6))
        assertEquals("fewer places than directions", "axybzc", order(directions = 3, places = 2))
        assertEquals("on another day", "xyazbc", order(directions = 3, places = 2, today = 1))
        assertEquals("nothing waits for another day", "abcxyz", order(directions = 2, places = 6, staggered = false))
    }

    @Test
    fun topicsTakeTurnsUntilOneRunsOut() {
        assertEquals(listOf(1, 4, 6, 2, 5, 3), inTurn(listOf(listOf(1, 2, 3), listOf(4, 5), listOf(6))))
        assertEquals(emptyList<Int>(), inTurn(emptyList<List<Int>>()))
    }

    @Test
    fun aThirdOfTheNewCardsAreSentences() {
        fun nineDays(cards: Int, directions: Int = 2) = (0L until 9L).map { SessionBuilder.sentenceShare(cards, it, directions) }
        assertEquals(List(9) { 5 }, nineDays(15))
        assertEquals(List(9) { 1 }, nineDays(5))
        assertEquals(listOf(1, 1, 0, 1, 1, 0, 1, 1, 0), nineDays(2))
        assertEquals(listOf(1, 0, 0, 1, 0, 0, 1, 0, 0), nineDays(1))
        assertEquals("not always on the day of a new word", listOf(1, 0, 0, 0, 0, 1, 0, 1, 0), nineDays(1, directions = 3))
        assertEquals(List(9) { 0 }, nineDays(0))
    }

    @Test
    fun oneOfAPairGoesBehindTheOthers() {
        val cards = listOf("fin", "week-end", "jour").map(::new)
        val links = mapOf("fin" to setOf("week-end"))
        assertEquals(listOf("fin", "jour", "week-end"), pairsApart(cards, met = emptySet(), links).ids())
        assertEquals("met today", listOf("week-end", "jour", "fin"), pairsApart(cards.drop(1) + cards.first(), met = emptySet(), links).ids())
        assertEquals(listOf("jour", "fin", "week-end"), pairsApart(cards, met = setOf("week-end", "fin"), links).ids())
        assertEquals("no pairs", listOf("fin", "week-end", "jour"), pairsApart(cards, met = setOf("jour"), links = emptyMap()).ids())
        assertEquals("asked for, it doesn't wait", listOf("fin", "week-end", "jour"), pairsApart(cards, emptySet(), links, asked = setOf("week-end")).ids())
        val both = setOf("fin", "week-end")
        assertEquals("unless both are", listOf("fin", "jour", "week-end"), pairsApart(cards, emptySet(), links, asked = both, starting = both).ids())
        assertEquals(listOf("jour", "fin", "week-end"), pairsApart(cards, emptySet(), links, asked = both, startedToday = both).ids())
    }
}
