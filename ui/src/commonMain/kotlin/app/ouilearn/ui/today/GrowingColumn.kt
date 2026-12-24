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

package app.ouilearn.ui.today

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.LocalAnimations

/** In a [GrowingColumn], takes the height the others leave, up to [max], and never less than it needs. */
internal fun Modifier.growsTo(max: Dp): Modifier = then(GrowsTo(max))

private data class GrowsTo(val max: Dp) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = this@GrowsTo
}

/**
 * A column [gap] apart whose one part marked [growsTo] fills it to [height]. The page around it
 * scrolls, so `weight` has no height to share out there, and a part with it would get none.
 *
 * With [room] the parts share what they leave of [height] among their gaps instead ([Gap]), and a page
 * that scrolls well past it has [scrolling] as its share. While some parts still load, [awaited] is about
 * how high they will be with a share, so that the gaps hardly change then.
 */
@Composable
internal fun GrowingColumn(height: Dp, gap: Dp, modifier: Modifier = Modifier, room: RoomToSpare? = null, awaited: (share: Float) -> Dp = { 0.dp }, scrolling: Float = 0f, content: @Composable () -> Unit) {
    val animated = LocalAnimations.current
    val gaps = room ?: LocalRoomToSpare.current
    Layout({ CompositionLocalProvider(LocalRoomToSpare provides gaps, content) }, modifier) { parts, constraints ->
        val space = gap.roundToPx()
        if (room != null) {
            fun high(share: Float) = room.at(share) { parts.sumOf { it.minIntrinsicHeight(constraints.maxWidth) } } +
                awaited(share).roundToPx() + space * (parts.size - 1).coerceAtLeast(0)
            room.take(RoomToSpare.shareFor(height.roundToPx(), high(0f), high(RoomToSpare.HALFWAY), high(1f), scrolling), animated)
        }
        val loose = Constraints(maxWidth = constraints.maxWidth)
        val growing = parts.indexOfFirst { it.parentData is GrowsTo }
        val placed = parts.mapIndexed { i, part -> if (i == growing) null else part.measure(loose) }.toMutableList()
        val gaps = space * (parts.size - 1).coerceAtLeast(0)
        if (growing >= 0) {
            val part = parts[growing]
            val left = height.roundToPx() - gaps - placed.sumOf { it?.height ?: 0 }
            val most = (part.parentData as GrowsTo).max.roundToPx()
            val grown = maxOf(part.minIntrinsicHeight(constraints.maxWidth), minOf(left, most))
            placed[growing] = part.measure(loose.copy(minHeight = grown, maxHeight = grown))
        }
        layout(constraints.maxWidth, gaps + placed.sumOf { it?.height ?: 0 }) {
            var y = 0
            for (part in placed) {
                if (part == null) continue
                part.placeRelative(0, y)
                y += part.height + space
            }
        }
    }
}
