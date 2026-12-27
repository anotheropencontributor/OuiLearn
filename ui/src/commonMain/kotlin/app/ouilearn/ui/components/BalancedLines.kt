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

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/**
 * Gives a centred text only the width its lines need to be about as long as each other, in as many
 * lines as before. Filled to the page's width, a question often left one short word alone on its last line.
 * Text that [keepsItsLines] is left as it is.
 */
fun Modifier.balancedLines(text: String): Modifier = if (keepsItsLines(text)) this else layout { drawn, constraints ->
    val room = constraints.maxWidth
    val width = if (constraints.hasBoundedWidth && drawn.maxIntrinsicWidth(Constraints.Infinity) > room) {
        val height = drawn.minIntrinsicHeight(room)
        narrowest(room, longestWord = drawn.minIntrinsicWidth(Constraints.Infinity)) { drawn.minIntrinsicHeight(it) <= height }
    } else {
        room
    }
    val placeable = drawn.measure(constraints.copy(minWidth = minOf(constraints.minWidth, width), maxWidth = width))
    val across = maxOf(placeable.width, constraints.minWidth)
    layout(across, placeable.height) { placeable.place((across - placeable.width) / 2, 0) }
}

/**
 * Meanings end their lines best at a semicolon, and narrower lines would sooner part « dit-on » or
 * "washing-up" at the hyphen.
 */
internal fun keepsItsLines(text: String) = ';' in text || '-' in text

/** The narrowest width up to [room] on which a text still [fits] in its lines. A word is never broken for it. */
internal fun Density.narrowest(room: Int, longestWord: Int, fits: (Int) -> Boolean): Int {
    var width = room
    var short = minOf(longestWord, room) - 1
    while (width - short > CLOSE_ENOUGH.roundToPx().coerceAtLeast(1)) {
        val middle = (short + width) / 2
        if (fits(middle)) width = middle else short = middle
    }
    return width
}

private val CLOSE_ENOUGH = 4.dp
