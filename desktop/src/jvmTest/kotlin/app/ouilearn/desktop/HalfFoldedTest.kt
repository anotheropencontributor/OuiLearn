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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level
import app.ouilearn.data.AnswerMode
import app.ouilearn.data.Choosing
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDirections
import app.ouilearn.ui.components.EndChoices
import app.ouilearn.ui.components.EndPage
import app.ouilearn.ui.components.EndTitle
import app.ouilearn.ui.components.Fold
import app.ouilearn.ui.components.FoldHalves
import app.ouilearn.ui.components.FrenchAccentBar
import app.ouilearn.ui.components.Hinge
import app.ouilearn.ui.components.LocalFold
import app.ouilearn.ui.components.LocalHinge
import app.ouilearn.ui.components.LocalPagePlace
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PagePlace
import app.ouilearn.ui.components.QuestionPage
import app.ouilearn.ui.components.ReviewItem
import app.ouilearn.ui.components.ReviewList
import app.ouilearn.ui.components.isPage
import app.ouilearn.ui.conjugation.ConjugationScreen
import app.ouilearn.ui.gender.GenderDrillScreen
import app.ouilearn.ui.gender.GenderScreen
import app.ouilearn.ui.reading.ReadingScreen
import app.ouilearn.ui.study.StudyScreen
import app.ouilearn.ui.theme.OuiLearnTheme
import app.ouilearn.ui.triage.TriageScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The pages that split at the fold of a phone standing half open, and what they keep as it is folded and opened. */
@OptIn(ExperimentalTestApi::class)
class HalfFoldedTest : RoundTests() {
    private var fold by mutableStateOf<Fold?>(null)

    private fun folded(width: Int, page: @Composable () -> Unit, test: DesktopComposeUiTest.() -> Unit) =
        play({ CompositionLocalProvider(LocalFold provides fold, content = page) }, width, test = test)

    private fun DesktopComposeUiTest.fold(to: Fold?) {
        fold = to
        waitForIdle()
    }

    private fun DesktopComposeUiTest.placeOf(matcher: SemanticsMatcher) = onAllNodes(matcher).onFirst().fetchSemanticsNode().boundsInRoot

    /** A word not met yet is asked from French to English first, unless the learner only studies the other way. */
    private fun englishFirst() = runBlocking { container.settings.update { it.copy(directions = StudyDirections.EnglishToFrench) } }

    private fun button(text: String) = hasText(text) and hasClickAction()

    @Test
    fun aCardAsksAboveTheFoldAndAnswersBelowIt() {
        englishFirst()
        folded(400, { StudyScreen(topic = null, words = "lx-lancer-verb", onClose = {}, onOpenEntry = {}) }) {
            fold(ACROSS)
            waitUntil(timeoutMillis = 60_000) { shows("Show answer") }
            val question = hasText("to throw", substring = true)
            assertTrue(placeOf(question).bottom < 450f, "${texts()}")
            assertTrue(placeOf(button("Show answer")).top > 450f)
            press("Show answer")
            waitForIdle()
            for (way in listOf(ACROSS, null, DOWN, ACROSS)) {
                fold(way)
                assertTrue(shows("Synonyms"), "the answer closed at $way")
            }
            // Clear of the edge of its panel, which starts at the fold.
            val answer = placeOf(hasText("lancer") and hasClickAction().not()).top
            assertTrue(answer >= 450f + 24f, "$answer")
            assertTrue(placeOf(question).bottom < 450f)
            assertTrue(placeOf(hasContentDescription("Good", substring = true) and hasClickAction()).top > 450f)
        }
    }

    @Test
    fun aTypedAnswerStaysWithItsCursorAsThePhoneIsFolded() {
        runBlocking { container.settings.update { it.copy(answerMode = AnswerMode.Type, directions = StudyDirections.EnglishToFrench) } }
        folded(400, { StudyScreen(topic = null, words = "lx-lancer-verb", onClose = {}, onOpenEntry = {}) }) {
            fold(ACROSS)
            waitUntil(timeoutMillis = 60_000) { shows("Check") }
            waitForIdle()
            assertEquals("", onNode(hasSetTextAction() and isFocused()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text, "a card that opens as the phone stands half open")
            onNode(hasSetTextAction()).performTextInput("lan")
            for (way in listOf(ACROSS, DOWN, null, ACROSS)) {
                fold(way)
                assertEquals("lan", onNode(hasSetTextAction() and isFocused()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text, "at $way")
            }
            assertTrue(placeOf(hasSetTextAction()).bottom < 450f)
            assertTrue(placeOf(button("Check")).top > 450f)
            onNode(hasSetTextAction()).performTextInput("cer")
            press("Check")
            waitUntil(timeoutMillis = 30_000) { shows("Synonyms") }
            assertFalse(shows("Check"))
        }
    }

    @Test
    fun aQuestionTypedInADrillKeepsItsKeysInReach() {
        container.conjugationSetup.update { it.copy(choosing = Choosing.Off) }
        folded(400, { ConjugationScreen(onBack = {}, verb = "finir") }) {
            fold(ACROSS)
            waitUntil(timeoutMillis = 60_000) { shows("Check") }
            onNode(hasSetTextAction()).performTextInput("fin")
            assertTrue(placeOf(hasSetTextAction()).bottom < 450f)
            assertTrue(placeOf(button("Check")).top > 450f)
            fold(null)
            assertEquals("fin", onNode(hasSetTextAction() and isFocused()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text)
            fold(ACROSS)
            press("Show answer")
            waitForIdle()
            assertFalse(shows("Check"), "the keys stay under the answer")
            assertTrue(placeOf(button("Next")).top > 450f)
            press("Next")
            waitForIdle()
            assertTrue(placeOf(button("Check")).top > 450f)
        }
    }

    /** The field goes from one half to the other as the phone is turned. */
    @Test
    fun aQuestionBeingTypedOutlivesATurnOfAHalfOpenPhone() {
        container.conjugationSetup.update { it.copy(choosing = Choosing.Off) }
        folded(850, { ConjugationScreen(onBack = {}, verb = "finir") }) {
            waitUntil(timeoutMillis = 60_000) { shows("Check") }
            onNode(hasSetTextAction()).performTextInput("fin")
            for (way in listOf(DOWN, ACROSS, DOWN, null, ACROSS, null)) {
                fold(way)
                assertEquals("fin", onNode(hasSetTextAction() and isFocused()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text, "at $way")
            }
        }
    }

    @Test
    fun whatIsOpenedUnderAnAnswerStaysOpenAsThePhoneIsFolded() = folded(850, {
        QuestionPage(1, answered = true, onNext = {}, feedback = {
            var open by rememberSaveable { mutableStateOf(false) }
            Button({ open = true }) { Text(if (open) "Opened" else "Other choices") }
        }, ask = { Text("Which one?") }) { Text("This one") }
    }) {
        press("Other choices")
        for (way in listOf(DOWN, ACROSS, null)) {
            fold(way)
            assertTrue(shows("Opened"), "closed at $way")
        }
    }

    @Test
    fun aQuestionKeepsItsAnswerOnEitherSideOfTheFold() = folded(850, { GenderDrillScreen(onBack = {}, infinite = false) }) {
        fold(DOWN)
        waitUntil(timeoutMillis = 60_000) { shows("Masculine") }
        assertTrue(placeOf(button("Masculine")).left > 425f)
        press("Masculine")
        waitForIdle()
        val said = if (shows("Right")) "Right" else "Not quite"
        for (way in listOf(null, ACROSS, DOWN)) {
            fold(way)
            assertTrue(shows(said) && shows("Next"), "the answer is gone at $way")
        }
        assertTrue(placeOf(button("Next")).left > 425f)
        press("Next")
        waitForIdle()
        assertTrue(shows("2 of 20") || shows("2 of 21"), "${texts()}")
    }

    @Test
    fun aWordOfATextOpensOnTheOtherSideOfTheFold() = folded(850, { ReadingScreen("train-en-retard", {}, {}, {}, {}) }) {
        fold(DOWN)
        val sentences = SemanticsMatcher("has words to look up") { node ->
            node.config.getOrNull(SemanticsActions.CustomActions).orEmpty().any { it.label.startsWith("Meaning of ") }
        }
        waitUntil(timeoutMillis = 60_000) { onAllNodes(sentences).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(placeOf(sentences).right <= 425f)
        val meaning = onAllNodes(sentences).fetchSemanticsNodes().first().config[SemanticsActions.CustomActions].first { it.label.startsWith("Meaning of ") }
        runOnUiThread { meaning.action() }
        val close = hasContentDescription("Close") and hasClickAction()
        waitUntil(timeoutMillis = 30_000) { onAllNodes(close).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(placeOf(close).left > 425f)
        onAllNodes(close).onFirst().performClick()
        waitForIdle()
        assertTrue(onAllNodes(close).fetchSemanticsNodes().isEmpty())
    }

    /** What the page says about itself comes after the choices then, which would be under the edge of the half otherwise. */
    @Test
    fun largeTextLeavesTheChoicesForAnEasierWordInSight() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.B1) } }
        folded(411, { CompositionLocalProvider(LocalDensity provides Density(1f, 1.8f)) { TriageScreen(onClose = {}, onPickWords = {}) } }) {
            fold(ACROSS)
            waitUntil(timeoutMillis = 60_000) { shows("Learn it") }
            for (choice in listOf("Learn it", "Not sure", "I know it", "Don’t show again")) {
                val place = onAllNodes(button(choice)).onFirst().fetchSemanticsNode()
                assertTrue(place.boundsInRoot.top > 450f && place.boundsInRoot.height >= place.size.height, "$choice at ${place.boundsInRoot}")
            }
        }
    }

    /** With bars at one side of the window, the fold isn't in the middle of the page. */
    @Test
    fun twoColumnsMeetAtTheFoldAndAreEvenWithoutOne() = folded(867, { CompositionLocalProvider(LocalWideLayout provides true) { GenderScreen(onBack = {}, onPractise = { _, _ -> }) } }) {
        val left = button("Start")
        val right = hasText("An ending and its exceptions")
        waitUntil(timeoutMillis = 60_000) { shows("Start") && shows("An ending and its exceptions") }
        val flat = placeOf(right)
        assertTrue(flat.left in 433f..475f, "$flat")
        fold(BESIDE_BARS)
        assertTrue(placeOf(right).left >= 491f, "${placeOf(right)}")
        assertTrue(placeOf(left).right <= 460f)
        fold(Fold(across = false, at = 230.dp, whole = 867.dp))
        assertEquals(flat, placeOf(right), "too narrow for a column on the left")
        fold(null)
        assertEquals(flat, placeOf(right))
    }

    /** A short word is drawn larger in its half, and a long one still stays in one piece at the largest text size. */
    @Test
    fun aWordIsLargerInItsHalfAndNeverBroken() {
        fun DesktopComposeUiTest.layout(text: String): TextLayoutResult {
            val found = ArrayList<TextLayoutResult>()
            onAllNodes(hasText(text)).onFirst().fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(found)
            return found.first()
        }
        englishFirst()
        folded(400, { StudyScreen(topic = null, words = "lx-inconditionnellement-adv", onClose = {}, onOpenEntry = {}) }) {
            waitUntil(timeoutMillis = 60_000) { shows("Show answer") }
            val usual = layout("unconditionally").layoutInput.style.fontSize.value
            fold(ACROSS)
            assertTrue(layout("unconditionally").layoutInput.style.fontSize.value > usual)
        }
        folded(400, { CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) { StudyScreen(topic = null, words = "lx-inconditionnellement-adv", onClose = {}, onOpenEntry = {}) } }) {
            waitUntil(timeoutMillis = 60_000) { shows("Show answer") }
            for (way in listOf(null, ACROSS)) {
                fold(way)
                assertEquals(1, layout("unconditionally").lineCount, "at $way")
            }
        }
    }

    /** An answer that fills the gap in its question, as « survivre » does, doesn't make the question smaller. */
    @Test
    fun aMeaningKeepsItsSizeAsItsAnswerOpens() {
        runBlocking { container.settings.update { it.copy(directions = StudyDirections.EnglishToFrench, cardTextScale = 1.3f) } }
        folded(850, { StudyScreen(topic = null, words = "lx-survivre-verb", onClose = {}, onOpenEntry = {}) }) {
            fun size(): Float {
                val found = ArrayList<TextLayoutResult>()
                onAllNodes(hasText("to survive", substring = true)).onFirst().fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(found)
                return found.first().layoutInput.style.fontSize.value
            }
            fold(DOWN)
            waitUntil(timeoutMillis = 60_000) { shows("Show answer") }
            val asked = size()
            press("Show answer")
            waitForIdle()
            assertEquals(asked, size())
        }
    }

    @Test
    fun aWordToSortStandsOnOneHalfAndItsButtonsOnTheOther() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.B1) } }
        folded(850, { TriageScreen(onClose = {}, onPickWords = {}) }) {
            waitUntil(timeoutMillis = 60_000) { shows("Learn it") }
            val listen = hasContentDescription("Listen", substring = true)
            for (way in listOf(DOWN, ACROSS)) {
                fold(way)
                val word = placeOf(listen)
                val choices = listOf("Learn it", "Not sure", "I know it").map { placeOf(button(it)) }
                if (way.across) assertTrue(word.bottom < 450f && choices.all { it.top > 450f }) else assertTrue(word.right < 425f && choices.all { it.left > 425f })
            }
        }
    }

    @Test
    fun withNothingToSortTheButtonIsOffTheFold() = folded(850, { TriageScreen(onClose = {}, onPickWords = {}) }) {
        fold(DOWN)
        waitUntil(timeoutMillis = 60_000) { shows("Done") }
        assertTrue(placeOf(button("Done")).left > 425f)
        fold(ACROSS)
        assertTrue(placeOf(button("Done")).top > 450f)
    }

    /** What to do next has the half under the thumbs, and folding keeps the rows that were opened. */
    @Test
    fun theEndOfARoundSplitsAtTheFold() = folded(850, {
        EndPage(foot = { EndChoices({}, {}, {}) }) {
            EndTitle("4 out of 20", null)
            ReviewList("Look at these again", List(40) { ReviewItem(AnnotatedString("mot $it"), "word $it") })
        }
    }) {
        val words = hasText("word ", substring = true)
        press(texts().first { it.startsWith("Show ") })
        waitForIdle()
        for (way in listOf(DOWN, null, ACROSS, DOWN, null)) {
            fold(way)
            assertEquals(40, onAllNodes(words).fetchSemanticsNodes().size, "at $way")
            if (way == null) continue
            val last = placeOf(button("Done"))
            if (way.across) assertTrue(placeOf(words).bottom < 450f && last.top > 450f) else assertTrue(placeOf(words).right < 425f && last.left > 425f)
        }
    }

    /** On a phone on its side what to do next stands beside the list, and turning the phone keeps the rows that were opened. */
    @Test
    fun theEndOfARoundHasItsButtonsBesideTheListInALowWindow() = runDesktopComposeUiTest(width = 800, height = 800) {
        var size by mutableStateOf(IntSize(360, 780))
        setContent {
            val window = object : WindowInfo {
                override val isWindowFocused = true
                override val containerSize get() = size
            }
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalWindowInfo provides window, LocalWideLayout provides (size.width >= 600)) {
                OuiLearnTheme(Settings()) {
                    Box(Modifier.size(size.width.dp, size.height.dp)) {
                        EndPage(foot = { EndChoices({}, {}, {}) }) {
                            EndTitle("4 out of 20", null)
                            ReviewList("Look at these again", List(40) { ReviewItem(AnnotatedString("mot $it"), "word $it") })
                        }
                    }
                }
            }
        }
        val words = hasText("word ", substring = true)
        press(texts().first { it.startsWith("Show ") })
        for (turned in listOf(IntSize(780, 360), IntSize(360, 780), IntSize(780, 360))) {
            size = turned
            waitForIdle()
            assertEquals(40, onAllNodes(words).fetchSemanticsNodes().size, "at $turned")
            val beside = placeOf(button("Practise what you missed")).left > placeOf(words).right
            assertEquals(turned.width > turned.height, beside, "at $turned")
            assertTrue(placeOf(button("Done")).bottom <= turned.height, "at $turned")
        }
    }

    /** No accent has a row almost to itself, and the rows end where the field above them does. */
    @Test
    fun theAccentsStandInEvenRows() = runDesktopComposeUiTest(width = 900, height = 300) {
        var width by mutableStateOf(365)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                OuiLearnTheme(Settings()) { Box(Modifier.width(width.dp)) { FrenchAccentBar({}, wrap = true) } }
            }
        }
        for ((room, inRow) in mapOf(365 to 7, 560 to 7, 320 to 5, 800 to 13)) {
            width = room
            waitForIdle()
            val keys = onAllNodes(hasClickAction()).fetchSemanticsNodes().map { it.boundsInRoot }
            assertEquals(inRow, keys.count { it.top == keys.first().top }, "in $room")
            assertEquals(room.toFloat(), keys.maxOf { it.right }, 12f, "in $room")
            assertTrue(keys.all { it.width >= 44f }, "in $room")
        }
    }

    @Test
    fun aPageThatIsAViewOfItsOwnSplitsAsFarFromItsTopAsItsFold() = runDesktopComposeUiTest(width = 400, height = 900) {
        setContent {
            val place = remember { PagePlace() }
            CompositionLocalProvider(LocalPagePlace provides place) {
                Box(Modifier.padding(top = 100.dp).fillMaxSize().isPage(place).padding(top = 50.dp)) {
                    FoldHalves(
                        Fold(across = true, at = 400.dp, whole = 800.dp, margin = 20.dp),
                        first = { Box(Modifier.fillMaxSize().testTag("upper")) },
                        second = { Box(Modifier.fillMaxSize().testTag("lower")) },
                    )
                }
            }
        }
        waitForIdle()
        assertEquals(480f, placeOf(hasTestTag("upper")).bottom)
        assertEquals(520f, placeOf(hasTestTag("lower")).top)
    }

    private companion object {
        val ACROSS = Fold(across = true, at = 450.dp, whole = 900.dp)
        val DOWN = Fold(across = false, at = 425.dp, whole = 850.dp)

        /** An iPhone Duo's, which has its bars at the right of the page. */
        val BESIDE_BARS = Fold(across = false, at = 475.5.dp, whole = 867.dp)
    }
}

/** The switch for it, in the whole app. */
@OptIn(ExperimentalTestApi::class)
class FollowFoldTest {
    @Test
    fun onlyAPhoneThatFoldsHasTheSwitchAndItKeepsPagesWhole() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        var hinge by mutableStateOf(Hinge())
        runDesktopComposeUiTest(width = 400, height = 900) {
            setContent { CompositionLocalProvider(LocalHinge provides hinge) { Screens(app, launch = null, onLaunchHandled = {}) } }
            fun click(name: String) {
                val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
                fun shown() = onAllNodes(button).fetchSemanticsNodes().isNotEmpty()
                waitUntil(name, 30_000) {
                    if (!shown()) { val _ = runCatching { onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(button) } }
                    shown()
                }
                val _ = runCatching { onAllNodes(button).onFirst().performScrollTo() }
                onAllNodes(button).onFirst().performClick()
                waitForIdle()
            }
            fun top(name: String) = onAllNodes(hasText(name) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot.top
            val switch = hasText("Follow the fold when half open", substring = true)
            click("Settings")
            click("Appearance")
            waitUntil("Appearance", 30_000) { onAllNodes(hasText("App text size", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            assertTrue(onAllNodes(switch).fetchSemanticsNodes().isEmpty())
            hinge = Hinge(folds = true)
            waitForIdle()
            assertTrue(onAllNodes(switch).fetchSemanticsNodes().isNotEmpty())

            click("Today")
            click("Le or la?")
            click("Start")
            waitUntil("a question", 60_000) { onAllNodes(hasText("Masculine")).fetchSemanticsNodes().isNotEmpty() }
            val flat = top("Masculine")
            hinge = Hinge(folds = true, fold = Fold(across = true, at = 450.dp))
            waitForIdle()
            assertTrue(top("Masculine") > 450f && top("Masculine") != flat)
            runBlocking { app.container.settings.update { it.copy(followFold = false) } }
            waitUntil("the page as on a flat screen", 30_000) { top("Masculine") == flat }
        }
    }
}
