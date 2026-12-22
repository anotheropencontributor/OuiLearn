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
 * What the learner typed as the French of a card of their own, read for the article in front of a noun:
 * the [word] without it, and the [gender] it shows, if it does. [plural] is des or les.
 * Cards keep a noun without its article and put un or une in front of it ([Articles.withArticle]), so
 * « une maison » saved as typed, with its gender, would show as « une une maison ».
 */
data class TypedNoun(val word: String, val gender: Gender?, val plural: Boolean, val article: Boolean) {
    /** [gender] as the card keeps it: « des lunettes » is feminine plural. */
    fun keeps(gender: Gender?): Gender? = when {
        !plural -> gender
        gender == Gender.Masculine -> Gender.MasculinePlural
        gender == Gender.Feminine -> Gender.FemininePlural
        else -> gender
    }

    companion object {
        fun read(typed: String): TypedNoun {
            val text = typed.trim()
            val article = ARTICLES.firstOrNull { text.length > it.length && text.startsWith(it, ignoreCase = true) }
                ?: return TypedNoun(text, gender = null, plural = false, article = false)
            val word = text.drop(article.length).trim()
            // « le long de » and « la goutte d'eau qui fait déborder le vase » aren't a noun with its
            // article. After un or une the card reads the same either way, so those need no such care.
            val definite = article == "le " || article == "la "
            val shown = !definite || (' ' !in word && word.lowercase() !in ONLY_WITH_LE)
            return TypedNoun(word, GENDERS[article].takeIf { shown }, plural = article == "les " || article == "des ", article = true)
        }

        /**
         * Whether a card's form asks for the gender of [typed]: it may be a noun, since it is short and its
         * [english] isn't a verb's.
         */
        fun mayBe(typed: String, english: String): Boolean {
            val noun = read(typed)
            if (noun.word.isEmpty() || noun.word.split(' ').size > MOST_WORDS) return false
            return noun.article || !english.trimStart().startsWith("to ", ignoreCase = true)
        }

        /** « président de la République française » is a long noun. A proverb is longer. */
        private const val MOST_WORDS = 5

        private val ARTICLES = listOf("un ", "une ", "le ", "la ", "les ", "des ", "l'", "l’")
        private val GENDERS = mapOf("un " to Gender.Masculine, "le " to Gender.Masculine, "une " to Gender.Feminine, "la " to Gender.Feminine)

        /** Said with le or la, but never with un or une. */
        private val ONLY_WITH_LE = setOf(
            "plupart", "même", "mien", "mienne", "tien", "tienne", "sien", "sienne", "nôtre", "vôtre", "leur",
        )
    }
}
