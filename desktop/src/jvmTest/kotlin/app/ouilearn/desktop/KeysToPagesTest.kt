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

import java.awt.Component
import java.beans.PropertyChangeEvent
import javax.swing.JPanel
import kotlin.test.Test
import kotlin.test.assertEquals

class KeysToPagesTest {
    private var asked = 0
    private val pages = object : JPanel() {
        override fun requestFocusInWindow(): Boolean {
            asked++
            return true
        }
    }
    private val window = JPanel().apply { add(JPanel().apply { add(pages) }) }
    private val keys = KeysToPages(window)

    private fun keyboardAt(owner: Component?) = keys.propertyChange(PropertyChangeEvent(this, "focusOwner", null, owner))

    @Test
    fun thePagesGetTheKeyboardBackFromTheirWindow() {
        keyboardAt(pages)
        keyboardAt(null)
        assertEquals(0, asked)
        keyboardAt(window)
        assertEquals(1, asked)
        keyboardAt(pages)
        keys.stop()
    }

    @Test
    fun anotherWindowKeepsTheKeyboard() {
        keyboardAt(pages)
        keyboardAt(JPanel())
        assertEquals(0, asked)
        keys.stop()
    }
}
