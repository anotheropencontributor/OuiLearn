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

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent as ComposeKeyEvent
import androidx.compose.ui.input.key.KeyEventType
import app.ouilearn.ui.components.AppShortcuts
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.platform.commandIsMeta
import java.awt.Canvas
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import org.junit.Assume.assumeFalse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(InternalComposeUiApi::class)
class ShortcutsTest {
    @Test
    fun everyActionIsListedOnce() {
        val listed = AppShortcuts.groups.flatMap { g -> g.shortcuts.map { it.action } }
        assertEquals(ShortcutAction.entries.toList(), listed.sortedBy { it.ordinal })
    }

    @Test
    fun noTwoShortcutsShareKeys() {
        // Studying and the practice screens are never open together, so they may share keys; the
        // keys that work anywhere may not clash with any of them.
        val anywhere = AppShortcuts.groups.first()
        for (group in AppShortcuts.groups.drop(1)) {
            val combos = (anywhere.shortcuts + group.shortcuts).flatMap { s -> s.keys.map { s.action to listOf(it.key, it.command, it.control, it.alt) } }
            val clashes = combos.groupBy({ it.second }, { it.first }).filterValues { it.size > 1 }
            assertEquals(emptyMap(), clashes)
        }
    }

    @Test
    fun theMenuBarShowsTheFirstKeyThatIsNotEsc() {
        // On Linux and Windows, where the command key is Ctrl and Alt Left goes back.
        assumeFalse(commandIsMeta())
        assertEquals("K" to true, AppShortcuts[ShortcutAction.Search].menuKeys()?.let { it.name to it.command })
        assertEquals(Key.DirectionLeft to true, AppShortcuts[ShortcutAction.Back].menuKeys()?.let { it.key to it.alt })
    }

    @Test
    fun theBackButtonIsNumberedPerSystem() {
        assertTrue(isBackButton(6, "Linux"))
        assertFalse(isBackButton(4, "Linux"))
        assertTrue(isBackButton(4, "Windows 11"))
        assertTrue(isBackButton(4, "Mac OS X"))
        assertFalse(isBackButton(1, "Windows 11"))
    }

    private val source = Canvas()

    private fun press(code: Int, char: Char = KeyEvent.CHAR_UNDEFINED, held: Int = 0, id: Int = KeyEvent.KEY_PRESSED) =
        KeyEvent(source, id, 0L, held, code, char)

    /** What a Québec and a French keyboard send for Ctrl and /, and for the digits a French one writes with Shift. */
    @Test
    fun aShortcutIsFoundByWhatTheKeyWrites() {
        assumeFalse(commandIsMeta())
        fun event(key: Key, writes: Char, ctrl: Boolean = false, shift: Boolean = false) =
            ComposeKeyEvent(key, KeyEventType.KeyDown, codePoint = writes.code, isCtrlPressed = ctrl, isShiftPressed = shift)

        val pages = listOf(ShortcutAction.Today, ShortcutAction.Browse, ShortcutAction.Shortcuts)
        val colon = Key(KeyEvent.VK_COLON)
        assertEquals(ShortcutAction.Shortcuts, AppShortcuts.match(event(Key.Slash, '/', ctrl = true), pages))
        assertEquals(ShortcutAction.Shortcuts, AppShortcuts.match(event(Key.Three, '/', ctrl = true, shift = true), pages))
        assertEquals(ShortcutAction.Shortcuts, AppShortcuts.match(event(colon, '/', ctrl = true, shift = true), pages))
        assertEquals(ShortcutAction.Browse, AppShortcuts.match(event(Key.Three, '3', ctrl = true, shift = true), pages))
        assertEquals(ShortcutAction.Browse, AppShortcuts.match(event(Key.Three, '3', ctrl = true), pages))

        // The number pad has the same digits. With Num Lock off it sends End for 1, which goes to the end of a page.
        val tabs = listOf(ShortcutAction.Today, ShortcutAction.Learn, ShortcutAction.Browse, ShortcutAction.Progress, ShortcutAction.Settings)
        val pad = listOf(Key.NumPad1, Key.NumPad2, Key.NumPad3, Key.NumPad4, Key.NumPad5)
        assertEquals(tabs, pad.mapIndexed { i, key -> AppShortcuts.match(event(key, '1' + i, ctrl = true), ShortcutAction.entries) })
        assertEquals(null, AppShortcuts.match(event(Key.NumPad6, '6', ctrl = true), ShortcutAction.entries))
        assertEquals(ShortcutAction.ToEnd, AppShortcuts.match(event(Key.MoveEnd, Char.MIN_VALUE, ctrl = true), ShortcutAction.entries))

        val grades = listOf(ShortcutAction.Again, ShortcutAction.Hard, ShortcutAction.Good, ShortcutAction.Easy)
        assertEquals(ShortcutAction.Good, AppShortcuts.match(event(Key.Three, '"'), grades))
        assertEquals(ShortcutAction.Good, AppShortcuts.match(event(Key.Three, '3', shift = true), grades))
        assertEquals(null, AppShortcuts.match(event(Key.Three, '#', shift = true), grades))
    }

    /** X11 numbers the places from 1 to 0 as 10 to 19. */
    @Test
    fun aFrenchNumberRowGivesDigits() {
        assertEquals(KeyEvent.VK_1, WindowKeys.digitAt(KeyEvent.VK_AMPERSAND, 10, command = false))
        assertEquals(KeyEvent.VK_2, WindowKeys.digitAt(KeyEvent.VK_UNDEFINED, 11, command = true))
        assertEquals(KeyEvent.VK_6, WindowKeys.digitAt(KeyEvent.VK_MINUS, 15, command = false))
        assertEquals(KeyEvent.VK_0, WindowKeys.digitAt(KeyEvent.VK_UNDEFINED, 19, command = true))
        // A smaller text keeps its key, and what is a digit or no part of the row is left alone.
        assertEquals(null, WindowKeys.digitAt(KeyEvent.VK_MINUS, 15, command = true))
        assertEquals(null, WindowKeys.digitAt(KeyEvent.VK_4, 13, command = false))
        assertEquals(null, WindowKeys.digitAt(KeyEvent.VK_A, 24, command = false))
    }

    /** The codes are those Java gives on Linux, with a US keyboard first in the system's list unless it says otherwise. */
    @Test
    fun aKeyOnLinuxGoesByTheKeyboardInUse() {
        fun extended(char: Char) = KeyEvent.getExtendedKeyCodeForChar(char.code)
        // French: A is at Q, Z at W, and the comma at M.
        assertEquals(KeyEvent.VK_A, WindowKeys.linuxCode(KeyEvent.VK_Q, extended('a'), 24))
        assertEquals(KeyEvent.VK_Z, WindowKeys.linuxCode(KeyEvent.VK_W, extended('z'), 25))
        assertEquals(KeyEvent.VK_COMMA, WindowKeys.linuxCode(KeyEvent.VK_M, extended(','), 58))
        // A letter without a code of its own isn't the shortcut of its place: é is at / on a Québec keyboard.
        assertEquals(KeyEvent.VK_UNDEFINED, WindowKeys.linuxCode(KeyEvent.VK_SLASH, extended('é'), 61))
        // The US keyboard after a French one, and then a Russian one, alone and after the US one.
        assertEquals(KeyEvent.VK_Q, WindowKeys.linuxCode(KeyEvent.VK_A, extended('q'), 24))
        assertEquals(KeyEvent.VK_C, WindowKeys.linuxCode(KeyEvent.VK_UNDEFINED, extended('с'), 54))
        assertEquals(KeyEvent.VK_K, WindowKeys.linuxCode(KeyEvent.VK_K, extended('л'), 45))
        // The number pad, and an event made by the app itself, are left alone.
        assertEquals(KeyEvent.VK_NUMPAD1, WindowKeys.linuxCode(KeyEvent.VK_NUMPAD1, KeyEvent.VK_NUMPAD1, 87))
        assertEquals(KeyEvent.VK_ESCAPE, WindowKeys.linuxCode(KeyEvent.VK_ESCAPE, KeyEvent.VK_UNDEFINED, 0))
    }

    @Test
    fun everyKeyForALargerTextWorks() {
        val steps = mutableListOf<Int>()
        val keys = WindowKeys(linux = true, mac = false) { steps += it }
        val ctrl = InputEvent.CTRL_DOWN_MASK
        assertTrue(keys.dispatchKeyEvent(press(KeyEvent.VK_EQUALS, '+', ctrl or InputEvent.SHIFT_DOWN_MASK)))
        // What the key writes doesn't land in a text field.
        assertTrue(keys.dispatchKeyEvent(press(KeyEvent.VK_UNDEFINED, '+', ctrl, KeyEvent.KEY_TYPED)))
        assertTrue(keys.dispatchKeyEvent(press(KeyEvent.VK_ADD, '+', ctrl)))
        assertTrue(keys.dispatchKeyEvent(press(KeyEvent.VK_PLUS, '+', ctrl)))
        assertTrue(keys.dispatchKeyEvent(press(KeyEvent.VK_SUBTRACT, '-', ctrl)))
        assertTrue(keys.dispatchKeyEvent(press(KeyEvent.VK_NUMPAD0, '0', ctrl)))
        // A Swiss keyboard has + on its 1, with Shift.
        assertTrue(keys.dispatchKeyEvent(press(KeyEvent.VK_1, '+', ctrl or InputEvent.SHIFT_DOWN_MASK)))
        assertFalse(keys.dispatchKeyEvent(press(KeyEvent.VK_1, '1', ctrl)))
        assertEquals(listOf(1, 1, 1, -1, 0, 1), steps)
        // The menu bar's own keys go on to it, and what is written without Ctrl to its field.
        for (event in listOf(press(KeyEvent.VK_EQUALS, '=', ctrl), press(KeyEvent.VK_MINUS, '-', ctrl), press(KeyEvent.VK_PLUS, '+'))) assertFalse(keys.dispatchKeyEvent(event))
        assertFalse(keys.dispatchKeyEvent(press(KeyEvent.VK_UNDEFINED, '+', id = KeyEvent.KEY_TYPED)))
        assertEquals(6, steps.size)
    }

    /** The codes are those Java gives on Windows, which names a key of the number row by its digit on every keyboard. */
    @Test
    fun aFrenchKeyboardOnWindowsMakesTheTextSmaller() {
        val steps = mutableListOf<Int>()
        val keys = WindowKeys(linux = false, mac = false) { steps += it }
        val ctrl = InputEvent.CTRL_DOWN_MASK
        assertTrue(keys.dispatchKeyEvent(press(KeyEvent.VK_6, '-', ctrl)))
        assertEquals(listOf(-1), steps)
        // Any other digit is left to the page it opens or the card it rates, and so is the - without Ctrl.
        for (event in listOf(press(KeyEvent.VK_6, '6', ctrl), press(KeyEvent.VK_2, 'é', ctrl), press(KeyEvent.VK_6, '-'))) assertFalse(keys.dispatchKeyEvent(event))
        assertEquals(1, steps.size)
    }

    /** The codes are those Java's table for the Mac gives the places of a US keyboard. */
    @Test
    fun aMacsKeysGoByWhatTheyWrite() {
        val command = InputEvent.META_DOWN_MASK
        val shift = InputEvent.SHIFT_DOWN_MASK
        fun code(code: Int, char: Char, held: Int = command): Int {
            val event = press(code, char, held)
            val _ = WindowKeys(linux = false, mac = true) {}.dispatchKeyEvent(event)
            return event.keyCode
        }
        // French: - is at =, = and + are at /, ) is at -, a comma is at M, ; is at the comma, and ^ is at [.
        assertEquals(KeyEvent.VK_MINUS, code(KeyEvent.VK_EQUALS, '-'))
        assertEquals(KeyEvent.VK_EQUALS, code(KeyEvent.VK_SLASH, '='))
        assertEquals(KeyEvent.VK_PLUS, code(KeyEvent.VK_SLASH, '+', command or shift))
        assertEquals(KeyEvent.VK_COMMA, code(KeyEvent.VK_M, ','))
        assertEquals(KeyEvent.VK_UNDEFINED, code(KeyEvent.VK_M, '?', command or shift))
        assertEquals(KeyEvent.VK_SLASH, code(KeyEvent.VK_PERIOD, '/', command or shift))
        assertEquals(KeyEvent.VK_UNDEFINED, code(KeyEvent.VK_MINUS, ')'))
        assertEquals(KeyEvent.VK_UNDEFINED, code(KeyEvent.VK_COMMA, ';'))
        assertEquals(KeyEvent.VK_1, code(KeyEvent.VK_1, '&'))
        // Canadian French: é is at /.
        assertEquals(KeyEvent.VK_UNDEFINED, code(KeyEvent.VK_SLASH, 'é'))
        // US, also with Shift.
        for ((key, char) in listOf(KeyEvent.VK_MINUS to '-', KeyEvent.VK_EQUALS to '=', KeyEvent.VK_EQUALS to '+', KeyEvent.VK_SLASH to '?', KeyEvent.VK_OPEN_BRACKET to '[', KeyEvent.VK_Q to 'q')) {
            assertEquals(key, code(key, char))
        }
        // Russian writes « б » at the comma and « й » at Q.
        assertEquals(KeyEvent.VK_COMMA, code(KeyEvent.VK_COMMA, 'б'))
        assertEquals(KeyEvent.VK_Q, code(KeyEvent.VK_Q, 'й'))
        // With Control too, the full screen's F writes a control character, and without ⌘ the key is for the page.
        assertEquals(KeyEvent.VK_F, code(KeyEvent.VK_F, '\u0006', command or InputEvent.CTRL_DOWN_MASK))
        assertEquals(KeyEvent.VK_EQUALS, code(KeyEvent.VK_EQUALS, '-', 0))
    }

    @Test
    fun aFrenchMacMakesTheTextBiggerWithPlus() {
        val steps = mutableListOf<Int>()
        val keys = WindowKeys(linux = false, mac = true) { steps += it }
        assertTrue(keys.dispatchKeyEvent(press(KeyEvent.VK_SLASH, '+', InputEvent.META_DOWN_MASK or InputEvent.SHIFT_DOWN_MASK)))
        // The menu bar has ⌘ and -.
        assertFalse(keys.dispatchKeyEvent(press(KeyEvent.VK_EQUALS, '-', InputEvent.META_DOWN_MASK)))
        assertEquals(listOf(1), steps)
    }

    /** A question about unsaved work must never hold up a Mac that shuts down. */
    @Test
    fun onlyTheKeyItselfAsksBeforeAMacQuits() {
        var now = 0L
        val quit = QuitKey { now }
        val keys = WindowKeys(linux = false, mac = true, quit) {}
        val command = InputEvent.META_DOWN_MASK
        assertFalse(quit.asked())
        assertFalse(keys.dispatchKeyEvent(press(KeyEvent.VK_Q, 'q', command)))
        assertTrue(quit.asked())
        // The Mac shuts down while the question is open.
        assertFalse(quit.asked())
        val _ = keys.dispatchKeyEvent(press(KeyEvent.VK_Q, 'q', command))
        now += 5_000_000_000
        assertFalse(quit.asked())
        // With Shift it logs out, and without Cmd it is a letter.
        for (modifiers in listOf(command or InputEvent.SHIFT_DOWN_MASK, 0)) {
            val _ = keys.dispatchKeyEvent(press(KeyEvent.VK_Q, 'q', modifiers))
            assertFalse(quit.asked())
        }
    }

    /** Ctrl 4 opens a page, and a 4 used to stay in the field left behind. */
    @Test
    fun whatAShortcutWritesIsNoText() {
        val ctrl = InputEvent.CTRL_DOWN_MASK
        val keys = WindowKeys(linux = true, mac = false) {}
        fun typed(char: Char, modifiers: Int = 0) = keys.dispatchKeyEvent(press(KeyEvent.VK_UNDEFINED, char, modifiers, KeyEvent.KEY_TYPED))
        assertFalse(keys.dispatchKeyEvent(press(KeyEvent.VK_4, '4', ctrl)))
        assertTrue(typed('4', ctrl))
        assertFalse(typed('4'))
        // AltGr writes, and Windows says it as Ctrl and Alt.
        assertFalse(typed('@', InputEvent.ALT_GRAPH_DOWN_MASK))
        assertFalse(typed('@', ctrl or InputEvent.ALT_DOWN_MASK))
    }
}
