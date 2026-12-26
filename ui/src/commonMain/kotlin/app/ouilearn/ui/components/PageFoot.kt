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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.roundToInt

/** How much of a page its buttons take at the foot, so that a message comes in above them instead of over them. */
@Stable
class PageFoot {
    internal var page: LayoutCoordinates? = null

    /** From the upper edge of the buttons to the end of the page, in pixels. */
    var height by mutableIntStateOf(0)
        internal set
}

val LocalPageFoot = staticCompositionLocalOf<PageFoot?> { null }

/** For the page itself. */
fun Modifier.hasFoot(foot: PageFoot): Modifier = onGloballyPositioned { foot.page = it }

/** For the buttons that stay at the foot of the page, or for what stands first there with them. */
@Composable
fun Modifier.pageFoot(): Modifier {
    val foot = LocalPageFoot.current ?: return this
    DisposableEffect(foot) { onDispose { foot.height = 0 } }
    return onGloballyPositioned { buttons ->
        val page = foot.page?.takeIf { it.isAttached } ?: return@onGloballyPositioned
        foot.height = (page.size.height - page.localPositionOf(buttons).y).roundToInt().coerceAtLeast(0)
    }
}
