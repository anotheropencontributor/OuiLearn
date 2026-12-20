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

import app.ouilearn.core.deck.Entry

/**
 * The forms a learner can't guess from the headword, for the line under a card's translation:
 * « beau » has [feminine] « belle », [plural] « beaux » and [beforeVowel] « bel »; « œil » has
 * [plural] « yeux »; « naître » has [pastTense] « il est né ». Regular forms (« petite », « amis »,
 * « il a mangé ») are left out.
 */
data class Inflection(
    val feminine: List<String> = emptyList(),
    val plural: List<String> = emptyList(),
    val beforeVowel: String? = null,
    val pastTense: String? = null,
) {
    val isEmpty: Boolean get() = feminine.isEmpty() && plural.isEmpty() && beforeVowel == null && pastTense == null
}

object Inflections {
    /**
     * Lexique files these under the adjective but doesn't list them as forms of their own, so
     * build_forms.py adds them to forms.json, and they must not read as feminines. Fol and mol
     * are left out: correct, but literary (« un fol espoir »), and a learner says « fou » and « mou ».
     */
    private val BEFORE_VOWEL = mapOf("beau" to "bel", "nouveau" to "nouvel", "vieux" to "vieil")

    /**
     * What to show for [entry], given every spelling forms.json files under it ([WordForms.of]).
     * Null when nothing is irregular.
     */
    fun of(entry: Entry, forms: Collection<String>): Inflection? {
        val term = entry.term
        val others = forms.filter { it != term && ('-' in it) == ('-' in term) }
        val inflection = when (entry.pos) {
            "adjectif" -> adjective(term, others)
            "nom" -> noun(term, others)
            "verbe" -> verb(entry)
            else -> null
        }
        return inflection?.takeUnless { it.isEmpty }
    }

    private fun adjective(term: String, forms: List<String>): Inflection? {
        if (' ' in term) return null
        val singular = forms.filterNot(::isPlural)
        val beforeVowel = BEFORE_VOWEL[term]
        val feminine = singular.filter { it != term + "e" && it != beforeVowel }
        val plural = forms.filter { isPlural(it) && it in irregularPlurals(term) }
        return Inflection(feminine = feminine.sorted(), plural = plural.sorted(), beforeVowel = beforeVowel)
    }

    /** -al becomes -aux and -eau/-eu take x; a compound puts its parts in the plural. */
    private fun irregularPlurals(term: String): Set<String> = buildSet {
        add(term + "x")
        if (term.endsWith("al")) add(term.dropLast(2) + "aux")
    }

    private fun noun(term: String, forms: List<String>): Inflection? {
        if (' ' in term || isPlural(term) || term.endsWith('z')) return null
        // The feminine of a person noun is filed under the masculine (amies, princesses): leave it out.
        val plural = forms.filter {
            isPlural(it) && it != term + "s" && !it.endsWith("esses") && !(it.endsWith("es") && !term.endsWith('e'))
        }
        return Inflection(plural = plural.sorted())
    }

    private fun verb(entry: Entry): Inflection? {
        val verb = FrenchConjugator.conjugate(entry.term, entry.pos) ?: return null
        val base = entry.term.substringAfterLast(' ').substringAfterLast('\'').substringAfterLast('’')
        val regular = when {
            base.endsWith("er") -> base.dropLast(2) + "é"
            base.endsWith("ir") -> base.dropLast(2) + "i"
            base.endsWith("re") -> base.dropLast(2) + "u"
            else -> null
        }
        val unusualAuxiliary = verb.auxiliary == VerbAuxiliary.Etre && !verb.reflexive
        if (!unusualAuxiliary && verb.pastParticiple == regular) return null
        val line = verb.tenses[VerbTense.PasseCompose]?.getOrNull(THIRD_PERSON) ?: return null
        return Inflection(pastTense = line.spoken)
    }

    private fun isPlural(word: String) = word.endsWith('s') || word.endsWith('x')

    private const val THIRD_PERSON = 2
}
