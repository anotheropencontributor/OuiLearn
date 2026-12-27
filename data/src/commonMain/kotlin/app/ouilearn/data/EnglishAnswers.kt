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

import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.english.EnglishPlurals
import app.ouilearn.core.text.BrowseSearch
import kotlinx.serialization.Serializable

/**
 * The cards by the English a learner may type for them beside the meanings the page shows: the other answers a card
 * takes ("blow dryer" for « sèche-cheveux »), and its meanings of several words however they are joined
 * ("stomachache" for "stomach ache"). Only whole answers, and none of an unlisted word.
 */
class EnglishAnswers internal constructor(keys: List<Pair<String, List<String>>>) {
    private val cards = HashMap<String, MutableList<String>>()

    init {
        for ((id, texts) in keys) for (key in texts) cards.getOrPut(key) { ArrayList(1) } += id
    }

    /** The IDs of the cards that take [typed] as an answer. "To f" is the start of "to find", not the note F, and « en d » isn't "end". */
    fun of(typed: String): Set<String> {
        if (BrowseSearch.isFrenchApart(BrowseSearch.normalize(typed, strictAccents = true))) return emptySet()
        val key = BrowseSearch.answerKey(typed)
        return if (key.length == 1 && typed.trim().length > 1) emptySet() else cards[key].orEmpty().toSet()
    }

    /** The IDs of the cards that take what [typed] is the plural of: "flashcards" is of "flashcard", and "let's" isn't of "let". */
    fun ofPlural(typed: String): Set<String> =
        EnglishPlurals.singulars(BrowseSearch.normalize(typed, strictAccents = false)).filter { it.last().isLetter() }.flatMapTo(LinkedHashSet(), ::of)

    /** Those of [of] that take [typed] with its "to": "to strain", and not « papa », which takes "pa", for "to pa". */
    fun withTo(typed: String): Set<String> = cards[VERB + BrowseSearch.answerKey(typed)].orEmpty().toSet()

    internal companion object {
        /** Marks the key of an answer written with "to". No key starts with it by itself. */
        private const val VERB = "to:"
        private val BETWEEN = Regex("[,;/]")

        fun keys(entry: AnswerFields): List<String> {
            if (entry.unlisted || entry.type == EntryType.Sentence) return emptyList()
            val joined = entry.en.flatMap { it.split(BETWEEN) }.filter { meaning -> meaning.trim().removePrefix("to ").any { it == ' ' || it == '-' } }
            return (entry.accept + joined).flatMap { answer ->
                val key = BrowseSearch.answerKey(answer)
                if (key.isEmpty()) emptyList() else if (answer.trimStart().startsWith("to ")) listOf(key, VERB + key) else listOf(key)
            }.distinct()
        }
    }
}

/** The fields of an entry's json that [EnglishAnswers] reads. */
@Serializable
internal class AnswerFields(
    val type: EntryType,
    val en: List<String> = emptyList(),
    val accept: List<String> = emptyList(),
    val unlisted: Boolean = false,
)
