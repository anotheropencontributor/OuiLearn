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
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.ItemStatus
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.askedBy
import app.ouilearn.core.routine.askingOn
import app.ouilearn.core.routine.inTurn
import app.ouilearn.core.routine.numbers
import app.ouilearn.core.routine.status
import app.ouilearn.data.DataServices
import app.ouilearn.data.KeptCourse
import app.ouilearn.data.LessonProgress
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
import app.ouilearn.ui.components.saidInFrench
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
import app.ouilearn.ui.res.routine_line
import app.ouilearn.ui.res.routine_more_steps
import app.ouilearn.ui.res.routine_named_started
import app.ouilearn.ui.res.routine_named_starts
import app.ouilearn.ui.res.routine_next_on
import app.ouilearn.ui.res.routine_not_now
import app.ouilearn.ui.res.routine_nothing_today
import app.ouilearn.ui.res.routine_put_away
import app.ouilearn.ui.res.routine_run
import app.ouilearn.ui.res.routine_steps_done
import app.ouilearn.ui.res.routine_steps_progress
import app.ouilearn.ui.res.routine_title
import app.ouilearn.ui.res.routine_use_week
import app.ouilearn.ui.res.routine_week_off_now
import app.ouilearn.ui.res.routine_week_started
import app.ouilearn.ui.res.routines_active
import app.ouilearn.ui.res.routines_all
import app.ouilearn.ui.res.routines_and
import app.ouilearn.ui.res.routines_both
import app.ouilearn.ui.res.routines_count
import app.ouilearn.ui.res.routines_some
import app.ouilearn.ui.res.routines_two
import app.ouilearn.ui.res.routines_unnamed
import app.ouilearn.ui.res.share_lesson
import app.ouilearn.ui.res.share_text
import app.ouilearn.ui.res.today_add
import app.ouilearn.ui.res.today_count_of
import app.ouilearn.ui.res.trainer_change
import app.ouilearn.ui.res.trainer_start
import app.ouilearn.ui.res.which_tense_link
import app.ouilearn.ui.res.words_link
import app.ouilearn.ui.routine.StepMark
import app.ouilearn.ui.routine.rememberStepTitles
import app.ouilearn.ui.routine.routineDaysText
import app.ouilearn.ui.routine.routineName
import app.ouilearn.ui.routine.stepName
import app.ouilearn.ui.routine.weekTitle
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.datetime.DayOfWeek
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What the routine's card has to say. Flashcards and new words aren't steps here, as the study panel covers them. */
internal sealed interface RoutineState {
    /** Nothing but flashcards and new words, on these [days]; none for a routine with nothing in it. */
    data class OnlyCards(val days: Set<Int>) : RoutineState

    /** Today's [steps], with at least one still to do. With several routines in use, it says [whose] each one is. */
    data class StepsLeft(val steps: List<ItemStatus>, val whose: Whose? = null) : RoutineState {
        /** The ones to show, up to [most]: those still to do first, and of several routines the next step of each before a second one of any. */
        fun shown(most: Int = MOST_STEPS): List<ItemStatus> = steps.sortedWith(compareBy({ it.complete }, { whose?.turns?.indexOf(it.item.step) })).take(most)
    }

    data class StepsDone(val count: Int, val streak: Int) : RoutineState

    /** A day without steps, though maybe with [cards]. The [next] step comes on the day [on], from 1 for Monday. */
    data class NoSteps(val cards: Boolean, val next: RoutineStep?, val on: Int?) : RoutineState

    /** A day of a week off, which asks for nothing. */
    data object WeekOff : RoutineState

    /** Every lesson and text it named is done, and it asks for nothing else but cards. */
    data object Finished : RoutineState
}

/** The names of the routines that ask for something today, out of [inUse] in all, the [numbers] of those without one, which of them ask for each step, and the steps still to do in [turns], one of each routine at a time. The first [round] of them are the next step of each. */
internal data class Whose(val names: List<String?>, val inUse: Int, val asked: Map<RoutineStep, List<Int>>, val turns: List<RoutineStep>, val round: Int, val numbers: List<Int?> = names.map { null })

private const val MOST_STEPS = 3

/** As many when each has only a line, which is as low as a mouse needs. */
private const val MOST_LINES = 4
private val STEP_LINE = 34.dp

/** The same with a second line, which says whose step it is. */
private val STEP_LINES = 40.dp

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
        return if (steps.all { it.complete }) RoutineState.StepsDone(steps.size, today.streak) else RoutineState.StepsLeft(steps, whose(today, steps))
    }
    val next = nextStep(today)
    return RoutineState.NoSteps(status.routineDay && status.items.any { it.item.kind.linked }, next?.first, next?.second)
}

/** Whose the [steps] are, or null with one routine in use. */
private fun whose(today: RoutineToday, steps: List<ItemStatus>): Whose? {
    if (today.inUse.size < 2) return null
    val now = today.inUse.askingOn(today.isoDay, today.done, today.today)
    val left = steps.filterNot { it.complete }.map { it.item.step }
    val round = now.mapNotNullTo(HashSet()) { routine -> routine.items.firstOrNull { it.step in left }?.step }.size
    val all = today.inUse.map { it.routine }
    val numbers = all.numbers()
    return Whose(now.map { it.name }, all.size, now.askedBy(), now.inTurn(left), round, now.map { one -> numbers[all.indexOfFirst { it.beside == one.beside }] })
}

/**
 * What [today]'s routine has for **Next for you**: only its own steps, since Study has the
 * flashcards and new words. While a new week waits to be used, they are those that are [leftWithIt].
 */
internal fun dayPlan(today: RoutineToday?, state: RoutineState?, leftWithIt: List<ItemStatus>? = null): DayPlan = DayPlan(
    left = leftWithIt ?: (state as? RoutineState.StepsLeft)?.let { it.shown(it.steps.size) }.orEmpty().filterNot { it.complete },
    done = if (state == null) emptySet() else today?.status?.items.orEmpty().filter { it.complete }.mapTo(HashSet()) { it.item.kind },
)

/** The first step of a day to come, within a week, and that day, from 1 for Monday. */
internal fun nextStep(today: RoutineToday): Pair<RoutineStep, Int>? {
    return (1..7).firstNotNullOfOrNull { ahead ->
        val day = (today.isoDay - 1 + ahead) % 7 + 1
        today.inUse.filterNot { it.isOff(today.today + ahead) }.firstNotNullOfOrNull { (routine) ->
            routine.items.filterNot { it.kind.linked || (it.step in today.done && !it.again) }.firstOrNull {
                when {
                    it.waits(today.today, routine.course != null) -> it.from == today.today + ahead
                    // Asked for already, it is there on every day with steps and on its own day of the week.
                    it.kind.named -> day in routine.days || day in it.days.orEmpty()
                    else -> day in routine.daysOf(it)
                }
            }
        }?.let { it.step to day }
    }
}

/** The [week] of [kept] that has started while an earlier one, or another routine, is in use, and whether it [isFirstDay] of the whole routine. */
data class StartedWeek(val kept: KeptCourse, val week: CourseWeek, val isFirstDay: Boolean = false)

/** The week that has started while an earlier one of [courses] is in use. When two have, the other is offered once this one is used. */
internal fun startedWeek(today: RoutineToday, courses: List<KeptCourse>): StartedWeek? = today.inUse.firstNotNullOfOrNull { (routine) ->
    routine.week?.let { number -> courses.firstOrNull { it.id == routine.course }?.let { kept -> kept.course.started(today.today, number)?.let { StartedWeek(kept, it) } } }
}

/**
 * The steps that are still to do [today] once this week is used, with those of the other routines in use. [counts] is what
 * was done today, and [done] the lessons and texts that are done. There are none while the routine is turned off.
 */
internal fun StartedWeek.left(today: RoutineToday, counts: Map<RoutineStep, Int>, done: Set<RoutineStep>): List<ItemStatus> {
    if (!today.routine.enabled) return emptyList()
    val status = today.inUse.map { if (it.routine.course == kept.id) it.copy(routine = week.toUse(kept.course.name, kept.id)) else it }.status(counts, today.isoDay, done, today.today)
    return if (status.reminds) status.items.filterNot { it.item.kind.linked || it.complete } else emptyList()
}

/** [StartedWeek.left] for the new week that waits, or null while none does. Today and Learn both suggest the first of these. */
internal fun DataServices.leftWithNewWeek(): Flow<List<ItemStatus>?> = combine(
    combine(routine.today, courses.observe(), ::Pair),
    activityProgress.daily,
    lessonProgress.records,
    lessonProgress.marks,
    activityProgress.totals,
) { (today, courses), daily, records, marks, totals ->
    val started = today?.let { startedWeek(it, courses) } ?: return@combine null
    val done = LessonProgress.done(records, marks).map { RoutineStep(RoutineKind.NamedLesson, it) } + totals.readingsDone.map { RoutineStep(RoutineKind.NamedText, it) }
    started.left(today, daily.on(today.today), done.toSet())
}.distinctUntilChanged()

/** The routine in use that is the last week of one of [courses], once its seven days have passed. */
internal fun endedRoutine(today: RoutineToday, courses: List<KeptCourse>): Routine? =
    today.inUse.firstOrNull { (routine) -> routine.week?.let { number -> courses.firstOrNull { it.id == routine.course }?.course?.isOver(today.today, number) } == true }?.routine

/** The routine in use that is a week of one in weeks whose first day is still to come, and that one. */
internal fun notBegun(today: RoutineToday, courses: List<KeptCourse>): Pair<Routine, Course>? = today.inUse.firstNotNullOfOrNull { (routine) ->
    routine.week?.let { courses.firstOrNull { it.id == routine.course }?.course }?.takeIf { course -> course.start.let { it != null && it > today.today } }?.let { routine to it }
}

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
    val putAway: (Routine) -> Unit,
)

/** Whether large text leaves no room for a button beside the words of a card [width] wide: on a phone, and in half of a small window. */
@Composable
private fun crowded(width: Dp): Boolean = largeText() && width < maxOf(440.dp, 310.dp * LocalDensity.current.fontScale)

/**
 * The learner's routine on Today: one line about it, or with [listed] the steps left today, each
 * opening what it asks for, on a card [width] wide. The rest of the routine is on its page, which the card
 * opens. A new week that has [started] can be used from here, before the steps of the week [inUse], and nothing
 * changes until the learner says so. Once the last week is over, [ended], called [endedName], can be put away while others go on. [aside] says
 * when the first begins, or which of several has a week off. As one of three cards side by side
 * it has room for the [week], and keeps [inset] at its sides and under its last line. **Next for you** has the button for the first step there.
 */
@Composable
internal fun RoutinePanel(routine: Routine, state: RoutineState, listed: Boolean, width: Dp, actions: RoutineActions, modifier: Modifier = Modifier, several: Boolean = false, started: StartedWeek? = null, inUse: CourseWeek? = null, ended: Routine? = null, endedName: String = "", aside: String? = null, waiting: StartedWeek? = null, week: (@Composable (key: Boolean) -> Unit)? = null, inset: Dp = Spacing.l) {
    val name = if (several) stringResource(Res.string.routines_active) else fr(routine.name ?: stringResource(Res.string.routine_title))
    val named = rememberStepTitles(routine)
    val titles = named.orEmpty()
    if (listed && state is RoutineState.StepsLeft) {
        StepsPanel(name, state, named, width, actions, modifier, started, inUse, ended, endedName, aside, waiting, week, inset)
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
                        aside?.let { WeekSubject(it, lines = asideLines()) }
                    }
                    if (button == null) Chevron() else button()
                }
                if (started != null) NewWeek(started, inset, actions, several)
                if (waiting != null) RoutineStarts(waiting, inset, actions)
                if (several && ended != null) LastWeekOver(ended, endedName, inset, actions)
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
            Modifier.roomyHeight(60.dp, 68.dp, 76.dp).padding(start = Spacing.l, end = Spacing.l)
                .padding(top = 6.dp, bottom = if (under) 10.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            CardIcon(if (done) Icons.Outlined.CheckCircle else Icons.Outlined.EventRepeat)
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                aside?.let { WeekSubject(it, lines = asideLines()) }
                val style = MaterialTheme.typography.bodySmall
                val nameless = named == null && (state as? RoutineState.NoSteps)?.next?.kind?.needsOf == true
                HeldPlace(nameless) { Text(fr(line), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (under && button != null) Box(Modifier.padding(top = Spacing.s)) { button() }
            }
            if (button == null) Chevron() else if (!under) button()
        }
        if (started != null) NewWeek(started, Spacing.l, actions, several)
        if (waiting != null) RoutineStarts(waiting, Spacing.l, actions)
        if (several && ended != null) LastWeekOver(ended, endedName, Spacing.l, actions)
        if (started != null || waiting != null || several && ended != null) Spacer(Modifier.height(Spacing.s))
    }
}

/** That a new week has [started], what it is about, and the button to use it. With [several] in use, it says of which. */
@Composable
private fun NewWeek(started: StartedWeek, inset: Dp, actions: RoutineActions, several: Boolean) {
    val course = started.kept.course.name?.takeIf { several }
    val about = started.week.about
    CardLine(
        stringResource(Res.string.routine_week_started, started.week.number),
        if (course != null && about != null) stringResource(Res.string.routine_line, fr(course), fr(about)) else (course ?: about)?.let { fr(it) },
        stringResource(Res.string.routine_use_week, started.week.number),
        inset,
    ) { actions.useWeek(started) }
}

/** That the last week of [ended], called [name], is over, with the button to put it away while the others go on. */
@Composable
private fun LastWeekOver(ended: Routine, name: String, inset: Dp, actions: RoutineActions) =
    CardLine(stringResource(Res.string.routine_last_week_over), name, stringResource(Res.string.routine_put_away), inset) { actions.putAway(ended) }

/** A line of the card about a week, with what it is [about] and a [button]. */
@Composable
private fun CardLine(text: String, about: String?, button: String, inset: Dp, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = inset, end = Spacing.s, top = Spacing.xs, bottom = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        CardIcon(Icons.Outlined.CalendarMonth)
        EndOrUnder(end = { CardButton(button, onClick) }, modifier = Modifier.weight(1f), gap = Spacing.s, oneLine = true) {
            Column {
                Text(text, style = MaterialTheme.typography.titleSmall)
                about?.let { WeekSubject(it) }
            }
        }
    }
}

/** That a routine saved for later has begun, with the buttons to use the week it is in or to leave it. The routine in use stays until then. */
@Composable
private fun RoutineStarts(waiting: StartedWeek, inset: Dp, actions: RoutineActions) {
    val name = fr(waiting.kept.course.name ?: stringResource(Res.string.routines_unnamed))
    Column(Modifier.fillMaxWidth().padding(start = inset, end = Spacing.s, top = Spacing.xs, bottom = Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            CardIcon(Icons.Outlined.CalendarMonth)
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (waiting.isFirstDay) Res.string.routine_named_starts else Res.string.routine_named_started, name), style = MaterialTheme.typography.titleSmall)
                WeekSubject(weekTitle(waiting.week))
            }
        }
        // From the edge of the card, or French needs two lines for them beside other cards.
        FlowRow(Modifier.padding(top = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
            CardButton(stringResource(Res.string.routine_use_week, waiting.week.number), { actions.useWeek(waiting) })
            TextButton(onClick = { actions.notNow(waiting) }, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.routine_not_now)) }
        }
    }
}

/** The name of a routine comes first in it, and what is said of that one mustn't be cut off. */
@Composable
private fun asideLines() = if (largeText()) 5 else 2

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
private fun StepsPanel(name: String, state: RoutineState.StepsLeft, titles: Map<RoutineStep, String>?, width: Dp, actions: RoutineActions, modifier: Modifier, started: StartedWeek?, inUse: CourseWeek?, ended: Routine?, endedName: String, aside: String?, waiting: StartedWeek?, week: (@Composable (key: Boolean) -> Unit)?, inset: Dp) {
    val lines = week != null && pointsWithMouse()
    val whose = state.whose
    val over = ended != null && whose != null
    val rowHigh = if (!lines) 48.dp else if (whose == null) STEP_LINE else STEP_LINES
    // The new week takes the place of one of the old steps. Each of several routines has a line for its next step.
    val shown = state.shown((if (lines && whose == null) MOST_LINES else maxOf(MOST_STEPS, whose?.round ?: 0)) - (if (started == null && !over) 0 else 1) - if (waiting == null) 0 else 2)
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
                    if (aside != null) WeekSubject(aside, lines = asideLines())
                    else if (whose == null && inUse != null) WeekSubject(if (ended != null) stringResource(Res.string.routine_last_week_over) else weekTitle(inUse))
                }
                Chevron()
            }
            if (started != null) NewWeek(started, inset, actions, whose != null)
            if (waiting != null) RoutineStarts(waiting, inset, actions)
            if (over) LastWeekOver(ended, endedName, inset, actions)
            if (week != null) WeekIfItFits(week)
            shown.forEach { step ->
                val open = { actions.openStep(step.item.step) }
                if (week != null) {
                    PressRow(open, minHeight = rowHigh, above = Spacing.xs, side = inset) {
                        if (whose == null) StepLine(step, titles, titleLines, Modifier.weight(1f)) else StepText(step, titles, Modifier.weight(1f), whose, if (lines) 1 else 2)
                        Chevron()
                    }
                } else if (step == first && started == null && !over && !large) {
                    Row(row.padding(horizontal = Spacing.l), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                        StepText(step, titles, Modifier.weight(1f).padding(vertical = Spacing.xs).semantics(mergeDescendants = true) {}, whose)
                        CardButton(stringResource(if (step.done > 0) Res.string.action_continue else Res.string.trainer_start), open)
                    }
                } else {
                    PressRow(open, row, minHeight = 48.dp) {
                        StepText(step, titles, Modifier.weight(1f), whose)
                        Chevron()
                    }
                }
            }
            val more = state.steps.count { !it.complete } - shown.count { !it.complete }
            val says = more > 0 && (week != null || whose != null)
            if (says) {
                Text(
                    pluralStringResource(Res.plurals.routine_more_steps, more, more),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // In line with the names of the steps, past their marks.
                    modifier = Modifier.padding(start = inset + 26.dp + Spacing.m, end = inset, bottom = Spacing.xs),
                )
            }
            // As much under the last mark as the panels beside this one keep under their last line.
            if (week == null) (if (says) Gap(Spacing.s, Spacing.s, Spacing.m) else Gap(0.dp, Spacing.xs, Spacing.s)) else Spacer(Modifier.height(if (says) inset - Spacing.xs else (inset - (rowHigh - 26.dp) / 2).coerceAtLeast(Spacing.xs)))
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
        kind == RoutineKind.WhichTense -> stringResource(Res.string.which_tense_link, name.detail)
        else -> stringResource(Res.string.links_conjugation_tenses, name.detail)
    }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        StepMark(status.complete)
        Box(Modifier.weight(1f)) {
            HeldPlace(titles == null && kind.needsOf) {
                Text(if (name.french) saidInFrench(fr(line), name.title) else AnnotatedString(fr(line)), style = MaterialTheme.typography.titleSmall, color = if (status.complete) quiet else MaterialTheme.colorScheme.onSurface, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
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

/** A step with its mark, its name in up to [most] lines, how far it is, and [whose] it is. */
@Composable
private fun StepText(status: ItemStatus, titles: Map<RoutineStep, String>?, modifier: Modifier, whose: Whose? = null, most: Int = 2) {
    val name = stepName(status.item.step, titles.orEmpty())
    val count = if (status.item.kind.named || status.done == 0) null else stringResource(Res.string.today_count_of, grouped(minOf(status.done, status.item.target)), grouped(status.item.target)).replace(' ', '\u00a0')
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val nameless = titles == null && status.item.kind.needsOf
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        StepMark(status.complete)
        HeldPlace(nameless) {
            Column {
                Text(name.shown(), style = MaterialTheme.typography.titleSmall, color = if (status.complete) quiet else MaterialTheme.colorScheme.onSurface, maxLines = if (largeText()) 4 else most, overflow = TextOverflow.Ellipsis)
                // A lesson or text takes two lines once its name is there.
                if (whose == null) Detail(name.detail ?: name.title.takeIf { nameless && status.item.kind.named }, count)
                else WhoseLine(listOfNotNull(name.detail.takeUnless { status.item.kind.named }?.let { fr(it) }, count), whose, whose.asked[status.item.step].orEmpty(), under = most > 1)
            }
        }
    }
}

/**
 * [parts] and whose the step is, on one line: by the names of the routines [asking] for it where they fit, or else by how many they are.
 * Where even that is too long, as beside **Start**, whose it is goes [under] the rest.
 */
@Composable
private fun WhoseLine(parts: List<String>, whose: Whose, asking: List<Int>, under: Boolean) {
    val names = asking.map { at -> routineName(whose.names[at], whose.numbers[at]) }
    val many = stringResource(if (whose.inUse > 2) Res.string.routines_two else Res.string.routines_both)
    val said = when (names.size) {
        0 -> emptyList()
        1 -> names
        2 -> listOf(stringResource(Res.string.routines_and, names[0], names[1]), many)
        whose.inUse -> listOf(stringResource(Res.string.routines_all), stringResource(Res.string.routines_count, names.size))
        else -> listOf(stringResource(Res.string.routines_some, names.size), stringResource(Res.string.routines_count, names.size))
    }
    val lines = said.ifEmpty { listOf(null) }.map { (parts + listOfNotNull(it)).joinToString(" · ") }
    if (lines.first().isEmpty()) return
    val most = if (largeText()) 2 else 1
    // A screen reader says the names, also where they have no room.
    Layout(content = {
        (lines + if (under && parts.isNotEmpty() && said.isNotEmpty()) listOf(parts.joinToString(" · ")) + said else emptyList())
            .forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = most, overflow = TextOverflow.Ellipsis) }
    }, modifier = Modifier.noWidthOfItsOwn().clearAndSetSemantics { text = AnnotatedString(lines.first()) }) { measurables, constraints ->
        fun List<Measurable>.fitting() = firstOrNull { it.maxIntrinsicWidth(constraints.maxHeight) <= constraints.maxWidth }
        val whole = measurables.take(lines.size)
        val split = measurables.drop(lines.size)
        val fits = whole.fitting()
        val shown = (if (fits != null) listOf(fits) else if (split.isEmpty()) listOf(whole.last()) else listOf(split.first(), split.drop(1).let { it.fitting() ?: it.last() }))
            .map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        layout(shown.maxOf { it.width }, shown.sumOf { it.height }) {
            var y = 0
            for (line in shown) {
                line.placeRelative(0, y)
                y += line.height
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
internal fun CardIcon(icon: ImageVector) {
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
        Text(label, textAlign = TextAlign.Center, modifier = Modifier.clearAndSetSemantics { contentDescription = said })
    }
}
