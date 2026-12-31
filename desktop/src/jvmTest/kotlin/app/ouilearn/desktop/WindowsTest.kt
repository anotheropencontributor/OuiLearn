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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.window.DialogProperties
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.ouilearn.data.Settings
import app.ouilearn.ui.Launch
import app.ouilearn.ui.platform.clearWindowDialog
import app.ouilearn.ui.theme.OuiLearnTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** What opens over a page on a computer is a window: the page stays around it, and it closes in every way a window does. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class WindowsTest {
    private val back = DirectNavigationEventInput()

    @Test
    fun anExplanationIsAWindowThatClosesInEveryWay() = app { _ ->
        click("Learn")
        for (close in listOf<() -> Unit>({ click("Close") }, { esc() }, { clickOutside() })) {
            click("About Practice")
            waitFor { isOpen() }
            val window = window()
            assertTrue(window.left >= 24 && window.top >= 24 && window.right <= WIDTH - 24 && window.bottom <= HEIGHT - 24, "$window")
            // On the text of the window itself a click changes nothing.
            clickAt(Offset(window.left + 60, window.bottom - 30))
            assertTrue(isOpen())
            close()
            waitFor { !isOpen() }
        }
    }

    @Test
    fun theFocusGoesInAndComesBack() = app { _ ->
        click("Learn")
        val button = hasContentDescription("About Practice") and hasClickAction()
        waitFor { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        press(Key.DirectionDown)
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.RequestFocus)
        press(Key.Enter)
        waitFor { isOpen() }
        press(Key.Tab)
        waitFor { onAllNodes(isFocused() and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() }
        esc()
        waitFor { !isOpen() }
        waitFor { onAllNodes(button and isFocused()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aClickOutsideKeepsWhatIsTyped() = app { _ ->
        click("Learn")
        click("Practice")
        click("Conjugation")
        click("Look one up")
        waitFor { isOpen() }
        type("fini")
        clickOutside()
        assertTrue(isOpen())
        type("")
        clickOutside()
        waitFor { !isOpen() }

        click("Settings")
        click("Routine")
        click("Change")
        click("Paste a routine")
        waitFor { isOpen() }
        type("Voici la routine")
        clickOutside()
        assertTrue(isOpen())
        assertTrue(onAllNodes(hasText("Voici la routine") and hasSetTextAction()).fetchSemanticsNodes().isNotEmpty())
        click("Close")
        waitFor { !isOpen() }
        // What was typed is a draft all the same.
        click("Paste a routine")
        waitFor { shows("Not saved yet") }
        esc()
        waitFor { !isOpen() }
    }

    @Test
    fun aGoalIsKeptWhenAClickOutsideClosesTheWindow() = app { app ->
        click("Settings")
        click("Routine")
        click("Long-term goals")
        waitFor { isOpen() }
        // The page is still there, under it.
        assertTrue(shows("Steps"))
        click("Add a goal")
        onAllNodes(hasText("Lessons finished") and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick)
        waitFor { goals(app) == 1 }
        clickOutside()
        waitFor { !isOpen() }
        assertEquals(1, goals(app))
        assertTrue(shows("Add a step"))
    }

    /** Esc and the arrow go back to the first step, and the cross closes from either. */
    @Test
    fun aSecondStepGoesBackToTheFirst() = app { _ ->
        click("Settings")
        click("Routine")
        for (back in listOf<() -> Unit>({ click("Back") }, { esc() })) {
            click("Add a step")
            click("One lesson")
            waitFor { shows("Choose a lesson") }
            back()
            waitFor { shows("Any lessons") }
            click("One lesson")
            waitFor { shows("Choose a lesson") }
            click("Close")
            waitFor { !isOpen() }
        }
    }

    /** A note on a card is a dialog, and what is typed there is saved nowhere else. */
    @Test
    fun aClickOutsideKeepsANoteThatIsTyped() = app { _ ->
        click("Study")
        click("Show answer")
        click("Add a note")
        waitFor { isOpen() }
        type("Comme dans la chanson")
        clickOutside()
        assertTrue(isOpen())
        type("")
        clickOutside()
        waitFor { !isOpen() }
    }

    /** Its page reads what it shows first, and until then the window would be a bar with a title. */
    @Test
    fun aWindowIsOutOfSightUntilItsPageHasSomethingToShow() = app { _ ->
        click("Settings")
        click("Routine")
        waitFor { shows("Add a step") }
        mainClock.autoAdvance = false
        onAllNodes(hasText("Add a step") and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        val before = onAllNodes(isRoot()).onFirst().captureToImage().toPixelMap()
        var seen = 0
        repeat(40) {
            mainClock.advanceTimeByFrame()
            waitForIdle()
            if (!isOpen()) return@repeat
            val over = captureToImage().toPixelMap()
            if (over[4, 4] == before[4, 4]) return@repeat
            seen++
            assertTrue(shows("Any lessons"), "frame $it")
        }
        assertTrue(seen > 0)
        mainClock.autoAdvance = true
        val names = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle) and hasAnyAncestor(isDialog())).fetchSemanticsNodes()
        assertTrue(names.any { it.config[SemanticsProperties.PaneTitle] == "Add a step" })
    }

    /** Compose moves its dialogs on a computer whatever the app is told. */
    @Test
    fun dialogsKeepStillWithoutAnimations() {
        assertFalse(clearWindowDialog().animateTransition)
        for (animations in listOf(false, true)) {
            var moves = !animations
            runDesktopComposeUiTest {
                setContent { OuiLearnTheme(Settings(animations = animations)) { moves = DialogProperties().animateTransition } }
                waitForIdle()
                assertEquals(animations, moves)
            }
        }
    }

    private fun goals(app: DesktopApp) = runBlocking { app.container.settings.current() }.routine.goals.size

    private fun app(test: DesktopComposeUiTest.(DesktopApp) -> Unit) = withDesktopApp { app ->
        runDesktopComposeUiTest(width = WIDTH, height = HEIGHT) {
            setContent {
                val dispatcher = LocalNavigationEventDispatcherOwner.current!!.navigationEventDispatcher
                DisposableEffect(dispatcher) {
                    dispatcher.addInput(back)
                    onDispose { dispatcher.removeInput(back) }
                }
                Screens(app, launch = null, onLaunchHandled = {})
            }
            test(app)
        }
    }

    /** Its own shortcuts work over it, and the page they open would be behind it. */
    @Test
    fun aPageAskedForClosesTheListOfShortcuts() = withDesktopApp { app ->
        var asked by mutableStateOf<Launch?>(Launch.Shortcuts)
        runDesktopComposeUiTest(width = 1400, height = 900) {
            setContent { AppScreens(app.container, launch = asked, onLaunchHandled = { asked = null }) }
            for (page in listOf(Launch.Find, Launch.Page(4), Launch.Study)) {
                asked = Launch.Shortcuts
                waitFor { shows("While studying cards") }
                asked = page
                waitFor { !shows("While studying cards") }
            }
        }
    }

    private fun DesktopComposeUiTest.waitFor(condition: () -> Boolean) = waitUntil(timeoutMillis = 30_000, condition = condition)

    private fun DesktopComposeUiTest.isOpen() = onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.window(): Rect =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().first().boundsInRoot

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasText(name) or hasContentDescription(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil("$name to press", 30_000) { inFront(button).fetchSemanticsNodes().isNotEmpty() }
        inFront(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun DesktopComposeUiTest.type(text: String) {
        inFront(hasSetTextAction()).onFirst().performTextReplacement(text)
        waitForIdle()
    }

    private fun DesktopComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    /** As the app's window hands Esc on. */
    private fun DesktopComposeUiTest.esc() {
        runOnIdle { back.backCompleted() }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.clickOutside() = clickAt(Offset(4f, 4f))

    private fun DesktopComposeUiTest.clickAt(place: Offset) {
        onAllNodes(isRoot()).onLast().performMouseInput { click(place) }
        waitForIdle()
    }

    private companion object {
        const val WIDTH = 1440
        const val HEIGHT = 900
    }
}
