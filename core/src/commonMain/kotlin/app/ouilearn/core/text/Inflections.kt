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

import app.ouilearn.core.conjugation.VerbSenses
import app.ouilearn.core.deck.Entry

/**
 * The forms a learner can't guess from the headword, for the line under a card's translation:
 * « beau » has [feminine] « belle », [plural] « beaux » and [beforeVowel] « bel »; « œil » has
 * [plural] « yeux »; « naître » has [pastTense] « il est né ». Regular forms (« petite », « amis »,
 * « il a mangé ») are left out, but a plural in -s where the ending promises -x is not: « fatals »,
 * « festivals », « pneus ». [invariable] is for a word that stays as it is where a learner would add
 * an ending: « des chaussures marron », « des tête-à-tête ».
 */
data class Inflection(
    val feminine: List<String> = emptyList(),
    val plural: List<String> = emptyList(),
    val beforeVowel: String? = null,
    val pastTense: String? = null,
    val invariable: Boolean = false,
) {
    val isEmpty: Boolean get() = feminine.isEmpty() && plural.isEmpty() && beforeVowel == null && pastTense == null && !invariable
}

object Inflections {
    /**
     * Lexique files these under the adjective but doesn't list them as forms of their own, so
     * build_forms.py adds them to forms.json, and they must not read as feminines. Fol and mol
     * are left out: correct, but literary (« un fol espoir »), and a learner says « fou » and « mou ».
     */
    private val BEFORE_VOWEL = mapOf("beau" to "bel", "nouveau" to "nouvel", "vieux" to "vieil")

    /**
     * Adjectives that never change: nouns used as colours (« des gants crème »), « des idées super »,
     * « ses soi-disant amies ». « Rose » and « mauve », which were nouns too, do change, and so do words
     * that usage hasn't settled, such as « bio » and « sexy ».
     */
    private val INVARIABLE = setOf(
        "marron", "orange", "crème", "café", "chocolat", "bordeaux", "isabelle", "super", "soi-disant", "bidon", "nickel",
        "fluo", "hard", "groggy", "arrière", "bien", "express", "nature",
    )

    /** Compound nouns with one form in every spelling: « des tête-à-tête ». */
    private val INVARIABLE_NOUNS = setOf(
        "bouche-à-bouche", "cessez-le-feu", "haut-le-cœur", "hors-d'œuvre", "hors-la-loi", "laissez-passer", "lève-tôt",
        "on-dit", "ouï-dire", "pied-à-terre", "pot-au-feu", "rez-de-chaussée", "tête-à-tête", "tire-au-flanc", "va-et-vient",
    )

    /** « des chauffe-eau », and « des chauffe-eaux » in the 1990 spelling: books have both. */
    private val PLURAL_WITH_OR_WITHOUT_X = setOf("chauffe-eau", "coupe-feu", "hors-jeu", "pare-feu")

    /** Plurals forms.json files under a word that is spelt another way: « tsigane » has « tsiganes », « crémerie » « crémeries ». */
    private val OTHER_SPELLINGS = setOf("tziganes", "crèmeries")

    /** « Une Suissesse » is a woman; the adjective has one form, « une montre suisse ». */
    private const val NOUN_ONLY = "suissesse"

    /**
     * What to show for [entry], given every spelling forms.json files under it ([WordForms.of]).
     * Null when nothing is irregular.
     */
    fun of(entry: Entry, forms: Collection<String>): Inflection? {
        val term = entry.term
        val others = forms.filter { it != term && ('-' in it) == ('-' in term) }
        val inflection = when (entry.pos) {
            "adjectif" -> adjective(term, others)
            "nom" -> noun(entry, others)
            "verbe" -> verb(entry)
            else -> null
        }
        return inflection?.takeUnless { it.isEmpty }
    }

    private fun adjective(term: String, forms: List<String>): Inflection? {
        if (' ' in term) return null
        if (term in INVARIABLE) return Inflection(invariable = true)
        val singular = forms.filterNot(::isPlural)
        val beforeVowel = BEFORE_VOWEL[term]
        // « bée », « gammée »: a title in the feminine doesn't get its masculine here, which nobody says.
        val feminine = singular.filter { it != term + "e" && it + "e" != term && it != beforeVowel && it != NOUN_ONLY }
        val plural = forms.filter { it == term + "x" || it == term.removeSuffix("al") + "aux" || (it == term + "s" && surprisingS(term, forms)) }
        return Inflection(feminine = feminine.sorted(), plural = plural.sorted(), beforeVowel = beforeVowel)
    }

    /**
     * Whether a plural in -s is one to show. A learner expects -aux of a word in -al, but some take -s
     * and some either (« fatals », « finals » or « finaux »), and -x of one in -au or -eu (« pneus »).
     */
    private fun surprisingS(term: String, forms: List<String>): Boolean =
        term.endsWith("al") || ((term.endsWith("au") || term.endsWith("eu")) && term + "x" !in forms)

    private fun noun(entry: Entry, forms: List<String>): Inflection? {
        val term = entry.term
        if (' ' in term) return null
        if (term in INVARIABLE_NOUNS) return Inflection(invariable = true)
        if (term in PLURAL_WITH_OR_WITHOUT_X) return Inflection(plural = listOf(term, term + "x"))
        // The feminine of a person noun is filed under the masculine (amies, princesses): leave it out.
        val feminine = entry.feminine.map(::singularParts)
        val plural = forms.filter {
            when {
                it in OTHER_SPELLINGS -> false
                it == term + "s" -> surprisingS(term, forms)
                // « arcs-en-ciel », « chauves-souris »: the s can be on any part.
                '-' in term && it.length > term.length && singularParts(it) == singularParts(term) -> true
                isPlural(term) || term.endsWith('z') -> false
                singularParts(it) in feminine -> false
                else -> isPlural(it) && !it.endsWith("esses") && !(it.endsWith("es") && !term.endsWith('e'))
            }
        }
        // « nouveau-nés » beside « nouveaux-nés », « grand-mères » beside « grands-mères »: both are right.
        val regular = listOf(term + "s").filter { '-' in term && plural.isNotEmpty() && it in forms }
        return Inflection(plural = (regular + plural).distinct().sorted())
    }

    /** « experts-comptables » without its plural endings, part by part. */
    private fun singularParts(word: String): String = word.split('-').joinToString("-") { if (isPlural(it)) it.dropLast(1) else it }

    private fun verb(entry: Entry): Inflection? {
        if (FrenchConjugator.compoundTensesUnused(entry.term)) return null
        val verb = FrenchConjugator.conjugate(VerbSenses.taughtFirst(entry.en, entry.term), entry.pos) ?: return null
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
