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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.startingOn
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LocalCloseSheet
import app.ouilearn.ui.components.PageRow
import app.ouilearn.ui.components.PlainRow
import app.ouilearn.ui.components.RowDivider
import app.ouilearn.ui.components.SHEET_MARGIN
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SheetTitle
import app.ouilearn.ui.components.SideBySideOrStacked
import app.ouilearn.ui.components.WindowSize
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.sheetEnd
import app.ouilearn.ui.platform.DateStyle
import app.ouilearn.ui.platform.rememberDateFormatter
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.routine_class_dates
import app.ouilearn.ui.res.routine_class_moved
import app.ouilearn.ui.res.routine_class_switch
import app.ouilearn.ui.res.routine_class_switch_note
import app.ouilearn.ui.res.routine_dates
import app.ouilearn.ui.res.routine_dates_from
import app.ouilearn.ui.res.routine_dates_its
import app.ouilearn.ui.res.routine_dates_mine
import app.ouilearn.ui.res.routine_dates_now
import app.ouilearn.ui.res.routine_ended_note
import app.ouilearn.ui.res.routine_ended_on
import app.ouilearn.ui.res.routine_no_start
import app.ouilearn.ui.res.routine_no_start_note
import app.ouilearn.ui.res.routine_start_date
import app.ouilearn.ui.res.routine_start_ends
import app.ouilearn.ui.res.routine_start_gives
import app.ouilearn.ui.res.routine_start_moves
import app.ouilearn.ui.res.routine_start_moves_off
import app.ouilearn.ui.res.routine_start_none
import app.ouilearn.ui.res.routine_started_note
import app.ouilearn.ui.res.routine_started_on
import app.ouilearn.ui.res.routine_starts
import app.ouilearn.ui.res.routine_starts_note
import app.ouilearn.ui.res.routine_starts_today
import app.ouilearn.ui.res.stats_next_month
import app.ouilearn.ui.res.stats_prev_month
import app.ouilearn.ui.theme.Spacing
import kotlin.math.abs
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource

/** Writes an epoch day with its weekday, "Monday 11 January", and with its year when that is half a year from [today] or more. */
@Composable
private fun rememberDay(today: Long): (Long) -> String {
    val write = rememberDateFormatter(DateStyle.FullDay)
    return { day ->
        val date = LocalDate.fromEpochDays(day)
        val said = write(date)
        // "Monday, January 11, 2027", but "Monday 11 January 2027".
        if (abs(day - today) < HALF_A_YEAR) said else said + (if (said.last().isDigit()) ", " else " ") + date.year
    }
}

/** "Starts Monday 11 January", or when [course] started or ended as of [today]. Null without dates. */
@Composable
internal fun startText(course: Course, today: Long): String? {
    val start = course.start ?: return null
    val end = course.end ?: return null
    val write = rememberDay(today)
    return when {
        today < start -> stringResource(Res.string.routine_starts, write(start))
        today == start -> stringResource(Res.string.routine_starts_today)
        today > end -> stringResource(Res.string.routine_ended_on, write(end))
        else -> stringResource(Res.string.routine_started_on, write(start))
    }
}

/** What the dates of [course] mean to whoever begins [today]: early, in the middle, too late, or at any time. */
@Composable
private fun startNote(course: Course, today: Long): String? {
    val start = course.start ?: return stringResource(Res.string.routine_no_start_note)
    return when {
        today < start -> course.weeks.firstOrNull { it.items.isNotEmpty() }?.let { stringResource(Res.string.routine_starts_note, it.number) }
        today > (course.end ?: start) -> stringResource(Res.string.routine_ended_note)
        else -> weekNow(course, today)?.let { stringResource(Res.string.routine_started_note, it) }
    }
}

/** When [course] starts, and what that means. With [onChange] it opens the dates to choose from. */
@Composable
internal fun StartRow(course: Course, today: Long, modifier: Modifier = Modifier, onChange: (() -> Unit)? = null) {
    val title = startText(course, today) ?: stringResource(Res.string.routine_no_start)
    val note = listOfNotNull(startNote(course, today), if (course.ofClass && course.start != null) stringResource(Res.string.routine_class_dates) else null).joinToString(" ").ifEmpty { null }
    if (onChange == null) PlainRow(Icons.Outlined.CalendarMonth, title, modifier, note) else PageRow(Icons.Outlined.CalendarMonth, title, onChange, modifier, note)
}

/** The Mondays that the course, as it is [now], can start on, a month at a time, and no dates at all, and whether they are those of a class. [onSave] gets the epoch day, or null. */
@Composable
internal fun StartSheet(now: Course, today: Long, onDismiss: () -> Unit, onSave: (Long?, ofClass: Boolean) -> Unit) {
    // As it was when the sheet opened, which still shows while it closes.
    val course = remember { now }
    // A plan that began on another day of the week has no Monday of its own to show as chosen.
    val before = course.start
    var chosen by rememberSaveable { mutableStateOf(before) }
    var ofClass by rememberSaveable { mutableStateOf(course.ofClass) }
    val changed = chosen != before || ofClass != course.ofClass
    // One that is under way shows the day it has. Once it is over, only a new start makes sense.
    val opened = LocalDate.fromEpochDays(before?.takeIf { (course.end ?: it) >= today } ?: today).let { it.year * 12 + it.month.ordinal }
    var month by rememberSaveable { mutableIntStateOf(opened) }
    val first = LocalDate(month / 12, month % 12 + 1, 1)
    val write = rememberDay(today)
    val name = rememberDateFormatter(DateStyle.MonthYear)
    AppSheet(onDismissRequest = onDismiss, title = stringResource(Res.string.routine_start_date), fullHeight = true, size = WindowSize.Compact, typed = changed) {
        val scroll = rememberScrollState()
        ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.weight(1f, fill = false).fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(start = SHEET_MARGIN, end = SHEET_MARGIN, bottom = Spacing.s)) {
                SheetTitle(Modifier.padding(bottom = Spacing.s))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { month-- }, enabled = month > FIRST_MONTH) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = stringResource(Res.string.stats_prev_month)) }
                    Text(
                        name(first),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    IconButton(onClick = { month++ }, enabled = month < LAST_MONTH) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = stringResource(Res.string.stats_next_month)) }
                }
                Column(Modifier.selectableGroup()) {
                    val monday = first.toEpochDays() + (8 - first.dayOfWeek.isoDayNumber) % 7
                    val next = first.plus(1, DateTimeUnit.MONTH).toEpochDays()
                    for (day in monday until next step 7) Choice(write(day).replaceFirstChar { it.uppercaseChar() }, chosen == day) { chosen = day }
                    RowDivider()
                    Choice(stringResource(Res.string.routine_start_none), chosen == null) { chosen = null }
                }
                Column(Modifier.padding(top = Spacing.m, bottom = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    if (course.ofClass && chosen != before) Text(stringResource(Res.string.routine_class_moved), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Outcome(course, chosen, write)
                }
                if (chosen != null) {
                    RowDivider()
                    SwitchRow(stringResource(Res.string.routine_class_switch), ofClass, stringResource(Res.string.routine_class_switch_note)) { ofClass = it }
                }
            }
        }
        // They stay in reach under what scrolls.
        SideBySideOrStacked(Modifier.fillMaxWidth().padding(start = SHEET_MARGIN, end = SHEET_MARGIN, top = Spacing.s, bottom = sheetEnd())) {
            val close = LocalCloseSheet.current
            PaleButton(stringResource(Res.string.action_cancel), onClick = { close {} })
            Button(onClick = { close { onSave(chosen, ofClass && chosen != null) } }, enabled = changed, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.action_save)) }
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, note: String? = null, onSelect: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).selectable(selected, role = Role.RadioButton, onClick = onSelect).heightIn(min = 48.dp).padding(horizontal = Spacing.m),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
) {
    RadioButton(selected = selected, onClick = null)
    Column(Modifier.padding(vertical = Spacing.xs)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        note?.let { Quiet(it) }
    }
}

/** The dates that a routine can be kept with when it arrives. */
internal enum class Dates { Its, FromNow, Mine }

/** Which dates to keep a routine with, each with the course as it is then. Nothing to choose from is not shown. */
@Composable
internal fun DatesChoice(options: Map<Dates, Course>, chosen: Dates, today: Long, modifier: Modifier = Modifier, onChoose: (Dates) -> Unit) {
    if (options.size < 2) return
    val write = rememberDay(today)
    Column(modifier) {
        GroupHeading(stringResource(Res.string.routine_dates))
        Column(Modifier.padding(top = Spacing.xs).selectableGroup()) {
            for ((dates, course) in options) {
                val label = when (dates) {
                    Dates.Its -> stringResource(Res.string.routine_dates_its)
                    Dates.FromNow -> stringResource(Res.string.routine_dates_now, course.weeks.first().number)
                    Dates.Mine -> stringResource(Res.string.routine_dates_mine)
                }
                val first = course.weeks.firstOrNull { it.start != null }
                Choice(label, chosen == dates, first?.start?.let { stringResource(Res.string.routine_dates_from, first.number, write(it)) } ?: stringResource(Res.string.routine_no_start)) { onChoose(dates) }
            }
        }
    }
}

/** What becomes of the weeks of [course] when it starts on the day [chosen]. */
@Composable
private fun Outcome(course: Course, chosen: Long?, write: (Long) -> String) {
    if (chosen == null) return Quiet(stringResource(Res.string.routine_no_start_note))
    course.startingOn(chosen).end?.let { Quiet(stringResource(Res.string.routine_start_ends, write(it))) }
    if (course.start == null) Quiet(stringResource(Res.string.routine_start_gives))
    else {
        val off = course.weeks.any { it.start != null && it.items.isEmpty() }
        Quiet(stringResource(if (off) Res.string.routine_start_moves_off else Res.string.routine_start_moves))
    }
}

private const val HALF_A_YEAR = 183L

/** The years that a message can have a date in. */
private const val FIRST_MONTH = 2000 * 12
private const val LAST_MONTH = 2198 * 12 + 11
