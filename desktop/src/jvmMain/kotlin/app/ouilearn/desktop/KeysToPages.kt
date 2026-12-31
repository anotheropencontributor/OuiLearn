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
import java.awt.Container
import java.awt.KeyboardFocusManager
import java.beans.PropertyChangeEvent
import java.beans.PropertyChangeListener
import javax.swing.Timer

/**
 * Gives the keyboard back to the pages when Java leaves it with [window] itself, which does nothing with
 * keys. That can happen as the window comes back from the tray, before what the pages are drawn on is there.
 */
internal class KeysToPages(private val window: Container) : PropertyChangeListener {
    private val manager = KeyboardFocusManager.getCurrentKeyboardFocusManager()

    /** What in the window had the keyboard last. */
    private var pages: Component? = null
    private var tries = 0
    private val again = Timer(100) { giveBack() }

    fun start() = manager.addPropertyChangeListener(FOCUS_OWNER, this)

    fun stop() {
        again.stop()
        manager.removePropertyChangeListener(FOCUS_OWNER, this)
    }

    override fun propertyChange(event: PropertyChangeEvent) {
        val owner = event.newValue as? Component
        if (owner === window) {
            tries = 0
            giveBack()
            again.start()
        } else {
            again.stop()
            if (owner != null && window.isAncestorOf(owner)) pages = owner
        }
    }

    private fun giveBack() {
        if (tries++ < MOST_TRIES) pages?.requestFocusInWindow() else again.stop()
    }

    private companion object {
        const val FOCUS_OWNER = "focusOwner"
        const val MOST_TRIES = 50
    }
}
