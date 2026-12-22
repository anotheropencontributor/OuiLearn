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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalHighContrast
import app.ouilearn.ui.theme.animMs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** How long the bar stays after a page opens or stops scrolling. */
private const val BAR_LINGERS_MS = 1_200L

/** How near the edge the mouse has to be for the bar to show. */
private val BAR_NEAR = 48.dp

/**
 * When a computer shows the scroll bar of one list: for a moment as the page opens, while the list
 * scrolls, and while the mouse is near the bar or drags it. Each list on a page has its own.
 */
internal class ScrollBarShown {
    /** The list opened or moved a moment ago. */
    var recent by mutableStateOf(true)
    var near by mutableStateOf(false)
    var held by mutableStateOf(false)
}

/** [position] is where the list stands, in anything that changes as it scrolls. */
@Composable
internal fun rememberScrollBarShown(list: Any, position: () -> Any): ScrollBarShown {
    val shown = remember(list) { ScrollBarShown() }
    if (pointsWithMouse()) {
        LaunchedEffect(shown) {
            snapshotFlow(position).collectLatest {
                shown.recent = true
                delay(BAR_LINGERS_MS)
                shown.recent = false
            }
        }
    }
    return shown
}

/** Watches for the mouse near this area's end, where the bar is, and leaves every click to what is under it. */
internal fun Modifier.watchesScrollBar(shown: ScrollBarShown): Modifier = pointerInput(shown) {
    val reach = BAR_NEAR.toPx()
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val at = event.changes.firstOrNull()?.position ?: continue
            shown.near = event.type != PointerEventType.Exit && at.x in size.width - reach..size.width.toFloat() && at.y in 0f..size.height.toFloat()
            when (event.type) {
                PointerEventType.Press -> shown.held = shown.near
                PointerEventType.Release -> shown.held = false
            }
        }
    }
}

/** The list's [bar], as [shown] has it, or always with **Higher contrast** on. */
@Composable
internal fun BoxScope.ShownScrollBar(shown: ScrollBarShown, bar: @Composable BoxScope.() -> Unit) {
    val on = LocalHighContrast.current || shown.recent || shown.near || shown.held
    val alpha by animateFloatAsState(
        if (on) 1f else 0f,
        if (LocalAnimations.current) tween(animMs(if (on) 100 else 300)) else snap(),
        label = "scroll bar",
    )
    Box(Modifier.matchParentSize().graphicsLayer { this.alpha = alpha }, content = bar)
}
