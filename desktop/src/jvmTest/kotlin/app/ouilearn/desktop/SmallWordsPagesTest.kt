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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.places.Place
import app.ouilearn.core.places.PlaceQuestion
import app.ouilearn.core.places.PlaceSentence
import app.ouilearn.core.places.PlaceTrainer
import app.ouilearn.core.places.PlaceWord
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.smallwords.SmallWordQuestion
import app.ouilearn.core.smallwords.WordChoice
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.data.SmallWordsPractice
import app.ouilearn.data.Trainer
import app.ouilearn.data.TrainerResult
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.KeyHandlers
import app.ouilearn.ui.components.LocalKeyHandlers
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PageKeys
import app.ouilearn.ui.components.TapWords
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.smallwords.SmallWordsDrillScreen
import app.ouilearn.ui.smallwords.SmallWordsScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Small words: its page, and a round as a learner answers it. */
@OptIn(ExperimentalTestApi::class)
class SmallWordsPagesTest : RoundTests() {
    private val questions: Map<String, PlaceQuestion> by lazy {
        val places: List<Place> = runBlocking { container.content.places().places }
        PlaceSentence.entries.flatMap { sentence -> places.map { PlaceQuestion(it, sentence) } }.associateBy { plain("${it.sentence.french} … ${it.place.name}.") }
    }

    private fun DesktopComposeUiTest.asked(): PlaceQuestion {
        waitUntil(timeoutMillis = 60_000) { texts().any { it in questions } }
        return questions.getValue(texts().first { it in questions })
    }

    private fun DesktopComposeUiTest.choices(): List<String> = onAllNodes(hasClickAction()).fetchSemanticsNodes()
        .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }.filter { text -> PlaceWord.entries.any { it.text == text } }

    @Test
    fun aRoundWithAMissThatComesBack() {
        container.smallWordsSetup.choose(SmallWordsPractice(setOf(WordGroup.CountriesIn)))
        play({ CompositionLocalProvider(LocalOpenNotes provides OpenNotes(container)) { Drill(null) } }) {
            val first = asked()
            assertEquals(listOf("en", "au", "aux", "à", "à la"), choices())
            assertTrue(shows("1 of 10"))
            press(PlaceTrainer.words(true).first { !first.accepts(it) }.text)
            waitForIdle()
            assertTrue(shows("Not quite") && shows("This one comes back later.") && shows("See the rule"), "${texts()}")
            assertTrue(plain(first.sentence()) in texts())
            // Turning the phone keeps the answer and the round.
            leaveAndComeBack()
            waitUntil(timeoutMillis = 30_000) { shows("Next") }
            press("Next")
            waitForIdle()
            for (place in 2..11) {
                assertTrue(shows("$place of 11"), "${texts()}")
                val question = asked()
                assertEquals(place == 5, question.place == first.place)
                press(question.answer.text)
                waitForIdle()
                assertTrue(shows("Right"), "${texts()}")
                press("Next")
                waitForIdle()
            }
            assertTrue(shows("9 out of 10"), "${texts()}")
            assertEquals(9, container.activityProgress.totals.value.smallWordsRight)
            val result = runBlocking { withTimeout(10_000) { container.settings.settings.first { Trainer.SmallWords in it.trainerResults } } }.trainerResults[Trainer.SmallWords]
            assertEquals(9 to 10, result?.let { it.right to it.asked })
            // With the button of the rule beside them, the two lines on the answer once ran into the reason above.
            val lines = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes()
            val answered = lines.first { node -> node.config[SemanticsProperties.Text].any { it.text.startsWith("You answered:") } }
            assertTrue(lines.none { it.id != answered.id && it.boundsInRoot.overlaps(answered.boundsInRoot) }, "${texts()}")
            // What was missed can be kept in My notes.
            onNodeWithContentDescription("Keep in My notes").performClick()
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithContentDescription("Take out of My notes").fetchSemanticsNodes().isNotEmpty() }
            press("Practise what you missed")
            waitUntil(timeoutMillis = 30_000) { shows("1 of 1") }
            assertEquals(first.place, asked().place)
        }
    }

    /** The five words have the keys 1 to 5, and Enter goes on. */
    @Test
    fun theKeyboardAnswers() = play({ WithKeys { Drill("countries-from", endless = true) } }) {
        repeat(12) { round ->
            val question = asked()
            val key = PlaceTrainer.words(false).indexOf(question.answer)
            onNodeWithTag("root").requestFocus()
            onRoot().performKeyInput { pressKey(listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five)[key]) }
            waitForIdle()
            assertTrue(shows("Right"), "$round ${question.answer} ${texts()}")
            onNodeWithTag("root").requestFocus()
            onRoot().performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(round + 1, container.activityProgress.totals.value.smallWordsRight)
        }
    }

    /** The questions of [words] by how they read on the page. */
    private fun written(words: String): Map<String, SmallWordQuestion> = runBlocking {
        WordChoice.parse(words).flatMap { container.content.smallWords().pool(it, Level.C2) }
            .associateBy { plain(if (it is SmallWordQuestion.Gap) it.text.replace(Lessons.GAP, "…") else (it as SmallWordQuestion.ToOrder).row.en) }
    }

    private fun DesktopComposeUiTest.type(text: String) {
        waitUntil(timeoutMillis = 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction()).performTextReplacement(text)
        press("Check")
        waitForIdle()
    }

    @Test
    fun fromB1TheWordIsTyped() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.B1) } }
        val asked = written("lequel")
        play({ Drill("lequel") }) {
            waitUntil(timeoutMillis = 60_000) { texts().any { it in asked } }
            val question = asked.getValue(texts().first { it in asked }) as SmallWordQuestion.Gap
            // Another word is not called wrong: the page says which ones it asks about.
            type("bonjour")
            assertTrue(texts().any { it.startsWith("The answer is one of these:") } && !shows("Not quite"), "${texts()}")
            type(question.answer.uppercase())
            assertTrue(shows("Right"), "${texts()}")
            assertEquals(1, container.activityProgress.totals.value.smallWordsRight)
            press("Next")
            waitForIdle()
            press("Pick from a list instead")
            waitForIdle()
            assertTrue(shows("Type the answers instead") && onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty(), "${texts()}")
        }
    }

    /** « Est en retard » is one phrase to tap, and one stop for the keyboard, also where only « en » stands out. */
    @Test
    fun aWordPartlyInColourIsOneLink() {
        val sentence = buildAnnotatedString {
            append("Il est ")
            withStyle(SpanStyle(Color.Red)) { append("en") }
            append(" retard.")
        }
        play({ TapWords({}, {}, {}) { FrenchText(sentence, TextStyle.Default, answered = true) } }) {
            var links = emptyList<String>()
            var drawn = AnnotatedString("")
            waitUntil(timeoutMillis = 60_000) {
                val layouts = ArrayList<TextLayoutResult>()
                onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)).fetchSemanticsNodes()
                    .forEach { it.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) }
                drawn = layouts.firstOrNull()?.layoutInput?.text ?: drawn
                links = layouts.map { it.layoutInput.text }.flatMap { text -> text.getLinkAnnotations(0, text.length).map { text.substring(it.start, it.end) } }
                links.isNotEmpty()
            }
            assertEquals(listOf("Il", "est en retard"), links)
            // The colour of « en » has to win over the style of the link, and its neighbours keep that of the text.
            fun colourAt(at: Int) = drawn.spanStyles.lastOrNull { at in it.start until it.end && it.item.color.isSpecified }?.item?.color
            assertEquals(Color.Red, colourAt(drawn.text.indexOf("en")))
            assertNull(colourAt(drawn.text.indexOf("est")))
        }
    }

    @Test
    fun severalRoundsAskEachQuestionOnce() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.C1) } }
        val questions = written("lequel")
        val asked = ArrayList<String>()
        play({ Drill("lequel") }) {
            repeat(3) {
                repeat(10) {
                    waitUntil(timeoutMillis = 60_000) { texts().any { it in questions } }
                    val text = texts().first { it in questions }
                    asked += text
                    type((questions.getValue(text) as SmallWordQuestion.Gap).answer)
                    press("Next")
                    waitForIdle()
                }
                press("Another round")
                waitForIdle()
            }
        }
        assertEquals(30, asked.toSet().size)
    }

    /** The round of what was missed stands between two whole rounds, and the second still asks other questions than the first. */
    @Test
    fun theQuestionsBeforeAMissedOneAreKeptToo() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.C1) } }
        val questions = written("lequel")
        play({ Drill("lequel") }) {
            fun answer(right: Boolean = true): String {
                waitUntil(timeoutMillis = 60_000) { texts().any { it in questions } }
                val text = texts().first { it in questions }
                val question = questions.getValue(text) as SmallWordQuestion.Gap
                type(if (right) question.answer else question.choices.first { question.check(it) == DrillResult.Wrong })
                press("Next")
                waitForIdle()
                return text
            }
            val first = listOf(answer(right = false)) + List(10) { answer() }
            assertEquals(10, first.toSet().size)
            press("Practise what you missed")
            waitForIdle()
            assertEquals(first.first(), answer())
            press("Another round")
            waitForIdle()
            assertEquals(emptySet(), List(10) { answer() }.toSet() intersect first.toSet())
        }
    }

    @Test
    fun belowB1ItIsPicked() = play({ Drill("quel") }) {
        waitUntil(timeoutMillis = 60_000) { shows("quelle") }
        assertTrue(onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty())
        press("Type the answers instead")
        waitUntil(timeoutMillis = 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun pronounsAreTappedInOrder() {
        val asked = written("order")
        play({ Drill("order/command") }) {
            waitUntil(timeoutMillis = 60_000) { texts().any { it in asked } }
            val question = asked.getValue(texts().first { it in asked }) as SmallWordQuestion.ToOrder
            assertTrue(question.row.reason.startsWith("order:command"), question.row.reason)
            // The tiles left to pick are under the sentence, so the next hyphen is the last one on the page.
            Lessons.tiles(question.exercise).forEach { tile ->
                if (tile == "-") onAllNodesWithContentDescription("hyphen").onLast().performClick() else press(tile)
                waitForIdle()
            }
            press("Check")
            waitForIdle()
            assertTrue(shows("Right"), "${texts()}")
            val why = runBlocking { container.content.smallWords() }.reason(question.row)
            assertTrue(plain(why?.en.orEmpty()) in texts(), "${texts()}")
        }
    }

    @Test
    fun thePageStartsOneGroupOrTheTickedOnes() {
        val started = ArrayList<Pair<String?, Boolean>>()
        runBlocking { container.settings.update { it.copy(startLevel = Level.A1) } }
        play({ SmallWordsScreen(onBack = {}, onPractise = { words, endless -> started += words to endless }, onOpenLink = {}) }, height = 4000) {
            waitUntil(timeoutMillis = 60_000) { texts().any { it.replace('\u00A0', ' ') == "En or au · Du or de · Me, te, se · Ce, cet, cette" } && shows("Recommended\u00A0for\u00A0A1") }
            press("All 16")
            waitForIdle()
            press("Lequel")
            assertEquals("lequel" to false, started.single())
            // One group is for once, and the card keeps its own.
            assertEquals(null, container.smallWordsSetup.practice.value)
            press("Change")
            waitForIdle()
            press("Tick all the groups")
            waitForIdle()
            assertEquals(WordGroup.entries.toSet(), container.smallWordsSetup.practice.value?.groups)
            press("Use the groups recommended for A1")
            waitForIdle()
            listOf("Du or de", "Me, te, se", "Ce, cet, cette", "En or au").forEach { press(it); waitForIdle() }
            // The last one stays ticked.
            assertEquals(setOf(WordGroup.CountriesIn), container.smallWordsSetup.practice.value?.groups)
            press("Keep going")
            waitForIdle()
            press("Start practising")
            assertEquals(null to true, started.last())
            assertEquals(SmallWordsPractice(setOf(WordGroup.CountriesIn), endless = true), container.smallWordsSetup.practice.value)
        }
    }

    @Test
    fun aWideWindowHasEveryGroupAndItsRuleBesideIt() {
        val started = ArrayList<String?>()
        play({ CompositionLocalProvider(LocalWideLayout provides true) { SmallWordsScreen(onBack = {}, onPractise = { words, _ -> started += words }, onOpenLink = {}) } }, width = 1440, height = 900) {
            waitUntil(timeoutMillis = 60_000) { shows("Ce qui or ce que") }
            assertTrue(!shows("All 16") && !shows("How each one works"), "${texts()}")
            onNodeWithContentDescription("How Quel, quelle works").performClick()
            waitUntil(timeoutMillis = 30_000) { shows("quelles villes") }
            press("Practise these words")
            waitForIdle()
            assertEquals(listOf<String?>("quel"), started)
            assertTrue(!shows("quelles villes"), "${texts()}")
        }
    }

    @Test
    fun theCardShowsHowItsLastRoundWent() {
        runBlocking { container.settings.update { it.copy(trainerResults = mapOf(Trainer.SmallWords to TrainerResult(7, 10, 20_000))) } }
        play({ SmallWordsScreen(onBack = {}, onPractise = { _, _ -> }, onOpenLink = {}) }, height = 2400) {
            waitUntil(timeoutMillis = 60_000) { texts().any { "7 out of 10" in it || "7/10" in it || "7 of 10" in it } }
        }
    }

    /** A step for one group is named by it on Today, in the routine and in the next thing to do, and opens its questions. */
    @Test
    fun aStepForOneGroupOpensThatGroup() = withDesktopApp({ pastSetup(it).copy(firstDays = false, startLevel = Level.A2, routine = Routine(items = listOf(RoutineItem(RoutineKind.SmallWords, 10, of = "y-en")))) }) { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            val step = hasText("Small words: Y or en") and hasClickAction()
            waitUntil("the step in the routine", 30_000) { onAllNodes(step).fetchSemanticsNodes().isNotEmpty() }
            waitUntil("the group in what comes next", 30_000) { onAllNodes(hasText("Y or en · 10 right answers", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            onNode(step).performSemanticsAction(SemanticsActions.OnClick)
            waitUntil("its questions", 30_000) { onAllNodes(hasText("1 of 10", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    /** The keys as the app hands them to a page. Its root has the focus while nothing else does. */
    @Composable
    private fun WithKeys(page: @Composable () -> Unit) {
        val keys = remember { KeyHandlers() }
        val pageKeys = remember { PageKeys() }
        val scope = rememberCoroutineScope()
        CompositionLocalProvider(LocalPageKeys provides pageKeys, LocalKeyHandlers provides keys) {
            Box(pageKeys.modifier.onPreviewKeyEvent { keys.handle(it) || pageKeys.handle(it, scope, false) }.testTag("root").focusable()) { page() }
        }
    }

    @Composable
    private fun Drill(words: String?, endless: Boolean = false) = SmallWordsDrillScreen(words, endless, onBack = {}, onOpenEntry = {}, onOpenLink = {})
}
