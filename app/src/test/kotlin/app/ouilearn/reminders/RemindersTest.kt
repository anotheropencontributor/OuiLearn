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

package app.ouilearn.reminders

import android.app.Application
import android.content.Intent
import androidx.work.Clock
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import app.ouilearn.data.AutoBackup
import app.ouilearn.data.Settings
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class RemindersTest {
    private val zone = ZoneId.of("Europe/Paris")

    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone)

    private fun ms(text: String) = at(text).toInstant().toEpochMilli()

    @Test
    fun theNextReminderIsTheNextTimeTheClockReadsIt() {
        assertEquals(ms("2026-12-21T19:00"), Reminders.nextAt(at("2026-12-21T17:30"), 19 * 60))
        assertEquals(ms("2026-12-22T19:00"), Reminders.nextAt(at("2026-12-21T19:00"), 19 * 60))
        // Paris goes to summer time at 2 AM on 29 March 2026: from 7 PM to 7 PM is 23 hours.
        assertEquals(ms("2026-03-29T19:00"), Reminders.nextAt(at("2026-03-28T19:00"), 19 * 60))
        assertEquals(23 * 3_600_000L, ms("2026-03-29T19:00") - ms("2026-03-28T19:00"))
        // Half past two is skipped that day, and back the day after.
        assertEquals(ms("2026-03-30T02:30"), Reminders.nextAt(at("2026-03-29T04:00"), 150))
    }

    @Test
    fun aDailyJobOffByTheClockChangeIsScheduledAgain() {
        val reminder = ms("2026-03-29T19:00")
        // 24 hours after the reminder of 28 March comes at 8 PM by the new clock.
        val now = ms("2026-03-28T19:05")
        assertFalse(Reminders.onTime(ms("2026-03-28T19:00") + 24 * 3_600_000L, reminder, now))
        // Five minutes late tomorrow would be five minutes late every day.
        assertFalse(Reminders.onTime(reminder + 5 * 60_000L, reminder, now))
        assertTrue(Reminders.onTime(reminder + 30_000L, reminder, now))
        // One about to run stays: another would wait until the day after.
        assertTrue(Reminders.onTime(reminder + 5 * 60_000L, reminder + 86_400_000L, now = reminder + 2 * 60_000L))
    }

    @Test
    fun aReminderAndroidIsHoldingBackIsKept() {
        val now = ms("2026-12-21T19:40")
        val reminder = ms("2026-12-22T19:00")
        // Due 40 minutes ago and not run yet: scheduling it again would move it to tomorrow.
        assertTrue(Reminders.keep(WorkInfo.State.ENQUEUED, ms("2026-12-21T19:00"), reminder, now))
        assertTrue(Reminders.keep(WorkInfo.State.RUNNING, ms("2026-12-21T19:00"), reminder, now))
        // Still to come, but at the wrong hour.
        assertFalse(Reminders.keep(WorkInfo.State.ENQUEUED, ms("2026-12-22T20:00"), reminder, now))
        assertTrue(Reminders.keep(WorkInfo.State.ENQUEUED, reminder, reminder, now))
    }

    /** Android waits for the time it was told, so a clock put ahead makes a job late whose time looks right. */
    @Test
    fun aClockThatWasSetHasEveryReminderScheduledAgainThatIsNotDue() {
        val now = ms("2026-12-21T18:57")
        val reminder = ms("2026-12-21T19:00")
        assertTrue(Reminders.keep(WorkInfo.State.ENQUEUED, reminder, reminder, now))
        assertFalse(Reminders.keep(WorkInfo.State.ENQUEUED, reminder, reminder, now, clockChanged = true))
        assertTrue(Reminders.keep(WorkInfo.State.ENQUEUED, ms("2026-12-21T18:00"), ms("2026-12-22T18:00"), now, clockChanged = true))
        assertTrue(Reminders.keep(WorkInfo.State.RUNNING, reminder, reminder, now, clockChanged = true))
        // Set to 10 AM the day after, the job for 7 PM would come at some hour of its own.
        val morning = ms("2026-12-22T10:00")
        assertFalse(Reminders.keep(WorkInfo.State.ENQUEUED, reminder, ms("2026-12-22T19:00"), morning, clockChanged = true))
        assertTrue(Reminders.keep(WorkInfo.State.ENQUEUED, reminder, ms("2026-12-22T19:00"), morning))
    }

    @Test
    fun aRunBelongsToTheLastReminderTime() {
        val times = listOf(8 * 60, 19 * 60)
        assertEquals(at("2026-12-21T19:00"), Reminders.due(at("2026-12-21T19:00"), times))
        assertEquals(at("2026-12-21T19:00"), Reminders.due(at("2026-12-21T23:40"), times))
        assertEquals(at("2026-12-21T19:00"), Reminders.due(at("2026-12-22T07:00"), times))
        assertEquals(at("2026-12-22T08:00"), Reminders.due(at("2026-12-22T08:01"), times))
        // A job can come a moment before its time by the clock.
        assertEquals(at("2026-12-22T08:00"), Reminders.due(at("2026-12-22T07:59"), times))
        assertEquals(at("2026-12-22T00:01"), Reminders.due(at("2026-12-21T23:58"), listOf(1)))
        // Half past two is skipped on 29 March, and comes twice on 25 October.
        assertEquals(at("2026-03-29T03:30"), Reminders.due(at("2026-03-29T03:31"), listOf(150)))
        assertEquals(Reminders.due(at("2026-10-25T02:40"), listOf(150)), Reminders.due(at("2026-10-25T02:40").plusHours(1), listOf(150)))
    }

    @Test
    fun applyingTheSettingsLeavesAnOverdueReminderInPlace() {
        val app = RuntimeEnvironment.getApplication()
        val clock = object : Clock {
            var now = System.currentTimeMillis()

            override fun currentTimeMillis() = now
        }
        val configuration = Configuration.Builder().setClock(clock).setExecutor(SynchronousExecutor()).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(app, configuration)
        val work = WorkManager.getInstance(app)
        val dueAt = ZonedDateTime.now(ZoneId.systemDefault()).minusMinutes(40).withSecond(0).withNano(0)
        val minutes = dueAt.hour * 60 + dueAt.minute
        val settings = Settings(remindersEnabled = true, reminderTimes = listOf(minutes))
        // Scheduled a day ago, due 40 minutes ago, and Android hasn't let it run yet.
        clock.now = System.currentTimeMillis() - 86_400_000L
        Reminders.apply(app, settings)
        val scheduled = work.getWorkInfosForUniqueWork("daily-reminder-$minutes").get().single()
        clock.now = System.currentTimeMillis()
        assertTrue(scheduled.nextScheduleTimeMillis < clock.now - 30 * 60_000L)
        Reminders.apply(app, settings)
        assertEquals(scheduled.id, work.getWorkInfosForUniqueWork("daily-reminder-$minutes").get().single { !it.state.isFinished }.id)
    }

    @Test
    fun aClockSetAheadAndBackLeavesNoJobWaitingForThatDate() {
        val app = RuntimeEnvironment.getApplication()
        val today = System.currentTimeMillis()
        val clock = object : Clock {
            var now = today

            override fun currentTimeMillis() = now
        }
        val configuration = Configuration.Builder().setClock(clock).setExecutor(SynchronousExecutor()).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(app, configuration)
        val work = WorkManager.getInstance(app)
        val dueAt = ZonedDateTime.now(ZoneId.systemDefault()).plusHours(2)
        val minutes = dueAt.hour * 60 + dueAt.minute
        val settings = Settings(remindersEnabled = true, reminderTimes = listOf(minutes), autoBackup = true, autoBackupFolder = "content://none/tree/backups")
        val names = listOf("daily-reminder-$minutes", "auto-backup")
        fun jobs() = names.map { name -> work.getWorkInfosForUniqueWork(name).get().single { !it.state.isFinished } }

        // Both were scheduled while the clock was a year ahead, and it is right again now.
        clock.now = today + 365 * 86_400_000L
        Reminders.apply(app, settings)
        AutoBackup.apply(app, settings)
        jobs().forEach { assertTrue(it.nextScheduleTimeMillis > today + 300 * 86_400_000L) }
        clock.now = today
        Reminders.apply(app, settings)
        AutoBackup.apply(app, settings)
        val again = jobs()
        again.forEach { assertTrue(it.nextScheduleTimeMillis <= today + 25 * 3_600_000L) }

        // Nothing is wrong now, so both stay as they are.
        Reminders.apply(app, settings)
        AutoBackup.apply(app, settings)
        assertEquals(again.map { it.id }, jobs().map { it.id })
    }

    @Test
    fun aChangeOfTimeZoneHasTheRemindersCheckedAgainAtOnce() {
        val app = RuntimeEnvironment.getApplication()
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        val work = WorkManager.getInstance(app)
        ClockChangeReceiver().onReceive(app, Intent(Intent.ACTION_BATTERY_LOW))
        assertTrue(work.getWorkInfosForUniqueWork(Reminders.REALIGN_WORK_NAME).get().isEmpty())
        ClockChangeReceiver().onReceive(app, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        // The test WorkManager runs it at once; here it has no app to read the settings from.
        val queued = work.getWorkInfosForUniqueWork(Reminders.REALIGN_WORK_NAME).get().single()
        assertTrue(queued.tags.contains(RealignWorker::class.java.name))
        ClockChangeReceiver().onReceive(app, Intent(Intent.ACTION_TIME_CHANGED))
        assertEquals(1, work.getWorkInfosForUniqueWork(Reminders.CLOCK_WORK_NAME).get().size)
        // The system sends these; no other app needs to reach the receiver.
        val receiver = app.packageManager.getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_RECEIVERS)
            .receivers.orEmpty().single { it.name == ClockChangeReceiver::class.java.name }
        assertFalse(receiver.exported)
    }
}
