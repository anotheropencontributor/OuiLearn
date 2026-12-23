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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level

/**
 * The six levels in equal shares of the line, to pick the one a list shows. Material's own chips have
 * fixed padding, so on a small phone six of them run past the edge. At the largest text sizes they
 * take two lines of three. On a wide page they keep to [maxWidth], a phone's width. They measure the room first,
 * so they can't stand in a parent that asks for their natural size (`IntrinsicSize`).
 */
@Composable
fun LevelChips(selected: Level?, onPick: (Level) -> Unit, modifier: Modifier = Modifier, maxWidth: Dp = 420.dp, tick: Boolean = true) =
    LevelButtons({ it == selected }, Role.RadioButton, onPick, modifier, Modifier.selectableGroup(), maxWidth, tick)

/** The six levels as [LevelChips], any number of them [selected]. */
@Composable
fun LevelFilter(selected: Set<Level>, onToggle: (Level) -> Unit, modifier: Modifier = Modifier) =
    LevelButtons({ it in selected }, Role.Checkbox, onToggle, modifier, Modifier, 420.dp, tick = true)

@Composable
private fun LevelButtons(on: (Level) -> Boolean, role: Role, onPick: (Level) -> Unit, modifier: Modifier, group: Modifier, maxWidth: Dp, tick: Boolean) {
    val levels = Level.entries
    val style = MaterialTheme.typography.labelLarge
    // A line of a list has a set width, so it is loosened first for the row to be narrower.
    BoxWithConstraints(modifier.wrapContentWidth(Alignment.Start).widthIn(max = maxWidth).fillMaxWidth()) {
        val share = (this.maxWidth - LEVEL_GAP * (levels.size - 1)) / levels.size
        val oneLine = labelsFit(levels.map { it.name }, share - LEVEL_PADDING * 2, style, min = style.fontSize)
        val inHalves = (this.maxWidth - LEVEL_GAP * (levels.size / 2 - 1)) / (levels.size / 2)
        val showTick = tick && labelsFit(levels.map { it.name }, (if (oneLine) share else inHalves) - LEVEL_PADDING * 2 - TICK, style, min = style.fontSize)
        Column(group, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            levels.chunked(if (oneLine) levels.size else levels.size / 2).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(LEVEL_GAP), verticalAlignment = Alignment.CenterVertically) {
                    line.forEach { LevelChip(it, on(it), role, showTick, onPick, Modifier.weight(1f)) }
                }
            }
        }
    }
}

private val LEVEL_GAP = 8.dp

/** The least room on each side of a level's name. */
private val LEVEL_PADDING = 4.dp

/** The chosen level's tick and the space after it. */
private val TICK = 20.dp

@Composable
private fun LevelChip(level: Level, on: Boolean, kind: Role, tick: Boolean, onPick: (Level) -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val spec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val container by animateColorAsState(if (on) colors.secondaryContainer else colors.background.copy(alpha = 0f), spec, label = "level container")
    val content by animateColorAsState(if (on) colors.onSecondaryContainer else colors.onSurfaceVariant, spec, label = "level content")
    OutlinedButton(
        onClick = { onPick(level) },
        shapes = pressShapes(MaterialTheme.shapes.small),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = container, contentColor = content),
        border = if (on) BorderStroke(CHOSEN_OUTLINE, colors.primary) else BorderStroke(1.dp, colors.outlineVariant),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.heightIn(min = 32.dp).semantics {
            role = kind
            selected = on
        }.then(if (kind == Role.Checkbox) Modifier.heardAsTicked(on) else Modifier),
    ) {
        if (on && tick) Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.padding(end = 4.dp).size(TICK - 4.dp))
        Text(level.name, style = MaterialTheme.typography.labelLarge, softWrap = false)
    }
}
