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
import app.ouilearn.core.deck.Region
import app.ouilearn.core.placement.CheckWord
import app.ouilearn.core.placement.FirstWords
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
            assertTrue(file.words.count { it.level == level } >= VocabularyCheck.WORDS_A_PAGE, "$level has too few words")
        }
        file.words.forEach { assertTrue(it.id in ids, "${it.id} is not in the frequency deck") }
    }

    @Test
    fun theFirstWordOfEachLevelHasAnExampleAndNoRegion() {
        val entries = listOf("core", "frequency").flatMap { DeckParser.parse(File(deckDir, "$it.json").readText()).entries }.associateBy { it.id }
        Level.entries.forEach { level ->
            val entry = entries.getValue(FirstWords.id(level))
            assertEquals(level, entry.level)
            assertTrue(entry.examples.isNotEmpty() && entry.region == Region.All, entry.term)
        }
    }

    @Test
    fun aCheckIsThreePagesOfSixWordsEasiestFirst() {
        val pages = VocabularyCheck.pages(file, Random(7))
        assertEquals(listOf(6, 6, 6), pages.map { it.size })
        val words = pages.flatten()
        assertEquals(words.size, words.map { it.term }.toSet().size)
        assertEquals(words.map { it.level }.sorted(), words.map { it.level })
        assertEquals(mapOf(Level.A1 to 6, Level.A2 to 3, Level.B1 to 3, Level.B2 to 3, Level.C1 to 3), words.groupingBy { it.level }.eachCount())
    }

    @Test
    fun itStartsWithTwoWordsABeginnerMayKnowThatDoNotCount() {
        assertEquals(VocabularyCheck.OPENERS, pages.first().take(2))
        val core = DeckParser.parse(File(deckDir, "core.json").readText()).entries.associate { it.id to it.term }
        VocabularyCheck.OPENERS.forEach { assertEquals(it.term, core[it.id]) }
        val first = pages.first().drop(2)
        assertEquals(Level.A1 to 1, check { it in VocabularyCheck.OPENERS })
        assertEquals(Level.A1 to 1, check { it in VocabularyCheck.OPENERS || it in first.take(2) })
        assertEquals(Level.A2 to 2, check { it in first.take(3) })
    }

    private val pages = VocabularyCheck.pages(file, Random(3))

    /** Goes through the pages as setup does, and gives the level with the number of pages it took. */
    private fun check(knows: (CheckWord) -> Boolean): Pair<Level, Int> {
        pages.indices.forEach { i ->
            val asked = pages.take(i + 1).flatten()
            VocabularyCheck.settled(asked, asked.filter(knows).map { it.id }.toSet())?.let { return it to i + 1 }
        }
        return Level.C2 to pages.size
    }

    @Test
    fun theSuggestionIsTheFirstLevelMostlyUnknown() {
        assertEquals(Level.B1 to 2, check { it.level <= Level.A2 })
        assertEquals(Level.C1 to 3, check { it.level <= Level.B2 })
        assertEquals(Level.C2 to 3, check { true })
        // Harder words known by chance don't hide an easier level that isn't.
        assertEquals(Level.A2 to 2, check { it.level != Level.A2 })
    }

    @Test
    fun aBeginnerIsDoneAfterOnePage() = assertEquals(Level.A1 to 1, check { false })

    @Test
    fun twoWordsOfThreeAreEnough() {
        fun knowingA2(n: Int): Level {
            val a2 = pages[1].filter { it.level == Level.A2 }.take(n)
            return check { it.level == Level.A1 || it in a2 }.first
        }
        assertEquals(Level.A2, knowingA2(1))
        assertEquals(Level.B1, knowingA2(2))
    }
}
