/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui.stats

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.data.Maturity
import app.ouilearn.data.Overview
import app.ouilearn.data.Settings
import app.ouilearn.data.db.HardWord
import app.ouilearn.data.db.LevelCount
import app.ouilearn.reminders.Reminders
import app.ouilearn.ui.components.ReminderTimeDialog
import app.ouilearn.ui.components.ReminderTimesRow
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.countUp
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.openNotificationSettings
import app.ouilearn.ui.components.rememberEntrance
import app.ouilearn.ui.components.rememberGrowth
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StatsViewModel(private val container: AppContainer) : ViewModel() {
    val overview: StateFlow<Overview?> = container.stats.overview()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val settings: StateFlow<Settings?> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lessonsDone: StateFlow<Pair<Int, Int>> = combine(
        container.lessonProgress.records,
        flow { emit(container.deck.lessons().lessons.size) },
    ) { records, total -> records.size to total }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0 to 0)

    val lessonRewardsTotals: StateFlow<Pair<Int, Int>> = container.lessonProgress.records
        .map { records -> records.values.sumOf { it.points } to records.values.sumOf { it.stars } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0 to 0)

    val activityTotals: StateFlow<app.ouilearn.data.ActivityTotals> = container.activityProgress.totals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), app.ouilearn.data.ActivityTotals())

    fun updateSettings(transform: (Settings) -> Settings) = viewModelScope.launch {
        container.settings.update(transform)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(onOpenEntry: (String) -> Unit = {}) {
    val vm = appViewModel { StatsViewModel(it) }
    val data by vm.overview.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val lessonsDone by vm.lessonsDone.collectAsStateWithLifecycle()
    val lessonRewards by vm.lessonRewardsTotals.collectAsStateWithLifecycle()
    val activity by vm.activityTotals.collectAsStateWithLifecycle()
    var editingReminderIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val permDeniedMsg = stringResource(R.string.reminder_permission_denied)
    val openSettingsLabel = stringResource(R.string.action_open_settings)
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.updateSettings { it.copy(remindersEnabled = granted) }
        if (!granted) {
            scope.launch {
                val res = snackbar.showSnackbar(message = permDeniedMsg, actionLabel = openSettingsLabel)
                if (res == SnackbarResult.ActionPerformed) openNotificationSettings(context)
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_progress)) }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val o = data ?: return@Scaffold
        val reviewedToday = o.daily.lastOrNull()?.second ?: 0
        val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
        val shortDate = remember(locale) { DateTimeFormatter.ofPattern("MMM d", locale) }
        val todayDate = o.daily.lastOrNull()?.first ?: LocalDate.now()
        val scroll = rememberScrollState()
        app.ouilearn.ui.components.ScrollCueBox(
            state = scroll,
            fadeColor = MaterialTheme.colorScheme.background,
            showScrollbar = false,
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
            Row(
                Modifier.height(IntrinsicSize.Min).entrance(rememberEntrance(0)),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Figure(stringResource(R.string.stats_streak), "${countUp(o.streak.current)}", Modifier.weight(1f).fillMaxHeight())
                Figure(stringResource(R.string.stats_best_streak), "${countUp(o.streak.best)}", Modifier.weight(1f).fillMaxHeight())
                Figure(
                    stringResource(R.string.stats_retention),
                    o.retention?.let { NumberFormat.getPercentInstance().format(it) } ?: "–",
                    Modifier.weight(1f).fillMaxHeight(),
                )
            }
            Row(
                Modifier.height(IntrinsicSize.Min).entrance(rememberEntrance(1)),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Figure(stringResource(R.string.stats_reviews), "${countUp(o.totalReviews)}", Modifier.weight(1f).fillMaxHeight())
                Figure(stringResource(R.string.stats_minutes), "${countUp(o.minutesStudied.toInt())}", Modifier.weight(1f).fillMaxHeight())
                if (lessonsDone.second > 0) {
                    Figure(
                        stringResource(R.string.stats_lessons),
                        "${countUp(lessonsDone.first)}/${lessonsDone.second}",
                        Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }

            if (settings?.lessonRewards == true) {
                var showRewards by rememberSaveable { mutableStateOf(false) }
                val fsrsPoints = o.totalReviews * 2
                val totalPoints = fsrsPoints + lessonRewards.first + activity.practicePoints
                val totalStars = lessonRewards.second + activity.practiceStars
                OutlinedCard(
                    onClick = { showRewards = true },
                    modifier = Modifier.fillMaxWidth().entrance(rememberEntrance(2)),
                ) {
                    Row(
                        Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                stringResource(R.string.stats_rewards_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                pluralStringResource(R.plurals.lessons_points, totalPoints, totalPoints) + " · " +
                                    pluralStringResource(R.plurals.lessons_stars_total, totalStars, totalStars),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                stringResource(R.string.stats_rewards_breakdown),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            androidx.compose.material.icons.Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (showRewards) {
                    app.ouilearn.ui.components.RewardsBreakdownSheet(onDismiss = { showRewards = false })
                }
            }

            settings?.let { s ->
                GoalsAndRemindersCard(
                    settings = s,
                    reviewedToday = reviewedToday,
                    onDailyGoal = { goal -> vm.updateSettings { it.copy(dailyGoal = goal) } },
                    onNewPerDay = { n -> vm.updateSettings { it.copy(newPerDay = n) } },
                    onToggleReminder = { on ->
                        if (on && Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(context)) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            vm.updateSettings { it.copy(remindersEnabled = on) }
                        }
                    },
                    onEditTime = { editingReminderIndex = it },
                    onRemoveTime = { idx ->
                        vm.updateSettings { cur ->
                            cur.withReminderTimes(cur.reminderTimes.filterIndexed { i, _ -> i != idx })
                        }
                    },
                    onAddTime = { editingReminderIndex = -1 },
                    modifier = Modifier.entrance(rememberEntrance(2)),
                )
            }

            CalendarCard(o.calendar, o.dailyGoal, Modifier.entrance(rememberEntrance(3)))

            val dailyDates = o.daily.map { it.first }
            val dailyStart = dailyDates.firstOrNull()?.format(shortDate) ?: stringResource(R.string.stats_30_days_ago)
            val dailyMid = dailyDates.getOrNull(dailyDates.size / 2)?.format(shortDate).orEmpty()
            ChartCard(
                title = stringResource(R.string.stats_last_30),
                values = o.daily.map { it.second },
                labels = dailyDates.map { it.format(shortDate) },
                color = MaterialTheme.colorScheme.primary,
                startLabel = dailyStart,
                midLabel = dailyMid,
                endLabel = stringResource(R.string.nav_today),
                goalLine = o.dailyGoal,
                modifier = Modifier.entrance(rememberEntrance(4)),
            )

            val forecastDates = List(o.forecast.size) { todayDate.plusDays(it.toLong()) }
            val forecastMid = forecastDates.getOrNull(forecastDates.size / 2)?.format(shortDate).orEmpty()
            val forecastEnd = forecastDates.lastOrNull()?.format(shortDate) ?: stringResource(R.string.stats_in_14_days)
            ChartCard(
                title = stringResource(R.string.stats_forecast),
                values = o.forecast,
                labels = forecastDates.map { it.format(shortDate) },
                color = MaterialTheme.colorScheme.tertiary,
                startLabel = stringResource(R.string.nav_today),
                midLabel = forecastMid,
                endLabel = forecastEnd,
                goalLine = null,
                modifier = Modifier.entrance(rememberEntrance(5)),
            )
            if (o.levels.isNotEmpty()) LevelsCard(o.levels, Modifier.entrance(rememberEntrance(6)))
            if (o.hardWords.isNotEmpty()) HardWordsCard(o.hardWords, onOpenEntry, Modifier.entrance(rememberEntrance(7)))
            CardsCard(o.counts, Modifier.entrance(rememberEntrance(8)))
            }
        }
    }

    editingReminderIndex?.let { idx ->
        val times = settings?.reminderTimes ?: listOf(19 * 60)
        val initial = if (idx in times.indices) times[idx] else ((times.lastOrNull() ?: (19 * 60)) + 60) % (24 * 60)
        ReminderTimeDialog(
            initialMinutes = initial,
            onDismiss = { editingReminderIndex = null },
            onSave = { minutes ->
                editingReminderIndex = null
                vm.updateSettings { cur ->
                    val updated = if (idx in cur.reminderTimes.indices) {
                        cur.reminderTimes.toMutableList().apply { this[idx] = minutes }
                    } else {
                        cur.reminderTimes + minutes
                    }
                    cur.withReminderTimes(updated)
                }
            },
        )
    }
}

@Composable
private fun Figure(label: String, value: String, modifier: Modifier = Modifier) {
    OutlinedCard(modifier.semantics(mergeDescendants = true) {}) {
        Column(Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun niceChartCeiling(rawMax: Int): Int {
    if (rawMax <= 4) return 4
    val step = when {
        rawMax <= 20 -> 5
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
    val summary = pluralStringResource(R.plurals.stats_chart_summary, values.sum(), values.sum())
    val growth = rememberGrowth()
    var selected by remember(values.size) { mutableStateOf<Int?>(null) }

    OutlinedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                val readout = selected?.let { idx ->
                    val label = labels.getOrNull(idx).orEmpty()
                    val count = values.getOrElse(idx) { 0 }
                    "$label · ${pluralStringResource(R.plurals.stats_chart_summary, count, count)}"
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
                    Text("$ceiling", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Text("${ceiling / 2}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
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
                        .semantics { contentDescription = "$title: $summary" },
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
                    stringResource(R.string.stats_goal_line_legend, goalLine),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 36.dp),
                )
            }
        }
    }
}

/** Monthly study calendar with circular day pills, month navigation, and tap-to-inspect counts. */
@Composable
private fun CalendarCard(days: List<Pair<LocalDate, Int>>, goal: Int, modifier: Modifier = Modifier) {
    if (days.isEmpty()) return
    val countsByDate = remember(days) { days.toMap() }
    val today = days.last().first
    val firstMonth = remember(days) { java.time.YearMonth.from(days.first().first) }
    val lastMonth = remember(days) { java.time.YearMonth.from(today) }
    var monthOffset by rememberSaveable { mutableStateOf(0) }
    val currentMonth = remember(lastMonth, monthOffset) {
        val candidate = lastMonth.plusMonths(monthOffset.toLong())
        when {
            candidate.isBefore(firstMonth) -> firstMonth
            candidate.isAfter(lastMonth) -> lastMonth
            else -> candidate
        }
    }
    var selectedDate by remember(currentMonth) { mutableStateOf<LocalDate?>(null) }

    val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
    val monthTitleFormatter = remember(locale) { DateTimeFormatter.ofPattern("LLLL yyyy", locale) }
    val detailFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEE, MMM d", locale) }
    val monthTitle = remember(currentMonth, locale) {
        currentMonth.atDay(1).format(monthTitleFormatter).replaceFirstChar { it.titlecase(locale) }
    }
    val weekStart = remember(locale) { java.time.temporal.WeekFields.of(locale).firstDayOfWeek }
    val weekdayHeaders = remember(weekStart, locale) {
        (0..6).map { offset -> weekStart.plus(offset.toLong()).getDisplayName(TextStyle.NARROW, locale) }
    }

    val daysInMonth = currentMonth.lengthOfMonth()
    val firstDow = currentMonth.atDay(1).dayOfWeek
    val leadingBlanks = (firstDow.value - weekStart.value + 7) % 7
    val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7
    val monthStudied = remember(currentMonth, countsByDate) {
        (1..daysInMonth).count { day -> (countsByDate[currentMonth.atDay(day)] ?: 0) > 0 }
    }
    val canPrev = currentMonth.isAfter(firstMonth)
    val canNext = currentMonth.isBefore(lastMonth)
    val summary = pluralStringResource(R.plurals.stats_days_studied, monthStudied, monthStudied)

    OutlinedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.stats_calendar), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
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
                        contentDescription = stringResource(R.string.stats_prev_month),
                    )
                }
                Text(monthTitle, style = MaterialTheme.typography.titleSmall)
                IconButton(
                    onClick = { monthOffset += 1 },
                    enabled = canNext,
                ) {
                    Icon(
                        androidx.compose.material.icons.Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.stats_next_month),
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
                                val isFuture = date.isAfter(today)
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
                                val dayDesc = "${date.format(detailFormatter)}: ${pluralStringResource(R.plurals.stats_chart_summary, count, count)}"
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
                "${date.format(detailFormatter)} · ${pluralStringResource(R.plurals.stats_chart_summary, count, count)}"
            } ?: stringResource(R.string.stats_tap_day_hint)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selectedDate != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    Modifier.clearAndSetSemantics {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Spacer(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape))
                        Text(stringResource(R.string.stats_calendar_studied), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Spacer(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                        Text(stringResource(R.string.stats_calendar_goal_met), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** The words forgotten most this month, each opening its page. */
@Composable
private fun HardWordsCard(words: List<HardWord>, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.stats_hard), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.stats_hard_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            words.forEach { w ->
                ListItem(
                    headlineContent = { Text(fr(w.term)) },
                    supportingContent = { Text(w.gloss, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingContent = {
                        Text(
                            pluralStringResource(R.plurals.stats_misses, w.misses, w.misses),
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

/** How the cards are spread across stages, as one bar and a list with a colour key. */
@Composable
private fun CardsCard(counts: Map<Maturity, Int>, modifier: Modifier = Modifier) {
    val total = counts.values.sum()
    val colors = Maturity.entries.associateWith { maturityColor(it) }
    val growth = rememberGrowth(durationMs = 800)
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.stats_cards), style = MaterialTheme.typography.titleMedium)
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
                    Text("${counts[m] ?: 0}", style = MaterialTheme.typography.bodyMedium)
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
        Maturity.New -> R.string.status_new
        Maturity.Learning -> R.string.status_learning
        Maturity.Young -> R.string.maturity_young
        Maturity.Mature -> R.string.maturity_mature
        Maturity.Shaky -> R.string.status_shaky
        Maturity.Mastered -> R.string.status_mastered
        Maturity.Ignored -> R.string.status_ignored
    },
)

/** Daily goal progress and inline controls for goals and reminders, without hunting through Settings. */
@Composable
private fun GoalsAndRemindersCard(
    settings: Settings,
    reviewedToday: Int,
    onDailyGoal: (Int) -> Unit,
    onNewPerDay: (Int) -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onEditTime: (Int) -> Unit,
    onRemoveTime: (Int) -> Unit,
    onAddTime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val goal = settings.dailyGoal.coerceAtLeast(1)
    val progress = (reviewedToday.toFloat() / goal).coerceIn(0f, 1f)
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.stats_goals_reminders), style = MaterialTheme.typography.titleMedium)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.stats_today_goal, reviewedToday, goal),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    drawStopIndicator = {},
                )
            }
            StepperRow(
                label = stringResource(R.string.settings_daily_goal),
                value = settings.dailyGoal,
                min = 5,
                max = 200,
                step = 5,
                onChange = onDailyGoal,
            )
            StepperRow(
                label = stringResource(R.string.settings_new_per_day),
                value = settings.newPerDay,
                min = 0,
                max = 60,
                step = 5,
                onChange = onNewPerDay,
            )
            HorizontalDivider()
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(
                        value = settings.remindersEnabled,
                        role = androidx.compose.ui.semantics.Role.Switch,
                        onValueChange = onToggleReminder,
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.settings_reminder_enabled), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Switch(checked = settings.remindersEnabled, onCheckedChange = null)
            }
            if (settings.remindersEnabled) {
                ReminderTimesRow(
                    times = settings.reminderTimes,
                    onEdit = onEditTime,
                    onRemove = onRemoveTime,
                    onAdd = onAddTime,
                )
            }
        }
    }
}

@Composable
private fun StepperRow(label: String, value: Int, min: Int, max: Int, step: Int, onChange: (Int) -> Unit) {
    val dec = "${stringResource(R.string.action_decrease)}: $label"
    val inc = "${stringResource(R.string.action_increase)}: $label"
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        IconButton(onClick = { onChange((value - step).coerceAtLeast(min)) }, enabled = value > min) {
            Icon(Icons.Outlined.Remove, contentDescription = dec)
        }
        Text("$value", style = MaterialTheme.typography.titleSmall)
        IconButton(onClick = { onChange((value + step).coerceAtMost(max)) }, enabled = value < max) {
            Icon(Icons.Outlined.Add, contentDescription = inc)
        }
    }
}

/** How many words have been started at each CEFR level. */
@Composable
private fun LevelsCard(levels: List<LevelCount>, modifier: Modifier = Modifier) {
    val growth = rememberGrowth(durationMs = 800)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val fill = MaterialTheme.colorScheme.primary
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.stats_by_level), style = MaterialTheme.typography.titleMedium)
            levels.forEach { row ->
                val share = if (row.total > 0) (row.started.toFloat() / row.total).coerceIn(0f, 1f) else 0f
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(row.level, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        Text(
                            "${row.started} / ${row.total}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { share * growth.value },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = fill,
                        trackColor = track,
                        drawStopIndicator = {},
                    )
                }
            }
        }
    }
}
