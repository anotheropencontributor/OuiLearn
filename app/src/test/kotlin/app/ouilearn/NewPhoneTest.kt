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

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Looper
import android.provider.Settings as AndroidSettings
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import app.ouilearn.core.deck.Level
import app.ouilearn.data.AutoBackup
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.settingsStore
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The first starts on a new phone, where the settings came along and what Android allows didn't. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rGB-w412dp-h915dp-xhdpi", application = FreshApp::class)
class NewPhoneTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    init {
        Locale.setDefault(Locale.UK)
    }

    private val app = RuntimeEnvironment.getApplication() as FreshApp

    @Before
    fun setUpIsDone() = settings { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true, animations = false) }

    private fun settings(change: (Settings) -> Settings) = runBlocking { SettingsRepository(app.settingsStore).update(change) }

    private fun shown(text: String) = compose.onAllNodes(hasText(text) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(text: String) = compose.waitUntil(30_000) { shown(text) }

    /** What a message's button opens is opened on the main thread, which here runs only when told to. */
    private fun onceMainThreadRan(condition: () -> Boolean) = compose.waitUntil(5_000) {
        shadowOf(Looper.getMainLooper()).idle()
        condition()
    }

    private fun open(): ActivityController<OuiLearnActivity> =
        Robolectric.buildActivity(OuiLearnActivity::class.java, Intent(Intent.ACTION_MAIN).setClass(app, OuiLearnActivity::class.java)).setup()

    @Test
    fun aBackupFolderThatDidNotComeAlongIsAskedForOnce() {
        settings { it.copy(autoBackup = true, autoBackupFolder = FOLDER) }
        val first = open()
        waitFor(LOST)
        compose.onNode(hasText("Choose a folder")).performClick()
        onceMainThreadRan { shadowOf(first.get()).nextStartedActivityForResult?.intent?.action == Intent.ACTION_OPEN_DOCUMENT_TREE }
        first.pause().stop().destroy()
        val second = open()
        waitFor("Browse")
        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()
        assertFalse(shown(LOST))
        second.pause().stop().destroy()
    }

    @Test
    fun aFolderTheAppMayWriteToIsNotLost() {
        val settings = Settings(autoBackup = true, autoBackupFolder = FOLDER)
        assertTrue(AutoBackup.folderLost(app, settings))
        assertFalse("off", AutoBackup.folderLost(app, settings.copy(autoBackup = false)))
        app.contentResolver.takePersistableUriPermission(Uri.parse(FOLDER), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        assertFalse(AutoBackup.folderLost(app, settings))
    }

    @Test
    fun remindersThatCameAlongAskForTheirPermission() {
        settings { it.copy(remindersEnabled = true) }
        val activity = open()
        waitFor("Reminders need your permission")
        compose.onNode(hasText("Allow notifications")).performClick()
        onceMainThreadRan { shadowOf(activity.get()).lastRequestedPermission != null }
        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), shadowOf(activity.get()).lastRequestedPermission.requestedPermissions.toList())
        activity.pause().stop().destroy()
    }

    @Test
    fun aSecondNoticeWaitsForTheFirstAndIsNotLostOnAnotherPage() {
        settings { it.copy(remindersEnabled = true, autoBackup = true, autoBackupFolder = FOLDER, startLevel = Level.B1) }
        val activity = open()
        val allow = "Reminders need your permission"
        compose.waitUntil(30_000) { shown(LOST) || shown(allow) }
        val (first, second) = if (shown(LOST)) LOST to allow else allow to LOST
        assertFalse(shown(second))
        // Off the page with the tabs while the first still stands there, and back once it is gone.
        for (name in listOf("Settings", "What you study", "Easier words")) {
            waitFor(name)
            compose.onAllNodes((hasText(name) or hasContentDescription(name)) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        }
        compose.waitUntil(30_000) { !shown("Browse") }
        compose.waitUntil(60_000) {
            compose.mainClock.advanceTimeBy(1_000)
            !shown(first)
        }
        assertFalse("$second, on a page without the tabs", shown(second))
        compose.runOnUiThread { activity.get().onBackPressedDispatcher.onBackPressed() }
        waitFor(second)
        activity.pause().stop().destroy()
    }

    @Test
    fun remindersAndroidRefusesSayHowToAllowThem() {
        settings { it.copy(remindersEnabled = true) }
        val activity = open()
        waitFor("Reminders need your permission")
        compose.onNode(hasText("Allow notifications")).performClick()
        onceMainThreadRan { shadowOf(activity.get()).lastRequestedPermission != null }
        val asked = shadowOf(activity.get()).lastRequestedPermission
        compose.runOnUiThread { activity.get().onRequestPermissionsResult(asked.requestCode, asked.requestedPermissions, intArrayOf(PackageManager.PERMISSION_DENIED)) }
        waitFor("Notifications are turned off for OuiLearn")
        onceMainThreadRan { !reminds() }
        compose.onNode(hasText("Open settings")).performClick()
        onceMainThreadRan { reminds() }
        onceMainThreadRan { shadowOf(activity.get()).nextStartedActivity?.action == AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS }
        activity.pause().stop().destroy()
    }

    private fun reminds() = runBlocking { SettingsRepository(app.settingsStore).current().remindersEnabled }

    private companion object {
        const val FOLDER = "content://com.android.externalstorage.documents/tree/primary%3ADocuments"
        const val LOST = "Automatic backups can’t reach their folder"
    }
}
