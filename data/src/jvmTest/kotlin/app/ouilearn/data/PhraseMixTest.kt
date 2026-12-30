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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhraseMixTest {
    private val words = (1..12).map { "w$it" }
    private val phrases = (1..3).map { "p$it" }
    private val none = { _: Int -> Started(0, 0) }

    @Test
    fun aPhraseComesAfterEveryFourWords() {
        assertEquals(
            listOf("w1", "w2", "w3", "w4", "p1", "w5", "w6", "w7", "w8", "p2", "w9", "w10", "w11", "w12", "p3"),
            mixPhrases(words, phrases, 5, { 0 }, started = none),
        )
    }

    @Test
    fun aLearnerBehindOnPhrasesGetsOneAndThenTheUsualMix() {
        // After studying in random order: 200 words and 10 phrases started at this level.
        assertEquals(
            listOf("p1", "w1", "w2", "w3", "w4", "p2", "w5"),
            mixPhrases(words, phrases, 5, { 0 }) { Started(200, 10) }.take(7),
        )
    }

    @Test
    fun aLearnerAheadOnPhrasesGetsWordsUntilTheMixIsRight() {
        // After the old order, which gave a level's expressions first.
        assertEquals(words, mixPhrases(words, phrases, 5, { 0 }) { Started(0, 37) }.take(12))
    }

    @Test
    fun aBeginnerOpensWithPhrasesAndMeetsWordsUntilTheMixCatchesUp() {
        val more = (1..6).map { "p$it" }
        fun mix(words: List<String>, phrases: List<String>, started: Started) = mixPhrases(words, phrases, 3, { 0 }, opening = { 3 }) { started }
        assertEquals(
            listOf("p1", "p2", "p3", "w1", "w2", "w3", "w4", "w5", "w6", "w7", "w8", "p4", "w9", "w10", "p5"),
            mix(words, more, Started(0, 0)).take(15),
        )
        // The session is built again after two of them.
        assertEquals(listOf("p3", "w1", "w2"), mix(words, more.drop(2), Started(0, 2)).take(3))
        // A learner who has words already keeps the usual mix.
        assertEquals(listOf("w1", "w2", "p1"), mix(words, more, Started(6, 3)).take(3))
    }

    /** What the mix of [words] words and [phrases] phrases gives when it is built again after every card. */
    private fun shared(words: Int, phrases: Int, early: Int = 0, started: Started = Started(0, 0)): String {
        val w = List(words) { "w" }
        val p = List(phrases) { "p" }
        var (ws, ps) = 0 to 0
        return buildString {
            repeat(words + phrases) {
                val left = Left(words - ws, phrases - ps)
                val next = mixPhrases(w.drop(ws), p.drop(ps), 5, { 0 }, early = { early }, left = { left }) { Started(started.words + ws, started.phrases + ps) }.first()
                append(next)
                if (next == "w") ws++ else ps++
            }
        }
    }

    @Test
    fun aGroupsPhrasesAreSharedOutOverIt() {
        assertEquals("wwwp".repeat(20), shared(300, 100).take(80))
        val inOneGo = mixPhrases(List(300) { "w" }, List(110) { "p" }, 5, { 0 }, left = { Left(300, 110) }, started = none).joinToString("")
        assertEquals(inOneGo, shared(300, 110))
        // The sizes of the levels, and a group with more phrases than words.
        for ((w, p) in listOf(657 to 234, 1737 to 510, 2632 to 1040, 2058 to 922, 100 to 300)) {
            val mix = shared(w, p)
            assertTrue("$w and $p: $mix", Regex("p+|w+").findAll(mix).all { it.value.length <= 7 })
            assertTrue("$w and $p: $mix", Regex(if (p <= w) "p+" else "w+").findAll(mix).all { it.value.length <= 2 })
        }
    }

    /** C1 and C2 have one expression to a dozen words or more. They keep one in five while there are any. */
    @Test
    fun fewPhrasesDontWaitForTheEndOfAGroup() {
        val mix = shared(7734, 195)
        assertTrue(mix, Regex("p+|w+").findAll(mix.take(900)).all { it.value.length <= 4 })
        assertEquals(180, mix.take(900).count { it == 'p' })
    }

    /** One new card in five for most of B2, as it was before the phrases were shared out: more phrases from then on, but no run of them. */
    @Test
    fun aLearnerPartWayThroughCatchesUpOverTheRest() {
        val mix = shared(558, 547, started = Started(1500, 375))
        assertTrue(mix, Regex("p+|w+").findAll(mix.dropLast(10)).all { it.value.length <= 3 })
    }

    @Test
    fun theFirstCardsHaveAPhraseInEveryTwo() {
        val mix = shared(657, 234, early = 150)
        assertEquals("wp".repeat(75), mix.take(150))
        assertTrue(mix, Regex("p+|w+").findAll(mix).all { it.value.length <= 7 })
    }

    @Test
    fun levelsStayInOrder() {
        val level = mapOf("a1" to 0, "a2" to 0, "ap" to 0, "b1" to 1, "bp" to 1)
        assertEquals(listOf("a1", "ap", "a2", "b1", "bp"), mixPhrases(listOf("a1", "a2", "b1"), listOf("ap", "bp"), 2, { level.getValue(it) }, started = none))
        assertEquals(listOf("ap", "b1"), mixPhrases(listOf("b1"), listOf("ap"), 5, { level.getValue(it) }, started = none))
    }
}
