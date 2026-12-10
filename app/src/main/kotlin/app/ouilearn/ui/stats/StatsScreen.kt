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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.countUp
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.rememberEntrance
import app.ouilearn.ui.components.rememberGrowth
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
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
    var timeDialog by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.updateSettings { it.copy(remindersEnabled = granted) }
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_progress)) }) }) { padding ->
        val o = data ?: return@Scaffold
        val reviewedToday = o.daily.lastOrNull()?.second ?: 0
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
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
                    onPickTime = { timeDialog = true },
                    modifier = Modifier.entrance(rememberEntrance(2)),
                )
            }

            CalendarCard(o.calendar, o.dailyGoal, Modifier.entrance(rememberEntrance(3)))
            ChartCard(
                title = stringResource(R.string.stats_last_30),
                values = o.daily.map { it.second },
                color = MaterialTheme.colorScheme.primary,
                startLabel = stringResource(R.string.stats_30_days_ago),
                endLabel = stringResource(R.string.nav_today),
                modifier = Modifier.entrance(rememberEntrance(4)),
            )
            ChartCard(
                title = stringResource(R.string.stats_forecast),
                values = o.forecast,
                color = MaterialTheme.colorScheme.tertiary,
                startLabel = stringResource(R.string.nav_today),
                endLabel = stringResource(R.string.stats_in_14_days),
                modifier = Modifier.entrance(rememberEntrance(5)),
            )
            if (o.levels.isNotEmpty()) LevelsCard(o.levels, Modifier.entrance(rememberEntrance(6)))
            if (o.hardWords.isNotEmpty()) HardWordsCard(o.hardWords, onOpenEntry, Modifier.entrance(rememberEntrance(7)))
            CardsCard(o.counts, Modifier.entrance(rememberEntrance(8)))
        }
    }

    if (timeDialog) {
        val minutes = settings?.reminderMinutes ?: (19 * 60)
        val state = rememberTimePickerState(initialHour = minutes / 60, initialMinute = minutes % 60)
        AlertDialog(
            onDismissRequest = { timeDialog = false },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = {
                    timeDialog = false
                    vm.updateSettings { it.copy(reminderMinutes = state.hour * 60 + state.minute) }
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { timeDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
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

@Composable
private fun ChartCard(
    title: String,
    values: List<Int>,
    color: Color,
    startLabel: String,
    endLabel: String,
    modifier: Modifier = Modifier,
) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val summary = pluralStringResource(R.plurals.stats_chart_summary, values.sum(), values.sum())
    val growth = rememberGrowth()
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .semantics { contentDescription = "$title: $summary" },
            ) {
                val slot = size.width / values.size
                val barWidth = slot * 0.7f
                val grown = growth.value
                values.forEachIndexed { i, v ->
                    val x = i * slot + (slot - barWidth) / 2
                    drawRoundRect(track, Offset(x, 0f), Size(barWidth, size.height), CornerRadius(4f, 4f))
                    if (v > 0) {
                        // Bars rise one after another, left to right.
                        val rise = (grown * 1.5f - 0.5f * i / values.size).coerceIn(0f, 1f)
                        val h = size.height * v / max * rise
                        drawRoundRect(color, Offset(x, size.height - h), Size(barWidth, h), CornerRadius(4f, 4f))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(startLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(endLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** One square per day for the last few months, darker the closer that day came to the daily goal. */
@Composable
private fun CalendarCard(days: List<Pair<LocalDate, Int>>, goal: Int, modifier: Modifier = Modifier) {
    if (days.isEmpty()) return
    val weeks = (days.size + 6) / 7
    val studied = days.count { it.second > 0 }
    val title = stringResource(R.string.stats_calendar)
    val summary = pluralStringResource(R.plurals.stats_days_studied, studied, studied)
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    val full = MaterialTheme.colorScheme.primary
    val shades = listOf(0.35f, 0.65f, 1f).map { lerp(empty, full, it) }
    val today = MaterialTheme.colorScheme.onSurface
    val growth = rememberGrowth(durationMs = 800)
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(weeks / 7f)
                    .semantics { contentDescription = "$title: $summary" },
            ) {
                val gap = 3.dp.toPx()
                val cell = minOf((size.width - gap * (weeks - 1)) / weeks, (size.height - gap * 6) / 7)
                val radius = CornerRadius(cell * 0.28f, cell * 0.28f)
                val grown = growth.value
                days.forEachIndexed { i, (_, count) ->
                    val week = i / 7
                    val x = week * (cell + gap)
                    val y = (i % 7) * (cell + gap)
                    drawRoundRect(empty, Offset(x, y), Size(cell, cell), radius)
                    val shade = when {
                        count <= 0 -> null
                        count < goal / 2f -> shades[0]
                        count < goal -> shades[1]
                        else -> shades[2]
                    }
                    // Weeks fill in from the oldest to this one.
                    val shown = (grown * (weeks + 2) - week).coerceIn(0f, 1f)
                    if (shade != null && shown > 0f) drawRoundRect(shade.copy(alpha = shown), Offset(x, y), Size(cell, cell), radius)
                    if (i == days.lastIndex) {
                        drawRoundRect(today, Offset(x, y), Size(cell, cell), radius, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
                    }
                }
            }
            Row(
                Modifier.align(Alignment.End).clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(stringResource(R.string.stats_less), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                (listOf(empty) + shades).forEach { c ->
                    Spacer(Modifier.size(10.dp).background(c, RoundedCornerShape(3.dp)))
                }
                Text(stringResource(R.string.stats_more), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    onPickTime: () -> Unit,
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
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_reminder_enabled), style = MaterialTheme.typography.bodyMedium)
                    if (settings.remindersEnabled) {
                        val formatted = LocalTime.of(settings.reminderMinutes / 60, settings.reminderMinutes % 60)
                            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
                        TextButton(
                            onClick = onPickTime,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                        ) {
                            Text(
                                "${stringResource(R.string.settings_reminder_time)}: $formatted",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                Switch(checked = settings.remindersEnabled, onCheckedChange = onToggleReminder)
            }
        }
    }
}

@Composable
private fun StepperRow(label: String, value: Int, min: Int, max: Int, step: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        IconButton(onClick = { onChange((value - step).coerceAtLeast(min)) }, enabled = value > min) {
            Icon(Icons.Outlined.Remove, contentDescription = stringResource(R.string.action_decrease))
        }
        Text("$value", style = MaterialTheme.typography.titleSmall)
        IconButton(onClick = { onChange((value + step).coerceAtMost(max)) }, enabled = value < max) {
            Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.action_increase))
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
                    )
                }
            }
        }
    }
}
