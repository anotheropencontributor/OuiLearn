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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.LocalAnimations

/** In a [GrowingColumn], takes the height the others leave, up to [max], and never less than it needs. */
internal fun Modifier.growsTo(max: Dp): Modifier = then(PartModifier(Part(max = max)))

/** In a [GrowingColumn], has no gap above it: it starts with a line as high as the button in it, which has that room over its words. */
internal fun Modifier.startsWithHeading(): Modifier = then(PartModifier(Part(headed = true)))

private data class Part(val max: Dp? = null, val headed: Boolean = false)

private data class PartModifier(val part: Part) : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any =
        (parentData as? Part)?.let { Part(part.max ?: it.max, part.headed || it.headed) } ?: part
}

/**
 * A last part that a [GrowingColumn] only has while there is room for it. It comes when the page has its
 * usual gaps beside it, which is decided once, so that it doesn't come and go under the learner's eyes.
 * After that it only leaves a page that would scroll with it.
 */
internal class LastPart {
    /** Null until it is decided. */
    var shown by mutableStateOf<Boolean?>(null)
        private set

    /** To call when the learner comes back to the page. One that is there stays. */
    fun decideAgain() {
        if (shown == false) shown = null
    }

    /** Whether it stays, or comes, when [fits] says for a share of the room if the page holds it. */
    fun decide(fits: (share: Float) -> Boolean): Boolean {
        val stays = Snapshot.withoutReadObservation { shown } == true
        return fits(if (stays) 0f else RoomToSpare.HALFWAY).also { shown = it }
    }
}

/**
 * A column [gap] apart whose one part marked [growsTo] fills it to [height]. The page around it
 * scrolls, so `weight` has no height to share out there, and a part with it would get none.
 *
 * With [room] the parts share what they leave of [height] among their gaps instead ([Gap]), and a page
 * that scrolls well past it has [scrolling] as its share. While some parts still load, [awaited] is about
 * how high they will be with a share, so that the gaps hardly change then.
 *
 * [last] stands [lastGap] under the others if there is room for it. Until it is there, [lastAwaited] is about how
 * high it will be.
 */
@Composable
internal fun GrowingColumn(height: Dp, gap: Dp, modifier: Modifier = Modifier, room: RoomToSpare? = null, awaited: (share: Float) -> Dp = { 0.dp }, scrolling: Float = 0f, last: LastPart? = null, lastGap: Dp = 0.dp, lastAwaited: (share: Float) -> Dp = { 0.dp }, lastContent: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    val animated = LocalAnimations.current
    val gaps = room ?: LocalRoomToSpare.current
    val ending: @Composable () -> Unit = { if (last != null && lastContent != null && last.shown != false) CompositionLocalProvider(LocalRoomToSpare provides gaps, lastContent) }
    Layout(listOf({ CompositionLocalProvider(LocalRoomToSpare provides gaps, content) }, ending), modifier) { (parts, ends), constraints ->
        fun above(i: Int) = if (i == 0 || (parts[i].parentData as? Part)?.headed == true) 0 else gap.roundToPx()
        val between = parts.indices.sumOf(::above)
        var end = ends.firstOrNull()
        if (room != null) {
            fun high(share: Float) = room.at(share) { parts.sumOf { it.minIntrinsicHeight(constraints.maxWidth) } } +
                awaited(share).roundToPx() + between
            val loading = awaited(RoomToSpare.HALFWAY) > 0.dp
            fun ending(share: Float) = lastGap.roundToPx() + (end?.takeIf { !loading }?.let { room.at(share) { it.minIntrinsicHeight(constraints.maxWidth) } } ?: lastAwaited(share).roundToPx())
            fun fits(share: Float) = high(share) + ending(share) <= height.roundToPx()
            // While the page loads, the gaps leave room for it already.
            val ends = if (loading) last != null && fits(RoomToSpare.HALFWAY) else end != null && last?.decide(::fits) == true
            fun whole(share: Float) = high(share) + if (ends) ending(share) else 0
            if (loading || !ends) end = null
            room.take(RoomToSpare.shareFor(height.roundToPx(), whole(0f), whole(RoomToSpare.HALFWAY), whole(1f), scrolling), animated)
        }
        val loose = Constraints(maxWidth = constraints.maxWidth)
        val growing = parts.indexOfFirst { (it.parentData as? Part)?.max != null }
        val placed = parts.mapIndexed { i, part -> if (i == growing) null else part.measure(loose) }.toMutableList()
        if (growing >= 0) {
            val part = parts[growing]
            val left = height.roundToPx() - between - placed.sumOf { it?.height ?: 0 }
            val most = requireNotNull((part.parentData as Part).max).roundToPx()
            val grown = maxOf(part.minIntrinsicHeight(constraints.maxWidth), minOf(left, most))
            placed[growing] = part.measure(loose.copy(minHeight = grown, maxHeight = grown))
        }
        // Measured in any case: a part that was only asked for its height has the page laid out again without end.
        val under = ends.firstOrNull()?.measure(loose)?.takeIf { end != null }
        layout(constraints.maxWidth, between + placed.sumOf { it?.height ?: 0 } + (under?.let { it.height + lastGap.roundToPx() } ?: 0)) {
            var y = 0
            placed.forEachIndexed { i, part ->
                y += above(i)
                part?.placeRelative(0, y)
                y += part?.height ?: 0
            }
            // A tile that is dragged down passes over it.
            under?.placeRelative(0, y + lastGap.roundToPx(), zIndex = -1f)
        }
    }
}
