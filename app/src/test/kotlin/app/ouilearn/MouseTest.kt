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

import android.content.ClipboardManager
import android.content.Intent
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performMultiModalInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performTrackpadInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.withKeyDown
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import app.ouilearn.ui.Launch
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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

/** A tablet with a mouse, a trackpad, and a keyboard, beside the fingers it always had. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rGB-w800dp-h1280dp-xhdpi", application = FreshApp::class)
class MouseTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = RuntimeEnvironment.getApplication() as OuiLearnApp
    private val copy = hasText("Copy the French")
    private val row = hasText("à bientôt") and hasClickAction() and !hasSetTextAction()

    private lateinit var scenario: ActivityScenario<OuiLearnActivity>

    init {
        Locale.setDefault(Locale.UK)
    }

    @Test
    fun aRightClickOnAWordOpensItsMenuAndNotItsPage() = inApp {
        words()
        compose.onAllNodes(row).onFirst().performMouseInput { rightClick() }
        waitFor(copy)
        assertTrue("the word opened", shows(row))
        tap(copy)
        waitGone(copy)
        val clip = app.getSystemService(ClipboardManager::class.java).primaryClip
        assertEquals("à bientôt", clip?.getItemAt(0)?.text?.toString())
    }

    /** Android gives the button on a pen's side as a mouse's right button. */
    @Test
    fun aPenOpensTheWordWithItsButtonHeldToo() = inApp {
        words()
        val at = compose.onAllNodes(row).onFirst().fetchSemanticsNode().boundsInWindow.center
        val pen = MotionEvent.PointerProperties().apply { toolType = MotionEvent.TOOL_TYPE_STYLUS }
        val tip = MotionEvent.PointerCoords().apply { x = at.x; y = at.y; pressure = 1f; size = 1f }
        val down = SystemClock.uptimeMillis()
        for ((action, time) in listOf(MotionEvent.ACTION_DOWN to down, MotionEvent.ACTION_UP to down + 50)) {
            val event = MotionEvent.obtain(down, time, action, 1, arrayOf(pen), arrayOf(tip), 0, MotionEvent.BUTTON_STYLUS_SECONDARY, 1f, 1f, 0, 0, InputDevice.SOURCE_STYLUS, 0)
            scenario.onActivity { it.dispatchTouchEvent(event) }
            compose.waitForIdle()
        }
        waitGone(row)
        assertFalse("the pen opened the menu", shows(copy))
    }

    /** Both keys that ask for a menu, on the row that has the focus. Where nothing has a menu, Android would open an empty one of its own, which takes every key. */
    @Test
    fun theMenuKeyOpensTheMenuOfTheRowItIsOn() = inApp(touch = false) {
        assertTrue("Android's own menu opened", press(KeyEvent.KEYCODE_MENU))
        words()
        for ((key, meta) in listOf(KeyEvent.KEYCODE_MENU to 0, KeyEvent.KEYCODE_F10 to KeyEvent.META_SHIFT_ON)) {
            compose.onAllNodes(row).onFirst().requestFocus()
            compose.waitForIdle()
            press(key, meta)
            waitFor(copy)
            tap(copy)
            waitGone(copy)
        }
    }

    /** A finger can't select a paragraph on Android, so the menu takes the whole of it. */
    @Test
    fun aRightClickOnAParagraphOffersToCopyIt() = inApp {
        tap(hasContentDescription("Learn") or hasText("Learn"))
        tap(hasContentDescription("Reading") or hasText("Reading"))
        val card = hasText("Le corbeau et le renard") and hasClickAction()
        waitFor(hasScrollToIndexAction())
        compose.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(card)
        tap(card)
        val line = hasText("Un corbeau est sur une branche.", substring = true)
        waitFor(line)
        compose.onAllNodes(line).onFirst().performMouseInput { rightClick() }
        tap(copy)
        waitGone(copy)
        val clip = app.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text.toString()
        assertEquals("Un corbeau est sur une branche. Il a un gros fromage dans le bec.", clip)
    }

    /** A long press opens nothing new, and a screen reader is told of nothing new. */
    @Test
    fun aFingerAndAScreenReaderFindTheRowAsItWas() = inApp {
        words()
        val node = compose.onAllNodes(row).onFirst()
        assertFalse(SemanticsActions.CustomActions in node.fetchSemanticsNode().config)
        assertFalse(SemanticsActions.OnLongClick in node.fetchSemanticsNode().config)
        node.performTouchInput { longClick() }
        compose.waitForIdle()
        assertFalse("a long press opened the menu", shows(copy))
    }

    @Test
    fun theMenuKeyOpensTheMenuOfACardInStudy() {
        runBlocking {
            withTimeout(120_000) { app.container.deckReady.first { it } }
            app.container.study.prioritise("lx-chien-noun")
        }
        inApp(Intent(Launch.ACTION_STUDY)) {
            waitFor(hasText("Show answer") and hasClickAction())
            val page = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.IsTraversalGroup)).onFirst()
            page.performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
            waitFor(hasText("I know it", substring = true))
            assertFalse("the answer could be copied before it shows", shows(copy))
        }
    }

    @Test
    fun ctrlAndTheWheelOrAPinchOnATrackpadChangeTheTextSize() = inApp {
        words()
        val list = compose.onAllNodes(row).onFirst()
        list.performMouseInput { scroll(1f); scroll(-1f) }
        compose.waitForIdle()
        assertEquals(1f, scale(), 0.001f)
        list.performMultiModalInput {
            key { keyDown(Key.CtrlLeft) }
            mouse { scroll(-1f); scroll(-1f) }
            key { keyUp(Key.CtrlLeft) }
        }
        compose.waitUntil(10_000) { scale() > 1.09f }
        assertEquals(1.1f, scale(), 0.001f)
        waitFor(hasText("App text size"))
        compose.onAllNodes(row).onFirst().performTrackpadInput {
            scaleStart()
            scaleChangeBy(0.8f)
            scaleEnd()
        }
        compose.waitUntil(10_000) { scale() < 1.09f }
    }

    /** One press of a key as Android hands it to the app, and whether the app took all of it. */
    private fun press(key: Int, meta: Int = 0): Boolean = listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).map { action ->
        var taken = false
        scenario.onActivity { taken = it.dispatchKeyEvent(KeyEvent(0, 0, action, key, 0, meta)) }
        compose.waitForIdle()
        taken
    }.all { it }

    private fun scale() = app.container.settingsState.value?.uiTextScale ?: 0f

    private fun words() {
        tap(hasText("Browse") or hasContentDescription("Browse"))
        tap(hasText("Words and expressions"))
        waitFor(row)
    }

    private fun inApp(intent: Intent = Intent(Intent.ACTION_MAIN), touch: Boolean = true, test: () -> Unit) {
        // The first key pressed does this on a device. After a tap a row can't have the focus.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(touch)
        runBlocking {
            withTimeout(120_000) { app.container.deckReady.first { it } }
            app.container.settings.update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true, animations = false, firstDays = false) }
        }
        ActivityScenario.launch<OuiLearnActivity>(intent.setClass(app, OuiLearnActivity::class.java)).use {
            scenario = it
            test()
        }
    }

    private fun shows(what: SemanticsMatcher) = compose.onAllNodes(what).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(what: SemanticsMatcher) = compose.waitUntil(30_000) { shows(what) }

    private fun waitGone(what: SemanticsMatcher) = compose.waitUntil(30_000) { !shows(what) }

    private fun tap(what: SemanticsMatcher) {
        val button = what and hasClickAction() and !hasSetTextAction()
        waitFor(button)
        compose.onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }
}
