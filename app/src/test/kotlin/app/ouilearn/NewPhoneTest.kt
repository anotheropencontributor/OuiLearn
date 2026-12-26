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
import android.net.Uri
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.performClick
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

    private fun open(): ActivityController<OuiLearnActivity> =
        Robolectric.buildActivity(OuiLearnActivity::class.java, Intent(Intent.ACTION_MAIN).setClass(app, OuiLearnActivity::class.java)).setup()

    @Test
    fun aBackupFolderThatDidNotComeAlongIsAskedForOnce() {
        settings { it.copy(autoBackup = true, autoBackupFolder = FOLDER) }
        val first = open()
        waitFor(LOST)
        compose.onNode(hasText("Choose a folder")).performClick()
        compose.waitUntil(5_000) { shadowOf(first.get()).nextStartedActivityForResult?.intent?.action == Intent.ACTION_OPEN_DOCUMENT_TREE }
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
        compose.waitUntil(5_000) { shadowOf(activity.get()).lastRequestedPermission != null }
        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), shadowOf(activity.get()).lastRequestedPermission.requestedPermissions.toList())
        activity.pause().stop().destroy()
    }

    private companion object {
        const val FOLDER = "content://com.android.externalstorage.documents/tree/primary%3ADocuments"
        const val LOST = "Automatic backups can’t reach their folder"
    }
}
