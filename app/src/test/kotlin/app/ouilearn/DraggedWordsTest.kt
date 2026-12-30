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

package app.ouilearn

import android.content.Intent
import android.content.res.Configuration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.data.SmallWordsPractice
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The words of a sentence under fingers on a phone, with what else can happen to a touch there. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rGB-w412dp-h915dp-xhdpi", application = FreshApp::class)
class DraggedWordsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = RuntimeEnvironment.getApplication() as OuiLearnApp
    private val inSentence = hasClickAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription)
    private val check = hasText("Check") and hasClickAction()
    private val startAgain = hasText("Start again") and hasClickAction()

    init {
        Locale.setDefault(Locale.UK)
    }

    /** Once the sentence is checked, its words can't be moved, and a swipe that starts on them is as good as any. */
    @Test
    fun aDragMovesAWordAndLaterASwipeOverItGoesToTheNextQuestion() = inSentence {
        val before = words()
        val tiles = places()
        finger(tiles.first().center, tiles[1].center + Offset(20f, 0f))
        assertEquals(listOf(before[1], before[0]) + before.drop(2), words())
        while (!shows(check and isEnabled())) pick()
        tap("Check")
        compose.waitUntil(30_000) { shows(hasText("Next") and hasClickAction()) }
        // Not among the words of the answer, which are links.
        val word = compose.onAllNodes(hasClickAction() and !isEnabled()).onFirst().fetchSemanticsNode().boundsInRoot.center + Offset(20f, 0f)
        finger(word, word + Offset(200f, 0f))
        assertTrue("a swipe to the right left the answer", shows(hasText("Next") and hasClickAction()))
        finger(word + Offset(300f, 0f), word)
        compose.waitUntil(30_000) { shows(startAgain) }
    }

    /** Android ends a touch this way when it takes it for its own way back or a call comes in. */
    @Test
    fun aTouchThatAndroidTakesAwayChangesNothing() = inSentence {
        val before = words()
        val tiles = places()
        root().performTouchInput {
            down(tiles.first().center)
            repeat(10) { moveBy(Offset(20f, 0f)) }
        }
        compose.waitForIdle()
        assertTrue("the word wasn't lifted", before != words())
        root().performTouchInput { cancel() }
        compose.waitForIdle()
        assertEquals(before, words())
        assertEquals(tiles, places())
    }

    /** What a second finger does meanwhile would be undone by the drop, or undo it. */
    @Test
    fun aSecondFingerDoesNothingWhileAWordIsHeld() = inSentence {
        val before = words()
        val tiles = places()
        val clear = compose.onAllNodes(startAgain).onFirst().fetchSemanticsNode().boundsInRoot.center
        for (second in listOf(tiles.last().center, clear)) {
            root().performTouchInput {
                down(0, tiles.first().center)
                repeat(5) { moveBy(0, Offset(10f, 0f)) }
                down(1, second)
                up(1)
            }
            compose.waitForIdle()
            assertEquals(before.size, words().size)
            root().performTouchInput {
                moveTo(0, tiles.first().center)
                up(0)
            }
            compose.waitForIdle()
            assertEquals(before, words())
        }
    }

    @Test
    fun aTurnInTheMiddleOfADragLosesNoWord() = inSentence { controller ->
        val before = words()
        finger(places().first().center, places()[1].center + Offset(20f, 0f), lift = false)
        turn(controller, "w915dp-h412dp-land")
        root().performTouchInput { up() }
        compose.waitForIdle()
        assertEquals(before.sorted(), words().sorted())
        turn(controller, "w412dp-h915dp-port")
        assertEquals(before.sorted(), words().sorted())
        // The tiles take a drag where they stand now.
        val now = words()
        finger(places().first().center, places()[1].center + Offset(20f, 0f))
        assertEquals(listOf(now[1], now[0]) + now.drop(2), words())
    }

    private fun turn(controller: ActivityController<OuiLearnActivity>, size: String) {
        RuntimeEnvironment.setQualifiers("+$size")
        val _ = controller.configurationChange(Configuration(app.resources.configuration))
        compose.waitForIdle()
    }

    private fun root() = compose.onAllNodes(isRoot()).onFirst()

    private fun finger(from: Offset, to: Offset, lift: Boolean = true) {
        root().performTouchInput {
            down(from)
            for (i in 1..10) moveTo(from + (to - from) * (i / 10f), delayMillis = 16)
            if (lift) up()
        }
        compose.waitForIdle()
    }

    private fun sentence() = compose.onAllNodes(inSentence).fetchSemanticsNodes().sortedBy { it.config[SemanticsProperties.StateDescription].substringBefore(" ").toInt() }

    private fun words(): List<String> = sentence().map { node -> node.config[SemanticsProperties.Text].joinToString("") { it.text } }

    private fun places(): List<Rect> = sentence().map { it.boundsInRoot }

    /** A question on the order of pronouns, with three words of its sentence chosen. */
    private fun inSentence(test: (ActivityController<OuiLearnActivity>) -> Unit) {
        runBlocking {
            withTimeout(120_000) { app.container.deckReady.first { it } }
            app.container.settings.update { it.copy(onboarded = true, tutorialSeen = true, movedSeen = true, animations = false, firstDays = false) }
        }
        app.container.smallWordsSetup.choose(SmallWordsPractice(setOf(WordGroup.Order), endless = true))
        Robolectric.buildActivity(OuiLearnActivity::class.java, Intent(Intent.ACTION_MAIN).setClass(app, OuiLearnActivity::class.java)).use { controller ->
            val _ = controller.setup()
            tap("Learn")
            // Learn opens on the section it was left on, also by a test before this one.
            tap("Practice")
            tap("Small words")
            tap("Start")
            compose.waitUntil(60_000) { shows(startAgain) }
            repeat(3) {
                pick()
                assertEquals(it + 1, words().size)
            }
            test(controller)
        }
    }

    /** A tap on the first tile left to pick, which stands over the buttons. */
    private fun pick() {
        val buttons = compose.onAllNodes(startAgain).onFirst().fetchSemanticsNode().boundsInRoot.top
        val tile = compose.onAllNodes(hasClickAction() and isEnabled() and SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and !inSentence).fetchSemanticsNodes()
            .first { it.boundsInRoot.bottom <= buttons && it.boundsInRoot.top > buttons / 4 }
        finger(tile.boundsInRoot.center, tile.boundsInRoot.center)
    }

    private fun shows(what: SemanticsMatcher) = compose.onAllNodes(what).fetchSemanticsNodes().isNotEmpty()

    private fun tap(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        compose.waitUntil(60_000) { shows(button) }
        compose.onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }
}
