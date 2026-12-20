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

package app.ouilearn.core.text

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.ReformSpelling
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.english.EnglishVariant

/**
 * Matches a search box query against an entry's search text (its term, meanings, variants, synonyms
 * and tags, each normalised and separated by " | "). A word looked up from another app often comes
 * with its article, « la maison » or « l'école », while nouns are stored without one, so the bare
 * noun is searched for too. English is found in any spelling: « color » finds "colour", and a word
 * the 1990 reform spells another way is found either way: « weekend » finds « week-end », « ognon » finds « oignon ».
 */
class BrowseSearch(query: String) {
    private val full = AnswerChecker.normalize(query, accents = false)
    private val bare = ARTICLE.replaceFirst(full, "").ifBlank { full }

    private val fulls = spellings(full)
    private val bares = if (bare == full) emptyList() else spellings(bare)

    val isEmpty get() = full.isEmpty()

    fun matches(searchText: String) = isEmpty || fulls.any { it in searchText } || bares.any { it in searchText }

    /** [matches] for text as it is written, such as a verb form or a grammar word and its gloss. */
    fun matchesText(text: String) = matches(AnswerChecker.normalize(text, accents = false))

    /**
     * Whether the query is the whole word or one whole field of it (an English meaning, a variant, a
     * tag): someone looking for this word, not a few letters that happen to be in it.
     */
    fun isWhole(searchText: String) = !isEmpty && rank(searchText) <= 1

    /** 0 for the entry itself, rising to 5 for a match somewhere inside a word. */
    fun rank(searchText: String): Int {
        val fields = searchText.split(" | ")
        val withArticle = fulls.minOf { rank(fields, it) }
        return if (bares.isEmpty()) withArticle else minOf(withArticle, bares.minOf { rank(fields, it) } + 1)
    }

    private fun rank(fields: List<String>, q: String): Int = when {
        fields.first() == q -> 0
        fields.any { it == q } -> 1
        fields.first().startsWith(q) -> 2
        fields.any { it.startsWith(q) } -> 3
        fields.any { field -> field.split(' ', '\'', '-').any { it.startsWith(q) } } -> 4
        else -> 5
    }

    companion object {
        /** The query as typed, then in each English spelling where that differs, then in the other spelling of a word the 1990 reform changes. */
        private fun spellings(q: String): List<String> =
            (listOf(q) + EnglishVariant.entries.map { EnglishSpelling.convert(q, it) } + ReformSpelling.searchSpellings(q)).distinct()

        private val ARTICLE = Regex("^(?:le|la|les|un|une|des) +|^l'")
        private val SPACES = Regex(" +")
        private val NOT_A_LETTER = Regex("[()\\[\\]….,;:!?«»\"“”*/]+")

        /**
         * Where [term] goes in A to Z: lower case, no accents, and brackets and dots ignored, so
         * « (ne…) pas pour autant » sorts under N with the other ne… expressions, not before A.
         */
        fun sortKey(term: String): String =
            AnswerChecker.normalize(term, accents = false).replace(NOT_A_LETTER, " ").trim().replace(SPACES, " ")
    }
}
