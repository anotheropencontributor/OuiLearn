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

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/**
 * A screen's title in its top bar. It keeps to one line, shrinking a little to fit, so a title
 * like Common mistakes doesn't wrap into a tall bar. A title too long for one line even then, such
 * as a lesson's name beside the bar's buttons, takes two lines rather than being cut short.
 */
@Composable
fun BarTitle(text: String) {
    val max = LocalTextStyle.current.fontSize
    Text(
        text,
        style = LocalTextStyle.current.linesToSize(),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        // Two lines of large text are taller than the bar, which then grows to them: this keeps them off its edges.
        modifier = Modifier.padding(vertical = if (largeText()) 10.dp else 4.dp).semantics { heading() },
        autoSize = OneLineFirst(min = 17.sp, max = if (max.isSpecified) max else 22.sp),
    )
}

/** The largest size from [max] down to [min] that fits on one line, or else the largest that fits on two without breaking a word. */
private class OneLineFirst(private val min: TextUnit, private val max: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        val sizes = generateSequence(max.value) { it - STEP }.takeWhile { it >= min.value }.toList()
        sizes.firstOrNull { size ->
            val layout = performLayout(constraints, text, size.sp)
            layout.lineCount == 1 && !layout.hasVisualOverflow
        }?.let { return it.sp }
        val whole = sizes + generateSequence(min.value - STEP) { it - STEP }.takeWhile { it >= min.value * WHOLE_WORDS }
        whole.firstOrNull { size -> performLayout(constraints, text, size.sp).let { !it.hasVisualOverflow && !it.splitsWord(text.text) } }?.let { return it.sp }
        sizes.firstOrNull { size -> !performLayout(constraints, text, size.sp).hasVisualOverflow }?.let { return it.sp }
        // Too long at any size, it ends in an ellipsis, but still breaks no word before that.
        whole.firstOrNull { size -> !performLayout(constraints, text, size.sp).splitsWord(text.text) }?.let { return it.sp }
        return min
    }

    override fun equals(other: Any?) = other is OneLineFirst && other.min == min && other.max == max

    override fun hashCode() = 31 * min.hashCode() + max.hashCode()

    private companion object {
        const val STEP = 0.5f

        /** How far under the smallest size a title goes so as not to break a word, which only large text asks for. */
        const val WHOLE_WORDS = 0.45f
    }
}
