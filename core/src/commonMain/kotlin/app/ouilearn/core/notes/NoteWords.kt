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

package app.ouilearn.core.notes

import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordMarker
import app.ouilearn.core.text.foldAccents
import app.ouilearn.core.text.plainCharacters

/**
 * A French word in a note, from [start] until [end] (exclusive). [guessed] says that it was only found
 * by leaving out the accents: « eleve » for « élève ».
 */
data class NoteWord(val start: Int, val end: Int, val word: MarkWord, val guessed: Boolean = false)

/**
 * Finds the word that the line under a note is about: the one at the cursor, or the one selected.
 *
 * Notes are in two languages, and many words are French and English at once (« but », « main »,
 * « page », « coin »). So a part of a line that is clearly English is left alone unless the learner
 * selects a word in it. What English looks like is read from the meanings of the decks' own words,
 * with the small words that a meaning rarely holds.
 */
class NoteWords(private val marker: WordMarker) {
    private val english: Set<String> by lazy {
        marker.deckWords.flatMapTo(HashSet()) { word -> WORD.findAll(plainCharacters(word.gloss).lowercase()).map { it.value } }
    }

    /** Reads the meanings now rather than at the first word: call it off the main thread. */
    fun prepare() {
        val _ = english.size
    }

    /** The word at [cursor] in [text], or null where there is none to show. */
    fun at(text: String, cursor: Int): NoteWord? {
        val part = part(text, cursor) ?: return null
        val at = cursor - part.start
        val word = marker.tappable(part.text).firstOrNull { at in it.start..it.end && (at < it.end || part.text.getOrNull(at)?.isLetter() != true) }
            ?: return null
        if (isEnglish(part.text)) return null
        val typed = part.text.substring(word.start, word.end)
        // A word that only English has, in a line that says nothing either way.
        if (isOnlyEnglish(typed)) return null
        word.word?.let { return NoteWord(part.start + word.start, part.start + word.end, it.copy(surface = typed)) }
        return unaccented(typed)?.let { NoteWord(part.start + word.start, part.start + word.end, it, guessed = true) }
    }

    /** The word or expression selected from [start] until [end], whatever language stands around it. */
    fun selected(text: String, start: Int, end: Int): NoteWord? {
        if (end - start !in 1..LONGEST) return null
        val raw = text.substring(start, end)
        val from = raw.indexOfFirst { it.isLetter() }
        val to = raw.indexOfLast { it.isLetter() } + 1
        if (from < 0) return null
        val typed = raw.substring(from, to)
        fun found(word: MarkWord, guessed: Boolean) = NoteWord(start + from, start + to, word, guessed)
        marker.tappable(typed).singleOrNull()?.word?.let { return found(it.copy(surface = typed), guessed = false) }
        val matches = marker.lookup(typed, suggestions = false, strictAccents = true)
        (matches.entries.firstOrNull() ?: matches.grammar.firstOrNull())?.let { return found(it.copy(surface = typed), guessed = false) }
        return unaccented(typed)?.let { found(it, guessed = true) }
    }

    /** The word that [typed] is without its accents: the one learned first of those spelled like it (élève before élevé), then a form of one. */
    private fun unaccented(typed: String): MarkWord? {
        val plain = foldAccents(plainCharacters(typed)).lowercase()
        if (plain in ENGLISH) return null
        val found = marker.lookup(typed, suggestions = false)
        return found.entries.filter { foldAccents(plainCharacters(it.term)).lowercase() == plain }.minByOrNull { it.level }
            ?: found.entries.firstOrNull() ?: found.grammar.firstOrNull()
    }

    private class Part(val text: String, val start: Int)

    /** The part of the line that [cursor] is in: up to a sign that sets a word apart from its meaning, or the end of a sentence. */
    private fun part(text: String, cursor: Int): Part? {
        if (cursor !in 0..text.length) return null
        val from = maxOf(0, cursor - REACH)
        val to = minOf(text.length, cursor + REACH)
        var start = cursor
        while (start > from && !text.isBreak(start - 1)) start--
        // Not from the middle of a word, in a paragraph longer than the reach.
        if (start == from && from > 0) while (start < cursor && !text[start].isWhitespace()) start++
        var end = cursor
        while (end < to && !text.isBreak(end)) end++
        return Part(text.substring(start, end), start)
    }

    private fun String.isBreak(i: Int): Boolean = when (this[i]) {
        '\n', '\t', '=', ':', ';', '–', '—', '→', '/', '(', ')', '[', ']', '«', '»', '!', '?', '|', '•' -> true
        '-' -> getOrNull(i - 1)?.isWhitespace() != false || getOrNull(i + 1)?.isWhitespace() != false
        '.' -> getOrNull(i + 1)?.isLetter() != true
        else -> false
    }

    /**
     * Whether more of [part] can only be English than can only be French. Words that are both don't
     * count, and neither do names.
     */
    private fun isEnglish(part: String): Boolean {
        var french = 0
        var english = 0
        val plain = plainCharacters(part).lowercase()
        for (match in WORD.findAll(plain)) {
            when {
                isOnlyEnglish(match.value) -> english++
                isOnlyFrench(match.value) -> french++
            }
        }
        return english > french
    }

    private fun isOnlyEnglish(typed: String): Boolean {
        val word = plainCharacters(typed).lowercase()
        if (word in ENGLISH || CONTRACTED.containsMatchIn(word)) return true
        if (word in FRENCH || isAccented(word) || !isInEnglish(word)) return false
        return marker.lookup(word, suggestions = false, strictAccents = true).let { it.entries.isEmpty() && it.grammar.isEmpty() } && unaccented(word) == null
    }

    private fun isOnlyFrench(typed: String): Boolean {
        val word = plainCharacters(typed).lowercase()
        if (word in FRENCH || isAccented(word) || ELISION.containsMatchIn(word)) return true
        return !isInEnglish(word) && unaccented(word) != null
    }

    private fun isAccented(word: String) = foldAccents(word) != word || 'œ' in word

    private fun isInEnglish(word: String): Boolean = word in english || ENDINGS.any { (ending, base) ->
        word.length > ending.length + 2 && word.endsWith(ending) && word.dropLast(ending.length) + base in english
    }

    private companion object {
        /** How far around the cursor a part is looked for. Longer than any sentence worth reading as one. */
        const val REACH = 300

        /** The longest selection that is looked up as one expression. */
        const val LONGEST = 80

        val WORD = Regex("""\p{L}+(?:['-]\p{L}+)*+""")

        val CONTRACTED = Regex("""(n't|'(s|re|ve|ll|d|m))$""")
        val ELISION = Regex("""^(l|d|j|m|t|s|n|c|qu|jusqu|lorsqu|puisqu)'""")

        /** What is left of an English word without its ending: « coins », « stories », « changed », « writing ». */
        val ENDINGS = listOf("s" to "", "es" to "", "ies" to "y", "ed" to "", "ed" to "e", "ing" to "", "ing" to "e")

        /** Small English words that are no French word, and those that a learner writes in English far more often than in French. */
        val ENGLISH = (
            "the this that these those is are was were am be been being it its i you your we our they them their he she his her him " +
                "and of to too in into with without from for by at not no yes do does did don't have has had can could will would should must may might " +
                "what when where which who why how if then than so because about after before two three five seven eight nine ten " +
                "there here every each all some any many much more most other same only also very just like"
            ).split(' ').toSet()

        /** Small French words that a borrowed meaning can hold too (« à la carte », « coup d'état »). */
        val FRENCH = (
            "le la les un une des du de et est je tu il elle nous vous ils elles que qui dans pour avec sur sous par pas ne au aux ce cette ces cet " +
                "mon ma mes ton ta tes sa ses notre votre leur nos vos leurs mais ou donc ni car se me te lui y en quand comme si sans chez " +
                "suis es sommes sont ai avons avez ont fait"
            ).split(' ').toSet()
    }
}
