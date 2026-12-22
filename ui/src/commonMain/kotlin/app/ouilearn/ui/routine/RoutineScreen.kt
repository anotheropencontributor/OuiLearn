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

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.GoalProgress
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageRow
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.RowDivider
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SideBySideOrStacked
import app.ouilearn.ui.components.TWO_PANE_WIDTH
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.formatReminderTime
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.platform.DayNameStyle
import app.ouilearn.ui.platform.dayName
import app.ouilearn.ui.platform.weekStart
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.routine_add_step
import app.ouilearn.ui.res.routine_carry_on
import app.ouilearn.ui.res.routine_change
import app.ouilearn.ui.res.routine_confetti
import app.ouilearn.ui.res.routine_days
import app.ouilearn.ui.res.routine_days_hint
import app.ouilearn.ui.res.routine_enabled
import app.ouilearn.ui.res.routine_full
import app.ouilearn.ui.res.routine_go_back
import app.ouilearn.ui.res.routine_go_back_unnamed
import app.ouilearn.ui.res.routine_goal_so_far
import app.ouilearn.ui.res.routine_goals
import app.ouilearn.ui.res.routine_goals_none
import app.ouilearn.ui.res.routine_in_use
import app.ouilearn.ui.res.routine_name
import app.ouilearn.ui.res.routine_named_done
import app.ouilearn.ui.res.routine_off
import app.ouilearn.ui.res.routine_paste
import app.ouilearn.ui.res.routine_reminder
import app.ouilearn.ui.res.routine_reminder_at
import app.ouilearn.ui.res.routine_reminder_days
import app.ouilearn.ui.res.routine_reminder_every
import app.ouilearn.ui.res.routine_reminder_off
import app.ouilearn.ui.res.routine_rename
import app.ouilearn.ui.res.routine_screen_title
import app.ouilearn.ui.res.routine_share
import app.ouilearn.ui.res.routine_steps
import app.ouilearn.ui.res.routine_title
import app.ouilearn.ui.theme.Spacing
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.isoDayNumber
import org.jetbrains.compose.resources.stringResource

/** Where the routine's page leads. */
class RoutineLinks(
    val step: (RoutineStep) -> Unit,
    val add: () -> Unit,
    val part: (RoutinePart) -> Unit,
    val share: () -> Unit,
    val paste: () -> Unit,
)

/**
 * The routine: its name, its steps, its days, the long-term goals, and the reminder. With room for it,
 * the message that shares it stands beside them.
 */
@Composable
fun RoutineScreen(onBack: () -> Unit, open: RoutineLinks) {
    val vm = routineViewModel()
    val settings by vm.settings.collectAsStateWithLifecycle()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val beside = LocalWideLayout.current && maxWidth >= TWO_PANE_WIDTH
        PageColumn(if (beside) WIDEST else ReadableWidth) {
            val snackbar = remember { SnackbarHostState() }
            PageScaffold(
                topBar = {
                    BackBar(stringResource(Res.string.routine_screen_title), onBack) {
                        if (!beside && settings?.routine?.items?.isNotEmpty() == true) {
                            val share = stringResource(Res.string.routine_share)
                            BarButton(share, "square.and.arrow.up", onClick = open.share) {
                                Tip(share) { IconButton(onClick = open.share) { Icon(Icons.Outlined.Share, contentDescription = share) } }
                            }
                        }
                    }
                },
                snackbarHost = { SnackbarHost(snackbar) },
            ) { padding ->
                val s = settings ?: return@PageScaffold
                val scroll = rememberScrollState()
                ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillMaxSize()) {
                    Row(
                        Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xl),
                    ) {
                        RoutineBody(s, vm, open, beside, Modifier.weight(1f))
                        if (beside && s.routine.items.isNotEmpty()) SharePanel(s.routine, snackbar, Modifier.width(SHARE_WIDTH))
                    }
                }
            }
        }
    }
}

private val WIDEST = 1400.dp
private val SHARE_WIDTH = 372.dp

@Composable
private fun RoutineBody(s: Settings, vm: RoutineViewModel, open: RoutineLinks, panels: Boolean, modifier: Modifier) {
    val routine = s.routine.withLinked(s.dailyGoal, s.newPerDay)
    val named = rememberNamed(routine)
    val done by vm.done.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    Column(modifier) {
        InUse(s, vm, open)
        // The steps' names and whether they are done come with the page, rather than changing under the eyes.
        val finished = done ?: return@Column
        val names = named ?: return@Column
        AllDone(s, finished, vm)
        GroupHeading(stringResource(Res.string.routine_steps), Modifier.padding(top = Spacing.xl, bottom = Spacing.xs))
        Column(Modifier.bleed(PLACE_INSET)) {
            routine.items.forEachIndexed { i, item ->
                if (i > 0) PlaceDivider()
                val presses = remember { MutableInteractionSource() }
                StepLine(
                    item.kind.stepIcon,
                    stepName(item.step, names.mapValues { it.value.title }).title,
                    stepDetail(item, names, mine = true, done = item.step in finished && !item.again),
                    Modifier.clip(MaterialTheme.shapes.medium).clickable(presses, LocalIndication.current, role = Role.Button) { open.step(item.step) },
                    days = item.days?.takeIf { !item.kind.named }?.let { stepDays(it) },
                ) { Chevron(presses = presses) }
            }
        }
        if (routine.items.size < Routine.MAX_ITEMS) {
            TextButton(onClick = open.add, shapes = pressShapes(), contentPadding = PaddingValues(horizontal = PLACE_INSET), modifier = Modifier.bleed(PLACE_INSET).padding(vertical = Spacing.xs).heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(24.dp))
                Text(stringResource(Res.string.routine_add_step), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = Spacing.m))
            }
        } else {
            Quiet(stringResource(Res.string.routine_full, Routine.MAX_ITEMS), Modifier.padding(vertical = Spacing.m))
        }

        GroupHeading(stringResource(Res.string.routine_days), Modifier.padding(top = Spacing.l, bottom = Spacing.s))
        DayChips(routine.days) { day ->
            vm.routine { r ->
                val next = if (day in r.days) r.days - day else r.days + day
                if (next.isEmpty()) r else r.copy(days = next)
            }
        }
        Quiet(stringResource(Res.string.routine_days_hint), Modifier.padding(top = Spacing.s, bottom = Spacing.l))

        Parts(s, goals, open.part, panels)
        RowDivider()
        SwitchRow(stringResource(Res.string.routine_enabled), routine.enabled) { on -> vm.routine { it.copy(enabled = on) } }
        SwitchRow(stringResource(Res.string.routine_confetti), routine.confetti) { on -> vm.routine { it.copy(confetti = on) } }
    }
}

/** The name of the routine in use, and **Change**. */
@Composable
private fun InUse(s: Settings, vm: RoutineViewModel, open: RoutineLinks) {
    val scheme = MaterialTheme.colorScheme
    val before = s.savedRoutines.firstOrNull()
    var menu by remember { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf(false) }
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(scheme.primaryContainer, scheme.onPrimaryContainer),
        border = panelOutline(),
    ) {
        Row(Modifier.padding(start = Spacing.l, end = Spacing.xs, top = Spacing.m, bottom = Spacing.m), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.routine.name ?: stringResource(Res.string.routine_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                Text(
                    if (s.routine.enabled) "${stringResource(Res.string.routine_in_use)} · ${stepDays(s.routine.days)}" else stringResource(Res.string.routine_off),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Box {
                TextButton(onClick = { menu = true }, colors = ButtonDefaults.textButtonColors(contentColor = scheme.onPrimaryContainer), modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.routine_change), style = MaterialTheme.typography.titleMedium)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    @Composable
                    fun item(text: String, act: () -> Unit) = DropdownMenuItem(text = { Text(text) }, onClick = { menu = false; act() })
                    item(stringResource(Res.string.routine_rename)) { naming = true }
                    item(stringResource(Res.string.routine_paste), open.paste)
                    if (before != null) {
                        val notes = LocalOpenNotes.current
                        item(goBackText(before)) { vm.goBack(before, notes) }
                    }
                }
            }
        }
    }
    if (naming) {
        RenameDialog(s.routine.name.orEmpty(), onDismiss = { naming = false }) { name ->
            naming = false
            vm.routine { it.copy(name = name) }
        }
    }
}

@Composable
private fun goBackText(before: Routine): String =
    before.name?.let { stringResource(Res.string.routine_go_back, it) } ?: stringResource(Res.string.routine_go_back_unnamed)

@Composable
private fun RenameDialog(name: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var typed by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(name, TextRange(0, name.length))) }
    val focus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.routine_rename)) },
        text = {
            OutlinedTextField(
                value = typed,
                onValueChange = { if (it.text.length <= Routine.MAX_NAME) typed = it },
                label = { Text(stringResource(Res.string.routine_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSave(typed.text) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = { TextButton(onClick = { onSave(typed.text) }) { Text(stringResource(Res.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    )
}

/** Once every lesson and text of the routine is done: back to the one before, or on with what repeats. */
@Composable
private fun AllDone(s: Settings, done: Set<RoutineStep>, vm: RoutineViewModel) {
    val named = s.routine.items.filter { it.kind.named }
    if (named.isEmpty() || named.any { it.again || it.step !in done }) return
    val before = s.savedRoutines.firstOrNull()
    val notes = LocalOpenNotes.current
    val goesOn = named.size < s.routine.items.size
    Panel(Modifier.fillMaxWidth().padding(top = Spacing.m)) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Text(stringResource(Res.string.routine_named_done), style = MaterialTheme.typography.bodyLarge)
            if (before != null || goesOn) {
                SideBySideOrStacked(fill = false) {
                    if (before != null) PaleButton(goBackText(before)) { vm.goBack(before, notes) }
                    if (goesOn) PaleButton(stringResource(Res.string.routine_carry_on)) { vm.carryOn() }
                }
            }
        }
    }
}

/** The goals and the reminder, each a row or, on a wide page, a panel. */
@Composable
private fun Parts(s: Settings, goals: List<GoalProgress>, onOpen: (RoutinePart) -> Unit, panels: Boolean) {
    val goalLines = if (goals.isEmpty()) stringResource(Res.string.routine_goals_none) else goals.map { goalSoFar(it) }.joinToString("\n")
    val times = s.reminderTimes.map { formatReminderTime(it) }.joinToString(", ")
    val reminder = if (s.remindersEnabled) stringResource(Res.string.routine_reminder_at, times) else stringResource(Res.string.routine_reminder)
    val when_ = stringResource(
        when {
            !s.remindersEnabled -> Res.string.routine_reminder_off
            s.routine.enabled && s.routine.remindOnRoutineDaysOnly -> Res.string.routine_reminder_days
            else -> Res.string.routine_reminder_every
        },
    )
    if (panels) {
        Row(Modifier.padding(bottom = Spacing.l).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
            PartPanel(Icons.Outlined.Flag, stringResource(Res.string.routine_goals), goalLines, Modifier.weight(1f).fillMaxHeight()) { onOpen(RoutinePart.Goals) }
            PartPanel(Icons.Outlined.Schedule, reminder, when_, Modifier.weight(1f).fillMaxHeight()) { onOpen(RoutinePart.Reminder) }
        }
    } else {
        RowDivider()
        PageRow(Icons.Outlined.Flag, stringResource(Res.string.routine_goals), onClick = { onOpen(RoutinePart.Goals) }, detail = goalLines)
        RowDivider()
        PageRow(Icons.Outlined.Schedule, reminder, onClick = { onOpen(RoutinePart.Reminder) }, detail = when_)
    }
}

@Composable
private fun PartPanel(icon: ImageVector, title: String, detail: String, modifier: Modifier, onClick: () -> Unit) = Panel(onClick, modifier) {
    Row(Modifier.padding(Spacing.l), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Chevron()
    }
}

@Composable
internal fun goalSoFar(p: GoalProgress): String = stringResource(Res.string.routine_goal_so_far, goalLabel(p.goal.kind), grouped(p.value), grouped(p.goal.target))

/** A pale button of the routine's pages. */
@Composable
internal fun PaleButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    FilledTonalButton(onClick = onClick, enabled = enabled, shapes = pressShapes(), border = if (enabled) panelOutline() else null, modifier = modifier.heightIn(min = 48.dp)) {
        Text(text, textAlign = TextAlign.Center)
    }

@Composable
internal fun Quiet(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayChips(days: Set<Int>, onToggle: (Int) -> Unit) {
    val first = weekStart().isoDayNumber
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        (0 until 7).map { (first - 1 + it) % 7 + 1 }.forEach { iso ->
            val selected = iso in days
            val whole = dayName(DayOfWeek(iso), DayNameStyle.Full)
            ChoiceChip(
                selected = selected,
                // The last day can't be taken off: a routine needs at least one.
                onClick = { if (!selected || days.size > 1) onToggle(iso) },
                label = { Text(dayName(DayOfWeek(iso), DayNameStyle.Short)) },
                modifier = Modifier.semantics { contentDescription = whole },
                tick = true,
            )
        }
    }
}
