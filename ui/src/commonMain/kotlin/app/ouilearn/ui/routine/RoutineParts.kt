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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.LongGoal
import app.ouilearn.core.routine.Routine
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.MessageHost
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ReminderTimeDialog
import app.ouilearn.ui.components.ReminderTimesRow
import app.ouilearn.ui.components.RowDivider
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.TonalIconButton
import app.ouilearn.ui.components.fillPage
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pastEnd
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.showNow
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.platform.rememberNotificationPermission
import app.ouilearn.ui.platform.rememberSystemSettings
import app.ouilearn.ui.platform.screenReaderOn
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_decrease
import app.ouilearn.ui.res.action_increase
import app.ouilearn.ui.res.action_open_settings
import app.ouilearn.ui.res.action_undo
import app.ouilearn.ui.res.progress_share
import app.ouilearn.ui.res.reminder_permission_denied
import app.ouilearn.ui.res.routine_add_goal
import app.ouilearn.ui.res.routine_goal_reached
import app.ouilearn.ui.res.routine_goal_removed
import app.ouilearn.ui.res.routine_goals
import app.ouilearn.ui.res.routine_goals_hint
import app.ouilearn.ui.res.routine_remind_routine_days
import app.ouilearn.ui.res.routine_reminders
import app.ouilearn.ui.res.routine_remove
import app.ouilearn.ui.res.settings_reminder_enabled
import app.ouilearn.ui.settings.RemindersOff
import app.ouilearn.ui.settings.reminderHelp
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** What the routine keeps on a page of its own. */
enum class RoutinePart { Goals, Reminder }

@Composable
fun RoutinePartScreen(part: RoutinePart, onBack: () -> Unit) {
    val vm = routineViewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val title = when (part) {
        RoutinePart.Goals -> Res.string.routine_goals
        RoutinePart.Reminder -> Res.string.routine_reminders
    }
    PageScaffold(topBar = { BackBar(stringResource(title), onBack) }, snackbarHost = { MessageHost(snackbar) }) { padding ->
        val s = settings ?: return@PageScaffold
        val scroll = rememberScrollState()
        ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillPage()) {
            Column(Modifier.fillPage().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl)) {
                when (part) {
                    RoutinePart.Goals -> Goals(s.routine, vm, snackbar)
                    RoutinePart.Reminder -> Reminder(s, vm, snackbar)
                }
            }
        }
    }
}

@Composable
private fun Goals(routine: Routine, vm: RoutineViewModel, snackbar: SnackbarHostState) {
    val progress by vm.goals.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val removed = stringResource(Res.string.routine_goal_removed)
    val undo = stringResource(Res.string.action_undo)
    val saidFor = if (screenReaderOn()) SnackbarDuration.Indefinite else SnackbarDuration.Long
    Quiet(stringResource(Res.string.routine_goals_hint), Modifier.padding(bottom = Spacing.s))
    routine.goals.forEachIndexed { i, goal ->
        if (i > 0) RowDivider()
        val label = goalLabel(goal.kind)
        val by = stepper(goal.kind)
        val so = progress.firstOrNull { it.goal.kind == goal.kind }
        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                // An empty line keeps the place of the count, which takes a moment.
                Amount(label, if (so == null) "" else so.let { if (it.complete) stringResource(Res.string.routine_goal_reached) else stringResource(Res.string.progress_share, grouped(it.value), grouped(goal.target)) }, goal.target, by, least = GOAL_ROOM) { up -> vm.nudge(goal.kind, up) }
            }
            val remove = stringResource(Res.string.routine_remove, label)
            Tip(remove) {
                // The cross, and not its button's edge, stands in line with the divider's end.
                IconButton(onClick = {
                    val putBack = vm.removeGoal(goal)
                    scope.launch { if (snackbar.showNow(removed, undo, duration = saidFor) == SnackbarResult.ActionPerformed) putBack() }
                }, modifier = Modifier.pastEnd(Spacing.m)) {
                    Icon(Icons.Outlined.Close, contentDescription = remove)
                }
            }
        }
    }
    val free = GoalKind.entries.filter { kind -> kind.offered && routine.goals.none { it.kind == kind } }
    if (free.isEmpty() || routine.goals.size >= Routine.MAX_GOALS) return
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(top = Spacing.m)) {
        FilledTonalButton(onClick = { open = true }, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(stringResource(Res.string.routine_add_goal), Modifier.padding(start = Spacing.s))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            free.forEach { kind ->
                DropdownMenuItem(text = { Text(goalLabel(kind)) }, onClick = {
                    open = false
                    vm.routine { r -> if (r.goals.any { it.kind == kind }) r else r.copy(goals = r.goals + LongGoal(kind)) }
                })
            }
        }
    }
}

/**
 * A number to change with − and +, with what it counts and a line about it. In a narrow column or at
 * large text sizes the buttons go under the words, and also where the words would have less than
 * [least], so that the rows of a list are laid out alike.
 */
@Composable
internal fun Amount(label: String, line: String?, value: Int, by: Stepper, least: Dp = 0.dp, onNudge: (up: Boolean) -> Unit) {
    val less = "${stringResource(Res.string.action_decrease)}, $label"
    val more = "${stringResource(Res.string.action_increase)}, $label"
    val buttons = @Composable {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TonalIconButton(onClick = { onNudge(false) }, enabled = value > by.min) { Icon(Icons.Outlined.Remove, contentDescription = less) }
            Text(
                grouped(value),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 84.dp).padding(horizontal = Spacing.s).semantics { liveRegion = LiveRegionMode.Polite },
            )
            TonalIconButton(onClick = { onNudge(true) }, enabled = value < by.max) { Icon(Icons.Outlined.Add, contentDescription = more) }
        }
    }
    EndOrUnder(end = buttons, modifier = Modifier.fillMaxWidth(), reach = BUTTON_EDGE) {
        Column(Modifier.widthIn(min = least)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            if (line != null) Quiet(line)
        }
    }
}

/** A round button of 40 dp stands this far inside its touch area. */
private val BUTTON_EDGE = 4.dp

/** The room for the name of a goal, which is a few words long. */
private val GOAL_ROOM = 160.dp

@Composable
private fun Reminder(s: Settings, vm: RoutineViewModel, snackbar: SnackbarHostState) {
    val scope = rememberCoroutineScope()
    val system = rememberSystemSettings()
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    val denied = stringResource(Res.string.reminder_permission_denied)
    val openSettings = stringResource(Res.string.action_open_settings)
    val saidFor = if (screenReaderOn()) SnackbarDuration.Indefinite else SnackbarDuration.Long
    val permission = rememberNotificationPermission { granted ->
        vm.update { it.copy(remindersEnabled = granted) }
        if (!granted) {
            scope.launch { if (snackbar.showNow(denied, openSettings, duration = saidFor) == SnackbarResult.ActionPerformed) system.openNotificationSettings() }
        }
    }
    SwitchRow(stringResource(Res.string.settings_reminder_enabled), s.remindersEnabled, line = reminderHelp(s.routine.enabled)) { on ->
        if (on && permission.needsAsking()) permission.ask() else vm.update { it.copy(remindersEnabled = on) }
    }
    if (s.remindersEnabled) {
        RemindersOff(permission, system, PaddingValues(vertical = Spacing.s))
        ReminderTimesRow(
            times = s.reminderTimes,
            onEdit = { editing = it },
            onRemove = { i -> vm.update { now -> now.withReminderTimes(now.reminderTimes.filterIndexed { at, _ -> at != i }) } },
            onAdd = { editing = -1 },
            modifier = Modifier.padding(top = Spacing.s),
        )
        // Without a routine to go by, the reminders come every day.
        if (s.routine.enabled) SwitchRow(stringResource(Res.string.routine_remind_routine_days), s.routine.remindOnRoutineDaysOnly) { on -> vm.routine { it.copy(remindOnRoutineDaysOnly = on) } }
    }
    editing?.let { i ->
        ReminderTimeDialog(
            initialMinutes = s.reminderTimes.getOrNull(i) ?: ((s.reminderTimes.last() + 60) % (24 * 60)),
            onDismiss = { editing = null },
            onSave = { minutes ->
                editing = null
                vm.update { now -> now.withReminderTimes(if (i in now.reminderTimes.indices) now.reminderTimes.toMutableList().apply { this[i] = minutes } else now.reminderTimes + minutes) }
            },
        )
    }
}
