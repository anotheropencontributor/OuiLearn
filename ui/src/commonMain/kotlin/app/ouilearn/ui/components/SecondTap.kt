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

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.dp

/** How far apart the two taps of a double one come down at most. */
private val SAME_PLACE = 48.dp

/**
 * Whether a page has just put something else under the finger. A page whose parts take each other's
 * place, as a round's do, says so with [NewUnderFinger], and its [PageScaffold] then leaves out a
 * second tap in the same place: it was meant for what stood there before.
 */
internal class SecondTap {
    /** How many parts of the page have just come up. */
    var fresh = 0
}

internal val LocalSecondTap = staticCompositionLocalOf<SecondTap?> { null }

/** Leaves out a tap where the last one was while something on the page is [SecondTap.fresh]. Keys and screen readers don't come this way. */
internal fun Modifier.leavesOutSecondTap(second: SecondTap): Modifier = pointerInput(second) {
    val near = SAME_PLACE.toPx()
    var last: Offset? = null
    awaitEachGesture {
        val down = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.changedToDown() } ?: return@awaitEachGesture
        val before = last
        last = down.position
        if (second.fresh > 0 && before != null && (down.position - before).getDistance() <= near) down.consume()
    }
}

/** What is on the page is another thing with each [key]. For the length of a double tap, the second one leaves it alone. */
@Composable
internal fun NewUnderFinger(vararg key: Any?) {
    val second = LocalSecondTap.current ?: return
    val doubleTap = LocalViewConfiguration.current.doubleTapTimeoutMillis
    LaunchedEffect(second, *key) {
        second.fresh++
        try {
            afterDoubleTap(doubleTap)
        } finally {
            second.fresh--
        }
    }
}

/** Waits for [millis]. Counted in frames, so a test that waits for the page to come to rest waits for this too. */
internal suspend fun afterDoubleTap(millis: Long) {
    val start = withFrameMillis { it }
    var now = start
    while (now - start < millis) now = withFrameMillis { it }
}
