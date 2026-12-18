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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import app.ouilearn.ui.components.AppShortcuts
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.platform.commandIsMeta
import org.junit.Assume.assumeFalse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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
        assertEquals(KeyShortcut(Key.K, ctrl = true), AppShortcuts[ShortcutAction.Search].menuKey())
        assertEquals(KeyShortcut(Key.DirectionLeft, alt = true), AppShortcuts[ShortcutAction.Back].menuKey())
    }

    @Test
    fun theBackButtonIsNumberedPerSystem() {
        assertTrue(isBackButton(6, "Linux"))
        assertFalse(isBackButton(4, "Linux"))
        assertTrue(isBackButton(4, "Windows 11"))
        assertTrue(isBackButton(4, "Mac OS X"))
        assertFalse(isBackButton(1, "Windows 11"))
    }
}
