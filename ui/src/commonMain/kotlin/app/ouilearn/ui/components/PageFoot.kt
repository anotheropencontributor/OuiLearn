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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.IntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.roundToInt

/**
 * How much of a page its buttons take at the foot, so that a message comes in above them instead of over them.
 * On a wide page a form and what stands beside it each have some, and while one page gives way to another both
 * are there. So each keeps its own height: with one for all of them, they would write over each other's, and the
 * page would be drawn again and again without end.
 */
@Stable
class PageFoot {
    internal var page: LayoutCoordinates? = null

    internal val heights = mutableStateListOf<IntState>()

    /** From the upper edge of the highest buttons to the end of the page, in pixels. */
    val height by derivedStateOf { heights.maxOfOrNull { it.intValue } ?: 0 }
}

val LocalPageFoot = staticCompositionLocalOf<PageFoot?> { null }

/** For the page itself. */
fun Modifier.hasFoot(foot: PageFoot): Modifier = onGloballyPositioned { foot.page = it }

/** For the buttons that stay at the foot of the page, or for what stands first there with them. */
@Composable
fun Modifier.pageFoot(): Modifier {
    val foot = LocalPageFoot.current ?: return this
    val height = remember { mutableIntStateOf(0) }
    DisposableEffect(foot) {
        foot.heights += height
        onDispose { foot.heights -= height }
    }
    return onGloballyPositioned { buttons ->
        val page = foot.page?.takeIf { it.isAttached } ?: return@onGloballyPositioned
        height.intValue = (page.size.height - page.localPositionOf(buttons).y).roundToInt().coerceAtLeast(0)
    }
}
