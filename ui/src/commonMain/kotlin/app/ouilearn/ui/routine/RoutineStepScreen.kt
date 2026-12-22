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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.text.VerbTense
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.detailLine
import app.ouilearn.ui.components.tenseHint
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.routine_about_answers
import app.ouilearn.ui.res.routine_about_lesson
import app.ouilearn.ui.res.routine_about_lessons
import app.ouilearn.ui.res.routine_about_phrases
import app.ouilearn.ui.res.routine_about_rounds
import app.ouilearn.ui.res.routine_about_tense
import app.ouilearn.ui.res.routine_about_text
import app.ouilearn.ui.res.routine_about_texts
import app.ouilearn.ui.res.routine_about_topic
import app.ouilearn.ui.res.routine_all_tenses
import app.ouilearn.ui.res.routine_all_tenses_detail
import app.ouilearn.ui.res.routine_cards_hint
import app.ouilearn.ui.res.routine_each_day
import app.ouilearn.ui.res.routine_how_much
import app.ouilearn.ui.res.routine_label_answers
import app.ouilearn.ui.res.routine_label_phrases
import app.ouilearn.ui.res.routine_label_rounds
import app.ouilearn.ui.res.routine_label_words
import app.ouilearn.ui.res.routine_lesson_finished
import app.ouilearn.ui.res.routine_step_in
import app.ouilearn.ui.res.routine_step_in_unnamed
import app.ouilearn.ui.res.routine_step_remove
import app.ouilearn.ui.res.routine_tense
import app.ouilearn.ui.res.routine_text_read
import app.ouilearn.ui.res.routine_topic
import app.ouilearn.ui.res.routine_until_finished
import app.ouilearn.ui.res.routine_until_read
import app.ouilearn.ui.res.settings_daily_goal
import app.ouilearn.ui.res.settings_new_per_day
import app.ouilearn.ui.res.today_lesson
import app.ouilearn.ui.res.today_text
import app.ouilearn.ui.res.trainer_change
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** One step of the routine: what it asks for, how much of it, and what counts. */
@Composable
fun RoutineStepScreen(start: RoutineStep, onBack: () -> Unit) {
    val vm = routineViewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    // Choosing another tense or lesson makes it another step, on the same page.
    var key by rememberSaveable { mutableStateOf(start.key) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val step = RoutineStep.ofKey(key) ?: start
    if (picking) {
        PickPage(
            step.kind,
            taken = settings?.routine?.items.orEmpty().mapTo(HashSet()) { it.step },
            done = done.orEmpty(),
            onBack = { picking = false },
        ) { new ->
            vm.replace(step, new)
            key = new.key
            picking = false
        }
        return
    }
    val s = settings ?: return PageScaffold(topBar = { BackBar("", onBack) }) {}
    val routine = s.routine.withLinked(s.dailyGoal, s.newPerDay)
    // The last one looked at stays on the page while it closes, after the step was taken out.
    val item = routine.items.firstOrNull { it.step == step } ?: RoutineItem(step.kind, of = step.of)
    val named = rememberNamed(Routine(items = listOf(item)))
    val name = stepName(step, named.orEmpty().mapValues { it.value.title })
    val notes = LocalOpenNotes.current
    PageScaffold(
        topBar = {
            BackBar(name.title, onBack) {
                val remove = stringResource(Res.string.routine_step_remove)
                val act = {
                    vm.remove(step, notes)
                    onBack()
                }
                BarButton(remove, "trash", onClick = act) {
                    Tip(remove) { IconButton(onClick = act) { Icon(Icons.Outlined.Delete, contentDescription = remove) } }
                }
            }
        },
    ) { padding ->
        val scroll = rememberScrollState()
        ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
            ) {
                Quiet(routine.name?.let { stringResource(Res.string.routine_step_in, it) } ?: stringResource(Res.string.routine_step_in_unnamed))
                if (step.kind == RoutineKind.Conjugation || step.kind.needsOf) {
                    What(step, named?.get(step), finished = done?.let { step in it && !item.again } == true) { picking = true }
                }
                if (!step.kind.named) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                        GroupHeading(stringResource(Res.string.routine_how_much))
                        Amount(amountLabel(step.kind), stringResource(Res.string.routine_each_day).takeIf { !step.kind.linked }, item.target, stepper(step.kind)) { vm.nudge(step, it) }
                    }
                }
                Panel(Modifier.fillMaxWidth()) { Text(stringResource(about(step)), Modifier.padding(Spacing.l), style = MaterialTheme.typography.bodyLarge) }
            }
        }
    }
}

/** The tense, topic, lesson, or text of [step], and **Change**. */
@Composable
private fun What(step: RoutineStep, named: Named?, finished: Boolean, onChange: () -> Unit) {
    val lesson = step.kind == RoutineKind.NamedLesson
    val (heading, title, detail) = when (step.kind) {
        RoutineKind.Conjugation -> {
            val tense = VerbTense.entries.firstOrNull { it.name == step.of }
            Triple(Res.string.routine_tense, tense?.let { tenseLabel(it) } ?: stringResource(Res.string.routine_all_tenses), if (tense == null) stringResource(Res.string.routine_all_tenses_detail) else tenseHint(tense)?.let { detailLine(it) })
        }
        RoutineKind.Topic -> Triple(Res.string.routine_topic, named?.title ?: kindLabel(step.kind), null)
        else -> Triple(
            if (lesson) Res.string.today_lesson else Res.string.today_text,
            named?.title ?: kindLabel(step.kind),
            listOfNotNull(
                named?.level?.name,
                stringResource(
                    when {
                        finished -> if (lesson) Res.string.routine_lesson_finished else Res.string.routine_text_read
                        else -> if (lesson) Res.string.routine_until_finished else Res.string.routine_until_read
                    },
                ),
            ).joinToString(" · "),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        GroupHeading(stringResource(heading))
        Panel(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(start = Spacing.l, end = Spacing.xs, top = Spacing.m, bottom = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (detail != null) Quiet(detail)
                }
                TextButton(onClick = onChange, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.trainer_change)) }
            }
        }
    }
}

@Composable
private fun amountLabel(kind: RoutineKind): String = when (kind) {
    RoutineKind.Reviews -> stringResource(Res.string.settings_daily_goal)
    RoutineKind.NewWords -> stringResource(Res.string.settings_new_per_day)
    RoutineKind.Topic -> stringResource(Res.string.routine_label_words)
    RoutineKind.Mistakes -> stringResource(Res.string.routine_label_rounds)
    RoutineKind.Situations -> stringResource(Res.string.routine_label_phrases)
    RoutineKind.Lessons, RoutineKind.Readings, RoutineKind.NamedLesson, RoutineKind.NamedText -> kindLabel(kind)
    else -> stringResource(Res.string.routine_label_answers)
}

private fun about(step: RoutineStep): StringResource = when (step.kind) {
    RoutineKind.Reviews, RoutineKind.NewWords -> Res.string.routine_cards_hint
    RoutineKind.Conjugation -> if (step.of == null) Res.string.routine_about_answers else Res.string.routine_about_tense
    RoutineKind.LeOuLa, RoutineKind.Expressions, RoutineKind.Constructions, RoutineKind.LinkingWords -> Res.string.routine_about_answers
    RoutineKind.Topic -> Res.string.routine_about_topic
    RoutineKind.Lessons -> Res.string.routine_about_lessons
    RoutineKind.Readings -> Res.string.routine_about_texts
    RoutineKind.Mistakes -> Res.string.routine_about_rounds
    RoutineKind.Situations -> Res.string.routine_about_phrases
    RoutineKind.NamedLesson -> Res.string.routine_about_lesson
    RoutineKind.NamedText -> Res.string.routine_about_text
}
