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
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.inflections
import app.ouilearn.core.text.joinable
import app.ouilearn.core.text.tokens
import app.ouilearn.core.text.uninflected

/**
 * What an English to French card asks with. Many meanings say in brackets which use of the French
 * word they are for (« appartenir », "(appartenir à) to belong to"), which is the answer the card is
 * asking for, so the word is left out of them until the answer shows: "(… à) to belong to".
 */
object CardPrompt {
    private const val LEFT_OUT = "…"
    private val BRACKET = Regex("""\([^()]*\)""")
    private val SIDES = Regex(""" ?/ ?""")

    /** What stands in front of a headword without being the word asked for. */
    private val LEADING = setOf("le", "la", "l", "les", "un", "une", "des", "se", "s")

    /** The first [count] meanings of [entry], without the word it asks for. */
    fun meanings(entry: Entry, count: Int): List<String> {
        val meanings = entry.en.take(count)
        if (meanings.none { '(' in it }) return meanings
        val words = entry.term.replace(BRACKET, " ").split(SIDES).map { side ->
            tokens(side).map { it.text }.let { all -> all.dropWhile { it in LEADING }.ifEmpty { all } }
        }.filter { it.isNotEmpty() }
        // « dollar » is "dollar": there is nothing to keep back, and its bracket is in English. "To mine
        // (to lay mines in)" says one of « miner »'s forms, which is no reason to keep « miner » itself.
        val said = meanings.flatMap { m -> tokens(m.replace(BRACKET, " ")).map { it.text } }
        val answers = words.filterNot { it.size == 1 && it.single() in said }
        val single = answers.filter { it.size == 1 }.flatMapTo(mutableSetOf()) { (word) ->
            val forms = if (entry.pos.orEmpty().startsWith("verbe")) FrenchConjugator.wordForms(word) else inflections(word, "adjectif") + feminines(word) + (word + "x")
            // « menotte » for « menottes », in "(une menotte) little hand".
            val singulars = if (entry.gender?.plural == true) uninflected(word).filterNot { it.second }.map { it.first } else emptyList()
            listOf(word) + singulars + forms.filterNot { it in said || it.removeSuffix("s") in said }
        }
        val phrases = answers.filter { it.size > 1 }
        return meanings.map { m -> BRACKET.replace(m) { without(it.value, single, phrases, said.toSet()) } }
    }

    /** « porteuse », « rondelette » and « franche », which [inflections] doesn't make. */
    private fun feminines(word: String): List<String> = when {
        word.endsWith("eur") -> word.dropLast(1) + "se"
        word.endsWith("et") -> word + "te"
        word.endsWith("c") -> word + "he"
        else -> null
    }?.let { listOf(it, it + "s") }.orEmpty()

    /** [text] without the answer. [said] is what the card says outside its brackets. */
    private fun without(text: String, single: Set<String>, phrases: List<List<String>>, said: Set<String>): String {
        // "Native" looks like a form of « natif », but in "locuteur natif: native speaker" it is English.
        fun isEnglish(word: String, at: Int) = word in said && text.lastIndexOf(':', at) > text.lastIndexOfAny(charArrayOf(',', ';'), at)
        fun isAnswer(word: String, at: Int) = word in single || !isEnglish(word, at) && uninflected(word).any { it.first in single }
        val all = tokens(text)
        val out = StringBuilder()
        var from = 0
        fun leaveOut(start: Int, end: Int) {
            out.append(text, from, start).append(LEFT_OUT)
            // « veuillez agréer… » ends in one of its own.
            from = if (text.startsWith(LEFT_OUT, end)) end + 1 else end
        }
        var i = 0
        while (i < all.size) {
            val token = all[i]
            val phrase = phrases.firstOrNull { p ->
                i + p.size <= all.size && p.indices.all { all[i + it].text == p[it] } && joinable(text, all, i, p.size)
            }
            when {
                phrase != null -> leaveOut(token.start, all[i + phrase.size - 1].end)
                isAnswer(token.text, token.start) -> leaveOut(token.start, token.end)
                // « loup-garou » for « garou ».
                '-' in token.text -> {
                    var start = token.start
                    for (part in token.text.split('-')) {
                        if (isAnswer(part, start)) leaveOut(start, start + part.length)
                        start += part.length + 1
                    }
                }
            }
            i += phrase?.size ?: 1
        }
        return out.append(text, from, text.length).toString()
    }
}
