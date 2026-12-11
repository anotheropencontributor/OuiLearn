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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/**
 * Wraps a vertically scrollable area with two clear cues whenever meaningful content lies below
 * the fold: a thin trailing scrollbar thumb and a soft bottom fade with a downward chevron that
 * disappears once the learner nears the end.
 */
@Composable
fun ScrollCueBox(
    state: ScrollState,
    fadeColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val thumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val minOverflowPx = with(LocalDensity.current) { 16.dp.roundToPx() }
    val showMore by remember(state, minOverflowPx) {
        derivedStateOf { state.maxValue - state.value >= minOverflowPx }
    }
    Box(
        modifier = modifier.drawWithContent {
            drawContent()
            val maxScroll = state.maxValue
            if (maxScroll >= minOverflowPx && size.height > 0f) {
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
        },
    ) {
        content()
        AnimatedVisibility(
            visible = showMore,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clearAndSetSemantics {},
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, fadeColor))),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    Modifier
                        .padding(bottom = 2.dp)
                        .shadow(1.dp, CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f), CircleShape),
                ) {
                    Icon(
                        Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(2.dp).size(18.dp),
                    )
                }
            }
        }
    }
}
