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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.PILL_BREATHING
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_scroll_down
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Content that overflows by less than this (or by less than [MinOverflowFraction] of the viewport,
 * whichever is larger) counts as fitting: no fade or chevron for a sliver of padding.
 */
private val MinOverflow = 40.dp
private const val MinOverflowFraction = 0.06f

/** The same for content with no padding under it: only a rounding error counts as fitting. */
private val BareOverflow = 2.dp

/** Where on the screen the buttons marked with [keepsScrollArrowOff] are, for the cue box around them. */
private class KeptClear {
    val bounds = mutableStateMapOf<Any, Rect>()
}

private val LocalKeptClear = compositionLocalOf<KeptClear?> { null }

/**
 * Marks the button a page is there for, such as a trainer's Start. The scroll arrow floats over the
 * content, and at large text sizes such a button can stop right under it; while the two overlap the
 * arrow hides and the fade alone says the page goes on. Does nothing outside a scroll cue box.
 */
fun Modifier.keepsScrollArrowOff(): Modifier = composed {
    val kept = LocalKeptClear.current ?: return@composed this
    val key = remember { Any() }
    DisposableEffect(kept) { onDispose { kept.bounds.remove(key) } }
    onGloballyPositioned { kept.bounds[key] = it.boundsInRoot() }
}

/**
 * Wraps a vertically scrollable area with clear cues: a short fade at the top once it has scrolled
 * and, whenever meaningful content lies below the fold, an optional thin trailing scrollbar thumb and
 * a soft bottom fade with a tappable downward chevron that disappears once the learner nears the end.
 * The chevron also hides while it would sit on a button marked with [keepsScrollArrowOff].
 * With a mouse there is no chevron, and a scrollbar to drag shows at the moments [ScrollBarShown]
 * names, whatever [showScrollbar] says. On a page that keeps to a column, the page shows that bar at
 * its own far edge ([PageScroll]).
 * [bottomInset] is the floating tabs' reach on a phone: the fade runs under them and the arrow sits
 * above them, and both go down with them while they slide away. Without the arrow the fade is the only
 * sign that the page goes on, so it ends in the page's own colour above the tabs, not behind them. The box then also tells the tabs how
 * much of the page is left ([reportTabScrollRoom]). Without [showArrow] only the fade shows, for a page whose content already visibly runs
 * on under the tabs. With [endsBare] the content has no padding under it, so the fade and the bar show
 * for anything hidden, not only for more than [MinOverflow].
 */
@Composable
fun ScrollCueBox(
    state: ScrollState,
    fadeColor: Color,
    modifier: Modifier = Modifier,
    showScrollbar: Boolean = true,
    showArrow: Boolean = !pointsWithMouse(),
    bottomInset: Dp = 0.dp,
    endsBare: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val animate = LocalAnimations.current
    val thumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    // Under the tabs, with no arrow to say so, a page fits only while all of it ends above them.
    val strict = endsBare || (!showArrow && bottomInset > 0.dp)
    val minOverflowPx = with(LocalDensity.current) { (if (endsBare) BareOverflow else if (strict) PILL_BREATHING else MinOverflow).roundToPx() }
    val fraction = if (strict) 0f else MinOverflowFraction
    val fallbackStepPx = with(LocalDensity.current) { 260.dp.roundToPx() }
    val showMore by remember(state, minOverflowPx, fraction) {
        derivedStateOf {
            val max = state.maxValue
            if (max == Int.MAX_VALUE || max <= 0) return@derivedStateOf false
            val threshold = maxOf(minOverflowPx, (state.viewportSize * fraction).toInt())
            max - state.value >= threshold
        }
    }
    // With a mouse, a scrollbar to drag takes the thin thumb's place, on every page.
    val mouse = pointsWithMouse()
    val boxMod = if (showScrollbar && !mouse) {
        modifier.drawWithContent {
            drawContent()
            val maxScroll = state.maxValue
            val threshold = maxOf(minOverflowPx, (size.height * fraction).toInt())
            if (maxScroll in threshold until Int.MAX_VALUE && size.height > 0f) {
                val trackWidth = 3.dp.toPx()
                val pad = 4.dp.toPx()
                val trackHeight = (size.height - pad * 2).coerceAtLeast(1f)
                val visibleFraction = size.height / (size.height + maxScroll)
                val thumbHeight = (trackHeight * visibleFraction).coerceIn(minOf(24.dp.toPx(), trackHeight), trackHeight)
                val scrollFraction = state.value.toFloat() / maxScroll
                val thumbTop = pad + (trackHeight - thumbHeight) * scrollFraction
                drawRoundRect(
                    color = thumbColor,
                    topLeft = Offset(size.width - trackWidth - 2.dp.toPx(), thumbTop),
                    size = Size(trackWidth, thumbHeight),
                    cornerRadius = CornerRadius(trackWidth / 2f, trackWidth / 2f),
                )
            }
        }
    } else {
        modifier
    }
    val scrolled by remember(state) { derivedStateOf { state.value > 0 } }
    reportTabScrollRoom(bottomInset > 0.dp) { state.maxValue.takeIf { it != Int.MAX_VALUE }?.let { (it - state.value).toFloat() } }
    val kept = remember { KeptClear() }
    val bar = rememberScrollBarShown(state) { state.value }
    val onPage = rememberPageList(state, bar) { Scrollbar(state) }
    val keys = rememberPageKeyArea(state)
    Box(modifier = boxMod.pageList(onPage).pageKeyArea(keys).then(if (mouse) Modifier.watchesScrollBar(bar) else Modifier)) {
        CompositionLocalProvider(LocalKeptClear provides kept) { content() }
        TopScrollFade(scrolled, fadeColor)
        if (mouse && onPage?.showsOwnBar != false) ShownScrollBar(bar) { Scrollbar(state) }
        BottomScrollFade(
            visible = showMore,
            fadeColor = fadeColor,
            bottomInset = bottomInset,
            kept = kept,
            showArrow = showArrow,
            onScrollDown = {
                val step = if (state.viewportSize > 0) (state.viewportSize * 0.72f).toInt() else fallbackStepPx
                scope.launch {
                    val target = (state.value + step).coerceAtMost(state.maxValue)
                    if (animate) state.animateScrollTo(target) else state.scrollTo(target)
                }
            },
        )
    }
}

/**
 * Brings what the Tab key goes to out from under the fades of a list, and not only just into it, where it
 * was the palest thing there. A press gives focus too, and then the list has to stay where it is: moved
 * from under the finger or the mouse, what was pressed never gets its click.
 */
@OptIn(ExperimentalFoundationApi::class)
private class ClearOfFades(private val usual: BringIntoViewSpec, private val above: Float, private val below: Float) : BringIntoViewSpec {
    var pressed = false

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        // What is as tall as the list has no room to give.
        if (pressed || containerSize - size < above + below) return usual.calculateScrollDistance(offset, size, containerSize)
        return usual.calculateScrollDistance(offset - above, size + above + below, containerSize)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun rememberClearOfFades(bottomInset: Dp): ClearOfFades {
    val usual = LocalBringIntoViewSpec.current
    val density = LocalDensity.current
    return remember(usual, density, bottomInset) {
        with(density) { ClearOfFades(usual, FADE_ROOM.toPx(), (FADE_ROOM + bottomInset).toPx()) }
    }
}

private fun Modifier.watchesPresses(clear: ClearOfFades) = pointerInput(clear) {
    awaitPointerEventScope {
        while (true) if (awaitPointerEvent(PointerEventPass.Initial).type == PointerEventType.Press) clear.pressed = true
    }
}.onPreviewKeyEvent {
    clear.pressed = false
    false
}

private val FADE_ROOM = 40.dp

/**
 * Wraps a [LazyColumn] with a soft bottom fade and tappable downward chevron whenever meaningful
 * content remains below the fold (ignoring tiny trailing padding). With a mouse it has a scrollbar
 * to drag instead of the chevron.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LazyScrollCueBox(
    state: LazyListState,
    fadeColor: Color,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
    showArrow: Boolean = !pointsWithMouse(),
    content: @Composable BoxScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val animate = LocalAnimations.current
    val minOverflowPx = with(LocalDensity.current) { MinOverflow.roundToPx() }
    val fallbackStepPx = with(LocalDensity.current) { 260.dp.toPx() }
    val showMore by remember(state, minOverflowPx) {
        derivedStateOf {
            val info = state.layoutInfo
            val total = info.totalItemsCount
            if (total == 0) return@derivedStateOf false
            val last = info.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf false
            if (last.index < total - 1) return@derivedStateOf true
            val contentEnd = last.offset + last.size
            val viewportContentEnd = info.viewportEndOffset - info.afterContentPadding
            val threshold = maxOf(minOverflowPx, (info.viewportSize.height * MinOverflowFraction).toInt())
            contentEnd - viewportContentEnd >= threshold
        }
    }
    val scrolled by remember(state) {
        derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0 }
    }
    reportTabScrollRoom(bottomInset > 0.dp) { state.roomToEnd() }
    val kept = remember { KeptClear() }
    val mouse = pointsWithMouse()
    val bar = rememberScrollBarShown(state) { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
    val onPage = rememberPageList(state, bar) { Scrollbar(state) }
    val keys = rememberPageKeyArea(state)
    val clear = rememberClearOfFades(bottomInset)
    Box(modifier = modifier.pageList(onPage).pageKeyArea(keys).watchesPresses(clear).then(if (mouse) Modifier.watchesScrollBar(bar) else Modifier)) {
        CompositionLocalProvider(LocalKeptClear provides kept, LocalBringIntoViewSpec provides clear) { content() }
        TopScrollFade(scrolled, fadeColor)
        if (mouse && onPage?.showsOwnBar != false) ShownScrollBar(bar) { Scrollbar(state) }
        BottomScrollFade(
            visible = showMore,
            fadeColor = fadeColor,
            bottomInset = bottomInset,
            showArrow = showArrow,
            kept = kept,
            onScrollDown = {
                val vp = state.layoutInfo.viewportSize.height
                val step = if (vp > 0) vp * 0.72f else fallbackStepPx
                scope.launch { if (animate) state.animateScrollBy(step) else state.scrollBy(step) }
            },
        )
    }
}

/** How far a lazy list can still scroll towards its end, in pixels; see [roomLeft]. */
fun LazyListState.roomToEnd(): Float? {
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull()
    return roomLeft(info.totalItemsCount, last?.index, last?.let { it.offset + it.size }, info.afterContentPadding, info.viewportEndOffset)
}

/** How far a lazy grid can still scroll towards its end, in pixels; see [roomLeft]. */
fun LazyGridState.roomToEnd(): Float? {
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull()
    return roomLeft(info.totalItemsCount, last?.index, last?.let { it.offset.y + it.size.height }, info.afterContentPadding, info.viewportEndOffset)
}

/**
 * How far a lazy list or grid can still scroll towards its end: unknown (null) while it has no
 * items, a long way while its last item is out of sight, otherwise to the end of its padding.
 */
private fun roomLeft(total: Int, lastIndex: Int?, lastEnd: Int?, afterPadding: Int, viewportEnd: Int): Float? = when {
    total == 0 || lastIndex == null || lastEnd == null -> null
    lastIndex < total - 1 -> Float.POSITIVE_INFINITY
    else -> (lastEnd + afterPadding - viewportEnd).coerceAtLeast(0).toFloat()
}

/** [LazyScrollCueBox] for a [LazyVerticalGrid]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LazyGridScrollCueBox(
    state: LazyGridState,
    fadeColor: Color,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val animate = LocalAnimations.current
    val minOverflowPx = with(LocalDensity.current) { MinOverflow.roundToPx() }
    val fallbackStepPx = with(LocalDensity.current) { 260.dp.toPx() }
    val showMore by remember(state, minOverflowPx) {
        derivedStateOf {
            val info = state.layoutInfo
            val total = info.totalItemsCount
            if (total == 0) return@derivedStateOf false
            val last = info.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf false
            if (last.index < total - 1) return@derivedStateOf true
            val contentEnd = last.offset.y + last.size.height
            val viewportContentEnd = info.viewportEndOffset - info.afterContentPadding
            val threshold = maxOf(minOverflowPx, (info.viewportSize.height * MinOverflowFraction).toInt())
            contentEnd - viewportContentEnd >= threshold
        }
    }
    val scrolled by remember(state) {
        derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0 }
    }
    reportTabScrollRoom(bottomInset > 0.dp) { state.roomToEnd() }
    val kept = remember { KeptClear() }
    val mouse = pointsWithMouse()
    val bar = rememberScrollBarShown(state) { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
    val onPage = rememberPageList(state, bar) { Scrollbar(state) }
    val keys = rememberPageKeyArea(state)
    val clear = rememberClearOfFades(bottomInset)
    Box(modifier = modifier.pageList(onPage).pageKeyArea(keys).watchesPresses(clear).then(if (mouse) Modifier.watchesScrollBar(bar) else Modifier)) {
        CompositionLocalProvider(LocalKeptClear provides kept, LocalBringIntoViewSpec provides clear) { content() }
        TopScrollFade(scrolled, fadeColor)
        if (mouse && onPage?.showsOwnBar != false) ShownScrollBar(bar) { Scrollbar(state) }
        BottomScrollFade(
            visible = showMore,
            fadeColor = fadeColor,
            bottomInset = bottomInset,
            kept = kept,
            onScrollDown = {
                val vp = state.layoutInfo.viewportSize.height
                val step = if (vp > 0) vp * 0.72f else fallbackStepPx
                scope.launch { if (animate) state.animateScrollBy(step) else state.scrollBy(step) }
            },
        )
    }
}

/**
 * Once the content has scrolled, it fades out just under the top edge, so it doesn't run straight
 * into the bar or title held above it.
 */
@Composable
private fun BoxScope.TopScrollFade(visible: Boolean, fadeColor: Color) {
    val animate = LocalAnimations.current
    val ms = animMs(200)
    AnimatedVisibility(
        visible = visible,
        enter = if (animate) fadeIn(tween(ms)) else EnterTransition.None,
        exit = if (animate) fadeOut(tween(ms)) else ExitTransition.None,
        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
    ) {
        Box(Modifier.fillMaxWidth().height(16.dp).background(Brush.verticalGradient(listOf(fadeColor, Color.Transparent))))
    }
}

@Composable
private fun BoxScope.BottomScrollFade(
    visible: Boolean,
    fadeColor: Color,
    bottomInset: Dp,
    kept: KeptClear,
    onScrollDown: () -> Unit,
    showArrow: Boolean = !pointsWithMouse(),
) {
    val animate = LocalAnimations.current
    val ms = animMs(200)
    // Where the arrow sits. It stays hidden until that is known, so it never shows for one frame
    // on top of a button it should keep off.
    var slot by remember { mutableStateOf<Rect?>(null) }
    val arrowClear by remember(kept) {
        derivedStateOf {
            val at = slot
            at != null && kept.bounds.values.none { !it.isEmpty && it.overlaps(at) }
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = if (animate) fadeIn(tween(ms)) else EnterTransition.None,
        exit = if (animate) fadeOut(tween(ms)) else ExitTransition.None,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            // Above the floating tabs, the fade and the arrow go down with them as they slide away.
            .then(if (bottomInset > 0.dp) Modifier.followsTabs() else Modifier),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(52.dp + bottomInset)
                .drawBehind {
                    val end = if (showArrow || bottomInset == 0.dp) size.height else size.height - bottomInset.toPx() + PILL_BREATHING.toPx()
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, fadeColor), endY = end))
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            // A computer scrolls with the wheel, the bar, and the keys.
            if (showArrow) Box(
                Modifier.padding(bottom = bottomInset).size(48.dp).onGloballyPositioned { slot = it.boundsInRoot() },
            ) {
                AnimatedVisibility(
                    visible = arrowClear,
                    enter = if (animate) fadeIn(tween(ms)) else EnterTransition.None,
                    exit = if (animate) fadeOut(tween(ms)) else ExitTransition.None,
                ) {
                    IconButton(onClick = onScrollDown, modifier = Modifier.size(48.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.95f),
                            shadowElevation = 2.dp,
                        ) {
                            Icon(
                                Icons.Outlined.KeyboardArrowDown,
                                contentDescription = stringResource(Res.string.action_scroll_down),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(6.dp).size(24.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
