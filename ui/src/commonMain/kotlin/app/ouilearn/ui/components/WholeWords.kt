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

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Text that may wrap between words but never splits one: at large text sizes on a narrow screen,
 * the size steps down from [max] towards [min] until every word fits on its line, and all of the lines
 * where they are limited. For short labels
 * in narrow places, such as tabs and figure tiles.
 */
class WholeWords(private val min: TextUnit, private val max: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        var size = max.value
        while (size > min.value) {
            val layout = performLayout(constraints, text, size.sp)
            if (!layout.splitsWord(text.text) && !layout.hasVisualOverflow) return size.sp
            size -= STEP
        }
        return min
    }

    override fun equals(other: Any?) = other is WholeWords && other.min == min && other.max == max

    override fun hashCode() = 31 * min.hashCode() + max.hashCode()

    private companion object {
        const val STEP = 0.5f
    }
}

internal fun TextLayoutResult.splitsWord(text: String): Boolean =
    (0 until lineCount - 1).any { line ->
        val end = getLineEnd(line)
        end in 1 until text.length && (text[end - 1] in NO_BREAK || text[end - 1].isLetter() && (text[end].isLetter() || text[end] in BOUND))
    }

/** The spaces no line ends on unless what they hold together is wider than the line. */
private const val NO_BREAK = "\u00A0\u202F"

/** What stands with the word before it: a sign, a closing bracket, or in France the no-break space in front of a sign. */
private const val BOUND = "?!:;.,…»)$NO_BREAK"

/** Lines as close as in the full size when the text shrinks to fit. A line height in sp stays that of the full size. */
internal fun TextStyle.linesToSize(): TextStyle =
    if (fontSize.isSp && lineHeight.isSp) copy(lineHeight = (lineHeight.value / fontSize.value).em) else this

/**
 * One text size for the labels of a row of buttons, so that a long label doesn't come out smaller
 * than its neighbours: the largest size, from [style]'s down to [min], at which each of [labels] fits
 * [room] on one line.
 */
@Composable
fun sharedLabelSize(labels: List<String>, room: Dp, style: TextStyle, min: TextUnit = SMALLEST_LABEL): TextUnit {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(labels, room, style, min, density) {
        val width = with(density) { room.toPx() }
        var size = style.fontSize.value
        while (size > min.value) {
            if (measurer.fit(labels, style.copy(fontSize = size.sp), width)) break
            size -= SHARED_STEP
        }
        maxOf(size, min.value).sp
    }
}

/**
 * Whether each of [labels] fits [room] on one line at the smallest size [sharedLabelSize] goes down
 * to. Where they don't, at the largest system text sizes, the row needs another shape. With more
 * [lines] a label may wrap between its words, but not inside one.
 */
@Composable
fun labelsFit(labels: List<String>, room: Dp, style: TextStyle, min: TextUnit = SMALLEST_LABEL, lines: Int = 1): Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(labels, room, style, min, lines, density) {
        val width = with(density) { room.toPx() }
        if (lines == 1) measurer.fit(labels, style.copy(fontSize = min), width) else measurer.wrap(labels, style.copy(fontSize = min), width, lines)
    }
}

/** How wide each of [labels] is on one line. */
@Composable
internal fun labelWidths(labels: List<String>, style: TextStyle): List<Dp> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(labels, style, density) {
        with(density) { labels.map { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width.toDp() } }
    }
}

/** How much room the longest word in [texts] needs. */
@Composable
internal fun longestWord(texts: List<String>, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(texts, style, density, measurer) {
        with(density) { (texts.maxOfOrNull { measurer.measure(it, style).multiParagraph.intrinsics.minIntrinsicWidth } ?: 0f).toDp() }
    }
}

/** A [text] that stands alone, such as a word or the title of a row, made a little smaller where its longest word would break at a large text size. */
@Composable
fun WholeText(text: String, style: TextStyle, modifier: Modifier = Modifier) = WholeText(remember(text) { AnnotatedString(text) }, style, modifier)

@Composable
fun WholeText(text: AnnotatedString, style: TextStyle, modifier: Modifier = Modifier) =
    Text(text, modifier, style = style.linesToSize(), autoSize = WholeWords(min = style.fontSize * LEAST_WHOLE, max = style.fontSize))

/** Below this share of its size, a word is better broken. */
private const val LEAST_WHOLE = 0.6f

/** This style, made smaller where the longest word of [text] is wider than [room], down to a point where it is better broken. */
@Composable
internal fun TextStyle.keepingWhole(text: String, room: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val full = this
    return remember(text, full, room, density, measurer) {
        val width = with(density) { room.toPx() }
        // A line may end after a hyphen too.
        val words = text.replace("-", "- ").split(' ')
        fun widest(style: TextStyle) = words.maxOf { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width }
        val longest = widest(full)
        var scale = if (longest > width) (width / longest).coerceAtLeast(LEAST_KEPT) else 1f
        // Letters don't narrow evenly with their size.
        while (scale < 1f && scale > LEAST_KEPT && widest(full.scaled(scale)) > width.toInt()) scale -= 0.01f
        full.scaled(scale)
    }
}

private const val LEAST_KEPT = 0.3f

internal fun TextStyle.scaled(by: Float): TextStyle = if (by == 1f) this else copy(fontSize = fontSize * by, lineHeight = lineHeight * by)

/**
 * This style, larger for a [text] [room] wide that has half of a folded page to itself. A text that
 * would then leave too little of its half for what stands around it keeps its size.
 */
@Composable
internal fun TextStyle.largerInHalf(text: String, room: Dp): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val half = LocalHalfHeight.current
    val usual = this
    val larger = scaled(WORD_IN_HALF).keepingWhole(text, room)
    return remember(text, usual, larger, room, half, density, measurer) {
        val height = with(density) { measurer.measure(text, larger, constraints = Constraints(maxWidth = room.roundToPx().coerceAtLeast(0))).size.height.toDp() }
        if (height <= half * WORD_SHARE) larger else usual
    }
}

/** How much larger a word on its own is in its half of a page that splits at a fold. */
private const val WORD_IN_HALF = 1.25f

/** The most of its half that such a word takes. */
private const val WORD_SHARE = 0.33f

private fun TextMeasurer.fit(labels: List<String>, style: TextStyle, width: Float): Boolean =
    labels.all { measure(it, style, maxLines = 1, softWrap = false).size.width <= width }

private fun TextMeasurer.wrap(labels: List<String>, style: TextStyle, width: Float, lines: Int): Boolean =
    labels.all {
        val layout = measure(it, style, maxLines = lines, constraints = Constraints(maxWidth = width.toInt().coerceAtLeast(0)))
        !layout.hasVisualOverflow && !layout.splitsWord(it)
    }

private val SMALLEST_LABEL = 10.sp

/** The smallest a label gets where nothing else keeps its words whole. At the largest text sizes that is still about its usual size. */
@Composable
internal fun smallestLabel(): TextUnit = SMALLEST_LABEL * (1.4f / LocalDensity.current.fontScale).coerceIn(0.6f, 1f)

private const val SHARED_STEP = 0.5f

/**
 * What a search field says while it is empty, kept to one line: at large text sizes it shrinks
 * rather than wraps, so the field is as tall empty as with a word typed in it. Without the wrap
 * turned off, a hint too long even at the smallest size lost its last words to a second line
 * that never showed.
 */
@Composable
fun SearchHint(text: String) {
    Text(
        text,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = SMALLEST_LABEL * (1f / LocalDensity.current.fontScale).coerceIn(0.8f, 1f), maxFontSize = MaterialTheme.typography.bodyLarge.fontSize),
    )
}
