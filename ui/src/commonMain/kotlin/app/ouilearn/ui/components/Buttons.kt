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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedIconToggleButton
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalHighContrast
import kotlin.math.roundToInt

/**
 * A button's [shape] and the slightly squarer one it takes while pressed, which Material's buttons
 * move between with the theme's springs: a pill tightens to the row corner, a row corner to the
 * chip corner. Every filled, tonal and outlined button in the app uses it.
 */
@Composable
fun pressShapes(shape: Shape = ButtonDefaults.shape): ButtonShapes {
    val shapes = MaterialTheme.shapes
    val pressed = when (shape) {
        shapes.large, shapes.medium -> shapes.small
        shapes.small, shapes.extraSmall -> shapes.extraSmall
        else -> shapes.medium
    }
    return ButtonDefaults.shapes(shape, pressed)
}

/** A round pale button with an icon alone, outlined with **Higher contrast** on like the other pale ones. */
@Composable
fun TonalIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: @Composable () -> Unit) {
    OutlinedIconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = IconButtonDefaults.filledTonalIconButtonColors(),
        border = if (enabled) panelOutline() else null,
        content = icon,
    )
}

/** A [TonalIconButton] that is on or off, and darker while it is on. */
@Composable
fun TonalToggleButton(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, icon: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    OutlinedIconToggleButton(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
            containerColor = scheme.secondaryContainer,
            contentColor = scheme.onSecondaryContainer,
            checkedContainerColor = scheme.secondary,
            checkedContentColor = scheme.onSecondary,
        ),
        border = if (checked) null else panelOutline(),
        content = icon,
    )
}

/**
 * An answer to pick, as an outlined button. Once the question is [answered] its text is plain, as
 * there is nothing left to press, and the [right] one blends
 * into the secondary container on the theme's effects spring, rather than switching. A [wrong] pick
 * stays plain, with its cross and a thin outline in the cross's red, softened, so the right answer
 * is what stands out. With **Higher contrast** on, the right answer has a thick outline instead and
 * the wrong one a dashed one, so they differ without their colours.
 */
@Composable
fun AnswerButton(
    onClick: () -> Unit,
    answered: Boolean,
    right: Boolean,
    wrong: Boolean,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    // Plain is the page's own colour made clear, so the blend never passes through grey.
    val container by animateColorAsState(
        if (right) scheme.secondaryContainer else scheme.background.copy(alpha = 0f),
        spec,
        label = "answer container",
    )
    val ink by animateColorAsState(
        when {
            right -> scheme.onSecondaryContainer
            answered -> scheme.onSurface
            else -> scheme.primary
        },
        spec,
        label = "answer content",
    )
    val contrast = LocalHighContrast.current
    val dashed = contrast && wrong
    OutlinedButton(
        onClick = onClick,
        // The dashes are drawn round the button's usual shape, so it keeps that while pressed.
        shapes = if (dashed) ButtonDefaults.shapes(ButtonDefaults.shape, ButtonDefaults.shape) else pressShapes(),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = container, contentColor = ink),
        border = when {
            dashed -> null
            wrong -> BorderStroke(1.dp, scheme.error.copy(alpha = 0.5f))
            right && contrast -> BorderStroke(ANSWER_OUTLINE, scheme.primary)
            else -> ButtonDefaults.outlinedButtonBorder(enabled = true)
        },
        contentPadding = contentPadding,
        modifier = modifier.then(if (dashed) Modifier.dashedOutline(scheme.error, ButtonDefaults.shape) else Modifier),
        content = content,
    )
}

/** The thick outline of an answer with **Higher contrast** on. */
private val ANSWER_OUTLINE = 3.dp

/** Drawn inside the edge, as a button's own outline is. */
private fun Modifier.dashedOutline(color: Color, shape: Shape): Modifier = drawWithCache {
    val width = ANSWER_OUTLINE.toPx()
    val outline = shape.createOutline(Size(size.width - width, size.height - width), layoutDirection, this)
    val stroke = Stroke(width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(width * 2.5f, width * 1.5f)))
    onDrawWithContent {
        drawContent()
        translate(width / 2, width / 2) { drawOutline(outline, color, style = stroke) }
    }
}

/** One choice in [ConnectedChoices]: its name, the icon it shows while chosen, and how many items it holds, if that is worth showing. */
class ConnectedChoice(val label: String, val icon: ImageVector, val count: Int? = null, val enabled: Boolean = true)

/**
 * A few choices side by side as a connected button group, for switching what a screen shows: the
 * chosen one fills, widens, rounds into a pill and shows its icon. On a wide screen the group keeps
 * to a phone's width rather than stretching. Every name is drawn at one size that fits the narrowest
 * a button ever gets, so no name is smaller than another or changes size when chosen. A count sits
 * on its own line under its name, so it never makes the names smaller, and the counts share one size
 * too. With [everyIcon] each button shows its icon, as long as that leaves every name its full size.
 * With a [widestCount] each button keeps room for a count that long and shows a pale bar there while
 * its own isn't known yet, so nothing moves when counts come in or change. [role] is what a screen
 * reader calls each button: tabs for sections, radio buttons for a mode.
 */
@Composable
fun ConnectedChoices(
    choices: List<ConnectedChoice>,
    selected: Int,
    onSelect: (Int) -> Unit,
    padding: PaddingValues = PaddingValues(0.dp),
    role: Role = Role.Tab,
    everyIcon: Boolean = false,
    widestCount: Int? = null,
) {
    val animate = LocalAnimations.current
    val motion = MaterialTheme.motionScheme
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .wrapContentWidth()
            .widthIn(max = CHOICES_MAX_WIDTH)
            .padding(padding),
    ) {
        val names = choices.map { it.label }
        val style = MaterialTheme.typography.labelLarge
        val allIcons = everyIcon && labelsFit(names, iconNameRoom(maxWidth, choices.size), style, min = style.fontSize)
        val besideIcon = choiceNameRoom(maxWidth, choices.size)
        // On a small phone with large text a long name needs the icon's room as well.
        val chosenIcon = allIcons || labelsFit(names, besideIcon, style)
        val room = if (chosenIcon) besideIcon else (maxWidth - ButtonGroupDefaults.ConnectedSpaceBetween * (choices.size - 1)) / choices.size - CHOICE_PADDING * 2 - 1.dp
        val nameSize = when {
            allIcons -> style.fontSize
            chosenIcon -> sharedLabelSize(names, room, style)
            else -> sharedLabelSize(names, room, style, min = smallestLabel() * 0.8f)
        }
        // One size for the counts too, and never larger than the names over them: 13,482 broke inside the number.
        val countStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal)
        val countRoom = if (allIcons) iconNameRoom(maxWidth, choices.size) else choiceNameRoom(maxWidth, choices.size)
        val widest = widestCount?.let { grouped(it) }
        val fitting = sharedLabelSize(choices.mapNotNull { choice -> choice.count?.let { grouped(it) } } + listOfNotNull(widest), countRoom, countStyle, min = smallestLabel())
        val countSize = minOf(fitting.value, nameSize.value).sp
        val countWidth = minOf(countRoom, labelWidths(listOfNotNull(widest), countStyle.copy(fontSize = countSize)).firstOrNull() ?: 0.dp)
        val counted = widest != null || choices.any { it.count != null }
        val chosenWidth = if (allIcons) CHOSEN_WIDTH_ICONS else if (chosenIcon) CHOSEN_WIDTH else 1f
        // The chosen button widens into its neighbours to make room for its icon, so the names keep their size.
        val widths = List(choices.size) { i ->
            animateFloatAsState(
                targetValue = if (i == selected) chosenWidth else 1f,
                animationSpec = if (animate) motion.fastSpatialSpec() else snap(),
                label = "choice width",
            )
        }
        val nameRoom = if (allIcons) countRoom else room
        SharedWidth(widths, Modifier.selectableGroup()) {
            choices.forEachIndexed { i, choice ->
                val isChosen = i == selected
                val spoken = choice.count?.let { "${choice.label} ${grouped(it)}" } ?: choice.label
                ToggleButton(
                    checked = isChosen,
                    onCheckedChange = { onSelect(i) },
                    enabled = choice.enabled,
                    shapes = when (i) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        choices.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    border = if (isChosen) null else panelOutline(),
                    contentPadding = PaddingValues(horizontal = CHOICE_PADDING),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        // Read as chosen or not, rather than as switches that are on or off.
                        .saysInstead {
                            this.role = role
                            this.selected = isChosen
                            contentDescription = spoken
                            if (choice.enabled) onClick { onSelect(i); true } else disabled()
                        },
                ) {
                    // Where there isn't room for all of them, only the chosen button shows its icon.
                    if (allIcons || chosenIcon) {
                        Row(if (allIcons) Modifier else Modifier.comesIn { (widths[i].value - 1f) / (chosenWidth - 1f) }) {
                            Icon(choice.icon, contentDescription = null, modifier = Modifier.size(CHOICE_ICON))
                            Spacer(Modifier.size(ToggleButtonDefaults.IconSpacing))
                        }
                    }
                    Column(Modifier.roomFor(nameRoom), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(choice.label, fontSize = nameSize, lineHeight = style.lineHeightAt(nameSize), textAlign = TextAlign.Center, maxLines = 2)
                        if (counted) {
                            Text(
                                choice.count?.let { grouped(it) }.orEmpty(),
                                style = countStyle,
                                fontSize = countSize,
                                lineHeight = countStyle.lineHeightAt(countSize),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .widthIn(min = countWidth)
                                    .then(if (choice.count == null) Modifier.countToCome(LocalContentColor.current) else Modifier),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Buttons in a row that share its width by [shares]. The shares are read as the row is laid out, so a
 * button that widens or narrows is only measured again on each frame, and not built again.
 */
@Composable
private fun SharedWidth(shares: List<State<Float>>, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { buttons, constraints ->
        val gap = ButtonGroupDefaults.ConnectedSpaceBetween.roundToPx()
        val room = constraints.maxWidth - gap * (buttons.size - 1)
        val total = shares.sumOf { it.value.toDouble() }
        var before = 0.0
        val edges = shares.map { share ->
            before += share.value
            (room * before / total).roundToInt()
        }
        val placed = buttons.mapIndexed { i, button ->
            val width = (edges[i] - if (i == 0) 0 else edges[i - 1]).coerceAtLeast(0)
            button.measure(constraints.copy(minWidth = width, maxWidth = width, minHeight = 0))
        }
        layout(constraints.maxWidth, placed.maxOf { it.height }) {
            placed.forEachIndexed { i, button -> button.placeRelative(if (i == 0) 0 else edges[i - 1] + gap * i, 0) }
        }
    }
}

/** Grows from nothing to its full width and fades in as [shown] goes from 0 to 1, without being built again on the way. */
private fun Modifier.comesIn(shown: () -> Float): Modifier = graphicsLayer {
    alpha = shown().coerceIn(0f, 1f)
    clip = true
}.layout { measurable, constraints ->
    val whole = measurable.measure(constraints)
    val width = (whole.width * shown().coerceIn(0f, 1f)).roundToInt()
    layout(width, whole.height) { whole.placeRelative(width - whole.width, 0) }
}

/**
 * Always gives a name the [room] it has in a button at rest. The spring takes a button that is no longer
 * chosen a little under its width before it settles, and the name would break in the middle of the word.
 */
private fun Modifier.roomFor(room: Dp): Modifier = layout { measurable, constraints ->
    val name = measurable.measure(constraints.copy(minWidth = 0, maxWidth = maxOf(constraints.maxWidth, room.roundToPx())))
    val width = minOf(name.width, constraints.maxWidth)
    layout(width, name.height) { name.placeRelative((width - name.width) / 2, 0) }
}

/** The line height that goes with [size], so letters made smaller to fit stay in the middle of their button. */
private fun TextStyle.lineHeightAt(size: TextUnit): TextUnit = lineHeight * (size.value / fontSize.value)

/** A bar on the empty line of a count. Without it the name looks too high in its button. */
private fun Modifier.countToCome(color: Color): Modifier = drawBehind {
    val height = size.height / 2
    drawRoundRect(
        color.copy(alpha = 0.25f),
        topLeft = Offset(0f, height / 2),
        size = Size(size.width, height),
        cornerRadius = CornerRadius(height / 2),
    )
}

/**
 * The room a name has in [ConnectedChoices] [width] wide with [count] buttons: the narrower of a
 * button not chosen, and the chosen one beside its icon.
 */
fun choiceNameRoom(width: Dp, count: Int): Dp {
    val buttons = width - ButtonGroupDefaults.ConnectedSpaceBetween * (count - 1)
    val shares = count - 1 + CHOSEN_WIDTH
    val plain = buttons / shares - CHOICE_PADDING * 2
    val chosen = buttons * (CHOSEN_WIDTH / shares) - CHOICE_PADDING * 2 - CHOICE_ICON - ToggleButtonDefaults.IconSpacing
    return minOf(plain, chosen) - 1.dp
}

/** The room a name has beside its icon in the narrower buttons, those not chosen, when every button shows one. */
private fun iconNameRoom(width: Dp, count: Int): Dp {
    val buttons = width - ButtonGroupDefaults.ConnectedSpaceBetween * (count - 1)
    return buttons / (count - 1 + CHOSEN_WIDTH_ICONS) - CHOICE_PADDING * 2 - CHOICE_ICON - ToggleButtonDefaults.IconSpacing - 1.dp
}

private val CHOICES_MAX_WIDTH = 560.dp
private val CHOICE_PADDING = 8.dp
private val CHOICE_ICON = 18.dp

/** How much wider the chosen button is than the others. */
private const val CHOSEN_WIDTH = 1.35f

/** The same where every button shows its icon, so the chosen one needs no more room than the others. */
private const val CHOSEN_WIDTH_ICONS = 1.08f
