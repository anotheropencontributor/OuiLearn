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
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.settingsStore
import app.ouilearn.reminders.Reminders
import app.ouilearn.ui.Launch
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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

/** Coming back to the app after a while, also once Android has closed it in the background. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rGB-w412dp-h915dp-xhdpi", application = FreshApp::class)
class ComeBackTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    init {
        Locale.setDefault(Locale.UK)
    }

    private val app = RuntimeEnvironment.getApplication() as FreshApp

    @Before
    fun setUpIsDone() = runBlocking {
        SettingsRepository(app.settingsStore).update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true, animations = false) }
    }

    private fun waitFor(text: String) = compose.waitUntil(30_000) {
        compose.onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun build() = Robolectric.buildActivity(OuiLearnActivity::class.java, Intent(Intent.ACTION_MAIN).setClass(app, OuiLearnActivity::class.java))

    private fun open(): ActivityController<OuiLearnActivity> = build().setup().also { waitFor("Browse") }

    /** Android closed the app and gives its pages back, and [intent] is what brings the learner back. */
    private fun ActivityController<OuiLearnActivity>.closedAndOpenedBy(intent: Intent): ActivityController<OuiLearnActivity> {
        val saved = Bundle()
        pause().stop().saveInstanceState(saved).destroy()
        return build().create(saved).start().restoreInstanceState(saved).postCreate(saved).newIntent(intent).resume().visible()
    }

    @Test
    fun theLookUpShortcutOpensTheSearch() {
        val back = open().closedAndOpenedBy(Intent(app, OuiLearnActivity::class.java).setAction(Launch.ACTION_SEARCH))
        compose.waitUntil(30_000) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        back.pause().stop().destroy()
    }

    @Test
    fun aSharedWordIsLookedUp() {
        val share = Intent(app, OuiLearnActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "difficile")
        val back = open().closedAndOpenedBy(share)
        waitFor("Clear search")
        waitFor("difficile")
        back.pause().stop().destroy()
    }

    @Test
    fun aSharedFileWithNothingInItSaysSo() {
        val file = Uri.parse("content://org.example.files/vide.txt")
        shadowOf(app.contentResolver).registerInputStream(file, ByteArray(0).inputStream())
        val activity = open().newIntent(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, file))
        waitFor("There are no words in this file.")
        activity.pause().stop().destroy()
    }

    /** A card can be on screen when the phone is put away, and that isn't study. */
    @Test
    fun answersAreNotTimedWhileTheAppIsAway() {
        val activity = open()
        val clock = app.container.answerClock
        fun runs(): Boolean = clock.now().let { before -> Thread.sleep(20); clock.now() > before }
        // Behind a dialog of the system's or beside another app, the card can still be read.
        activity.pause()
        assertTrue(runs())
        activity.stop()
        assertFalse(runs())
        activity.restart().resume()
        assertTrue(runs())
        // A second one takes its place, and starts before the first has stopped.
        val second = build().create().start()
        activity.pause().stop()
        assertTrue(runs())
        second.stop()
        assertFalse(runs())
        second.destroy()
        activity.destroy()
    }

    @Test
    fun openingTheAppTakesTheReminderAway() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val shown = shadowOf(app.getSystemService(NotificationManager::class.java))
        val activity = open().pause().stop()
        runBlocking {
            withTimeout(120_000) { app.container.deckReady.first { it } }
            app.container.settings.update { it.copy(remindersEnabled = true) }
            Reminders.remind(app, app.container, app.container.settings.current())
        }
        assertEquals(1, shown.size())
        activity.restart().start().resume()
        assertEquals(0, shown.size())
        activity.pause().stop().destroy()
    }
}
