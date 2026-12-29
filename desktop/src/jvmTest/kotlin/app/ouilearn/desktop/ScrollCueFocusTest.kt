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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.ScrollCueBox
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The focus in a list or a page with fades at its edges: the Tab key brings a line clear of them, and a press moves nothing. */
@OptIn(ExperimentalTestApi::class)
class ScrollCueFocusTest {

    private lateinit var list: LazyListState
    private val pressed = mutableListOf<Int>()

    /** Lines of 50 px, ten to the window. */
    private fun DesktopComposeUiTest.showLines() {
        setContent {
            list = rememberLazyListState()
            LazyScrollCueBox(list, Color.White, Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize(), state = list) {
                    items(40) { Text("Line $it", Modifier.fillMaxWidth().height(50.dp).clickable { pressed += it }) }
                }
            }
        }
        waitForIdle()
    }

    @Test
    fun aLinePressedAtTheEdgeGetsItsClick() = runDesktopComposeUiTest(width = 400, height = 500) {
        showLines()
        // The mouse is near the foot of the line, and a list that scrolls takes the line from under it.
        onRoot().performMouseInput { click(Offset(100f, 495f)) }
        waitForIdle()
        assertEquals(listOf(9), pressed)
        assertEquals(0, list.firstVisibleItemIndex + list.firstVisibleItemScrollOffset)
    }

    @Test
    fun theTabKeyBringsALineClearOfTheFade() = runDesktopComposeUiTest(width = 400, height = 500) {
        showLines()
        onRoot().performMouseInput { click(Offset(100f, 425f)) }
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        val line = onNodeWithText("Line 9").fetchSemanticsNode().boundsInRoot
        assertTrue(line.bottom <= 460f, "$line")
    }

    /** The keys come first, so the list was last told to bring what gets the focus clear of the fade. */
    @Test
    fun aLineTouchedAtTheEdgeAfterTheTabKeyGetsItsClick() = runDesktopComposeUiTest(width = 400, height = 500) {
        showLines()
        onRoot().performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        onRoot().performTouchInput { click(Offset(100f, 495f)) }
        waitForIdle()
        assertEquals(listOf(9), pressed)
        assertEquals(0, list.firstVisibleItemIndex + list.firstVisibleItemScrollOffset)
    }

    /** There is no room left under the last line to bring it clear of the edge, and it still gets the focus. */
    @Test
    fun theTabKeyReachesTheLastLine() = runDesktopComposeUiTest(width = 400, height = 500) {
        showLines()
        repeat(40) {
            onRoot().performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
        }
        onRoot().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf(39), pressed)
        assertFalse(list.canScrollForward)
    }

    /** A page of 40 lines of 50 px that isn't a list, with tabs floating over its last 80 px. */
    private fun DesktopComposeUiTest.showPage(): ScrollState {
        val scroll = ScrollState(0)
        setContent {
            ScrollCueBox(scroll, Color.White, Modifier.fillMaxSize(), bottomInset = 80.dp) {
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 80.dp)) {
                    repeat(40) { Text("Line $it", Modifier.fillMaxWidth().height(50.dp).clickable { pressed += it }) }
                }
            }
        }
        waitForIdle()
        return scroll
    }

    @Test
    fun theTabKeyBringsALineOfAPageOutFromUnderTheTabs() = runDesktopComposeUiTest(width = 400, height = 500) {
        showPage()
        for (n in 0..12) {
            onRoot().performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
            val line = onNodeWithText("Line $n").assertIsFocused().fetchSemanticsNode().boundsInRoot
            assertTrue(line.bottom <= 380f, "$n: $line")
        }
    }

    @Test
    fun aLineOfAPagePressedUnderTheFadeGetsItsClick() = runDesktopComposeUiTest(width = 400, height = 500) {
        val scroll = showPage()
        onRoot().performMouseInput { click(Offset(100f, 495f)) }
        waitForIdle()
        assertEquals(listOf(9), pressed)
        assertEquals(0, scroll.value)
    }

    /** A dialog over a page has fades of its own, and no tabs over it. */
    @Test
    fun aBoxInsideAPageKeepsClearOfItsOwnFadesAlone() = runDesktopComposeUiTest(width = 400, height = 500) {
        val inner = ScrollState(0)
        setContent {
            val page = rememberScrollState()
            ScrollCueBox(page, Color.White, Modifier.fillMaxSize(), bottomInset = 80.dp) {
                Column(Modifier.fillMaxSize().verticalScroll(page)) {
                    ScrollCueBox(inner, Color.White, Modifier.fillMaxWidth().height(300.dp)) {
                        Column(Modifier.fillMaxSize().verticalScroll(inner)) {
                            repeat(20) { Text("Line $it", Modifier.fillMaxWidth().height(50.dp).clickable {}) }
                        }
                    }
                }
            }
        }
        repeat(5) {
            onRoot().performKeyInput { pressKey(Key.Tab) }
            waitForIdle()
        }
        onNodeWithText("Line 4").assertIsFocused()
        assertEquals(0, inner.value)
    }
}
