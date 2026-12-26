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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.data.Choosing
import app.ouilearn.ui.components.ChangingContent
import app.ouilearn.ui.components.KeyHandlers
import app.ouilearn.ui.components.LocalKeyHandlers
import app.ouilearn.ui.components.LocalPairedColumns
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.OverviewBox
import app.ouilearn.ui.components.OverviewFrame
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.easesHeight
import app.ouilearn.ui.components.moving
import app.ouilearn.ui.components.overviewRoom
import app.ouilearn.ui.components.rememberRowMotion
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
        val keys = KeyHandlers()
        val focus = FocusRequester()
        play({
            CompositionLocalProvider(LocalKeyHandlers provides keys) {
                Box(Modifier.onPreviewKeyEvent(keys::handle).focusRequester(focus).focusTarget()) { StudyScreen(topic = null, onClose = {}, onOpenEntry = {}) }
            }
        }) {
            waitUntil(timeoutMillis = 60_000) { shows("Show answer") }
            waitForIdle()
            mainClock.autoAdvance = false
            repeat(3) {
                press("Show answer")
                repeat(frames) { mainClock.advanceTimeByFrame() }
                assertTrue(shows("Add a note"), "the answer opens")
                // With its key: a tap this soon is taken for the second one of a double tap.
                runOnUiThread { focus.requestFocus() }
                onRoot().performKeyInput { pressKey(Key.Three) }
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
        // A new learner would have forms to choose from, without a button that shows the answer.
        container.conjugationSetup.update { it.copy(choosing = Choosing.Off) }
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

    /** Rows of another level take the place of those there were, and the two would lie over each other. */
    @Test
    fun rowsAreGoneBeforeNewOnesTakeTheirPlace() = runDesktopComposeUiTest(width = 100, height = 100) {
        var level by mutableIntStateOf(0)
        setContent {
            CompositionLocalProvider(LocalAnimations provides true) {
                val motion = rememberRowMotion()
                LazyColumn(Modifier.fillMaxSize().background(Color.Black)) {
                    items(listOf(level), key = { it }) { row ->
                        // The first row fills the left half, and the second one the right.
                        Row(moving(motion)) {
                            Box(Modifier.size(50.dp).background(if (row == 0) Color.Red else Color.Transparent))
                            Box(Modifier.size(50.dp).background(if (row == 1) Color.Green else Color.Transparent))
                        }
                    }
                }
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        level = 1
        repeat(40) { frame ->
            mainClock.advanceTimeByFrame()
            val drawn = onRoot().captureToImage().toPixelMap()
            assertTrue(drawn[10, 10].red < 0.05f || drawn[60, 10].green < 0.05f, "both show in frame $frame")
        }
        assertEquals(Color.Green, onRoot().captureToImage().toPixelMap()[60, 10])
    }

    /** While the panel leaves for a note, the page is wide for a moment, but its phrases stay in their one column. */
    @Test
    fun aNoteBesideThePageDoesNotPairItsPhrases() {
        val seen = mutableSetOf<Int>()
        play({ PageWithOverview(whole = 1300.dp, paired = true) { seen += LocalPairedColumns.current } }, width = 1300) {
            mainClock.autoAdvance = false
            listOf(true, false).forEach {
                note = it
                repeat(40) { mainClock.advanceTimeByFrame() }
            }
            assertEquals(setOf(1), seen)
        }
    }

    @Test
    fun aLargeWindowPairsPhrasesBesideTheOverview() {
        var columns = 0
        play({ PageWithOverview(whole = 1500.dp, paired = true) { columns = LocalPairedColumns.current } }, width = 1500) {
            assertEquals(2, columns)
            note = true
            waitForIdle()
            assertEquals(1, columns)
        }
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

    /** The note and what gives way to it change in one frame, or the page would jump twice. */
    @Test
    fun aNoteTakesTheOverviewsPlaceInOneFrameWithAnimationsOff() = play({ PageWithOverview(animations = false) }, width = 1200) {
        fun page() = onNodeWithText("Opened 1 times").getBoundsInRoot().left
        mainClock.autoAdvance = false
        note = true
        mainClock.advanceTimeByFrame()
        assertFalse(shows("In the panel"), "the panel is still there")
        val moved = page()
        repeat(5) { mainClock.advanceTimeByFrame() }
        assertEquals(moved, page())
    }

    private var note by mutableStateOf(false)

    /** How often the page was composed from nothing. */
    private var made = 0

    @Composable
    private fun PageWithOverview(whole: Dp = 1200.dp, paired: Boolean = false, animations: Boolean = true, look: @Composable () -> Unit = {}) {
        CompositionLocalProvider(LocalWideLayout provides true, LocalAnimations provides animations, LocalNoteBeside provides NoteBeside(note, whole)) {
            OverviewFrame(paired = paired) { beside ->
                look()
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
