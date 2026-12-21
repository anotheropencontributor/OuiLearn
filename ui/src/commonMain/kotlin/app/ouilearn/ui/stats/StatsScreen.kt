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

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import app.ouilearn.ui.components.followsTabs
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.ReadableWidth
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.routine.GoalKind
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.goalProgress
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.LessonProgress
import app.ouilearn.data.Maturity
import app.ouilearn.data.Overview
import app.ouilearn.data.RoutineTracker
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StatsRepository
import app.ouilearn.data.db.HardWord
import app.ouilearn.data.db.LevelCount
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.components.WordMenu
import app.ouilearn.ui.components.WordMenuState
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.WholeWords
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.rememberEntrance
import app.ouilearn.ui.components.rememberGrowth
import app.ouilearn.ui.platform.DateStyle
import app.ouilearn.ui.platform.DayNameStyle
import app.ouilearn.ui.platform.dayName
import app.ouilearn.ui.platform.percent
import app.ouilearn.ui.platform.rememberDateFormatter
import app.ouilearn.ui.platform.today
import app.ouilearn.ui.platform.weekStart
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.lessons_points
import app.ouilearn.ui.res.lessons_stars_total
import app.ouilearn.ui.res.maturity_mature
import app.ouilearn.ui.res.maturity_young
import app.ouilearn.ui.res.nav_progress
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.routine_goal_readings
import app.ouilearn.ui.res.stats_30_days_ago
import app.ouilearn.ui.res.stats_best_streak
import app.ouilearn.ui.res.stats_by_level
import app.ouilearn.ui.res.stats_calendar
import app.ouilearn.ui.res.stats_calendar_goal_met
import app.ouilearn.ui.res.stats_calendar_studied
import app.ouilearn.ui.res.stats_cards
import app.ouilearn.ui.res.stats_chart_summary
import app.ouilearn.ui.res.stats_days_studied
import app.ouilearn.ui.res.stats_forecast
import app.ouilearn.ui.res.stats_goal_line_legend
import app.ouilearn.ui.res.stats_hard
import app.ouilearn.ui.res.stats_hard_help
import app.ouilearn.ui.res.stats_in_14_days
import app.ouilearn.ui.res.stats_last_30
import app.ouilearn.ui.res.stats_lessons
import app.ouilearn.ui.res.stats_minutes
import app.ouilearn.ui.res.stats_misses
import app.ouilearn.ui.res.stats_next_month
import app.ouilearn.ui.res.stats_prev_month
import app.ouilearn.ui.res.stats_retention
import app.ouilearn.ui.res.stats_reviews
import app.ouilearn.ui.res.stats_rewards_breakdown
import app.ouilearn.ui.res.stats_rewards_title
import app.ouilearn.ui.res.stats_streak
import app.ouilearn.ui.res.stats_tap_day_hint
import app.ouilearn.ui.res.status_ignored
import app.ouilearn.ui.res.status_learning
import app.ouilearn.ui.res.status_mastered
import app.ouilearn.ui.res.status_new
import app.ouilearn.ui.res.status_shaky
import app.ouilearn.ui.routine.RoutineCard
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

class StatsViewModel(
    private val activityProgress: ActivityProgress,
    private val content: ContentRepository,
    private val lessonProgress: LessonProgress,
    private val routineTracker: RoutineTracker,
    private val settingsRepo: SettingsRepository,
    private val stats: StatsRepository,
) : ViewModel() {
    val overview: StateFlow<Overview?> = stats.overview()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val settings: StateFlow<Settings?> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lessonsDone: StateFlow<Pair<Int, Int>> = combine(
        lessonProgress.records,
        lessonProgress.marks,
        flow { emit(content.lessons().lessons.map { it.id }.toSet()) },
    ) { records, marks, ids -> app.ouilearn.data.LessonProgress.done(records, marks).count { it in ids } to ids.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0 to 0)

    /** How many texts Reading has, to show how many of them are read. */
    val readingsTotal: StateFlow<Int> = flow { emit(content.reading().texts.size) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val lessonRewardsTotals: StateFlow<Pair<Int, Int>> = lessonProgress.records
        .map { records -> records.values.sumOf { it.points } to records.values.sumOf { it.stars } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0 to 0)

    val activityTotals: StateFlow<app.ouilearn.data.ActivityTotals> = activityProgress.totals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), app.ouilearn.data.ActivityTotals())

    val routine: StateFlow<app.ouilearn.data.RoutineToday?> = routineTracker.today

    fun updateSettings(transform: (Settings) -> Settings) = viewModelScope.launch {
        settingsRepo.update(transform)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    onOpenEntry: (String) -> Unit = {},
    onEditRoutine: () -> Unit = {},
    onOpenRoutineItem: (RoutineKind) -> Unit = {},
) {
    val vm = appViewModel { StatsViewModel(it.activityProgress, it.content, it.lessonProgress, it.routine, it.settings, it.stats) }
    val data by vm.overview.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val lessonsDone by vm.lessonsDone.collectAsStateWithLifecycle()
    val readingsTotal by vm.readingsTotal.collectAsStateWithLifecycle()
    val lessonRewards by vm.lessonRewardsTotals.collectAsStateWithLifecycle()
    val activity by vm.activityTotals.collectAsStateWithLifecycle()
    val routineToday by vm.routine.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
    // With room for two columns, the charts stand beside the routine and the figures.
    val twoColumns = LocalWideLayout.current && maxWidth >= TWO_COLUMN_WIDTH
    PageColumn(if (twoColumns) TWO_COLUMN_MAX_WIDTH else ReadableWidth) {
    PageScaffold(
        topBar = {
            val title = stringResource(Res.string.nav_progress)
            ScreenBar(title) { TopAppBar(title = { BarTitle(title) }) }
        },
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = app.ouilearn.ui.components.LocalTabBarClearance.current).followsTabs()) },
    ) { padding ->
        val o = data ?: return@PageScaffold
        val shortDate = rememberDateFormatter(DateStyle.DayMonth)
        val todayDate = o.daily.lastOrNull()?.first ?: today()
        val scroll = rememberScrollState()
        app.ouilearn.ui.components.ScrollToTopOnReselect(scroll)
        app.ouilearn.ui.components.ScrollCueBox(
            state = scroll,
            fadeColor = MaterialTheme.colorScheme.background,
            showScrollbar = false,
            bottomInset = app.ouilearn.ui.components.LocalTabBarClearance.current,
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = app.ouilearn.ui.components.tabPageBottom(16.dp)),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
            val left: @Composable ColumnScope.() -> Unit = {
            settings?.let { s ->
                val learned = (o.counts[Maturity.Young] ?: 0) + (o.counts[Maturity.Mature] ?: 0) +
                    (o.counts[Maturity.Mastered] ?: 0) + (o.counts[Maturity.Shaky] ?: 0)
                val totals = mapOf(
                    GoalKind.CardsLearned to learned,
                    GoalKind.StreakDays to o.streak.current,
                    GoalKind.Lessons to lessonsDone.first,
                    GoalKind.Readings to activity.readingsDone.size,
                    GoalKind.Reviews to o.totalReviews,
                    GoalKind.RoutineDays to (routineToday?.doneDays?.size ?: 0),
                )
                RoutineCard(
                    today = routineToday,
                    goals = s.routine.goalProgress(totals),
                    remindersOn = s.remindersEnabled,
                    reminderTimes = s.reminderTimes,
                    onOpen = onOpenRoutineItem,
                    onEdit = onEditRoutine,
                    modifier = Modifier.entrance(rememberEntrance(0)),
                )
            }
            Row(
                Modifier.height(IntrinsicSize.Min).entrance(rememberEntrance(0)),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Figure(stringResource(Res.string.stats_streak), grouped(o.streak.current), Modifier.weight(1f).fillMaxHeight())
                Figure(stringResource(Res.string.stats_best_streak), grouped(o.streak.best), Modifier.weight(1f).fillMaxHeight())
                Figure(
                    stringResource(Res.string.stats_retention),
                    o.retention?.let { percent(it) } ?: "–",
                    Modifier.weight(1f).fillMaxHeight(),
                )
            }
            Row(
                Modifier.height(IntrinsicSize.Min).entrance(rememberEntrance(1)),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Figure(stringResource(Res.string.stats_reviews), grouped(o.totalReviews), Modifier.weight(1f).fillMaxHeight())
                Figure(stringResource(Res.string.stats_minutes), grouped(o.minutesStudied.toInt()), Modifier.weight(1f).fillMaxHeight())
            }
            // Lessons done and texts read, out of all there are.
            if (lessonsDone.second > 0 || readingsTotal > 0) {
                Row(
                    Modifier.height(IntrinsicSize.Min).entrance(rememberEntrance(1)),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (lessonsDone.second > 0) {
                        Figure(
                            stringResource(Res.string.stats_lessons),
                            "${lessonsDone.first}/${lessonsDone.second}",
                            Modifier.weight(1f).fillMaxHeight(),
                            onClick = { onOpenRoutineItem(RoutineKind.Lessons) },
                        )
                    }
                    if (readingsTotal > 0) {
                        val read = activity.readingsDone.size.coerceAtMost(readingsTotal)
                        Figure(
                            stringResource(Res.string.routine_goal_readings),
                            "${read}/$readingsTotal",
                            Modifier.weight(1f).fillMaxHeight(),
                            onClick = { onOpenRoutineItem(RoutineKind.Readings) },
                        )
                    }
                }
            }

            if (settings?.lessonRewards == true) {
                var showRewards by rememberSaveable { mutableStateOf(false) }
                val fsrsPoints = o.totalReviews * 2
                val totalPoints = fsrsPoints + lessonRewards.first + activity.practicePoints
                val totalStars = lessonRewards.second + activity.practiceStars
                Panel(
                    onClick = { showRewards = true },
                    modifier = Modifier.fillMaxWidth().entrance(rememberEntrance(2)),
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                stringResource(Res.string.stats_rewards_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                pluralStringResource(Res.plurals.lessons_points, totalPoints, grouped(totalPoints)) + " · " +
                                    pluralStringResource(Res.plurals.lessons_stars_total, totalStars, grouped(totalStars)),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                stringResource(Res.string.stats_rewards_breakdown),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        app.ouilearn.ui.components.Chevron()
                    }
                }
                if (showRewards) {
                    app.ouilearn.ui.components.RewardsBreakdownSheet(onDismiss = { showRewards = false })
                }
            }

            CalendarCard(o.calendar, o.dailyGoal, Modifier.entrance(rememberEntrance(3)))
            }

            val right: @Composable ColumnScope.() -> Unit = {

            val dailyDates = o.daily.map { it.first }
            val dailyStart = dailyDates.firstOrNull()?.let(shortDate) ?: stringResource(Res.string.stats_30_days_ago)
            val dailyMid = dailyDates.getOrNull(dailyDates.size / 2)?.let(shortDate).orEmpty()
            ChartCard(
                title = stringResource(Res.string.stats_last_30),
                values = o.daily.map { it.second },
                labels = dailyDates.map(shortDate),
                color = MaterialTheme.colorScheme.primary,
                startLabel = dailyStart,
                midLabel = dailyMid,
                endLabel = stringResource(Res.string.nav_today),
                goalLine = o.dailyGoal,
                modifier = Modifier.entrance(rememberEntrance(4)),
            )

            val forecastDates = List(o.forecast.size) { todayDate.plus(it, DateTimeUnit.DAY) }
            val forecastMid = forecastDates.getOrNull(forecastDates.size / 2)?.let(shortDate).orEmpty()
            val forecastEnd = forecastDates.lastOrNull()?.let(shortDate) ?: stringResource(Res.string.stats_in_14_days)
            ChartCard(
                title = stringResource(Res.string.stats_forecast),
                values = o.forecast,
                labels = forecastDates.map(shortDate),
                color = MaterialTheme.colorScheme.tertiary,
                startLabel = stringResource(Res.string.nav_today),
                midLabel = forecastMid,
                endLabel = forecastEnd,
                goalLine = null,
                modifier = Modifier.entrance(rememberEntrance(5)),
            )
            if (o.levels.isNotEmpty()) LevelsCard(o.levels, Modifier.entrance(rememberEntrance(6)))
            if (o.hardWords.isNotEmpty()) HardWordsCard(o.hardWords, onOpenEntry, Modifier.entrance(rememberEntrance(7)))
            CardsCard(o.counts, Modifier.entrance(rememberEntrance(8)))
            }

            if (twoColumns) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { left() }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { right() }
                }
            } else {
                left()
                right()
            }
            }
        }
    }
    }
    }
}

/** From this width Progress shows two columns. */
private val TWO_COLUMN_WIDTH = 840.dp
private val TWO_COLUMN_MAX_WIDTH = 1200.dp

@Composable
private fun Figure(label: String, value: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // Three tiles share a row: at large text a long word shrinks rather than splitting.
                autoSize = WholeWords(min = 9.sp, max = MaterialTheme.typography.bodySmall.fontSize),
            )
        }
    }
    // A figure with a list behind it, such as lessons done, opens that list.
    if (onClick != null) {
        Panel(onClick = onClick, modifier = modifier.semantics(mergeDescendants = true) {}) { content() }
    } else {
        Panel(modifier.semantics(mergeDescendants = true) {}) { content() }
    }
}

/** The top of the scale, always a value whose half, written beside the middle line, is whole. */
internal fun niceChartCeiling(rawMax: Int): Int {
    if (rawMax <= 4) return 4
    val step = when {
        rawMax <= 20 -> 4
        rawMax <= 50 -> 10
        rawMax <= 100 -> 20
        else -> 50
    }
    return ((rawMax + step - 1) / step) * step
}

@Composable
private fun ChartCard(
    title: String,
    values: List<Int>,
    labels: List<String>,
    color: Color,
    startLabel: String,
    midLabel: String,
    endLabel: String,
    goalLine: Int?,
    modifier: Modifier = Modifier,
) {
    if (values.isEmpty()) return
    val rawMax = maxOf(values.maxOrNull() ?: 0, goalLine ?: 0)
    val ceiling = niceChartCeiling(rawMax)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val goalColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
    val summary = pluralStringResource(Res.plurals.stats_chart_summary, values.sum(), grouped(values.sum()))
    val growth = rememberGrowth()
    var selected by remember(values.size) { mutableStateOf<Int?>(null) }

    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                val readout = selected?.let { idx ->
                    val label = labels.getOrNull(idx).orEmpty()
                    val count = values.getOrElse(idx) { 0 }
                    "$label · ${pluralStringResource(Res.plurals.stats_chart_summary, count, grouped(count))}"
                } ?: summary
                Text(
                    readout,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(Modifier.fillMaxWidth().height(132.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Y-axis scale labels aligned with the top, middle, and bottom gridlines.
                Column(
                    Modifier.widthIn(min = 28.dp).fillMaxHeight().clearAndSetSemantics {},
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(grouped(ceiling), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Text(grouped(ceiling / 2), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Text("0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
                Canvas(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(values) {
                            detectTapGestures { offset ->
                                val idx = ((offset.x / size.width) * values.size).toInt().coerceIn(0, values.lastIndex)
                                selected = if (selected == idx) null else idx
                            }
                        }
                        .semantics { contentDescription = "$title, $summary" },
                ) {
                    // Horizontal gridlines at 0%, 50%, 100%.
                    val gridStroke = 1.dp.toPx()
                    listOf(0f, size.height / 2f, size.height - gridStroke / 2f).forEach { y ->
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = gridStroke)
                    }
                    // Dashed daily goal line on the 30-day review chart.
                    if (goalLine != null && goalLine in 1..ceiling) {
                        val gy = size.height * (1f - goalLine.toFloat() / ceiling)
                        drawLine(
                            color = goalColor,
                            start = Offset(0f, gy),
                            end = Offset(size.width, gy),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        )
                    }
                    val slot = size.width / values.size
                    val barWidth = (slot * 0.68f).coerceAtLeast(2.dp.toPx())
                    val grown = growth.value
                    values.forEachIndexed { i, v ->
                        if (v > 0) {
                            val x = i * slot + (slot - barWidth) / 2f
                            val rise = (grown * 1.5f - 0.5f * i / values.size).coerceIn(0f, 1f)
                            val h = (size.height * v / ceiling * rise).coerceAtLeast(3.dp.toPx())
                            val barColor = when {
                                selected == null || selected == i -> color
                                else -> color.copy(alpha = 0.35f)
                            }
                            drawRoundRect(
                                barColor,
                                Offset(x, size.height - h),
                                Size(barWidth, h),
                                CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 36.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(startLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (midLabel.isNotEmpty()) {
                    Text(midLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(endLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (goalLine != null && goalLine > 0) {
                Text(
                    stringResource(Res.string.stats_goal_line_legend, goalLine),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 36.dp),
                )
            }
        }
    }
}

/** Monthly study calendar with circular day pills, month navigation, and tap-to-inspect counts. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarCard(days: List<Pair<LocalDate, Int>>, goal: Int, modifier: Modifier = Modifier) {
    if (days.isEmpty()) return
    val countsByDate = remember(days) { days.toMap() }
    val today = days.last().first
    val firstMonth = remember(days) { monthOf(days.first().first) }
    val lastMonth = remember(days) { monthOf(today) }
    var monthOffset by rememberSaveable { mutableStateOf(0) }
    val currentMonth = remember(lastMonth, monthOffset) {
        val candidate = lastMonth.plus(monthOffset, DateTimeUnit.MONTH)
        when {
            candidate < firstMonth -> firstMonth
            candidate > lastMonth -> lastMonth
            else -> candidate
        }
    }
    var selectedDate by remember(currentMonth) { mutableStateOf<LocalDate?>(null) }

    val detailFormatter = rememberDateFormatter(DateStyle.WeekdayDayMonth)
    val monthTitle = rememberDateFormatter(DateStyle.MonthYear)(currentMonth)
    val firstDay = weekStart().isoDayNumber
    val weekdayHeaders = (0..6).map { offset -> dayName(DayOfWeek((firstDay - 1 + offset) % 7 + 1), DayNameStyle.Narrow) }

    val daysInMonth = currentMonth.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY).day
    val firstDow = currentMonth.dayOfWeek
    val leadingBlanks = (firstDow.isoDayNumber - firstDay + 7) % 7
    val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7
    val monthStudied = remember(currentMonth, countsByDate) {
        (1..daysInMonth).count { day -> (countsByDate[currentMonth.atDay(day)] ?: 0) > 0 }
    }
    val canPrev = currentMonth > firstMonth
    val canNext = currentMonth < lastMonth
    val summary = pluralStringResource(Res.plurals.stats_days_studied, monthStudied, monthStudied)

    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.stats_calendar), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = { monthOffset -= 1 },
                    enabled = canPrev,
                ) {
                    Icon(
                        androidx.compose.material.icons.Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = stringResource(Res.string.stats_prev_month),
                    )
                }
                Text(monthTitle, style = MaterialTheme.typography.titleSmall)
                IconButton(
                    onClick = { monthOffset += 1 },
                    enabled = canNext,
                ) {
                    Icon(
                        androidx.compose.material.icons.Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = stringResource(Res.string.stats_next_month),
                    )
                }
            }
            Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
                weekdayHeaders.forEach { letter ->
                    Text(
                        letter,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (rowStart in 0 until totalCells step 7) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (col in 0 until 7) {
                            val dayNum = rowStart + col - leadingBlanks + 1
                            if (dayNum !in 1..daysInMonth) {
                                Spacer(Modifier.weight(1f).height(34.dp))
                            } else {
                                val date = currentMonth.atDay(dayNum)
                                val count = countsByDate[date] ?: 0
                                val isFuture = date > today
                                val isToday = date == today
                                val isSelected = date == selectedDate
                                val goalMet = count >= goal && goal > 0
                                val studied = count > 0
                                val bg = when {
                                    goalMet -> MaterialTheme.colorScheme.primary
                                    studied -> MaterialTheme.colorScheme.primaryContainer
                                    else -> Color.Transparent
                                }
                                val fg = when {
                                    goalMet -> MaterialTheme.colorScheme.onPrimary
                                    studied -> MaterialTheme.colorScheme.onPrimaryContainer
                                    isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                val borderColor = when {
                                    isSelected -> MaterialTheme.colorScheme.tertiary
                                    isToday -> MaterialTheme.colorScheme.primary
                                    else -> Color.Transparent
                                }
                                val dayDesc = "${detailFormatter(date)}, ${pluralStringResource(Res.plurals.stats_chart_summary, count, grouped(count))}" +
                                    if (goalMet) ", " + stringResource(Res.string.stats_calendar_goal_met) else ""
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (!isFuture) Modifier.clickable {
                                                selectedDate = if (selectedDate == date) null else date
                                            } else Modifier,
                                        )
                                        .semantics { contentDescription = dayDesc },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(bg)
                                            .then(
                                                if (borderColor != Color.Transparent) {
                                                    Modifier.border(if (isSelected) 2.dp else 1.5.dp, borderColor, CircleShape)
                                                } else Modifier,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "$dayNum",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = fg,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val detail = selectedDate?.let { date ->
                val count = countsByDate[date] ?: 0
                "${detailFormatter(date)} · ${pluralStringResource(Res.plurals.stats_chart_summary, count, grouped(count))}"
            } ?: stringResource(pointerWording(Res.string.stats_tap_day_hint))
            // The key goes under the line when the two don't fit side by side, as in French at large text sizes.
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selectedDate != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp),
                )
                Row(
                    Modifier.clearAndSetSemantics {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Spacer(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape))
                        Text(stringResource(Res.string.stats_calendar_studied), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Spacer(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                        Text(stringResource(Res.string.stats_calendar_goal_met), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** The words forgotten most this month, each opening its page. */
@Composable
private fun HardWordsCard(words: List<HardWord>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(Res.string.stats_hard), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(pointerWording(Res.string.stats_hard_help)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            words.forEach { w ->
                // Forgotten often, so studied already: nothing to add, but it can be set aside.
                WordMenu(word = { WordMenuState(w.id, w.term, canAdd = false, flag = Flag.None) }, onOpen = { onOpen(w.id) }) {
                    ListItem(
                        content = { Text(fr(w.term)) },
                        supportingContent = { Text(en(EnglishChoice.gloss(w.id, w.gloss)), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = {
                            Text(
                                pluralStringResource(Res.plurals.stats_misses, w.misses, w.misses),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { onOpen(w.id) },
                    )
                }
            }
        }
    }
}

/** How the cards are spread across stages, as one bar and a list with a colour key. */
@Composable
private fun CardsCard(counts: Map<Maturity, Int>, modifier: Modifier = Modifier) {
    val total = counts.values.sum()
    val colors = Maturity.entries.associateWith { maturityColor(it) }
    val growth = rememberGrowth(durationMs = 800)
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.stats_cards), style = MaterialTheme.typography.titleMedium)
            if (total > 0) {
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clearAndSetSemantics {},
                ) {
                    drawRect(colors.getValue(Maturity.New).copy(alpha = 0.4f))
                    var x = 0f
                    val width = size.width * growth.value
                    Maturity.entries.forEach { m ->
                        val n = counts[m] ?: 0
                        if (n > 0) {
                            val w = width * n / total
                            drawRect(colors.getValue(m), Offset(x, 0f), Size(w, size.height))
                            x += w
                        }
                    }
                }
            }
            Maturity.entries.forEach { m ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.size(10.dp).background(colors.getValue(m), CircleShape))
                    Spacer(Modifier.width(10.dp))
                    Text(maturityLabel(m), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(grouped(counts[m] ?: 0), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun maturityColor(m: Maturity): Color {
    val scheme = MaterialTheme.colorScheme
    return when (m) {
        Maturity.New -> scheme.outlineVariant
        Maturity.Learning -> scheme.tertiary
        Maturity.Young -> scheme.secondary
        Maturity.Mature -> scheme.primary
        Maturity.Shaky -> scheme.error
        Maturity.Mastered -> scheme.inversePrimary
        Maturity.Ignored -> scheme.onSurfaceVariant.copy(alpha = 0.35f)
    }
}

@Composable
private fun maturityLabel(m: Maturity) = stringResource(
    when (m) {
        Maturity.New -> Res.string.status_new
        Maturity.Learning -> Res.string.status_learning
        Maturity.Young -> Res.string.maturity_young
        Maturity.Mature -> Res.string.maturity_mature
        Maturity.Shaky -> Res.string.status_shaky
        Maturity.Mastered -> Res.string.status_mastered
        Maturity.Ignored -> Res.string.status_ignored
    },
)

/** How many words have been started at each CEFR level. */
@Composable
private fun LevelsCard(levels: List<LevelCount>, modifier: Modifier = Modifier) {
    val growth = rememberGrowth(durationMs = 800)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val fill = MaterialTheme.colorScheme.primary
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(Res.string.stats_by_level), style = MaterialTheme.typography.titleMedium)
            levels.forEach { row ->
                val share = if (row.total > 0) (row.started.toFloat() / row.total).coerceIn(0f, 1f) else 0f
                Column(Modifier.semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(row.level, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text(
                            "${grouped(row.started)} / ${grouped(row.total)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { share * growth.value },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).clearAndSetSemantics {},
                        color = fill,
                        trackColor = track,
                        drawStopIndicator = {},
                    )
                }
            }
        }
    }
}

/** The first day of [date]'s month, which stands for the month in the calendar. */
private fun monthOf(date: LocalDate): LocalDate = LocalDate(date.year, date.month, 1)

/** Day [day] of the month that starts on this date. */
private fun LocalDate.atDay(day: Int): LocalDate = LocalDate(year, month, day)
