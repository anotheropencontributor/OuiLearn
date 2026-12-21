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

import org.junit.Assert.assertEquals
import org.junit.Test

class AutoBackupTest {
    private val day = 24 * 60 * 60 * 1000L
    private val now = 1_800_000_000_000L

    @Test
    fun aBackupFromTheLastTwoDaysIsOnTime() {
        assertEquals(0, AutoBackup.daysLate(now - day / 2, now))
        assertEquals(0, AutoBackup.daysLate(now - 2 * day - day / 2, now))
    }

    @Test
    fun threeDaysWithoutOneIsLate() {
        assertEquals(3, AutoBackup.daysLate(now - 3 * day, now))
        assertEquals(10, AutoBackup.daysLate(now - 10 * day - 1, now))
    }

    /**
     * WorkManager stores the class name of each scheduled worker, and an update keeps the daily
     * backup already scheduled and skips a reminder already scheduled for the same time. A renamed
     * worker would stop both for everyone who updates, with nothing to show it. The realign that
     * follows each reminder would fail once and leave the reminder off the hour after a change of
     * the clocks until the app is opened.
     */
    @Test
    fun scheduledWorkersKeepTheirNames() {
        assertEquals("app.ouilearn.data.AutoBackupWorker", AutoBackupWorker::class.java.name)
        assertEquals("app.ouilearn.reminders.ReminderWorker", app.ouilearn.reminders.ReminderWorker::class.java.name)
        assertEquals("app.ouilearn.reminders.RealignWorker", app.ouilearn.reminders.RealignWorker::class.java.name)
    }
}
