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

package app.ouilearn.ui.components

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * The most lines a field with an outline grows to before it scrolls in itself. Compose can't lay out
 * one taller than 262,142 pixels and would close the app, which a long paste comes to on a sharp screen.
 */
internal const val MOST_LINES = 500

/**
 * Far more than a word, its meanings, an example, or an answer takes. Android can't read a card of two
 * million characters again, and Compose can't lay out half a million on one line.
 */
private const val MOST_IN_A_FIELD = 1_000

/**
 * The longest report. It goes to GitHub inside a web address, which takes about 8,000 characters. Android
 * closes an app that hands over a million, or that keeps as many for when the learner comes back.
 */
internal const val MOST_IN_A_REPORT = 5_000

/**
 * This text, typed in place of [before], with no more than a field has room for. What is too much goes
 * from the end of what was typed, so what was there already stays, however long.
 */
internal fun String.within(before: String, most: Int = MOST_IN_A_FIELD): String = tooMuch(before, most)?.let { removeRange(it) } ?: this

internal fun TextFieldValue.within(before: String): TextFieldValue {
    val cut = text.tooMuch(before, MOST_IN_A_FIELD) ?: return this
    fun moved(at: Int) = if (at <= cut.first) at else maxOf(cut.first, at - cut.count())
    return TextFieldValue(text.removeRange(cut), TextRange(moved(selection.start), moved(selection.end)))
}

/**
 * This text on one line. Lines pasted in a field that shows only one would stay in it unseen, below the first.
 * Each letter keeps its place, and so does the cursor.
 */
internal fun TextFieldValue.onOneLine(): TextFieldValue =
    if (text.none { it in BREAKS }) this else TextFieldValue(text.onOneLine(), selection)

internal fun String.onOneLine(): String = map { if (it in BREAKS) ' ' else it }.joinToString("")

private const val BREAKS = "\n\r\t"

private fun String.tooMuch(before: String, most: Int): IntRange? {
    val over = length - maxOf(most, before.length)
    if (over <= 0) return null
    val end = length - commonSuffixWith(before).length
    // The half of an emoji left before the cut goes with the rest of it.
    val start = (end - over).let { if (it > 0 && this[it - 1].isHighSurrogate()) it - 1 else it }
    return start..<end
}
