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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.components.AppShortcuts
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.PageKeys
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.platform.commandIsMeta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Page Up, Page Down, Home and End on a page with a text and a narrower panel beside it, the way
 * the app's root passes them on: they scroll the text, or the panel once it is clicked or has the focus.
 */
@OptIn(ExperimentalTestApi::class)
class PageKeysTest {

    private lateinit var text: ScrollState
    private lateinit var panel: ScrollState

    /** A 640 px tall page: the text is 600 px wide, and the panel 200 px. Each holds 60 lines of 48 px. */
    @Composable
    private fun Page(animate: Boolean, content: @Composable () -> Unit = { TextAndPanel() }) {
        val keys = remember { PageKeys() }
        val scope = rememberCoroutineScope()
        val focus = remember { FocusRequester() }
        SideEffect { keys.dispatch = { keys.handle(it, scope, animate) } }
        CompositionLocalProvider(LocalPageKeys provides keys) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(keys.modifier)
                    .onKeyEvent { keys.dispatch(it) }
                    .focusRequester(focus)
                    .focusable(),
            ) { content() }
        }
        LaunchedEffect(Unit) { focus.requestFocus() }
    }

    private val inPanel = FocusRequester()

    @Composable
    private fun TextAndPanel() {
        Row(Modifier.fillMaxSize()) {
            text = rememberScrollState()
            ScrollCueBox(text, Color.White, Modifier.width(600.dp).fillMaxHeight()) { Lines(text) }
            panel = rememberScrollState()
            ScrollCueBox(panel, Color.White, Modifier.width(200.dp).fillMaxHeight()) { Lines(panel, inPanel) }
        }
    }

    @Composable
    private fun Lines(state: ScrollState, first: FocusRequester? = null) {
        Column(Modifier.fillMaxSize().verticalScroll(state)) {
            // The panel's first line takes the focus, as a link or a button in it would.
            val focusable = if (first == null) Modifier else Modifier.focusRequester(first).focusable()
            Text("Line 0", Modifier.height(48.dp).then(focusable))
            repeat(59) { Text("Line ${it + 1}", Modifier.height(48.dp)) }
        }
    }

    @Test
    fun pageDownAndUpScrollTheLargestListByMostOfAScreen() = runDesktopComposeUiTest(width = 800, height = 640) {
        setContent { Page(animate = false) }
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.PageDown) }
        waitForIdle()
        assertEquals(560, text.value)
        assertEquals(0, panel.value)
        onRoot().performKeyInput { pressKey(Key.PageDown) }
        waitForIdle()
        assertEquals(1120, text.value)
        onRoot().performKeyInput { pressKey(Key.PageUp) }
        waitForIdle()
        assertEquals(560, text.value)
    }

    @Test
    fun homeAndEndGoToTheTopAndTheEnd() = runDesktopComposeUiTest(width = 800, height = 640) {
        setContent { Page(animate = false) }
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.MoveEnd) }
        waitForIdle()
        assertEquals(text.maxValue, text.value)
        assertTrue(text.value > 0)
        onRoot().performKeyInput { pressKey(Key.MoveHome) }
        waitForIdle()
        assertEquals(0, text.value)
    }

    @Test
    fun theKeysMoveTheListLastClicked() = runDesktopComposeUiTest(width = 800, height = 640) {
        setContent { Page(animate = false) }
        waitForIdle()
        // Resting the pointer on the panel changes nothing.
        onRoot().performMouseInput { moveTo(Offset(700f, 300f)) }
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.PageDown) }
        waitForIdle()
        assertEquals(560, text.value)
        assertEquals(0, panel.value)
        // A click on the panel makes the keys move it.
        onRoot().performMouseInput { click(Offset(700f, 300f)) }
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.PageDown) }
        waitForIdle()
        assertEquals(560, text.value)
        assertEquals(560, panel.value)
        // And a click back on the text moves the text again.
        onRoot().performMouseInput { click(Offset(300f, 300f)) }
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.PageDown) }
        waitForIdle()
        assertEquals(1120, text.value)
        assertEquals(560, panel.value)
    }

    @Test
    fun theListWithTheFocusMovesByTheSameStep() = runDesktopComposeUiTest(width = 800, height = 640) {
        setContent { Page(animate = false) }
        waitForIdle()
        runOnIdle { inPanel.requestFocus() }
        waitForIdle()
        // The panel would scroll a whole screen by itself; the page keys keep a little in view.
        onRoot().performKeyInput { pressKey(Key.PageDown) }
        waitForIdle()
        assertEquals(0, text.value)
        assertEquals(560, panel.value)
        onRoot().performKeyInput { pressKey(Key.MoveEnd) }
        waitForIdle()
        assertEquals(panel.maxValue, panel.value)
        assertEquals(0, text.value)
    }

    @Test
    fun aClickAfterTheFocusWins() = runDesktopComposeUiTest(width = 800, height = 640) {
        setContent { Page(animate = false) }
        waitForIdle()
        runOnIdle { inPanel.requestFocus() }
        waitForIdle()
        // A click on the text doesn't move the focus, but the keys follow it, as in a browser.
        onRoot().performMouseInput { click(Offset(300f, 300f)) }
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.PageDown) }
        waitForIdle()
        assertEquals(560, text.value)
        assertEquals(0, panel.value)
    }

    @Test
    fun pressesFasterThanTheScrollAddUp() = runDesktopComposeUiTest(width = 800, height = 640) {
        setContent { Page(animate = true) }
        waitForIdle()
        mainClock.autoAdvance = false
        onRoot().performKeyInput {
            pressKey(Key.PageDown)
            pressKey(Key.PageDown)
        }
        mainClock.advanceTimeBy(40)
        onRoot().performKeyInput { pressKey(Key.PageDown) }
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(1680, text.value)
    }

    @Test
    fun endReachesTheEndOfALazyList() = runDesktopComposeUiTest(width = 800, height = 640) {
        lateinit var list: LazyListState
        setContent {
            Page(animate = true) {
                list = rememberLazyListState()
                LazyScrollCueBox(list, Color.White, Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.fillMaxSize(), state = list) {
                        items(500) { Text("Word $it", Modifier.height(48.dp)) }
                        // A last item taller than the window, so its end is past its top.
                        item { Box(Modifier.height(900.dp)) }
                    }
                }
            }
        }
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.MoveEnd) }
        waitForIdle()
        assertFalse(list.canScrollForward)
        onRoot().performKeyInput { pressKey(Key.MoveHome) }
        waitForIdle()
        assertEquals(0, list.firstVisibleItemIndex)
        assertEquals(0, list.firstVisibleItemScrollOffset)
    }

    @Test
    fun aPageThatFitsLeavesTheKeysAlone() = runDesktopComposeUiTest(width = 800, height = 640) {
        var handled: Boolean? = null
        setContent {
            val keys = remember { PageKeys() }
            val scope = rememberCoroutineScope()
            val focus = remember { FocusRequester() }
            CompositionLocalProvider(LocalPageKeys provides keys) {
                Box(Modifier.fillMaxSize().then(keys.modifier).onKeyEvent { keys.handle(it, scope, false).also { h -> handled = h } }.focusRequester(focus).focusable()) {
                    val short = rememberScrollState()
                    ScrollCueBox(short, Color.White, Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize().verticalScroll(short)) { Text("One line") }
                    }
                }
            }
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
        waitForIdle()
        onRoot().performKeyInput { pressKey(Key.PageDown) }
        waitForIdle()
        assertEquals(false, handled)
    }

    @Test
    fun ctrlHomeAndCtrlEndWorkAwayFromAMac() = runDesktopComposeUiTest(width = 800, height = 640) {
        if (commandIsMeta()) return@runDesktopComposeUiTest
        setContent { Page(animate = false) }
        waitForIdle()
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.MoveEnd) } }
        waitForIdle()
        assertEquals(text.maxValue, text.value)
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.MoveHome) } }
        waitForIdle()
        assertEquals(0, text.value)
    }

    @Test
    fun shiftOrCtrlWithPageDownIsLeftAlone() = runDesktopComposeUiTest(width = 800, height = 640) {
        setContent { Page(animate = false) }
        waitForIdle()
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.PageDown) } }
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.PageDown) } }
        waitForIdle()
        assertEquals(0, text.value)
    }

    @Test
    fun theListOfShortcutsHasThePageKeys() {
        val down = AppShortcuts[ShortcutAction.ScreenDown].keys.map { it.key }
        assertEquals(listOf(Key.PageDown), down)
        val top = AppShortcuts[ShortcutAction.ToTop].keys.map { it.key }
        assertEquals(if (commandIsMeta()) listOf(Key.MoveHome, Key.DirectionUp) else listOf(Key.MoveHome, Key.MoveHome), top)
        // Reading's arrows turn the page at once; Page Down reads on first.
        assertEquals(listOf(Key.DirectionRight), AppShortcuts[ShortcutAction.NextPage].keys.map { it.key })
        assertEquals(listOf(Key.PageDown), AppShortcuts[ShortcutAction.ReadOn].keys.map { it.key })
    }
}
