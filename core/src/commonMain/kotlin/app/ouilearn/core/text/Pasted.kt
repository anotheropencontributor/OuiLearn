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
data class PastedError<out P>(val line: Int?, val at: String, val problem: P)

/**
 * What the lines of a message are to the app: no zero-width or direction marks, and one kind of line end.
 * Word ends some lines with a vertical tab, and a PDF its pages with a form feed.
 */
fun pastedLines(message: String): List<String> = message.replace(LINE_END, "\n").split('\n').map(::plainLine)

/**
 * [text] without what can't be seen and changes how the rest is shown or found: control characters,
 * marks of direction, and zero-width spaces. The joiner that holds an emoji together stays. What only
 * looks like French letters in a PDF is written with them, since no word with « e » and an accent apart,
 * or with « ﬁ » as one sign, is found in the decks.
 */
fun plainLine(text: String): String {
    val whole = if (text.any { it.category == CharCategory.NON_SPACING_MARK }) composeAccents(text) else text
    val out = StringBuilder(whole.length)
    for ((i, c) in whole.withIndex()) {
        when {
            c == '\t' -> out.append(' ')
            c == '\u2010' || c == '\u2011' -> out.append('-')
            c in LIGATURES -> out.append(LIGATURES.getValue(c))
            c.isISOControl() || c in UNSEEN -> {}
            // Half of a character can't be saved.
            c.isHighSurrogate() -> if (whole.getOrNull(i + 1)?.isLowSurrogate() == true) out.append(c)
            c.isLowSurrogate() -> if (i > 0 && whole[i - 1].isHighSurrogate()) out.append(c)
            else -> out.append(c)
        }
    }
    return out.toString().trim()
}

private val LINE_END = Regex("""(?:\r\n|\n)\u000C?|[\r\u000B\u000C\u0085\u2028\u2029]""")

private val UNSEEN = setOf('\u200B', '\u200E', '\u200F', '\u2060', '\uFEFF', '\u00AD', '\u061C') + ('\u202A'..'\u202E') + ('\u2066'..'\u2069')
