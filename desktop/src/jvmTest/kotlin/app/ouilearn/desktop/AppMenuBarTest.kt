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

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.AppShortcuts
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.platform.commandIsMeta
import org.junit.Assume.assumeFalse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The menu bar the app draws on Linux and Windows, over a page with a text field that has the focus. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class AppMenuBarTest {
    private val bar = MenuBarState()
    private val picked = mutableListOf<String>()
    private val reached = mutableListOf<Key>()
    private val text = TextFieldState()
    private var room by mutableStateOf(IntSize.Zero)
    private var roomDp by mutableStateOf(DpSize.Zero)
    private var clicks = 0

    private fun entry(name: String, enabled: Boolean = true, checked: Boolean? = null) = MenuEntry(name, null, enabled, checked) { picked += name }

    private fun onPage(width: Int = 800, height: Int = 600, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width, height) {
        bar.menus = listOf(
            BarMenu("File", 'F', listOf(entry("Study"), entry("Back up", enabled = false), null, entry("Quit"))),
            BarMenu("View", 'V', listOf(entry("Bigger"), null, entry("Full screen", checked = true))),
            BarMenu("Help", 'H', listOf(entry("About"))),
        )
        setContent {
            AppLook(Settings()) {
                UnderMenuBar(bar, besideTabs = false, tabsFollow = true) {
                    room = LocalWindowInfo.current.containerSize
                    roomDp = LocalWindowInfo.current.containerDpSize
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    // Seen before the field, which uses some of them itself, such as Alt and an arrow on a Mac.
                    Box(Modifier.fillMaxSize().onPreviewKeyEvent { reached += it.key; false }.pointerInput(Unit) { detectTapGestures { clicks++ } }) {
                        BasicTextField(text, Modifier.size(200.dp).testTag("field").focusRequester(focus))
                    }
                }
            }
        }
        waitForIdle()
        test()
    }

    private fun DesktopComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.alt(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(Key.AltLeft) { pressKey(key) } }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.marked() = bar.menus.getOrNull(bar.menu)?.let { it.name to it.entries.getOrNull(bar.entry)?.name }

    @Test
    fun altAndALetterOpenAMenuAndTheArrowsGoThroughIt() = onPage {
        alt(Key.V)
        assertEquals("View" to "Bigger", marked())
        // Past the line, and round from the last to the first.
        press(Key.DirectionDown)
        assertEquals("View" to "Full screen", marked())
        press(Key.DirectionDown)
        assertEquals("View" to "Bigger", marked())
        press(Key.DirectionLeft)
        assertEquals("File" to "Study", marked())
        // What is greyed out is passed over.
        press(Key.DirectionDown)
        assertEquals("File" to "Quit", marked())
        press(Key.DirectionLeft)
        assertEquals("Help" to "About", marked())
        alt(Key.F)
        press(Key.MoveEnd)
        assertEquals("File" to "Quit", marked())
        press(Key.MoveHome)
        assertEquals("File" to "Study", marked())
        press(Key.Enter)
        assertEquals(listOf("Study"), picked)
        assertFalse(bar.open)
        onNodeWithTag("field").assertIsFocused()
        assertEquals(emptyList(), reached.filter { it != Key.AltLeft })
    }

    @Test
    fun escTabAndF10CloseTheMenuAndThePageGetsNoneOfIt() = onPage {
        for (key in listOf(Key.Escape, Key.Tab, Key.F10)) {
            press(Key.F10)
            assertEquals("File" to "Study", marked())
            press(key)
            assertNull(marked())
        }
        assertEquals(emptyList(), reached.toList())
        press(Key.Escape)
        assertTrue(Key.Escape in reached)
        onNodeWithTag("field").assertIsFocused()
    }

    @Test
    fun altAloneMarksTheBarAndLetsGoOfIt() = onPage {
        press(Key.AltLeft)
        assertEquals("File" to null, marked())
        assertFalse(bar.open)
        press(Key.DirectionRight)
        assertEquals("View" to null, marked())
        press(Key.DirectionDown)
        assertTrue(bar.open)
        press(Key.AltLeft)
        assertNull(marked())
        // With another key it isn't alone.
        alt(Key.DirectionLeft)
        assertNull(marked())
        assertTrue(Key.DirectionLeft in reached)
        // A mark that came by chance goes with the next key, which the page gets.
        press(Key.AltLeft)
        press(Key.Z)
        assertNull(marked())
        assertTrue(Key.Z in reached)
    }

    @Test
    fun theLettersAreUnderlinedWhileAltIsDown() = onPage {
        fun underlined() = onNodeWithText("File", useUnmergedTree = true).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)!!.single().spanStyles.size
        assertEquals(0, underlined())
        onRoot().performKeyInput { keyDown(Key.AltLeft) }
        waitForIdle()
        assertEquals(1, underlined())
        onRoot().performKeyInput { pressKey(Key.X); keyUp(Key.AltLeft) }
        waitForIdle()
        assertEquals(0, underlined())
    }

    @Test
    fun theMouseOpensMovesAlongPicksAndClosesOutside() = onPage {
        val view = onNodeWithText("View").fetchSemanticsNode().boundsInRoot.center
        onNodeWithText("File").performClick()
        waitForIdle()
        assertEquals("File" to null, marked())
        onRoot().performMouseInput { moveTo(view) }
        waitForIdle()
        assertEquals("View" to null, marked())
        val bigger = onNodeWithText("Bigger").fetchSemanticsNode().boundsInRoot.center
        onRoot().performMouseInput { click(bigger) }
        waitForIdle()
        assertEquals(listOf("Bigger"), picked)
        assertFalse(bar.open)
        // A press on the name, a drag to an entry, and a release pick it too.
        onRoot().performMouseInput {
            moveTo(view)
            press()
        }
        waitForIdle()
        onRoot().performMouseInput {
            moveTo(bigger)
            release()
        }
        waitForIdle()
        assertEquals(listOf("Bigger", "Bigger"), picked)
        // A second click on the name closes the menu, and so does one beside it.
        onNodeWithText("View").performClick()
        onNodeWithText("View").performClick()
        waitForIdle()
        assertNull(marked())
        onNodeWithText("View").performClick()
        waitForIdle()
        assertTrue(bar.open)
        onRoot().performMouseInput { click(Offset(700f, 500f)) }
        waitForIdle()
        assertNull(marked())
        assertEquals(2, picked.size)
    }

    /** Alt pressed by chance costs nothing: the first click after it does what it would have done. */
    @Test
    fun aClickOnThePageLetsGoOfTheMarkAndReachesThePage() = onPage {
        press(Key.AltLeft)
        assertEquals("File" to null, marked())
        onRoot().performMouseInput { click(Offset(700f, 500f)) }
        waitForIdle()
        assertNull(marked())
        assertEquals(1, clicks)
        // Alt with the wheel isn't Alt alone.
        onRoot().performKeyInput { keyDown(Key.AltLeft) }
        onRoot().performMouseInput { scroll(1f) }
        onRoot().performKeyInput { keyUp(Key.AltLeft) }
        waitForIdle()
        assertNull(marked())
    }

    /** Windows would go to the menu of the window's icon with them, and keep the next keys. */
    @Test
    fun altAndF10AreAlwaysTaken() {
        for (type in listOf(KeyEventType.KeyDown, KeyEventType.KeyUp)) {
            for (key in listOf(Key.AltLeft, Key.AltRight, Key.F10)) assertTrue(bar.onUnusedKey(KeyEvent(key, type)), "$key $type")
            assertFalse(bar.onUnusedKey(KeyEvent(Key.F10, type, isShiftPressed = true)))
            assertFalse(bar.onUnusedKey(KeyEvent(Key.F4, type, isAltPressed = true)))
        }
    }

    @Test
    fun eachMenuStartsAtItsTopInALowWindow() = onPage(width = 170, height = 90) {
        alt(Key.F)
        press(Key.MoveEnd)
        onNodeWithText("Quit").assertIsDisplayed()
        // As the pointer does when it goes on to the next name.
        bar.show(1)
        waitForIdle()
        assertEquals("View" to null, marked())
        onNodeWithText("Bigger").assertIsDisplayed()
    }

    @Test
    fun whatIsGreyedOutStaysUnpickedAndWhatIsOnSaysSo() = onPage {
        alt(Key.F)
        val greyed = onNodeWithText("Back up")
        greyed.assertIsNotEnabled()
        onRoot().performMouseInput { click(greyed.fetchSemanticsNode().boundsInRoot.center) }
        waitForIdle()
        assertEquals(emptyList(), picked.toList())
        assertTrue(bar.open)
        press(Key.DirectionRight)
        onNodeWithText("Full screen").assertIsOn()
        // A screen reader follows the mark as it would the focus.
        onNodeWithText("Bigger").assertIsFocused()
    }

    @Test
    fun thePagesAreToldOfTheWindowWithoutTheBar() = onPage {
        assertEquals(IntSize(800, 570), room)
        assertEquals(DpSize(800.dp, 570.dp), roomDp)
    }

    @Test
    fun aMenuStaysInsideASmallWindow() = onPage(width = 170, height = 120) {
        alt(Key.H)
        onNodeWithText("About").assertIsDisplayed()
        val about = onNodeWithText("About").fetchSemanticsNode().boundsInRoot
        assertTrue(about.right <= 162f && about.left >= 8f, "$about")
        alt(Key.F)
        press(Key.MoveEnd)
        onNodeWithText("Quit").assertIsDisplayed()
    }

    @Test
    fun controlAndEnterAreTheMenusBeforeAnyButtonOnThePage() {
        assumeFalse(commandIsMeta())
        onPage {
            bar.menus = listOf(BarMenu("File", 'F', listOf(MenuEntry("Study", AppShortcuts[ShortcutAction.StudyNow].menuKeys()) { picked += "Study" })))
            onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Enter) } }
            waitForIdle()
            assertEquals(listOf("Study"), picked)
            assertFalse(Key.Enter in reached)
            press(Key.Enter)
            assertTrue(Key.Enter in reached)
        }
    }

    @Test
    fun theKeysOfAnEntryAreItsShortcutAndNoOthers() {
        assumeFalse(commandIsMeta())
        fun entry(action: ShortcutAction, enabled: Boolean = true) = MenuEntry(action.name, AppShortcuts[action].menuKeys(), enabled) {}
        val menus = listOf(BarMenu("File", 'F', listOf(entry(ShortcutAction.StudyNow), null, entry(ShortcutAction.CloseWindow, enabled = false), entry(ShortcutAction.Back), entry(ShortcutAction.FullScreen))))
        fun pressed(key: Key, ctrl: Boolean = false, shift: Boolean = false, alt: Boolean = false, meta: Boolean = false) =
            menus.entryFor(KeyEvent(key, KeyEventType.KeyDown, isCtrlPressed = ctrl, isShiftPressed = shift, isAltPressed = alt, isMetaPressed = meta))?.name
        assertEquals("StudyNow", pressed(Key.Enter, ctrl = true))
        assertEquals("StudyNow", pressed(Key.NumPadEnter, ctrl = true))
        assertEquals("Back", pressed(Key.DirectionLeft, alt = true))
        assertEquals("FullScreen", pressed(Key.F11))
        assertNull(pressed(Key.Enter))
        assertNull(pressed(Key.Enter, ctrl = true, shift = true))
        assertNull(pressed(Key.Enter, meta = true))
        assertNull(pressed(Key.W, ctrl = true))
        assertNull(pressed(Key.Escape))
    }

    /** While a window is over the page only the menus get the keys, and they show one combination of several. */
    @Test
    fun everyCombinationOfAShortcutReachesItsEntry() {
        assumeFalse(commandIsMeta())
        val menus = listOf(BarMenu("Go", 'G', listOf(ShortcutAction.Search, ShortcutAction.Settings, ShortcutAction.Shortcuts, ShortcutAction.Back).map { AppShortcuts[it].let { s -> MenuEntry(s.action.name, s.menuKeys(), otherKeys = s.otherKeys()) {} } }))
        fun pressed(key: Key, writes: Char = '\uFFFF', ctrl: Boolean = false, shift: Boolean = false) =
            menus.entryFor(KeyEvent(key, KeyEventType.KeyDown, codePoint = writes.code, isCtrlPressed = ctrl, isShiftPressed = shift))?.name
        assertEquals("Search", pressed(Key.K, ctrl = true))
        assertEquals("Search", pressed(Key.F, ctrl = true))
        assertEquals("Settings", pressed(Key.Comma, ctrl = true))
        assertEquals("Shortcuts", pressed(Key.F1))
        // On a French keyboard / is Shift and the key of the colon.
        assertEquals("Shortcuts", pressed(Key.Semicolon, '/', ctrl = true, shift = true))
        assertNull(pressed(Key.F, ctrl = true, shift = true))
        assertNull(pressed(Key.Escape))
    }
}
