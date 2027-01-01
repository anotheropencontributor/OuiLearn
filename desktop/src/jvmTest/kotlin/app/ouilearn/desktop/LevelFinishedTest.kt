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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.ouilearn.core.deck.Level
import app.ouilearn.data.Settings
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** The page that says a level's words are finished, and the way up it leaves on Progress, in the whole app. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class LevelFinishedTest {
    private val title = "You’ve finished most of the A2 words"
    private val up = "Move up to B1"
    private val stay = "Stay at A2"

    private val back = DirectNavigationEventInput()

    private val DesktopApp.settings: Settings get() = runBlocking { container.settings.current() }

    /** Knows 99 words in a hundred of [level]. */
    private fun DesktopApp.finish(level: Level) = runBlocking {
        val words = container.deck.observeBrowseRows().first().filter { it.level == level.name }.map { it.id }
        container.study.setFlagAll(words.drop(words.size / 100), Flag.Mastered, settings)
    }

    @Test
    fun movingUpFromIt() = window(412, 915) { app, _ ->
        waitFor(title)
        waitUntil(timeoutMillis = 30_000) { Level.A2 in app.settings.finishedLevels }
        click(up)
        waitUntil(timeoutMillis = 30_000) { app.settings.startLevel == Level.B1 }
        isOver()
        click("Browse")
        click("Today")
        isOver()
        click("Progress")
        waitFor("French words known")
        settle()
        assertFalse(shows(title))
    }

    @Test
    fun stayingLeavesTheWayUpOnProgress() = window(412, 915) { app, _ ->
        waitFor(title)
        click(stay)
        waitUntil(timeoutMillis = 30_000) { "level-B1" in app.settings.declinedOffers }
        isOver()
        assertEquals(Level.A2, app.settings.startLevel)
        assertFalse(shows(up), "Today doesn’t ask the same again")
        click("Progress")
        waitFor(title)
        click(up)
        waitFor("Ready for B1?")
        click(stay)
        settle()
        click(up)
        waitFor("Ready for B1?")
        onAllNodes(named(up) and hasClickAction())[1].performSemanticsAction(SemanticsActions.OnClick)
        waitUntil(timeoutMillis = 30_000) { app.settings.startLevel == Level.B1 }
        waitUntil(timeoutMillis = 30_000) { !shows(title) }
    }

    /** Progress named only the learner's own level, and offered to move up past the next one. */
    @Test
    fun progressNamesEveryFinishedLevelBelowTheNextOne() = window(412, 915, { it.copy(startLevel = Level.A1) }) { app, _ ->
        click("Progress")
        app.finish(Level.A1)
        waitFor("You’ve finished most of the A1 and A2 words")
        assertEquals(true, shows(up))
    }

    /** The level is finished during a session, which then changes its direction and goes on with free practice. */
    @Test
    fun itWaitsWhileASessionChangesItsDirection() = window(412, 915, { it.copy(newPerDay = 5) }, finished = null) { app, _ ->
        fun choose(way: String) {
            click("Card direction")
            val item = hasText(way, substring = true) and hasClickAction() and isEnabled()
            waitUntil("“$way” can be chosen", 40_000) { onAllNodes(item).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(item).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            settle()
        }
        waitUntil("Today", 40_000) { onAllNodes(hasText("Study", substring = true) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(hasText("Study", substring = true) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitFor("Show answer", substring = true)
        app.finish(Level.A2)
        choose("French → English")
        waitFor("Show answer", substring = true)
        assertFalse(shows(title))
        choose("Practice French → English")
        waitFor("Free practice", substring = true)
        assertFalse(shows(title))
        click("Close")
        waitFor(title)
        assertEquals(true, shows(up) && shows(stay))
    }

    /** Enter ends a session and leads to Today, so pressed once more it mustn't answer. */
    @Test
    fun theArrowsChooseAndEnterPressesWhatTheyChose() = window(1280, 800) { app, _ ->
        waitFor(title)
        settle()
        press(Key.Enter)
        settle()
        assertEquals(true, shows(title) && app.settings.startLevel == Level.A2)
        press(Key.DirectionDown)
        assertEquals(1, onAllNodes(isFocused() and hasText(up)).fetchSemanticsNodes().size)
        press(Key.DirectionRight)
        assertEquals(1, onAllNodes(isFocused() and hasText(stay)).fetchSemanticsNodes().size)
        press(Key.DirectionLeft)
        press(Key.Enter)
        waitUntil(timeoutMillis = 30_000) { app.settings.startLevel == Level.B1 }
        isOver()
    }

    @Test
    fun escapeLeavesTheQuestionOpen() = window(1280, 800) { app, _ ->
        waitFor(title)
        settle()
        // As the app's window hands Esc on.
        runOnIdle { back.backCompleted() }
        isOver()
        assertEquals(Level.A2, app.settings.startLevel)
        assertEquals(emptySet(), app.settings.declinedOffers.filterTo(HashSet()) { it.startsWith("level-") })
        click("Browse")
        click("Today")
        isOver()
    }

    /** The stairs stood over the message at a height of their own, and pushed it out of a window with large text. */
    @Test
    fun theMessageIsReadBeforeTheStairsGetTheirRoom() {
        for ((width, height, scale) in listOf(Triple(1280, 820, 1f), Triple(1000, 700, 1.3f), Triple(560, 760, 1.4f))) {
            window(width, height, { it.copy(uiTextScale = scale) }) { _, _ ->
                waitFor(title)
                settle()
                for (line in listOf(title, "If you stay")) {
                    val node = onAllNodes(named(line, substring = true)).onLast().fetchSemanticsNode()
                    assertEquals(node.size.height.toFloat(), node.boundsInRoot.height, 1f, "“$line” at $width × $height")
                }
            }
        }
    }

    /** From a wide window to a low one and to a narrow one, also while the learner is on the way up. */
    @Test
    fun aWindowThatChangesItsSizeKeepsTheQuestionAndTheAnswer() = window(1280, 800, { it.copy(animations = true) }) { app, resize ->
        waitFor(title)
        for ((width, height) in listOf(780 to 345, 412 to 915, 1280 to 800)) {
            resize(width, height)
            settle()
            assertEquals(true, shows(title) && shows(up) && shows(stay), "$width × $height")
        }
        mainClock.autoAdvance = false
        inFront(named(up) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        mainClock.advanceTimeBy(100)
        resize(412, 915)
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = 30_000) { app.settings.startLevel == Level.B1 }
        isOver()
    }

    @Test
    fun theLastLevelOnlyEnds() = window(1280, 800, { it.copy(startLevel = Level.C2) }, Level.C2) { app, _ ->
        waitFor("You’ve finished most of the C2 words")
        waitFor("C2 is the last level", substring = true)
        settle()
        press(Key.Enter)
        waitUntil(timeoutMillis = 30_000) { !shows("You’ve finished most of the C2 words") }
        assertEquals(Level.C2, app.settings.startLevel)
    }

    /** The Enter that ends a session is often still down when Today opens the window, and mustn't close it unread. */
    @Test
    fun anEnterStillHeldDownDoesNotCloseIt() = window(1280, 800, { it.copy(startLevel = Level.C2) }, Level.C2, Launch.About) { _, _ ->
        val end = "You’ve finished most of the C2 words"
        fun send(type: KeyEventType) = onAllNodes(isRoot()).onLast().performKeyPress(KeyEvent(Key.Enter, type))
        waitFor("About OuiLearn")
        send(KeyEventType.KeyDown)
        runOnIdle { back.backCompleted() }
        waitUntil(timeoutMillis = 40_000) {
            send(KeyEventType.KeyDown)
            shows(end)
        }
        repeat(5) {
            send(KeyEventType.KeyDown)
            waitForIdle()
        }
        assertEquals(true, shows(end))
        send(KeyEventType.KeyUp)
        press(Key.Enter)
        waitUntil(timeoutMillis = 30_000) { !shows(end) }
    }

    /** On a computer it is a window, which fades out by its own buttons as it does by its cross. */
    @Test
    fun itsWindowFadesOutByItsButtons() = window(1280, 915, { it.copy(animations = true) }) { app, _ ->
        waitFor(title)
        waitForIdle()
        mainClock.autoAdvance = false
        inFront(named(stay) and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        repeat(3) { mainClock.advanceTimeByFrame() }
        assertEquals(true, shows(title), "it is on its way out")
        mainClock.autoAdvance = true
        isOver()
        assertEquals(Level.A2, app.settings.startLevel)
    }

    private fun window(width: Int, height: Int, change: (Settings) -> Settings = { it }, finished: Level? = Level.A2, launch: Launch? = null, test: DesktopComposeUiTest.(DesktopApp, (Int, Int) -> Unit) -> Unit) =
        withDesktopApp({ change(pastSetup(it).copy(firstDays = false, startLevel = Level.A2)) }) { app ->
            finished?.let { app.finish(it) }
            var size by mutableStateOf(DpSize(width.dp, height.dp))
            val info = object : WindowInfo {
                override val isWindowFocused = true
                override val containerSize get() = IntSize(size.width.value.toInt(), size.height.value.toInt())
                override val containerDpSize get() = size
            }
            runDesktopComposeUiTest(width = 1280, height = 915) {
                setContent {
                    val dispatcher = LocalNavigationEventDispatcherOwner.current!!.navigationEventDispatcher
                    DisposableEffect(dispatcher) {
                        dispatcher.addInput(back)
                        onDispose { dispatcher.removeInput(back) }
                    }
                    CompositionLocalProvider(LocalWindowInfo provides info) {
                        Box(Modifier.size(size)) { Screens(app, launch = launch, onLaunchHandled = {}) }
                    }
                }
                test(app) { w, h ->
                    size = DpSize(w.dp, h.dp)
                    if (mainClock.autoAdvance) waitForIdle()
                }
            }
        }

    /** The page is gone, Today shows, and nothing opens over it. */
    private fun DesktopComposeUiTest.isOver() {
        waitUntil("the page closes", 30_000) { !shows(title) }
        settle()
        assertFalse(shows(title))
    }

    private fun DesktopComposeUiTest.settle() = repeat(20) { waitForIdle(); mainClock.advanceTimeBy(100) }

    private fun DesktopComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun named(text: String, substring: Boolean = false) = hasText(text, substring) or hasContentDescription(text, substring)

    private fun DesktopComposeUiTest.shows(text: String, substring: Boolean = false) =
        onAllNodes(named(text, substring)).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String, substring: Boolean = false) = waitUntil("“$text” shows", 40_000) { shows(text, substring) }

    private fun DesktopComposeUiTest.click(text: String) {
        val button = named(text) and hasClickAction()
        waitUntil("“$text” can be clicked", 40_000) { inFront(button).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
        inFront(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }
}
