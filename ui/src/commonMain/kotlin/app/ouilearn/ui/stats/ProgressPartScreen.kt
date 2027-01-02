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
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.Overview
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.RewardsBreakdownSheet
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.collectOnceInPlace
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
import app.ouilearn.ui.res.stats_30_days_ago
import app.ouilearn.ui.res.stats_best_streak
import app.ouilearn.ui.res.stats_forecast
import app.ouilearn.ui.res.stats_in_14_days
import app.ouilearn.ui.res.stats_last_30
import app.ouilearn.ui.res.stats_lessons
import app.ouilearn.ui.res.stats_hours_all
import app.ouilearn.ui.res.stats_minutes_all
import app.ouilearn.ui.res.stats_retention
import app.ouilearn.ui.res.stats_reviews_all
import app.ouilearn.ui.res.stats_rewards_breakdown
import app.ouilearn.ui.res.stats_rewards_title
import app.ouilearn.ui.res.stats_streak
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The pages one tap down from Progress. */
enum class ProgressPart { History, LessonsAndReading }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressPartScreen(part: ProgressPart, onBack: () -> Unit, onOpenRoutineItem: (RoutineKind) -> Unit) {
    val vm = statsViewModel()
    val data by vm.overview.collectOnceInPlace(saved = false) { it != null }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val o = data
    val s = settings
    val title = stringResource(
        when (part) {
            ProgressPart.History -> Res.string.progress_history
            ProgressPart.LessonsAndReading -> Res.string.progress_lessons_reading
        },
    )
    val bar: @Composable () -> Unit = {
        ScreenBar(title, onBack = onBack) { barActions ->
            TopAppBar(
                title = { BarTitle(title) },
                actions = barActions,
                navigationIcon = {
                    val back = stringResource(Res.string.action_back)
                    Tip(back) { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = back) } }
                },
            )
        }
    }
    val ready = o != null && s != null
    ComeInWith(ready)
    val place = rememberCalendarPlace()
    when (part) {
        ProgressPart.History -> ProgressFrame(bar, tab = false, ready, left = {
            if (o != null) {
                CalendarCard(o, place, Modifier.entrance(rememberEntrance(0)))
                Figures(o)
            }
        }, right = {
            if (o != null) {
                LastDaysCard(o, Modifier.entrance(rememberEntrance(2)))
                ForecastCard(o)
                CardsCard(o.counts, Modifier.entrance(rememberEntrance(4)))
            }
        }, three = listOf(
            { if (o != null) CalendarCard(o, place, Modifier.entrance(rememberEntrance(0))) },
            {
                if (o != null) {
                    Figures(o)
                    CardsCard(o.counts, Modifier.entrance(rememberEntrance(4)))
                }
            },
            {
                if (o != null) {
                    LastDaysCard(o, Modifier.entrance(rememberEntrance(2)))
                    ForecastCard(o)
                }
            },
        ))
        ProgressPart.LessonsAndReading -> {
            val lessons by vm.lessons.collectOnceInPlace(saved = false) { it != null }
            val texts by vm.texts.collectOnceInPlace(saved = false) { it != null }
            ComeInWith(ready = lessons != null && texts != null)
            ProgressFrame(
                bar,
                tab = false,
                ready && lessons != null && texts != null,
                left = {
                    SharesPanel(stringResource(Res.string.stats_lessons), lessons.orEmpty(), onOpen = { onOpenRoutineItem(RoutineKind.Lessons) }, Modifier.entrance(rememberEntrance(0)))
                },
                right = {
                    SharesPanel(stringResource(Res.string.info_reading_title), texts.orEmpty(), onOpen = { onOpenRoutineItem(RoutineKind.Readings) }, Modifier.entrance(rememberEntrance(1)))
                    if (o != null && s?.lessonRewards == true) RewardsPanel(vm, o.totalReviews, Modifier.entrance(rememberEntrance(2)))
                },
            )
        }
    }
}

/** From this many hours on, the time studied is given in hours. */
private const val HOURS_FROM = 10

@Composable
private fun Figures(o: Overview) {
    Row(Modifier.height(IntrinsicSize.Min).entrance(rememberEntrance(1)), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Figure(stringResource(Res.string.stats_streak), grouped(o.streak.current), Modifier.weight(1f).fillMaxHeight())
        Figure(stringResource(Res.string.stats_best_streak), grouped(o.streak.best), Modifier.weight(1f).fillMaxHeight())
        Figure(stringResource(Res.string.stats_retention), o.retention?.let { percent(it) } ?: "–", Modifier.weight(1f).fillMaxHeight())
    }
    Row(Modifier.height(IntrinsicSize.Min).entrance(rememberEntrance(1)), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Figure(stringResource(Res.string.stats_reviews_all), grouped(o.totalReviews), Modifier.weight(1f).fillMaxHeight())
        // Thousands of minutes say little, and a few hours would stand still for days.
        val hours = o.minutesStudied >= HOURS_FROM * 60
        Figure(
            stringResource(if (hours) Res.string.stats_hours_all else Res.string.stats_minutes_all),
            grouped((if (hours) o.minutesStudied / 60 else o.minutesStudied).toInt()),
            Modifier.weight(1f).fillMaxHeight(),
        )
    }
}

/** The reviews that come up in the next two weeks. */
@Composable
internal fun ForecastCard(o: Overview) {
    val shortDate = rememberDateFormatter(DateStyle.DayMonth)
    val today = o.daily.lastOrNull()?.first ?: today()
    val forecastDates = List(o.forecast.size) { today.plus(it, DateTimeUnit.DAY) }
    ChartCard(
        title = stringResource(Res.string.stats_forecast),
        values = o.forecast,
        labels = forecastDates.map(shortDate),
        color = comingFill(),
        startLabel = stringResource(Res.string.nav_today),
        midLabel = forecastDates.getOrNull(forecastDates.size / 2)?.let(shortDate).orEmpty(),
        endLabel = forecastDates.lastOrNull()?.let(shortDate) ?: stringResource(Res.string.stats_in_14_days),
        goalLine = null,
        modifier = Modifier.entrance(rememberEntrance(3)),
    )
}

/** What is done at each level, out of all there is. The panel opens the list. */
@Composable
internal fun SharesPanel(title: String, shares: List<LevelShare>, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    if (shares.isEmpty()) return
    val growth = rememberGrowth(durationMs = 800)
    Panel(onClick = onOpen, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
                Chevron()
            }
            val room = shareRoom(shares.map { it.done to it.total })
            shares.forEach { LevelRow(it.level.name, it.done, 0, it.total, room) { growth.value } }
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
                Text(stringResource(Res.string.stats_rewards_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(
                    pluralStringResource(Res.plurals.lessons_points, points, grouped(points)) + " · " +
                        pluralStringResource(Res.plurals.lessons_stars_total, stars, grouped(stars)),
                    style = MaterialTheme.typography.bodyLarge,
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
