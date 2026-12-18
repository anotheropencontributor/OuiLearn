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

package app.ouilearn.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import kotlinx.coroutines.launch

/** A tab as the pill shows it: its icon, a filled one while it is open, and its name. */
internal class PillTab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

/** Height of the pill; with [PILL_GAP] below it and [PILL_BREATHING] above, the room a page leaves for it. */
internal val PILL_HEIGHT = 56.dp
internal val PILL_GAP = 12.dp
internal val PILL_BREATHING = 12.dp
private val PILL_PADDING = 4.dp
private val ITEM_HEIGHT = 48.dp
private val ITEM_WIDTH = 52.dp

/**
 * The five tabs on a phone: icons in a rounded bar floating above the bottom edge, with the page
 * visible around it. The open tab sits on a soft pill that travels to the next tab with a spring,
 * its leading edge a little ahead of its trailing one, so it stretches as it goes and settles in
 * place. Each tab's name is its TalkBack label and shows as a tooltip on a long press or on hover.
 * Narrow windows shrink the tabs, never below a 48 dp target.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TabPill(
    tabs: List<PillTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    maxWidth: Dp,
    highContrast: Boolean,
    modifier: Modifier = Modifier,
) {
    val itemWidth = ((maxWidth - PILL_PADDING * 2) / tabs.size).coerceIn(48.dp, ITEM_WIDTH)
    val animate = LocalAnimations.current
    val speed = LocalAnimationSpeed.current.coerceAtLeast(0.1f)
    val start = selected.coerceAtLeast(0).toFloat()
    // The indicator's two edges, in tabs from the start.
    val near = remember { Animatable(start) }
    val far = remember { Animatable(start + 1f) }
    LaunchedEffect(selected, animate) {
        if (selected < 0) return@LaunchedEffect
        val target = selected.toFloat()
        if (!animate) {
            near.snapTo(target)
            far.snapTo(target + 1f)
            return@LaunchedEffect
        }
        val forward = target > near.value
        val lead = spring<Float>(dampingRatio = 0.72f, stiffness = 700f / (speed * speed))
        val follow = spring<Float>(dampingRatio = 0.85f, stiffness = 320f / (speed * speed))
        launch { near.animateTo(target, if (forward) follow else lead) }
        launch { far.animateTo(target + 1f, if (forward) lead else follow) }
    }
    val indicator = MaterialTheme.colorScheme.secondaryContainer
    val shown by animateFloatAsState(
        if (selected >= 0) 1f else 0f,
        if (animate) MaterialTheme.motionScheme.fastEffectsSpec() else snap(),
        label = "tab indicator",
    )
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 3.dp,
        border = if (highContrast) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
        modifier = modifier,
    ) {
        Row(
            Modifier
                .padding(PILL_PADDING)
                .drawBehind {
                    val unit = itemWidth.toPx()
                    val left = near.value * unit
                    val width = (far.value - near.value) * unit
                    val x = if (layoutDirection == LayoutDirection.Rtl) size.width - left - width else left
                    drawRoundRect(
                        color = indicator.copy(alpha = indicator.alpha * shown),
                        topLeft = Offset(x, 0f),
                        size = Size(width, size.height),
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                }
                .selectableGroup(),
        ) {
            tabs.forEachIndexed { i, tab ->
                PillItem(tab, selected = i == selected, width = itemWidth, onClick = { onSelect(i) })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PillItem(tab: PillTab, selected: Boolean, width: Dp, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = MaterialTheme.motionScheme
    val scale by animateFloatAsState(if (pressed) 0.86f else 1f, motion.fastSpatialSpec(), label = "tab press")
    val tint by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        motion.defaultEffectsSpec(),
        label = "tab tint",
    )
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(tab.label) } },
        state = rememberTooltipState(),
    ) {
        Box(
            Modifier
                .size(width, ITEM_HEIGHT)
                .clip(CircleShape)
                .selectable(
                    selected = selected,
                    interactionSource = interaction,
                    indication = ripple(),
                    role = Role.Tab,
                    onClick = onClick,
                )
                .semantics { contentDescription = tab.label },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (selected) tab.selectedIcon else tab.icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            )
        }
    }
}
