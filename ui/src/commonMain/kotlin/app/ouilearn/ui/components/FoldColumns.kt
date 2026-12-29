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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How two columns share a row: evenly, or as the page asks, with a gap between them. On a device held
 * half open like a book the fold is in the middle of that gap instead, since the bars at one side of
 * the page would otherwise bring the start of a column onto it. The row takes [modifier].
 */
@Stable
internal class FoldColumns(private val line: FoldLine?, private val usualGap: Dp, private val usualFirst: Float, private val usualSecond: Float, private val density: Density) {
    private val half: Dp = maxOf(usualGap / 2, line?.fold?.margin ?: usualGap / 2)
    private val halfPixels = with(density) { half.toPx() }
    private val leastPixels = with(density) { LEAST_COLUMN.toPx() }

    /** False on a flat screen, and in a row that has too little room for a column on one side of the fold. */
    val meetAtFold: Boolean get() = line != null && minOf(line.pixels, line.length - line.pixels) - halfPixels >= leastPixels

    val modifier: Modifier = line?.modifier ?: Modifier
    val gap: Dp get() = if (meetAtFold) half * 2 else usualGap

    /** The weights of the two, in pixels where they meet at the fold. */
    val first: Float get() = if (line != null && meetAtFold) line.pixels - halfPixels else usualFirst
    val second: Float get() = if (line != null && meetAtFold) line.length - line.pixels - halfPixels else usualSecond
}

/** With less, the names in a column break after every letter or two. Even columns that lie across the fold read better. */
private val LEAST_COLUMN = 216.dp

@Composable
internal fun rememberFoldColumns(gap: Dp, first: Float = 1f, second: Float = 1f): FoldColumns {
    val line = rememberListFold()
    val density = LocalDensity.current
    return remember(line, gap, first, second, density) { FoldColumns(line, gap, first, second, density) }
}
