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
import app.ouilearn.core.text.BrowseSearch
import app.ouilearn.data.db.EntryRow

/**
 * The phrases the cards have as a name or a meaning, by how learners type them, without accents
 * ([BrowseSearch.names], [BrowseSearch.phraseMeanings]). Only what a search doesn't find in the search text as it is.
 */
class CardPhrases internal constructor(rows: List<EntryRow>) {
    /** What a phrase is on its card. A shortened meaning has lost what its brackets hold. */
    enum class Kind { Name, FirstMeaning, ShortenedFirstMeaning, OtherMeaning }

    /** [accented] is how the phrase is written, if that is known. */
    class Phrase(val id: String, val kind: Kind, val accented: String?)

    private val byText = HashMap<String, MutableList<Phrase>>()

    init {
        rows.filter(::hasPhrases).forEach(::read)
    }

    /** The names of the cards by their letters alone. */
    private val byLetters: Map<String, List<Phrase>> by lazy {
        byText.entries.flatMap { (name, cards) -> cards.filter { it.kind == Kind.Name }.map { BrowseSearch.letters(name) to it } }
            .groupBy({ it.first }, { it.second })
    }

    /** The cards with the phrase [text], typed without accents. */
    fun of(text: String): List<Phrase> = byText[text].orEmpty()

    /** The cards whose name has the same [letters]. */
    fun named(letters: String): List<Phrase> = byLetters[letters].orEmpty()

    private fun read(row: EntryRow) {
        if (hasName(row)) BrowseSearch.names(row.term).forEach { add(row.id, Kind.Name, it, accented = true) }
        if ('(' !in row.searchText) return
        val first = BrowseSearch.phraseMeanings(row.gloss)
        first.whole.forEach { add(row.id, Kind.FirstMeaning, it, accented = true) }
        first.shortened.forEach { add(row.id, Kind.ShortenedFirstMeaning, it, accented = true) }
        // The search text repeats the first meaning, which says more as it is written.
        val gloss = BrowseSearch.normalize(row.gloss, strictAccents = false)
        for (field in row.searchText.split(" | ").drop(1)) {
            if (field == gloss) continue
            val other = BrowseSearch.phraseMeanings(field)
            (other.whole + other.shortened).forEach { add(row.id, Kind.OtherMeaning, it, accented = false) }
        }
    }

    private fun add(id: String, kind: Kind, phrase: String, accented: Boolean) {
        byText.getOrPut(BrowseSearch.normalize(phrase, strictAccents = false)) { ArrayList(1) } += Phrase(id, kind, phrase.takeIf { accented })
    }

    internal companion object {
        /** What a card's name has when it can be typed another way than it is written. */
        private const val MARKS = " -'’"

        private fun hasName(row: EntryRow): Boolean = row.term.any { it in MARKS }

        /** A lesson's sentence is only found as it is written. */
        private fun hasPhrases(row: EntryRow): Boolean = row.type != EntryType.Sentence.name && (hasName(row) || '(' in row.searchText)

        /** Changes with any text the phrases of [rows] are read from, and not with a card's progress. */
        fun fingerprint(rows: List<EntryRow>): Long {
            var out = 0L
            fun add(text: String) {
                for (c in text) out = out * PRIME + c.code
                out = out * PRIME + END
            }
            for (row in rows) {
                if (!hasPhrases(row)) continue
                add(row.id)
                add(row.term)
                add(row.gloss)
                add(row.searchText)
            }
            return out
        }

        private const val PRIME = 0x100000001b3L

        /** No character of a text. */
        private const val END = 0x10000
    }
}
