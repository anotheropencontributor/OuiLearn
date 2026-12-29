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

/** Splits a paragraph and its translation into sentences that say the same thing. */
object SentencePairs {
    data class Pair(val fr: String, val en: String)

    /**
     * The sentences of [fr] with their English from [en], in order. A translator sometimes joins two
     * sentences or cuts one, and the rest would then have the wrong English. So a paragraph gives
     * nothing unless both sides have as many sentences, with questions in the same places and
     * lengths that could go together.
     */
    fun of(fr: String, en: String): List<Pair> {
        val french = split(fr)
        val english = split(en)
        if (french.size != english.size) return emptyList()
        val pairs = french.zip(english) { a, b -> Pair(a, b) }
        if (!pairs.all(::fits)) return emptyList()
        // A line of verse is often only part of a sentence, and so is the line after it.
        return pairs.filterIndexed { i, it -> ended(it.fr) && (i == 0 || ended(pairs[i - 1].fr)) && whole(it.fr) && whole(it.en) }
    }

    private fun fits(pair: Pair): Boolean {
        val ratio = pair.en.length.toFloat() / pair.fr.length
        return asks(pair.fr) == asks(pair.en) && (ratio in 0.5f..2f || pair.fr.length < SHORT)
    }

    private fun asks(sentence: String) = sentence.trimEnd { it in CLOSING }.endsWith('?')

    private fun ended(sentence: String) = sentence.trimEnd { it in CLOSING }.lastOrNull() in ENDS

    /** A sentence cut out of someone's speech can open a quotation without closing it, or the reverse. */
    private fun whole(sentence: String): Boolean =
        sentence.count { it == '«' || it == '“' } == sentence.count { it == '»' || it == '”' } && sentence.count { it == '"' } % 2 == 0

    /** Where each sentence of [text] starts, for a voice to begin at. The first is always 0. */
    fun starts(text: String): List<Int> {
        var from = 0
        val found = split(text).map { sentence -> text.indexOf(sentence, from).also { from = it + sentence.length } }
        return (listOf(0) + found.drop(1)).distinct()
    }

    /** [text] cut after each full stop, question or exclamation mark, or ellipsis that a new sentence follows, and at line breaks. */
    internal fun split(text: String): List<String> {
        val out = ArrayList<String>()
        for (line in text.lineSequence()) {
            var start = 0
            var i = 0
            while (i < line.length) {
                if (line[i] !in ENDS) {
                    i++
                    continue
                }
                val mark = i
                while (i < line.length && line[i] in ENDS) i++
                while (i < line.length && line[i] in CLOSING) {
                    // A straight quote after a space opens the next sentence rather than closing this one.
                    if (line[i] == '"' && line[i - 1].isWhitespace()) break
                    i++
                }
                val next = line.drop(i).trimStart(*OPENING)
                val spaced = i < line.length && line[i - 1].isWhitespace()
                if (spaced && next.firstOrNull()?.let { it.isUpperCase() || it.isDigit() } == true && !shortened(line, mark)) {
                    out += line.substring(start, i).trim()
                    start = i
                }
            }
            out += line.substring(start).trim()
        }
        return out.filter { s -> s.any { it.isLetter() } }
    }

    /** True at the full stop of « M. Seguin », "Mr. Seguin" or « J. Verne ». */
    private fun shortened(line: String, stop: Int): Boolean {
        if (line[stop] != '.') return false
        val word = line.substring(0, stop).takeLastWhile { it.isLetter() }
        return word in SHORTENED || word.length == 1 && word[0].isUpperCase()
    }

    private const val SHORT = 24
    private val ENDS = setOf('.', '!', '?', '…')
    private val CLOSING = setOf(' ', '\u00A0', '\u202F', '»', '”', '’', ')', '"')
    private val OPENING = charArrayOf(' ', '\u00A0', '\u202F', '«', '“', '‘', '(', '"', '—', '–', '-')
    private val SHORTENED = setOf("M", "MM", "Mr", "Mrs", "Ms", "Dr", "St", "Mme", "Mlle", "Me")
}
