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

import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.ReformSpelling
import app.ouilearn.core.english.EnglishPlurals
import app.ouilearn.core.english.EnglishSpelling
import app.ouilearn.core.english.EnglishVariant

/**
 * Matches a search box query against an entry's search text (its term, meanings, variants, synonyms
 * and tags, each normalised and separated by " | "). A word looked up from another app often comes
 * with its article, « la maison » or « l'école », while nouns are stored without one, so the bare
 * noun is searched for too. English is found in any spelling: « color » finds "colour", and a word
 * the 1990 reform spells another way is found either way: « weekend » finds « week-end », « ognon » finds « oignon ».
 *
 * Accents are left out on both sides, unless [strictAccents]: then the query keeps them, and the search
 * text it is matched against must keep them too (`SearchTexts.of` with accents).
 */
class BrowseSearch(query: String, private val strictAccents: Boolean = false) {
    private val full = elided(normalize(query, strictAccents))
    private val bare = ARTICLE.replaceFirst(full, "").ifBlank { full }

    private val accented = elided(normalize(query, strictAccents = true))
    private val accentedBare = ARTICLE.replaceFirst(accented, "").ifBlank { accented }

    private val fulls = spellings(full, strictAccents)
    private val bares = if (bare == full) emptyList() else spellings(bare, strictAccents)

    /** The query as a word British English spells another way, "check" as "cheque", which only counts in a meaning. « Tiré » isn't "tire". */
    private val otherReading = EnglishSpelling.otherReading(accented).takeIf { it != accented }

    /** English in the plural, « wolves », finds the meaning it is the plural of. A word with an accent isn't English. */
    private val singulars = if (accented == full || !strictAccents && accented.none { it > 'z' }) {
        EnglishPlurals.singulars(full).flatMap { one -> EnglishVariant.entries.map { EnglishSpelling.convert(one, it) } + one }.distinct()
    } else {
        emptyList()
    }

    /** Two forms of a word as a card or a dictionary writes them together, « glissant / glissante » or « un ami / une amie ». */
    private val forms = if ('/' !in full) emptyList() else {
        full.replace(BRACKETED, " ").split('/').mapNotNull { it.tidy() }.map { ARTICLE.replaceFirst(it, "") }.filter { it.isNotEmpty() }
    }

    /** The query as [names] and [phraseMeanings] give the phrases of a card, with its accents. */
    val phrases: Set<String> by lazy { spellings(accented, strictAccents = true).flatMapTo(LinkedHashSet()) { names(it) + it } }

    val isEmpty get() = full.isEmpty()

    fun matches(searchText: String) = isEmpty || fulls.any { it in searchText } || bares.any { it in searchText } ||
        otherReading != null && startsAWord(searchText, otherReading) || isForm(searchText) || isPlural(searchText)

    /** Whether the word itself, not a meaning or a synonym, is one of the [forms]. */
    private fun isForm(searchText: String): Boolean = forms.any { it == searchText.substringBefore(" | ") }

    /** Whether one of the meanings is what the query is the plural of. Only a whole one: "men" is not a search for « mandat », a mandate. */
    private fun isPlural(searchText: String): Boolean = singulars.any { one ->
        one in searchText && searchText.split(" | ").drop(1).any { field ->
            field == one || meanings(field, head = false).any { it == one }
        }
    }

    /** [matches] for text as it is written, such as a verb form or a grammar word and its gloss. */
    fun matchesText(text: String) = matches(normalize(text, strictAccents))

    /**
     * Whether the query is the whole word or one whole field of it (an English meaning, a variant, a
     * tag): someone looking for this word, not a few letters that happen to be in it. Stricter than a
     * [rank] of 1: "noodles" isn't the whole of "(les pâtes) pasta, noodles", so a word that is listed
     * only when searched for in full isn't listed for one of the words its meaning lists.
     */
    fun isWhole(searchText: String): Boolean {
        if (isEmpty) return false
        val fields = searchText.split(" | ")
        return fulls.any { it in fields } || bares.any { it == fields.first() }
    }

    /**
     * How closely the entry matches, from 0 to 5:
     * 0. the entry itself (« pâte »);
     * 1. one of its meanings, variants, synonyms or tags, or one of the meanings a field lists, with
     *    brackets, "to" and "a" or "the" left out: "pasta" in "(les pâtes) pasta, noodles", "run" in "to run";
     * 2. the start of the entry (« pastis » for « past »);
     * 3. the start of another field or of one of its meanings (« pastaga », a synonym of « pastis », for "pasta");
     * 4. the start of a word inside a field;
     * 5. anywhere else.
     * A plural of one of its English meanings ranks 2, as « loup » does for "wolves", and one of two forms
     * looked up together ranks as the entry itself. A query that needed its article taken off ranks one
     * lower. With [leadA] off, "a" stays on a meaning, since without accents a French « à sec » reads "a sec".
     */
    fun rank(searchText: String, leadA: Boolean = true): Int {
        val fields = searchText.split(" | ")
        val leads = if (leadA) ENGLISH_LEADS else LEADS_BUT_A
        if (isForm(searchText)) return 0
        val asTyped = fulls.minOf { rank(fields, it, leads) }
        val withArticle = if (otherReading == null || asTyped < 2) asTyped else minOf(asTyped, maxOf(1, rank(fields, otherReading, leads)))
        val best = if (bares.isEmpty()) withArticle else minOf(withArticle, bares.minOf { rank(fields, it, leads) } + 1)
        return if (best > PLURAL_RANK && isPlural(searchText)) PLURAL_RANK else best
    }

    /**
     * How the query matches [meaning], an English meaning of a word: 0 when it is the meaning or one
     * of the meanings it lists as written ("pasta" in "(les pâtes) pasta, noodles"), 1 when only once
     * "to", "a" or "the" is left out ("cough" in "to cough"), 2 otherwise. Tells a word whose first
     * meaning is the query from one with the query further down its list, and the noun from the verb.
     */
    fun meaningMatch(meaning: String): Int {
        if (isEmpty) return 2
        val text = normalize(meaning, strictAccents)
        val readings = fulls + listOfNotNull(otherReading)
        if (readings.any { it == text }) return 0
        var best = 2
        for (part in meanings(text, head = false, leads = emptyList())) {
            if (readings.any { it == part }) return 0
            if (best == 2 && readings.any { it == withoutLead(part) }) best = 1
        }
        return best
    }

    /**
     * Whether [term] is the query with its accents as typed: « pâté » is, and « pâte » isn't. A term
     * with brackets or a slash is the query when one of its forms is (« je vous en prie / je t'en prie »).
     */
    fun isExactly(term: String): Boolean {
        if (isEmpty) return false
        val text = normalize(term, strictAccents = true)
        return text == accented || text == accentedBare || meanings(text, head = true).any { it == accented || it == accentedBare }
    }

    private fun rank(fields: List<String>, q: String, leads: List<String>): Int {
        var best = 5
        for ((i, field) in fields.withIndex()) {
            // Most fields hold the query only inside a word, if at all, which ranks 5 whatever else is
            // true, so their meanings aren't worth working out.
            if (best == 0 || !startsAWord(field, q)) continue
            val head = i == 0
            val fieldRank = if (field == q) {
                if (head) 0 else 1
            } else {
                val parts = meanings(field, head, leads)
                when {
                    parts.any { it == q } -> if (head) 0 else 1
                    field.startsWith(q) || parts.any { it.startsWith(q) } -> if (head) 2 else 3
                    else -> 4
                }
            }
            if (fieldRank < best) best = fieldRank
        }
        return best
    }

    /** Whether [q] is somewhere in [field] at the start of a word. */
    private fun startsAWord(field: String, q: String): Boolean {
        var at = field.indexOf(q)
        while (at >= 0) {
            if (at == 0 || !field[at - 1].isLetterOrDigit()) return true
            at = field.indexOf(q, at + 1)
        }
        return false
    }

    companion object {
        /** After what matches as it is typed, and before what only holds the letters. */
        private const val PLURAL_RANK = 2

        /**
         * [text] as Browse compares it: lower case, curly apostrophes made straight, and without accents
         * unless [strictAccents]. « œ » is « oe » either way, as a keyboard may have no « œ ».
         */
        fun normalize(text: String, strictAccents: Boolean): String =
            if (!strictAccents) {
                AnswerChecker.normalize(text, accents = false)
            } else {
                AnswerChecker.normalize(text, accents = true).replace("œ", "oe").replace("æ", "ae")
            }

        /**
         * The query as typed, then in each English spelling where that differs, then in the other spelling
         * of a word the 1990 reform changes. With [strictAccents], also with the accents the reform drops
         * or moves, word by word: « boite » is « boîte », « connait » is « connaît ».
         */
        private fun spellings(q: String, strictAccents: Boolean): List<String> {
            val out = listOf(q) + EnglishVariant.entries.map { EnglishSpelling.convert(q, it) } +
                ReformSpelling.searchSpellings(q) + asTheCardsWrite(q)
            if (!strictAccents) return out.distinct()
            val words = q.split(' ')
            val accented = words.indices.flatMap { i ->
                ReformSpelling.spellings(words[i]).map { (words.take(i) + it + words.drop(i + 1)).joinToString(" ") }
            }
            return (out + accented).distinct()
        }

        /**
         * « Casser les pieds à quelqu'un » and « ne jamais » as the cards write them: « casser les pieds
         * à qqn », « ne… jamais ». None when the query has nothing the cards write another way.
         */
        private fun asTheCardsWrite(q: String): List<String> {
            val short = q.replace(SOMEONE, "qqn").replace(SOMETHING, "qqch")
            return listOf(short, NEGATION.replace(q, "ne… $1")).filter { it != q }
        }

        /**
         * The meanings a field lists, each without its notes in brackets: "(les pâtes) pasta, noodles"
         * gives "pasta" and "noodles", and "to run" gives "run" as well. The entry's own term, the
         * [head], is French and may hold a comma (« l'addition, s'il vous plaît »): it is only split
         * at a slash and freed of its brackets and of what goes after it, « avoir la flemme (de + infinitif) »,
         * « tenir à + infinitif / nom ».
         */
        private fun meanings(field: String, head: Boolean, leads: List<String> = ENGLISH_LEADS): List<String> {
            val bracketed = '(' in field || '[' in field
            val text = if (bracketed) field.replace(BRACKETED, " ") else field
            val out = ArrayList<String>(4)
            if (head) {
                if (!bracketed && '/' !in field && '+' !in field && '…' !in field) return out
                // « tenir à + infinitif / nom » is « tenir à », and « il est temps de + infinitif / que + subjonctif » « il est temps de ».
                val parts = text.substringBefore(" +").split('/').mapNotNull { it.replace(OUTER_DOTS, "").tidy() }
                // « se rendre compte de / que »: one word after a phrase goes with the phrase, and isn't the entry by itself.
                val phrase = parts.any { ' ' in it }
                parts.filterTo(out) { !phrase || ' ' in it }
                return out
            }
            if (!bracketed && ',' !in field && ';' !in field && '/' !in field && ' ' !in field) return out
            for (part in text.split(',', ';', '/')) {
                val meaning = part.tidy() ?: continue
                out += meaning
                withoutLead(meaning, leads)?.let { out += it }
            }
            return out
        }

        /**
         * What a learner types for the whole of a phrase, whatever it is stored with: « casser la tête » and
         * « me casser la tête » for « se casser la tête », « coup de bol » for « un coup de bol », « poser un lapin »
         * for « poser un lapin à qqn », and « rouler qqn dans la farine » with or without its « (qqn) ». Every reflexive
         * pronoun is « se » here. None for a single word, which has its own rules, unless it is reflexive.
         */
        fun names(term: String): Set<String> {
            val out = LinkedHashSet<String>()
            for (reading in readings(normalize(term, strictAccents = true))) {
                for (part in reading.substringBefore(" +").split('/')) {
                    val whole = part.replace(OUTER_DOTS, "").tidy() ?: continue
                    val phrase = TAIL.replace(ARTICLE.replaceFirst(whole.replace(SOMEONE, "qqn").replace(SOMETHING, "qqch"), ""), "")
                    val verb = REFLEXIVE.replaceFirst(phrase, "")
                    if (verb != phrase) out += "se $verb"
                    if (' ' in verb || '\'' in verb) out += verb
                }
            }
            return out
        }

        /**
         * The meanings with a bracket that [field] lists, as they are typed: "to do (someone) a favour" is "to do
         * someone a favour", or without what the bracket holds, unless [whole], "to do a favour". The others are
         * found in the search text as they are.
         */
        fun phraseMeanings(field: String, whole: Boolean): List<String> =
            if ('(' !in field) {
                emptyList()
            } else {
                normalize(field, strictAccents = true).split(BETWEEN_MEANINGS).filter { '(' in it }
                    .mapNotNull { readings(it)[if (whole) 1 else 0].tidy()?.takeIf { reading -> ' ' in reading } }
            }

        /** [text] without what its brackets hold, then with it. */
        private fun readings(text: String): List<String> =
            if ('(' in text) listOf(text.replace(BRACKETED, " "), text.replace("(", "").replace(")", "")) else listOf(text)

        /** [meaning] without the "to", "a" or "the" it starts with, or null if it has none. */
        private fun withoutLead(meaning: String, leads: List<String> = ENGLISH_LEADS): String? =
            leads.firstOrNull { meaning.startsWith(it) && meaning.length > it.length }?.let { meaning.substring(it.length).trimStart() }

        /** The text without the spaces a bracket left behind, or null if nothing is left. */
        private fun String.tidy(): String? {
            val text = if ("  " in this) replace(SPACES, " ").trim() else trim()
            return text.ifEmpty { null }
        }

        /** « l' école » and « aujourd' hui » as some keyboards type them, with a space after the apostrophe. */
        private fun elided(query: String): String = if ("' " in query) query.replace(SPACE_AFTER_ELISION, "$1'") else query

        private val SPACE_AFTER_ELISION = Regex("(?<!\\p{L})(c|d|j|l|m|n|s|t|qu|jusqu|lorsqu|puisqu|quoiqu|presqu|quelqu|aujourd)' +(?=\\p{L})")
        private val ARTICLE = Regex("^(?:le|la|les|un|une|des) +|^l'")
        private val REFLEXIVE = Regex("^(?:se|me|te) +|^[smt]'")
        private val TAIL = Regex("(?: +(?:à|a|de|avec|sur|pour|contre))? +(?:qqn|qqch)$")
        /** A comma or a semicolon outside brackets. */
        private val BETWEEN_MEANINGS = Regex("[,;](?![^(]*\\))")
        private val SPACES = Regex(" +")
        private val OUTER_DOTS = Regex("^[ …?!]+|[ …?!]+$")
        private val SOMEONE = Regex("\\bquelqu'un\\b")
        private val SOMETHING = Regex("\\bquelque chose\\b")

        /** The two halves of a negation typed side by side, or with three stops. */
        private val NEGATION = Regex("^ne ?(?:\\.{3}|…)? ?(jamais|rien|personne|aucun|aucune|pas encore|que|plus|guere|guère|ni|point)(?=$| )")
        private val NOT_A_LETTER = Regex("[()\\[\\]….,;:!?«»\"“”*/]+")
        private val BRACKETED = Regex("\\([^)]*\\)|\\[[^]]*]")

        /** What an English meaning starts with that a search leaves out: "to" before a verb, "a" or "the" before a noun. */
        private val ENGLISH_LEADS = listOf("to ", "a ", "an ", "the ")

        /**
         * Without accents « à » reads "a", so « à sec » would be "sec": a field that isn't the card's
         * first meaning may be French, and is read with these leads only.
         */
        private val LEADS_BUT_A = listOf("to ", "an ", "the ")

        /**
         * Where [term] goes in A to Z: lower case, no accents, and brackets and dots ignored, so
         * « (ne…) pas pour autant » sorts under N with the other ne… expressions, not before A.
         */
        fun sortKey(term: String): String =
            AnswerChecker.normalize(term, accents = false).replace(NOT_A_LETTER, " ").trim().replace(SPACES, " ")
    }
}
