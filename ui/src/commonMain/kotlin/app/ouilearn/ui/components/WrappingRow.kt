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

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp

/**
 * [content] on as many lines as it needs, for a card that is as high as the one beside it. Asked for its height
 * before it is drawn, a FlowRow takes each item for as narrow as its longest word, and can say one line too few.
 */
@Composable
internal fun WrappingRow(modifier: Modifier = Modifier, gap: Dp = 8.dp, between: Dp = 4.dp, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, room ->
        val space = gap.roundToPx()
        val lines = mutableListOf(mutableListOf<Placeable>())
        var used = 0
        measurables.forEach {
            val width = minOf(it.maxIntrinsicWidth(Constraints.Infinity), room.maxWidth)
            if (used > 0 && used + width > room.maxWidth) {
                lines += mutableListOf<Placeable>()
                used = 0
            }
            lines.last() += it.measure(Constraints(maxWidth = width))
            used += width + space
        }
        val heights = lines.map { line -> line.maxOfOrNull { it.height } ?: 0 }
        val under = between.roundToPx()
        val widest = lines.maxOf { line -> line.sumOf { it.width + space } } - space
        layout(room.constrainWidth(widest), heights.sum() + under * (lines.size - 1)) {
            var y = 0
            lines.forEachIndexed { i, line ->
                var x = 0
                line.forEach {
                    it.placeRelative(x, y + (heights[i] - it.height) / 2)
                    x += it.width + space
                }
                y += heights[i] + under
            }
        }
    }
}
