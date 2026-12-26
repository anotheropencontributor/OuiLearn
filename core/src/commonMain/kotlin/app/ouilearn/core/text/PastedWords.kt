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

/**
 * Reads the words of a text someone pasted under the spelling the decks have: « soeur » is « sœur »,
 * « Ecole » « école », « A demain » « à demain », and « étudiant·e·s » « étudiant ». Only a word that is
 * found nowhere as it stands is read another way, but for the « A » that opens a sentence.
 */
internal class PastedWords(private val words: WordIndex) {
    fun read(text: String, tokens: List<Token>): List<Token> {
        val out = ArrayList<Token>(tokens.size)
        var i = 0
        while (i < tokens.size) {
            val end = pastFeminine(text, tokens, i)
            val token = if (end > i) tokens[i].copy(end = endOf(text, tokens[end])) else tokens[i]
            out += token.copy(text = spelling(text, tokens, i, end > i))
            i = end + 1
        }
        return out
    }

    private fun spelling(text: String, tokens: List<Token>, i: Int, cut: Boolean): String {
        val word = tokens[i].text
        val capital = text[tokens[i].start].isUpperCase()
        if (word == "a" && capital && opensWithA(text, tokens, i)) return "à"
        if (knows(word)) return word
        if ("oe" in word) word.replace("oe", "œ").takeIf(::knows)?.let { return it }
        // « Ecole », « Etat », « Ca »: a keyboard gives no accent on a capital. « CA » is a company's sales.
        if (capital && (word.length > 2 || word.length == 2 && text[tokens[i].start + 1].isLowerCase())) {
            for (letter in ACCENTED[word[0]].orEmpty()) (letter + word.substring(1)).takeIf(::knows)?.let { return it }
        }
        // « étudiant-e-s », but not « prends-les »
        if ('-' in word && word.substringAfterLast('-') !in ALSO_WORDS) {
            val parts = word.split('-')
            val masculine = parts.dropLastWhile { it in FEMININE }
            if (masculine.size in 1 until parts.size) masculine.joinToString("-").takeIf(::knows)?.let { return it }
        }
        // « tou·te·s »
        return if (cut && knows("${word}s")) "${word}s" else word
    }

    private fun knows(word: String) = word in words.grammar || words.listed(word).isNotEmpty()

    /** « A Paris », « A 8 heures », and « A demain », but « A mangé trop vite » and « A. Daudet ». */
    private fun opensWithA(text: String, tokens: List<Token>, i: Int): Boolean {
        if (!startsSentence(text, tokens[i].start)) return false
        val after = text.getOrNull(tokens[i].end) ?: return false
        if (!after.isWhitespace()) return false
        if (digitFollows(text, tokens[i].end)) return true
        val next = tokens.getOrNull(i + 1)?.takeIf { joinable(text, tokens, i, 2) }?.text ?: return false
        return next !in COMPOUND_AUX && next != "été" && next != "eu" && words.candidates(next).firstOrNull()?.hasParticiple(next) != true
    }

    /** The last token of the endings written after the word at [i] for its feminine and plural, or [i] with none: « étudiant·e·s », « ami(e)s ». */
    private fun pastFeminine(text: String, tokens: List<Token>, i: Int): Int {
        var last = i
        while (true) {
            val next = tokens.getOrNull(last + 1) ?: return last
            val at = endOf(text, tokens[last])
            val fits = when (text.getOrNull(at)) {
                in DOTS -> next.start == at + 1 && next.text in FEMININE
                // « venu.Les autres » only lacks a space.
                '.' -> next.start == at + 1 && next.text in FEMININE && next.text !in ALSO_WORDS && text[next.start].isLowerCase()
                '(' -> next.start == at + 1 && next.text in FEMININE && text.getOrNull(next.end) == ')'
                else -> last > i && text.getOrNull(at - 1) == ')' && next.start == at && next.text == "s"
            }
            if (!fits) return last
            last++
        }
    }

    /** Where [token] ends, with the bracket that closes after it: « ami(e) ». */
    private fun endOf(text: String, token: Token): Int =
        if (text.getOrNull(token.end) == ')' && text.getOrNull(token.start - 1) == '(' && token.text in FEMININE && text.getOrNull(token.start - 2)?.isLetter() == true) token.end + 1 else token.end

    private companion object {
        private val DOTS = setOf('·', '•', '‧', '⋅')
        private val FEMININE = setOf(
            "e", "es", "s", "ne", "nes", "le", "les", "te", "tes", "se", "ses", "ve", "ves", "fe", "fes", "x",
            "ère", "ères", "ière", "ières", "euse", "euses", "rice", "rices", "trice", "trices", "ice", "ices", "esse", "esses",
        )
        /** Endings that are words too. */
        private val ALSO_WORDS = setOf("ne", "le", "les", "te", "tes", "se", "ses")
        private val ACCENTED = mapOf('e' to "éêè", 'a' to "âà", 'i' to "î", 'o' to "ô", 'u' to "ù", 'c' to "ç")
    }
}
