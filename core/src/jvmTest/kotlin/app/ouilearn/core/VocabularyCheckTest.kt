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

package app.ouilearn.core

import app.ouilearn.core.deck.DeckParser
import app.ouilearn.core.deck.Level
import app.ouilearn.core.placement.CheckWord
import app.ouilearn.core.placement.VocabularyCheck
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VocabularyCheckTest {
    private val deckDir: File = generateSequence(File("").canonicalFile) { it.parentFile }
        .map { File(it, "app/src/main/assets/deck") }
        .first { File(it, "vocabulary_check.json").isFile }

    private val file = VocabularyCheck.parse(File(deckDir, "vocabulary_check.json").readText())

    @Test
    fun theBundledListHasEnoughOfEveryLevel() {
        val ids = DeckParser.parse(File(deckDir, "frequency.json").readText()).entries.map { it.id }.toSet()
        Level.entries.forEach { level ->
            assertTrue(file.words.count { it.level == level } >= VocabularyCheck.PER_LEVEL, "$level has too few words")
        }
        file.words.forEach { assertTrue(it.id in ids, "${it.id} is not in the frequency deck") }
    }

    @Test
    fun aCheckAsksEightWordsALevelEasiestFirst() {
        val items = VocabularyCheck.pick(file, Random(7))
        assertEquals(Level.entries.size * VocabularyCheck.PER_LEVEL, items.size)
        assertEquals(items.size, items.map { it.term }.toSet().size)
        assertEquals(items.map { it.level }.sorted(), items.map { it.level })
        Level.entries.forEach { level -> assertEquals(VocabularyCheck.PER_LEVEL, items.count { it.level == level }) }
    }

    private fun answers(knows: (CheckWord) -> Boolean) = VocabularyCheck.pick(file, Random(3)).map { it to knows(it) }

    @Test
    fun theSuggestionIsTheFirstLevelMostlyUnknown() {
        assertEquals(Level.B1, VocabularyCheck.result(answers { it.level <= Level.A2 }))
        assertEquals(Level.C2, VocabularyCheck.result(answers { true }))
        assertEquals(Level.A1, VocabularyCheck.result(answers { false }))

        // Five A2 words out of eight is under 70 %, six is over.
        val items = VocabularyCheck.pick(file, Random(5))
        fun knowingA2(n: Int): Level {
            val a2 = items.filter { it.level == Level.A2 }.take(n).toSet()
            return VocabularyCheck.result(items.map { it to (it.level == Level.A1 || it in a2) })
        }
        assertEquals(Level.A2, knowingA2(5))
        assertEquals(Level.B1, knowingA2(6))
    }

    @Test
    fun theCheckStopsOnceTheLevelIsSettled() {
        val items = VocabularyCheck.pick(file, Random(9))
        // A beginner: two unknown A1 words leave room for 70 %, the third doesn't.
        assertEquals(null, VocabularyCheck.settled(items, listOf(false, false)))
        assertEquals(Level.A1, VocabularyCheck.settled(items, listOf(false, false, false)))
        // Knowing A1, then three unknown A2 words: A2, after 11 words rather than 48.
        val a1 = List(VocabularyCheck.PER_LEVEL) { true }
        assertEquals(null, VocabularyCheck.settled(items, a1))
        assertEquals(null, VocabularyCheck.settled(items, a1 + listOf(false, true, false)))
        assertEquals(Level.A2, VocabularyCheck.settled(items, a1 + listOf(false, true, false, false)))
        // Every answer given: the usual result.
        assertEquals(Level.C2, VocabularyCheck.settled(items, List(items.size) { true }))
        // What settles early is what the full check would say.
        val known = a1 + listOf(false, false, false)
        val full = known + List(items.size - known.size) { true }
        assertEquals(VocabularyCheck.result(items.zip(full)), VocabularyCheck.settled(items, known))
    }

    @Test
    fun aLevelMissedOnItsLastWordEndsTheCheckThere() {
        val items = VocabularyCheck.pick(file, Random(9))
        // Five A1 words known and the last three not: 5 of 8 is under 70 %, so A1 is the answer at once.
        val a1 = List(5) { true } + List(3) { false }
        assertEquals(Level.A1, VocabularyCheck.settled(items, a1))
        // Not A2 once three A2 words are unknown too.
        assertEquals(Level.A1, VocabularyCheck.settled(items, a1 + listOf(false, false, false)))
    }
}
