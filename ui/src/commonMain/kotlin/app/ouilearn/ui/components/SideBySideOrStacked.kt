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
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Buttons side by side at equal widths when every label fits on one line at that width, and one
 * above the other at full width when one doesn't. A plain Row with weights would break a long label
 * mid-word at large text sizes or in French.
 */
@Composable
fun SideBySideOrStacked(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val width = constraints.maxWidth
        val count = measurables.size.coerceAtLeast(1)
        val share = (width - gap * (count - 1)) / count
        val fits = measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= share }
        if (fits) {
            val height = measurables.maxOfOrNull { it.minIntrinsicHeight(share) } ?: 0
            val placeables = measurables.map {
                it.measure(Constraints(minWidth = share, maxWidth = share, minHeight = height, maxHeight = maxOf(height, constraints.maxHeight)))
            }
            val rowHeight = placeables.maxOfOrNull { it.height } ?: 0
            layout(width, rowHeight) {
                var x = 0
                placeables.forEach { it.placeRelative(x, (rowHeight - it.height) / 2); x += share + gap }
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
