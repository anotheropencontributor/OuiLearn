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
 * A line of a text someone pasted that the app can't use, with its number and why. [line] is null for
 * something about the whole text. [at] is the line as it was written.
 */
data class PastedError<out P>(val line: Int?, val at: String, val problem: P) {
    companion object {
        /** A table pasted by mistake has an error in each line. More than this is no help, and slow to show. */
        internal const val MOST = 50

        /** Enough of a line to find it by. */
        internal const val MOST_AT = 300
    }
}

/**
 * What the lines of a message are to the app: no zero-width or direction marks, and one kind of line end.
 * Word ends some lines with a vertical tab, and a PDF its pages with a form feed.
 */
fun pastedLines(message: String): List<String> = withLineEnds(message).split('\n').map(::plainLine)

/** [message] with one kind of line end, so that its lines have the same numbers everywhere. */
fun withLineEnds(message: String): String = message.replace(LINE_END, "\n")

/** Whether [line] is the `:end` of a text or a routine, whatever a program put around it. */
fun isEndLine(line: String): Boolean =
    '|' !in line && line.length <= END.length + 8 && line.replace(LIST_NUMBER, "").filter { it.isLetterOrDigit() || it == ':' }.lowercase() == END

/** What a numbered list has before a line. */
private val LIST_NUMBER = Regex("^\\s*\\d{1,3}[.)]\\s*(?=\\D)")

/** Whether nothing stands before [at] in its line of [message] but marks such as a quote or a bullet. */
internal fun startsLine(message: String, at: Int): Boolean {
    for (i in at - 1 downTo 0) {
        val c = message[i]
        if (c == '\n' || c == '\r') return true
        if (c == '|' || c.isLetterOrDigit()) return false
    }
    return true
}

/**
 * The quote marks and blanks right before [at] in [message], where a text or a routine starts. A pattern
 * that began with them would go through every run of blanks again from each of its characters, which
 * takes minutes on an iPhone for a message with millions of them.
 */
internal fun marksBefore(message: String, at: Int): String {
    var from = at
    while (from > 0 && at - from < MOST_MARKS && message[from - 1] in MARKS) from--
    return message.substring(from, at)
}

/** [line] without the marks an answer to an email puts before each one. */
internal fun unquoted(line: String): String = line.replace(QUOTE, "").trim()

/**
 * [text] without what can't be seen and changes how the rest is shown or found: control characters,
 * marks of direction, zero-width spaces, but for one that stands between two words, and the sign left
 * in the place of a picture. The joiner that holds an emoji together stays. What only looks like French
 * letters in a PDF is written with them, since no word with « e » and an accent apart, or with « ﬁ » as
 * one sign, is found in the decks. An accent or a prime typed for an apostrophe becomes one.
 */
fun plainLine(text: String): String {
    val whole = joinedAccents(text)
    val out = StringBuilder(whole.length)
    for ((i, c) in whole.withIndex()) {
        when {
            c == '\t' -> out.append(' ')
            // « l´école », « l`école », « lʼécole »: the keyboard's other apostrophes.
            c in APOSTROPHE_LIKE && betweenLetters(whole, i) -> out.append('’')
            // Some pages put a zero-width space between two words in place of a space.
            c == '\u200B' && betweenLetters(whole, i) -> out.append(' ')
            c == '\u2010' || c == '\u2011' -> out.append('-')
            c in LIGATURES -> out.append(LIGATURES.getValue(c))
            c.isISOControl() || c in UNSEEN -> {}
            // Half of a character can't be saved.
            c.isHighSurrogate() -> if (whole.getOrNull(i + 1)?.isLowSurrogate() == true) out.append(c)
            c.isLowSurrogate() -> if (i > 0 && whole[i - 1].isHighSurrogate()) out.append(c)
            else -> out.append(c)
        }
    }
    // A run of spaces is seen as one, and thousands would make each look at the text slow.
    return out.filterIndexed { i, c -> !(c.isWhitespace() && i > 0 && out[i - 1].isWhitespace()) }.toString().trim()
}

private fun betweenLetters(text: String, at: Int): Boolean =
    text.getOrNull(at - 1)?.isLetter() == true && text.getOrNull(at + 1)?.isLetter() == true

private const val END = ":end"
private const val MOST_MARKS = 40
private const val MARKS = "> \t\n\u000B\u000C\r"
private val LINE_END = Regex("""(?:\r\n|\n)\u000C?|[\r\u000B\u000C\u0085\u2028\u2029]""")
private val QUOTE = Regex("^>[>\\s]*")
private val UNSEEN = setOf('\u200B', '\u200E', '\u200F', '\u2060', '\uFEFF', '\u00AD', '\u061C', '\uFFFC') + ('\u202A'..'\u202E') + ('\u2066'..'\u2069')
