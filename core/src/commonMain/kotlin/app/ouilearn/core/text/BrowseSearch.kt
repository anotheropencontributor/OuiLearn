/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.core.text

import app.ouilearn.core.answer.AnswerChecker

/**
 * Matches a search box query against an entry's search text (its term, meanings, variants, synonyms
 * and tags, each normalised and separated by " | "). A word looked up from another app often comes
 * with its article, « la maison » or « l'école », while nouns are stored without one, so the bare
 * noun is searched for too.
 */
class BrowseSearch(query: String) {
    private val full = AnswerChecker.normalize(query, accents = false)
    private val bare = ARTICLE.replaceFirst(full, "").ifBlank { full }

    val isEmpty get() = full.isEmpty()

    fun matches(searchText: String) = isEmpty || full in searchText || bare in searchText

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
        val withArticle = rank(fields, full)
        return if (bare == full) withArticle else minOf(withArticle, rank(fields, bare) + 1)
    }

    private fun rank(fields: List<String>, q: String): Int = when {
        fields.first() == q -> 0
        fields.any { it == q } -> 1
        fields.first().startsWith(q) -> 2
        fields.any { it.startsWith(q) } -> 3
        fields.any { field -> field.split(' ', '\'', '-').any { it.startsWith(q) } } -> 4
        else -> 5
    }

    private companion object {
        val ARTICLE = Regex("^(?:le|la|les|un|une|des) +|^l'")
    }
}
