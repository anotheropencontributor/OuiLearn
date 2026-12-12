/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.ouilearn.R
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs
import kotlinx.coroutines.launch

/**
 * Wraps a vertically scrollable area with clear cues whenever meaningful content lies below the
 * fold: an optional thin trailing scrollbar thumb and a soft bottom fade with a tappable downward
 * chevron that disappears once the learner nears the end.
 */
@Composable
fun ScrollCueBox(
    state: ScrollState,
    fadeColor: Color,
    modifier: Modifier = Modifier,
    showScrollbar: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val animate = LocalAnimations.current
    val thumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val minOverflowPx = with(LocalDensity.current) { 24.dp.roundToPx() }
    val fallbackStepPx = with(LocalDensity.current) { 260.dp.roundToPx() }
    val showMore by remember(state, minOverflowPx) {
        derivedStateOf {
            val max = state.maxValue
            if (max == Int.MAX_VALUE || max <= 0) return@derivedStateOf false
            val threshold = maxOf(minOverflowPx, (state.viewportSize * 0.04f).toInt())
            max - state.value >= threshold
        }
    }
    val boxMod = if (showScrollbar) {
        modifier.drawWithContent {
            drawContent()
            val maxScroll = state.maxValue
            val threshold = maxOf(minOverflowPx, (size.height * 0.04f).toInt())
            if (maxScroll in threshold until Int.MAX_VALUE && size.height > 0f) {
                val trackWidth = 3.dp.toPx()
                val pad = 4.dp.toPx()
                val trackHeight = (size.height - pad * 2).coerceAtLeast(1f)
                val visibleFraction = size.height / (size.height + maxScroll)
                val thumbHeight = (trackHeight * visibleFraction).coerceIn(24.dp.toPx(), trackHeight)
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
    Box(modifier = boxMod) {
        content()
        BottomScrollFade(
            visible = showMore,
            fadeColor = fadeColor,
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
 * Wraps a [LazyColumn] with a soft bottom fade and tappable downward chevron whenever meaningful
 * content remains below the fold (ignoring tiny trailing padding), without drawing a scrollbar.
 */
@Composable
fun LazyScrollCueBox(
    state: LazyListState,
    fadeColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val animate = LocalAnimations.current
    val minOverflowPx = with(LocalDensity.current) { 24.dp.roundToPx() }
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
            val threshold = maxOf(minOverflowPx, (info.viewportSize.height * 0.04f).toInt())
            contentEnd - viewportContentEnd >= threshold
        }
    }
    Box(modifier = modifier) {
        content()
        BottomScrollFade(
            visible = showMore,
            fadeColor = fadeColor,
            onScrollDown = {
                val vp = state.layoutInfo.viewportSize.height
                val step = if (vp > 0) vp * 0.72f else fallbackStepPx
                scope.launch { if (animate) state.animateScrollBy(step) else state.scrollBy(step) }
            },
        )
    }
}

@Composable
private fun BoxScope.BottomScrollFade(
    visible: Boolean,
    fadeColor: Color,
    onScrollDown: () -> Unit,
) {
    val animate = LocalAnimations.current
    val ms = animMs(200)
    AnimatedVisibility(
        visible = visible,
        enter = if (animate) fadeIn(tween(ms)) else EnterTransition.None,
        exit = if (animate) fadeOut(tween(ms)) else ExitTransition.None,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth(),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, fadeColor))),
            contentAlignment = Alignment.BottomCenter,
        ) {
            IconButton(
                onClick = onScrollDown,
                modifier = Modifier.size(48.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.95f),
                    shadowElevation = 2.dp,
                ) {
                    Icon(
                        Icons.Outlined.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.action_scroll_down),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(6.dp).size(24.dp),
                    )
                }
            }
        }
    }
}
