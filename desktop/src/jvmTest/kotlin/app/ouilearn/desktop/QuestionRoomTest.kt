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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.data.SmallWordsPractice
import app.ouilearn.ui.components.AnswerChoice
import app.ouilearn.ui.components.AnswerPanel
import app.ouilearn.ui.components.QuestionPage
import app.ouilearn.ui.smallwords.SmallWordsDrillScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** What a question of a trainer or a lesson shows of itself, where the room is short. */
@OptIn(ExperimentalTestApi::class)
class QuestionRoomTest : RoundTests() {
    private fun DesktopComposeUiTest.top(text: String) = onAllNodes(hasText(text)).onFirst().fetchSemanticsNode().let { it.positionInRoot.y to it.size.height }

    /** The place on the page was once kept from one question to the next, which hid what the next one asked. */
    @Test
    fun aQuestionOpensAtItsTop() {
        var asked by mutableIntStateOf(1)
        play({ Question(asked, answered = false) }, width = 320, height = 420) {
            val before = top("Question 1")
            onAllNodes(hasText("Choice 8")).onFirst().performScrollTo()
            waitForIdle()
            assertTrue(top("Question 1").first < before.first)
            asked = 2
            waitForIdle()
            assertEquals(before, top("Question 2"))
        }
    }

    /** It stood in the fade over the verdict, half gone. */
    @Test
    fun theRightAnswerStandsClearOfTheFade() {
        var answered by mutableStateOf(false)
        play({ Question(1, answered, right = 5) }, width = 320, height = 560) {
            answered = true
            waitForIdle()
            val (top, height) = top("Choice 5")
            val page = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes().maxBy { it.size.height }.boundsInRoot
            assertTrue(top >= page.top && top + height + 39f <= page.bottom, "the answer is at $top with $height, in $page")
        }
    }

    /** The keyboard of a phone covered Check, and what is said of a word that doesn't count. */
    @OptIn(InternalComposeUiApi::class)
    @Test
    fun smallWordsStandsOverTheKeyboard() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.B2) } }
        container.smallWordsSetup.choose(SmallWordsPractice(setOf(WordGroup.CountriesIn), typing = true))
        val keyboard = object : PlatformWindowInsets {
            override val ime get() = PlatformInsets(0, 0, 0, 300)
        }
        play({
            CompositionLocalProvider(LocalPlatformWindowInsets provides keyboard) { SmallWordsDrillScreen(null, false, onBack = {}, onOpenEntry = {}, onOpenLink = {}) }
        }, width = 360, height = 740) {
            waitUntil(timeoutMillis = 60_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            val page = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes().maxBy { it.size.height }.boundsInRoot
            assertTrue(page.bottom <= 440f, "the page is at $page")
        }
    }

    @Composable
    private fun Question(number: Int, answered: Boolean, right: Int = 0) = QuestionPage(
        key = number,
        answered = answered,
        onNext = {},
        feedback = { if (answered) AnswerPanel(good = true, title = "Right", onNext = {}) { Box(Modifier.height(60.dp)) } },
        ask = { Text("Question $number") },
    ) {
        for (i in 1..8) AnswerChoice("Choice $i", i - 1, answered, right = answered && i == right, wrong = false) {}
    }
}
