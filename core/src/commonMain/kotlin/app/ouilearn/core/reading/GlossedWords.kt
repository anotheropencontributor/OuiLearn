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
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.TextWord
import app.ouilearn.core.text.WordMarker

/**
 * Finds the words of a text whose [glossary] explains some of them, for the lists of what uses a word.
 * « Le soleil fondait la glace » is no sentence for « fonder », nor « un cuirassé », a soldier in its
 * text, for the battleship.
 */
class GlossedWords(glossary: List<GlossaryItem>, private val deck: WordMarker) {
    private val items = glossary.associateBy { ITEM + it.term }
    private val marker = if (glossary.isEmpty()) null else WordMarker(
        items.flatMap { (id, item) -> (item.forms + item.term).map { MarkWord(id, it, item.en, Level.C2) } },
        skipNames = false,
        otherSpellings = false,
    )

    /** A glossary word written as a dictionary form speaks for the word's other forms too: « repartir » for « repartit ». */
    private val byCard = buildMap {
        for (item in glossary) deck.dictionaryWord(item.term)?.let { if (it.id !in this) put(it.id, item) }
    }

    /** A [word] the decks read in a text, and the text's [item] for it, if it has one. [whole] when the item is no longer than the word. */
    class Glossed(val word: TextWord, val item: GlossaryItem?, private val whole: Boolean) {
        /**
         * The id of the card this word is in its text, or null when the text explains another word.
         * [meanings] gives every meaning of a card.
         */
        fun card(meanings: (String) -> List<String>): String? {
            val read = word.word
            if (item == null) return read?.id
            val named = item.card
            return when {
                read != null && read.id == named -> named
                // « il voyait bien » in a text that explains « le bien ».
                named != null && read != null && item.term.trim().replace(ARTICLE, "").let { it != item.term.trim() && it.equals(read.term, ignoreCase = true) } -> read.id
                !named.isNullOrEmpty() -> named.takeIf { whole }
                named == null && read != null && !read.grammar && GlossaryCards.sameWord(item.en, read.term, meanings(read.id)) -> read.id
                else -> null
            }
        }
    }

    /** The words of [text], a paragraph or a sentence, in order. */
    fun of(text: String): List<Glossed> {
        val marks = marker?.marks(text).orEmpty()
        return deck.tappable(text).map { word ->
            val mark = marks.firstOrNull { it.start < word.until && word.start < it.end }
            when {
                mark != null -> Glossed(word, items.getValue(mark.word.id), mark.start == word.start && mark.end <= word.until)
                else -> Glossed(word, word.word?.let { byCard[it.id] }, whole = true)
            }
        }
    }

    private companion object {
        const val ITEM = "glossary:"
        val ARTICLE = Regex("^(le|la|les|un|une|des) |^l['’]", RegexOption.IGNORE_CASE)
    }
}
