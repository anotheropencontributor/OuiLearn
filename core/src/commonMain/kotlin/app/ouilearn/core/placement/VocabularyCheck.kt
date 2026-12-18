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
 * A yes or no vocabulary check for setup: the learner says which words they know, and the first
 * level whose words they mostly don't know is where their new cards start.
 */
object VocabularyCheck {
    const val PER_LEVEL = 8

    /** The share of a level's words a learner must know to be past it. */
    const val KNOWN = 0.7

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): VocabularyCheckFile = json.decodeFromString(VocabularyCheckFile.serializer(), text)

    /** [PER_LEVEL] words of each level, easiest level first and shuffled within it. */
    fun pick(file: VocabularyCheckFile, random: Random = Random.Default): List<CheckWord> =
        Level.entries.flatMap { level -> file.words.filter { it.level == level }.shuffled(random).take(PER_LEVEL) }

    /**
     * The suggested level as soon as the answers so far settle it, or null while they don't. Words
     * come level by level, and the first level the learner fails is the answer, so once too many of
     * a level's words are unknown for it to reach [KNOWN], the rest needn't be asked: a beginner
     * stops after a few words instead of saying no forty times. [answers] go with [items] in order.
     */
    fun settled(items: List<CheckWord>, answers: List<Boolean>): Level? {
        if (answers.size >= items.size) return result(items.zip(answers))
        val asked = items.zip(answers)
        // The level just finished counts too: its last word can be the one that fails it.
        return Level.entries.firstOrNull { level ->
            val size = items.count { it.level == level }
            if (size == 0) return@firstOrNull false
            val needed = (0..size).first { it.toDouble() / size >= KNOWN }
            asked.count { it.first.level == level && !it.second } > size - needed
        }
    }

    /** The suggested level from the learner's answers: true for "I know it". */
    fun result(answers: List<Pair<CheckWord, Boolean>>): Level {
        val byLevel = answers.groupBy { it.first.level }
        return Level.entries.firstOrNull { level ->
            val asked = byLevel[level].orEmpty()
            asked.isNotEmpty() && asked.count { it.second }.toDouble() / asked.size < KNOWN
        } ?: Level.C2
    }
}
