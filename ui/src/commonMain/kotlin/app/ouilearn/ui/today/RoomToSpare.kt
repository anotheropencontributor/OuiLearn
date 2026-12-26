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

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.lerp
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.screenSpring
import kotlinx.coroutines.flow.collectLatest

/**
 * How roomy the gaps of a page are. At a [share] of 0 each is as small as it may be, at [HALFWAY] as
 * usual, and at 1 as large as it may be. A [GrowingColumn] sets one that is [measured] from the height
 * its page leaves. Any other stays halfway.
 */
internal class RoomToSpare(share: Float = HALFWAY) {
    val measured = share.isNaN()
    var share by mutableFloatStateOf(share)
        private set
    private var wanted by mutableFloatStateOf(share)

    /** The share for which the intrinsic heights of a page's parts are asked, or none for the one in use. */
    private var asked = Float.NaN
    internal val answered get() = if (asked.isNaN()) share else asked

    /** What [height] gives if the parts it asks for their intrinsic heights had [share]. */
    fun at(share: Float, height: () -> Int): Int {
        asked = share
        return try { height() } finally { asked = Float.NaN }
    }

    /** Takes [next] at once the first time and without [animated], and otherwise moves there. */
    fun take(next: Float, animated: Boolean) {
        val first = Snapshot.withoutReadObservation { wanted.isNaN() }
        wanted = next
        if (first || !animated) share = next
    }

    suspend fun follow(spring: FiniteAnimationSpec<Float>) = snapshotFlow { wanted }.collectLatest { next ->
        if (!next.isNaN() && next != share) animate(share, next, animationSpec = spring) { value, _ -> share = value }
    }

    companion object {
        const val HALFWAY = 0.5f

        /** From [least] over [usual] to [most] as [share] grows. */
        fun between(least: Dp, usual: Dp, most: Dp, share: Float): Dp =
            if (share <= HALFWAY) lerp(least, usual, share / HALFWAY) else lerp(usual, most, (share - HALFWAY) / (1 - HALFWAY))

        /**
         * The share that brings a page to [height], going by how high it is with the [least], the [usual],
         * and the [most] room. A page too high even with the least has the smallest gaps while they help,
         * and [scrolling] once it is too high by more than twice what they save.
         */
        fun shareFor(height: Int, least: Int, usual: Int, most: Int, scrolling: Float): Float = when {
            height < least - 2 * (usual - least) -> scrolling
            height <= least -> 0f
            height < usual -> HALFWAY * (height - least) / (usual - least)
            height < most -> HALFWAY + (1 - HALFWAY) * (height - usual) / (most - usual)
            else -> 1f
        }
    }
}

internal val LocalRoomToSpare = compositionLocalOf { RoomToSpare() }

/** A [RoomToSpare] that nothing has set yet, for a page that measures what it has left. */
@Composable
internal fun rememberRoomToSpare(): RoomToSpare {
    val room = remember { RoomToSpare(Float.NaN) }
    val speed = LocalAnimationSpeed.current
    if (LocalAnimations.current) LaunchedEffect(room, speed) { room.follow(screenSpring(speed)) }
    return room
}

/** A gap between [least] and [most], as large as the page has room for. Those with more in [usual] than in [least] grow first. */
@Composable
internal fun Gap(least: Dp, usual: Dp, most: Dp) = Spacer(Modifier.roomyHeight(least, usual, most))

/** At least as high as [least], [usual], or [most], depending on the room the page has. What needs more grows by as much. */
@Composable
internal fun Modifier.roomyHeight(least: Dp, usual: Dp, most: Dp): Modifier = this then RoomyHeight(LocalRoomToSpare.current, least, usual, most)

/** What folds away needs no room any more, so the others' is worked out once, when it goes, instead of again as it shrinks. */
internal fun Modifier.roomFor(stays: Boolean): Modifier = this then RoomFor(stays)

private data class RoomFor(val stays: Boolean) : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int = if (stays) measurable.minIntrinsicHeight(width) else 0

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int = minIntrinsicHeight(measurable, width)
}

private data class RoomyHeight(val room: RoomToSpare, val least: Dp, val usual: Dp, val most: Dp) : LayoutModifier {
    private fun Density.height(own: Int, share: Float): Int =
        maxOf(own, least.roundToPx()) + (RoomToSpare.between(least, usual, most, share) - least).toPx().toInt()

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val height = height(measurable.minIntrinsicHeight(constraints.maxWidth), room.share)
        val placeable = measurable.measure(constraints.copy(minHeight = maxOf(constraints.minHeight, height).coerceAtMost(constraints.maxHeight)))
        return layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int =
        height(measurable.minIntrinsicHeight(width), room.answered)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int = minIntrinsicHeight(measurable, width)
}
