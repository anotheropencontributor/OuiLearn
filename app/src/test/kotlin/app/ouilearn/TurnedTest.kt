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

import android.content.Intent
import android.content.res.Configuration
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.settingsStore
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * What was typed or chosen, once Android has built the page anew at another size: after it closed the
 * app in the background, or after a change it doesn't leave to the app, such as the text size.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rGB-w412dp-h915dp-xhdpi", application = FreshApp::class)
class TurnedTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    init {
        Locale.setDefault(Locale.UK)
    }

    @Test
    fun aNewCardAndAPasswordOutliveATurn() {
        val app = RuntimeEnvironment.getApplication()
        runBlocking { SettingsRepository(app.settingsStore).update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true, animations = false) } }
        ActivityScenario.launch<OuiLearnActivity>(Intent(Intent.ACTION_MAIN).setClass(app, OuiLearnActivity::class.java)).use { scenario ->
            click("Browse")
            click("Add a card")
            val french = hasSetTextAction() and hasText("French")
            compose.onNode(french).performTextInput("une valise")
            for (size in listOf("w915dp-h412dp-land", "w841dp-h701dp-land", "w412dp-h915dp-port")) {
                scenario.turn(size)
                compose.onNode(french).assertTextContains("une valise")
            }
            // A turn is no return, so nothing is said about a draft until the page was left.
            assertTrue(compose.onAllNodesWithText("Not saved yet").fetchSemanticsNodes().isEmpty())
            click("Cancel")
            click("Add a card")
            compose.onNode(french).assertTextContains("une valise")
            click("Discard")
            assertTrue(compose.onAllNodesWithText("Not saved yet").fetchSemanticsNodes().isEmpty())
            click("Cancel")

            click("Settings")
            click("Backups and data")
            click("Export backup")
            click("Protect with a password")
            scenario.turn("w915dp-h412dp-land")
            // Without it the backup would be written open, by someone who asked for a password.
            compose.onNode(isToggleable() and hasText("Protect with a password", substring = true)).assertIsOn()
        }
    }

    /**
     * A turn, a keyboard that comes or goes, or a screen with another density builds nothing anew: the
     * same activity draws the page again, with the cursor where it was.
     */
    @Test
    fun aTurnOrAKeyboardIsDrawnInPlace() {
        val app = RuntimeEnvironment.getApplication()
        runBlocking { SettingsRepository(app.settingsStore).update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true, animations = false) } }
        Robolectric.buildActivity(OuiLearnActivity::class.java, Intent(Intent.ACTION_MAIN).setClass(app, OuiLearnActivity::class.java)).use { controller ->
            val activity = controller.setup().get()
            click("Browse")
            click("Add a card")
            val french = hasSetTextAction() and hasText("French")
            compose.onNode(french).performTextInput("une valise")
            val changes = listOf(
                "w915dp-h412dp-land" to 915,
                "keysexposed-qwerty-navexposed-dpad" to 915,
                "w412dp-h915dp-port" to 412,
                "keyshidden-nokeys-navhidden-nonav" to 412,
                "w802dp-h802dp-hdpi" to 802,
            )
            for ((change, width) in changes) {
                RuntimeEnvironment.setQualifiers("+$change")
                val _ = controller.configurationChange(Configuration(app.resources.configuration))
                compose.waitForIdle()
                assertSame(change, activity, controller.get())
                assertEquals(width, activity.resources.configuration.screenWidthDp)
                compose.onNode(french and isFocused()).assertTextContains("une valise")
            }
        }
    }

    private fun ActivityScenario<OuiLearnActivity>.turn(size: String) {
        RuntimeEnvironment.setQualifiers("+$size")
        val _ = recreate()
        compose.waitForIdle()
    }

    private fun click(name: String) {
        val button = (hasContentDescription(name) or hasText(name, substring = name.length > 20)) and hasClickAction() and !hasSetTextAction()
        compose.waitUntil(60_000) { compose.onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }
}
