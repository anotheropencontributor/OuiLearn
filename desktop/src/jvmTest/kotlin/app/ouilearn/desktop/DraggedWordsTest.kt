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

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.withKeyDown
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.smallwords.SmallWordQuestion
import app.ouilearn.core.smallwords.WordChoice
import app.ouilearn.ui.components.KeyHandlers
import app.ouilearn.ui.components.LocalKeyHandlers
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.PageKeys
import app.ouilearn.ui.smallwords.SmallWordsDrillScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The words of a sentence dragged into order, on the page of **Small words**. Lessons have the same tiles. */
@OptIn(ExperimentalTestApi::class)
class DraggedWordsTest : RoundTests() {
    private class Placed(val text: String, val at: Rect)

    /** Whether something over the page has the finger. A gesture the system breaks off ends the same way: with an event that is used up. */
    private var taken = false

    private val asked by lazy {
        runBlocking { container.content.smallWords().pool(WordChoice.parse("order/before").single(), Level.C2) }.associateBy { plain((it as SmallWordQuestion.ToOrder).row.en) }
    }

    /** Opens a question with [words] of its sentence in place, in the order it gives them. */
    private fun question(height: Int = 1000, words: (List<String>) -> List<String> = { it }, test: DesktopComposeUiTest.(List<String>) -> Unit) =
        play({ Page() }, height = height) { test(build(words)) }

    private fun DesktopComposeUiTest.build(words: (List<String>) -> List<String>): List<String> {
        waitUntil(timeoutMillis = 60_000) { texts().any { it in asked } }
        val right = Lessons.tiles((asked.getValue(texts().first { it in asked }) as SmallWordQuestion.ToOrder).exercise)
        words(right).forEach { word ->
            // Also the tiles under the edge of a low window.
            onAllNodes(toPickIs(word)).onLast().performSemanticsAction(SemanticsActions.OnClick)
            waitForIdle()
        }
        return right.map(::plain)
    }

    @Composable
    private fun Page() {
        val keys = remember { KeyHandlers() }
        val pageKeys = remember { PageKeys() }
        val scope = rememberCoroutineScope()
        CompositionLocalProvider(LocalPageKeys provides pageKeys, LocalKeyHandlers provides keys) {
            Box(pageKeys.watch.then(pageKeys.modifier).onKeyEvent { keys.handle(it) || pageKeys.handle(it, scope, false) }.testTag("root").focusable().fillMaxSize().takesFinger()) {
                SmallWordsDrillScreen("order/before", endless = true, onBack = {}, onOpenEntry = {}, onOpenLink = {})
            }
        }
    }

    private fun Modifier.takesFinger() = pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { if (taken) it.consume() }
        }
    }

    /** The tiles of the sentence, in its order. */
    private fun DesktopComposeUiTest.sentence(): List<Placed> = onAllNodes(hasClickAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription)).fetchSemanticsNodes()
        .sortedBy { it.config[SemanticsProperties.StateDescription].substringBefore(" ").toInt() }
        .map { node -> Placed(plain(node.config[SemanticsProperties.Text].joinToString("") { it.text }), node.boundsInRoot) }

    private fun DesktopComposeUiTest.words() = sentence().map { it.text }

    private fun toPickIs(word: String) = hasClickAction() and SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription) and SemanticsMatcher("shows $word") { node ->
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { plain(it.text) == plain(word) }
    }

    private fun DesktopComposeUiTest.toPick(word: String): Rect = onAllNodes(toPickIs(word)).onLast().fetchSemanticsNode().boundsInRoot

    /** A finger from [from] to [to], in steps, after a rest of [hold] milliseconds. */
    private fun DesktopComposeUiTest.finger(from: Offset, to: Offset, hold: Long = 0, lift: Boolean = true) {
        onAllNodes(isRoot()).onFirst().performTouchInput {
            down(from)
            if (hold > 0) advanceEventTime(hold)
            for (i in 1..10) moveTo(from + (to - from) * (i / 10f), delayMillis = 16)
            if (lift) up()
        }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.mouse(from: Offset, to: Offset) {
        onAllNodes(isRoot()).onFirst().performMouseInput {
            moveTo(from)
            press()
            for (i in 1..10) moveTo(from + (to - from) * (i / 10f), delayMillis = 16)
            release()
        }
        waitForIdle()
    }

    private fun lastFirst(words: List<String>) = listOf(words.last()) + words.dropLast(1)

    /** Sentences of one line and of two, which the round draws. */
    @Test
    fun aMouseDragsAWordToItsPlace() = play({ Page() }) {
        fun enter() {
            onNodeWithTag("root").requestFocus()
            onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
        }
        repeat(12) {
            val right = build(::lastFirst)
            val tiles = sentence()
            assertEquals(lastFirst(right), tiles.map { it.text })
            mouse(tiles.first().at.center, tiles.last().at.let { Offset(it.right + 30f, it.center.y) })
            assertEquals(right, words())
            val first = sentence().first().at
            mouse(sentence().last().at.center, first.center)
            assertEquals(lastFirst(right), words())
            mouse(sentence().first().at.center, sentence().last().at.let { Offset(it.right, it.center.y) })
            assertEquals(right, words())
            // Enter checks the sentence, and doesn't press the tile that was dragged.
            enter()
            assertTrue(shows("Right"), "${texts()}")
            enter()
        }
    }

    @Test
    fun aFingerDragsAWordToItsPlace() = question(words = ::lastFirst) { right ->
        val first = sentence().first().at
        finger(first.center, sentence().last().at.let { Offset(it.right + 20f, it.center.y) })
        assertEquals(right, words())
        // Check reads the order the words are in now, and not the one they were in when it came on.
        press("Check")
        waitForIdle()
        assertTrue(shows("Right"), "${texts()}")
    }

    @Test
    fun aWordGoesIntoAGapAndOutAgain() = question(words = { it - it[1] }) { right ->
        val from = toPick(right[1])
        val gap = sentence()[1].at
        finger(from.center, gap.center)
        assertEquals(right, words())
        assertTrue(shows("Drag a tile to move it, or click it to take it out."), "${texts()}")
        val tile = sentence()[1].at
        finger(tile.center, from.center + Offset(0f, 60f), hold = 1_000)
        assertEquals(right - right[1], words())
        // It is back where it can be picked, and a tap puts it at the end.
        assertEquals(from, toPick(right[1]))
        place(listOf(right[1]))
        assertEquals(right - right[1] + right[1], words())
    }

    @Test
    fun aWordLetGoUnderTheSentenceGoesBackToItsPlace() = question(words = { it.drop(1) }) { right ->
        val from = toPick(right[0])
        finger(from.center, Offset(from.center.x + 90f, from.center.y - 5f))
        assertEquals(right.drop(1), words())
        assertEquals(from, toPick(right[0]))
    }

    @Test
    fun aPageThatScrollsTakesAFingerThatGoesUpAtOnce() = question(height = 330, words = ::lastFirst) { right ->
        val before = sentence()
        val first = before.first().at.center
        finger(first, first - Offset(0f, 60f))
        assertEquals(lastFirst(right), words())
        assertTrue(sentence().first().at.top < before.first().at.top, "the page scrolled")
        // Held for a moment first, the word comes along and the page stays.
        val tiles = sentence()
        finger(tiles.first().at.center, tiles.last().at.let { Offset(it.right + 30f, it.center.y) }, hold = 1_000)
        assertEquals(right, words())
        assertEquals(tiles.first().at.top, sentence().first().at.top)
    }

    /** However long a finger rests on a word, letting go without moving is a tap. */
    @Test
    fun aSlowTapIsStillATap() = question { right ->
        val first = sentence().first().at.center
        finger(first, first + Offset(2f, 0f), hold = 1_500)
        assertEquals(right.drop(1), words())
        val word = toPick(right[0]).center
        finger(word, word, hold = 1_500)
        assertEquals(right.drop(1) + right[0], words())
    }

    /** The system can take the finger away in the middle of a drag, for its own way back. */
    @Test
    fun aDragThatIsBrokenOffChangesNothing() = question(words = ::lastFirst) { right ->
        val tiles = sentence()
        finger(tiles.first().at.center, tiles.last().at.center + Offset(60f, 0f), lift = false)
        assertTrue(lastFirst(right) != words(), "the word is held elsewhere")
        taken = true
        onAllNodes(isRoot()).onFirst().performTouchInput { up() }
        waitForIdle()
        assertEquals(lastFirst(right), words())
        assertEquals(tiles.map { it.at }, sentence().map { it.at })
    }

    /** A screen reader stays where it is, so no other word may take over the tile of one that went up or came back. */
    @Test
    fun aWordLeavesTheOtherTilesAsTheyAre() = question(words = { emptyList() }) { right ->
        fun tiles() = right.distinct().filter { word -> right.count { it == word } == 1 }.associateWith { onAllNodes(toPickIs(it)).fetchSemanticsNodes().singleOrNull()?.id }
        val before = tiles()
        val word = before.entries.sortedBy { it.value }.first().key
        place(listOf(word))
        assertEquals(before - word, tiles() - word)
        assertEquals(null, tiles()[word])
        onAllNodes(hasStateDescription("1 of 1")).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        assertEquals(before - word, tiles() - word)
        assertTrue(tiles()[word].let { it != null && it != before[word] })
    }

    /** With the keyboard, the frame goes on to the next word to pick, though the tile it was on is gone. */
    @Test
    fun theKeyboardGoesOnFromAPickedWord() = question(words = { emptyList() }) { right ->
        onAllNodes(toPickIs(right[0])).onLast().requestFocus()
        for (picked in 1..right.size) {
            onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(Key.Spacebar) }
            waitForIdle()
            assertEquals(picked, words().size)
            if (picked < right.size) assertTrue(onAllNodes(isFocused()).fetchSemanticsNodes().single().config.let { SemanticsProperties.StateDescription !in it && SemanticsProperties.Text in it })
        }
    }

    @Test
    fun theKeyboardAndAScreenReaderMoveWords() = question(words = ::lastFirst) { right ->
        val word = right.last()
        onAllNodes(hasStateDescription("1 of ${right.size}")).onFirst().requestFocus()
        repeat(right.size + 1) {
            onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.DirectionRight) } }
            waitForIdle()
        }
        assertEquals(right, words())
        // The frame stays on the word that moved.
        assertEquals("${right.size} of ${right.size}", onAllNodes(isFocused()).onFirst().fetchSemanticsNode().config[SemanticsProperties.StateDescription])
        assertTrue(shows("To move a tile, go to it with the arrow keys, then press Shift and an arrow."), "${texts()}")
        fun actions(at: Int) = onAllNodes(hasStateDescription("$at of ${right.size}")).onFirst().fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Move “$word” earlier"), actions(right.size).map { plain(it.label) })
        assertEquals(1, actions(1).size)
        assertEquals(2, actions(2).size)
        runOnIdle { actions(right.size).single().action() }
        waitForIdle()
        assertEquals(right.dropLast(2) + word + right[right.size - 2], words())
    }

    @Test
    fun aDroppedWordEndsInItsPlaceWithAnimations() {
        runBlocking { container.settings.update { it.copy(animations = true) } }
        question(words = ::lastFirst) { right ->
            val before = sentence()
            mouse(before.first().at.center, before.last().at.let { Offset(it.right + 30f, it.center.y) })
            assertEquals(right, words())
            val dragged = sentence().map { it.at }
            leaveAndComeBack()
            waitUntil(timeoutMillis = 30_000) { sentence().isNotEmpty() }
            assertEquals(sentence().map { it.at }, dragged)
        }
    }
}
