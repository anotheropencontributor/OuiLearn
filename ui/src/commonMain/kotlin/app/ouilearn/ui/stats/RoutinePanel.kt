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

package app.ouilearn.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.core.routine.GoalProgress
import app.ouilearn.core.routine.ItemStatus
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.data.DaysStudied
import app.ouilearn.data.Overview
import app.ouilearn.data.RoutineToday
import app.ouilearn.data.own
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.HeldPlace
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PressRow
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.shownAtFirst
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_edit
import app.ouilearn.ui.res.celebrate_streak
import app.ouilearn.ui.res.progress_share
import app.ouilearn.ui.res.routine_add_step
import app.ouilearn.ui.res.routine_day_done
import app.ouilearn.ui.res.routine_day_missed
import app.ouilearn.ui.res.routine_day_planned
import app.ouilearn.ui.res.routine_day_rest
import app.ouilearn.ui.res.routine_day_today
import app.ouilearn.ui.res.routine_edit
import app.ouilearn.ui.res.routine_empty
import app.ouilearn.ui.res.routine_first_weeks_see
import app.ouilearn.ui.res.routine_goal_reached
import app.ouilearn.ui.res.routine_more_steps
import app.ouilearn.ui.res.routine_rest_day
import app.ouilearn.ui.res.routine_title
import app.ouilearn.ui.res.routine_week_off_streak
import app.ouilearn.ui.res.routines_active
import app.ouilearn.ui.res.stats_calendar_studied
import app.ouilearn.ui.routine.StepMark
import app.ouilearn.ui.routine.StepName
import app.ouilearn.ui.routine.goalLabel
import app.ouilearn.ui.routine.rememberStepTitles
import app.ouilearn.ui.routine.routineDaysText
import app.ouilearn.ui.routine.stepName
import app.ouilearn.ui.theme.Spacing
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** How many of the day's steps the card shows of a long routine. */
private const val SHOWN_STEPS = 4
private val ROW_HEIGHT = 50.dp

/** The steps of the day on the card, in the routine's order. In a long one, those still to do come before those done. */
internal fun shownSteps(steps: List<ItemStatus>): List<ItemStatus> {
    val kept = steps.sortedBy { it.complete }.take(shownAtFirst(steps.size, SHOWN_STEPS)).toSet()
    return steps.filter { it in kept }
}

/**
 * The routine: this week, its streak, the day's steps with how far each one is, and the long-term
 * goals. While it is flashcards every day, its week and its streak are those of the daily goal, so
 * no second number stands on Progress ([RoutineToday.followsGoal]). A new learner can then open the plan
 * for the first two weeks here, with [onFirstWeeks].
 */
@Composable
internal fun RoutinePanel(
    t: RoutineToday,
    o: Overview,
    goals: List<GoalProgress>,
    onOpenStep: (RoutineStep) -> Unit,
    onAddStep: (Int?) -> Unit,
    onFirstWeeks: (() -> Unit)?,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val routine = t.routine
    val streak = if (t.followsGoal(o.streak.current)) o.streak.current else t.streak
    val days = remember(o) { o.daysStudied() }
    val titles = rememberStepTitles(routine)
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(top = Spacing.xs, bottom = Spacing.s)) {
            val heading = @Composable { within: Modifier ->
                Box(within.padding(vertical = Spacing.s)) {
                    Beside(
                        main = {
                            Text(if (t.inUse.size > 1) stringResource(Res.string.routines_active) else fr(routine.name ?: stringResource(Res.string.routine_title)), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        },
                    ) {
                        if (streak > 0) StreakLine(pluralStringResource(Res.plurals.celebrate_streak, streak, streak))
                    }
                }
            }
            val change = @Composable { gap: Dp ->
                val edit = stringResource(Res.string.routine_edit)
                TextButton(onClick = onEdit, contentPadding = PaddingValues(start = gap), modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics { contentDescription = edit }) {
                    Text(stringResource(Res.string.action_edit))
                }
            }
            if (largeText()) {
                // Beside them, the button would leave the name and the streak too little room for their words.
                Column(Modifier.padding(horizontal = Spacing.l)) {
                    heading(Modifier)
                    change(0.dp)
                }
            } else {
                Row(Modifier.padding(horizontal = Spacing.l), verticalAlignment = Alignment.CenterVertically) {
                    heading(Modifier.weight(1f))
                    change(20.dp)
                }
            }
            RoutineWeek(t, days, Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.xs, bottom = Spacing.s))
            if (!t.status.routineDay) {
                Text(
                    when {
                        t.isWeekOff() -> stringResource(Res.string.routine_week_off_streak)
                        routine.items.isEmpty() -> stringResource(Res.string.routine_empty)
                        else -> stringResource(Res.string.routine_rest_day, routineDaysText(routine.days))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xs),
                )
            }
            val shown = shownSteps(t.status.items)
            shown.forEach { step -> StepRow(step, stepName(step.item.step, titles.orEmpty()), named = titles != null, muted = !t.status.routineDay) { onOpenStep(step.item.step) } }
            val more = t.status.items.size - shown.size
            if (more > 0) LinkRow(pluralStringResource(Res.plurals.routine_more_steps, more, more), onEdit)
            if (t.status.items.isEmpty() || routine.onlyFlashcards) {
                LinkRow(stringResource(Res.string.routine_add_step), { onAddStep(t.inUse.map { it.routine }.own.beside) }, plus = true)
            }
            if (routine.onlyFlashcards && onFirstWeeks != null) LinkRow(stringResource(Res.string.routine_first_weeks_see), onFirstWeeks)
            if (goals.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s), color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.m)) { goals.forEach { GoalRow(it) } }
            }
        }
    }
}

/** This week of the routine. The word for a day begun is left out without [key], where there is no room for it. */
@Composable
internal fun RoutineWeek(t: RoutineToday, days: DaysStudied, modifier: Modifier = Modifier, key: Boolean = true) =
    WeekRow(LocalDate.fromEpochDays(t.today), modifier, key) { day, name -> dayOf(day, name, t, days) }

private fun Overview.daysStudied() = DaysStudied(streak.current, calendar.mapNotNullTo(HashSet()) { (date, reviews) -> date.takeIf { reviews > 0 } }, goalDays, firstStudied())

/** How [day] of this week stands, and what a screen reader says for it. */
@Composable
private fun dayOf(day: LocalDate, name: String, t: RoutineToday, days: DaysStudied): WeekDay {
    val epochDay = day.toEpochDays()
    val today = epochDay == t.today
    val said = if (today) stringResource(Res.string.routine_day_today, name) else name
    // The routine keeps only its finished days, so for a day gone by the reviews say whether it was begun.
    val begun = day in days.studied || today && t.status.items.any { it.done > 0 }
    val studied = stringResource(Res.string.stats_calendar_studied)
    return when {
        if (t.followsGoal(days.streak)) day in days.goalDays else epochDay in t.doneDays -> WeekDay(DayMark.Done, stringResource(Res.string.routine_day_done, said))
        !t.isRoutineDay(epochDay) -> stringResource(Res.string.routine_day_rest, said).let { WeekDay(DayMark.Rest, if (begun) "$it, $studied" else it, begun) }
        begun -> WeekDay(DayMark.Started, "$said, $studied")
        epochDay < t.today -> if (days.first?.let { day >= it } == true) WeekDay(DayMark.Missed, stringResource(Res.string.routine_day_missed, said)) else WeekDay(DayMark.Open, said)
        else -> WeekDay(DayMark.Open, stringResource(Res.string.routine_day_planned, said))
    }
}

@Composable
internal fun StreakLine(text: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun StepRow(status: ItemStatus, name: StepName, named: Boolean, muted: Boolean, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    PressRow(onOpen, minHeight = ROW_HEIGHT) {
        StepMark(status.complete)
        // A detail without room beside its title goes below it whole, so a tense is never cut in two.
        val title = @Composable {
            HeldPlace(!named && status.item.kind.needsOf) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(name.title, style = MaterialTheme.typography.titleMedium, color = if (muted) scheme.onSurfaceVariant else scheme.onSurface, modifier = Modifier.alignByBaseline())
                    name.detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.alignByBaseline()) }
                }
            }
        }
        val share = @Composable {
            // One lesson or text is done or not, and the mark before it says so.
            if (!status.item.kind.named && status.item.target > 0) {
                Text(stringResource(Res.string.progress_share, grouped(status.done), grouped(status.item.target)), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        if (largeText()) {
            // The count goes under a title it leaves too little room for, which would break inside a word.
            Box(Modifier.weight(1f)) { Beside(title, side = share) }
        } else {
            Box(Modifier.weight(1f)) { title() }
            share()
        }
        Chevron()
    }
}

/** A line in the main colour under the steps, its text in line with theirs. */
@Composable
private fun LinkRow(text: String, onClick: () -> Unit, plus: Boolean = false) {
    val primary = MaterialTheme.colorScheme.primary
    PressRow(onClick, minHeight = ROW_HEIGHT) {
        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { if (plus) Icon(Icons.Outlined.Add, contentDescription = null, tint = primary) }
        Text(text, style = MaterialTheme.typography.titleMedium, color = primary)
    }
}

@Composable
private fun GoalRow(p: GoalProgress) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        EndOrUnder(end = {
            Text(
                if (p.complete) stringResource(Res.string.routine_goal_reached) else stringResource(Res.string.progress_share, grouped(p.value), grouped(p.goal.target)),
                style = MaterialTheme.typography.bodyMedium,
                color = if (p.complete) scheme.primary else scheme.onSurfaceVariant,
            )
        }) {
            Text(goalLabel(p.goal.kind), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
        LinearProgressIndicator(
            progress = { p.fraction },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
            color = scheme.primary,
            trackColor = scheme.surfaceContainerHighest,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}
