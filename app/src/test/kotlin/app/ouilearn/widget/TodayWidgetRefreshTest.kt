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

package app.ouilearn.widget

import android.app.AlarmManager
import android.app.Application
import android.content.ComponentName
import app.ouilearn.data.StudyDay
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * When the widget refreshes. Each refresh reads the day's numbers afresh (TodayCountsTest checks
 * them after reviews and across study days); these check that one always follows, half an hour on
 * or as the next study day starts, on an alarm that never wakes the phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class TodayWidgetRefreshTest {
    private val zone = TimeZone.of("Europe/Paris")
    private val day = StudyDay(4, zone)

    private fun at(text: String) = LocalDateTime.parse(text).toInstant(zone).toEpochMilliseconds()

    @Test
    fun theNextRefreshIsHalfAnHourOnOrTheNewStudyDay() {
        assertEquals(at("2026-12-20T15:30"), TodayWidget.nextRefresh(at("2026-12-20T15:00"), day))
        // Past midnight the study day still runs to 4 AM: the refresh waits for that, not later.
        assertEquals(at("2026-12-21T04:00"), TodayWidget.nextRefresh(at("2026-12-21T03:45"), day))
        assertEquals(at("2026-12-21T04:00"), TodayWidget.nextRefresh(at("2026-12-21T03:59"), day))
        assertEquals(at("2026-12-21T04:30"), TodayWidget.nextRefresh(at("2026-12-21T04:00"), day))
    }

    @Test
    fun theAlarmNeverWakesThePhoneAndGoesToTheWidget() {
        val app = RuntimeEnvironment.getApplication()
        // Ten minutes before the next study day, in the phone's own time zone.
        val dayStart = StudyDay(4).end(at("2026-12-20T15:00"))
        val now = dayStart - 10 * 60_000
        TodayWidget.scheduleNext(app, 4, now)
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        val alarm = alarms.scheduledAlarms.single()
        assertEquals(AlarmManager.RTC, alarm.getType())
        assertEquals(dayStart, alarm.triggerAtMs)
        @Suppress("DEPRECATION")
        val intent = shadowOf(alarm.operation).savedIntent
        assertEquals(TodayWidget.ACTION_REFRESH, intent.action)
        assertEquals(ComponentName(app, TodayWidgetReceiver::class.java), intent.component)

        // Each refresh moves the one alarm rather than adding another.
        TodayWidget.scheduleNext(app, 4, now + 60_000)
        assertEquals(1, alarms.scheduledAlarms.size)

        TodayWidget.cancelRefresh(app)
        assertNull(alarms.peekNextScheduledAlarm())
    }
}
