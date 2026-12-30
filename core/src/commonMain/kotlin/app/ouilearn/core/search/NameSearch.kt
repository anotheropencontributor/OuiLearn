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

package app.ouilearn.core.search

import app.ouilearn.core.text.BrowseSearch

/**
 * Finds [items] by the names each goes by: a lesson, a point of grammar, a text by its author. [names]
 * gives an item's own name first, then the others, in either language.
 *
 * Words have a search of their own ([BrowseSearch] over the deck's search texts). This one is for the
 * few hundred things around them, kept in memory. With [strictAccents] a name has to have the accents typed.
 */
class NameSearch<T>(private val items: List<T>, private val strictAccents: Boolean = false, private val names: (T) -> List<String>) {
    /** Each item's names as [BrowseSearch] reads them. */
    private val texts by lazy {
        items.map { item -> names(item).joinToString(" | ") { singular(BrowseSearch.normalize(it, strictAccents)) } }
    }

    /** The words of each name in [texts]. */
    private val words by lazy { texts.map { text -> text.split(" | ").map(::words) } }

    /**
     * The items [query] names, the closest first, then in the order they are listed. Either language
     * will do, singular or plural, in any English spelling, with or without accents. Letters inside a
     * word don't count, so « our » doesn't find « four ». Nothing typed finds nothing.
     *
     * When no name holds the words as typed, the items whose names hold each of them, in any order:
     * « plus que parfait », « order pronouns ».
     */
    fun search(query: String): List<T> {
        val search = BrowseSearch(singular(query), strictAccents)
        if (search.isEmpty) return emptyList()
        return items.indices
            .filter { search.matches(texts[it]) }
            .map { items[it] to search.rank(texts[it]) }
            .filter { (_, rank) -> rank < INSIDE_A_WORD }
            .sortedBy { (_, rank) -> rank }
            .map { (item, _) -> item }
            .ifEmpty { byWords(query) }
    }

    /** The items that have a word for each word of [query], those with all of them in one name first. */
    private fun byWords(query: String): List<T> {
        val typed = words(singular(BrowseSearch.normalize(query, strictAccents)))
        if (typed.isEmpty()) return emptyList()
        fun holds(words: List<String>) = typed.all { t -> words.any { startsOrIs(t, it) } }
        return items.indices
            .filter { holds(words[it].flatten()) }
            .sortedBy { i -> if (words[i].any(::holds)) 0 else 1 }
            .map { items[it] }
    }

    private companion object {
        /** The [BrowseSearch.rank] of a query found only inside a word. */
        const val INSIDE_A_WORD = 6

        val NOT_A_WORD = Regex("[^\\p{L}\\p{N}]+")

        val PLURAL = Regex("(\\p{L}{3})s(?!\\p{L})", RegexOption.IGNORE_CASE)

        /** Without the "s" of a plural, so « pronom COD » finds « pronoms COD ». Only to compare: « temps » loses it too. */
        fun singular(text: String): String = text.replace(PLURAL, "$1")

        fun words(text: String): List<String> = text.split(NOT_A_WORD).filter { it.isNotEmpty() }

        /** « condition » is the start of « conditionnel », but a short word such as « en » has to be the whole one. */
        fun startsOrIs(typed: String, word: String): Boolean = typed == word || (typed.length > 3 && word.startsWith(typed))
    }
}
