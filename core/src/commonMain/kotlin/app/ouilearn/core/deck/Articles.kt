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
 * Nouns shown and spoken with un or une, the way a learner should remember them: « une maison »
 * says the gender, « maison » doesn't. Un and une are used rather than le and la because they never
 * elide (« l'arbre » hides the gender). Names, and the few nouns French only uses with le, la or
 * les, are shown with that article instead.
 */
object Articles {
    /**
     * A noun with one gender a learner can be asked to give an article for. Homographs like livre
     * (m. book, f. pound) are [Gender.Both]. Nouns that take the definite article, such as « Sénat »,
     * are left out: typing one bare or with its own article is right.
     */
    fun hasGender(entry: Entry, region: Region): Boolean =
        isNoun(entry) && !takesDefinite(entry, region) &&
            entry.genderFor(region).let { it == Gender.Masculine || it == Gender.Feminine }

    /**
     * The headword with its indefinite article, or null when it isn't a noun or has no single gender.
     * A noun with a [Entry.feminine] has both: « un ami / une amie ».
     * A noun that [takesDefinite] gets le, la, l' or les instead: there is one Sénat and one 49.3, so
     * French says « le Sénat », « l'Assemblée nationale » and « le 49.3 », never « un Sénat ».
     */
    fun withArticle(entry: Entry, region: Region): String? {
        if (!isNoun(entry)) return null
        val term = entry.termFor(region)
        if (entry.feminine.isNotEmpty() && term == entry.term) {
            // « un ami / une amie », « le président de la République / la présidente de la République »
            val definite = takesDefinite(entry, region)
            fun form(word: String, gender: Gender) =
                if (definite) withDefiniteArticle(word, gender) ?: word else (if (gender == Gender.Masculine) "un " else "une ") + word
            return form(term, Gender.Masculine) + " / " + form(entry.feminine.first(), Gender.Feminine) +
                entry.feminine.drop(1).joinToString("") { " ($it)" }
        }
        if (takesDefinite(entry, region)) return withDefiniteArticle(term, entry.genderFor(region))
        val article = when (entry.genderFor(region)) {
            Gender.Masculine -> "un"
            Gender.Feminine -> "une"
            Gender.MasculinePlural, Gender.FemininePlural -> "des"
            Gender.Both, null -> return null
        }
        return "$article $term"
    }

    /**
     * A name, or a noun French uses with le, la or les: there is one président de la République, one
     * political left, and « aller aux urgences » or « faire les soldes » are never with un or des.
     */
    fun takesDefinite(entry: Entry, region: Region): Boolean =
        isNoun(entry) && entry.id !in COMMON_WITH_A_CAPITAL && (isName(entry.termFor(region)) || entry.id in DEFINITE_ONLY)

    // « un Noël en famille », « un joyeux Noël »: a capital, but un like any other noun.
    private val COMMON_WITH_A_CAPITAL = setOf("lx-noel-noun")

    private val DEFINITE_ONLY = setOf(
        "tp-president-republique",
        "tp-la-gauche",
        "tp-la-droite",
        "tp-urgences",
        "tp-soldes",
        "tp-verlan",
        "tp-rentree-litteraire",
        "tp-transition-ecologique",
    )

    private fun withDefiniteArticle(term: String, gender: Gender?): String? {
        val article = when (gender) {
            Gender.Masculine -> "le"
            Gender.Feminine -> "la"
            Gender.MasculinePlural, Gender.FemininePlural -> return "les $term"
            Gender.Both, null -> return null
        }
        // None of the names starts with an aspirated h, so only a vowel elides.
        return if (term.first().lowercaseChar() in VOWELS) "l'$term" else "$article $term"
    }

    /**
     * The name of one thing rather than a common noun: it starts with a capital, as « Sénat » and
     * « Assemblée nationale » do, or is a number alone, as the article « 49.3 » is. Initials such as
     * CV and IA are common nouns (« un CV »), and so is « un 4 et demi ».
     */
    fun isName(term: String): Boolean {
        val first = term.substringBefore(' ')
        val start = first.firstOrNull() ?: return false
        return (start.isUpperCase() && first.any { it.isLowerCase() }) || term.none { it.isLetter() }
    }

    private val VOWELS = "aàâeéèêëiîïoôuùûüyœæ".toSet()

    private fun isNoun(entry: Entry): Boolean = when (entry.pos) {
        "nom", "abréviation" -> true
        null -> entry.type == EntryType.Word
        else -> false
    }
}
