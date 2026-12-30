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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextLayoutResult
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.reading.ReadingScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** With the window of a word open beside a text, a click on the next word shows that one, and a click anywhere else closes it. */
@OptIn(ExperimentalTestApi::class)
class WordAfterWordTest : RoundTests() {
    @Test
    fun aClickOnAnotherWordShowsItAtOnce() = reading {
        clickOn("grenouille", "Une petite")
        waitUntil("the first word", 30_000) { open() == "une grenouille" || open() == "grenouille" }
        val first = window()
        clickOn("dangereux")
        waitUntil("the next word", 30_000) { open()?.startsWith("dangereux") == true }
        assertEquals(1, windows().size)
        assertTrue(window().top > first.top, "It stands by the new word.")
        assertTrue(!window().overlaps(place("dangereux")))
        // The open word itself is the page like any other place.
        clickOn("dangereux")
        waitUntil("no word", 10_000) { windows().isEmpty() }
    }

    @Test
    fun aClickBetweenTheWordsCloses() = reading {
        clickOn("grenouille", "Une petite")
        waitUntil("a word", 30_000) { windows().size == 1 }
        val text = line("Une petite")
        at(Offset(text.boundsInRoot.left + 4f, text.boundsInRoot.bottom + 8f))
        waitUntil("no word", 10_000) { windows().isEmpty() }
    }

    /** The next word takes the place of what had the focus, and the keys still go to the window. */
    @Test
    fun theKeysStayWithTheWindow() = reading {
        clickOn("grenouille", "Une petite")
        waitUntil("the first word", 30_000) { windows().size == 1 }
        press(Key.Tab)
        waitUntil("the focus", 10_000) { isFocusInside() }
        clickOn("dangereux")
        waitUntil("the next word", 30_000) { open()?.startsWith("dangereux") == true }
        press(Key.Tab)
        waitUntil("the focus again", 10_000) { isFocusInside() }
    }

    private fun DesktopComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.isFocusInside() = onAllNodes(isFocused() and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()

    private fun reading(test: DesktopComposeUiTest.() -> Unit) {
        val text = runBlocking { container.content.reading() }.texts.first { it.title == "La grenouille et le bœuf" }
        play({ CompositionLocalProvider(LocalWideLayout provides true) { ReadingScreen(text.id, {}, {}, {}, {}) } }, width = 1280, height = 900) {
            // The words can be clicked once their actions are there.
            waitUntil("the words", 60_000) { lines("dangereux").isNotEmpty() }
            test()
        }
    }

    private fun DesktopComposeUiTest.lines(words: String): List<SemanticsNode> =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions), useUnmergedTree = true).fetchSemanticsNodes()
            .filter { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { words in it.text } }

    private fun DesktopComposeUiTest.line(words: String) = lines(words).first()

    /** Where [word] stands in the paragraph with [paragraph] in it. */
    private fun DesktopComposeUiTest.place(word: String, paragraph: String = word): Rect {
        val line = line(paragraph)
        val results = mutableListOf<TextLayoutResult>()
        runOnIdle { line.config[SemanticsActions.GetTextLayoutResult].action!!(results) }
        val from = results.first().layoutInput.text.text.indexOf(word)
        return results.first().getPathForRange(from, from + word.length).getBounds().translate(line.positionInRoot)
    }

    private fun DesktopComposeUiTest.clickOn(word: String, paragraph: String = word) = at(place(word, paragraph).center)

    /** A click goes to what is in front: the page, or the window over it. */
    private fun DesktopComposeUiTest.at(place: Offset) {
        onAllNodes(isRoot()).onLast().performMouseInput { click(place) }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.windows() =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)).fetchSemanticsNodes().filter { it.config.contains(SemanticsActions.Dismiss) }

    private fun DesktopComposeUiTest.open() = windows().singleOrNull()?.config?.get(SemanticsProperties.PaneTitle)

    private fun DesktopComposeUiTest.window() = windows().single().boundsInRoot
}
