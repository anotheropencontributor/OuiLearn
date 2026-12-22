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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.selfcheck_a1
import app.ouilearn.ui.res.selfcheck_a2
import app.ouilearn.ui.res.selfcheck_apply
import app.ouilearn.ui.res.selfcheck_b1
import app.ouilearn.ui.res.selfcheck_b2
import app.ouilearn.ui.res.selfcheck_c1
import app.ouilearn.ui.res.selfcheck_c2
import app.ouilearn.ui.res.selfcheck_current
import app.ouilearn.ui.res.selfcheck_hide
import app.ouilearn.ui.res.selfcheck_open
import app.ouilearn.ui.res.selfcheck_restart
import app.ouilearn.ui.res.selfcheck_result
import app.ouilearn.ui.res.selfcheck_result_hint
import app.ouilearn.ui.res.selfcheck_start_here
import app.ouilearn.ui.res.selfcheck_step_prompt
import app.ouilearn.ui.res.selfcheck_title
import app.ouilearn.ui.res.selfcheck_too_easy
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private data class LevelSample(
    val level: Level,
    val sampleFrench: String,
    val canDo: StringResource,
)

private val levelSamples = listOf(
    LevelSample(Level.A1, "Bonjour, je m’appelle Marc et j’habite à Lyon.", Res.string.selfcheck_a1),
    LevelSample(Level.A2, "Hier, je suis allé au marché pour acheter du pain et des pommes.", Res.string.selfcheck_a2),
    LevelSample(Level.B1, "Je pense qu’il faudrait partir plus tôt si on veut éviter les bouchons.", Res.string.selfcheck_b1),
    LevelSample(Level.B2, "Bien que le projet semble ambitieux, les premiers résultats restent encourageants.", Res.string.selfcheck_b2),
    LevelSample(Level.C1, "À force de remettre cette décision au lendemain, on finit par manquer le coche.", Res.string.selfcheck_c1),
    LevelSample(Level.C2, "Quoi qu’il en soit, cette démarche s’avère pour le moins contre-productive.", Res.string.selfcheck_c2),
)

/**
 * Interactive level check: steps through sample French sentences from A1 to C2. At each rung,
 * the learner says whether they can understand and say something similar comfortably; the first
 * rung that feels unfamiliar becomes the suggested starting level.
 */
@Composable
fun LevelCheckCard(onSuggest: (Level) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Surface(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Closed, it is one 48dp line.
        Column(
            Modifier.padding(start = 14.dp, end = 14.dp, bottom = if (open) 12.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { open = !open }
                    // One line stays 48dp high; a title that wraps at a large text size still gets a margin.
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(Res.string.selfcheck_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(end = 12.dp))
                Text(
                    stringResource(if (open) Res.string.selfcheck_hide else Res.string.selfcheck_open),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Unfold(open) {
                LevelCheckStepper(onResult = onSuggest, resultHint = stringResource(Res.string.selfcheck_result_hint))
            }
        }
    }
}

/** Dialog form of [LevelCheckStepper], opened from Settings > Content so learners can re-check later. */
@Composable
fun LevelCheckDialog(current: Level, onDismiss: () -> Unit, onApply: (Level) -> Unit) {
    var picked by rememberSaveable { mutableStateOf<Level?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.selfcheck_title)) },
        text = {
            val cueScroll = androidx.compose.foundation.rememberScrollState()
            ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.verticalScroll(cueScroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(Res.string.selfcheck_current, current.name),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LevelCheckStepper(onResult = { picked = it }, onRestart = { picked = null })
                }
            }
        },
        confirmButton = {
            picked?.let { level ->
                Button(onClick = { onApply(level) }, shapes = pressShapes()) {
                    Text(stringResource(Res.string.selfcheck_apply, level.name))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}

@Composable
private fun LevelCheckStepper(onResult: (Level) -> Unit, onRestart: () -> Unit = {}, resultHint: String? = null) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    var suggested by rememberSaveable { mutableStateOf<Level?>(null) }

    val done = suggested != null
    if (done) {
        val level = suggested!!
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(Res.string.selfcheck_result, level.name),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            if (resultHint != null) {
                Text(resultHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(
                onClick = {
                    index = 0
                    suggested = null
                    onRestart()
                },
            shapes = pressShapes(),
            ) {
                Text(stringResource(Res.string.selfcheck_restart))
            }
        }
        return
    }

    val sample = levelSamples[index]
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(Res.string.selfcheck_step_prompt, sample.level.name, index + 1, levelSamples.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.medium,
            border = panelOutline(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    fr(sample.sampleFrench),
                    style = MaterialTheme.typography.bodyLarge,
                    fontStyle = FontStyle.Italic,
                )
                Text(
                    stringResource(sample.canDo),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        SideBySideOrStacked(Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    suggested = sample.level
                    onResult(sample.level)
                },
                shapes = pressShapes(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(Res.string.selfcheck_start_here))
            }
            // Not a filled button: in the setup that is the page's own Next.
            FilledTonalButton(
                onClick = {
                    if (index < levelSamples.lastIndex) {
                        index++
                    } else {
                        suggested = Level.C2
                        onResult(Level.C2)
                    }
                },
                border = panelOutline(),
                shapes = pressShapes(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(Res.string.selfcheck_too_easy))
            }
        }
        if (index > 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { index-- }) {
                    Text(stringResource(Res.string.action_back))
                }
                Spacer(Modifier.width(4.dp))
            }
        }
    }
}
