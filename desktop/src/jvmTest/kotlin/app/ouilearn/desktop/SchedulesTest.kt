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
import app.ouilearn.data.ReminderSchedule
import app.ouilearn.data.Settings
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class SchedulesTest {
    @Test
    fun remindersComeAtTheNextTimeOrTomorrowsFirst() {
        val times = ReminderSchedule.times(Settings(reminderTimes = listOf(19 * 60, 8 * 60, 8 * 60)))
        assertEquals(listOf(8 * 60, 19 * 60), times)
        val morning = LocalDateTime.of(2026, 12, 16, 9, 0)
        assertEquals(LocalDateTime.of(2026, 12, 16, 19, 0), DesktopReminders.next(morning, times))
        val night = LocalDateTime.of(2026, 12, 16, 22, 0)
        assertEquals(LocalDateTime.of(2026, 12, 17, 8, 0), DesktopReminders.next(night, times))
    }

    @Test
    fun aReminderMissedWhileTheComputerSleptComesWhenItWakes() = runTest {
        var clock = LocalDateTime.of(2026, 12, 16, 12, 0)
        val waiting = launch { DesktopReminders.waitUntil(LocalDateTime.of(2026, 12, 16, 19, 0)) { clock } }
        advanceTimeBy(DesktopReminders.CHECK_MS / 2)
        assertFalse(waiting.isCompleted)
        // Asleep from just after noon until nine: the clock moved on, the coroutine's time didn't.
        clock = LocalDateTime.of(2026, 12, 16, 21, 0)
        advanceTimeBy(DesktopReminders.CHECK_MS)
        assertTrue(waiting.isCompleted)
    }

    @Test
    fun aReminderSleptThroughUntilTheNextStudyDayIsLeftOut() {
        val evening = LocalDateTime.of(2026, 12, 16, 19, 0)
        assertTrue(DesktopReminders.sameStudyDay(evening, LocalDateTime.of(2026, 12, 16, 23, 30), 4))
        // After midnight is still the evening's study day, until it ends at 4.
        assertTrue(DesktopReminders.sameStudyDay(evening, LocalDateTime.of(2026, 12, 17, 3, 59), 4))
        assertFalse(DesktopReminders.sameStudyDay(evening, LocalDateTime.of(2026, 12, 17, 8, 0), 4))
        // A reminder at 1 AM belongs to the study day before it.
        assertTrue(DesktopReminders.sameStudyDay(LocalDateTime.of(2026, 12, 17, 1, 0), LocalDateTime.of(2026, 12, 17, 2, 0), 4))
        assertFalse(DesktopReminders.sameStudyDay(LocalDateTime.of(2026, 12, 17, 1, 0), LocalDateTime.of(2026, 12, 17, 4, 0), 4))
    }

    @Test
    fun aReminderWaitsForTheClockNotForAFixedTime() = runTest {
        // From midnight to 8 AM on the night the clocks go forward is seven hours, not eight.
        var clock = LocalDateTime.of(2026, 3, 8, 0, 0)
        val waiting = launch { DesktopReminders.waitUntil(LocalDateTime.of(2026, 3, 8, 8, 0)) { clock } }
        advanceTimeBy(2 * 3_600_000L)
        clock = LocalDateTime.of(2026, 3, 8, 8, 0)
        advanceTimeBy(DesktopReminders.CHECK_MS + 1)
        assertTrue(waiting.isCompleted)
    }

    @Test
    fun aClockSetAheadAndBackDoesNotLeaveTheReminderADayTheClockOnceShowed() = runTest {
        var clock = LocalDateTime.of(2027, 12, 16, 12, 0)
        val waiting = async { DesktopReminders.waitUntil(LocalDateTime.of(2027, 12, 16, 19, 0)) { clock } }
        advanceTimeBy(DesktopReminders.CHECK_MS / 2)
        clock = LocalDateTime.of(2026, 12, 16, 12, 0)
        advanceTimeBy(DesktopReminders.CHECK_MS)
        assertTrue(waiting.isCompleted)
        assertFalse(waiting.await())
    }

    /** With one reminder a day, the next is 24 hours away, or 25 across the night the clocks go back. */
    @Test
    fun aWholeDayIsNotTooLongToWait() = runTest {
        val waiting = async { DesktopReminders.waitUntil(LocalDateTime.of(2026, 11, 2, 1, 0)) { LocalDateTime.of(2026, 11, 1, 0, 0) } }
        advanceTimeBy(DesktopReminders.CHECK_MS * 3)
        assertFalse(waiting.isCompleted)
        waiting.cancel()
    }

    @Test
    fun backupsKeepTheNewestSevenAndNothingElseIsTouched() {
        val names = (1..9).map { DesktopBackups.fileName(LocalDate.of(2026, 12, it)) } + listOf("notes.txt", "ouilearn-2026-12-01.ouilearn")
        assertEquals("ouilearn-auto-2026-12-01.ouilearn", names.first())
        assertEquals(
            listOf("ouilearn-auto-2026-12-01.ouilearn", "ouilearn-auto-2026-12-02.ouilearn"),
            DesktopBackups.outdated(names.shuffled()),
        )
    }

    /** 1.2.0 goes by "ouilearn-auto-" too, so it leaves a beta's backups alone as well. */
    @Test
    fun aBetaAndTheNormalAppDeleteOnlyTheirOwnBackups() {
        val today = kotlinx.datetime.LocalDate(2026, 12, 21)
        val normal = (1..9).map { DesktopBackups.fileName(LocalDate.of(2026, 12, it)) }
        val beta = (1..9).map { DesktopBackups.fileName(LocalDate.of(2026, 12, it), beta = true) }
        assertEquals("ouilearn-beta-auto-2026-12-01.ouilearn", beta.first())
        assertEquals(normal.take(2), AutoBackupSchedule.outdated((normal + beta).shuffled(), today))
        assertEquals(beta.take(2), AutoBackupSchedule.outdated((normal + beta).shuffled(), today, beta = true))
        assertFalse(beta.any { it.startsWith("ouilearn-auto-") })
    }

    /** Seven backups dated a year ahead must not push out each new one as soon as it is written. */
    @Test
    fun backupsMadeWithTheClockSetAheadGoFirst() {
        val today = kotlinx.datetime.LocalDate(2026, 12, 21)
        val ahead = (1..7).map { DesktopBackups.fileName(LocalDate.of(2027, 12, it)) }
        assertEquals(ahead.take(1), AutoBackupSchedule.outdated(ahead + DesktopBackups.fileName(LocalDate.of(2026, 12, 21)), today))
        // Tomorrow's date is no mistake: it comes from a time zone further east.
        val days = (15..22).map { DesktopBackups.fileName(LocalDate.of(2026, 12, it)) }
        assertEquals(days.take(1), AutoBackupSchedule.outdated(days, today))
    }
}
