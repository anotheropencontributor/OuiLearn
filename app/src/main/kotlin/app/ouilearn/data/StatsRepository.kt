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

package app.ouilearn.data

import app.ouilearn.data.db.HardWord
import app.ouilearn.data.db.LevelCount
import app.ouilearn.data.db.OuiDatabase
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow

data class Streak(val current: Int, val best: Int, val goalMetToday: Boolean)

data class TodayProgress(
    val reviewedToday: Int,
    val dueNow: Int,
    val newAvailable: Int,
    val newToday: Int,
    val streak: Streak,
)

data class Overview(
    val daily: List<Pair<LocalDate, Int>>,
    val forecast: List<Int>,
    val minutesStudied: Long,
    val totalReviews: Int,
    val retention: Double?,
    val counts: Map<Maturity, Int>,
    val streak: Streak,
    /** Reviews per day for the study calendar, from the first day of the week [CALENDAR_WEEKS] weeks ago to today. */
    val calendar: List<Pair<LocalDate, Int>> = emptyList(),
    val dailyGoal: Int = 1,
    val hardWords: List<HardWord> = emptyList(),
    val levels: List<LevelCount> = emptyList(),
)

enum class Maturity { New, Learning, Young, Mature, Shaky, Mastered, Ignored }

@OptIn(ExperimentalCoroutinesApi::class)
class StatsRepository(private val db: OuiDatabase, private val settings: SettingsRepository) {
    private val study = StudyRepository(db)

    fun today(): Flow<TodayProgress> = withDay { s, now ->
        val day = StudyDay(s.dayStartHour)
        val dayStart = day.start(now)
        val directions = s.directions.directions.map { it.name }
        val regions = s.regionsToStudy.map { it.name }
        combine(
            db.reviews().observeCountSince(dayStart),
            study.observeDueCount(s, now),
            db.cards().observeFreshCount(
                directions = directions,
                levels = s.levels.map { it.name },
                types = s.types.map { it.name },
                regions = regions,
                decks = s.decksToStudy,
                topics = s.topics.toList(),
                staggered = s.staggerDirections && s.directions == StudyDirections.Both,
                dayStart = dayStart,
            ),
            db.cards().observeIntroducedSince(dayStart),
            db.reviews().observeQuarterHours(),
        ) { reviewed, due, fresh, introduced, days ->
            TodayProgress(
                reviewedToday = reviewed,
                dueNow = due,
                newAvailable = minOf(fresh, (s.newPerDay - introduced).coerceAtLeast(0)),
                newToday = introduced,
                streak = streak(day.byDay(days).mapValues { it.value.count }, s.dailyGoal, day.date(now)),
            )
        }
    }

    fun overview(): Flow<Overview> = withDay { s, now ->
        val day = StudyDay(s.dayStartHour)
        val today = day.date(now)
        val monthAgo = day.startOf(today.minusDays(29))
        val directions = s.directions.directions.map { it.name }
        val regions = s.regionsToStudy.map { it.name }
        combine(
            db.reviews().observeQuarterHours(),
            db.cards().observeUpcoming(day.startOf(today.plusDays(FORECAST_DAYS.toLong())), directions, regions, s.reviewMastered),
            db.cards().observeMaturity(),
            db.reviews().observeMatureReviews(monthAgo),
            db.reviews().observeMaturePasses(monthAgo),
        ) { days, upcoming, cards, matureReviews, passes ->
            val byDay = day.byDay(days).mapValues { it.value.count }
            val forecast = IntArray(FORECAST_DAYS)
            for (due in upcoming) {
                val offset = (day.date(due).toEpochDay() - today.toEpochDay()).toInt().coerceAtLeast(0)
                if (offset < FORECAST_DAYS) forecast[offset]++
            }
            Overview(
                daily = (29 downTo 0).map { back ->
                    val date = today.minusDays(back.toLong())
                    date to (byDay[date.toEpochDay()] ?: 0)
                },
                forecast = forecast.toList(),
                minutesStudied = days.sumOf { it.millis } / 60_000,
                totalReviews = days.sumOf { it.count },
                retention = if (matureReviews >= 10) passes.toDouble() / matureReviews else null,
                counts = cards.groupingBy { classify(it.state, it.flag, it.stability) }.eachCount(),
                streak = streak(byDay, s.dailyGoal, today),
                calendar = calendar(byDay, today),
                dailyGoal = s.dailyGoal.coerceAtLeast(1),
            )
        }.combine(db.reviews().observeHardWords(monthAgo, HARD_WORDS)) { overview, hard ->
            overview.copy(hardWords = hard)
        }.combine(db.cards().observeLevelProgress(regions)) { overview, levels ->
            overview.copy(levels = levels)
        }
    }

    /** Whole weeks, starting on the locale's first day of the week, so the calendar's rows are weekdays. */
    private fun calendar(byDay: Map<Long, Int>, today: LocalDate): List<Pair<LocalDate, Int>> {
        val firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        val start = today.with(TemporalAdjusters.previousOrSame(firstDay)).minusWeeks(CALENDAR_WEEKS - 1L)
        return generateSequence(start) { it.plusDays(1) }
            .takeWhile { !it.isAfter(today) }
            .map { it to (byDay[it.toEpochDay()] ?: 0) }
            .toList()
    }

    /** Re-runs [block] when settings change and again when a new study day starts, so an open screen doesn't show yesterday. */
    private fun <T> withDay(block: (Settings, Long) -> Flow<T>): Flow<T> = settings.settings.flatMapLatest { s ->
        flow {
            val day = StudyDay(s.dayStartHour)
            var start = day.start(System.currentTimeMillis())
            emit(System.currentTimeMillis())
            while (true) {
                // A coroutine's delay stops counting while the phone sleeps, so check the clock every
                // minute rather than once at the end of the day.
                val before = System.currentTimeMillis()
                delay((day.end(before) - before + 1_000).coerceIn(1_000, DAY_CHECK_MS))
                val now = System.currentTimeMillis()
                if (day.start(now) != start) {
                    start = day.start(now)
                    emit(now)
                }
            }
        }.flatMapLatest { now -> block(s, now) }
    }

    private fun classify(state: String, flag: String, stability: Double) = when {
        flag == "Ignored" -> Maturity.Ignored
        flag == "Mastered" -> Maturity.Mastered
        flag == "Shaky" -> Maturity.Shaky
        state == "New" -> Maturity.New
        state == "Learning" || state == "Relearning" -> Maturity.Learning
        stability >= StudyRepository.SETTLED_STABILITY -> Maturity.Mature
        else -> Maturity.Young
    }

    private fun streak(byDay: Map<Long, Int>, goal: Int, today: LocalDate): Streak {
        val target = goal.coerceAtLeast(1)
        val met = byDay.filterValues { it >= target }.keys
        val todayNumber = today.toEpochDay()
        val goalMetToday = todayNumber in met
        var current = 0
        var cursor = if (goalMetToday) todayNumber else todayNumber - 1
        while (cursor in met) {
            current++
            cursor--
        }
        var best = 0
        var run = 0
        var previous = Long.MIN_VALUE
        for (d in met.sorted()) {
            run = if (d == previous + 1) run + 1 else 1
            best = maxOf(best, run)
            previous = d
        }
        return Streak(current, best, goalMetToday)
    }

    companion object {
        const val FORECAST_DAYS = 14
        const val CALENDAR_WEEKS = 18
        const val HARD_WORDS = 8
        private const val DAY_CHECK_MS = 60_000L
    }
}
