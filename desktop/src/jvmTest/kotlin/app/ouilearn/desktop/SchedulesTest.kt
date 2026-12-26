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

    /** Two devices that save into one folder each keep their own seven. */
    @Test
    fun devicesThatShareAFolderDeleteOnlyTheirOwnBackups() {
        val today = kotlinx.datetime.LocalDate(2026, 12, 21)
        val here = (1..9).map { DesktopBackups.fileName(LocalDate.of(2026, 12, it), tag = "k7qm") }
        val there = (1..9).map { DesktopBackups.fileName(LocalDate.of(2026, 12, it), tag = "3xwd") }
        assertEquals("ouilearn-k7qm-auto-2026-12-01.ouilearn", here.first())
        assertEquals(here.take(2), AutoBackupSchedule.outdated((here + there).shuffled(), today, tag = "k7qm"))
        // 2.0.1 deletes what starts with this once there are more than seven.
        assertFalse(here.any { it.startsWith("ouilearn-auto-") })
    }

    /** The files of 2.0.1 go one by one as new ones come, and those another device goes on making stay. */
    @Test
    fun backupsWithoutATagMakeRoomForTheNewOnes() {
        fun old(days: IntRange) = days.map { DesktopBackups.fileName(LocalDate.of(2026, 12, it)) }
        fun new(days: IntRange) = days.map { DesktopBackups.fileName(LocalDate.of(2026, 12, it), tag = "k7qm") }
        fun outdated(names: List<String>, day: Int) = AutoBackupSchedule.outdated(names.shuffled(), kotlinx.datetime.LocalDate(2026, 12, day), tag = "k7qm")
        assertEquals(old(1..1), outdated(old(1..7) + new(8..8), 8))
        assertEquals(old(1..4), outdated(old(1..7) + new(8..11), 11))
        // The day of the update can have one of each, and 2.0.1 on another device makes the later ones.
        assertEquals(old(5..5), outdated(old(5..5) + old(8..13) + new(8..13), 13))
        // They stay once this device has seven and its own first ones are gone, also when the other has stopped.
        assertEquals(emptyList(), outdated(old(8..12) + new(14..20), 20))
        assertEquals(new(14..14), outdated(old(8..12) + new(14..21), 21))
    }

    /** A new phone has the settings of the old one, tag and all, and may choose the same folder. */
    @Test
    fun aPhoneSetUpFromAnotherGetsATagOfItsOwn() {
        val before = Settings(autoBackupFolder = "synced", autoBackupTag = "k7qm")
        assertEquals("k7qm", before.withAutoBackupIn("synced").autoBackupTag)
        assertEquals("", before.withAutoBackupIn("synced", lost = true).autoBackupTag)
        assertEquals("", before.withAutoBackupIn("other").autoBackupTag)
    }

    @Test
    fun aBackupIsKnownByItsName() {
        val day = LocalDate.of(2026, 12, 21)
        repeat(200) {
            val tag = AutoBackupSchedule.newTag()
            for (beta in listOf(false, true)) {
                assertTrue(AutoBackupSchedule.isBackup(DesktopBackups.fileName(day, beta, tag), beta))
                assertFalse(AutoBackupSchedule.isBackup(DesktopBackups.fileName(day, beta, tag), !beta))
            }
        }
        assertTrue(AutoBackupSchedule.isBackup("ouilearn-auto-2026-12-21.ouilearn"))
        for (other in listOf("ouilearn-2026-12-21.ouilearn", "ouilearn-beta-auto-2026-12-21.ouilearn", "ouilearn-k7qm-auto-2026-12-21.ouilearn.partial", "film.ouilearn")) {
            assertFalse(AutoBackupSchedule.isBackup(other))
        }
    }
}
