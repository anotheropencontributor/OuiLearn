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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ouilearn.core.reading.ReadingLibrary
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseForm
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineProblem
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.text.PastedError
import app.ouilearn.data.KeptCourse
import app.ouilearn.data.Settings
import app.ouilearn.data.hasRoomToUse
import app.ouilearn.data.replacedBy
import app.ouilearn.data.usingBeside
import app.ouilearn.data.weekInUse
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.ShownError
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.labelWidths
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.platform.rememberDayAndMonth
import app.ouilearn.ui.platform.rememberShortDayAndMonth
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.own_error_more
import app.ouilearn.ui.res.own_error_twice
import app.ouilearn.ui.res.routine_error_about_long
import app.ouilearn.ui.res.routine_error_another
import app.ouilearn.ui.res.routine_error_closest
import app.ouilearn.ui.res.routine_error_date
import app.ouilearn.ui.res.routine_error_day
import app.ouilearn.ui.res.routine_error_early
import app.ouilearn.ui.res.routine_error_from
import app.ouilearn.ui.res.routine_error_lesson
import app.ouilearn.ui.res.routine_error_line
import app.ouilearn.ui.res.routine_error_long
import app.ouilearn.ui.res.routine_error_monday
import app.ouilearn.ui.res.routine_error_name_long
import app.ouilearn.ui.res.routine_error_no_end
import app.ouilearn.ui.res.routine_error_no_name
import app.ouilearn.ui.res.routine_error_no_name_after
import app.ouilearn.ui.res.routine_error_no_need
import app.ouilearn.ui.res.routine_error_no_number
import app.ouilearn.ui.res.routine_error_no_week
import app.ouilearn.ui.res.routine_error_no_weeks
import app.ouilearn.ui.res.routine_error_none_close
import app.ouilearn.ui.res.routine_error_not_used
import app.ouilearn.ui.res.routine_error_number
import app.ouilearn.ui.res.routine_error_one_day
import app.ouilearn.ui.res.routine_error_own_text
import app.ouilearn.ui.res.routine_error_step
import app.ouilearn.ui.res.routine_error_step_twice
import app.ouilearn.ui.res.routine_error_steps
import app.ouilearn.ui.res.routine_error_tense
import app.ouilearn.ui.res.routine_error_text
import app.ouilearn.ui.res.routine_error_topic
import app.ouilearn.ui.res.routine_error_week_number
import app.ouilearn.ui.res.routine_error_week_order
import app.ouilearn.ui.res.routine_error_weeks
import app.ouilearn.ui.res.routine_error_which_tense
import app.ouilearn.ui.res.routine_error_words
import app.ouilearn.ui.res.routine_in_use
import app.ouilearn.ui.res.routine_lines_left
import app.ouilearn.ui.res.routine_steps_count
import app.ouilearn.ui.res.routine_this_week
import app.ouilearn.ui.res.routine_week
import app.ouilearn.ui.res.routine_week_about
import app.ouilearn.ui.res.routine_week_from
import app.ouilearn.ui.res.routine_week_off
import app.ouilearn.ui.res.routine_week_unfinished
import app.ouilearn.ui.res.routine_weeks_count
import app.ouilearn.ui.res.routine_weeks_from
import app.ouilearn.ui.theme.Spacing
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** "Week 3: The past with être", or the number alone. */
@Composable
internal fun weekTitle(week: CourseWeek): String =
    week.about?.let { fr(stringResource(Res.string.routine_week_about, week.number, it)) } ?: stringResource(Res.string.routine_week, week.number)

/** Writes a day and its month so that a line never ends between them. */
@Composable
private fun rememberWholeDate(): (LocalDate) -> String {
    val write = rememberDayAndMonth()
    return remember(write) { { write(it).replace(' ', '\u00a0') } }
}

/** "12 weeks from January 11", or without a date only how many there are. */
@Composable
internal fun weeksText(course: Course): String {
    val write = rememberWholeDate()
    val count = course.weeks.size
    val start = course.weeks.first().start
    return if (start == null) pluralStringResource(Res.plurals.routine_weeks_count, count, count)
    else pluralStringResource(Res.plurals.routine_weeks_from, count, count, write(LocalDate.fromEpochDays(start)))
}

/** "12 weeks", and with [today] known also when [course] starts. */
@Composable
internal fun courseText(course: Course, today: Long?): String =
    listOfNotNull(pluralStringResource(Res.plurals.routine_weeks_count, course.weeks.size, course.weeks.size), today?.let { startText(course, it) }).joinToString(" · ")

/** "From January 25", for a week with a date. */
@Composable
internal fun weekStart(week: CourseWeek): String? {
    val write = rememberWholeDate()
    return week.start?.let { stringResource(Res.string.routine_week_from, write(LocalDate.fromEpochDays(it))) }
}

/** The weeks of [course], each with how many steps it has. [leftOut] says how many lines each is without, [unfinished] how many lessons and texts are left in the weeks gone by, and [shown] is the one beside the list. */
@Composable
internal fun Weeks(course: Course, today: Long, inUse: Int?, modifier: Modifier = Modifier, leftOut: Map<Int, Int> = emptyMap(), unfinished: Map<Int, Int> = emptyMap(), shown: Int? = null, onOpen: ((Int) -> Unit)?) {
    val now = weekNow(course, today)
    val details = course.weeks.map { weekDetail(it, leftOut[it.number] ?: 0, unfinished[it.number] ?: 0) }
    val tags = course.weeks.map { weekTag(it, now, inUse) }
    BoxWithConstraints(modifier.bleed(PLACE_INSET)) {
        val tagged = course.weeks.indices.filter { tags[it] != null }
        val lines = labelWidths(tagged.map { details[it] }, MaterialTheme.typography.bodyMedium)
        val labels = labelWidths(tagged.map { tags[it].orEmpty() }, MaterialTheme.typography.labelMedium)
        val room = maxWidth - PLACE_INSET * 2 - BESIDE_A_WEEK
        // Under the date in every week, once one of them has no room for it beside.
        val under = tagsUnder() || tagged.indices.any { lines[it] + labels[it] > room }
        Column {
            course.weeks.forEachIndexed { i, week ->
                if (i > 0) PlaceDivider()
                key(week.number) {
                    val presses = remember { MutableInteractionSource() }
                    val isShown = week.number == shown
                    val open = if (onOpen == null) Modifier else {
                        Modifier.clip(MaterialTheme.shapes.medium)
                            .background(if (isShown) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                            .clickable(presses, LocalIndication.current, role = Role.Button) { onOpen(week.number) }
                            .semantics { if (shown != null) selected = isShown }
                    }
                    WeekRow(week, details[i], tags[i], open, isShown, under) { if (onOpen != null) Chevron(presses = presses) }
                }
            }
        }
    }
}

/** The number of the week of [course] that [today] is in. */
internal fun weekNow(course: Course, today: Long): Int? = course.weeksOff.at(today) ?: course.weekAt(today)?.number

/** What the row of [week] says at its end: that it is the one [inUse], or the one it is [now]. */
@Composable
internal fun weekTag(week: CourseWeek, now: Int?, inUse: Int?): String? =
    (if (week.number == inUse) Res.string.routine_in_use else if (week.number == now) Res.string.routine_this_week else null)?.let { stringResource(it) }

/** The line under the title of [week]: the day it starts, and how many steps it has. */
@Composable
internal fun weekDetail(week: CourseWeek, leftOut: Int = 0, unfinished: Int = 0): String {
    val write = rememberShortDayAndMonth()
    val steps = week.items.size
    val count = listOfNotNull(
        if (steps == 0 && leftOut == 0) stringResource(Res.string.routine_week_off) else pluralStringResource(Res.plurals.routine_steps_count, steps, steps),
        if (leftOut > 0) pluralStringResource(Res.plurals.routine_lines_left, leftOut, leftOut) else null,
        if (unfinished > 0) pluralStringResource(Res.plurals.routine_week_unfinished, unfinished, unfinished) else null,
    ).joinToString(", ")
    val from = week.start?.let { stringResource(Res.string.routine_week_from, write(LocalDate.fromEpochDays(it))) }
    return listOfNotNull(from, count).joinToString(" · ")
}

/** A week in a list of them, with its [detail], its [tag], which can stand [under] that, and what a press does at its [end], and before it what [start] draws. */
@Composable
internal fun WeekRow(week: CourseWeek, detail: String, tag: String?, modifier: Modifier, shown: Boolean = false, under: Boolean = tagsUnder(), start: (@Composable () -> Unit)? = null, end: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = PLACE_INSET, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        start?.invoke()
        val label = @Composable { if (tag != null) Tag(tag, if (shown) scheme.surface else scheme.secondaryContainer, if (shown) scheme.onSurface else scheme.onSecondaryContainer) }
        val words = @Composable { modifier: Modifier ->
            Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(weekTitle(week), style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = if (shown) scheme.onSecondaryContainer else scheme.onSurfaceVariant)
                if (under) label()
            }
        }
        // The handle takes room too, and with the tag beside it a long week was five lines high on a small phone.
        if (start != null && !under) EndOrUnder(end = label, modifier = Modifier.weight(1f), oneLine = true) { words(Modifier) }
        else {
            words(Modifier.weight(1f))
            if (!under) label()
        }
        end()
    }
}

/** What is said under the buttons of a page. In very large text it [scrolls] at the end of the page instead, or it would leave no room for that. */
@Composable
internal fun FootNote(text: String, scrolls: Boolean = noteScrolls()) {
    if (!scrolls) Quiet(text, align = TextAlign.Center)
}

/** The same [text] where it is when [FootNote] leaves it out. */
@Composable
internal fun ScrolledNote(text: String, scrolls: Boolean = noteScrolls()) {
    if (scrolls) Quiet(text, Modifier.padding(top = Spacing.l))
}

@Composable
internal fun noteScrolls(): Boolean = readingScale() >= NOTE_SCROLLS

private const val NOTE_SCROLLS = 1.5f

/** From this text size on, a tag beside a week would leave its name and date too little room on a phone. */
private const val TAG_UNDER = 1.3f

@Composable
private fun tagsUnder(): Boolean = readingScale() >= TAG_UNDER

/** What stands beside the text of a week besides the words of its tag: the tag's own margins, the arrow, and the gaps. */
private val BESIDE_A_WEEK = 60.dp

/** What the learner has to do with a routine in weeks: the week of it in use, and the one to use next. */
internal class CourseStanding(val inUse: Int?, val next: CourseWeek?)

internal fun standing(kept: KeptCourse, s: Settings, today: Long): CourseStanding {
    val inUse = s.weekInUse(kept.id)?.week.takeIf { s.routine.enabled }
    return CourseStanding(inUse, kept.course.next(today, inUse))
}

/** Whether the routine in use is a week that its course has as it is, so that it needs no place of its own when another is used. */
internal fun List<KeptCourse>.hold(routine: Routine): Boolean {
    val week = routine.week ?: return false
    return firstOrNull { it.id == routine.course }?.course?.week(week)?.has(routine) == true
}

/** Whether [plan] can be used [beside] what is in use, or else in the place of one that is then kept. */
internal fun List<KeptCourse>.haveRoom(s: Settings, plan: Routine, beside: Boolean): Boolean =
    if (beside) s.usingBeside(plan) != null else s.hasRoomToUse(plan, hold(s.replacedBy(plan)))

/** The one that has the name of [course]. */
internal fun List<KeptCourse>.like(course: Course): KeptCourse? {
    return firstOrNull { isSameName(it.course.name, course.name) }
}

/**
 * Whether two routines go by one name. A message has a slash for a stroke in it, which would end it there,
 * and on its way the dashes and the quotation marks of a name can become others.
 */
internal fun isSameName(one: String?, other: String?): Boolean {
    fun plain(name: String) = ReadingLibrary.normalise(name.replace('|', '/').replace(MARKS_OF_NAME, " "))
    return one != null && other != null && plain(one) == plain(other)
}

/** Why each line of a pasted routine can't be used. The names it could have meant have their titles in the language of the app. */
@Composable
internal fun shownErrors(errors: List<PastedError<RoutineProblem>>): List<ShownError> {
    val unknown = remember(errors) { errors.mapNotNull { it.problem as? RoutineProblem.NoSuchName } }
    val titles = rememberStepTitles(remember(unknown) { Routine(items = unknown.flatMap { problem -> problem.close.map { RoutineItem(problem.kind, of = it.id) } }) }).orEmpty()
    return errors.map { error ->
        val problem = error.problem
        val close = if (problem is RoutineProblem.NoSuchName) problem.close.map { it.copy(title = titles[RoutineStep(problem.kind, it.id)] ?: it.title) } else emptyList()
        ShownError(error.line, error.at, reason(problem), close)
    }
}

@Composable
private fun reason(problem: RoutineProblem): String = when (problem) {
    is RoutineProblem.NoSuchName -> {
        val none = when (problem.kind) {
            RoutineKind.NamedLesson -> Res.string.routine_error_lesson
            RoutineKind.NamedText -> Res.string.routine_error_text
            RoutineKind.Topic -> Res.string.routine_error_topic
            RoutineKind.SmallWords -> Res.string.routine_error_words
            RoutineKind.WhichTense -> Res.string.routine_error_which_tense
            else -> Res.string.routine_error_tense
        }
        val close = problem.close.size
        stringResource(none, problem.name.quoted()) + " " +
            if (close == 0) stringResource(Res.string.routine_error_none_close) else pluralStringResource(Res.plurals.routine_error_closest, close)
    }
    is RoutineProblem.NoSuchOwnText -> stringResource(Res.string.routine_error_own_text, problem.title.quoted())
    is RoutineProblem.NameMissing -> stringResource(Res.string.routine_error_no_name_after, CourseForm.WORDS.getValue(problem.kind))
    is RoutineProblem.NoSuchStep -> stringResource(Res.string.routine_error_step, problem.word.quoted(), CourseForm.WORDS.values.joinToString(", "))
    is RoutineProblem.NoSuchDay -> stringResource(Res.string.routine_error_day, problem.word.quoted())
    RoutineProblem.NotALine -> stringResource(Res.string.routine_error_line)
    is RoutineProblem.NoNumber -> stringResource(Res.string.routine_error_no_number, problem.most)
    is RoutineProblem.NumberOutOfRange -> stringResource(Res.string.routine_error_number, problem.most, problem.number)
    is RoutineProblem.NotUsed -> stringResource(Res.string.routine_error_not_used, problem.part.quoted())
    RoutineProblem.NumberNotNeeded -> stringResource(Res.string.routine_error_no_need)
    RoutineProblem.OneDayOnly -> stringResource(Res.string.routine_error_one_day)
    RoutineProblem.FromNotHere -> stringResource(Res.string.routine_error_from)
    is RoutineProblem.StepTwice -> stringResource(Res.string.routine_error_step_twice, problem.line)
    RoutineProblem.NoWeekYet -> stringResource(Res.string.routine_error_no_week)
    RoutineProblem.TooManySteps -> stringResource(Res.string.routine_error_steps, Routine.MAX_ITEMS)
    is RoutineProblem.NoSuchDate -> stringResource(Res.string.routine_error_date, problem.text.quoted())
    is RoutineProblem.NotMonday -> stringResource(Res.string.routine_error_monday, CourseForm.dateText(problem.day - Routine.isoDayOf(problem.day) + 1))
    RoutineProblem.DateTooEarly -> stringResource(Res.string.routine_error_early)
    RoutineProblem.NoWeekNumber -> stringResource(Res.string.routine_error_week_number)
    is RoutineProblem.WeekOutOfOrder -> stringResource(Res.string.routine_error_week_order, problem.number)
    RoutineProblem.TooManyWeeks -> stringResource(Res.string.routine_error_weeks, Course.MAX_WEEKS)
    is RoutineProblem.AboutTooLong -> stringResource(Res.string.routine_error_about_long, Routine.MAX_NAME, problem.length)
    is RoutineProblem.NameTooLong -> stringResource(Res.string.routine_error_name_long, Routine.MAX_NAME, problem.length)
    RoutineProblem.NameTwice -> stringResource(Res.string.own_error_twice, "course")
    RoutineProblem.NoName -> stringResource(Res.string.routine_error_no_name)
    RoutineProblem.NoEnd -> stringResource(Res.string.routine_error_no_end)
    RoutineProblem.NoWeeks -> stringResource(Res.string.routine_error_no_weeks)
    RoutineProblem.AnotherRoutine -> stringResource(Res.string.routine_error_another)
    is RoutineProblem.TooLong -> stringResource(Res.string.routine_error_long, grouped(problem.length))
    is RoutineProblem.More -> pluralStringResource(Res.plurals.own_error_more, problem.count, grouped(problem.count))
}

/** Short enough to stand in a sentence, whatever was written in its place. */
private fun String.quoted() = if (length <= 40) this else take(40).trimEnd() + "…"

private val MARKS_OF_NAME = Regex("[\\u2010-\\u2015\\u2212\"“”„«»]")
