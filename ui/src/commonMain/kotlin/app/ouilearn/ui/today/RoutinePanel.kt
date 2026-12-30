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

package app.ouilearn.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.ItemStatus
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.data.KeptCourse
import app.ouilearn.data.RoutineToday
import app.ouilearn.data.Settings
import app.ouilearn.data.startsNow
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.HeldPlace
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PressRow
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.platform.DayNameStyle
import app.ouilearn.ui.platform.dayName
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_continue
import app.ouilearn.ui.res.links_conjugation_tenses
import app.ouilearn.ui.res.routine_add_step
import app.ouilearn.ui.res.routine_cards_daily
import app.ouilearn.ui.res.routine_cards_on
import app.ouilearn.ui.res.routine_cards_today
import app.ouilearn.ui.res.routine_empty
import app.ouilearn.ui.res.routine_finished
import app.ouilearn.ui.res.routine_last_week_over
import app.ouilearn.ui.res.routine_more_steps
import app.ouilearn.ui.res.routine_named_started
import app.ouilearn.ui.res.routine_named_starts
import app.ouilearn.ui.res.routine_next_on
import app.ouilearn.ui.res.routine_not_now
import app.ouilearn.ui.res.routine_nothing_today
import app.ouilearn.ui.res.routine_run
import app.ouilearn.ui.res.routine_steps_done
import app.ouilearn.ui.res.routine_steps_progress
import app.ouilearn.ui.res.routine_title
import app.ouilearn.ui.res.routine_use_week
import app.ouilearn.ui.res.routine_week_off_now
import app.ouilearn.ui.res.routine_week_started
import app.ouilearn.ui.res.routines_unnamed
import app.ouilearn.ui.res.share_lesson
import app.ouilearn.ui.res.share_text
import app.ouilearn.ui.res.today_add
import app.ouilearn.ui.res.today_count_of
import app.ouilearn.ui.res.trainer_change
import app.ouilearn.ui.res.trainer_start
import app.ouilearn.ui.res.words_link
import app.ouilearn.ui.routine.StepMark
import app.ouilearn.ui.routine.rememberStepTitles
import app.ouilearn.ui.routine.routineDaysText
import app.ouilearn.ui.routine.stepName
import app.ouilearn.ui.routine.weekTitle
import app.ouilearn.ui.theme.Spacing
import kotlinx.datetime.DayOfWeek
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What the routine's card has to say. Flashcards and new words aren't steps here, as the study panel covers them. */
internal sealed interface RoutineState {
    /** Nothing but flashcards and new words, on these [days]; none for a routine with nothing in it. */
    data class OnlyCards(val days: Set<Int>) : RoutineState

    /** Today's [steps], with at least one still to do. */
    data class StepsLeft(val steps: List<ItemStatus>) : RoutineState {
        /** The ones to show: those still to do first, up to [most]. */
        fun shown(most: Int = MOST_STEPS): List<ItemStatus> = steps.sortedBy { it.complete }.take(most)
    }

    data class StepsDone(val count: Int, val streak: Int) : RoutineState

    /** A day without steps, though maybe with [cards]. The [next] step comes on the day [on], from 1 for Monday. */
    data class NoSteps(val cards: Boolean, val next: RoutineStep?, val on: Int?) : RoutineState

    /** A day of a week off, which asks for nothing. */
    data object WeekOff : RoutineState

    /** Every lesson and text it named is done, and it asks for nothing else but cards. */
    data object Finished : RoutineState
}

private const val MOST_STEPS = 3

/** As many when each has only a line, which is as low as a mouse needs. */
private const val MOST_LINES = 4
private val STEP_LINE = 34.dp

/** What the card says for [today], or null while the learner has the routine turned off. */
internal fun routineState(today: RoutineToday): RoutineState? {
    val routine = today.routine
    val status = today.status
    if (!routine.enabled) return null
    if (today.isWeekOff()) return RoutineState.WeekOff
    if (routine.coveredByStudy) return RoutineState.OnlyCards(routine.items.flatMapTo(HashSet()) { routine.daysOf(it) })
    val own = routine.items.filterNot { it.kind.linked }
    if (own.all { it.kind.named } && status.namedDone) return RoutineState.Finished
    val steps = if (status.reminds) status.items.filterNot { it.item.kind.linked } else emptyList()
    if (steps.isNotEmpty()) {
        return if (steps.all { it.complete }) RoutineState.StepsDone(steps.size, today.streak) else RoutineState.StepsLeft(steps)
    }
    val next = nextStep(today)
    return RoutineState.NoSteps(status.routineDay && status.items.any { it.item.kind.linked }, next?.first, next?.second)
}

/** What [today]'s routine has for **Next for you**: only its own steps, since Study has the flashcards and new words. */
internal fun dayPlan(today: RoutineToday?, state: RoutineState?): DayPlan = DayPlan(
    left = (state as? RoutineState.StepsLeft)?.steps.orEmpty().filterNot { it.complete },
    done = if (state == null) emptySet() else today?.status?.items.orEmpty().filter { it.complete }.mapTo(HashSet()) { it.item.kind },
)

/** The first step of a day to come, within a week, and that day, from 1 for Monday. */
internal fun nextStep(today: RoutineToday): Pair<RoutineStep, Int>? {
    val left = today.routine.items.filterNot { it.kind.linked || (it.step in today.done && !it.again) }
    return (1..7).firstNotNullOfOrNull { ahead ->
        val day = (today.isoDay - 1 + ahead) % 7 + 1
        if (today.isWeekOff(today.today + ahead)) return@firstNotNullOfOrNull null
        left.firstOrNull {
            when {
                it.waits(today.today, today.routine.course != null) -> it.from == today.today + ahead
                // Asked for already, it is there on every day with steps and on its own day of the week.
                it.kind.named -> day in today.routine.days || day in it.days.orEmpty()
                else -> day in today.routine.daysOf(it)
            }
        }?.let { it.step to day }
    }
}

/** The [week] of [kept] that has started while an earlier one, or another routine, is in use, and whether it [isFirstDay] of the whole routine. */
data class StartedWeek(val kept: KeptCourse, val week: CourseWeek, val isFirstDay: Boolean = false)

/** The week that has started while an earlier one of [courses] is in use. */
internal fun startedWeek(today: RoutineToday, courses: List<KeptCourse>): StartedWeek? {
    val number = today.routine.week ?: return null
    val kept = courses.firstOrNull { it.id == today.routine.course } ?: return null
    return kept.course.started(today.today, number)?.let { StartedWeek(kept, it) }
}

/**
 * The steps this week asks for [today] that are still to do, as they will be once it is used. [counts] is what was
 * done today, and [done] the lessons and texts that are done. There are none while the routine is turned off.
 */
internal fun StartedWeek.left(today: RoutineToday, counts: Map<RoutineStep, Int>, done: Set<RoutineStep>): List<ItemStatus> {
    if (!today.routine.enabled) return emptyList()
    val status = week.toUse(kept.course.name, kept.id).status(counts, today.isoDay, done, today.today)
    return if (status.reminds) status.items.filterNot { it.item.kind.linked || it.complete } else emptyList()
}

/** Whether [today]'s routine is the last week of one of [courses], and its seven days have passed. */
internal fun lastWeekIsOver(today: RoutineToday, courses: List<KeptCourse>): Boolean =
    today.routine.week?.let { number -> courses.firstOrNull { it.id == today.routine.course }?.course?.isOver(today.today, number) } == true

/** The routine in weeks that [today]'s routine is a week of, while its first day is still to come. */
internal fun notBegun(today: RoutineToday, courses: List<KeptCourse>): Course? =
    today.routine.week?.let { courses.firstOrNull { it.id == today.routine.course }?.course }?.takeIf { course -> course.start.let { it != null && it > today.today } }

/** The routine in weeks that was saved for later and has started, with the week to begin with. */
internal fun waitingStart(today: RoutineToday, courses: List<KeptCourse>, settings: Settings): StartedWeek? =
    courses.startsNow(settings, today.today)?.let { kept -> kept.course.next(today.today, inUse = null)?.takeIf { it.items.isNotEmpty() }?.let { StartedWeek(kept, it, isFirstDay = kept.course.start == today.today) } }

/** The week of [courses] that is in use. */
internal fun weekInUse(routine: Routine, courses: List<KeptCourse>): CourseWeek? =
    routine.week?.let { number -> courses.firstOrNull { it.id == routine.course }?.course?.week(number) }

/** What the routine's card can lead to. */
internal class RoutineActions(
    val open: () -> Unit,
    val openStep: (RoutineStep) -> Unit,
    val add: () -> Unit,
    val useWeek: (StartedWeek) -> Unit,
    val notNow: (StartedWeek) -> Unit,
)

/** Whether large text leaves no room for a button beside the words of a card [width] wide: on a phone, and in half of a small window. */
@Composable
private fun crowded(width: Dp): Boolean = largeText() && width < maxOf(440.dp, 310.dp * LocalDensity.current.fontScale)

/**
 * The learner's routine on Today: one line about it, or with [listed] the steps left today, each
 * opening what it asks for, on a card [width] wide. The rest of the routine is on its page, which the card
 * opens. A new week that has [started] can be used from here, before the steps of the week [inUse], and nothing
 * changes until the learner says so. With [over], the last week has ended. Before the first begins, [starts] says when that is. As one of three cards side by side
 * it has room for the [week], and keeps [inset] at its sides and under its last line. **Next for you** has the button for the first step there.
 */
@Composable
internal fun RoutinePanel(routine: Routine, state: RoutineState, listed: Boolean, width: Dp, actions: RoutineActions, modifier: Modifier = Modifier, started: StartedWeek? = null, inUse: CourseWeek? = null, over: Boolean = false, starts: String? = null, waiting: StartedWeek? = null, week: (@Composable (key: Boolean) -> Unit)? = null, inset: Dp = Spacing.l) {
    val name = routine.name ?: stringResource(Res.string.routine_title)
    val named = rememberStepTitles(routine)
    val titles = named.orEmpty()
    if (listed && state is RoutineState.StepsLeft) {
        StepsPanel(name, state, named, width, actions, modifier, started, inUse, over, starts, waiting, week, inset)
        return
    }
    val line = when (state) {
        is RoutineState.OnlyCards -> when (state.days.size) {
            0 -> stringResource(Res.string.routine_empty)
            7 -> stringResource(Res.string.routine_cards_daily)
            else -> stringResource(Res.string.routine_cards_on, routineDaysText(state.days))
        }
        is RoutineState.StepsLeft -> progressText(state)
        is RoutineState.StepsDone -> listOfNotNull(
            pluralStringResource(Res.plurals.routine_steps_done, state.count, state.count),
            state.streak.takeIf { it > 1 }?.let { pluralStringResource(Res.plurals.routine_run, it, it) },
        ).joinToString(" · ")
        is RoutineState.NoSteps -> listOfNotNull(
            stringResource(if (state.cards) Res.string.routine_cards_today else Res.string.routine_nothing_today),
            if (state.next != null && state.on != null) stringResource(Res.string.routine_next_on, stepName(state.next, titles).title, dayName(DayOfWeek(state.on), DayNameStyle.Full)) else null,
        ).joinToString(" · ")
        RoutineState.WeekOff -> stringResource(Res.string.routine_week_off_now)
        RoutineState.Finished -> stringResource(Res.string.routine_finished)
    }
    val done = state is RoutineState.StepsDone || state is RoutineState.Finished
    val button: (@Composable () -> Unit)? = when {
        // The new week has the button.
        started != null -> null
        state is RoutineState.OnlyCards -> {
            { CardButton(stringResource(Res.string.today_add), actions.add, Icons.Outlined.Add, said = stringResource(Res.string.routine_add_step)) }
        }
        state is RoutineState.Finished -> {
            { CardButton(stringResource(Res.string.trainer_change), actions.open) }
        }
        else -> null
    }
    if (week != null) {
        val nameless = named == null && (state as? RoutineState.NoSteps)?.next?.kind?.needsOf == true
        Panel(modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Spacer(Modifier.height(Spacing.xs))
                PressRow(actions.open, minHeight = 48.dp, side = inset) {
                    CardIcon(if (done) Icons.Outlined.CheckCircle else Icons.Outlined.EventRepeat)
                    Column(Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                        starts?.let { WeekSubject(it, lines = 2) }
                    }
                    if (button == null) Chevron() else button()
                }
                if (started != null) NewWeek(started, inset, actions)
                if (waiting != null) RoutineStarts(waiting, inset, actions)
                WeekIfItFits(week)
                HeldPlace(nameless) { Text(fr(line), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = inset)) }
                Spacer(Modifier.height(inset))
            }
        }
        return
    }
    val under = crowded(width)
    Panel(actions.open, modifier.fillMaxWidth()) {
        Row(
            Modifier.roomyHeight(60.dp, 68.dp, 76.dp).padding(start = Spacing.l, end = if (button != null && !under) Spacing.m else Spacing.l)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            CardIcon(if (done) Icons.Outlined.CheckCircle else Icons.Outlined.EventRepeat)
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                starts?.let { WeekSubject(it, lines = 2) }
                val style = MaterialTheme.typography.bodySmall
                val nameless = named == null && (state as? RoutineState.NoSteps)?.next?.kind?.needsOf == true
                HeldPlace(nameless) { Text(fr(line), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (under && button != null) Box(Modifier.padding(top = Spacing.s)) { button() }
            }
            if (button == null) Chevron() else if (!under) button()
        }
        if (started != null) NewWeek(started, Spacing.l, actions)
        if (waiting != null) RoutineStarts(waiting, Spacing.l, actions)
        if (started != null || waiting != null) Spacer(Modifier.height(Spacing.s))
    }
}

/** That a new week has [started], what it is about, and the button to use it. */
@Composable
private fun NewWeek(started: StartedWeek, inset: Dp, actions: RoutineActions) {
    Row(
        Modifier.fillMaxWidth().padding(start = inset, end = Spacing.s, top = Spacing.xs, bottom = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        CardIcon(Icons.Outlined.CalendarMonth)
        val use = @Composable { CardButton(stringResource(Res.string.routine_use_week, started.week.number), { actions.useWeek(started) }) }
        EndOrUnder(end = use, modifier = Modifier.weight(1f), gap = Spacing.s, oneLine = true) {
            Column {
                Text(stringResource(Res.string.routine_week_started, started.week.number), style = MaterialTheme.typography.titleSmall)
                started.week.about?.let { WeekSubject(fr(it)) }
            }
        }
    }
}

/** That a routine saved for later has begun, with the buttons to use the week it is in or to leave it. The routine in use stays until then. */
@Composable
private fun RoutineStarts(waiting: StartedWeek, inset: Dp, actions: RoutineActions) {
    val name = waiting.kept.course.name ?: stringResource(Res.string.routines_unnamed)
    Column(Modifier.fillMaxWidth().padding(start = inset, end = Spacing.s, top = Spacing.xs, bottom = Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            CardIcon(Icons.Outlined.CalendarMonth)
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (waiting.isFirstDay) Res.string.routine_named_starts else Res.string.routine_named_started, name), style = MaterialTheme.typography.titleSmall)
                WeekSubject(weekTitle(waiting.week))
            }
        }
        // From the edge of the card, or French needs two lines for them beside other cards.
        FlowRow(Modifier.padding(top = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
            CardButton(stringResource(Res.string.routine_use_week, waiting.week.number), { actions.useWeek(waiting) })
            TextButton(onClick = { actions.notNow(waiting) }, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.routine_not_now)) }
        }
    }
}

/** What a week is about, on one line under its heading, which it never makes wider. A date can take two [lines]. */
@Composable
private fun WeekSubject(text: String, lines: Int = 1) = Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = lines,
    overflow = TextOverflow.Ellipsis,
    modifier = Modifier.noWidthOfItsOwn(),
)

@Composable
private fun StepsPanel(name: String, state: RoutineState.StepsLeft, titles: Map<RoutineStep, String>?, width: Dp, actions: RoutineActions, modifier: Modifier, started: StartedWeek?, inUse: CourseWeek?, over: Boolean, starts: String?, waiting: StartedWeek?, week: (@Composable (key: Boolean) -> Unit)?, inset: Dp) {
    val lines = week != null && pointsWithMouse()
    val rowHigh = if (lines) STEP_LINE else 48.dp
    // The new week takes the place of one of the old steps.
    val shown = state.shown((if (lines) MOST_LINES else MOST_STEPS) - (if (started == null) 0 else 1) - if (waiting == null) 0 else 2)
    val first = shown.first()
    // A finger's rows are high enough for two lines. The low ones for a mouse only have that room while there are few.
    val titleLines = if (lines && shown.size > MOST_LINES / 2) 1 else 2
    val large = crowded(width)
    val row = Modifier.roomyHeight(48.dp, 50.dp, 52.dp)
    Panel(modifier.fillMaxWidth()) {
        Column(if (week == null) Modifier else Modifier.weight(1f)) {
            Gap(0.dp, Spacing.xs, Spacing.s)
            PressRow(actions.open, row, minHeight = 48.dp, side = inset) {
                CardIcon(Icons.Outlined.EventRepeat)
                Column(Modifier.weight(1f)) {
                    EndOrUnder(
                        end = { Text(progressText(state), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        under = 0.dp,
                        oneLine = true,
                    ) {
                        Text(name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                    }
                    inUse?.let { WeekSubject(if (over) stringResource(Res.string.routine_last_week_over) else starts ?: weekTitle(it), lines = if (starts == null) 1 else 2) }
                }
                Chevron()
            }
            if (started != null) NewWeek(started, inset, actions)
            if (waiting != null) RoutineStarts(waiting, inset, actions)
            if (week != null) WeekIfItFits(week)
            shown.forEach { step ->
                val open = { actions.openStep(step.item.step) }
                if (week != null) {
                    PressRow(open, minHeight = rowHigh, above = Spacing.xs, side = inset) {
                        StepLine(step, titles, titleLines, Modifier.weight(1f))
                        Chevron()
                    }
                } else if (step == first && started == null && !large) {
                    Row(row.padding(start = Spacing.l, end = Spacing.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                        StepText(step, titles, Modifier.weight(1f).padding(vertical = Spacing.xs).semantics(mergeDescendants = true) {})
                        CardButton(stringResource(if (step.done > 0) Res.string.action_continue else Res.string.trainer_start), open)
                    }
                } else {
                    PressRow(open, row, minHeight = 48.dp) {
                        StepText(step, titles, Modifier.weight(1f))
                        Chevron()
                    }
                }
            }
            val more = state.steps.count { !it.complete } - shown.count { !it.complete }
            if (week != null && more > 0) {
                Text(
                    pluralStringResource(Res.plurals.routine_more_steps, more, more),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // In line with the names of the steps, past their marks.
                    modifier = Modifier.padding(start = inset + 26.dp + Spacing.m, end = inset, bottom = Spacing.xs),
                )
            }
            // As much under the last mark as the panels beside this one keep under their last line.
            if (week == null) Gap(0.dp, Spacing.xs, Spacing.s) else Spacer(Modifier.height(if (more > 0) inset - Spacing.xs else (inset - (rowHigh - 26.dp) / 2).coerceAtLeast(Spacing.xs)))
        }
    }
}

/** The [week], in the height that the rest of the card leaves, or nothing where that is too little for it. With more, it has the word for a day begun. */
@Composable
private fun ColumnScope.WeekIfItFits(week: @Composable (key: Boolean) -> Unit) =
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().noHeightOfItsOwn(), contentAlignment = Alignment.Center) { if (maxHeight >= WEEK_HIGH) week(maxHeight >= WEEK_WITH_KEY) }

/** The names of the days over their circles. */
private val WEEK_HIGH = 60.dp
private val WEEK_WITH_KEY = 92.dp

/** A step as "Lesson: " and its title, in up to [maxLines]. A title too long for them is cut off, though a screen reader says all of it. */
@Composable
private fun StepLine(status: ItemStatus, titles: Map<RoutineStep, String>?, maxLines: Int, modifier: Modifier) {
    val kind = status.item.kind
    val name = stepName(status.item.step, titles.orEmpty())
    val line = when {
        name.detail == null -> name.title
        kind == RoutineKind.NamedLesson -> stringResource(Res.string.share_lesson, name.title)
        kind == RoutineKind.NamedText -> stringResource(Res.string.share_text, name.title)
        kind == RoutineKind.SmallWords -> stringResource(Res.string.words_link, name.detail)
        else -> stringResource(Res.string.links_conjugation_tenses, name.detail)
    }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        StepMark(status.complete)
        Box(Modifier.weight(1f)) {
            HeldPlace(titles == null && kind.needsOf) {
                Text(fr(line), style = MaterialTheme.typography.titleSmall, color = if (status.complete) quiet else MaterialTheme.colorScheme.onSurface, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
            }
        }
        if (!kind.named && status.done > 0) {
            Text(
                stringResource(Res.string.today_count_of, grouped(minOf(status.done, status.item.target)), grouped(status.item.target)),
                style = MaterialTheme.typography.bodySmall,
                color = quiet,
                maxLines = 1,
            )
        }
    }
}

/** A step with its mark, its name, and how far it is. */
@Composable
private fun StepText(status: ItemStatus, titles: Map<RoutineStep, String>?, modifier: Modifier) {
    val name = stepName(status.item.step, titles.orEmpty())
    val count = if (status.item.kind.named || status.done == 0) null else stringResource(Res.string.today_count_of, grouped(minOf(status.done, status.item.target)), grouped(status.item.target)).replace(' ', '\u00a0')
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val nameless = titles == null && status.item.kind.needsOf
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        StepMark(status.complete)
        HeldPlace(nameless) {
            Column {
                Text(name.title, style = MaterialTheme.typography.titleSmall, color = if (status.complete) quiet else MaterialTheme.colorScheme.onSurface, maxLines = if (largeText()) 4 else 2, overflow = TextOverflow.Ellipsis)
                // A lesson or text takes two lines once its name is there.
                Detail(name.detail ?: name.title.takeIf { nameless && status.item.kind.named }, count)
            }
        }
    }
}

/** [detail] and [count] with a dot between them, or one under the other without it where the line is too short. */
@Composable
private fun Detail(detail: String?, count: String?) {
    val parts = listOfNotNull(detail, count)
    if (parts.isEmpty()) return
    val style = MaterialTheme.typography.bodySmall
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Layout(content = {
        parts.forEach { Text(fr(it), style = style, color = quiet) }
        if (parts.size > 1) Text(" · ", style = style, color = quiet, modifier = Modifier.clearAndSetSemantics {})
    }) { measurables, constraints ->
        val all = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val words = all.take(parts.size)
        val dot = all.getOrNull(parts.size)
        val line = all.sumOf { it.width }
        // Words that already take two lines have none to share.
        val fits = line <= constraints.maxWidth && words.all { it.height == words.last().height }
        val height = if (fits) words.maxOf { it.height } else words.sumOf { it.height }
        layout(if (fits) line else words.maxOf { it.width }, height) {
            words.first().placeRelative(0, 0)
            if (dot != null && fits) dot.placeRelative(words.first().width, 0)
            if (dot != null) words.last().placeRelative(if (fits) words.first().width + dot.width else 0, if (fits) 0 else words.first().height)
        }
    }
}

@Composable
private fun progressText(state: RoutineState.StepsLeft): String =
    state.steps.count { it.complete }.let { pluralStringResource(Res.plurals.routine_steps_progress, it, it, state.steps.size) }

/** As wide as [StepMark], so the words of the card and of its steps line up. */
@Composable
private fun CardIcon(icon: ImageVector) {
    Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
    }
}

/** [said] is its name for a screen reader, where the word on it says too little by itself. */
@Composable
private fun CardButton(label: String, onClick: () -> Unit, icon: ImageVector? = null, said: String = label) {
    FilledTonalButton(
        onClick = onClick,
        shapes = pressShapes(),
        border = panelOutline(),
        contentPadding = PaddingValues(horizontal = Spacing.l),
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.s))
        }
        Text(label, modifier = Modifier.clearAndSetSemantics { contentDescription = said })
    }
}
