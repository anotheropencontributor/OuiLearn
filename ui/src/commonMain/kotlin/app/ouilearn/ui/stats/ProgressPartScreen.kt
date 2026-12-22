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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.goalProgress
import app.ouilearn.data.Maturity
import app.ouilearn.data.Overview
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.RewardsBreakdownSheet
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.rememberEntrance
import app.ouilearn.ui.components.rememberGrowth
import app.ouilearn.ui.platform.DateStyle
import app.ouilearn.ui.platform.percent
import app.ouilearn.ui.platform.rememberDateFormatter
import app.ouilearn.ui.platform.today
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.info_reading_title
import app.ouilearn.ui.res.lessons_points
import app.ouilearn.ui.res.lessons_stars_total
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.progress_history
import app.ouilearn.ui.res.progress_lessons_reading
import app.ouilearn.ui.res.routine_title
import app.ouilearn.ui.res.stats_30_days_ago
import app.ouilearn.ui.res.stats_best_streak
import app.ouilearn.ui.res.stats_forecast
import app.ouilearn.ui.res.stats_in_14_days
import app.ouilearn.ui.res.stats_last_30
import app.ouilearn.ui.res.stats_lessons
import app.ouilearn.ui.res.stats_minutes
import app.ouilearn.ui.res.stats_retention
import app.ouilearn.ui.res.stats_reviews
import app.ouilearn.ui.res.stats_rewards_breakdown
import app.ouilearn.ui.res.stats_rewards_title
import app.ouilearn.ui.res.stats_streak
import app.ouilearn.ui.routine.RoutineCard
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The pages one tap down from Progress. */
enum class ProgressPart { History, LessonsAndReading, Routine }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressPartScreen(part: ProgressPart, onBack: () -> Unit, onEditRoutine: () -> Unit, onOpenRoutineItem: (RoutineKind) -> Unit) {
    val vm = statsViewModel()
    val data by vm.overview.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val o = data
    val s = settings
    val title = stringResource(
        when (part) {
            ProgressPart.History -> Res.string.progress_history
            ProgressPart.LessonsAndReading -> Res.string.progress_lessons_reading
            ProgressPart.Routine -> Res.string.routine_title
        },
    )
    val bar: @Composable () -> Unit = {
        ScreenBar(title, onBack = onBack) {
            TopAppBar(
                title = { BarTitle(title) },
                navigationIcon = {
                    val back = stringResource(Res.string.action_back)
                    Tip(back) { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = back) } }
                },
            )
        }
    }
    val ready = o != null && s != null
    when (part) {
        ProgressPart.History -> ProgressFrame(bar, tab = false, ready, left = { if (o != null) HistoryFigures(o) }, right = { if (o != null) HistoryCharts(o) })
        ProgressPart.LessonsAndReading -> {
            val lessons by vm.lessons.collectAsStateWithLifecycle()
            val texts by vm.texts.collectAsStateWithLifecycle()
            ProgressFrame(
                bar,
                tab = false,
                ready,
                left = {
                    SharesPanel(stringResource(Res.string.stats_lessons), lessons, onOpen = { onOpenRoutineItem(RoutineKind.Lessons) }, Modifier.entrance(rememberEntrance(0)))
                },
                right = {
                    SharesPanel(stringResource(Res.string.info_reading_title), texts, onOpen = { onOpenRoutineItem(RoutineKind.Readings) }, Modifier.entrance(rememberEntrance(1)))
                    if (o != null && s?.lessonRewards == true) RewardsPanel(vm, o.totalReviews, Modifier.entrance(rememberEntrance(2)))
                },
            )
        }
        ProgressPart.Routine -> {
            val routine by vm.routine.collectAsStateWithLifecycle()
            val lessons by vm.lessons.collectAsStateWithLifecycle()
            val activity by vm.activityTotals.collectAsStateWithLifecycle()
            ProgressFrame(bar, tab = false, ready, left = {
                if (o != null && s != null) {
                    val learned = (o.counts[Maturity.Young] ?: 0) + (o.counts[Maturity.Mature] ?: 0) +
                        (o.counts[Maturity.Mastered] ?: 0) + (o.counts[Maturity.Shaky] ?: 0)
                    val totals = mapOf(
                        GoalKind.CardsLearned to learned,
                        GoalKind.StreakDays to o.streak.current,
                        GoalKind.Lessons to lessons.sumOf { it.done },
                        GoalKind.Readings to activity.readingsDone.size,
                        GoalKind.Reviews to o.totalReviews,
                        GoalKind.RoutineDays to (routine?.doneDays?.size ?: 0),
                        GoalKind.WordsKnown to o.wordsKnown,
                    )
                    RoutineCard(
                        today = routine,
                        goals = s.routine.goalProgress(totals),
                        remindersOn = s.remindersEnabled,
                        reminderTimes = s.reminderTimes,
                        onOpen = onOpenRoutineItem,
                        onEdit = onEditRoutine,
                        modifier = Modifier.entrance(rememberEntrance(0)),
                    )
                }
            })
        }
    }
}

@Composable
private fun HistoryFigures(o: Overview) {
    CalendarCard(o.calendar, o.goalDays, Modifier.entrance(rememberEntrance(0)))
    Row(Modifier.height(IntrinsicSize.Min).entrance(rememberEntrance(1)), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Figure(stringResource(Res.string.stats_streak), grouped(o.streak.current), Modifier.weight(1f).fillMaxHeight())
        Figure(stringResource(Res.string.stats_best_streak), grouped(o.streak.best), Modifier.weight(1f).fillMaxHeight())
        Figure(stringResource(Res.string.stats_retention), o.retention?.let { percent(it) } ?: "–", Modifier.weight(1f).fillMaxHeight())
    }
    Row(Modifier.height(IntrinsicSize.Min).entrance(rememberEntrance(1)), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Figure(stringResource(Res.string.stats_reviews), grouped(o.totalReviews), Modifier.weight(1f).fillMaxHeight())
        Figure(stringResource(Res.string.stats_minutes), grouped(o.minutesStudied.toInt()), Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun HistoryCharts(o: Overview) {
    val shortDate = rememberDateFormatter(DateStyle.DayMonth)
    val today = o.daily.lastOrNull()?.first ?: today()
    LastDaysCard(o, Modifier.entrance(rememberEntrance(2)))
    val forecastDates = List(o.forecast.size) { today.plus(it, DateTimeUnit.DAY) }
    ChartCard(
        title = stringResource(Res.string.stats_forecast),
        values = o.forecast,
        labels = forecastDates.map(shortDate),
        color = MaterialTheme.colorScheme.tertiary,
        startLabel = stringResource(Res.string.nav_today),
        midLabel = forecastDates.getOrNull(forecastDates.size / 2)?.let(shortDate).orEmpty(),
        endLabel = forecastDates.lastOrNull()?.let(shortDate) ?: stringResource(Res.string.stats_in_14_days),
        goalLine = null,
        modifier = Modifier.entrance(rememberEntrance(3)),
    )
    CardsCard(o.counts, Modifier.entrance(rememberEntrance(4)))
}

/** What is done at each level, out of all there is. The panel opens the list. */
@Composable
private fun SharesPanel(title: String, shares: List<LevelShare>, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    if (shares.isEmpty()) return
    val growth = rememberGrowth(durationMs = 800)
    Panel(onClick = onOpen, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
                Chevron()
            }
            shares.forEach { LevelRow(it.level.name, it.done, 0, it.total) { growth.value } }
        }
    }
}

@Composable
private fun RewardsPanel(vm: StatsViewModel, reviews: Int, modifier: Modifier = Modifier) {
    val lessonRewards by vm.lessonRewardsTotals.collectAsStateWithLifecycle()
    val activity by vm.activityTotals.collectAsStateWithLifecycle()
    var showRewards by rememberSaveable { mutableStateOf(false) }
    val points = reviews * 2 + lessonRewards.first + activity.practicePoints
    val stars = lessonRewards.second + activity.practiceStars
    Panel(onClick = { showRewards = true }, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(Res.string.stats_rewards_title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Text(
                    pluralStringResource(Res.plurals.lessons_points, points, grouped(points)) + " · " +
                        pluralStringResource(Res.plurals.lessons_stars_total, stars, grouped(stars)),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(stringResource(Res.string.stats_rewards_breakdown), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Chevron()
        }
    }
    if (showRewards) RewardsBreakdownSheet(onDismiss = { showRewards = false })
}

/** The reviews of the last thirty days. */
@Composable
internal fun LastDaysCard(o: Overview, modifier: Modifier = Modifier) {
    val shortDate = rememberDateFormatter(DateStyle.DayMonth)
    val dates = o.daily.map { it.first }
    ChartCard(
        title = stringResource(Res.string.stats_last_30),
        values = o.daily.map { it.second },
        labels = dates.map(shortDate),
        color = MaterialTheme.colorScheme.primary,
        startLabel = dates.firstOrNull()?.let(shortDate) ?: stringResource(Res.string.stats_30_days_ago),
        midLabel = dates.getOrNull(dates.size / 2)?.let(shortDate).orEmpty(),
        endLabel = stringResource(Res.string.nav_today),
        goalLine = o.dailyGoal,
        modifier = modifier,
    )
}
