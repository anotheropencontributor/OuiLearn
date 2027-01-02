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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.ui.components.Confetti
import app.ouilearn.ui.components.GoalNote
import app.ouilearn.ui.components.PassingNote
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.platform.DayNameStyle
import app.ouilearn.ui.platform.dayName
import app.ouilearn.ui.platform.weekStart
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.routine_celebrate
import app.ouilearn.ui.res.routine_celebrate_left
import app.ouilearn.ui.res.routine_goal_cards
import app.ouilearn.ui.res.routine_goal_lessons
import app.ouilearn.ui.res.routine_goal_readings
import app.ouilearn.ui.res.routine_goal_reviews
import app.ouilearn.ui.res.routine_goal_routine_days
import app.ouilearn.ui.res.routine_goal_streak
import app.ouilearn.ui.res.routine_goal_words
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.isoDayNumber
import org.jetbrains.compose.resources.stringResource

@Composable
fun kindLabel(kind: RoutineKind): String = stringResource(kind.activity.counted)

@Composable
fun goalLabel(kind: GoalKind): String = stringResource(
    when (kind) {
        GoalKind.CardsLearned -> Res.string.routine_goal_cards
        GoalKind.StreakDays -> Res.string.routine_goal_streak
        GoalKind.Lessons -> Res.string.routine_goal_lessons
        GoalKind.Readings -> Res.string.routine_goal_readings
        GoalKind.Reviews -> Res.string.routine_goal_reviews
        GoalKind.RoutineDays -> Res.string.routine_goal_routine_days
        GoalKind.WordsKnown -> Res.string.routine_goal_words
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
 * Confetti and a short note over any screen, once a study day, the moment the whole routine is done.
 * **Confetti** in Settings turns it off, with the app's other confetti.
 */
@Composable
fun RoutineCelebration() {
    val container = appContainer()
    val settings by container.settingsState.collectAsStateWithLifecycle()
    val haptics = rememberHaptics(settings?.haptics ?: true)
    var shown by remember { mutableStateOf<Long?>(null) }
    // A lesson or text doesn't hold up the day, but one that waits isn't done.
    var left by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        container.routine.completed.collect { day ->
            val s = container.settingsState.value ?: return@collect
            if (!s.celebrations || container.activityProgress.celebratedDay == day) return@collect
            container.activityProgress.markCelebrated(day)
            // The answer that ends the routine can reach the day's goal too. Its note comes a moment later, and goes first.
            delay(GOAL_NOTE_MS)
            snapshotFlow { GoalNote.shown }.first { !it }
            left = container.routine.today.value?.status?.items.orEmpty().any { it.item.kind.named && !it.complete }
            shown = day
        }
    }
    // This is there on every page, so a learner who comes back in the morning finds the new day's routine.
    LifecycleResumeEffect(container) {
        container.lookAtClock()
        onPauseOrDispose {}
    }
    // On a slow phone the goal's note can come after this one. This one then makes way, and has its time again after it.
    val day = shown.takeUnless { GoalNote.shown }
    // The paper falls on after the note has gone, and only once.
    var burst by remember { mutableStateOf<Long?>(null) }
    if (day != null) burst = day
    LaunchedEffect(burst) { if (burst != null) haptics.confirm() }
    LaunchedEffect(day) {
        if (day == null) return@LaunchedEffect
        delay(CELEBRATION_MS)
        shown = null
    }
    Box(Modifier.fillMaxSize()) {
        burst?.let { Confetti(trigger = "routine-$it", modifier = Modifier.fillMaxSize()) }
        PassingNote(day, Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top)).padding(start = 16.dp, top = 16.dp, end = 16.dp)) { RoutineDone(left) }
    }
}

@Composable
private fun RoutineDone(left: Boolean) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.Celebration, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                stringResource(if (left) Res.string.routine_celebrate_left else Res.string.routine_celebrate),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

private const val CELEBRATION_MS = 3_500L

/** Long enough for the note about the goal to come in. */
private const val GOAL_NOTE_MS = 500L
