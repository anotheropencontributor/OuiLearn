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

package app.ouilearn.core.deck

/**
 * The parts of speech the decks use, by the French name a card shows. The English interface adds a
 * short English name after it, as it does for tense names; a name not listed here is shown as it is.
 */
enum class PartOfSpeech(val french: String) {
    Noun("nom"),
    Adjective("adjectif"),
    Verb("verbe"),
    PronominalVerb("verbe pronominal"),
    Adverb("adverbe"),
    Numeral("numéral"),
    Pronoun("pronom"),
    Determiner("déterminant"),
    Preposition("préposition"),
    Conjunction("conjonction"),
    Interjection("interjection"),
    Abbreviation("abréviation"),
    Negation("négation"),
    Correlation("corrélation"),
    Concession("concession"),
    Structure("structure"),
    SetPhrase("formule"),
    Phrase("locution"),
    VerbPhrase("loc. verbale"),
    AdverbPhrase("loc. adverbiale"),
    AdjectivePhrase("loc. adjectivale"),
    PrepositionPhrase("loc. prépositive"),
    ConjunctionPhrase("loc. conjonctive"),
    ImpersonalPhrase("loc. impersonnelle"),
    ;

    companion object {
        private val byFrench = entries.associateBy { it.french }

        fun of(pos: String?): PartOfSpeech? = pos?.let { byFrench[it] }
    }
}
