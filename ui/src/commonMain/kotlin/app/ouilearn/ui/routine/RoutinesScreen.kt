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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.ReadyMade
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SideBySideOrStacked
import app.ouilearn.ui.components.TWO_PANE_WIDTH
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_delete
import app.ouilearn.ui.res.routine_empty
import app.ouilearn.ui.res.routine_in_use
import app.ouilearn.ui.res.routine_new
import app.ouilearn.ui.res.routine_off
import app.ouilearn.ui.res.routine_paste
import app.ouilearn.ui.res.routine_ready_expressions
import app.ouilearn.ui.res.routine_ready_gender
import app.ouilearn.ui.res.routine_ready_texts
import app.ouilearn.ui.res.routine_ready_verbs
import app.ouilearn.ui.res.routine_rename
import app.ouilearn.ui.res.routine_steps_count
import app.ouilearn.ui.res.routine_title
import app.ouilearn.ui.res.routines_full
import app.ouilearn.ui.res.routines_more
import app.ouilearn.ui.res.routines_none
import app.ouilearn.ui.res.routines_note
import app.ouilearn.ui.res.routines_ready
import app.ouilearn.ui.res.routines_saved
import app.ouilearn.ui.res.routines_step_days
import app.ouilearn.ui.res.routines_title
import app.ouilearn.ui.res.routines_unnamed
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The routine in use, the saved ones, and a few to start from. A wide page has the last two side by side.
 * [onOpen] shows one, from its code, before anything changes.
 */
@Composable
fun RoutinesScreen(onBack: () -> Unit, onOpen: (code: String) -> Unit, onPaste: () -> Unit) {
    val vm = routineViewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = LocalWideLayout.current && maxWidth >= TWO_PANE_WIDTH
        PageColumn(if (columns) WIDEST else ReadableWidth) {
            PageScaffold(topBar = { BackBar(stringResource(Res.string.routines_title), onBack) }) { padding ->
                val s = settings ?: return@PageScaffold
                val scroll = rememberScrollState()
                ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillMaxSize()) {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl)) {
                        InUseNow(s.routine)
                        if (columns) {
                            Row(Modifier.padding(top = Spacing.xl), horizontalArrangement = Arrangement.spacedBy(Spacing.xxl)) {
                                Saved(s, vm, onBack, onOpen, onPaste, Modifier.weight(1f))
                                Ready(s, onOpen, Modifier.weight(1f))
                            }
                        } else {
                            Saved(s, vm, onBack, onOpen, onPaste, Modifier.padding(top = Spacing.xl))
                            Ready(s, onOpen, Modifier.padding(top = Spacing.l))
                        }
                        Quiet(stringResource(Res.string.routines_note), Modifier.padding(top = Spacing.l))
                    }
                }
            }
        }
    }
}

@Composable
private fun InUseNow(routine: Routine) {
    InUsePanel {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(routine.name ?: stringResource(Res.string.routine_title), style = MaterialTheme.typography.headlineSmall)
            val steps = routine.items.size
            Text(
                listOf(
                    stringResource(if (routine.enabled) Res.string.routine_in_use else Res.string.routine_off),
                    if (steps == 0) stringResource(Res.string.routine_empty) else pluralStringResource(Res.plurals.routine_steps_count, steps, steps),
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (routine.enabled) Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.padding(Spacing.m))
    }
}

/** The saved routines, and the ways to a new one. */
@Composable
private fun Saved(s: Settings, vm: RoutineViewModel, onBack: () -> Unit, onOpen: (code: String) -> Unit, onPaste: () -> Unit, modifier: Modifier) {
    val notes = LocalOpenNotes.current
    Column(modifier) {
        GroupHeading(stringResource(Res.string.routines_saved), Modifier.padding(bottom = Spacing.xs))
        if (s.savedRoutines.isEmpty()) Quiet(stringResource(Res.string.routines_none), Modifier.padding(vertical = Spacing.s))
        Column(Modifier.bleed(PLACE_INSET)) {
            s.savedRoutines.forEachIndexed { i, saved ->
                if (i > 0) PlaceDivider()
                SavedLine(saved, vm, notes) { onOpen(RoutineCode.write(saved)) }
            }
        }
        val full = s.savedRoutines.size >= Routine.MAX_SAVED
        if (full) {
            Quiet(stringResource(Res.string.routines_full, Routine.MAX_SAVED), Modifier.padding(vertical = Spacing.m))
        }
        SideBySideOrStacked(Modifier.padding(vertical = Spacing.m), fill = false) {
            PaleButton(stringResource(Res.string.routine_new), enabled = !full) {
                vm.use(Routine(), emptySet(), notes)
                onBack()
            }
            PaleButton(stringResource(Res.string.routine_paste), onClick = onPaste)
        }
    }
}

/** The routines that come with the app, for the learner's level. */
@Composable
private fun Ready(s: Settings, onOpen: (code: String) -> Unit, modifier: Modifier) {
    Column(modifier) {
        GroupHeading(stringResource(Res.string.routines_ready, s.startLevel.name), Modifier.padding(bottom = Spacing.xs))
        Column(Modifier.bleed(PLACE_INSET)) {
            ReadyMade.of(s.startLevel).forEachIndexed { i, ready ->
                if (i > 0) PlaceDivider()
                val routine = ready.routine(s.startLevel, fr(stringResource(ready.label)))
                PlanLine(routine, Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button) { onOpen(RoutineCode.write(routine)) }) { Chevron() }
            }
        }
    }
}

private val ReadyMade.label: StringResource
    get() = when (this) {
        ReadyMade.Verbs -> Res.string.routine_ready_verbs
        ReadyMade.Texts -> Res.string.routine_ready_texts
        ReadyMade.GenderAndTopic -> Res.string.routine_ready_gender
        ReadyMade.ExpressionsAndLinking -> Res.string.routine_ready_expressions
    }

/** A saved routine: a tap shows it, and the menu renames or deletes it. */
@Composable
private fun SavedLine(saved: Routine, vm: RoutineViewModel, notes: OpenNotes?, onOpen: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf(false) }
    PlanLine(saved, Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onOpen)) {
        Box {
            val more = stringResource(Res.string.routines_more, saved.name ?: stringResource(Res.string.routines_unnamed))
            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = more) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(Res.string.routine_rename)) }, onClick = {
                    menu = false
                    naming = true
                })
                DropdownMenuItem(text = { Text(stringResource(Res.string.action_delete)) }, onClick = {
                    menu = false
                    vm.delete(saved, notes)
                })
            }
        }
    }
    if (naming) {
        RenameDialog(saved.name.orEmpty(), onDismiss = { naming = false }) { name ->
            naming = false
            vm.rename(saved, name)
        }
    }
}

/** The name of a routine that isn't in use, and its steps in one or two lines. */
@Composable
private fun PlanLine(plan: Routine, modifier: Modifier, end: @Composable () -> Unit) {
    val titles = rememberStepTitles(plan)
    Row(
        modifier.fillMaxWidth().heightIn(min = 68.dp).padding(start = PLACE_INSET, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(plan.name ?: stringResource(Res.string.routines_unnamed), style = MaterialTheme.typography.titleMedium)
            Text(fr(planText(plan, titles)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        // An arrow is centred where the dots of a menu are, so the two lists have the same edge.
        Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) { end() }
    }
}

/** The steps of [plan] in a line, each with its days when they aren't all of them: "Flashcards · Reading (Mon, Wed, Fri)". */
@Composable
private fun planText(plan: Routine, titles: Map<RoutineStep, String>): String = plan.items.map { item ->
    val name = stepName(item.step, titles)
    val title = if (item.kind == RoutineKind.Conjugation && name.detail != null) name.detail else name.title
    val days = if (item.kind.named || plan.daysOf(item) == Routine.ALL_DAYS) null else routineDaysText(plan.daysOf(item))
    if (days == null) title else stringResource(Res.string.routines_step_days, title, days)
}.joinToString(" · ")
