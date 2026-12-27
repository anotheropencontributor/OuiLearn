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

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.Spacing

/** The parts of a [FlowColumns], in the order they are read. */
class FlowParts internal constructor() {
    internal class Part(val keptWithNext: Boolean, val between: Boolean, val content: @Composable () -> Unit)

    internal val parts = mutableListOf<Part>()

    /** A heading is [keptWithNext], so that it doesn't end a column. A line [between] two parts is left out at the top of one. */
    fun part(keptWithNext: Boolean = false, between: Boolean = false, content: @Composable () -> Unit) {
        parts += Part(keptWithNext || between, between, content)
    }
}

/**
 * Parts one under the other, going on at the top of the next column as the text of a newspaper does.
 * There are as many columns of at least [minWidth] as fit, [most] of them at the most, and they end
 * about level. A screen reader goes down each column in turn. With one column it is a plain list.
 */
@Composable
fun FlowColumns(
    minWidth: Dp,
    modifier: Modifier = Modifier,
    most: Int = 2,
    gap: Dp = Spacing.xl,
    spacing: Dp = 0.dp,
    content: FlowParts.() -> Unit,
) {
    val parts = FlowParts().apply(content).parts
    Layout(
        content = {
            // Android's screen reader goes by where things stand unless it is told the order.
            parts.forEachIndexed { i, part ->
                Box(Modifier.semantics { isTraversalGroup = true; traversalIndex = i.toFloat() }) { part.content() }
            }
        },
        modifier = modifier.readWhole(),
    ) { measurables, constraints ->
        val across = gap.roundToPx()
        val down = spacing.roundToPx()
        val columns = ((constraints.maxWidth + across) / (minWidth.roundToPx() + across)).coerceIn(1, most)
        val width = (constraints.maxWidth - across * (columns - 1)) / columns
        val children = measurables.map { it.measure(Constraints(minWidth = 0, maxWidth = width)) }
        val starts = columnStarts(children.map { it.height }, parts.map { it.keptWithNext }, columns, down)
        val heights = starts.mapIndexed { i, from -> stackHeight(children.subList(from, starts.getOrElse(i + 1) { children.size }).map { it.height }, down) }
        layout(constraints.maxWidth, (heights.maxOrNull() ?: 0).coerceAtLeast(constraints.minHeight)) {
            starts.forEachIndexed { i, from ->
                var y = 0
                for (at in from until starts.getOrElse(i + 1) { children.size }) {
                    if (at == from && parts[at].between) continue
                    children[at].placeRelative(i * (width + across), y)
                    // What takes no room, such as a part that is hidden, leaves no gap either.
                    if (children[at].height > 0) y += children[at].height + down
                }
            }
        }
    }
}

private fun stackHeight(heights: List<Int>, spacing: Int): Int = heights.filter { it > 0 }.let { it.sum() + spacing * (it.size - 1).coerceAtLeast(0) }

/**
 * Where each column starts among children of these [heights], so that the tallest column is as short
 * as it can be. A child that is [kept] with the next never ends a column.
 */
internal fun columnStarts(heights: List<Int>, kept: List<Boolean>, columns: Int, spacing: Int): List<Int> {
    if (heights.isEmpty()) return emptyList()
    // Children that stay together, each group by the place of its first one.
    val groups = mutableListOf<IntRange>()
    var from = 0
    for (i in heights.indices) if (!kept[i] || i == heights.lastIndex) {
        groups += from..i
        from = i + 1
    }
    val sizes = groups.map { stackHeight(heights.slice(it), spacing) }
    fun fill(limit: Int): List<Int> {
        val starts = mutableListOf(0)
        var height = 0
        groups.forEachIndexed { i, group ->
            val with = if (height == 0) sizes[i] else if (sizes[i] == 0) height else height + spacing + sizes[i]
            if (height > 0 && with > limit) {
                starts += group.first
                height = sizes[i]
            } else {
                height = with
            }
        }
        return starts
    }
    var low = sizes.max()
    var high = stackHeight(heights, spacing).coerceAtLeast(low)
    while (low < high) {
        val middle = (low + high) / 2
        if (fill(middle).size <= columns) high = middle else low = middle + 1
    }
    return fill(low)
}
