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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.mistakes.Drill
import app.ouilearn.core.phrases.PhraseExercise
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.text.Punctuation
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.gender.GenderDrillScreen
import app.ouilearn.ui.mistakes.DrillScreen
import app.ouilearn.ui.phrases.PhraseScreen
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.reading.ReadingScreen
import app.ouilearn.ui.theme.OuiLearnTheme
import java.nio.file.Files
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout

/** Whole rounds of Le or la, Common mistakes, and phrases, and the pages of a long text, on their screens, as a learner presses the buttons. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class PracticeRoundsTest {
    private val before = Locale.getDefault()
    private val container = DesktopContainer(Files.createTempDirectory("ouilearn").toFile(), "test")

    /** False while the page is away, as in a rotation: what it saved is all it comes back with. */
    private var open by mutableStateOf(true)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        Locale.setDefault(Locale.UK)
        container.start()
        runBlocking {
            withTimeout(180_000) { container.deckReady.first { it } }
            container.settings.update { it.copy(onboarded = true, tutorialSeen = true, animations = false, soundEffects = false) }
        }
    }

    @AfterTest
    fun tearDown() {
        // The database stays open: an end page can still be reading from it, and closing it then crashes the test process.
        container.speaker.stop()
        Locale.setDefault(before)
        Dispatchers.resetMain()
    }

    private fun play(page: @Composable () -> Unit, width: Int = 400, test: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = width, height = 1000) {
        val settings = runBlocking { container.settings.current() }
        setContent {
            CompositionLocalProvider(LocalAppServices provides container) {
                OuiLearnTheme(settings) {
                    val kept = rememberSaveableStateHolder()
                    if (open) kept.SaveableStateProvider("page") { page() }
                }
            }
        }
        test()
    }

    private fun DesktopComposeUiTest.leaveAndComeBack(meanwhile: suspend () -> Unit = {}) {
        open = false
        waitForIdle()
        runBlocking { meanwhile() }
        open = true
        waitForIdle()
    }

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.press(text: String) {
        val shown = SemanticsMatcher("shows $text") { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { plain(it.text) == plain(text) }
        }
        onAllNodes(shown and hasClickAction()).onFirst().performClick()
    }

    /** A text from the decks and the same text on a page, in one form: pages have typographic quotes and their own spaces. */
    private fun plain(text: String) =
        Punctuation.typographic(text).filter { it.category != CharCategory.FORMAT }.replace(Regex("[\\u00A0\\u202F]"), " ").replace(" / ", "/")

    /** Every text on the page. */
    private fun DesktopComposeUiTest.texts(): List<String> =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true).fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { plain(it.text) }

    @Test
    fun aMissedNounComesBackAfterThreeOthersAndTheEndPageListsIt() {
        val genders = runBlocking {
            val file = container.content.genderFile()
            val questions = container.deck.trainers.genderWords(container.settings.current()) + GenderTrainer.specials(file, english = true)
            questions.groupBy({ plain(it.term) }, { it })
        }
        play({ GenderDrillScreen(onBack = {}, infinite = false) }) {
            waitUntil(timeoutMillis = 60_000) { shows("1 of 20") }
            val asked = ArrayList<String>()
            val missed = ArrayList<String>()
            var right = 0
            while (!shows("Another round")) {
                val place = asked.size + 1
                assertTrue(shows("$place of ${20 + missed.size}"), "question $place after ${missed.size} misses")
                val on = texts()
                val term = on.first { it in genders }
                // A noun with two genders is asked with one of its meanings, which can be spelled like the noun.
                val question = genders.getValue(term).let { all -> all.firstOrNull { plain(it.meaning) in on - term } ?: all.first() }
                val again = question.id in asked
                // The first, the second, and the last word of the round are missed, and one again when it is back.
                val wrong = place in listOf(1, 2, 22) || (again && missed.first() == question.id)
                val masculine = (question.gender == NounGender.Masculine) != wrong
                press(if (masculine) "Masculine" else "Feminine")
                waitForIdle()
                assertTrue(shows(if (wrong) "Not quite" else "Right"), "$place $term ${texts()}")
                assertEquals(wrong && !again, shows("This one will come back later in the round."))
                if (!again && wrong) missed += question.id
                if (!again && !wrong) right++
                asked += question.id
                // Turning the phone keeps the answer and the round.
                if (place == 2 || place == 5) {
                    leaveAndComeBack()
                    waitUntil(timeoutMillis = 30_000) { shows("Next") }
                    assertTrue(shows("$place of ${20 + missed.size}"))
                }
                press("Next")
                waitForIdle()
            }
            assertEquals(23, asked.size)
            assertEquals(20, asked.toSet().size)
            // Each comes back after three others, or at the end when fewer are left.
            assertEquals(asked[0], asked[4])
            assertEquals(asked[1], asked[5])
            assertEquals(asked[21], asked[22])
            assertEquals(listOf(asked[0], asked[1], asked[21]), missed)
            assertTrue(shows("$right out of 20"))
            assertEquals(17, right)
            assertEquals(17, container.activityProgress.totals.value.genderRight)
            assertTrue(shows("To look at again"))
            press("Another round")
            waitUntil(timeoutMillis = 30_000) { shows("1 of 20") }
        }
    }

    @Test
    fun anEndingsRoundScoresFirstTriesAndNothingComesBack() {
        val endings = runBlocking { container.content.genderFile().endings }.associateBy { "-${it.ending}" }
        play({ GenderDrillScreen(onBack = {}, infinite = false, endingsMode = true) }) {
            waitUntil(timeoutMillis = 60_000) { shows("1 of ${endings.size}") }
            val asked = ArrayList<String>()
            while (!shows("Another round")) {
                assertTrue(shows("${asked.size + 1} of ${endings.size}"))
                val ending = texts().first { it in endings }
                // The first and the last are missed.
                val wrong = asked.size == 0 || asked.size == endings.size - 1
                press(if ((endings.getValue(ending).gender == NounGender.Masculine) != wrong) "Masculine" else "Feminine")
                waitForIdle()
                assertTrue(shows(if (wrong) "Not quite" else "Right"), ending)
                asked += ending
                press("Next")
                waitForIdle()
            }
            assertEquals(endings.keys, asked.toSet())
            assertEquals(endings.size, asked.size)
            assertTrue(shows("${endings.size - 2} out of ${endings.size}"))
            assertTrue(shows(asked.first()))
            assertTrue(shows(asked.last()))
            press("Another round")
            waitForIdle()
            assertTrue(shows("1 of ${endings.size}"))
        }
    }

    @Test
    fun theContentsOfALongTextOpenEveryPageAgain() = play({
        CompositionLocalProvider(LocalWideLayout provides true) { ReadingScreen("la-parure", {}, {}, {}, {}) }
    }, width = 1280) {
        waitUntil(timeoutMillis = 60_000) { shows("Page 1 of 5") }
        for ((part, page) in listOf("2. L’invitation" to 2, "1. Mathilde" to 1, "3. Le bal" to 3, "1. Mathilde" to 1)) {
            press(part)
            waitForIdle()
            assertTrue(shows("Page $page of 5"), "$part opens page $page")
        }
    }

    @Test
    fun endlessPracticeStartsANewRoundByItself() = play({ GenderDrillScreen(onBack = {}, infinite = true, endingsMode = true) }) {
        val size = runBlocking { container.content.genderFile().endings.size }
        waitUntil(timeoutMillis = 60_000) { shows("Masculine") }
        val asked = ArrayList<String>()
        repeat(size + 3) {
            asked += texts().first { it.startsWith("-") }
            press("Masculine")
            waitForIdle()
            press("Next")
            waitForIdle()
        }
        assertEquals(size, asked.take(size).toSet().size)
        assertTrue(texts().any { it.contains("${size + 3}") }, "${texts()}")
    }

    @Test
    fun aMistakesRoundScoresFirstTriesAndCountsAsRightWhatTheLearnerSaysWas() {
        val mistakes = runBlocking { container.content.mistakes().mistakes }
        val mistake = mistakes.first { m -> m.drills.size >= 3 && m.drills.count { !it.isChoice } >= 1 && m.drills.map { it.prompt }.toSet().size == m.drills.size }
        val byPrompt = mistake.drills.associateBy { plain(it.prompt) }
        play({ DrillScreen(mistake.id, onBack = {}, onOpenMistake = {}) }) {
            val size = mistake.drills.size
            waitUntil(timeoutMillis = 60_000) { shows("1 of $size") }
            var overruled = false
            var choiceMissed = false
            val missed = ArrayList<Drill>()
            for (place in 1..size) {
                assertTrue(shows("$place of $size"))
                val on = texts()
                val drill = byPrompt.getValue(on.first { it in byPrompt })
                if (drill.isChoice) {
                    val wrong = !choiceMissed
                    choiceMissed = true
                    press(if (wrong) drill.choices.first { it != drill.answer } else drill.answer)
                    if (wrong) missed += drill
                } else {
                    onAllNodes(hasSetTextAction()).onFirst().performTextInput(if (overruled) drill.answer else "zzz")
                    onAllNodes(hasSetTextAction()).onFirst().performImeAction()
                    waitForIdle()
                    if (!overruled) {
                        overruled = true
                        assertTrue(shows("Not quite"))
                        press("Count it as right")
                    }
                }
                waitForIdle()
                assertTrue(shows(if (drill in missed) "Not quite" else "Right"))
                if (place == 1) {
                    leaveAndComeBack()
                    waitUntil(timeoutMillis = 30_000) { shows("Next") }
                    assertTrue(shows("1 of $size"))
                }
                press("Next")
                waitForIdle()
            }
            assertTrue(shows("${size - missed.size} out of $size"))
            assertEquals(missed.isNotEmpty(), shows("To look at again"))
            assertEquals(1, container.activityProgress.totals.value.mistakeDrills)
        }
    }

    @Test
    fun aMissedPhraseComesBackAtTheEndOfTheRound() {
        val kind = PhraseKind.Expressions
        val items = runBlocking {
            container.phraseSetup.update(kind) { it.copy(exercises = setOf(PhraseExercise.Meaning), exercisesPicked = true) }
            container.deck.trainers.phraseItems(kind, container.settings.current().region)
        }
        play({ PhraseScreen(kind, onBack = {}) }) {
            waitUntil(timeoutMillis = 60_000) { onAllNodes(hasText("Start practising") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            press("Start practising")
            waitUntil(timeoutMillis = 10_000) { texts().any { it.startsWith("1 of ") } }
            val size = texts().firstNotNullOf { Regex("1 of (\\d+)").matchEntire(it) }.groupValues[1].toInt()
            val asked = ArrayList<String>()
            val missed = ArrayList<String>()
            while (!shows("Another round")) {
                assertTrue(shows("${asked.size + 1} of ${size + missed.size}"))
                val on = texts()
                val item = items.first { item -> plain(item.term) in on && plain(item.meaning) in on - plain(item.term) }
                val again = asked.size >= size
                // The first two are missed, and the first is missed again when it comes back.
                val wrong = asked.size in listOf(0, 1, size)
                val choice = if (wrong) items.first { plain(it.meaning) in on && it.meaning != item.meaning }.meaning else item.meaning
                press(choice)
                waitForIdle()
                assertEquals(wrong && !again, shows("This one comes back at the end of the round."), item.term)
                if (wrong && !again) missed += item.term
                asked += item.term
                press(if (asked.size == size + missed.size) "See results" else "Next")
                waitForIdle()
            }
            assertEquals(missed, asked.drop(size))
            assertEquals(size, asked.take(size).toSet().size)
            assertTrue(shows("${size - 2} of $size right first time"))
            assertTrue(missed.all { plain(it) in texts() })
        }
    }

    @Test
    fun aNounRoundIsTheSameAfterANewCardAndStartsAgainAtOtherLevels() {
        val terms = runBlocking {
            val file = container.content.genderFile()
            (container.deck.trainers.genderWords(container.settings.current()) + GenderTrainer.specials(file, english = true)).map { plain(it.term) }.toSet()
        }
        play({ GenderDrillScreen(onBack = {}, infinite = false) }) {
            waitUntil(timeoutMillis = 60_000) { shows("1 of 20") }
            press("Masculine")
            waitForIdle()
            press("Next")
            waitForIdle()
            val noun = texts().first { it in terms }
            press("Masculine")
            waitForIdle()
            leaveAndComeBack {
                container.deck.own.save(
                    Entry(id = "", type = EntryType.Word, term = "ornithorynque", en = listOf("platypus"), level = Level.A1, gender = Gender.Masculine, pos = "nom"),
                )
            }
            waitUntil(timeoutMillis = 30_000) { shows("Next") }
            assertEquals(noun, texts().first { it in terms })
            // Most of the round's nouns aren't asked at this level, so what is left is a round of its own.
            leaveAndComeBack { container.settings.update { it.copy(levels = setOf(Level.C2)) } }
            waitUntil(timeoutMillis = 30_000) { shows("Masculine") }
            assertTrue(texts().any { Regex("1 of \\d+").matches(it) }, "${texts()}")
            assertTrue(!shows("Next"), "${texts()}")
        }
    }
}
