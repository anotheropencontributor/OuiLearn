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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Where a tile, or a row of a list that can be put in order, is on its way to its place. */
internal class TileMotion {
    var target by mutableStateOf(IntOffset.Zero)
    private var way: Animatable<IntOffset, AnimationVector2D>? by mutableStateOf(null)
    private var held: IntOffset? = null

    /** From when the tile is taken up until it is in its place, so that it lies over the others all the way. */
    var aloft by mutableStateOf(false)
        private set

    /** Where the tile stood while nothing moved. The first move can begin in the frame that says tiles move now. */
    private var last: IntOffset? = null

    /** How far from its place the tile is drawn: under the finger at [at], or between its last place and this one. */
    fun shift(at: IntOffset?, animate: Boolean, scope: CoroutineScope, go: suspend Animatable<IntOffset, AnimationVector2D>.(IntOffset) -> Unit): IntOffset {
        if (at != null) {
            held = at
            aloft = true
            return at - target
        }
        held?.let { way = Animatable(it, IntOffset.VectorConverter) }
        val dropped = held != null
        held = null
        val now = way
        if (!animate && !dropped && !aloft && now?.isRunning != true) {
            way = null
            last = target
            return IntOffset.Zero
        }
        val moving = now.takeIf { !dropped } ?: way ?: Animatable(last ?: target, IntOffset.VectorConverter).also { way = it }
        if (dropped || moving.targetValue != target) scope.launch {
            moving.go(target)
            if (held == null && way === moving) aloft = false
        }
        return moving.value - target
    }
}
