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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.LazyGridScrollCueBox
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.LocalTabReselect
import app.ouilearn.ui.components.LocalTabScrollRoom
import app.ouilearn.ui.components.PageKeys
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.TabScrollRoom
import app.ouilearn.ui.theme.LocalAnimations
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** What the box around a lazy list and the one around a grid do alike, on a page 400 px wide and 640 px tall. */
@OptIn(ExperimentalTestApi::class)
class LazyPagesTest {

    private val room = TabScrollRoom()
    private var tapped by mutableIntStateOf(0)

    /** Home and End as the app's root passes them on, and the taps on the tab that is open. */
    @Composable
    private fun Page(animate: Boolean, content: @Composable () -> Unit) {
        val keys = remember { PageKeys() }
        val scope = rememberCoroutineScope()
        val focus = remember { FocusRequester() }
        SideEffect { keys.dispatch = { keys.handle(it, scope, animate) } }
        CompositionLocalProvider(
            LocalPageKeys provides keys,
            LocalTabScrollRoom provides room,
            LocalTabReselect provides tapped,
            LocalAnimations provides animate,
        ) {
            Box(Modifier.fillMaxSize().then(keys.modifier).onKeyEvent { keys.dispatch(it) }.focusRequester(focus).focusable()) { content() }
        }
        LaunchedEffect(Unit) { focus.requestFocus() }
    }

    /** Lines of 48 px, a last one taller than the page, and 100 px under it for the tabs. */
    @Composable
    private fun Lines(list: LazyListState) {
        ScrollToTopOnReselect(list)
        LazyScrollCueBox(list, Color.White, Modifier.fillMaxSize(), bottomInset = 100.dp, showArrow = true) {
            LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = 100.dp)) {
                items(41) { Text("Line $it", Modifier.height(if (it == 40) 900.dp else 48.dp)) }
            }
        }
    }

    /** The same lines, two beside each other. */
    @Composable
    private fun Tiles(grid: LazyGridState) {
        ScrollToTopOnReselect(grid)
        LazyGridScrollCueBox(grid, Color.White, Modifier.fillMaxSize(), bottomInset = 100.dp) {
            LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize(), grid, PaddingValues(bottom = 100.dp)) {
                items(81) { Text("Tile $it", Modifier.height(if (it == 80) 900.dp else 48.dp)) }
            }
        }
    }

    private fun DesktopComposeUiTest.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    /** End goes past the start of the last line to its end, and Home and a tap on the tab go back to the top. */
    private fun DesktopComposeUiTest.goesToBothEnds(state: ScrollableState, top: () -> Pair<Int, Int>) {
        waitForIdle()
        assertEquals(Float.POSITIVE_INFINITY, room.left())
        for (back in listOf({ press(Key.MoveHome) }, { tapped++; waitForIdle() })) {
            press(Key.MoveEnd)
            assertFalse(state.canScrollForward)
            assertEquals(0f, room.left())
            back()
            assertEquals(0 to 0, top())
        }
        press(Key.MoveEnd)
        runBlocking { state.scroll { scrollBy(-30f) } }
        waitForIdle()
        assertEquals(30f, room.left())
    }

    @Test
    fun aListGoesToBothEnds() = listOf(false, true).forEach { animate ->
        runDesktopComposeUiTest(width = 400, height = 640) {
            val list = LazyListState()
            setContent { Page(animate) { Lines(list) } }
            goesToBothEnds(list) { list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }
        }
    }

    @Test
    fun aGridGoesToBothEnds() = listOf(false, true).forEach { animate ->
        runDesktopComposeUiTest(width = 400, height = 640) {
            val grid = LazyGridState()
            setContent { Page(animate) { Tiles(grid) } }
            goesToBothEnds(grid) { grid.firstVisibleItemIndex to grid.firstVisibleItemScrollOffset }
        }
    }

    @Test
    fun aColumnGoesToItsTopWhenItsTabIsTappedAgain() = runDesktopComposeUiTest(width = 400, height = 640) {
        val state = ScrollState(300)
        setContent {
            Page(animate = false) {
                ScrollToTopOnReselect(state)
                Column(Modifier.fillMaxSize().verticalScroll(state)) { repeat(40) { Text("Line $it", Modifier.height(48.dp)) } }
            }
        }
        waitForIdle()
        assertEquals(300, state.value, "opening the page leaves it where it was")
        tapped++
        waitForIdle()
        assertEquals(0, state.value)
    }

    @Test
    fun theArrowOfAListGoesDownByMostOfAPageUntilTheEnd() = runDesktopComposeUiTest(width = 400, height = 640) {
        val list = LazyListState()
        setContent { Page(animate = false) { Lines(list) } }
        waitForIdle()
        onNodeWithContentDescription("Scroll down").performClick()
        waitForIdle()
        // 72% of the page, which is nine lines and 29 px.
        assertEquals(9 to 29, list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset)
        press(Key.MoveEnd)
        assertTrue(onAllNodesWithContentDescription("Scroll down").fetchSemanticsNodes().isEmpty())
    }
}
