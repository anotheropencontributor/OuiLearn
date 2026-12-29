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
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.ui.components.TabsPlace
import app.ouilearn.ui.components.arrowTabs
import app.ouilearn.ui.components.focusSpot
import app.ouilearn.ui.components.labelWidths
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import kotlinx.coroutines.launch

/** A tab as the pill shows it: its icon, a filled one while it is open, and its name. */
internal class PillTab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

/**
 * How big the pill is: how wide each tab, and the size of the names under the icons, or null with icons
 * alone. With [PILL_GAP] below it and [PILL_BREATHING] above, its [height] is the room a page leaves for it.
 */
internal class PillSize(val widths: List<Dp>, val nameSize: TextUnit?) {
    val itemHeight: Dp get() = if (nameSize == null) ITEM_HEIGHT else NAMED_ITEM_HEIGHT
    val height: Dp get() = itemHeight + PILL_PADDING * 2

    /** How far from the start [tab] begins. Between two whole numbers it is that far through the tab, and past the ends the last tab goes on. */
    fun edge(tab: Float): Dp {
        val whole = tab.toInt().coerceIn(widths.indices)
        return widths.take(whole).fold(0.dp, Dp::plus) + widths[whole] * (tab - whole)
    }
}

/**
 * The size for a pill of these [names] at most [maxWidth] wide. The names go when the learner wants
 * [small] tabs, and at a text size where they don't fit even at their smallest.
 */
@Composable
internal fun pillSize(names: List<String>, maxWidth: Dp, small: Boolean): PillSize {
    val style = nameStyle()
    val widths = NAME_SIZES.map { it to labelWidths(names, style.copy(fontSize = it)) }
    return pillSize(if (small) emptyList() else widths, names.size, maxWidth)
}

/**
 * The size for a pill of [count] tabs, by how wide their names are at each size, the largest first.
 * The tabs are equally wide while every name has room inside the round highlight. Where a long one
 * has none, as « Aujourd’hui » on a phone, each tab is as wide as its own name needs.
 */
internal fun pillSize(names: List<Pair<TextUnit, List<Dp>>>, count: Int, maxWidth: Dp): PillSize {
    val room = maxWidth - PILL_PADDING * 2
    val share = room / count
    val equal = minOf(share, NAMED_ITEM_WIDTH)
    for ((size, widths) in names) {
        val needed = widths.map { (it + NAME_PADDING * 2).coerceAtLeast(48.dp) }
        val total = needed.fold(0.dp, Dp::plus)
        if (needed.all { it <= equal }) return PillSize(needed.map { equal }, size)
        val spare = (equal * count - total).coerceAtLeast(0.dp) / count
        if (total <= room) return PillSize(needed.map { it + spare }, size)
    }
    return PillSize(List(count) { share.coerceIn(48.dp, ITEM_WIDTH) }, null)
}

/** A little smaller than the app's labels, as names under icons usually are, with lines as close. */
@Composable
private fun nameStyle(): TextStyle = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, lineHeight = 15.sp)

internal val PILL_GAP = 12.dp
internal val PILL_BREATHING = 12.dp
internal val PILL_PADDING = 4.dp
private val ITEM_HEIGHT = 48.dp
private val ITEM_WIDTH = 52.dp
private val NAMED_ITEM_HEIGHT = 54.dp
private val NAMED_ITEM_WIDTH = 72.dp

/** The room at each side of a name, which keeps its first and last letters off the round ends of the highlight. */
internal val NAME_PADDING = 8.dp
private val NAME_SIZES = listOf(12.sp, 11.5.sp, 11.sp)

/**
 * The five tabs on a phone: icons with their names in a rounded bar floating above the bottom edge, with the page
 * visible around it. The open tab sits on a soft pill that travels to the next tab with a spring,
 * its leading edge a little ahead of its trailing one, so it stretches as it goes and settles in
 * place. Each tab's name is its TalkBack label, and where [size] has no room for names they show as
 * tooltips on a long press or on hover. Narrow windows shrink the tabs, never below a 48 dp target.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TabPill(
    tabs: List<PillTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    size: PillSize,
    highContrast: Boolean,
    modifier: Modifier = Modifier,
) {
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
    val place = remember { TabsPlace(FocusDirection.Down) }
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
                    val left = size.edge(near.value).toPx()
                    val width = size.edge(far.value).toPx() - left
                    val x = if (layoutDirection == LayoutDirection.Rtl) this.size.width - left - width else left
                    drawRoundRect(
                        color = indicator.copy(alpha = indicator.alpha * shown),
                        topLeft = Offset(x, 0f),
                        size = Size(width, this.size.height),
                        cornerRadius = CornerRadius(this.size.height / 2f),
                    )
                }
                .arrowTabs(place)
                .selectableGroup(),
        ) {
            tabs.forEachIndexed { i, tab ->
                PillItem(tab, selected = i == selected, size = size, width = size.widths[i], onClick = { onSelect(i) }, if (i == selected.coerceAtLeast(0)) Modifier.focusSpot(place.open) else Modifier)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PillItem(tab: PillTab, selected: Boolean, size: PillSize, width: Dp, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = MaterialTheme.motionScheme
    val scale by animateFloatAsState(if (pressed) 0.86f else 1f, motion.fastSpatialSpec(), label = "tab press")
    val tint by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        motion.defaultEffectsSpec(),
        label = "tab tint",
    )
    val item: @Composable () -> Unit = {
        Box(
            modifier
                .size(width, size.itemHeight)
                .selectable(selected = selected, interactionSource = interaction, indication = null, role = Role.Tab, onClick = onClick)
                .semantics { contentDescription = tab.label },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.matchParentSize().clip(CircleShape).indication(interaction, ripple(focusRingShape = CircleShape)))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    if (selected) tab.selectedIcon else tab.icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
                )
                if (size.nameSize != null) {
                    Text(
                        tab.label,
                        style = nameStyle().copy(fontSize = size.nameSize),
                        color = tint,
                        maxLines = 1,
                        softWrap = false,
                        // The tab is read out by its name already.
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
            }
        }
    }
    if (size.nameSize != null) {
        item()
        return
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(tab.label) } },
        state = rememberTooltipState(),
        content = item,
    )
}
