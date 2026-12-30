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

/** One word of a text, in lower case, at [start] until [end] (exclusive). */
internal data class Token(val text: String, val start: Int, val end: Int)

// Possessive: Java calls itself for every repeat of a group it could step back from, and runs out of stack.
private val WORD = Regex("""\p{L}+(?:-\p{L}+)*+""")

/** What a capital may follow without being a name: the end of a sentence, an opening quotation mark or a dash. */
private const val SENTENCE_OPENERS = "\n.!?…«“\"(—–-"

/** The dotted İ of a Turkish keyboard is read as I: its own lower case has two characters, and the word would outgrow its place in the [text]. */
internal fun tokens(text: String): List<Token> =
    WORD.findAll(text).map { Token(it.value.replace('İ', 'I').lowercase(), it.range.first, it.range.last + 1) }.toList()

/** Tokens [i] to [i]+[n] form one expression only if nothing but spaces or apostrophes separate them. */
internal fun joinable(text: String, tokens: List<Token>, i: Int, n: Int): Boolean {
    for (k in i until i + n - 1) {
        for (c in tokens[k].end until tokens[k + 1].start) {
            val ch = text[c]
            if (!ch.isWhitespace() && ch != '\'' && ch != '’') return false
        }
    }
    return true
}

/** Whether a number in figures comes next in [text]: « il reste 3 places ». */
internal fun digitFollows(text: String, from: Int): Boolean {
    for (c in from until text.length) if (!text[c].isWhitespace()) return text[c].isDigit()
    return false
}

/** Whether [text] is a title or a message all in capitals, where a capital marks no name. */
internal fun inCapitals(text: String): Boolean = text.none { it.isLowerCase() }

/** Whether the word at [start] opens the text, a line, a sentence, a quotation or a line of dialogue. */
internal fun startsSentence(text: String, start: Int): Boolean {
    var i = start - 1
    while (i >= 0 && text[i] != '\n' && text[i].isWhitespace()) i--
    return i < 0 || text[i] in SENTENCE_OPENERS
}

// The words that more than one part of the finder asks about.

/** Words that drop their last vowel before another vowel, and take the apostrophe with them. */
internal val ELIDED = setOf("l", "d", "j", "m", "t", "s", "n", "c", "ç", "qu", "jusqu", "lorsqu", "puisqu", "quoiqu", "presqu")

/** Determiners that are also object pronouns. */
internal val OBJECT_OR_ARTICLE = setOf("le", "la", "l", "les", "leur")
internal val MEME = setOf("même", "mêmes")
internal val ETRE_AUX = setOf(
    "suis", "es", "est", "sommes", "êtes", "sont",
    "étais", "était", "étions", "étiez", "étaient",
    "fus", "fut", "fûmes", "fûtes", "furent",
    "serai", "seras", "sera", "serons", "serez", "seront",
    "serais", "serait", "serions", "seriez", "seraient",
    "sois", "soit", "soyons", "soyez", "soient",
    "fusse", "fusses", "fût", "fussions", "fussiez", "fussent",
)
internal val AVOIR_AUX = setOf(
    "ai", "as", "a", "avons", "avez", "ont",
    "avais", "avait", "avions", "aviez", "avaient",
    "eus", "eut", "eûmes", "eûtes", "eurent",
    "aurai", "auras", "aura", "aurons", "aurez", "auront",
    "aurais", "aurait", "aurions", "auriez", "auraient",
    "aie", "aies", "ait", "ayons", "ayez", "aient",
    "eusse", "eusses", "eût", "eussions", "eussiez", "eussent",
)
internal val COMPOUND_AUX = ETRE_AUX + AVOIR_AUX
