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
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import app.ouilearn.FreshApp
import app.ouilearn.FullDeviceApp
import app.ouilearn.OuiLearnApp
import app.ouilearn.data.StudyDay
import app.ouilearn.reminders.RealignWorker
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.toInstant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * When the widget refreshes. Each refresh reads the day's numbers afresh (TodayCountsTest checks
 * them after reviews and across study days); these check that one always follows as the next study
 * day starts, on an alarm that never wakes the phone, and that the widget is never left blank.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class TodayWidgetRefreshTest {
    private val zone = TimeZoneContext.System.get("Europe/Paris")

    private fun at(text: String) = LocalDateTime.parse(text).toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE).toEpochMilliseconds()

    @Test
    fun theAlarmNeverWakesThePhoneAndGoesToTheWidget() {
        val app = RuntimeEnvironment.getApplication()
        // Past midnight the study day still runs to 4 AM, in the phone's own time zone.
        val dayStart = StudyDay(4).end(at("2026-12-20T15:00"))
        val now = dayStart - 60 * 60_000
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

    /** The alarm goes by the clock, so one set while the clock was ahead comes days after it is put right. */
    @Test
    @Config(application = FullDeviceApp::class)
    fun aChangeOfTheClockSetsTheAlarmAgain() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as FullDeviceApp
        app.full = false
        val widgets = AppWidgetManager.getInstance(app)
        shadowOf(widgets).setAllowedToBindAppWidgets(true)
        assertTrue(widgets.bindAppWidgetIdIfAllowed(1, ComponentName(app, TodayWidgetReceiver::class.java)))
        TodayWidget.scheduleNext(app, 4, now = System.currentTimeMillis() + 30 * DAY_MS)

        assertEquals(ListenableWorker.Result.success(), TestListenableWorkerBuilder<RealignWorker>(app).build().doWork())
        // The app of an earlier test can still be setting its reminder, whose alarm may wake the phone.
        val next = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.single { it.type == AlarmManager.RTC }.triggerAtMs
        assertTrue(next <= System.currentTimeMillis() + DAY_MS)
    }

    /** The widget on the home screen, after Android has taken what it showed, as it does when the app is updated. */
    private fun blankWidget(app: OuiLearnApp): Pair<AppWidgetManager, IntArray> {
        val widgets = AppWidgetManager.getInstance(app)
        shadowOf(widgets).setAllowedToBindAppWidgets(true)
        assertTrue(widgets.bindAppWidgetIdIfAllowed(1, ComponentName(app, TodayWidgetReceiver::class.java)))
        return widgets to intArrayOf(1)
    }

    private fun shown(widgets: AppWidgetManager): List<String> {
        val found = mutableListOf<String>()
        fun walk(view: View) {
            if (view.visibility != View.VISIBLE) return
            if (view is TextView && view.text.isNotEmpty()) found += view.text.toString()
            if (view is ViewGroup) for (i in 0 until view.childCount) walk(view.getChildAt(i))
        }
        walk(shadowOf(widgets).getViewFor(1))
        return found
    }

    /** An update of the app can take minutes to put its decks in, and the widget has lost its numbers by then. */
    @Test
    @Config(sdk = [30], application = FreshApp::class)
    fun aWidgetIsNeverLeftBlankWhileTheDecksGoIn() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as FreshApp
        val ready = app.container.deckReady as MutableStateFlow<Boolean>
        ready.first { it }
        val decks = app.container.settings.current().deckVersions
        ready.value = false
        val (widgets, ids) = blankWidget(app)
        // Before setup it needs no decks to say so.
        assertTrue(TodayWidget.update(app, widgets, ids, blank = true))
        assertEquals(listOf("Open OuiLearn to set it up", "Open"), shown(widgets))

        app.container.settings.update { it.copy(onboarded = true, deckVersions = emptyMap()) }
        assertFalse(TodayWidget.update(app, widgets, ids, blank = true))
        assertEquals(listOf("Open OuiLearn to see today’s cards", "Open"), shown(widgets))

        // The cards of the version before are there, and Today shows their numbers too.
        app.container.settings.update { it.copy(deckVersions = decks) }
        assertFalse(TodayWidget.update(app, widgets, ids, blank = true))
        assertTrue("${shown(widgets)}", shown(widgets).any { it.startsWith("Today:") } && "Study" in shown(widgets))

        // What the broadcast leaves to a worker: it waits for the decks.
        val worker = async { TestListenableWorkerBuilder<WidgetWorker>(app).build().doWork() }
        delay(200)
        assertFalse(worker.isCompleted)
        ready.value = true
        assertEquals(ListenableWorker.Result.success(), worker.await())
    }

    @Test
    @Config(sdk = [30], application = FullDeviceApp::class)
    fun aWidgetIsNotLeftBlankOnAFullDevice() = runBlocking {
        val app = RuntimeEnvironment.getApplication() as FullDeviceApp
        val (widgets, ids) = blankWidget(app)
        assertTrue(TodayWidget.update(app, widgets, ids, blank = true))
        assertEquals(listOf("Open OuiLearn to see today’s cards", "Open"), shown(widgets))
        val next = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.single().triggerAtMs
        assertTrue(next <= System.currentTimeMillis() + TodayWidget.RETRY_MS)
    }

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
