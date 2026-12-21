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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.GoalProgress
import app.ouilearn.core.routine.ItemStatus
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.RoutineToday
import app.ouilearn.ui.components.Confetti
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.formatReminderTime
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.platform.DayNameStyle
import app.ouilearn.ui.platform.dayName
import app.ouilearn.ui.platform.weekStart
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.routine_celebrate
import app.ouilearn.ui.res.routine_day_done
import app.ouilearn.ui.res.routine_day_planned
import app.ouilearn.ui.res.routine_day_rest
import app.ouilearn.ui.res.routine_done_today
import app.ouilearn.ui.res.routine_edit
import app.ouilearn.ui.res.routine_goal_cards
import app.ouilearn.ui.res.routine_goal_lessons
import app.ouilearn.ui.res.routine_goal_reached
import app.ouilearn.ui.res.routine_goal_readings
import app.ouilearn.ui.res.routine_goal_reviews
import app.ouilearn.ui.res.routine_goal_routine_days
import app.ouilearn.ui.res.routine_goal_streak
import app.ouilearn.ui.res.routine_goals
import app.ouilearn.ui.res.routine_item_progress
import app.ouilearn.ui.res.routine_kind_conjugation
import app.ouilearn.ui.res.routine_kind_constructions
import app.ouilearn.ui.res.routine_kind_expressions
import app.ouilearn.ui.res.routine_kind_gender
import app.ouilearn.ui.res.routine_kind_lessons
import app.ouilearn.ui.res.routine_kind_linking
import app.ouilearn.ui.res.routine_kind_mistakes
import app.ouilearn.ui.res.routine_kind_new_words
import app.ouilearn.ui.res.routine_kind_readings
import app.ouilearn.ui.res.routine_kind_reviews
import app.ouilearn.ui.res.routine_kind_situations
import app.ouilearn.ui.res.routine_open
import app.ouilearn.ui.res.routine_reminders_at
import app.ouilearn.ui.res.routine_reminders_off
import app.ouilearn.ui.res.routine_rest_day
import app.ouilearn.ui.res.routine_setup_action
import app.ouilearn.ui.res.routine_setup_body
import app.ouilearn.ui.res.routine_setup_title
import app.ouilearn.ui.res.routine_streak
import app.ouilearn.ui.res.routine_title
import app.ouilearn.ui.res.routine_today_progress
import kotlinx.coroutines.delay
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.isoDayNumber
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun kindLabel(kind: RoutineKind): String = stringResource(kindLabelRes(kind))

/** The name of a routine item, also used by the reminders on Android and the desktop. */
fun kindLabelRes(kind: RoutineKind): StringResource =
    when (kind) {
        RoutineKind.Reviews -> Res.string.routine_kind_reviews
        RoutineKind.NewWords -> Res.string.routine_kind_new_words
        RoutineKind.LeOuLa -> Res.string.routine_kind_gender
        RoutineKind.Conjugation -> Res.string.routine_kind_conjugation
        RoutineKind.Expressions -> Res.string.routine_kind_expressions
        RoutineKind.Constructions -> Res.string.routine_kind_constructions
        RoutineKind.LinkingWords -> Res.string.routine_kind_linking
        RoutineKind.Lessons -> Res.string.routine_kind_lessons
        RoutineKind.Readings -> Res.string.routine_kind_readings
        RoutineKind.Mistakes -> Res.string.routine_kind_mistakes
        RoutineKind.Situations -> Res.string.routine_kind_situations
    }

@Composable
fun goalLabel(kind: GoalKind): String = stringResource(
    when (kind) {
        GoalKind.CardsLearned -> Res.string.routine_goal_cards
        GoalKind.StreakDays -> Res.string.routine_goal_streak
        GoalKind.Lessons -> Res.string.routine_goal_lessons
        GoalKind.Readings -> Res.string.routine_goal_readings
        GoalKind.Reviews -> Res.string.routine_goal_reviews
        GoalKind.RoutineDays -> Res.string.routine_goal_routine_days
    },
)

/** The days of a routine, short and in the locale's week order: "Mon, Wed, Fri". */
@Composable
fun routineDaysText(days: Set<Int>): String {
    val first = weekStart().isoDayNumber
    return (0 until 7).map { (first - 1 + it) % 7 + 1 }.filter { it in days }
        .map { dayName(DayOfWeek(it), DayNameStyle.Short) }.joinToString(", ")
}

/**
 * The routine at the top of Progress: this week's days, today's items with how far each is, the run
 * of routine days, long-term goals and the reminders. Tapping an item opens that activity.
 */
@Composable
fun RoutineCard(
    today: RoutineToday?,
    goals: List<GoalProgress>,
    remindersOn: Boolean,
    reminderTimes: List<Int>,
    onOpen: (RoutineKind) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = today ?: return
    if (!t.routine.enabled) {
        SetUpCard(onEdit, modifier)
        return
    }
    val status = t.status
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.routine_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                Tip(stringResource(Res.string.routine_edit)) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(Res.string.routine_edit))
                    }
                }
            }
            WeekStrip(t)
            when {
                !status.routineDay -> Text(
                    stringResource(Res.string.routine_rest_day, routineDaysText(t.routine.days)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                status.complete -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Celebration, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        stringResource(Res.string.routine_done_today),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                else -> Text(
                    status.items.count { it.complete }.let { done -> pluralStringResource(Res.plurals.routine_today_progress, done, done, status.items.size) },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            // The rows' padding reaches past the card's text column, so their words line up with the title.
            Column(Modifier.bleed(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                status.items.forEach { ItemRow(it, muted = !status.routineDay, onOpen = { onOpen(it.item.kind) }) }
            }
            if (t.streak > 0) {
                Text(
                    pluralStringResource(Res.plurals.routine_streak, t.streak, grouped(t.streak)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (goals.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    stringResource(Res.string.routine_goals),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.semantics { heading() },
                )
                goals.forEach { GoalRow(it) }
            }
            HorizontalDivider()
            TextButton(onClick = onEdit, modifier = Modifier.bleed(12.dp).heightIn(min = 48.dp)) {
                Icon(
                    if (remindersOn) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                val times = reminderTimes.map { formatReminderTime(it) }.joinToString(", ")
                Text(
                    if (remindersOn) {
                        stringResource(Res.string.routine_reminders_at, times)
                    } else {
                        stringResource(Res.string.routine_reminders_off)
                    },
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun SetUpCard(onEdit: () -> Unit, modifier: Modifier) {
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(Res.string.routine_setup_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(Res.string.routine_setup_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onEdit, shapes = pressShapes()) { Text(stringResource(Res.string.routine_setup_action)) }
        }
    }
}

/** This week, one circle a day: filled with a tick when the routine was done, outlined on routine days. */
@Composable
private fun WeekStrip(t: RoutineToday) {
    val first = weekStart().isoDayNumber
    val start = t.today - ((t.isoDay - first + 7) % 7)
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (i in 0 until 7) {
            val day = start + i
            val iso = Routine.isoDayOf(day)
            val name = DayOfWeek(iso)
            val done = day in t.doneDays
            val planned = t.routine.isRoutineDay(iso)
            val isToday = day == t.today
            val description = stringResource(
                when {
                    done -> Res.string.routine_day_done
                    planned -> Res.string.routine_day_planned
                    else -> Res.string.routine_day_rest
                },
                dayName(name, DayNameStyle.Full),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.clearAndSetSemantics { contentDescription = description },
            ) {
                Text(
                    dayName(name, DayNameStyle.Narrow),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = if (planned) scheme.onSurface else scheme.onSurfaceVariant.copy(alpha = 0.6f),
                )
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .then(
                            when {
                                done -> Modifier.background(scheme.primary)
                                planned -> Modifier.border(BorderStroke(if (isToday) 3.dp else 1.5.dp, scheme.primary), CircleShape)
                                else -> Modifier.background(scheme.surfaceContainerHighest.copy(alpha = 0.6f))
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ItemRow(status: ItemStatus, muted: Boolean, onOpen: () -> Unit) {
    val label = kindLabel(status.item.kind)
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = stringResource(Res.string.routine_open, label), onClick = onOpen)
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (muted) scheme.onSurfaceVariant else scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (status.complete) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = stringResource(Res.string.routine_goal_reached), tint = scheme.primary, modifier = Modifier.size(20.dp))
                Text(
                    grouped(status.done),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                    modifier = Modifier.padding(start = 4.dp),
                )
            } else {
                Text(
                    stringResource(Res.string.routine_item_progress, grouped(status.done), grouped(status.item.target)),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        LinearProgressIndicator(
            progress = { status.fraction },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = if (muted) scheme.outline else scheme.primary,
            trackColor = scheme.surfaceContainerHighest,
            drawStopIndicator = {},
        )
    }
}

@Composable
private fun GoalRow(p: GoalProgress) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(goalLabel(p.goal.kind), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                if (p.complete) stringResource(Res.string.routine_goal_reached)
                else stringResource(Res.string.routine_item_progress, grouped(p.value), grouped(p.goal.target)),
                style = MaterialTheme.typography.labelLarge,
                color = if (p.complete) scheme.primary else scheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { p.fraction },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
            color = scheme.tertiary,
            trackColor = scheme.surfaceContainerHighest,
            drawStopIndicator = {},
        )
    }
}

/**
 * Confetti and a short note over any screen, once a study day, the moment the whole routine is done.
 * Follows the routine's own confetti switch and the app's celebrations setting.
 */
@Composable
fun RoutineCelebration() {
    val container = appContainer()
    val settings by container.settingsState.collectAsStateWithLifecycle()
    val haptics = rememberHaptics(settings?.haptics ?: true)
    var shown by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) {
        container.routine.completed.collect { day ->
            val s = container.settingsState.value ?: return@collect
            if (!s.routine.confetti || !s.celebrations || container.activityProgress.celebratedDay == day) return@collect
            container.activityProgress.markCelebrated(day)
            shown = day
        }
    }
    val day = shown ?: return
    LaunchedEffect(day) {
        haptics.confirm()
        delay(CELEBRATION_MS)
        shown = null
    }
    Box(Modifier.fillMaxSize()) {
        Confetti(trigger = "routine-$day", modifier = Modifier.fillMaxSize())
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 16.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Celebration, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                Text(
                    stringResource(Res.string.routine_celebrate),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

private const val CELEBRATION_MS = 3_500L
