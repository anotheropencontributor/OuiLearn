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

package app.ouilearn.desktop

import app.ouilearn.data.AutoBackupSchedule
import app.ouilearn.data.Settings
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.reminder_due
import app.ouilearn.ui.res.reminder_goal
import app.ouilearn.ui.res.reminder_title
import app.ouilearn.ui.res.routine_reminder_item
import app.ouilearn.ui.res.routine_reminder_left
import app.ouilearn.ui.routine.kindLabelRes
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/**
 * Study reminders on the desktop, at the times set in Settings, for as long as OuiLearn is open
 * (in a window or in the tray). They say the same as on Android: what is left of the routine on a
 * routine day, otherwise the cards waiting or what is left of the daily goal, and nothing once the
 * day's study is done. One the computer slept through comes when it wakes, unless the study day it
 * was for is over by then.
 */
class DesktopReminders(private val container: DesktopContainer, private val notifier: Notifier) {
    fun start() {
        container.scope.launch {
            container.settings.settings
                .map { if (it.remindersEnabled) times(it) else emptyList() }
                .distinctUntilChanged()
                .collectLatest { times ->
                    if (times.isEmpty()) return@collectLatest
                    while (true) {
                        val target = next(LocalDateTime.now(), times)
                        if (!waitUntil(target)) continue
                        try {
                            if (sameStudyDay(target, LocalDateTime.now(), container.settings.current().dayStartHour)) remind()
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                        }
                    }
                }
        }
    }

    private suspend fun remind() {
        container.deckReady.first { it }
        val settings = container.settings.current()
        if (!settings.remindersEnabled) return
        val routine = settings.routine
        if (routine.enabled) {
            val today = container.routine.now() ?: return
            if (!today.status.routineDay && routine.remindOnRoutineDaysOnly) return
            if (today.status.routineDay) {
                val left = today.status.remaining
                if (left.isEmpty()) return
                val items = left.map { getString(Res.string.routine_reminder_item, getString(kindLabelRes(it.item.kind)), it.left) }
                notifier.show(getString(Res.string.reminder_title), getString(Res.string.routine_reminder_left, items.joinToString(", ")))
                return
            }
        }
        val progress = container.stats.today().first()
        val remaining = settings.dailyGoal - progress.reviewedToday
        if (remaining <= 0 || (progress.dueNow <= 0 && progress.newAvailable <= 0)) return
        val text = if (progress.dueNow > 0) {
            getPluralString(Res.plurals.reminder_due, progress.dueNow, progress.dueNow)
        } else {
            getPluralString(Res.plurals.reminder_goal, remaining, remaining)
        }
        notifier.show(getString(Res.string.reminder_title), text)
    }

    companion object {
        /** The reminder times in minutes after midnight, as Android schedules them: at most five, in order. */
        fun times(settings: Settings): List<Int> = settings.reminderTimes
            .map { it.coerceIn(0, 24 * 60 - 1) }
            .distinct()
            .sorted()
            .take(5)
            .ifEmpty { listOf(settings.reminderMinutes.coerceIn(0, 24 * 60 - 1)) }

        /** How often the clock is read while waiting for a reminder. */
        const val CHECK_MS = 60_000L

        /**
         * Waits until the clock reads [target], looking at it every minute. A coroutine's delay stops
         * counting while the computer sleeps and knows nothing of the clocks changing, so one delay
         * for the whole wait would come an hour late after an hour asleep, or across a change of time.
         *
         * False when [target] was worked out while the clock was set ahead and the clock has since
         * been put right: the wait would last until the date it once showed.
         */
        suspend fun waitUntil(target: LocalDateTime, now: () -> LocalDateTime = LocalDateTime::now): Boolean {
            while (true) {
                val left = Duration.between(now(), target).toMillis()
                if (left <= 0) return true
                if (AutoBackupSchedule.isStranded(left, 0)) return false
                delay(left.coerceAtMost(CHECK_MS))
            }
        }

        /**
         * Whether [now] is still in the study day of the reminder at [target]. A computer that slept
         * through a reminder gives it on waking that day, but not once the next study day has begun:
         * it would speak of a day that is over.
         */
        fun sameStudyDay(target: LocalDateTime, now: LocalDateTime, dayStartHour: Int): Boolean {
            val hour = dayStartHour.coerceIn(0, 23)
            fun studyDate(time: LocalDateTime) = if (time.hour < hour) time.toLocalDate().minusDays(1) else time.toLocalDate()
            return studyDate(now) == studyDate(target)
        }

        /** The first of [times] after [now], tomorrow's first when today's have passed. */
        fun next(now: LocalDateTime, times: List<Int>): LocalDateTime {
            val today = times.map { now.toLocalDate().atTime(LocalTime.of(it / 60, it % 60)) }.firstOrNull { it.isAfter(now) }
            return today ?: now.toLocalDate().plusDays(1).atTime(LocalTime.of(times.first() / 60, times.first() % 60))
        }
    }
}
