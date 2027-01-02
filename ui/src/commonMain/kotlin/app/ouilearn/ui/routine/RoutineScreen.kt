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
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.GoalProgress
import app.ouilearn.core.routine.LongGoal
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.data.KeptCourse
import app.ouilearn.data.Settings
import app.ouilearn.data.usedAs
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.CHIP_GAP
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ChipRows
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.ClosesSide
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.ComingBar
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.MenuItem
import app.ouilearn.ui.components.MessageHost
import app.ouilearn.ui.components.MoreButton
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageRow
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PanelButtons
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.RowDivider
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SideSteps
import app.ouilearn.ui.components.TWO_PANE_WIDTH
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.TitledMargins
import app.ouilearn.ui.components.arrowsMove
import app.ouilearn.ui.components.balancedLines
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.fadingEnds
import app.ouilearn.ui.components.fillPage
import app.ouilearn.ui.components.formatReminderTime
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.keepsTyped
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.middleDrop
import app.ouilearn.ui.components.onOneLine
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberFoldColumns
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.platform.rememberNotificationPermission
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.reminder_permission_denied
import app.ouilearn.ui.res.routine_add_step
import app.ouilearn.ui.res.routine_carry_on
import app.ouilearn.ui.res.routine_change
import app.ouilearn.ui.res.routine_change_to
import app.ouilearn.ui.res.routine_change_to_unnamed
import app.ouilearn.ui.res.routine_days
import app.ouilearn.ui.res.routine_days_named
import app.ouilearn.ui.res.routine_empty
import app.ouilearn.ui.res.routine_empty_help
import app.ouilearn.ui.res.routine_enabled
import app.ouilearn.ui.res.routine_enabled_help
import app.ouilearn.ui.res.routine_full
import app.ouilearn.ui.res.routine_goal_so_far
import app.ouilearn.ui.res.routine_goals
import app.ouilearn.ui.res.routine_goals_none
import app.ouilearn.ui.res.routine_more_saved
import app.ouilearn.ui.res.routine_name
import app.ouilearn.ui.res.routine_named_done
import app.ouilearn.ui.res.routine_named_done_week
import app.ouilearn.ui.res.routine_off
import app.ouilearn.ui.res.routine_paste
import app.ouilearn.ui.res.routine_pause
import app.ouilearn.ui.res.routine_reminder_at
import app.ouilearn.ui.res.routine_reminder_days
import app.ouilearn.ui.res.routine_reminder_every
import app.ouilearn.ui.res.routine_reminder_off
import app.ouilearn.ui.res.routine_reminders
import app.ouilearn.ui.res.routine_rename
import app.ouilearn.ui.res.routine_screen_title
import app.ouilearn.ui.res.routine_share
import app.ouilearn.ui.res.routine_steps
import app.ouilearn.ui.res.routine_use_week
import app.ouilearn.ui.res.routine_week
import app.ouilearn.ui.res.routine_week_started
import app.ouilearn.ui.res.routines_active
import app.ouilearn.ui.res.routines_also
import app.ouilearn.ui.res.routines_also_own
import app.ouilearn.ui.res.routines_and
import app.ouilearn.ui.res.routines_and_last
import app.ouilearn.ui.res.routines_enabled
import app.ouilearn.ui.res.routines_for_all
import app.ouilearn.ui.settings.isOffNow
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Where the routine's page leads. */
data class RoutineLinks(
    /** A step, and the number of the routine in use that it is in. */
    val step: (RoutineStep, Int?) -> Unit,
    val add: (Int?) -> Unit,
    val part: (RoutinePart) -> Unit,
    val share: (Int?) -> Unit,
    val paste: () -> Unit,
    val all: () -> Unit,
    /** The routine in weeks with this ID, which the one in use is a week of. */
    val course: (String) -> Unit,
    /** The lesson or text that a step asks for. */
    val named: (RoutineStep) -> Unit,
)

/**
 * The routine: its name, its steps with their days, the long-term goals, and the reminder. A wide page
 * has a step beside them, and with none open the message that shares the
 * routine. A tablet held upright has the message under them. Of several routines in use it shows the one with
 * the [number] first, and the others can be chosen over it.
 */
@Composable
fun RoutineScreen(onBack: () -> Unit, open: RoutineLinks, number: Int? = null) = RoutineScreen(onBack, open, rememberOpenStep(number, null))

@Composable
private fun RoutineScreen(onBack: () -> Unit, open: RoutineLinks, at: OpenStep) {
    val own by routineViewModel().own.collectAsStateWithLifecycle()
    // One that was paused meanwhile leaves the page to the first.
    val shown = at.numberIn(own)
    val vm = routineViewModel(beside = shown)
    val settings by vm.settings.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    ComeInWith(ready = settings != null && done != null)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val beside = LocalWideLayout.current && maxWidth >= TWO_PANE_WIDTH
        val under = !beside && LocalWideLayout.current && maxHeight > maxWidth
        val opened = at.step?.takeIf { beside && settings?.routine?.items.orEmpty().any { item -> item.step == it } }
        val choosing = at.picking && opened != null
        SideSteps(if (choosing) 1 else 0, choosing to opened, "routine") { _, (picking, step) ->
            if (picking && step != null) {
                PageColumn(ReadableWidth) { ReplaceStepPage(step, vm, onBack = { at.picking = false }, at::replace) }
                return@SideSteps
            }
            ClosesSide(open = step != null) { at.key = null }
            PageColumn(if (beside) WIDEST else ReadableWidth) {
                val snackbar = remember { SnackbarHostState() }
                PageScaffold(
                    topBar = {
                        BackBar(stringResource(Res.string.routine_screen_title), onBack) {
                            if ((if (beside) step != null else !under) && settings?.routine?.items?.isNotEmpty() == true) {
                                val share = stringResource(Res.string.routine_share)
                                BarButton(share, "square.and.arrow.up", onClick = { open.share(shown) }) {
                                    Tip(share) { IconButton(onClick = { open.share(shown) }) { Icon(Icons.Outlined.Share, contentDescription = share) } }
                                }
                            }
                            settings?.let { RoutineMenu(it, vm, open.paste, several = own?.besideRoutines.orEmpty().isNotEmpty()) { at.key = null } }
                        }
                    },
                    snackbarHost = { MessageHost(snackbar) },
                ) { padding ->
                    val s = settings ?: return@PageScaffold
                    val shares = s.routine.items.isNotEmpty()
                    val sides = rememberFoldColumns(0.dp)
                    Row(Modifier.padding(padding).fillMaxSize().then(sides.modifier), horizontalArrangement = Arrangement.spacedBy(if (beside) sides.gap else 0.dp)) {
                        Scrolling(Modifier.weight(if (beside) sides.first else 1f).fillMaxHeight()) {
                            RoutineBody(s, vm, if (beside) open.copy(step = { pressed, _ -> at.key = pressed.key }) else open, panels = beside, shown = step, onChoose = {
                                at.number = it
                                at.called = null
                                at.asks = null
                                at.key = null
                            }) {
                                if (under && shares) SharePanel(s.routine, snackbar, Modifier.fillMaxWidth().padding(top = Spacing.l))
                            }
                        }
                        if (beside) {
                            // Each side scrolls by itself, so a step from the end of a long routine opens in sight.
                            Scrolling((if (sides.meetAtFold) Modifier.weight(sides.second) else Modifier.width(SIDE_WIDTH)).fillMaxHeight(), start = 0.dp) {
                                if (step == null) SharePanel(s.routine, snackbar, Modifier.fillMaxWidth())
                                else key(step.key) { StepPanel(s, step, vm, open.named, onPick = { at.picking = true }, onClose = { at.key = null }) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A step's own page, or the routine with that step beside it where there is room. One that was closed or taken out there leaves the routine. */
@Composable
fun RoutineStepPage(step: RoutineStep, number: Int?, onBack: () -> Unit, open: RoutineLinks) {
    val at = rememberOpenStep(number, step.key)
    val own by routineViewModel().own.collectAsStateWithLifecycle()
    val shown = at.numberIn(own)
    val paused = own?.let { now -> now.usedAs(at.number) == null && now.routinesInUse.none { it.name.orEmpty() == at.called } } == true
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (LocalWideLayout.current && maxWidth >= TWO_PANE_WIDTH || at.step == null || paused) RoutineScreen(onBack, open, at)
        else PageColumn(ReadableWidth) { RoutineStepScreen(at, onBack, beside = shown, onOpen = open.named) }
    }
}

/**
 * The number that the open routine has in [own] by now, or null for the first. Putting one first gives it and the
 * one before it each other's numbers, so the page goes by the name too, and by the steps once it was renamed.
 */
@Composable
private fun OpenStep.numberIn(own: Settings?): Int? {
    val shown = if (own == null) number else own.numberNow(number, called, asks)
    SideEffect {
        if (own == null) return@SideEffect
        val there = own.usedAs(shown) ?: return@SideEffect
        // A paused one keeps its place here, for when it is taken back.
        if (shown != number && own.usedAs(number) != null) number = shown
        if (called == null || (shown != null && shown == number) || there.name.orEmpty() == called || there.stepKeys() == asks) {
            called = there.name.orEmpty()
            asks = there.stepKeys()
        }
    }
    return shown
}

/** The number now of the routine that was [called] so, asked for these steps ([asks]), and had the number [before], or null for the first. */
private fun Settings.numberNow(before: Int?, called: String?, asks: String?): Int? {
    val there = before.takeIf { usedAs(it) != null }
    if (called == null) return there
    val alike = routinesInUse.filter { it.name.orEmpty() == called }.ifEmpty { routinesInUse.filter { it.stepKeys() == asks } }
    val same = alike.singleOrNull() ?: alike.firstOrNull { it.beside == before && it.stepKeys() == asks } ?: alike.firstOrNull { it.stepKeys() == asks } ?: return there
    return same.beside
}

private fun Routine.stepKeys(): String = items.joinToString(" ") { it.step.key }

/** A column that scrolls by itself, with the hint that it goes on. */
@Composable
internal fun Scrolling(modifier: Modifier, start: Dp = Spacing.l, scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = modifier) {
        Column(Modifier.fillPage().verticalScroll(scroll).padding(start = start, end = Spacing.l, top = Spacing.s, bottom = Spacing.xl), content = content)
    }
}

internal val WIDEST = 1400.dp
internal val SIDE_WIDTH = 388.dp

/** Room for seven days beside the name of a step and what it asks for. */
private val DAYS_IN_LIST = 640.dp

@Composable
private fun RoutineBody(s: Settings, vm: RoutineViewModel, open: RoutineLinks, panels: Boolean, shown: RoutineStep?, onChoose: (Int?) -> Unit, foot: @Composable () -> Unit) {
    val routine = s.routine.withLinked(s.dailyGoal, s.newPerDay)
    val named = rememberNamed(routine)
    val done by vm.done.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val courses by vm.courses.collectAsStateWithLifecycle()
    val own by vm.own.collectAsStateWithLifecycle()
    val inUse = own?.routinesInUse.orEmpty()
    val several = inUse.size > 1
    Column {
        InUse(s, routineName(s.routine, inUse), several, open.all)
        if (several) RoutineChips(inUse, vm.beside, onChoose)
        // The steps' names and whether they are done come with the page, rather than changing under the eyes.
        val finished = done ?: return@Column ComingBar(Modifier.padding(vertical = Spacing.l))
        val names = named ?: return@Column ComingBar(Modifier.padding(vertical = Spacing.l))
        val week = weekInUse(s, courses.orEmpty(), today?.today)
        if (!AllDone(s, finished, week, vm)) week?.started?.let { WeekStarted(s, week.kept, it, vm) }
        if (week != null) {
            PageRow(Icons.Outlined.CalendarMonth, weekTitle(week.week), onClick = { open.course(week.kept.id) }, Modifier.padding(top = Spacing.m), detail = courseText(week.kept.course, today?.today))
        }
        GroupHeading(stringResource(Res.string.routine_steps), Modifier.padding(top = Spacing.xl, bottom = Spacing.xs))
        if (routine.items.isEmpty()) {
            Text(stringResource(Res.string.routine_empty), style = MaterialTheme.typography.bodyLarge)
            Quiet(stringResource(Res.string.routine_empty_help), Modifier.padding(top = 2.dp, bottom = Spacing.xs))
        }
        BoxWithConstraints(Modifier.bleed(PLACE_INSET)) {
            val daysInList = maxWidth >= DAYS_IN_LIST
            Column {
                routine.items.forEachIndexed { i, item ->
                    if (i > 0) PlaceDivider()
                    val presses = remember { MutableInteractionSource() }
                    val isDone = item.step in finished && !item.again
                    // The day of a lesson or text says nothing any more once it has come.
                    val first = today?.let { item.waitsFor(it.today, routine.course != null) }?.takeUnless { isDone }
                    StepLine(
                        item.kind.stepIcon,
                        stepName(item.step, names.mapValues { it.value.title }).shown(),
                        listOfNotNull(stepDetail(item, names, mine = true, done = isDone), alsoIn(item.step, inUse, vm.beside)).joinToString(" · "),
                        Modifier.clip(MaterialTheme.shapes.medium)
                            .background(if (item.step == shown) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                            .clickable(presses, LocalIndication.current, role = Role.Button) { open.step(item.step, vm.beside) }
                            .semantics { if (shown != null) selected = item.step == shown },
                        days = if (daysInList) null else if (item.kind.named) first?.let { fromDay(it) } else stepDays(routine.daysOf(item)),
                    ) {
                        if (daysInList && !item.kind.named) {
                            DayButtons(routine.daysOf(item)) { vm.toggleDay(item.step, it) }
                        } else if (daysInList && !isDone) {
                            FirstDayMenu(first) { vm.startOn(item.step, it) }
                        }
                        Chevron(presses = presses)
                    }
                }
            }
        }
        AddStep(routine) { open.add(vm.beside) }

        // Lessons and texts have no days that repeat, so a routine of nothing else has its own, for the reminder.
        if (routine.items.isNotEmpty() && routine.items.all { it.kind.named }) {
            GroupHeading(stringResource(Res.string.routine_days), Modifier.padding(top = Spacing.l, bottom = Spacing.xs))
            DayButtons(routine.days, Modifier.bleed(DAY_INSET), fill = true) { day -> vm.routine { it.copy(days = it.days.toggled(day)) } }
            Quiet(stringResource(Res.string.routine_days_named), Modifier.padding(top = Spacing.xs, bottom = Spacing.l))
        }

        if (several) GroupHeading(stringResource(Res.string.routines_for_all), Modifier.padding(top = Spacing.l, bottom = Spacing.xs))
        Parts(s, goals, open.part, panels)
        RowDivider()
        SwitchRow(stringResource(if (several) Res.string.routines_enabled else Res.string.routine_enabled), routine.enabled, line = stringResource(Res.string.routine_enabled_help)) { on -> vm.routine { it.copy(enabled = on) } }
        foot()
    }
}

/** The routines in use, to choose which one the page shows. With touch they are one row that a finger moves, so that five take no more room than two. In large text, and with a mouse, they take the lines they need. */
@Composable
private fun RoutineChips(inUse: List<Routine>, shown: Int?, onChoose: (Int?) -> Unit) {
    val names = inUse.map { routineName(it, inUse) }
    val wide = LocalWideLayout.current
    val within = Modifier.padding(top = Spacing.m)
    val chip = @Composable { at: Int, modifier: Modifier, lines: Int ->
        // Two lines would touch the edges of the chip.
        val over = if (lines > 1) 4.dp else 0.dp
        ChoiceChip(inUse[at].beside == shown, { onChoose(inUse[at].beside) }, { Text(names[at], Modifier.padding(vertical = over), maxLines = lines, overflow = TextOverflow.Ellipsis) }, modifier, tick = wide, over = over)
    }
    if (wide || largeText()) ChipRows(within) { names.indices.forEach { chip(it, Modifier, 2) } }
    else if (pointsWithMouse()) ChipRows(within) { names.indices.forEach { chip(it, Modifier.widthIn(max = CHIP_WIDEST), 1) } }
    else {
        val at = inUse.indexOfFirst { it.beside == shown }.coerceAtLeast(0)
        val row = rememberLazyListState(at)
        val animate = LocalAnimations.current
        LaunchedEffect(at) {
            val seen = row.layoutInfo
            val whole = seen.visibleItemsInfo.any { it.index == at && it.offset >= 0 && it.offset + it.size <= seen.viewportEndOffset - seen.afterContentPadding }
            if (!whole) { if (animate) row.animateScrollToItem(at) else row.scrollToItem(at) }
        }
        LazyRow(within.bleed(Spacing.l).fillMaxWidth().fadingEnds(row), row, contentPadding = PaddingValues(horizontal = Spacing.l), horizontalArrangement = Arrangement.spacedBy(CHIP_GAP)) {
            items(names.size) { chip(it, Modifier.widthIn(max = CHIP_WIDEST), 1) }
        }
    }
}

/** A longer name is cut short. The panel over the chips has all of it. */
private val CHIP_WIDEST = 220.dp

/** Which of the routines [inUse] besides the one [shown] ask for [step] too, so that it is clear why a step is done already. */
@Composable
private fun alsoIn(step: RoutineStep, inUse: List<Routine>, shown: Int?): String? {
    // Every routine has the same daily goal, so it says nothing about flashcards.
    if (step.kind.linked) return null
    val own = stringResource(Res.string.routines_also_own).takeIf { inUse.count { it.name == null } == 1 }
    val names = inUse.filter { it.beside != shown && it.items.any { item -> item.step == step } }.map { one -> own.takeIf { one.name == null } ?: routineName(one, inUse) }
    if (names.isEmpty()) return null
    val said = when (names.size) {
        1 -> names.single()
        2 -> stringResource(Res.string.routines_and, names[0], names[1])
        else -> stringResource(Res.string.routines_and_last, names.dropLast(1).joinToString(", "), names.last())
    }
    return stringResource(Res.string.routines_also, said)
}

/** **Add a step**, under the steps of [routine], or that it has as many as it can. */
@Composable
internal fun AddStep(routine: Routine, onAdd: () -> Unit) {
    if (routine.items.size < Routine.MAX_ITEMS) AddRow(stringResource(Res.string.routine_add_step), onAdd)
    else Quiet(stringResource(Res.string.routine_full, Routine.MAX_ITEMS), Modifier.padding(vertical = Spacing.m))
}

/** The last row of a list, which adds one more to it. */
@Composable
internal fun AddRow(label: String, onAdd: () -> Unit) {
    TextButton(onClick = onAdd, shapes = pressShapes(), contentPadding = PaddingValues(horizontal = PLACE_INSET), modifier = Modifier.bleed(PLACE_INSET).padding(vertical = Spacing.xs).heightIn(min = 48.dp)) {
        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(24.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = Spacing.m))
    }
}

/** The [name] of the routine in use, and **Change**, which leads to the others. With [several], it heads their names, and has the whole name of the one shown. */
@Composable
private fun InUse(s: Settings, name: String, several: Boolean, onChange: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val saved = s.savedRoutines.size
    InUsePanel {
        EndOrUnder(
            end = {
                TextButton(onClick = onChange, colors = ButtonDefaults.textButtonColors(contentColor = scheme.onPrimaryContainer), modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.routine_change), style = MaterialTheme.typography.titleMedium)
                }
            },
            modifier = Modifier.padding(end = CHANGE_SIDE),
            gap = 0.dp,
            reach = CHANGE_SIDE,
            lower = IN_USE_MARGINS.middleDrop,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (several) stringResource(Res.string.routines_active) else name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                // The page is about the one in use, so only one that is turned off says so.
                val line = listOfNotNull(
                    if (several) name else null,
                    s.routine.week?.let { stringResource(Res.string.routine_week, it) },
                    if (s.routine.enabled) null else stringResource(Res.string.routine_off),
                    if (saved > 0) pluralStringResource(Res.plurals.routine_more_saved, saved, saved) else null,
                ).joinToString(" · ")
                if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** The room at each side of the word **Change**, which stands level with the words of the panel when it is under them. */
private val CHANGE_SIDE = 12.dp

internal val IN_USE_MARGINS = PaddingValues(start = Spacing.l, end = Spacing.xs, top = 10.dp, bottom = 14.dp)

/** The blue panel of the routine in use. */
@Composable
internal fun InUsePanel(content: @Composable RowScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(scheme.primaryContainer, scheme.onPrimaryContainer),
        border = panelOutline(),
    ) {
        Row(Modifier.padding(IN_USE_MARGINS), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

/** **Rename**, **Pause** for one of [several] in use, and **Paste a routine**, in the bar. */
@Composable
private fun RoutineMenu(s: Settings, vm: RoutineViewModel, onPaste: () -> Unit, several: Boolean, onPause: () -> Unit) {
    val notes = LocalOpenNotes.current
    val courses by vm.courses.collectAsStateWithLifecycle()
    var naming by rememberSaveable { mutableStateOf(false) }
    MoreButton(
        listOfNotNull(
            MenuItem(stringResource(Res.string.routine_rename), "pencil") { naming = true },
            if (several) MenuItem(stringResource(Res.string.routine_pause), "pause") {
                onPause()
                vm.pause(s.routine, notes)
            } else null,
            MenuItem(stringResource(Res.string.routine_paste), "doc.on.clipboard", onPaste),
        ),
    )
    if (naming) {
        // A week has the name of its whole routine, which the next one brings along.
        val kept = courses?.firstOrNull { it.id == s.routine.course }
        RenameDialog(s.routine.name.orEmpty(), onDismiss = { naming = false }) { name ->
            naming = false
            if (kept != null) vm.renameCourse(kept.id, name) else vm.routine { it.copy(name = name) }
        }
    }
}

@Composable
private fun changeToText(saved: Routine): String =
    saved.name?.let { stringResource(Res.string.routine_change_to, fr(it)) } ?: stringResource(Res.string.routine_change_to_unnamed)

@Composable
internal fun RenameDialog(
    name: String,
    onDismiss: () -> Unit,
    title: String = stringResource(Res.string.routine_rename),
    label: String = stringResource(Res.string.routine_name),
    onSave: (String) -> Unit,
) {
    var typed by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(name, TextRange(0, name.length))) }
    val focus = remember { FocusRequester() }
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = onDismiss,
        properties = keepsTyped(typed.text != name),
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = typed,
                onValueChange = { if (it.text.length <= Routine.MAX_NAME) typed = it.onOneLine() },
                label = { Text(label) },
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

/** The [week] that the routine in use is, of the one in weeks it comes from, with the [next] one, which has [started] when its dates say so. */
private class WeekInUse(val kept: KeptCourse, val week: CourseWeek, val next: CourseWeek?, val started: CourseWeek?)

private fun weekInUse(s: Settings, courses: List<KeptCourse>, today: Long?): WeekInUse? {
    val kept = courses.firstOrNull { it.id == s.routine.course } ?: return null
    val week = s.routine.week?.let(kept.course::week) ?: return null
    if (today == null || !s.routine.enabled) return WeekInUse(kept, week, null, null)
    return WeekInUse(kept, week, kept.course.next(today, week.number)?.takeIf { it in kept.course.after(week.number) }, kept.course.started(today, week.number))
}

@Composable
private fun UseNextWeek(s: Settings, kept: KeptCourse, week: CourseWeek, vm: RoutineViewModel) {
    val notes = LocalOpenNotes.current
    val courses = vm.courses.collectAsStateWithLifecycle().value.orEmpty()
    val own = vm.own.collectAsStateWithLifecycle().value ?: s
    PaleButton(stringResource(Res.string.routine_use_week, week.number), enabled = courses.haveRoom(own, week.toUse(kept.course.name, kept.id), beside = false)) { vm.useWeek(kept, week, notes) }
}

/** That a new week has begun, with the button to use it. Nothing changes by itself. */
@Composable
private fun WeekStarted(s: Settings, kept: KeptCourse, week: CourseWeek, vm: RoutineViewModel) {
    Panel(Modifier.fillMaxWidth().padding(top = Spacing.m)) {
        Column(Modifier.padding(TitledMargins), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(Res.string.routine_week_started, week.number), style = MaterialTheme.typography.titleMedium)
                week.about?.let { Quiet(fr(it)) }
            }
            PanelButtons { UseNextWeek(s, kept, week, vm) }
        }
    }
}

/**
 * Once every lesson and text of the routine is done: over to its next [week] or the first saved one, or on
 * with what repeats. While a later week is still to come there is nothing to choose. Returns whether it shows.
 */
@Composable
private fun AllDone(s: Settings, done: Set<RoutineStep>, week: WeekInUse?, vm: RoutineViewModel): Boolean {
    val named = s.routine.items.filter { it.kind.named }
    if (named.isEmpty() || named.any { it.again || it.step !in done }) return false
    val after = week?.next
    if (week != null && after == null && week.kept.course.after(week.week.number).isNotEmpty()) return false
    val next = s.savedRoutines.firstOrNull().takeIf { week == null }
    val notes = LocalOpenNotes.current
    val goesOn = named.size < s.routine.items.size
    val at = vm.own.collectAsStateWithLifecycle().value?.routinesInUse.orEmpty().indexOfFirst { it.beside == vm.beside }.coerceAtLeast(0)
    Panel(Modifier.fillMaxWidth().padding(top = Spacing.m)) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Text(stringResource(if (after == null) Res.string.routine_named_done else Res.string.routine_named_done_week), style = MaterialTheme.typography.bodyLarge)
            if (after != null || next != null || goesOn) {
                PanelButtons(equal = true) {
                    if (after != null) UseNextWeek(s, week.kept, after, vm)
                    if (next != null) PaleButton(changeToText(next)) { vm.use(next, emptySet(), notes, at = at) }
                    if (goesOn) PaleButton(stringResource(Res.string.routine_carry_on)) { vm.carryOn(notes) }
                }
            }
        }
    }
    return true
}

/** The goals and the reminder, each a row or, on a wide page, a panel. */
@Composable
private fun Parts(s: Settings, goals: List<GoalProgress>, onOpen: (RoutinePart) -> Unit, panels: Boolean) {
    val goalLines = when {
        s.routine.goals.isEmpty() -> stringResource(Res.string.routine_goals_none)
        // Counting how far they are takes a moment, and the page keeps its lines meanwhile.
        else -> s.routine.goals.map { goal -> goals.firstOrNull { it.goal.kind == goal.kind }?.let { goalSoFar(it) } ?: goalLine(goal, "…") }.joinToString("\n")
    }
    val times = s.reminderTimes.map { formatReminderTime(it) }.joinToString(", ")
    val reminder = if (s.remindersEnabled) stringResource(Res.string.routine_reminder_at, times) else stringResource(Res.string.routine_reminders)
    val when_ = stringResource(
        when {
            !s.remindersEnabled -> Res.string.routine_reminder_off
            rememberNotificationPermission {}.isOffNow() -> Res.string.reminder_permission_denied
            s.routine.enabled && s.routine.remindOnRoutineDaysOnly -> Res.string.routine_reminder_days
            else -> Res.string.routine_reminder_every
        },
    )
    if (panels) BoxWithConstraints(Modifier.padding(bottom = Spacing.l)) {
        // Beside the message, half of a page only just wide enough for both is too narrow for what the goals say.
        if (maxWidth < TWO_PARTS) Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            PartPanel(Icons.Outlined.Flag, stringResource(Res.string.routine_goals), goalLines, Modifier.fillMaxWidth()) { onOpen(RoutinePart.Goals) }
            PartPanel(Icons.Outlined.Schedule, reminder, when_, Modifier.fillMaxWidth()) { onOpen(RoutinePart.Reminder) }
        } else Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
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

/** Two panels side by side need this much. An open iPhone Duo leaves them a little less. */
private val TWO_PARTS = 456.dp

@Composable
private fun PartPanel(icon: ImageVector, title: String, detail: String, modifier: Modifier, onClick: () -> Unit) = Panel(onClick, modifier) {
    Row(Modifier.fillMaxHeight().padding(Spacing.l), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Chevron()
    }
}

@Composable
internal fun goalSoFar(p: GoalProgress): String = goalLine(p.goal, grouped(p.value))

@Composable
private fun goalLine(goal: LongGoal, soFar: String): String = stringResource(Res.string.routine_goal_so_far, goalLabel(goal.kind), soFar, grouped(goal.target))

/** A pale button of the routine's pages. */
@Composable
internal fun PaleButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    FilledTonalButton(onClick = onClick, enabled = enabled, shapes = pressShapes(), border = if (enabled) panelOutline() else null, modifier = modifier.heightIn(min = 48.dp)) {
        Text(text, textAlign = TextAlign.Center)
    }

@Composable
internal fun Quiet(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = align, modifier = if (align == TextAlign.Center) modifier.balancedLines(text) else modifier)
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, line: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .bleed(PLACE_INSET)
            .clip(MaterialTheme.shapes.medium)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = PLACE_INSET)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        if (line == null) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        } else {
            Column(Modifier.weight(1f).padding(vertical = Spacing.s), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                Quiet(line)
            }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** With [day] on if it was off. The last day stays on, as a step needs one. */
internal fun Set<Int>.toggled(day: Int): Set<Int> = if (day !in this) this + day else if (size > 1) this - day else this
