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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.data.Overview
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.WholeWords
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.platform.DateStyle
import app.ouilearn.ui.platform.DayNameStyle
import app.ouilearn.ui.platform.dayName
import app.ouilearn.ui.platform.rememberDateFormatter
import app.ouilearn.ui.platform.today
import app.ouilearn.ui.platform.weekStart
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.stats_calendar
import app.ouilearn.ui.res.stats_calendar_goal_met
import app.ouilearn.ui.res.stats_calendar_studied
import app.ouilearn.ui.res.stats_chart_summary
import app.ouilearn.ui.res.stats_days_studied
import app.ouilearn.ui.res.stats_next_month
import app.ouilearn.ui.res.stats_prev_month
import app.ouilearn.ui.res.stats_tap_day_hint
import app.ouilearn.ui.theme.LocalHighContrast
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The month and day that the calendar shows. The page keeps them, since its calendar stands in another column at another width. */
@Stable
internal class CalendarPlace(month: Int = 0, day: LocalDate? = null) {
    /** How many months from this one, which is 0. */
    var month by mutableIntStateOf(month)
        private set
    var day by mutableStateOf(day)

    fun turn(months: Int) {
        month += months
        day = null
    }
}

@Composable
internal fun rememberCalendarPlace(): CalendarPlace =
    rememberSaveable(saver = listSaver({ listOf(it.month, it.day?.toString()) }, { CalendarPlace(it[0] as Int, (it[1] as String?)?.let(LocalDate::parse)) })) { CalendarPlace() }

/** Monthly study calendar with circular day pills, month navigation, and tap-to-inspect counts. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CalendarCard(o: Overview, place: CalendarPlace, modifier: Modifier = Modifier) {
    val days = o.calendar
    val goalDays = o.goalDays
    if (days.isEmpty()) return
    val countsByDate = remember(days) { days.toMap() }
    val today = days.last().first
    val firstMonth = remember(days) { monthOf(days.first().first) }
    val lastMonth = remember(days) { monthOf(today) }
    val currentMonth = remember(lastMonth, place.month) {
        val candidate = lastMonth.plus(place.month, DateTimeUnit.MONTH)
        when {
            candidate < firstMonth -> firstMonth
            candidate > lastMonth -> lastMonth
            else -> candidate
        }
    }

    val detailFormatter = rememberDateFormatter(DateStyle.WeekdayDayMonth)
    val monthTitle = rememberDateFormatter(DateStyle.MonthYear)(currentMonth)
    val firstDay = weekStart().isoDayNumber
    val weekdayHeaders = (0..6).map { offset -> dayName(DayOfWeek((firstDay - 1 + offset) % 7 + 1), DayNameStyle.Narrow) }

    val daysInMonth = currentMonth.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY).day
    val firstDow = currentMonth.dayOfWeek
    val leadingBlanks = (firstDow.isoDayNumber - firstDay + 7) % 7
    val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7
    val monthStudied = remember(currentMonth, o) { o.studiedIn(currentMonth) }
    val canPrev = currentMonth > firstMonth
    val canNext = currentMonth < lastMonth
    val summary = pluralStringResource(Res.plurals.stats_days_studied, monthStudied, monthStudied)

    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            EndOrUnder(
                end = { Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                gap = Spacing.xs,
            ) {
                Text(stringResource(Res.string.stats_calendar), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = { place.turn(-1) },
                    enabled = canPrev,
                ) {
                    Icon(
                        androidx.compose.material.icons.Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = stringResource(Res.string.stats_prev_month),
                    )
                }
                Text(monthTitle, style = MaterialTheme.typography.titleSmall, autoSize = WholeWords(min = 9.sp, max = MaterialTheme.typography.titleSmall.fontSize), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                IconButton(
                    onClick = { place.turn(1) },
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
            // The days touch, so each has the whole of its square to tap.
            Column {
                for (rowStart in 0 until totalCells step 7) {
                    Row(Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val dayNum = rowStart + col - leadingBlanks + 1
                            if (dayNum !in 1..daysInMonth) {
                                Spacer(Modifier.weight(1f).height(48.dp))
                            } else {
                                val date = currentMonth.atDay(dayNum)
                                val count = countsByDate[date] ?: 0
                                val isFuture = date > today
                                val isToday = date == today
                                val isSelected = date == place.day
                                val goalMet = date in goalDays
                                val studied = count > 0
                                val bg = when {
                                    goalMet -> MaterialTheme.colorScheme.primary
                                    studied -> MaterialTheme.colorScheme.primaryContainer
                                    else -> Color.Transparent
                                }
                                val fg = when {
                                    goalMet -> MaterialTheme.colorScheme.onPrimary
                                    studied -> MaterialTheme.colorScheme.onPrimaryContainer
                                    isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (LocalHighContrast.current) 0.8f else 0.4f)
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                                val borderColor = when {
                                    isSelected -> MaterialTheme.colorScheme.tertiary
                                    isToday -> MaterialTheme.colorScheme.primary
                                    studied && !goalMet -> MaterialTheme.colorScheme.outline
                                    else -> Color.Transparent
                                }
                                val dayDesc = dayFacts(detailFormatter(date), count, goalMet).joinToString()
                                val comingDay = detailFormatter(date)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(CircleShape)
                                        .then(
                                            // A day to come is no button, so its number would be read again after its date.
                                            if (isFuture) Modifier.clearAndSetSemantics { contentDescription = comingDay }
                                            else Modifier.clickable(null, ripple(focusRingShape = CircleShape), role = Role.Button) {
                                                place.day = if (place.day == date) null else date
                                            }.semantics {
                                                contentDescription = dayDesc
                                                if (isSelected) selected = true
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(bg)
                                            .then(
                                                if (borderColor != Color.Transparent) {
                                                    Modifier.border(if (isSelected) 2.dp else if (isToday) 1.5.dp else STUDIED_RING, borderColor, CircleShape)
                                                } else Modifier,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            "$dayNum",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = fg,
                                            maxLines = 1,
                                            softWrap = false,
                                            // At the largest text sizes the second digit fell outside the circle.
                                            autoSize = if (largeText()) TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize) else null,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val detail = place.day?.let { date ->
                dayFacts(detailFormatter(date), countsByDate[date] ?: 0, date in goalDays).joinToString(" · ")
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
                    color = if (place.day != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp),
                )
                Row(
                    Modifier.clearAndSetSemantics {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StudiedKey()
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Spacer(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                        Text(stringResource(Res.string.stats_calendar_goal_met), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** What the calendar says of a day. No reviews beside a goal that was met would look wrong ([Overview.studiedIn]), so they go unsaid. */
@Composable
private fun dayFacts(name: String, reviews: Int, goalMet: Boolean): List<String> = listOfNotNull(
    name,
    if (reviews > 0 || !goalMet) pluralStringResource(Res.plurals.stats_chart_summary, reviews, grouped(reviews)) else null,
    if (goalMet) stringResource(Res.string.stats_calendar_goal_met) else null,
)

/** The ring of a day with some study. Its pale fill hardly shows on the panel by itself. */
internal val STUDIED_RING = 1.dp

/** What the ringed tint of a day stands for. */
@Composable
internal fun StudiedKey(modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Spacer(
            Modifier.size(10.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                .border(STUDIED_RING, MaterialTheme.colorScheme.outline, CircleShape),
        )
        Text(stringResource(Res.string.stats_calendar_studied), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The first day of [date]'s month, which stands for the month in the calendar. */
private fun monthOf(date: LocalDate): LocalDate = LocalDate(date.year, date.month, 1)

/** Day [day] of the month that starts on this date. */
private fun LocalDate.atDay(day: Int): LocalDate = LocalDate(year, month, day)
