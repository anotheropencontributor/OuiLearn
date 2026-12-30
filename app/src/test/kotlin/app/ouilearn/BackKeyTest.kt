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
import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.settingsStore
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** Android's Back comes as a key. One press leaves a page used by touch, wherever the cursor is, and isn't taken for a keyboard's way back to a list. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rGB-w1280dp-h800dp-land-xhdpi", application = FreshApp::class)
class BackKeyTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    init {
        Locale.setDefault(Locale.UK)
    }

    @Test
    fun backLeavesMyNotesFromInsideANote() = inApp { scenario ->
        tap("Browse")
        tap("My notes")
        tap("New note")
        val text = hasSetTextAction() and !hasContentDescription("Title")
        write(text)
        // Some keyboards on the screen send their Delete as a key.
        scenario.press(KeyEvent.KEYCODE_DEL, KeyEvent.FLAG_SOFT_KEYBOARD)
        scenario.press(KeyEvent.KEYCODE_BACK)
        waitUntil { compose.onAllNodes(text).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    @Config(qualifiers = "en-rGB-w412dp-h915dp-port-xhdpi")
    fun onePressLeavesTheSearchOnAPhone() = inApp { scenario ->
        tap("Browse")
        tap("Search words, lessons, and texts")
        write(hasSetTextAction())
        scenario.press(KeyEvent.KEYCODE_BACK)
        waitUntil { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty() }
    }

    /** Android itself does nothing with Esc on a page. It leads out here as on a computer, and never out of the app. */
    @Test
    fun escOnAKeyboardGoesBack() = inApp { scenario ->
        tap("Browse")
        tap("Search words, lessons, and texts")
        write(hasSetTextAction())
        // The first may only take the cursor out of the field.
        repeat(2) { if (compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()) scenario.press(KeyEvent.KEYCODE_ESCAPE) }
        waitUntil { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty() }
        repeat(3) { scenario.press(KeyEvent.KEYCODE_ESCAPE) }
        scenario.onActivity { assertFalse(it.isFinishing) }
    }

    /** With a step open at the side of the routine, Esc closes the step and Back leaves the page, as it does without one. */
    @Test
    fun escClosesTheStepAtTheSideAndBackLeavesThePage() = inApp { scenario ->
        val step = hasContentDescription("Remove this step")
        fun open(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        fun openStep() {
            tap("Flashcards")
            waitUntil { open(step) }
        }
        tap("Settings")
        tap("Routine")
        openStep()
        scenario.press(KeyEvent.KEYCODE_ESCAPE)
        assertFalse(open(step))
        assertTrue(open(hasText("Share this routine")))
        openStep()
        scenario.press(KeyEvent.KEYCODE_BACK)
        waitUntil { !open(step) && !open(hasText("Share this routine")) }
    }

    /** A dialog keeps a place for the arrow keys. Back must not stop there on its way out of a field. */
    @Test
    fun oneBackClosesADialogFromItsField() = inApp {
        tap("Settings")
        tap("Help and about")
        tap("Report a bug")
        val field = hasSetTextAction() and hasText("Short summary of the bug")
        write(field)
        val dialog = ShadowDialog.getLatestDialog()
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            compose.runOnUiThread { dialog.dispatchKeyEvent(KeyEvent(action, KeyEvent.KEYCODE_BACK)) }
            compose.waitForIdle()
        }
        assertFalse(dialog.isShowing)
        compose.onNode(field).assertDoesNotExist()
    }

    @Test
    fun arrowsMoveWithAKeyboardAndATouchEndsThat() = inApp { scenario ->
        waitUntil { compose.onAllNodes(hasText("Conjugation")).fetchSemanticsNodes().isNotEmpty() }
        fun selected() = compose.onAllNodes(isFocused() and hasClickAction()).fetchSemanticsNodes().size
        scenario.press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals(1, selected())
        compose.onAllNodes(isRoot()).onFirst().performTouchInput { click(Offset(2f, height / 2f)) }
        compose.waitForIdle()
        assertEquals(0, selected())
        scenario.press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals(1, selected())
    }

    private fun inApp(test: (ActivityScenario<OuiLearnActivity>) -> Unit) {
        val app = RuntimeEnvironment.getApplication()
        runBlocking { SettingsRepository(app.settingsStore).update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true, animations = false, firstDays = false) } }
        ActivityScenario.launch<OuiLearnActivity>(Intent(app, OuiLearnActivity::class.java)).use(test)
    }

    /** Puts the cursor into [field] with a finger. */
    private fun write(field: SemanticsMatcher) {
        waitUntil { compose.onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(field).onLast().performTouchInput { click() }
        waitUntil { compose.onAllNodes(field and isFocused()).fetchSemanticsNodes().isNotEmpty() }
    }

    /** One press of a key, on which the finger stays for a moment. */
    private fun ActivityScenario<OuiLearnActivity>.press(key: Int, flags: Int = 0) {
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            onActivity { it.dispatchKeyEvent(KeyEvent(0, 0, action, key, 0, 0, 0, 0, flags)) }
            compose.waitForIdle()
        }
    }

    private fun waitUntil(met: () -> Boolean) = compose.waitUntil(30_000, met)

    private fun tap(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil { compose.onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(button).onFirst().performTouchInput { click() }
        compose.waitForIdle()
    }
}
