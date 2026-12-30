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

package app.ouilearn.core.reading

import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The two groups of texts on the Culture page. Stored names. */
@Serializable
enum class CultureGroup {
    /** What people do, eat, and celebrate. */
    @SerialName("life") Life,

    /** The books, films, songs, and programmes that people know from childhood. */
    @SerialName("classics") Classics,
}

@Serializable
enum class JokeKind {
    /** A question or a short scene, whose answer waits for the learner. */
    @SerialName("joke") Joke,

    /** Said aloud, faster and faster. It has no answer. */
    @SerialName("twister") Twister,
}

/** [why] says in English what makes the answer funny, which is mostly a word heard two ways. */
@Serializable
data class Joke(
    val id: String,
    val kind: JokeKind = JokeKind.Joke,
    val level: Level,
    val ask: String,
    @SerialName("ask_en") val askEn: String,
    val answer: String? = null,
    @SerialName("answer_en") val answerEn: String? = null,
    val why: String? = null,
)

@Serializable
data class JokeFile(val version: Int, val jokes: List<Joke>)

object Culture {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseJokes(text: String): JokeFile = json.decodeFromString(JokeFile.serializer(), text)

    /**
     * The culture text to offer next: an unread one at [level], or at the nearest level that has some,
     * an easier one before a harder one. One from the learner's [region] comes first, then the other's.
     */
    fun next(texts: List<ReadingText>, level: Level, read: Set<String>, region: Region): ReadingText? =
        texts.filter { it.culture != null && it.id !in read }
            .minWithOrNull(compareBy({ distance(it.level, level) }, { it.from != region }))

    private fun distance(of: Level, from: Level): Int {
        val steps = of.ordinal - from.ordinal
        return if (steps <= 0) -steps * 2 else steps * 2 + 1
    }

    /** The jokes a learner at [level] can follow, starting with the one for [day], each once. */
    fun jokes(jokes: List<Joke>, level: Level, day: Long): List<Joke> {
        val fit = jokes.filter { it.level <= maxOf(level, Level.A2) }
        if (fit.isEmpty()) return emptyList()
        val first = day.mod(fit.size)
        return fit.drop(first) + fit.take(first)
    }
}
