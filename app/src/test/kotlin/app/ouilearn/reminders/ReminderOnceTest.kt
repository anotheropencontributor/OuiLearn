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

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import androidx.work.testing.TestListenableWorkerBuilder
import app.ouilearn.FreshApp
import app.ouilearn.OuiLearnActivity
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.Settings
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A reminder has two ways to come, an alarm and a job, and comes once. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = FreshApp::class)
class ReminderOnceTest {
    private val app = RuntimeEnvironment.getApplication() as FreshApp
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private val shown: List<Notification> get() = shadowOf(notifications).allNotifications
    private val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))

    /** Ten minutes ago, so that a run now is for this one. */
    private val minutes = LocalTime.now().minusMinutes(10).let { it.hour * 60 + it.minute }

    @Before
    fun ready() = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        withTimeout(120_000) { app.container.deckReady.first { it } }
        save { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true, remindersEnabled = true, reminderTimes = listOf(minutes)) }
    }

    @Test
    fun theAlarmShowsItAndTheJobAfterItDoesNot() {
        alarm()
        val reminder = shown.single()
        assertEquals(Notification.CATEGORY_REMINDER, reminder.category)
        assertTrue("${reminder.timeoutAfter}", reminder.timeoutAfter in 1..25 * 3_600_000L)
        notifications.cancelAll()
        job()
        assertEquals(emptyList<Notification>(), shown)
        // The next one of the day is another reminder.
        save { it.copy(reminderTimes = listOf(minutes, (minutes + 5) % 1440)) }
        job()
        assertEquals(1, shown.size)
    }

    @Test
    fun theJobShowsItWhereTheAlarmWasLost() {
        job()
        assertEquals(1, shown.size)
        notifications.cancelAll()
        alarm()
        assertEquals(emptyList<Notification>(), shown)
    }

    @Test
    fun nothingComesWhileTheAppIsOpen() {
        val page = Robolectric.buildActivity(OuiLearnActivity::class.java, Intent(Intent.ACTION_MAIN)).create().start()
        job()
        assertEquals(emptyList<Notification>(), shown)
        page.stop()
        // Nor once it is left, for the same time of day.
        alarm()
        assertEquals(emptyList<Notification>(), shown)
        assertNull(app.shown)
    }

    @Test
    fun oneAlarmWaitsForTheNextReminder() {
        val now = ZonedDateTime.now()
        val times = listOf(now.minusHours(2), now.plusHours(3), now.plusHours(6)).map { it.hour * 60 + it.minute }
        val next = times.minOf { Reminders.nextAt(now, it) }
        // The app sets it by itself once the settings are saved, a moment later.
        save { it.copy(reminderTimes = times) }
        waitFor { waiting().singleOrNull()?.triggerAtMs == next }
        val alarm = waiting().single()
        assertEquals(AlarmManager.RTC_WAKEUP, alarm.type)
        assertTrue(alarm.isAllowWhileIdle)
        save { it.copy(remindersEnabled = false) }
        waitFor { waiting().isEmpty() }
    }

    /** After a flight west, the alarm set at home goes off in the early afternoon. */
    @Test
    fun anAlarmFarFromAnyReminderShowsNothing() {
        save { it.copy(reminderTimes = listOf(LocalTime.now().minusHours(5).let { at -> at.hour * 60 + at.minute })) }
        alarm()
        assertEquals(emptyList<Notification>(), shown)
        // The job, which Android may have held back for as long, still brings it.
        job()
        assertEquals(1, shown.size)
    }

    @Test
    fun aReminderNamesThreeStepsAndCountsTheRest() {
        val steps = listOf(RoutineKind.LeOuLa, RoutineKind.SmallWords, RoutineKind.LinkingWords, RoutineKind.Constructions, RoutineKind.Expressions).map { RoutineItem(it, 10) }
        val three = listOf("Le or la, right answers: 10", "Small words, right answers: 10", "Linking words, right answers: 10")
        save { it.copy(routine = Routine(enabled = true, items = steps.take(3))) }
        alarm()
        assertEquals("Still to do today: ${three.joinToString(", ")}", shown.single().extras.getString(Notification.EXTRA_TEXT))
        notifications.cancelAll()
        save { it.copy(routine = Routine(enabled = true, items = steps), reminderTimes = listOf(minutes, (minutes + 5) % 1440)) }
        job()
        assertEquals("Still to do today: ${three.joinToString("; ")}; and 2 more steps", shown.single().extras.getString(Notification.EXTRA_TEXT))
    }

    private fun waiting() = alarms.scheduledAlarms.filter { shadowOf(it.operation).savedIntent.component?.className == ReminderAlarmReceiver::class.java.name }

    private fun waitFor(condition: () -> Boolean) = runBlocking {
        withTimeout(30_000) {
            while (!condition()) {
                shadowOf(Looper.getMainLooper()).idle()
                delay(20)
            }
        }
    }

    private fun alarm() = runBlocking { Reminders.onAlarm(app) }

    private fun job() {
        runBlocking { TestListenableWorkerBuilder<ReminderWorker>(app).build().doWork() }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun save(change: (Settings) -> Settings) = runBlocking { app.container.settings.update(change) }
}
