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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level

/**
 * The six levels in equal shares of the line, to pick the one a list shows. Material's own chips have
 * fixed padding, so on a small phone six of them run past the edge. On a wide page the row keeps to a
 * phone's width.
 */
@Composable
fun LevelChips(selected: Level?, onPick: (Level) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val spec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    Row(
        modifier.widthIn(max = 420.dp).fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Level.entries.forEach { level ->
            val on = level == selected
            val container by animateColorAsState(if (on) colors.secondaryContainer else colors.background.copy(alpha = 0f), spec, label = "level container")
            val content by animateColorAsState(if (on) colors.onSecondaryContainer else colors.onSurfaceVariant, spec, label = "level content")
            OutlinedButton(
                onClick = { onPick(level) },
                shapes = pressShapes(MaterialTheme.shapes.small),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = container, contentColor = content),
                border = BorderStroke(1.dp, if (on) container else colors.outlineVariant),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.weight(1f).heightIn(min = 32.dp).semantics {
                    role = Role.RadioButton
                    this.selected = on
                },
            ) {
                Text(level.name, style = MaterialTheme.typography.labelLarge, softWrap = false)
            }
        }
    }
}
