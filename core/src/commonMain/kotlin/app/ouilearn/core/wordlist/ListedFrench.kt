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

package app.ouilearn.core.wordlist

import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.TypedNoun

/**
 * The French of a line without the notes a word list puts beside it: [text] is « la gare » for « la gare
 * (n.f.) ». [gender] comes from its article or its notes, and [plural] too. [noun] is set when either
 * says it is one.
 */
data class ListedFrench(val text: String, val gender: Gender?, val plural: Boolean, val noun: Boolean) {
    /** [text] without its article. */
    val word: String get() = TypedNoun.read(text).word

    /** [gender] as a card keeps it, for the plural too. */
    fun kept(gender: Gender?): Gender? = TypedNoun(text, null, plural, article = false).keeps(gender)

    companion object {
        fun read(written: String, mark: String? = null): ListedFrench {
            var text = written.trim()
            if (text.endsWith(']')) text = text.lastIndexOf('[').let { if (it > 0) text.take(it) + "(" + text.substring(it + 1, text.length - 1) + ")" else text }
            var both = BOTH.find(text)?.also { text = text.drop(it.value.length).trim() } != null
            var note = mark?.let { MARKS[plain(it)] }
            while (true) {
                val open = text.lastIndexOf('(')
                val inside = if (open > 0 && text.endsWith(')')) MARKS[plain(text.substring(open + 1, text.length - 1))] else null
                if (inside != null) {
                    note = note ?: inside
                    text = text.take(open).trim()
                    continue
                }
                val bare = BARE.find(text) ?: break
                note = note ?: MARKS[plain(bare.value)] ?: break
                text = text.take(bare.range.first).trim()
            }
            BOTH_AFTER.find(text)?.takeIf { it.range.first > 0 }?.let {
                text = text.take(it.range.first)
                both = true
            }
            text = articleFirst(text.trimEnd(',', ';', ' '))
            if (text.count { it == '.' } == 1) text = text.removeSuffix(".")
            val typed = TypedNoun.read(text)
            val gender = when {
                both || note?.both == true -> Gender.Both
                else -> note?.gender ?: typed.gender
            }
            return ListedFrench(text, gender, typed.plural || note?.plural == true, noun = gender != null || note?.noun == true || (typed.article && typed.word.split(' ').size == 1))
        }

        /** « valise, une » and « école (l’) » as they are said. */
        private fun articleFirst(text: String): String {
            val at = text.lastIndexOfAny(charArrayOf(',', '('))
            if (at <= 0 || (text[at] == '(' && !text.endsWith(')'))) return text
            val article = text.substring(at + 1).removeSuffix(")").trim()
            if (!isArticle(article)) return text
            // « gentil(le) » and « nul(le) » are the feminine of an adjective.
            if (text[at] == '(' && text[at - 1] == 'l' && article == "le") return text
            val word = text.take(at).trim()
            return if (article.last() == '\'' || article.last() == '’') article + word else "$article $word"
        }

        internal fun isArticle(text: String): Boolean = text.lowercase().replace('\'', '’') in ARTICLES

        /** Whether [text] is a column of its own that only gives a gender or a kind of word: « nf », « adj. ». */
        fun isMark(text: String): Boolean = text.length <= 18 && plain(text) in MARKS

        private class Mark(val gender: Gender? = null, val plural: Boolean = false, val both: Boolean = false, val noun: Boolean = true)

        private fun plain(mark: String) = mark.lowercase().filterNot { it == ' ' || it == '.' || it == ',' }

        private val MARKS: Map<String, Mark> = buildMap {
            for (name in listOf("m", "nm", "masc", "masculin", "nommasculin", "nmasc", "sm", "masculine", "masculinenoun", "nounmasculine")) {
                put(name, Mark(Gender.Masculine))
                put(name + "pl", Mark(Gender.Masculine, plural = true))
            }
            for (name in listOf("f", "nf", "fem", "fém", "féminin", "nomféminin", "nfem", "nfém", "sf", "feminine", "femininenoun", "nounfeminine")) {
                put(name, Mark(Gender.Feminine))
                put(name + "pl", Mark(Gender.Feminine, plural = true))
            }
            for (name in listOf("m/f", "f/m", "mf", "nmf", "nm/f", "nm/nf", "n")) put(name, Mark(both = name != "n"))
            for (name in listOf("nom", "noun")) put(name, Mark())
            for (name in listOf("pl", "npl")) put(name, Mark(plural = true))
            for (name in listOf("v", "vt", "vi", "vtr", "vpr", "vpron", "verb", "verbe", "adj", "adjective", "adjectif", "adv", "adverb", "adverbe", "prep", "prép", "conj", "expr", "loc")) {
                put(name, Mark(noun = false))
            }
        }

        private val ARTICLES = setOf("le", "la", "l’", "les", "un", "une", "des")

        /** « un/une élève », « le ou la dentiste », and « un(e) élève ». */
        private val BOTH = Regex("""^(?:une? ?(?:/|ou) ?une?|l[ea] ?(?:/|ou) ?l[ea]|un ?\(e\)) """, RegexOption.IGNORE_CASE)

        /** « élève (un, une) » and « dentiste, le/la ». */
        private val BOTH_AFTER = Regex("""[,(] ?(?:une? ?(?:/|ou|,) ?une?|l[ea] ?(?:/|ou|,) ?l[ea])\)?$""", RegexOption.IGNORE_CASE)

        /** « gare, n.f. » and « gare nf »: with its n, since « plan m » could be anything. */
        private val BARE = Regex("""[ ,]n\.? ?[mf]\.?(?: ?pl\.?)?$""")
    }
}
