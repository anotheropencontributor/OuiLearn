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
import org.junit.Test

class PhraseMixTest {
    private val words = (1..12).map { "w$it" }
    private val phrases = (1..3).map { "p$it" }
    private val none = { _: Int -> Started(0, 0) }

    @Test
    fun aPhraseComesAfterEveryFourWords() {
        assertEquals(
            listOf("w1", "w2", "w3", "w4", "p1", "w5", "w6", "w7", "w8", "p2", "w9", "w10", "w11", "w12", "p3"),
            mixPhrases(words, phrases, 5, { 0 }, none),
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
    fun levelsStayInOrder() {
        val level = mapOf("a1" to 0, "a2" to 0, "ap" to 0, "b1" to 1, "bp" to 1)
        assertEquals(listOf("a1", "ap", "a2", "b1", "bp"), mixPhrases(listOf("a1", "a2", "b1"), listOf("ap", "bp"), 2, { level.getValue(it) }, none))
        assertEquals(listOf("ap", "b1"), mixPhrases(listOf("b1"), listOf("ap"), 5, { level.getValue(it) }, none))
    }
}
