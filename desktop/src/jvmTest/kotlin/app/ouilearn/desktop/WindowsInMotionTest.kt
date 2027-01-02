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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.FamilyChip
import app.ouilearn.ui.components.FamilyChoice
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.OuiLearnTheme
import app.ouilearn.ui.tutorial.TutorialDialog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Windows over a page, and the card of the tour, from one frame to the next. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class WindowsInMotionTest {
    @Test
    fun thePageStaysDimmedWhileOneWindowTakesThePlaceOfAnother() = withDesktopApp({ pastSetup(it).copy(animations = true, firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            press("Settings")
            press("Routine")
            press("Add a step")
            waitUntil(timeoutMillis = 30_000) { shows("Paste a routine") }
            waitForIdle()
            val dimmed = corner()
            mainClock.autoAdvance = false
            press("Paste a routine")
            repeat(30) {
                mainClock.advanceTimeByFrame()
                assertEquals(dimmed, corner(), "frame $it")
            }
            mainClock.autoAdvance = true
            waitUntil(timeoutMillis = 30_000) { shows("The message") }
            press("Close")
            waitUntil(timeoutMillis = 30_000) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
            assertTrue(shows("Add a step"))
        }
    }

    /** The routine it adds changes what the window says, which must wait until it is gone. */
    @Test
    fun aRoutineAddedFromItsWindowIsAddedOnceWhileThatFadesOutAsItWas() = withDesktopApp({ pastSetup(it).copy(animations = true, firstDays = false) }) { app ->
        val sent = Routine(name = "Voyage", items = listOf(RoutineItem(RoutineKind.LeOuLa, 15)))
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            press("Settings")
            press("Routine")
            press("Add a step")
            press("Paste a routine")
            waitUntil(timeoutMillis = 30_000) { shows("The message") }
            inFront(hasSetTextAction()).onFirst().performTextReplacement("Voici\n" + RoutineCode.write(sent))
            press("Show the routine")
            waitUntil(timeoutMillis = 30_000) { shows("Add to mine") }
            waitForIdle()
            val add = hasText("Add to mine") and hasClickAction()
            val before = onNode(add).fetchSemanticsNode().boundsInRoot
            mainClock.autoAdvance = false
            press("Add to mine")
            press("Add to mine")
            repeat(3) {
                mainClock.advanceTimeByFrame()
                Thread.sleep(50)
                assertEquals(before, onNode(add).fetchSemanticsNode().boundsInRoot, "frame $it")
            }
            mainClock.autoAdvance = true
            waitUntil(timeoutMillis = 30_000) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
            waitUntil(timeoutMillis = 30_000) { shows("Steps added to your routine") }
            assertEquals(1, runBlocking { app.container.settings.current() }.routine.items.count { it.kind == RoutineKind.LeOuLa })
        }
    }

    @Test
    fun aChoiceFadesItsWindowOutAndIsMadeOnce() = runDesktopComposeUiTest(width = 1440, height = 900) {
        var picked by mutableStateOf<FamilyChoice?>(null)
        var times = 0
        setContent {
            OuiLearnTheme(Settings(animations = true)) {
                FamilyChip(picked, listOf(PhraseFamily.Animals, PhraseFamily.Body), counts = null, help = "") { picked = it; times++ }
            }
        }
        press("Family: All families")
        waitUntil(timeoutMillis = 30_000) { shows("Animals") }
        waitForIdle()
        mainClock.autoAdvance = false
        press("Animals")
        mainClock.advanceTimeByFrame()
        assertEquals(FamilyChoice(PhraseFamily.Animals), picked)
        assertTrue(onAllNodes(isDialog()).fetchSemanticsNodes().isNotEmpty(), "it is on its way out")
        press("The body")
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = 30_000) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        assertEquals(1, times)
    }

    @Test
    fun theCardOfTheTourStaysBesideTheSidebarOnItsLastPage() = runDesktopComposeUiTest(width = 1440, height = 900) {
        setContent { OuiLearnTheme(Settings(animations = true)) { TutorialDialog(onDone = {}, tabAt = { Rect(8f, 100f + 60 * it, 240f, 148f + 60 * it) }) } }
        repeat(5) { press("Next") ; waitForIdle() }
        val before = edge("6 of 7")
        press("Next")
        waitForIdle()
        assertEquals(before, edge("7 of 7"))
    }

    /** Its text slides at the learner's own speed, and the card must not be done before it. */
    @Test
    fun theCardOfTheTourChangesItsHeightAtTheSpeedOfItsText() = runDesktopComposeUiTest(width = 412, height = 867) {
        setContent {
            OuiLearnTheme(Settings(animations = true)) { CompositionLocalProvider(LocalAnimationSpeed provides 4f) { TutorialDialog(onDone = {}) } }
        }
        press("Next")
        waitForIdle()
        mainClock.autoAdvance = false
        press("Next")
        mainClock.advanceTimeBy(600)
        val midway = top("3 of 7")
        mainClock.autoAdvance = true
        waitForIdle()
        assertTrue(top("3 of 7") - midway > 4, "$midway, then ${top("3 of 7")}")
    }

    /** That page has no tab's name over its text, which must not move up for it. */
    @Test
    fun theTextOfTheTourStaysInPlaceOnItsLastPage() = runDesktopComposeUiTest(width = 1440, height = 900) {
        setContent { OuiLearnTheme(Settings()) { TutorialDialog(onDone = {}, tabAt = { Rect(8f, 100f, 240f, 148f) }) } }
        repeat(5) { press("Next") ; waitForIdle() }
        val before = top("Settings and backups") - top("6 of 7")
        press("Next")
        waitForIdle()
        assertEquals(before, top("Keyboard and mouse") - top("7 of 7"))
    }

    /** Numbers that came after the sheet wrapped its chips again under the finger. */
    @Test
    fun theFamiliesOpenWithTheirNumbersOrStayWithoutThem() = runDesktopComposeUiTest(width = 1440, height = 900) {
        var counts by mutableStateOf<Map<FamilyChoice, Int>?>(null)
        setContent { OuiLearnTheme(Settings()) { FamilyChip(null, listOf(PhraseFamily.Animals), counts, help = "") {} } }
        mainClock.autoAdvance = false
        press("Family: All families")
        mainClock.advanceTimeBy(100)
        assertTrue(!shows("Animals"))
        counts = mapOf(FamilyChoice(PhraseFamily.Animals) to 12)
        mainClock.advanceTimeBy(100)
        assertTrue(shows("Animals\u00A0·\u00A012"))
        press("Close")
        mainClock.advanceTimeBy(500)
        counts = null
        press("Family: All families")
        mainClock.advanceTimeBy(500)
        assertTrue(shows("Animals") && !shows("My own cards"))
        val before = onNode(hasText("Animals")).fetchSemanticsNode().boundsInRoot
        counts = mapOf(FamilyChoice(PhraseFamily.Animals) to 12, FamilyChoice.own to 3)
        mainClock.advanceTimeBy(500)
        assertTrue(shows("Animals") && !shows("Animals\u00A0·\u00A012"))
        assertTrue(shows("My own cards"))
        assertEquals(before, onNode(hasText("Animals")).fetchSemanticsNode().boundsInRoot)
    }

    private fun DesktopComposeUiTest.corner() = captureToImage().toPixelMap()[WIDTH - 4, 896]

    private fun DesktopComposeUiTest.edge(text: String) = onNode(hasText(text)).fetchSemanticsNode().boundsInRoot.right

    private fun DesktopComposeUiTest.top(text: String) = onNode(hasText(text)).fetchSemanticsNode().boundsInRoot.top

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.press(name: String) {
        val button = (hasText(name) or hasContentDescription(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil("$name to press", 30_000) { inFront(button).fetchSemanticsNodes().isNotEmpty() }
        inFront(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
    }

    private companion object {
        const val WIDTH = 1440
    }
}
