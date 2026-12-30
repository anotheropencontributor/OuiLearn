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

    companion object {
        private val ENDINGS = setOf("s", "es", "d", "ed", "ing", "al", "ly", "er", "y")

        /** "Colours" and "colour", but not "cards" and "car". */
        private fun String.isFormOf(word: String) = startsWith(word) && drop(word.length) in ENDINGS

        /** The meanings in a [gloss] such as "to get back (an object), to recover", in its order. */
        fun of(gloss: String): List<EnglishMeaning> = of(gloss, emptySet())

        /** The card's own word in a bracket doesn't tell its meanings from another card's: "(les vieux) old people" on « vieux ». */
        fun of(entry: Entry): List<EnglishMeaning> {
            val own = WORD.findAll(entry.term.lowercase()).map { it.value }.filter { it.length > 1 }.toSet()
            return entry.en.flatMap { of(it, own) }
        }

        private fun of(gloss: String, own: Set<String>): List<EnglishMeaning> = EnglishAnswers.answersIn(EnglishSpelling.canonical(gloss)).mapNotNull { part ->
            val meaning = part.replace(BRACKETED, " ").replace(SPACES, " ").trim().removePrefix("to ").replace(ARTICLE, "").trim()
            if (meaning.length < 3) return@mapNotNull null
            val inside = BRACKETED.findAll(part).flatMap { WORD.findAll(it.value) }.map { it.value }.toList()
            EnglishMeaning(meaning, inside.filter { word -> word.length > 1 && word !in NO_SENSE && own.none { word == it || word.isFormOf(it) } }.toSet(), takes = inside.any { it in OBJECTS })
        }

        /**
         * [gloss] is the meaning of a phrase with [term] in it, "(s'habituer à) to get used to" for « habituer », not of
         * the word itself. As its [first] meaning, a verb is taught with its pronoun: "(se dépêcher) to hurry" is « dépêcher ».
         */
        fun isOfPhrase(gloss: String, term: String, first: Boolean = false): Boolean {
            val named = NAMED.find(gloss)?.groupValues?.get(1)?.lowercase()?.split(',')?.map { it.trim() } ?: return false
            if (first && ("se $term" in named || "s'$term" in named)) return false
            // « menottes » isn't the word in "(une menotte) little hand", but « aide » is in "(un aide, une aide) helper".
            if (named.any { it.replace(FRENCH_ARTICLE, "") == term }) return false
            val words = listOf(term) + uninflected(term).filterNot { it.second }.map { it.first }
            return named.any { phrase -> phrase.split(' ', '\'').any { it in words } }
        }

        /** The first bracket: the labels, and then the French the meaning belongs to, "(Québec, informal, se brancher)". */
        private val NAMED = Regex("^\\(([^):]+)\\)")
        private val FRENCH_ARTICLE = Regex("^(?:une?|des|l[ea]s?) |^l'")
        private val BRACKETED = Regex("\\(.*?\\)")
        private val SPACES = Regex("\\s+")
        private val WORD = Regex("\\p{L}+")
        private val OBJECTS = setOf("someone", "somebody", "something", "doing", "do")
        private val ARTICLE = Regex("^an? (?!(?:little|few|lot|bit)$)")

        /** Words of a bracket that don't say which sense is meant: labels, someone and something, the French words before a noun, « mon » in "(mon mec) boyfriend", and small words. */
        private val NO_SENSE = setOf(
            "informal", "very", "slang", "coarse", "humorous", "formal", "literary", "old", "dated", "vulgar", "rare", "regional", "historical", "figurative", "uk", "us", "british",
            "american", "canada", "canadian", "france", "québec", "quebec", "especially", "someone", "somebody", "something", "one", "oneself", "eg",
            "etc", "the", "an", "of", "in", "on", "at", "to", "for", "with", "by", "from", "off", "about", "as", "or", "and", "that", "its",
            "do", "doing", "done", "having", "be", "being", "general", "le", "la", "les", "un", "une", "des", "se", "du", "mon", "ma",
        )
    }
}
