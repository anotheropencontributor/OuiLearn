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

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Makes a text as tall as the letters it draws, so that the gaps around it look as wide as they are. A line of
 * large text has a lot of empty height of its own, and how much depends on its letters: « voix » has none that
 * hang below the line, and « grasse » has one. [text] and [style] are what the text draws. It may draw a longer
 * text, such as a sentence whose blank is filled in: where its last line stands is taken from what is drawn.
 * With [balanced], its lines are about as long as each other too ([balancedLines]). Where the text will turn into
 * [other], both get the same width and height, so that nothing under it moves then.
 */
@Composable
internal fun Modifier.asTallAsLetters(text: String, style: TextStyle, balanced: Boolean = false, other: String = text): Modifier {
    val measurer = rememberTextMeasurer()
    return layout { measurable, constraints ->
        val texts = setOf(text, other)
        fun within(width: Int) = texts.map { measurer.measure(it, style, constraints = Constraints(maxWidth = width)) }
        val full = within(constraints.maxWidth)
        val most = full.maxOf { it.lineCount }
        val width = if (balanced && most > 1 && !keepsItsLines(text)) {
            val longestWord = maxOf(full.maxOf { ceil(it.multiParagraph.minIntrinsicWidth).toInt() }, measurable.minIntrinsicWidth(Constraints.Infinity))
            // By the count of lines, since their letters may take more or less height where they break elsewhere.
            narrowest(constraints.maxWidth, longestWord) {
                within(it).all { lines -> lines.lineCount <= most }
            }
        } else {
            constraints.maxWidth
        }
        val drawn = measurable.measure(constraints.copy(minWidth = minOf(constraints.minWidth, width), maxWidth = width))
        val laid = if (width == constraints.maxWidth) full else within(width)
        val top = laid.first().lettersTop()
        val lowest = laid.maxBy { it.lastBaseline }
        val last = drawn[LastBaseline]
        val further = if (last == AlignmentLine.Unspecified) 0 else last - lowest.lastBaseline.roundToInt()
        val bottom = lowest.lettersBottom() + if (texts.size == 1) further else further.coerceAtLeast(0)
        val across = maxOf(drawn.width, constraints.minWidth)
        layout(across, (bottom - top).coerceAtLeast(0)) { drawn.place((across - drawn.width) / 2, -top) }
    }
}

/** A line over or under the word in the middle of a page, with no empty height of its own. On two lines, they are about as long as each other. */
@Composable
internal fun CentredLine(text: String, style: TextStyle, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(text, style = style, color = color, textAlign = TextAlign.Center, modifier = Modifier.asTallAsLetters(text, style, balanced = true))

/** Where the tallest letter of the first line starts. */
internal fun TextLayoutResult.lettersTop(): Int = (firstBaseline - (line(0).maxOfOrNull(::rise) ?: LOW) * letterSize()).roundToInt()

/** Where the letter that hangs lowest in the last line ends. */
internal fun TextLayoutResult.lettersBottom(): Int = (lastBaseline + (line(lineCount - 1).maxOfOrNull(::fall) ?: 0f) * letterSize()).roundToInt()

private fun TextLayoutResult.line(index: Int) = layoutInput.text.text.substring(getLineStart(index), getLineEnd(index, visibleEnd = true))

private fun TextLayoutResult.letterSize() = with(layoutInput.density) { layoutInput.style.fontSize.toPx() }

/** How far a letter stands over the line, as a share of the text size. Literata and Inter differ by 0.04 at most. */
private fun rise(letter: Char): Float = when (letter) {
    in "ÀÂÄÉÈÊËÎÏÔÖÙÛÜŸ" -> 0.94f
    in "bdfhklijàâäéèêëîïôöùûüÿ’'()/" -> 0.77f
    in 'A'..'Z', in '0'..'9', 'Ç', 'Œ', 'Æ', '!', '?' -> CAPITAL
    't' -> 0.68f
    else -> LOW
}

/** How far a letter hangs under the line, as a share of the text size. */
private fun fall(letter: Char): Float = when (letter) {
    in "gjpqyÿçÇ" -> 0.23f
    in "Q,;()/" -> 0.17f
    else -> 0f
}

private const val CAPITAL = 0.72f

/** The height of x, and of every letter without a stem. */
private const val LOW = 0.53f
