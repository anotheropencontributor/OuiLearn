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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.Spacing
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Buttons side by side at equal widths when every label fits on one line at that width, and one
 * above the other at full width when one doesn't. A plain Row with weights would break a long label
 * mid-word at large text sizes or in French. With [uneven], a long label may take some of a short
 * one's share before they stack. With [lead], the first takes all the room the others leave, and with
 * [wrap] too its label may take a second line there, as long as its longest word fits. With [trail], the last
 * takes that room. Without [fill], buttons side by side keep their own widths, for a page too wide to
 * fill with two of them.
 */
@Composable
fun SideBySideOrStacked(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    uneven: Boolean = false,
    lead: Boolean = false,
    wrap: Boolean = false,
    trail: Boolean = false,
    fill: Boolean = true,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val width = constraints.maxWidth
        val count = measurables.size.coerceAtLeast(1)
        val share = (width - gap * (count - 1)) / count
        val natural = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val spare = width - gap * (count - 1) - natural.sum()
        val widths = when {
            !fill -> natural.takeIf { spare >= 0 }
            lead -> natural.mapIndexed { i, it -> if (i == 0) it + spare else it }
                .takeIf { spare >= 0 || wrap && it.first() >= measurables.first().minIntrinsicWidth(Constraints.Infinity) && measurables.first().minIntrinsicHeight(it.first()) <= measurables.first().minIntrinsicHeight(Constraints.Infinity) * 2 }
            trail -> natural.mapIndexed { i, it -> if (i == natural.lastIndex) it + spare else it }.takeIf { spare >= 0 }
            natural.all { it <= share } -> natural.map { share }
            uneven && spare >= 0 -> natural.map { it + spare / count }
            else -> null
        }
        if (widths != null) {
            val height = measurables.zip(widths).maxOfOrNull { (it, w) -> it.minIntrinsicHeight(w) } ?: 0
            val placeables = measurables.zip(widths).map { (it, w) ->
                it.measure(Constraints(minWidth = w, maxWidth = w, minHeight = height, maxHeight = maxOf(height, constraints.maxHeight)))
            }
            val rowHeight = placeables.maxOfOrNull { it.height } ?: 0
            layout(width, rowHeight) {
                var x = 0
                placeables.forEach { it.placeRelative(x, (rowHeight - it.height) / 2); x += it.width + gap }
            }
        } else {
            val placeables = measurables.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
            val total = placeables.sumOf { it.height } + gap * (placeables.size - 1).coerceAtLeast(0)
            layout(width, total) {
                var y = 0
                placeables.forEach { it.placeRelative(0, y); y += it.height + gap }
            }
        }
    }
}

/**
 * The buttons at the foot of a panel. On a phone they are as wide as the panel, the first with the room
 * the others leave, or all with a share of it when [equal]. Left at their own widths they stood in one
 * corner of it. In a wide layout they keep their own widths, as a panel there is too wide to fill.
 */
@Composable
fun PanelButtons(modifier: Modifier = Modifier, spacing: Dp = 8.dp, equal: Boolean = false, content: @Composable () -> Unit) =
    SideBySideOrStacked(modifier.fillMaxWidth(), spacing, uneven = equal, lead = !equal, fill = !LocalWideLayout.current, content = content)

/**
 * [end] at the end of [main]'s line, or under it from the start where that would leave [main] less
 * than its longest word. At large text sizes on a phone, a heading beside a count or a button was
 * otherwise broken in the middle of its words. With [oneLine], [end] goes under it as soon as [main]
 * would need a second line beside it. A text button gives as its [reach] the room at the side of its
 * words, so that those and not its edge stand level with the rest of the page. [lower] is how far under
 * the middle of the line [end] stands beside [main]: see [middleDrop].
 */
@Composable
fun EndOrUnder(
    end: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    gap: Dp = Spacing.m,
    under: Dp = Spacing.xs,
    alignment: Alignment.Vertical = Alignment.CenterVertically,
    oneLine: Boolean = false,
    reach: Dp = 0.dp,
    lower: Dp = 0.dp,
    main: @Composable () -> Unit,
) {
    Layout(listOf(main, end), modifier) { (mains, ends), constraints ->
        val width = constraints.maxWidth
        val side = ends.firstOrNull()
        val room = if (side == null) width else minOf(width, width + reach.roundToPx() - gap.roundToPx() - side.maxIntrinsicWidth(Constraints.Infinity))
        val beside = side == null || mains.first().run { if (oneLine) maxIntrinsicWidth(Constraints.Infinity) else minIntrinsicWidth(Constraints.Infinity) } <= room
        val first = mains.first().measure(if (beside) Constraints(minWidth = room, maxWidth = room) else Constraints(maxWidth = width))
        val last = side?.measure(Constraints(maxWidth = width))
        if (beside) {
            val height = maxOf(first.height, last?.height ?: 0, constraints.minHeight)
            layout(width, height) {
                first.placeRelative(0, alignment.align(first.height, height))
                last?.placeRelative(width + reach.roundToPx() - last.width, alignment.align(last.height, height) + lower.roundToPx())
            }
        } else {
            layout(width, first.height + under.roundToPx() + (last?.height ?: 0)) {
                first.placeRelative(0, 0)
                last?.placeRelative(-reach.roundToPx(), first.height + under.roundToPx())
            }
        }
    }
}

/**
 * A word and what stands beside it, such as its meaning, each with its [share] of the line. Where
 * that is less than a longest word needs, that side takes some of the other's room, and where both
 * need more than there is, [meaning] goes under [word]. Weights in a Row broke long words in two
 * columns on a small tablet. [leastWord] and [leastMeaning] are the room those of the rows around
 * this one need, so that all of the rows are laid out alike. With [byFirstLine], the first lines of
 * the two stand level.
 */
@Composable
fun WordAndMeaning(
    word: @Composable () -> Unit,
    meaning: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    gap: Dp = Spacing.l,
    share: Float = 0.5f,
    leastWord: Dp = 0.dp,
    leastMeaning: Dp = 0.dp,
    byFirstLine: Boolean = false,
) {
    Layout(listOf(word, meaning), modifier) { (words, meanings), constraints ->
        val width = constraints.maxWidth
        val room = (width - gap.roundToPx()).coerceAtLeast(0)
        val wordNeeds = maxOf(words.first().minIntrinsicWidth(Constraints.Infinity), ceil(leastWord.toPx()).toInt())
        val meaningNeeds = maxOf(meanings.first().minIntrinsicWidth(Constraints.Infinity), ceil(leastMeaning.toPx()).toInt())
        if (wordNeeds + meaningNeeds <= room) {
            val wordWidth = (room * share).roundToInt().coerceIn(wordNeeds, room - meaningNeeds)
            val first = words.first().measure(Constraints.fixedWidth(wordWidth))
            val last = meanings.first().measure(Constraints.fixedWidth(room - wordWidth))
            val down = first[FirstBaseline] - last[FirstBaseline]
            val level = byFirstLine && first[FirstBaseline] != AlignmentLine.Unspecified && last[FirstBaseline] != AlignmentLine.Unspecified
            val firstTop = if (level) maxOf(0, -down) else 0
            val lastTop = if (level) maxOf(0, down) else 0
            val height = maxOf(first.height + firstTop, last.height + lastTop, constraints.minHeight)
            layout(width, height) {
                first.placeRelative(0, if (level) firstTop else (height - first.height) / 2)
                last.placeRelative(width - last.width, if (level) lastTop else (height - last.height) / 2)
            }
        } else {
            val first = words.first().measure(Constraints.fixedWidth(width))
            val last = meanings.first().measure(Constraints.fixedWidth(width))
            val height = maxOf(first.height + last.height, constraints.minHeight)
            layout(width, height) {
                val top = (height - first.height - last.height) / 2
                first.placeRelative(0, top)
                last.placeRelative(0, top + first.height)
            }
        }
    }
}

/**
 * Puts buttons side by side in equal shares of the width, each as tall as the tallest. The height is
 * worked out at the exact width the buttons get: a row of weights rounds that width by a pixel, and a
 * label that only just fitted then broke into a second line with no room for it. With large text, where
 * a share is narrower than a label's longest word, they go one under the other.
 */
@Composable
fun EqualButtons(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val share = ((constraints.maxWidth - gap * (measurables.size - 1)) / measurables.size.coerceAtLeast(1)).coerceAtLeast(0)
        if (measurables.any { it.minIntrinsicWidth(Constraints.Infinity) > share }) {
            val rows = measurables.map { it.measure(Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth)) }
            return@Layout layout(constraints.maxWidth, rows.sumOf { it.height } + gap * (rows.size - 1)) {
                var y = 0
                rows.forEach { it.placeRelative(0, y); y += it.height + gap }
            }
        }
        val height = measurables.maxOfOrNull { it.minIntrinsicHeight(share) } ?: 0
        val placeables = measurables.map { it.measure(Constraints(minWidth = share, maxWidth = share, minHeight = height)) }
        val rowHeight = placeables.maxOfOrNull { it.height } ?: 0
        layout(constraints.maxWidth, rowHeight) {
            placeables.forEachIndexed { i, it -> it.placeRelative(i * (share + gap), (rowHeight - it.height) / 2) }
        }
    }
}
