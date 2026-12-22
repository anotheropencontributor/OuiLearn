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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalHighContrast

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

/**
 * Colours for an outlined answer button: plain until answered, then the [right] answer in the
 * secondary container, blending in on the theme's effects spring rather than switching. A wrong pick
 * stays plain, with its cross and [answerBorder], so the right answer is what stands out.
 */
@Composable
fun answerColors(right: Boolean): ButtonColors {
    val scheme = MaterialTheme.colorScheme
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    // Plain is the page's own colour made clear, so the blend never passes through grey.
    val container by animateColorAsState(
        if (right) scheme.secondaryContainer else scheme.background.copy(alpha = 0f),
        spec,
        label = "answer container",
    )
    val content by animateColorAsState(if (right) scheme.onSecondaryContainer else scheme.primary, spec, label = "answer content")
    return ButtonDefaults.outlinedButtonColors(containerColor = container, contentColor = content)
}

/**
 * The outline of an answer button, in the cross's red around a [wrong] pick. The red is softened,
 * except with **Higher contrast** on, where it would be fainter than the outlines around it.
 */
@Composable
fun answerBorder(wrong: Boolean): BorderStroke {
    if (!wrong) return ButtonDefaults.outlinedButtonBorder(enabled = true)
    return BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = if (LocalHighContrast.current) 1f else 0.5f))
}

/** One choice in [ConnectedChoices]: its name, the icon it shows while chosen, and how many items it holds, if that is worth showing. */
class ConnectedChoice(val label: String, val icon: ImageVector, val count: Int? = null, val enabled: Boolean = true)

/**
 * A few choices side by side as a connected button group, for switching what a screen shows: the
 * chosen one fills, widens, rounds into a pill and shows its icon. On a wide screen the group keeps
 * to a phone's width rather than stretching. Every name is drawn at one size that fits the narrowest
 * a button ever gets, so no name is smaller than another or changes size when chosen. A count sits
 * on its own line under its name, so it never makes the names smaller. [role] is what a screen
 * reader calls each button: tabs for sections, radio buttons for a mode.
 */
@Composable
fun ConnectedChoices(
    choices: List<ConnectedChoice>,
    selected: Int,
    onSelect: (Int) -> Unit,
    padding: PaddingValues = PaddingValues(0.dp),
    role: Role = Role.Tab,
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
        val nameSize = sharedLabelSize(choices.map { it.label }, choiceNameRoom(maxWidth, choices.size), MaterialTheme.typography.labelLarge)
        Row(
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            modifier = Modifier.selectableGroup(),
        ) {
            choices.forEachIndexed { i, choice ->
                val isChosen = i == selected
                val spoken = choice.count?.let { "${choice.label} $it" } ?: choice.label
                // The chosen button widens into its neighbours to make room for its icon, so the names keep their size.
                val width by animateFloatAsState(
                    targetValue = if (isChosen) CHOSEN_WIDTH else 1f,
                    animationSpec = if (animate) motion.fastSpatialSpec() else snap(),
                    label = "choice width",
                )
                ToggleButton(
                    checked = isChosen,
                    onCheckedChange = { onSelect(i) },
                    enabled = choice.enabled,
                    shapes = when (i) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        choices.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                    contentPadding = PaddingValues(horizontal = CHOICE_PADDING),
                    modifier = Modifier
                        .weight(width)
                        .heightIn(min = 48.dp)
                        // Read as chosen or not, rather than as switches that are on or off.
                        .clearAndSetSemantics {
                            this.role = role
                            this.selected = isChosen
                            contentDescription = spoken
                            if (choice.enabled) onClick { onSelect(i); true } else disabled()
                        },
                ) {
                    // Only the chosen button shows its icon, which leaves the others room for their names.
                    AnimatedVisibility(
                        visible = isChosen,
                        enter = if (animate) expandHorizontally(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()) else EnterTransition.None,
                        exit = if (animate) shrinkHorizontally(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()) else ExitTransition.None,
                    ) {
                        Row {
                            Icon(choice.icon, contentDescription = null, modifier = Modifier.size(CHOICE_ICON))
                            Spacer(Modifier.size(ToggleButtonDefaults.IconSpacing))
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(choice.label, fontSize = nameSize, textAlign = TextAlign.Center, maxLines = 2)
                        choice.count?.let { count ->
                            Text(count.toString(), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal))
                        }
                    }
                }
            }
        }
    }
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

private val CHOICES_MAX_WIDTH = 560.dp
private val CHOICE_PADDING = 8.dp
private val CHOICE_ICON = 18.dp

/** How much wider the chosen button is than the others. */
private const val CHOSEN_WIDTH = 1.35f
