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

package app.ouilearn.core.placement

import app.ouilearn.core.deck.Level
import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** deck/vocabulary_check.json, built by tools/build_vocabulary_check.py. */
@Serializable
data class VocabularyCheckFile(val version: Int, val words: List<CheckWord>)

@Serializable
data class CheckWord(val id: String, val term: String, val level: Level)

/**
 * The vocabulary check in setup: the learner picks the words they know on up to three pages, from
 * easy to hard, and the first level whose words they mostly don't know is where their new cards start.
 */
object VocabularyCheck {
    const val WORDS_A_PAGE = 6

    /** The words a beginner is likeliest to know come first, so nobody starts with a page of strangers. They count for nothing. */
    val OPENERS = listOf(CheckWord("bonjour", "bonjour", Level.A1), CheckWord("merci", "merci", Level.A1))

    /** The levels of each page: A1 has the first, so a beginner is done after it. Knowing C1 leaves only C2, which needs no page. */
    private val PAGES = listOf(listOf(Level.A1), listOf(Level.A2, Level.B1), listOf(Level.B2, Level.C1))

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): VocabularyCheckFile = json.decodeFromString(VocabularyCheckFile.serializer(), text)

    /** The pages of a check, the easiest first, with other words each time after the [OPENERS]. */
    fun pages(file: VocabularyCheckFile, random: Random = Random.Default): List<List<CheckWord>> =
        PAGES.map { levels ->
            val openers = if (Level.A1 in levels) OPENERS else emptyList()
            val each = (WORDS_A_PAGE - openers.size) / levels.size
            openers + levels.flatMap { level -> file.words.filter { it.level == level && it !in OPENERS }.shuffled(random).take(each) }
        }

    /**
     * The level the words of [asked] settle, going by the ids the learner knows: the first one where
     * they know fewer than two words in three, or null when there is none so far.
     */
    fun settled(asked: List<CheckWord>, known: Set<String>): Level? =
        (asked - OPENERS).groupBy { it.level }.entries.sortedBy { it.key }.firstOrNull { (_, words) -> words.count { it.id in known } * 3 < words.size * 2 }?.key
}
