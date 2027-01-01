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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The steps of a page, which move to the side as tabs do, from one frame to the next. */
@OptIn(ExperimentalTestApi::class)
class SideStepsTest {
    /** The bar is the same on both, and would only blink. */
    @Test
    fun theChoicesOfATrainerComeFromTheEndUnderAStillBar() = moving(412, 915) {
        press("Le or la?")
        waitFor("Or start one of these")
        waitForIdle()
        val bar = left("Le or la?")
        comesFrom(end = true, "Practice mode") { press("Change") }
        assertEquals(bar, left("Le or la?"))
        comesFrom(end = false, "Or start one of these") { press("Back") }
    }

    @Test
    fun aStepToAddIsChosenSetUpAndLeftSideways() = moving(412, 1200) {
        openAddStep()
        comesFrom(end = true, "Any tense") { press("Conjugation") }
        comesFrom(end = true, "Save") { press("Any tense") }
        comesFrom(end = false, "Choose a tense") { press("Back") }
        comesFrom(end = false, "Paste a routine") { press("Back") }
    }

    /** The step that is going hears it no longer, or the second press would do nothing. */
    @Test
    fun backPressedTwiceGoesTwoStepsBack() {
        val back = DirectNavigationEventInput()
        moving(412, 1200, back) {
            openAddStep()
            press("Conjugation")
            waitFor("Any tense")
            waitForIdle()
            mainClock.autoAdvance = false
            repeat(2) {
                runOnUiThread { back.backCompleted() }
                repeat(2) { mainClock.advanceTimeByFrame() }
            }
            mainClock.autoAdvance = true
            waitUntil("the routine", 30_000) { !shows("Paste a routine") }
        }
    }

    /** In a window the arrow back belongs to the step that has one, and the window keeps its title. */
    @Test
    fun aPastedRoutineComesFromTheEndAndItsMessageFromTheStart() = moving(1440, 900) {
        val sent = Routine(name = "Voyage", items = listOf(RoutineItem(RoutineKind.LeOuLa, 15)))
        openAddStep()
        press("Paste a routine")
        waitFor("The message")
        onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(RoutineCode.write(sent))
        waitForIdle()
        comesFrom(end = true, "Voyage") { press("Show the routine") }
        comesFrom(end = false, "The message") { press("Back") }
        assertTrue(!shows("Voyage"))
    }

    /** Presses with [act] and follows [text] of the step that comes, from its first frame to its place. */
    private fun DesktopComposeUiTest.comesFrom(end: Boolean, text: String, act: () -> Unit) {
        mainClock.autoAdvance = false
        act()
        waitUntil(text, 30_000) {
            mainClock.advanceTimeByFrame()
            Thread.sleep(5)
            shows(text)
        }
        val first = left(text)
        mainClock.autoAdvance = true
        waitForIdle()
        val there = left(text)
        assertTrue(if (end) first > there + 2 else first < there - 2, "$text came from $first to $there")
    }

    private fun DesktopComposeUiTest.openAddStep() {
        press("Settings")
        press("Routine")
        press("Add a step")
        waitFor("Paste a routine")
        waitForIdle()
    }

    private fun DesktopComposeUiTest.left(text: String) = onAllNodes(hasText(text)).onFirst().fetchSemanticsNode().positionInRoot.x

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, 30_000) { shows(text) }

    private fun DesktopComposeUiTest.press(name: String) {
        val button = (hasText(name) or hasContentDescription(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil("$name to press", 30_000) { inFront(button).fetchSemanticsNodes().isNotEmpty() }
        inFront(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun moving(width: Int, height: Int, back: DirectNavigationEventInput? = null, test: DesktopComposeUiTest.() -> Unit) = withDesktopApp({ pastSetup(it).copy(animations = true, firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = width, height = height) {
            setContent {
                val dispatcher = LocalNavigationEventDispatcherOwner.current!!.navigationEventDispatcher
                if (back != null) DisposableEffect(dispatcher) {
                    dispatcher.addInput(back)
                    onDispose { dispatcher.removeInput(back) }
                }
                Screens(app, launch = null, onLaunchHandled = {})
            }
            test()
        }
    }
}
