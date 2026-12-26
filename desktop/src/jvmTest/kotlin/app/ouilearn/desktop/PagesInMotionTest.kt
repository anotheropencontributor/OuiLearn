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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.ChangingContent
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.OverviewBox
import app.ouilearn.ui.components.OverviewFrame
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.easesHeight
import app.ouilearn.ui.components.overviewRoom
import app.ouilearn.ui.components.sideStep
import app.ouilearn.ui.conjugation.ConjugationScreen
import app.ouilearn.ui.notes.LocalNoteBeside
import app.ouilearn.ui.notes.NoteBeside
import app.ouilearn.ui.study.StudyScreen
import app.ouilearn.ui.theme.LocalAnimations
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Pages on their way from one state to the next, looked at frame by frame. */
@OptIn(ExperimentalTestApi::class)
class PagesInMotionTest : RoundTests() {
    /** The answer of the next card must not be seen before it is asked for, however fast the one before is graded. */
    @Test
    fun aCardGradedAsItsAnswerOpensLeavesTheNextOneClosed() = gradeFast(animations = true, frames = 6)

    @Test
    fun norDoesTheNextAnswerShowForAFrameWithAnimationsOff() = gradeFast(animations = false, frames = 1)

    private fun gradeFast(animations: Boolean, frames: Int) {
        runBlocking { container.settings.update { it.copy(animations = animations) } }
        play({ StudyScreen(topic = null, onClose = {}, onOpenEntry = {}) }) {
            waitUntil(timeoutMillis = 60_000) { shows("Show answer") }
            waitForIdle()
            mainClock.autoAdvance = false
            repeat(3) {
                press("Show answer")
                repeat(frames) { mainClock.advanceTimeByFrame() }
                assertTrue(shows("Add a note"), "the answer opens")
                onNode(hasContentDescription("Good", substring = true) and hasClickAction()).performClick()
                waitUntil(timeoutMillis = 30_000) {
                    mainClock.advanceTimeByFrame()
                    shows("Show answer")
                }
                repeat(30) {
                    assertFalse(shows("Add a note"), "the next card shows its answer")
                    mainClock.advanceTimeByFrame()
                }
            }
        }
    }

    /** With its verb given, the page has its first question at once, and not its first page before it. */
    @Test
    fun conjugationOpenedWithAVerbDoesNotShowItsFirstPage() {
        container.lessonProgress.mark("a1-verbs", true)
        play({ ConjugationScreen(onBack = {}, verb = "finir") }) {
            mainClock.autoAdvance = false
            waitUntil(timeoutMillis = 60_000) {
                assertFalse(shows("Change"), "the first page shows")
                mainClock.advanceTimeByFrame()
                shows("Show answer")
            }
        }
    }

    /** `AnimatedContent` keeps the old page for a frame, over the new one. */
    @Test
    fun aPageGivesWayAtOnceWithAnimationsOff() = runDesktopComposeUiTest(width = 100, height = 100) {
        var page by mutableIntStateOf(0)
        setContent {
            CompositionLocalProvider(LocalAnimations provides false) {
                ChangingContent(page, label = "page", change = { sideStep(targetState > initialState, 1f) }) { shown ->
                    // The old page would cover the left half, and the new one the right.
                    Box(Modifier.fillMaxSize()) { Box(Modifier.size(50.dp).background(if (shown == 0) Color.Red else Color.Transparent)) }
                }
            }
        }
        fun corner() = onRoot().captureToImage().toPixelMap()[10, 10]
        assertEquals(Color.Red, corner())
        mainClock.autoAdvance = false
        page = 1
        mainClock.advanceTimeByFrame()
        assertFalse(corner() == Color.Red, "the old page is still drawn")
    }

    /** What opens keeps its first line where it is, so it can be read while the rest follows. */
    @Test
    fun aSectionOpensFromItsTop() = runDesktopComposeUiTest(width = 200, height = 400) {
        var open by mutableStateOf(false)
        setContent {
            Column {
                Unfold(open) {
                    Column(Modifier.height(300.dp)) { Text("First line") }
                }
            }
        }
        mainClock.autoAdvance = false
        open = true
        repeat(4) { mainClock.advanceTimeByFrame() }
        assertEquals(0.dp, onNodeWithText("First line").getBoundsInRoot().top)
    }

    /** A panel whose content changes moves what is under it, instead of dropping it. */
    @Test
    fun aPanelEasesToItsNewHeight() = runDesktopComposeUiTest(width = 200, height = 400) {
        var tall by mutableStateOf(false)
        setContent {
            Column {
                Box(Modifier.easesHeight()) { Box(Modifier.width(100.dp).height(if (tall) 200.dp else 50.dp)) }
                Text("Under it")
            }
        }
        fun top() = onNodeWithText("Under it").getBoundsInRoot().top
        assertEquals(50.dp, top())
        mainClock.autoAdvance = false
        tall = true
        repeat(5) { mainClock.advanceTimeByFrame() }
        assertTrue(top() > 50.dp && top() < 200.dp, "it is at ${top()}")
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(200.dp, top())
    }

    /** The overview slides out as a note comes in beside the page, and the page keeps what it held. */
    @Test
    fun aNoteBesideThePageSendsTheOverviewOut() = play({ PageWithOverview() }, width = 1200) {
        assertTrue(shows("In the panel"))
        val left = onNodeWithText("Opened 1 times").getBoundsInRoot().left
        mainClock.autoAdvance = false
        note = true
        repeat(4) { mainClock.advanceTimeByFrame() }
        assertTrue(shows("In the panel"), "the panel is gone at once")
        val halfWay = onNodeWithText("Opened 1 times").getBoundsInRoot().left
        assertTrue(halfWay < left, "the page moves over, from $left to $halfWay")
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(shows("In the panel"))
        assertTrue(shows("Opened 1 times"), "the page was made anew")
        note = false
        waitForIdle()
        assertTrue(shows("In the panel"))
        assertEquals(left, onNodeWithText("Opened 1 times").getBoundsInRoot().left)
    }

    private var note by mutableStateOf(false)

    /** How often the page was composed from nothing. */
    private var made = 0

    @Composable
    private fun PageWithOverview() {
        CompositionLocalProvider(LocalWideLayout provides true, LocalAnimations provides true, LocalNoteBeside provides NoteBeside(note, 1200.dp)) {
            OverviewFrame { beside ->
                PageScaffold {
                    OverviewBox {
                        Box(Modifier.fillMaxSize().overviewRoom(beside)) { Text("Opened ${remember { ++made }} times") }
                        Overview(beside) { Text("In the panel") }
                    }
                }
            }
        }
    }
}
