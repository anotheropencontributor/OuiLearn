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
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.LocalAnimations

/** The presses of the row or panel around, for a [Chevron] inside it. A clickable [Panel] provides it. */
val LocalRowPresses = staticCompositionLocalOf<InteractionSource?> { null }

/**
 * The arrow at the end of a row that opens another page: 20 dp, centred on the row by the row,
 * nudging 2 dp towards where it leads while the row is pressed. The row stays the tap target.
 */
@Composable
fun Chevron(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    presses: InteractionSource? = LocalRowPresses.current,
    contentDescription: String? = null,
) {
    val source = presses ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val nudge by animateFloatAsState(
        if (pressed) 1f else 0f,
        if (LocalAnimations.current) MaterialTheme.motionScheme.fastSpatialSpec() else snap(),
        label = "chevron",
    )
    val way = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    Icon(
        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .size(CHEVRON_SIZE)
            .graphicsLayer { translationX = nudge * way * 2.dp.toPx() },
    )
}

val CHEVRON_SIZE = 20.dp
