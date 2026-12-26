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
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import app.ouilearn.ui.platform.commandIsMeta
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.setMain
import kotlin.coroutines.CoroutineContext

/**
 * The main dispatcher of tests that run the whole app: everything runs where it is, as with
 * Dispatchers.Unconfined. That one throws when it is asked to dispatch.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal object InPlace : CoroutineDispatcher() {
    override fun isDispatchNeeded(context: CoroutineContext) = false
    override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()

    private val set by lazy { Dispatchers.setMain(this) }

    /**
     * Makes this the main dispatcher for the rest of the run. A page just left can still end its work after
     * its test, and setting the main dispatcher while something uses it fails the test that sets it. So no
     * test gives it back.
     */
    fun useAsMain() = set
}

/**
 * Opens a saved note with [open] and gives its field, which has [text], and nothing else if [exact]. [InPlace] takes the note in on the
 * database's thread, now and then in the middle of a composition, and the field then stays empty and
 * read-only. The app reads and composes on one thread. Opened again after [leave], it is right.
 */
@OptIn(ExperimentalTestApi::class)
internal fun DesktopComposeUiTest.openNote(text: String, exact: Boolean = false, leave: () -> Unit, open: () -> Unit): SemanticsNodeInteraction {
    val field = hasSetTextAction() and hasText(text, substring = !exact)
    fun there() = onAllNodes(field).fetchSemanticsNodes().isNotEmpty()
    open()
    repeat(2) {
        if (runCatching { waitUntil("the note", timeoutMillis = 10_000) { there() } }.isSuccess) return onNode(field)
        leave()
        open()
    }
    waitUntil("the note", timeoutMillis = 30_000) { there() }
    return onNode(field)
}

/** The key that goes with a shortcut's letter: ⌘ on a Mac, Ctrl elsewhere. */
internal val commandKey: Key get() = if (commandIsMeta()) Key.MetaLeft else Key.CtrlLeft
