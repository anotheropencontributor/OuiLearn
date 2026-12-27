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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Lets a row's touch area and ripple reach [by] past both sides, so its text still lines up with
 * the plain text above and below it. Use the row's own horizontal padding as [by].
 */
fun Modifier.bleed(by: Dp, vertical: Dp = 0.dp): Modifier = layout { measurable, constraints ->
    val extra = by.roundToPx()
    if (!constraints.hasBoundedWidth || extra == 0) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val placeable = measurable.measure(
        constraints.copy(minWidth = constraints.minWidth + 2 * extra, maxWidth = constraints.maxWidth + 2 * extra),
    )
    val over = vertical.roundToPx()
    layout(placeable.width - 2 * extra, placeable.height - 2 * over) { placeable.place(-extra, -over) }
}

/**
 * Lets a button at the end of a row reach [by] past it, so that its icon and not its edge stands at the
 * margin. The text before it gets that much more room.
 */
fun Modifier.pastEnd(by: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout((placeable.width - by.roundToPx()).coerceAtLeast(constraints.minWidth), placeable.height) { placeable.placeRelative(0, 0) }
}
