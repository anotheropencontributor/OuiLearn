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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The floating tabs of a phone as a page opens over their tab, and on the way back. */
@OptIn(ExperimentalTestApi::class)
class TabsWithPageTest {
    @Test
    fun theTabsLeaveAndComeBackWithThePage() = withDesktopApp({ pastSetup(it).copy(animations = true, firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            val browse = (hasText("Browse") or hasContentDescription("Browse")) and hasClickAction()
            val tile = (hasText("Le or la?") or hasContentDescription("Le or la?")) and hasClickAction()
            waitUntil(timeoutMillis = 30_000) { listOf(browse, tile).all { onAllNodes(it).fetchSemanticsNodes().isNotEmpty() } }
            waitForIdle()
            fun top() = onNode(browse).getBoundsInRoot().top
            val place = top()

            mainClock.autoAdvance = false
            onNode(tile).performClick()
            waitUntil(timeoutMillis = 30_000) {
                mainClock.advanceTimeByFrame()
                onAllNodes(hasContentDescription("Back")).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(place, top(), "nothing has moved yet")
            mainClock.advanceTimeBy(100)
            assertTrue(top() > place, "they go as the page comes in")
            mainClock.autoAdvance = true
            waitForIdle()
            assertTrue(onAllNodes(browse).fetchSemanticsNodes().isEmpty(), "the page has the whole screen")

            mainClock.autoAdvance = false
            onNode(hasContentDescription("Back")).performClick()
            waitUntil(timeoutMillis = 30_000) {
                mainClock.advanceTimeByFrame()
                onAllNodes(browse).fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(top() > place, "they come back up")
            mainClock.autoAdvance = true
            waitForIdle()
            assertEquals(place, top())
        }
    }

    /** On a laptop-wide window the sidebar opens as the page beside it leaves, and the page used to jump under it first. */
    @Test
    fun aPageKeepsItsPlaceAsTheSidebarOpens() = withDesktopApp({ pastSetup(it).copy(animations = true, firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            val tile = (hasText("Le or la?") or hasContentDescription("Le or la?")) and hasClickAction()
            waitUntil(timeoutMillis = 30_000) { onAllNodes(tile).fetchSemanticsNodes().isNotEmpty() }
            onNode(tile).performClick()
            val back = hasContentDescription("Back")
            waitUntil(timeoutMillis = 30_000) { onAllNodes(back).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            val place = onNode(back).getBoundsInRoot().left

            mainClock.autoAdvance = false
            onNode(back).performClick()
            var last = place
            repeat(8) { frame ->
                mainClock.advanceTimeByFrame()
                val left = onNode(back).getBoundsInRoot().left
                assertTrue(left >= last, "the page went back from $last to $left in frame $frame")
                last = left
            }
            assertTrue(last > place, "it is on its way out")
        }
    }

    /** A wide window has no floating tabs. Made narrower on a page, it must not show them leave. */
    @Test
    fun aWindowMadeNarrowOnAPageShowsNoTabs() = withDesktopApp({ pastSetup(it).copy(animations = true, firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 700, height = 867) {
            var width by mutableIntStateOf(700)
            setContent {
                val window = LocalWindowInfo.current
                val resized = object : WindowInfo by window {
                    override val containerSize get() = IntSize(width, 867)
                }
                CompositionLocalProvider(LocalWindowInfo provides resized) { Screens(app, launch = null, onLaunchHandled = {}) }
            }
            val browse = (hasText("Browse") or hasContentDescription("Browse")) and hasClickAction()
            val tile = (hasText("Le or la?") or hasContentDescription("Le or la?")) and hasClickAction()
            waitUntil(timeoutMillis = 30_000) { onAllNodes(tile).fetchSemanticsNodes().isNotEmpty() }
            onNode(tile).performClick()
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasContentDescription("Back")).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            assertTrue(onAllNodes(browse).fetchSemanticsNodes().isEmpty(), "the page has no tabs beside it")

            mainClock.autoAdvance = false
            width = 412
            repeat(3) {
                mainClock.advanceTimeByFrame()
                assertTrue(onAllNodes(browse).fetchSemanticsNodes().isEmpty(), "nor below it")
            }
        }
    }

    /**
     * With a page open inside Browse, a tap on another tab slid whole pages across, and a second tap while they
     * moved left two halves side by side. Tabs only ever move a tenth of the width.
     */
    @Test
    fun aQuickSecondTabNeverSlidesAWholePageAcross() = withDesktopApp({ pastSetup(it).copy(animations = true, firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 412, height = 867) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            fun tab(name: String) = (hasText(name) or hasContentDescription(name)) and hasClickAction() and isSelectable()
            val list = hasText("Words and expressions") and hasClickAction()
            val back = hasContentDescription("Back") and hasClickAction()
            // One thing on each page that keeps its place across: how far it is from there is how far the page is.
            val marks = mapOf(
                "Learn" to hasText("All practice"), "Browse" to hasText("Find by"), "Settings" to hasText("Search settings"),
            )
            waitUntil(timeoutMillis = 30_000) { onAllNodes(tab("Browse")).fetchSemanticsNodes().isNotEmpty() }
            val places = marks.mapValues { (name, mark) ->
                onNode(tab(name)).performClick()
                waitUntil(name, timeoutMillis = 30_000) { onAllNodes(mark).fetchSemanticsNodes().isNotEmpty() }
                waitForIdle()
                onAllNodes(mark).onFirst().getUnclippedBoundsInRoot().left
            }
            for (first in listOf("Today", "Learn", "Progress", "Settings")) {
                for (second in listOf("Today", "Learn", "Browse", "Progress", "Settings") - first) {
                    onNode(tab("Browse")).performClick()
                    waitForIdle()
                    onAllNodes(list).onFirst().performScrollTo().performClick()
                    waitUntil(timeoutMillis = 30_000) { onAllNodes(back).fetchSemanticsNodes().isNotEmpty() }
                    waitForIdle()
                    val backAt = onNode(back).getUnclippedBoundsInRoot().left

                    mainClock.autoAdvance = false
                    fun follow(frames: Int, now: String) = repeat(frames) { frame ->
                        mainClock.advanceTimeByFrame()
                        val seen = marks.mapNotNull { (name, mark) -> onAllNodes(mark).fetchSemanticsNodes().firstOrNull()?.let { Triple(name, it.positionInRoot.x.dp, places.getValue(name)) } } +
                            onAllNodes(back).fetchSemanticsNodes().map { Triple("the word list", it.positionInRoot.x.dp, backAt) }
                        for ((name, at, place) in seen) {
                            assertTrue(abs((at - place).value) <= 42f, "$first, then $second: $name is at $at instead of $place, $frame frames after $now")
                        }
                        // Browse's own page must not show by on the way out.
                        if ("Browse" !in listOf(first, second)) assertTrue(onAllNodes(marks.getValue("Browse")).fetchSemanticsNodes().isEmpty(), "$first shows Browse's own page")
                    }
                    onNode(tab(first)).performClick()
                    follow(5, first)
                    onNode(tab(second)).performClick()
                    follow(25, second)
                    mainClock.autoAdvance = true
                    waitForIdle()
                    marks[second]?.let { assertEquals(places.getValue(second), onAllNodes(it).onFirst().getUnclippedBoundsInRoot().left) }
                }
            }
        }
    }
}
