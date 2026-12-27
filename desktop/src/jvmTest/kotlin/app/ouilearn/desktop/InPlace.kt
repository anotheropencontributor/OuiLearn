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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToNode
import app.ouilearn.ui.platform.commandIsMeta
import javax.swing.SwingUtilities
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.setMain
import kotlin.coroutines.CoroutineContext

/**
 * The main dispatcher of tests that run the whole app. A test has two threads that take turns: Swing's, which composes
 * the pages, and its own, which waits meanwhile. On either of them everything runs where it is, as with
 * Dispatchers.Unconfined, which throws when it is asked to dispatch. Work that comes from any other thread, such as the
 * database's, goes to Swing's, as in the app. In the middle of a composition it would change a page that is only being
 * made, which then never shows the change.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal object InPlace : CoroutineDispatcher() {
    @Volatile
    private var test: Thread? = null

    override fun isDispatchNeeded(context: CoroutineContext) = Thread.currentThread() !== test && !SwingUtilities.isEventDispatchThread()

    override fun dispatch(context: CoroutineContext, block: Runnable) = SwingUtilities.invokeLater(block)

    private val set by lazy { Dispatchers.setMain(this) }

    /**
     * Makes this the main dispatcher for the rest of the run, for a test on the thread that calls it. A page
     * just left can still end its work after its test, and setting the main dispatcher while something uses it
     * fails the test that sets it. So no test gives it back.
     */
    fun useAsMain() {
        test = Thread.currentThread()
        set
    }
}

/** The field of the note that is open, once it has [text], and nothing else if [exact]. */
@OptIn(ExperimentalTestApi::class)
internal fun DesktopComposeUiTest.noteWith(text: String, exact: Boolean = false): SemanticsNodeInteraction {
    val field = hasSetTextAction() and hasText(text, substring = !exact)
    waitUntil("the note", timeoutMillis = 30_000) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
    return onNode(field)
}

/**
 * Scrolls a lesson to the [button] that starts its questions, once the lesson's words are there. They come a moment
 * after the rest, above the button, and can move it from under a click.
 */
@OptIn(ExperimentalTestApi::class)
internal fun DesktopComposeUiTest.scrollPastTheWords(button: SemanticsMatcher) {
    val words = hasText("Words in this lesson")
    waitUntil("the lesson's words", timeoutMillis = 60_000) {
        runCatching { onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(words) }.isSuccess
    }
    onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(button)
}

/** The key that goes with a shortcut's letter: ⌘ on a Mac, Ctrl elsewhere. */
internal val commandKey: Key get() = if (commandIsMeta()) Key.MetaLeft else Key.CtrlLeft
