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

/** A word of a sentence as written, and whether the other sentence has it in the same place. */
data class DiffWord(val text: String, val matched: Boolean)

/**
 * Which words of a typed sentence differ from the expected one, so a learner can see what to fix
 * without comparing ten words by eye. Words are matched in order (longest common subsequence), with
 * case and punctuation ignored and accents counted.
 */
object SentenceDiff {
    /** [typed] word by word, each marked matched when it is also in [expected]. */
    fun typed(typed: String, expected: String): List<DiffWord> = marks(words(typed), words(expected))

    /** [expected] word by word, each marked matched when the learner typed it. */
    fun expected(typed: String, expected: String): List<DiffWord> = marks(words(expected), words(typed))

    /** The words of [text] as written, split at any space: a Mac types a no-break one with Option and space. */
    private fun words(text: String): List<String> {
        val out = mutableListOf<String>()
        val word = StringBuilder()
        for (c in text) {
            if (!c.isWhitespace()) word.append(c) else if (word.isNotEmpty()) { out += word.toString(); word.clear() }
        }
        if (word.isNotEmpty()) out += word.toString()
        return out
    }

    private fun key(word: String) = AnswerChecker.normalize(word.replace(PUNCT, ""), accents = true)

    private fun marks(these: List<String>, others: List<String>): List<DiffWord> {
        val a = these.map(::key)
        val b = others.map(::key)
        // lcs[i][j]: the longest common run of a from i and b from j.
        val lcs = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in a.indices.reversed()) for (j in b.indices.reversed()) {
            lcs[i][j] = if (a[i] == b[j]) lcs[i + 1][j + 1] + 1 else maxOf(lcs[i + 1][j], lcs[i][j + 1])
        }
        val matched = BooleanArray(a.size)
        var i = 0
        var j = 0
        while (i < a.size && j < b.size) {
            when {
                a[i] == b[j] -> { matched[i] = true; i++; j++ }
                lcs[i + 1][j] >= lcs[i][j + 1] -> i++
                else -> j++
            }
        }
        // A word that is only punctuation (a French « ? ») has nothing to get wrong.
        return these.mapIndexed { k, w -> DiffWord(w, matched[k] || a[k].isEmpty()) }
    }

    private val PUNCT = Regex("[,;:!?.«»\"“”„…]")
}
