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

import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.AlternativeTarget
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.LinkedNoun
import app.ouilearn.core.deck.LinkedNouns
import app.ouilearn.core.deck.Register

/**
 * The variants, synonyms, opposites, and counterparts on a word's page, by the word as it is written there: what a tap on each
 * opens ([targets]), and those of a noun that are shown with an article ([nouns]).
 */
data class WordsNamed(val targets: Map<String, AlternativeTarget> = emptyMap(), val nouns: Map<String, LinkedNoun> = emptyMap())

/**
 * A regional [word] whose card names another card's word, as that other card's page shows it.
 * [wording] is what it stands for there when that isn't the card's word alone: « être en (beau) fusil »
 * names « être en pétard », and « pétard » by itself is a firecracker. [noun] is the word with its article.
 */
data class WordBeside(val word: Alternative, val wording: String? = null, val noun: LinkedNoun? = null) {
    internal companion object {
        private val BRACKETS = Regex("""\s*\([^)]*\)""")
        private val BETWEEN = Regex("""\s*[/,]\s*""")
        private val COMPLEMENT = Regex("""\s+(?:qqn|qqch|à|de|avec|que)$""")

        /** [regional] on the page of [entry], which its card calls each of [names]. */
        fun of(regional: Entry, names: List<Alternative>, entry: Entry): WordBeside {
            val own = (listOf(entry.term) + entry.feminine).flatMapTo(HashSet(), ::plain)
            val name = names.firstOrNull { plain(it.term).any(own::contains) }
            val link = Alternative(
                regional.term,
                regional.register.takeIf { it != Register.Neutral },
                regional.region,
                note = (name ?: names.first()).note,
                gender = regional.gender,
                card = regional.id,
            )
            return WordBeside(link, if (name == null) names.first().term else null, LinkedNouns.shown(link, entry, regional))
        }

        /** Each way [term] is written, without its notation, what it takes after it, or a plural: « tongs » is « tong ». */
        private fun plain(term: String): List<String> =
            term.lowercase().replace('’', '\'').replace(BRACKETS, "").substringBefore(" +").split(BETWEEN).map { part ->
                var text = part.trim(' ', '.', '…', '!', '?')
                while (COMPLEMENT.containsMatchIn(text)) text = text.replace(COMPLEMENT, "")
                text.removeSuffix("s")
            }
    }
}
