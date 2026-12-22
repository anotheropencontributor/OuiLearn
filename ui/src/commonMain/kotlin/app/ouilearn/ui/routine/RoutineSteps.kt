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

package app.ouilearn.ui.routine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.text.VerbTense
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.routine_step_cards
import app.ouilearn.ui.res.today_lesson
import app.ouilearn.ui.res.today_text
import org.jetbrains.compose.resources.stringResource

/** What a step is called: its [title], and in smaller type what narrows it or what it is. */
@Immutable
data class StepName(val title: String, val detail: String? = null)

/** The titles of the topics, lessons, and texts [routine] names. Those not read yet, or no longer in the app, are missing. */
@Composable
fun rememberStepTitles(routine: Routine): Map<RoutineStep, String> {
    val content = appContainer().content
    val french = frenchUi()
    val steps = remember(routine.items) { routine.items.map { it.step }.filter { it.kind.needsOf } }
    val titles by produceState(emptyMap<RoutineStep, String>(), steps, french) {
        value = if (steps.isEmpty()) emptyMap() else buildMap {
            for (step in steps) {
                val title = when (step.kind) {
                    RoutineKind.Topic -> content.topics().firstOrNull { it.id == step.of }?.title(french)
                    RoutineKind.NamedLesson -> content.lessons().lessons.firstOrNull { it.id == step.of }?.title(french)
                    else -> content.reading().texts.firstOrNull { it.id == step.of }?.title
                }
                if (title != null) put(step, title)
            }
        }
    }
    return titles
}

/** The name of [step] on a card, with the [titles] from [rememberStepTitles]. */
@Composable
fun stepName(step: RoutineStep, titles: Map<RoutineStep, String>): StepName {
    val title = titles[step]
    return when (step.kind) {
        RoutineKind.Reviews -> StepName(stringResource(Res.string.routine_step_cards))
        RoutineKind.Conjugation -> StepName(stringResource(step.kind.activity.title), VerbTense.entries.firstOrNull { it.name == step.of }?.let { tenseLabel(it) })
        RoutineKind.Topic -> StepName(title ?: kindLabel(step.kind))
        RoutineKind.NamedLesson -> if (title == null) StepName(kindLabel(step.kind)) else StepName(title, stringResource(Res.string.today_lesson))
        RoutineKind.NamedText -> if (title == null) StepName(kindLabel(step.kind)) else StepName(title, stringResource(Res.string.today_text))
        else -> StepName(stringResource(step.kind.activity.title))
    }
}

/** The circle before a step, with a tick once it is [done]. A screen reader hears that from its row. */
@Composable
fun StepMark(done: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.size(26.dp).then(if (done) Modifier.background(scheme.primary, CircleShape) else Modifier.border(2.dp, scheme.outlineVariant, CircleShape)),
        contentAlignment = Alignment.Center,
    ) {
        if (done) Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(16.dp))
    }
}

/** The steps [routine] doesn't have yet, each named for what it counts. It hangs from the box it is in. */
@Composable
fun AddStepMenu(routine: Routine, open: Boolean, onDismiss: () -> Unit, onAdd: (RoutineKind) -> Unit) {
    DropdownMenu(expanded = open, onDismissRequest = onDismiss) {
        routine.addable.forEach { kind ->
            DropdownMenuItem(
                text = { Text(kindLabel(kind)) },
                onClick = {
                    onDismiss()
                    onAdd(kind)
                },
            )
        }
    }
}
