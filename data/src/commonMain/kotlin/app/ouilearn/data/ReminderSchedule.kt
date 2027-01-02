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

package app.ouilearn.data

import app.ouilearn.core.routine.ItemStatus
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineInUse
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStatus
import app.ouilearn.core.routine.WeeksOff
import app.ouilearn.core.routine.askingOn
import app.ouilearn.core.routine.inTurn
import app.ouilearn.core.routine.status
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * When the study reminders come and what they say, for every platform.
 *
 * Android and the desktop run the app at the reminder time and ask [saysNow]. iOS can't: the app
 * hands over the coming days' reminders ([slots]) each time it is open, with what each one says.
 * Today's say what is left now. Later days are written as if nothing were done on them yet, which
 * holds until the learner next opens the app, and then they are written again.
 */
object ReminderSchedule {
    /** How many days ahead reminders are handed over. A learner away for longer stops hearing from the app. */
    const val DAYS = 14

    /** iOS keeps 64 waiting notifications for an app; the soonest of these fit with room to spare. */
    const val MAX = 60

    private const val TIMES = 5

    /** A reminder at [at], in study day [day]; [today] when that is the study day going on now. */
    data class Slot(val at: Long, val day: Long, val today: Boolean)

    /** What a reminder says. */
    sealed interface Says {
        /** What is left of the day's routine. Of several, the next step of each comes before a second one of any, as on Today. */
        data class RoutineLeft(val items: List<ItemStatus>) : Says

        /** Cards ready for review. */
        data class Due(val cards: Int) : Says

        /** Cards left to reach the daily goal, when none is due and new ones wait. */
        data class Goal(val left: Int) : Says
    }

    /** The reminder times in minutes after midnight: at most [TIMES], in order. */
    fun times(settings: Settings): List<Int> = inOrder(settings.reminderTimes).ifEmpty { inOrder(listOf(settings.reminderMinutes)) }

    private fun inOrder(times: List<Int>): List<Int> = times.map { it.coerceIn(0, 24 * 60 - 1) }.distinct().sorted().take(TIMES)

    /**
     * The reminders after [now] at the learner's [times] (minutes after midnight), soonest first, for
     * [DAYS] days and at most [MAX]. A time the clocks skip comes an hour later.
     */
    fun slots(now: Long, times: List<Int>, dayStartHour: Int, zone: TimeZone = currentZone()): List<Slot> {
        val minutes = inOrder(times)
        val studyDay = StudyDay(dayStartHour, zone)
        val current = studyDay.dayNumber(now)
        val first = Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).date
        return (0 until DAYS)
            .flatMap { offset ->
                val date = first.plus(offset, DateTimeUnit.DAY)
                minutes.map { LocalDateTime(date, LocalTime(it / 60, it % 60)).toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE).toEpochMilliseconds() }
            }
            .filter { it > now }
            .sorted()
            .take(MAX)
            .map { at -> studyDay.dayNumber(at).let { Slot(at, it, it == current) } }
    }

    /**
     * What a reminder says when it comes now, or null when there is nothing to remind of: what is left
     * of the routine on its days, otherwise the cards waiting or what is left of the daily goal. The goal
     * is left out of the routine when no card is left for it. A routine that only named lessons and texts
     * goes on to the cards once those are done, and so does one without steps.
     */
    fun saysNow(settings: Settings, today: RoutineToday?, progress: TodayProgress): Says? {
        if (settings.routine.enabled) {
            val status = (today ?: return null).status
            if (quiet(status, settings.routine)) return null
            if (!status.finished && status.reminds) {
                // The goal can't be reached once the day's cards have run out, and Today calls the day done.
                val noCards = progress.dueNow <= 0 && progress.newAvailable <= 0
                return routineLeft(status, today.inUse.askingOn(today.isoDay, today.done, today.today)) { !noCards || it.item.kind != RoutineKind.Reviews }
            }
        }
        val left = settings.dailyGoal - progress.reviewedToday
        return when {
            left <= 0 || (progress.dueNow <= 0 && progress.newAvailable <= 0) -> null
            progress.dueNow > 0 -> Says.Due(progress.back?.offered?.cards ?: progress.dueNow)
            else -> Says.Goal(left)
        }
    }

    /**
     * What the reminder at [slot] says, or null when there is nothing to remind of. Today's goes by
     * [today] and [progress]. A later day's has that day's whole routine, or the cards due by then
     * ([dueLater]), and its routine asks for no more new words than [newLater] ([AfterBreak.newPerDay]).
     */
    fun says(slot: Slot, settings: Settings, today: RoutineToday?, progress: TodayProgress, dueLater: Int, newLater: Int = Int.MAX_VALUE): Says? {
        if (slot.today) return saysNow(settings, today, progress)
        val routine = settings.routine
        if (routine.enabled) {
            val inUse = settings.routinesInUse.map { one ->
                RoutineInUse(
                    one.withLinked(settings.dailyGoal, settings.newPerDay, newLeft = if (progress.newNoneLeft) 0 else newLater),
                    today?.inUse?.firstOrNull { it.routine.course == one.course }?.weeksOff ?: WeeksOff(),
                )
            }
            val isoDay = Routine.isoDayOf(slot.day)
            val done = today?.done.orEmpty()
            val status = inUse.status(emptyMap(), isoDay, done, slot.day)
            if (quiet(status, routine)) return null
            if (!status.finished && status.reminds) return routineLeft(status, inUse.askingOn(isoDay, done, slot.day))
        }
        val newWait = settings.newPerDay > 0 && (progress.newLeft > 0 || progress.newPaused)
        return when {
            dueLater > 0 -> Says.Due(dueLater)
            newWait -> Says.Goal(settings.dailyGoal)
            else -> null
        }
    }

    /** The cards to pass to [says] as a later day's, from those due by then: all of them, or after a break as many as the app offers. */
    fun cardsLater(settings: Settings, progress: TodayProgress, dueThen: Due): Int =
        if (dueThen.onBreak) dueThen.offered(settings.dailyGoal, WidgetDays.freshLater(settings, progress)).cards else dueThen.count

    /** On a rest day, as in a week off, nothing is left, so nothing is said if the learner asked for that. */
    private fun quiet(status: RoutineStatus, routine: Routine) = !status.reminds && routine.remindOnRoutineDaysOnly

    private fun routineLeft(status: RoutineStatus, asking: List<Routine>, says: (ItemStatus) -> Boolean = { true }): Says? {
        val turns = asking.inTurn(status.remaining.map { it.item.step })
        return status.remaining.filter(says).sortedBy { turns.indexOf(it.item.step) }.takeIf { it.isNotEmpty() }?.let { Says.RoutineLeft(it) }
    }
}
