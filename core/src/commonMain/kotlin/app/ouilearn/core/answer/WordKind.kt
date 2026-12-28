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

/**
 * What kind of word a card teaches, as far as another card's word can be another way to say it.
 * English writes many verbs and nouns alike, and the deck gives a verb's meaning with "to" (« boire »,
 * "to drink") and a noun's without (« boisson », "drink"), so the two meanings match as text though
 * neither word is right for the other card.
 */
enum class WordKind {
    Verb,
    Noun,
    Other,
    ;

    companion object {
        /** A meaning given with "to": "to speak", "can, to be able to", "(se taire) to be quiet", "not to care", but not "to the right" or "damage (to a ship)". */
        private val VERB_MEANING = Regex("(^|[,;] *)(not )?to (?!the |such |death\\b|distraction\\b)")
        private val BRACKETED = Regex("\\([^)]*\\)")

        /** The kind of a word known only by its first meaning and by whether it has a gender, as a [noun] does. */
        fun of(meaning: String, noun: Boolean): WordKind = when {
            VERB_MEANING.containsMatchIn(meaning.replace(BRACKETED, "").trimStart()) -> Verb
            noun -> Noun
            else -> Other
        }

        fun of(entry: Entry): WordKind {
            val pos = entry.pos.orEmpty()
            if (pos.startsWith("verbe") || pos == "loc. verbale") return Verb
            return of(entry.en.firstOrNull().orEmpty(), noun = entry.gender != null)
        }
    }
}
