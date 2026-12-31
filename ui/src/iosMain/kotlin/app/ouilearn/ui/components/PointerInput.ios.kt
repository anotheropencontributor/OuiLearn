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
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.LocalAnimations
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.uikit.LocalUIViewController
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import kotlinx.cinterop.ExperimentalForeignApi
import org.jetbrains.compose.resources.stringResource
import platform.CoreGraphics.CGRectMake
import platform.UIKit.UIAlertAction
import platform.UIKit.UIAlertActionStyleCancel
import platform.UIKit.UIAlertActionStyleDefault
import platform.UIKit.UIAlertController
import platform.UIKit.UIAlertControllerStyleActionSheet
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController

/**
 * On iOS a long press, or a click with a trackpad's second button, opens the same actions in a
 * menu: an action sheet on iPhone, a popover pointing at the row on iPad. The press that opened it
 * doesn't also tap the row.
 */
@Composable
actual fun RightClickMenu(actions: () -> List<MenuAction>, ofPage: Boolean, byHolding: Boolean, content: @Composable () -> Unit) {
    val controller = LocalUIViewController.current
    val latest by rememberUpdatedState(actions)
    val cancel = stringResource(Res.string.action_cancel)
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(controller, byHolding) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val secondary = currentEvent.buttons.isSecondaryPressed
                    if (!secondary) {
                        if (!byHolding) return@awaitEachGesture
                        // A press that ends, or turns into a scroll, before the time is up is not a long press.
                        val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            waitForUpOrCancellation(PointerEventPass.Initial)
                            true
                        }
                        if (ended == true) return@awaitEachGesture
                    }
                    val list = latest()
                    if (list.isEmpty()) return@awaitEachGesture
                    val at = (origin + down.position) / density
                    showMenu(controller, list, cancel, at.x.toDouble(), at.y.toDouble())
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) { content() }
}

@OptIn(ExperimentalForeignApi::class)
private fun showMenu(controller: UIViewController, actions: List<MenuAction>, cancel: String, x: Double, y: Double) {
    val sheet = UIAlertController.alertControllerWithTitle(null, null, UIAlertControllerStyleActionSheet)
    actions.forEach { action -> sheet.addAction(UIAlertAction.actionWithTitle(action.label, UIAlertActionStyleDefault) { action.onClick() }) }
    sheet.addAction(UIAlertAction.actionWithTitle(cancel, UIAlertActionStyleCancel, null))
    sheet.popoverPresentationController?.apply {
        sourceView = controller.view
        sourceRect = CGRectMake(x, y, 1.0, 1.0)
    }
    var front = controller
    while (true) front = front.presentedViewController ?: break
    front.presentViewController(sheet, animated = true, completion = null)
}

actual fun KeyEvent.isMenuPress(): Boolean =
    type == KeyEventType.KeyDown && key == Key.F10 && isShiftPressed

actual fun KeyEvent.isFromKeyboard(): Boolean = true

@Composable
actual fun SelectableText(parts: Boolean, copy: String?, content: @Composable () -> Unit) = content()

/** Where the visible part of a scrolling area sits, as fractions of the whole: start and length. */
private class Thumb(val start: Float, val length: Float)

/**
 * iOS's scroll indicator: a thin bar at the end edge that shows while the area moves and fades soon
 * after. It is for seeing where you are, not for dragging, as on iOS.
 */
@Composable
private fun BoxScope.Indicator(scrolling: Boolean, thumb: () -> Thumb?) {
    val animate = LocalAnimations.current
    val shown by animateFloatAsState(
        if (scrolling) 1f else 0f,
        if (animate) tween(durationMillis = if (scrolling) 120 else 600, delayMillis = if (scrolling) 0 else 500) else tween(0),
        label = "scroll indicator",
    )
    val current = thumb() ?: return
    if (current.length >= 1f) return
    BoxWithConstraints(Modifier.matchParentSize().padding(vertical = 3.dp, horizontal = 2.dp), contentAlignment = Alignment.TopEnd) {
        val length = maxHeight * current.length.coerceAtLeast(0.06f)
        Box(
            Modifier
                .offset(y = (maxHeight - length) * (current.start / (1f - current.length).coerceAtLeast(0.0001f)).coerceIn(0f, 1f))
                .size(width = 3.dp, height = length)
                .alpha(shown * 0.45f)
                .background(MaterialTheme.colorScheme.onSurface, RoundedCornerShape(50)),
        )
    }
}

@Composable
internal actual fun BoxScope.Scrollbar(state: ScrollState) {
    val thumb by remember(state) {
        derivedStateOf {
            val total = state.maxValue + state.viewportSize
            if (state.maxValue <= 0 || total <= 0) null else Thumb(state.value.toFloat() / total, state.viewportSize.toFloat() / total)
        }
    }
    Indicator(state.isScrollInProgress) { thumb }
}

@Composable
internal actual fun BoxScope.Scrollbar(state: LazyListState) {
    val thumb by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty() || info.totalItemsCount == 0) return@derivedStateOf null
            // Items differ in height, so the position is measured in items, with the first one's share.
            val first = visible.first()
            val passed = state.firstVisibleItemIndex + state.firstVisibleItemScrollOffset.toFloat() / first.size.coerceAtLeast(1)
            Thumb(passed / info.totalItemsCount, visible.size.toFloat() / info.totalItemsCount)
        }
    }
    Indicator(state.isScrollInProgress) { thumb }
}

@Composable
actual fun BoxScope.Scrollbar(state: LazyGridState) {
    val thumb by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty() || info.totalItemsCount == 0) return@derivedStateOf null
            Thumb(state.firstVisibleItemIndex.toFloat() / info.totalItemsCount, visible.size.toFloat() / info.totalItemsCount)
        }
    }
    Indicator(state.isScrollInProgress) { thumb }
}
