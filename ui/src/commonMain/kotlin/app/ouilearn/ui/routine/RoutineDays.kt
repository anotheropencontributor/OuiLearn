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

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.inWords
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.platform.DayNameStyle
import app.ouilearn.ui.platform.dayName
import app.ouilearn.ui.platform.weekStart
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.routine_every_day
import app.ouilearn.ui.res.routine_from
import app.ouilearn.ui.res.routine_on_list
import app.ouilearn.ui.res.routine_right_away
import app.ouilearn.ui.theme.Spacing
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.isoDayNumber
import org.jetbrains.compose.resources.stringResource

/** The days of the week from the locale's first, as 1 for Monday to 7 for Sunday. */
@Composable
internal fun weekDays(): List<Int> {
    val first = weekStart().isoDayNumber
    return (0 until 7).map { (first - 1 + it) % 7 + 1 }
}

/** The days of a step in words, "Every day" for all seven. */
@Composable
fun stepDays(days: Set<Int>): String = if (days == Routine.ALL_DAYS) stringResource(Res.string.routine_every_day) else routineDaysText(days)

/** [stepDays] with the names of the days written out: "Tuesday, Thursday, and Saturday". */
@Composable
internal fun stepDaysInFull(days: Set<Int>): String =
    if (days == Routine.ALL_DAYS) stringResource(Res.string.routine_every_day)
    else inWords(weekDays().filter { it in days }.map { dayName(DayOfWeek(it), DayNameStyle.Full) }).replaceFirstChar { it.uppercase() }

/** "From Saturday", for a lesson or text that has a day. */
@Composable
internal fun fromDay(isoDay: Int): String = fr(stringResource(Res.string.routine_from, dayName(DayOfWeek(isoDay), DayNameStyle.Full)))

/** When [item] is to be done, in a routine whose days are [days]. Nothing for a lesson or text whose day has come by [today]. */
@Composable
internal fun itemDays(item: RoutineItem, days: Set<Int>, today: Long?): String? =
    if (item.kind.named) item.days?.singleOrNull()?.takeUnless { today != null && (item.from ?: Long.MAX_VALUE) <= today }?.let { fromDay(it) } else stepDays(item.days ?: days)

/**
 * A round button for each day of the week. A day that is on is filled, with a thicker edge and heavier
 * letter, and a screen reader hears its whole name. With [fill] they take the whole of a line that is
 * little longer than they are, as on a phone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DayButtons(days: Set<Int>, modifier: Modifier = Modifier, fill: Boolean = false, onToggle: (Int) -> Unit) {
    BoxWithConstraints(modifier) {
        // Two rows that look alike, rather than one day alone under six.
        val rows = maxWidth < DAY * 7
        val spread = fill && !rows && maxWidth < DAY * 10
        FlowRow(
            if (spread) Modifier.fillMaxWidth() else Modifier,
            horizontalArrangement = if (spread) Arrangement.SpaceBetween else Arrangement.Start,
            maxItemsInEachRow = if (rows) 4 else 7,
        ) {
            weekDays().forEach { iso ->
                DayButton(iso, iso in days) { onToggle(iso) }
            }
        }
    }
}

@Composable
private fun DayButton(iso: Int, on: Boolean, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val spec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val container by animateColorAsState(if (on) scheme.primaryContainer else scheme.surface, spec, label = "day container")
    val content by animateColorAsState(if (on) scheme.onPrimaryContainer else scheme.onSurfaceVariant, spec, label = "day content")
    val edge by animateColorAsState(if (on) scheme.primary else scheme.outline, spec, label = "day edge")
    val whole = dayName(DayOfWeek(iso), DayNameStyle.Full)
    Box(
        Modifier.size(DAY).clip(CircleShape).toggleable(on, null, ripple(focusRingShape = CircleShape), role = Role.Checkbox) { onToggle() }.semantics { contentDescription = whole },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = container,
            contentColor = content,
            border = BorderStroke(if (on) 2.dp else 1.dp, edge),
            modifier = Modifier.size(DAY - DAY_INSET * 2),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    dayName(DayOfWeek(iso), DayNameStyle.Narrow),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
    }
}

private val DAY = 48.dp

/** The space around the circle of a day, so that the first one starts where the words do. */
internal val DAY_INSET = 4.dp

/** The first day of a lesson or text as a menu, for a line of the list on a wide page. */
@Composable
internal fun FirstDayMenu(day: Int?, onPick: (Int?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val now = stringResource(Res.string.routine_right_away)
    Box {
        OutlinedButton(onClick = { open = true }, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) {
            Text(day?.let { fromDay(it) } ?: stringResource(Res.string.routine_on_list))
            Icon(Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.padding(start = Spacing.xs))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
            (listOf<Int?>(null) + weekDays()).forEach { choice ->
                DropdownMenuItem(
                    text = { Text(choice?.let { fromDay(it) } ?: now) },
                    onClick = {
                        open = false
                        onPick(choice)
                    },
                )
            }
        }
    }
}
