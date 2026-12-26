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

package app.ouilearn.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The way through the whole app with the keyboard alone: where it stands after going back, and how it crosses to a page beside its list. */
@OptIn(ExperimentalTestApi::class)
class KeyboardWayTest {
    private val back = DirectNavigationEventInput()

    @Test
    fun goingBackReturnsToTheTileItLeft() = inApp {
        waitFor("Conjugation")
        tabTo("Conjugation")
        press(Key.Enter)
        waitFor("The A1 tenses")
        waitFor("Start")
        escape()
        waitUntilFocused("Conjugation")
        press(Key.Tab)
        assertContains(focused(), "Le or la?")
    }

    @Test
    fun arrowsWalkAWordListAndEnterGoesIntoTheWord() = inApp(Launch.LookUp("faire")) {
        waitFor("Pick a word in the list to see it here.")
        waitForRow("faire, to do")
        tabTo("faire, to do")
        press(Key.DirectionDown)
        val second = focused()
        assertTrue("faire, to do" !in second)
        press(Key.DirectionDown)
        val third = focused()
        assertTrue(third != second)
        press(Key.DirectionUp)
        assertEquals(second, focused())
        press(Key.Enter)
        waitUntil("the word's page", timeoutMillis = 30_000) { focused() != second }
        escape()
        waitUntilFocused(second)
        press(Key.F6)
        assertTrue(focused() != second)
        press(Key.F6)
        assertEquals(second, focused())
    }

    @Test
    fun theSearchHandsOverToItsResults() = inApp {
        waitFor("Conjugation")
        press(Key.F, Key.CtrlLeft)
        onNode(hasSetTextAction()).performTextInput("maison")
        waitForRow("une maison")
        press(Key.DirectionDown)
        waitUntilFocused("une maison")
        press(Key.Enter)
        waitFor("Add to my cards")
        press(Key.Enter)
        waitUntil("the word's page", timeoutMillis = 30_000) { focused().isNotEmpty() && "une maison" !in focused() }
    }

    @Test
    fun holdingEnterChecksAnAnswerAndStaysOnIt() = inApp {
        waitFor("Conjugation")
        click("Conjugation")
        click("Start")
        // A beginner chooses a form until they ask to type.
        waitFor("Type the answers instead")
        click("Type the answers instead")
        waitFor("Check")
        onNode(hasSetTextAction()).performTextInput("je")
        onAllNodes(isRoot()).onFirst().performKeyInput {
            keyDown(Key.Enter)
            advanceEventTime(3_000)
            keyUp(Key.Enter)
        }
        waitFor("Not quite")
        press(Key.Enter)
        waitFor("Check")
    }

    @Test
    fun theMenuKeyOpensTheMenuOfTheCard() = inApp(Launch.Study) {
        waitFor("Show answer")
        press(Key.F10, Key.ShiftLeft)
        waitFor("Open full entry")
    }

    @Test
    fun tabGoesFromTheFrenchPastTheAccentsToTheEnglish() = inApp {
        click("Browse")
        click("Add a card")
        onNode(hasSetTextAction() and hasText("French")).performClick()
        press(Key.Tab)
        assertContains(focused(), "English")
        press(Key.Tab, Key.ShiftLeft)
        assertContains(focused(), "œ")
    }

    @Test
    fun arrowsMoveBetweenTheChoicesOfASetting() = inApp {
        click("Settings")
        tabTo("Your French, France")
        press(Key.Enter)
        waitUntilFocused("France")
        press(Key.DirectionDown)
        waitUntilFocused("Québec")
        press(Key.DirectionUp)
        press(Key.DirectionDown)
        press(Key.Enter)
        waitForRow("Your French, Québec")
    }

    private fun inApp(launch: Launch? = null, test: DesktopComposeUiTest.() -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false) }, EnglishChoice.UK) { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent {
                val dispatcher = LocalNavigationEventDispatcherOwner.current!!.navigationEventDispatcher
                DisposableEffect(dispatcher) {
                    dispatcher.addInput(back)
                    onDispose { dispatcher.removeInput(back) }
                }
                Screens(app, launch = launch, onLaunchHandled = {})
            }
            test()
        }
    }

    private fun DesktopComposeUiTest.press(key: Key, with: Key? = null) {
        onAllNodes(isRoot()).onLast().performKeyInput { if (with == null) pressKey(key) else withKeyDown(with) { pressKey(key) } }
        waitForIdle()
    }

    /** The key as the app's window handles it, which hands it on as a step back. */
    private fun DesktopComposeUiTest.escape() {
        press(Key.Escape)
        runOnIdle { back.backCompleted() }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.tabTo(name: String) {
        repeat(40) {
            if (name in focused()) return
            press(Key.Tab)
        }
        error("Tab never came to $name, but to ${focused()}")
    }

    /** What the place with the keyboard says, or nothing while only the window has it. */
    private fun DesktopComposeUiTest.focused(): String = onAllNodes(isFocused()).fetchSemanticsNodes().joinToString(" ", transform = ::said)

    private fun said(node: SemanticsNode): String {
        val said = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        return said.ifEmpty { node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } }.joinToString(", ")
    }

    private fun DesktopComposeUiTest.waitUntilFocused(name: String) = waitUntil("the keyboard on $name", timeoutMillis = 30_000) { name in focused() }

    private fun DesktopComposeUiTest.waitFor(name: String) = waitUntil(name, timeoutMillis = 30_000) {
        onAllNodes(hasText(name) or hasContentDescription(name)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun DesktopComposeUiTest.waitForRow(name: String) = waitUntil("the row $name", timeoutMillis = 30_000) {
        onAllNodes(hasClickAction()).fetchSemanticsNodes().any { name in said(it) }
    }

    private fun DesktopComposeUiTest.click(name: String) {
        waitFor(name)
        onAllNodes((hasText(name) or hasContentDescription(name)) and hasClickAction()).onFirst().performClick()
        waitForIdle()
    }
}
