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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.LongGoal
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ReminderTimeDialog
import app.ouilearn.ui.components.ReminderTimesRow
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.platform.DayNameStyle
import app.ouilearn.ui.platform.dayName
import app.ouilearn.ui.platform.rememberNotificationPermission
import app.ouilearn.ui.platform.rememberSystemSettings
import app.ouilearn.ui.platform.weekStart
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.action_decrease
import app.ouilearn.ui.res.action_increase
import app.ouilearn.ui.res.action_open_settings
import app.ouilearn.ui.res.reminder_permission_denied
import app.ouilearn.ui.res.routine_add_goal
import app.ouilearn.ui.res.routine_add_item
import app.ouilearn.ui.res.routine_confetti
import app.ouilearn.ui.res.routine_days
import app.ouilearn.ui.res.routine_days_hint
import app.ouilearn.ui.res.routine_enabled
import app.ouilearn.ui.res.routine_goals
import app.ouilearn.ui.res.routine_items
import app.ouilearn.ui.res.routine_linked_hint
import app.ouilearn.ui.res.routine_remind_routine_days
import app.ouilearn.ui.res.routine_reminders
import app.ouilearn.ui.res.routine_remove
import app.ouilearn.ui.res.routine_screen_title
import app.ouilearn.ui.res.settings_reminder_enabled
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.isoDayNumber
import org.jetbrains.compose.resources.stringResource

class RoutineViewModel(private val settingsRepo: SettingsRepository) : ViewModel() {
    val settings: StateFlow<Settings?> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun update(transform: (Settings) -> Settings) = viewModelScope.launch { settingsRepo.update(transform) }

    fun routine(transform: (Routine) -> Routine) = update { it.copy(routine = transform(it.routine)) }

    /** Reviews and new words are the daily goal and new cards a day; the rest live in the routine. */
    fun setTarget(step: RoutineStep, target: Int) = update {
        when (step.kind) {
            RoutineKind.Reviews -> it.copy(dailyGoal = target)
            RoutineKind.NewWords -> it.copy(newPerDay = target)
            else -> it.copy(routine = it.routine.copy(items = it.routine.items.map { item -> if (item.step == step) item.copy(target = target) else item }))
        }
    }
}

/** How a routine item's number moves: its step and its range. */
private data class Steps(val min: Int, val max: Int, val step: Int)

private fun steps(kind: RoutineKind) = when (kind) {
    RoutineKind.Reviews -> Steps(5, 200, 5)
    RoutineKind.NewWords -> Steps(0, 60, 5)
    RoutineKind.LeOuLa, RoutineKind.Conjugation -> Steps(5, 200, 5)
    RoutineKind.Expressions, RoutineKind.Constructions, RoutineKind.LinkingWords -> Steps(5, 100, 5)
    RoutineKind.Topic -> Steps(5, 100, 5)
    RoutineKind.Lessons, RoutineKind.Readings, RoutineKind.Mistakes, RoutineKind.Situations -> Steps(1, 10, 1)
    RoutineKind.NamedLesson, RoutineKind.NamedText -> Steps(1, 1, 1)
}

private fun steps(kind: GoalKind) = when (kind) {
    GoalKind.CardsLearned, GoalKind.WordsKnown -> Steps(100, 20_000, 100)
    GoalKind.StreakDays -> Steps(5, 365, 5)
    GoalKind.Lessons -> Steps(5, 200, 5)
    GoalKind.Readings -> Steps(5, 200, 5)
    GoalKind.Reviews -> Steps(1_000, 200_000, 1_000)
    GoalKind.RoutineDays -> Steps(10, 365, 10)
}

/** The routine's own settings: what to do, on which days, goals, reminders and confetti. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoutineScreen(onBack: () -> Unit) {
    val vm = appViewModel { RoutineViewModel(it.settings) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val system = rememberSystemSettings()
    var editingReminder by rememberSaveable { mutableStateOf<Int?>(null) }
    val permDenied = stringResource(Res.string.reminder_permission_denied)
    val openSettings = stringResource(Res.string.action_open_settings)
    val permission = rememberNotificationPermission { granted ->
        vm.update { it.copy(remindersEnabled = granted) }
        if (!granted) {
            scope.launch {
                if (snackbar.showSnackbar(permDenied, openSettings) == SnackbarResult.ActionPerformed) system.openNotificationSettings()
            }
        }
    }

    PageScaffold(
        topBar = {
            ScreenBar(
                stringResource(Res.string.routine_screen_title),
                onBack = onBack,
            ) { barActions ->
                TopAppBar(
                    title = { BarTitle(stringResource(Res.string.routine_screen_title)) },
                    navigationIcon = {
                        Tip(stringResource(Res.string.action_back)) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                            }
                        }
                    },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val s = settings ?: return@PageScaffold
        val routine = s.routine.withLinked(s.dailyGoal, s.newPerDay)
        val scroll = rememberScrollState()
        ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SwitchRow(stringResource(Res.string.routine_enabled), routine.enabled) { on -> vm.routine { it.copy(enabled = on) } }

                SectionTitle(stringResource(Res.string.routine_days))
                DayChips(routine.days) { day ->
                    vm.routine { r ->
                        val next = if (day in r.days) r.days - day else r.days + day
                        if (next.isEmpty()) r else r.copy(days = next)
                    }
                }
                Hint(stringResource(Res.string.routine_days_hint))

                HorizontalDivider()
                SectionTitle(stringResource(Res.string.routine_items))
                routine.items.forEach { item ->
                    val range = steps(item.kind)
                    StepperRow(
                        label = kindLabel(item.kind),
                        value = item.target,
                        steps = range,
                        onChange = { vm.setTarget(item.step, it) },
                        onRemove = { vm.routine { r -> r.copy(items = r.items.filterNot { it.step == item.step }) } },
                    )
                }
                val missing = RoutineKind.entries.filter { kind -> !kind.needsOf && routine.items.none { it.step == RoutineStep(kind) } }
                if (missing.isNotEmpty() && routine.items.size < Routine.MAX_ITEMS) {
                    AddMenu(stringResource(Res.string.routine_add_item), missing.map { it to kindLabel(it) }) { kind ->
                        vm.routine { r -> r.copy(items = r.items + RoutineItem(kind)) }
                    }
                }
                if (routine.items.any { it.kind.linked }) Hint(stringResource(Res.string.routine_linked_hint))

                HorizontalDivider()
                SectionTitle(stringResource(Res.string.routine_goals))
                routine.goals.forEach { goal ->
                    StepperRow(
                        label = goalLabel(goal.kind),
                        value = goal.target,
                        steps = steps(goal.kind),
                        onChange = { target -> vm.routine { r -> r.copy(goals = r.goals.map { if (it.kind == goal.kind) it.copy(target = target) else it }) } },
                        onRemove = { vm.routine { r -> r.copy(goals = r.goals.filterNot { it.kind == goal.kind }) } },
                    )
                }
                val freeGoals = GoalKind.entries.filter { kind -> kind.offered && routine.goals.none { it.kind == kind } }
                if (freeGoals.isNotEmpty() && routine.goals.size < Routine.MAX_GOALS) {
                    AddMenu(stringResource(Res.string.routine_add_goal), freeGoals.map { it to goalLabel(it) }) { kind ->
                        vm.routine { r -> r.copy(goals = r.goals + LongGoal(kind)) }
                    }
                }

                HorizontalDivider()
                SectionTitle(stringResource(Res.string.routine_reminders))
                SwitchRow(stringResource(Res.string.settings_reminder_enabled), s.remindersEnabled) { on ->
                    if (on && permission.needsAsking()) {
                        permission.ask()
                    } else {
                        vm.update { it.copy(remindersEnabled = on) }
                    }
                }
                if (s.remindersEnabled) {
                    ReminderTimesRow(
                        times = s.reminderTimes,
                        onEdit = { editingReminder = it },
                        onRemove = { idx -> vm.update { cur -> cur.withReminderTimes(cur.reminderTimes.filterIndexed { i, _ -> i != idx }) } },
                        onAdd = { editingReminder = -1 },
                    )
                    SwitchRow(stringResource(Res.string.routine_remind_routine_days), routine.remindOnRoutineDaysOnly) { on ->
                        vm.routine { it.copy(remindOnRoutineDaysOnly = on) }
                    }
                }

                HorizontalDivider()
                SwitchRow(stringResource(Res.string.routine_confetti), routine.confetti) { on -> vm.routine { it.copy(confetti = on) } }
            }
        }
    }

    editingReminder?.let { idx ->
        val times = settings?.reminderTimes ?: listOf(19 * 60)
        val initial = if (idx in times.indices) times[idx] else ((times.lastOrNull() ?: (19 * 60)) + 60) % (24 * 60)
        ReminderTimeDialog(
            initialMinutes = initial,
            onDismiss = { editingReminder = null },
            onSave = { minutes ->
                editingReminder = null
                vm.update { cur ->
                    val updated = if (idx in cur.reminderTimes.indices) cur.reminderTimes.toMutableList().apply { this[idx] = minutes } else cur.reminderTimes + minutes
                    cur.withReminderTimes(updated)
                }
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayChips(days: Set<Int>, onToggle: (Int) -> Unit) {
    val first = weekStart().isoDayNumber
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        (0 until 7).map { (first - 1 + it) % 7 + 1 }.forEach { iso ->
            val selected = iso in days
            FilterChip(
                selected = selected,
                // The last day can't be taken off: a routine needs at least one.
                onClick = { if (!selected || days.size > 1) onToggle(iso) },
                label = { Text(dayName(DayOfWeek(iso), DayNameStyle.Short)) },
                leadingIcon = if (selected) {
                    { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                },
            )
        }
    }
}

@Composable
private fun StepperRow(label: String, value: Int, steps: Steps, onChange: (Int) -> Unit, onRemove: () -> Unit) {
    val dec = "${stringResource(Res.string.action_decrease)}, $label"
    val inc = "${stringResource(Res.string.action_increase)}, $label"
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        IconButton(onClick = { onChange((value - steps.step).coerceAtLeast(steps.min)) }, enabled = value > steps.min) {
            Icon(Icons.Outlined.Remove, contentDescription = dec)
        }
        Text(grouped(value), style = MaterialTheme.typography.titleSmall)
        IconButton(onClick = { onChange((value + steps.step).coerceAtMost(steps.max)) }, enabled = value < steps.max) {
            Icon(Icons.Outlined.Add, contentDescription = inc)
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.routine_remove, label))
        }
    }
}

@Composable
private fun <T> AddMenu(label: String, options: List<Pair<T, String>>, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, shapes = pressShapes()) {
            Icon(Icons.Outlined.Add, contentDescription = null)
            Text(label, Modifier.padding(start = 8.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = {
                    open = false
                    onPick(value)
                })
            }
        }
    }
}
