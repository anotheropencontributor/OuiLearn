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

package app.ouilearn

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteFullException
import android.provider.Settings
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import app.ouilearn.data.AutoBackupWorker
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.settingsStore
import app.ouilearn.reminders.RealignWorker
import app.ouilearn.reminders.ReminderWorker
import app.ouilearn.widget.TodayWidget
import java.util.Locale
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A start with no room to open the learner's data: the page that says so, and the way back into the app. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rGB-w412dp-h915dp-xhdpi", application = FullDeviceApp::class)
class DeviceFullTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = RuntimeEnvironment.getApplication() as FullDeviceApp

    init {
        Locale.setDefault(Locale.UK)
    }

    private fun shows(text: String) = compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun saysSoAndOpensOnceThereIsRoom() {
        ActivityScenario.launch(OuiLearnActivity::class.java).use {
            compose.waitUntil(10_000) { shows("Your device is full") }
            // A new learner has nothing to lose yet.
            assertTrue(shows("free space to get started."))
            assertTrue(!shows("Don’t uninstall OuiLearn"))
            assertTrue(app.getDatabasePath(OuiDatabase.NAME).run { parentFile!!.mkdirs(); createNewFile() })
            it.recreate()
            compose.waitUntil(10_000) { shows("Nothing is lost.") }
            assertTrue(shows("Don’t uninstall OuiLearn"))
            compose.onNodeWithText("Try again").assertHeightIsAtLeast(48.dp).performClick()
            compose.waitUntil(10_000) { shows("There still isn’t enough space.") }
            assertNull(app.opened.value)

            app.full = false
            compose.onNodeWithText("Try again").performClick()
            compose.waitUntil(30_000) { app.opened.value != null && !shows("Your device is full") }
        }
    }

    @Test
    fun opensByItselfWhenTheLearnerComesBackAndKeepsWhatWasAskedFor() {
        runBlocking { SettingsRepository(app.settingsStore).update { it.copy(onboarded = true) } }
        val lookUp = Intent(app, OuiLearnActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "bonjour")
        ActivityScenario.launch<OuiLearnActivity>(lookUp).use { scenario ->
            compose.waitUntil(10_000) { shows("Your device is full") }
            // Turning the phone, or Android closing the app while something is deleted elsewhere.
            scenario.recreate()
            compose.waitUntil(10_000) { shows("Your device is full") }
            scenario.moveToState(Lifecycle.State.CREATED)
            app.full = false
            scenario.moveToState(Lifecycle.State.RESUMED)
            compose.waitUntil(30_000) { app.opened.value != null && !shows("Your device is full") }
            compose.waitUntil(30_000) { shows("bonjour") }
        }
    }

    @Test
    fun offersTheStorageSettingsWhereThePhoneHasThem() {
        val page = Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
        val settings = ComponentName("com.android.settings", "com.android.settings.Storage")
        ActivityScenario.launch(OuiLearnActivity::class.java).use {
            compose.waitUntil(10_000) { shows("Your device is full") }
            compose.onNodeWithText("Open storage settings").assertDoesNotExist()
        }
        shadowOf(app.packageManager).run {
            val _ = addActivityIfNotPresent(settings)
            addIntentFilterForActivity(settings, IntentFilter(page.action).apply { addCategory(Intent.CATEGORY_DEFAULT) })
        }
        ActivityScenario.launch(OuiLearnActivity::class.java).use {
            compose.waitUntil(10_000) { shows("Open storage settings") }
            compose.onNodeWithText("Open storage settings").performClick()
            compose.waitForIdle()
            assertEquals(page.action, shadowOf(app).nextStartedActivity.action)
        }
    }

    /** Nothing that runs without the app on screen may fail for want of room, or give up for good. */
    @Test
    fun backgroundWorkWaitsForRoom() = runBlocking {
        assertEquals(ListenableWorker.Result.success(), TestListenableWorkerBuilder<ReminderWorker>(app).build().doWork())
        assertEquals(ListenableWorker.Result.success(), TestListenableWorkerBuilder<RealignWorker>(app).build().doWork())
        assertEquals(ListenableWorker.Result.failure(), TestListenableWorkerBuilder<AutoBackupWorker>(app).build().doWork())
        TodayWidget.update(app, AppWidgetManager.getInstance(app), intArrayOf(1))
        assertNotNull(shadowOf(app.getSystemService(AlarmManager::class.java)).peekNextScheduledAlarm())
        assertNull(app.opened.value)

        app.full = false
        val opened = app.openAgain()
        assertNotNull(opened)
        assertSame(opened, app.openAgain())
    }

    /** WorkManager's own database can't open either, which by default stops the app. */
    @Test
    fun workManagerWaitsForRoomToo() {
        val handler = app.workManagerConfiguration.initializationExceptionHandler!!
        val failure = IllegalStateException("The file system on the device is in a bad state.", SQLiteDiskIOException("disk I/O error (code 4874 SQLITE_IOERR_SHMSIZE)"))
        handler.accept(failure)
        app.full = false
        assertThrows(IllegalStateException::class.java) { handler.accept(failure) }
    }

    /** A job that Android starts reads WorkManager's database on its executor, where an error would stop the app. */
    @Test
    fun aJobStartedOnAFullDeviceDoesNotStopTheApp() {
        val before = Thread.getDefaultUncaughtExceptionHandler()
        val uncaught = LinkedBlockingQueue<Throwable>()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> uncaught.put(e) }
        try {
            val executor = app.workManagerConfiguration.taskExecutor
            executor.execute { throw SQLiteFullException("database or disk is full (code 13 SQLITE_FULL)") }
            executor.execute { error("a mistake") }
            assertEquals("a mistake", uncaught.poll(10, TimeUnit.SECONDS)?.message)
            assertNull(uncaught.poll(200, TimeUnit.MILLISECONDS))
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
    }
}

/** The real app on a phone with no room left until [full] is false. */
class FullDeviceApp : OuiLearnApp() {
    @Volatile var full = true

    override fun onCreate() {
        WorkManagerTestInitHelper.initializeTestWorkManager(this)
        super.onCreate()
    }

    override fun makeContainer(): AppContainer =
        if (full) throw SQLiteFullException("database or disk is full (code 13 SQLITE_FULL)") else super.makeContainer()

    override fun freeSpace(): Long = if (full) 0 else Long.MAX_VALUE
}
