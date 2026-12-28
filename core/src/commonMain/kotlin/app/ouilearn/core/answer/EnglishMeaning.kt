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

package app.ouilearn.core.answer

import app.ouilearn.core.deck.Entry
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.text.uninflected

/**
 * One English meaning of a card, as another card's is compared with it: the [word], and the words in
 * its brackets that say which [sense] is meant, "season" in "spring (season)", or only that it [takes]
 * something, "to like (doing)".
 */
class EnglishMeaning private constructor(val word: String, private val sense: Set<String>, private val takes: Boolean) {
    /**
     * Whether [other], another card's meaning, answers for this one as far as the cards say.
     * "Spring (season)" isn't "spring (coil)", but either is a right answer to "spring" alone.
     */
    fun matches(other: EnglishMeaning): Boolean = word == other.word && when {
        sense.isEmpty() -> !takes || other.sense.isEmpty()
        else -> sense.any { a -> other.sense.any { b -> a == b || a.isFormOf(b) || b.isFormOf(a) } }
    }

    /**
     * Whether [other] is the same word in what may be the same sense: "beam, girder" for "beam (of
     * light)", "to knock" for "to knock (on a door)", or "to like (a post)" for "to like (doing)".
     */
    fun mayMatch(other: EnglishMeaning): Boolean = word == other.word && if (sense.isEmpty()) takes && other.sense.isNotEmpty() else other.sense.isEmpty()

    /** "Colours" and "colour", but not "cards" and "car". */
    private fun String.isFormOf(word: String) = startsWith(word) && drop(word.length) in ENDINGS

    companion object {
        private val ENDINGS = setOf("s", "es", "d", "ed", "ing", "al", "ly", "er", "y")

        /** The meanings in a [gloss] such as "to get back (an object), to recover", in its order. */
        fun of(gloss: String): List<EnglishMeaning> = EnglishAnswers.answersIn(EnglishSpelling.canonical(gloss)).mapNotNull { part ->
            val word = part.replace(BRACKETED, " ").replace(SPACES, " ").trim().removePrefix("to ").replace(ARTICLE, "").trim()
            if (word.length < 3) return@mapNotNull null
            val inside = BRACKETED.findAll(part).flatMap { WORD.findAll(it.value) }.map { it.value }.toList()
            EnglishMeaning(word, inside.filter { it.length > 1 && it !in NO_SENSE }.toSet(), takes = inside.any { it in OBJECTS })
        }

        fun of(entry: Entry): List<EnglishMeaning> = entry.en.flatMap(::of)

        /** [gloss] is the meaning of a phrase with [term] in it, "(s'habituer à) to get used to" for « habituer », not of the word itself. */
        fun isOfPhrase(gloss: String, term: String): Boolean {
            val named = NAMED.find(gloss)?.groupValues?.get(1)?.lowercase() ?: return false
            // « menottes » isn't the word in "(une menotte) little hand".
            val words = listOf(term) + uninflected(term).filterNot { it.second }.map { it.first }
            return named != term && named.split(' ', '\'').any { it in words }
        }

        private val NAMED = Regex("^\\(([^):,]+)\\)")
        private val BRACKETED = Regex("\\(.*?\\)")
        private val SPACES = Regex("\\s+")
        private val WORD = Regex("\\p{L}+")
        private val OBJECTS = setOf("someone", "somebody", "something", "doing", "do")
        private val ARTICLE = Regex("^an? (?!(?:little|few|lot|bit)$)")

        /** Words of a bracket that don't say which sense is meant: labels, someone and something, and small words. */
        private val NO_SENSE = setOf(
            "informal", "slang", "formal", "literary", "old", "dated", "vulgar", "rare", "regional", "historical", "figurative", "uk", "us", "british",
            "american", "canada", "canadian", "france", "québec", "quebec", "especially", "someone", "somebody", "something", "one", "oneself", "eg",
            "etc", "the", "an", "of", "in", "on", "at", "to", "for", "with", "by", "from", "off", "about", "as", "or", "and", "that", "its",
            "do", "doing", "done", "having", "be", "being", "general",
        )
    }
}
