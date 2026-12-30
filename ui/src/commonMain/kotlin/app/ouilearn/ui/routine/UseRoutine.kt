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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.routine.fullestDay
import app.ouilearn.data.KeptCourse
import app.ouilearn.data.Settings
import app.ouilearn.data.goesBeside
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.SideBySideOrStacked
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.routine_use
import app.ouilearn.ui.res.routine_use_beside
import app.ouilearn.ui.res.routine_use_beside_others
import app.ouilearn.ui.res.routine_use_beside_own
import app.ouilearn.ui.res.routine_use_instead
import app.ouilearn.ui.res.routine_use_instead_own
import app.ouilearn.ui.res.routine_use_week
import app.ouilearn.ui.res.routine_use_week_beside
import app.ouilearn.ui.res.routine_use_week_beside_others
import app.ouilearn.ui.res.routine_use_week_beside_own
import app.ouilearn.ui.res.routine_use_week_instead
import app.ouilearn.ui.res.routine_use_week_instead_own
import app.ouilearn.ui.res.routines_fullest_day
import app.ouilearn.ui.res.routines_full
import app.ouilearn.ui.res.routines_most
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The buttons that use [plan], a [week] of a routine or a whole one: beside what is in use, or instead of it while that
 * is one routine. A new week goes in the place of the last one, and so does a routine that [replaces] an older version,
 * each with one button. [more] stand under them or next to the second one, and a line under all says what comes of it, by default [note].
 */
@Composable
internal fun UseButtons(
    s: Settings,
    plan: Routine,
    courses: List<KeptCourse>,
    done: Set<RoutineStep>,
    note: String?,
    week: Int? = null,
    replaces: Boolean = false,
    fill: Boolean = true,
    more: List<@Composable () -> Unit> = emptyList(),
    onUse: (beside: Boolean) -> Unit,
) {
    val joins = !replaces && s.goesBeside(plan)
    val alone = s.besideRoutines.isEmpty()
    val name = s.routine.name?.let { fr(it) }
    val room = courses.haveRoom(s, plan, beside = joins) || replaces
    val label = when {
        !joins -> useText(week, null, Res.string.routine_use, Res.string.routine_use_week)
        !alone -> useText(week, null, Res.string.routine_use_beside_others, Res.string.routine_use_week_beside_others)
        name != null -> useText(week, name, Res.string.routine_use_beside, Res.string.routine_use_week_beside)
        else -> useText(week, null, Res.string.routine_use_beside_own, Res.string.routine_use_week_beside_own)
    }
    val width = if (fill) Modifier.fillMaxWidth() else Modifier
    val use = @Composable { Button(onClick = { onUse(joins) }, enabled = room, shapes = pressShapes(), modifier = width.heightIn(min = 48.dp)) { Text(label, textAlign = TextAlign.Center) } }
    val instead: (@Composable () -> Unit)? = if (!joins || !alone) null else {
        {
            val text = if (name != null) useText(week, name, Res.string.routine_use_instead, Res.string.routine_use_week_instead) else useText(week, null, Res.string.routine_use_instead_own, Res.string.routine_use_week_instead_own)
            PaleButton(text, enabled = courses.haveRoom(s, plan, beside = false)) { onUse(false) }
        }
    }
    if (week != null && !joins) {
        // The name of the button is short here, so one row has room for both.
        SideBySideOrStacked(width, fill = fill) {
            use()
            more.forEach { it() }
        }
    } else if (instead != null && LocalWideLayout.current) {
        use()
        SideBySideOrStacked(width, fill = fill) {
            instead()
            more.forEach { it() }
        }
    } else {
        use()
        if (instead != null) SideBySideOrStacked(width, fill = fill) { instead() }
        if (more.isNotEmpty()) SideBySideOrStacked(width, fill = fill) { more.forEach { it() } }
    }
    val align = if (fill) TextAlign.Center else null
    when {
        joins && s.routinesInUse.size >= Routine.MAX_IN_USE -> Quiet(stringResource(Res.string.routines_most, Routine.MAX_IN_USE), align = align)
        !room -> Quiet(stringResource(Res.string.routines_full, Routine.MAX_SAVED), align = align)
        else -> {
            val line = if (joins) fullestDayText(s, plan, done) else note
            if (line != null) if (fill) FootNote(line) else Quiet(line)
        }
    }
}

/** What [UseButtons] says of a [plan] that goes beside others, where a page scrolls in very large text and the buttons leave it out. */
@Composable
internal fun ScrolledFullestDay(s: Settings, plan: Routine, done: Set<RoutineStep>) {
    if (s.goesBeside(plan) && s.routinesInUse.size < Routine.MAX_IN_USE) ScrolledNote(fullestDayText(s, plan, done))
}

@Composable
private fun fullestDayText(s: Settings, plan: Routine, done: Set<RoutineStep>): String =
    fullestDay(s.routinesInUse + plan, done).let { pluralStringResource(Res.plurals.routines_fullest_day, it, it) }

/** [whole], or [ofWeek] with the number of the [week], and the [name] of the routine in use where they have one. */
@Composable
private fun useText(week: Int?, name: String?, whole: StringResource, ofWeek: StringResource): String =
    if (week != null) if (name != null) stringResource(ofWeek, week, name) else stringResource(ofWeek, week)
    else if (name != null) stringResource(whole, name) else stringResource(whole)
