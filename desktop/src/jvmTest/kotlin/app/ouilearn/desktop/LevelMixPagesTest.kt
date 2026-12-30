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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.deck.Level
import app.ouilearn.core.phrases.PhraseExercise
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.data.SmallWordsPractice
import app.ouilearn.data.Trainer
import app.ouilearn.ui.conjugation.ConjugationScreen
import app.ouilearn.ui.gender.GenderDrillScreen
import app.ouilearn.ui.mistakes.DrillScreen
import app.ouilearn.ui.phrases.PhraseScreen
import app.ouilearn.ui.smallwords.SmallWordsDrillScreen
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The questions from the levels beside a B2 learner's, on the page of each trainer. */
@OptIn(ExperimentalTestApi::class)
class LevelMixPagesTest : RoundTests() {
    /** One who has finished their level, so that three in ten are from beside it. */
    @BeforeTest
    fun atB2() = runBlocking {
        container.settings.update { it.copy(startLevel = Level.B2, finishedLevels = setOf(Level.B2)) }
        container.conjugationSetup.update { it.copy(length = 10) }
        container.smallWordsSetup.choose(SmallWordsPractice(setOf(WordGroup.YEn, WordGroup.DuDe)))
    }

    /** What the page says about one question, with the place it had in the round. */
    private class Seen(val place: Int, val mark: String?, val typed: Boolean, val note: String?)

    private val marks = setOf("A little harder · C1", "Easier · B1")
    private val buttons = setOf("Type the answers instead", "Pick from a list instead", "Next", "See results", "Start", "Change")

    private fun DesktopComposeUiTest.start() {
        waitUntil(timeoutMillis = 60_000) { onAllNodes(hasText("Start") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        press("Start")
    }

    /** Asks for the answer or picks the first one, and says what there was. */
    private fun DesktopComposeUiTest.answerOne(): Seen {
        waitUntil(timeoutMillis = 60_000) { place() != null && !shows("Next") && !shows("See results") }
        val on = texts()
        val typed = shows("Show answer")
        if (typed) {
            press("Show answer")
            waitForIdle()
            if (shows("I knew it")) press("I knew it")
        } else {
            val choices = onAllNodes(hasClickAction() and isEnabled()).fetchSemanticsNodes().sortedBy { it.boundsInRoot.top }
                .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }.filter { it !in buttons }
            press(choices.first())
        }
        waitForIdle()
        return Seen(place()!!, on.firstOrNull { it in marks }, typed, texts().firstOrNull { it == "Level C1, above yours." })
    }

    private fun DesktopComposeUiTest.place(): Int? = texts().firstNotNullOfOrNull { Regex("(\\d+) of \\d+").matchEntire(it) }?.groupValues?.get(1)?.toInt()

    private fun DesktopComposeUiTest.next() {
        press(if (shows("See results")) "See results" else "Next")
        waitForIdle()
    }

    private fun DesktopComposeUiTest.wholeRound(): List<Seen> {
        val seen = ArrayList<Seen>()
        do {
            seen += answerOne()
            next()
        } while (!shows("Another round"))
        return seen
    }

    private fun aRound(page: @Composable () -> Unit, starts: Boolean, size: Int, harderTyped: Boolean? = null) = play(page) {
        if (starts) start()
        val first = answerOne()
        assertEquals(null, first.mark, "the first question is of the learner's level")
        // The system closing the app keeps the round and its marks.
        leaveAndComeBack(closed = true)
        waitUntil(timeoutMillis = 60_000) { shows("Next") }
        next()
        val seen = listOf(first) + wholeRound()
        val marked = seen.filter { it.mark != null }
        // Three in ten, rounded either way, and each can come once more after a miss.
        assertTrue(marked.size in size * 3 / 10..(size * 3 + 9) / 10 * 2, "${marked.map { it.mark }} in ${seen.size}")
        assertTrue(marked.any { it.mark!!.startsWith("A little harder") })
        for (one in seen) if (one.note != null) assertTrue(one.mark == "A little harder · C1", "a note on ${one.place}")
        if (harderTyped != null) for (one in marked.filter { it.mark == "A little harder · C1" }) assertEquals(harderTyped, one.typed, "question ${one.place}")
    }

    @Test
    fun smallWords() = aRound({ SmallWordsDrillScreen(null, endless = false, onBack = {}, onOpenEntry = {}, onOpenLink = {}) }, starts = false, size = 10, harderTyped = false)

    @Test
    fun leOrLa() = aRound({ GenderDrillScreen(onBack = {}, infinite = false) }, starts = false, size = 20)

    @Test
    fun commonMistakes() = aRound({ DrillScreen(null, onBack = {}, onOpenMistake = {}) }, starts = false, size = 12)

    /** On cards, where the learner can say that they knew every one: a harder tense waits as long as they miss each question. */
    @Test
    fun conjugation() {
        container.conjugationSetup.update { it.copy(typing = false) }
        aRound({ ConjugationScreen(onBack = {}) }, starts = true, size = 10)
    }

    @Test
    fun expressions() = aRound({ PhraseScreen(PhraseKind.Expressions, onBack = {}) }, starts = true, size = 10, harderTyped = false)

    @Test
    fun linkingWordsAsTheLearnerTypesThem() {
        container.phraseSetup.update(PhraseKind.LinkingWords) { it.copy(exercises = setOf(PhraseExercise.Gap), exercisesPicked = true, typeGaps = true, typeGapsPicked = true) }
        aRound({ PhraseScreen(PhraseKind.LinkingWords, onBack = {}) }, starts = true, size = 10, harderTyped = true)
    }

    @Test
    fun aRoundOfWhatWasMissedKeepsTheMarks() = play({ SmallWordsDrillScreen(null, endless = false, onBack = {}, onOpenEntry = {}, onOpenLink = {}) }) {
        val before = wholeRound().filter { it.mark != null }
        press("Practise what you missed")
        waitForIdle()
        val again = wholeRound().filter { it.mark != null }
        assertTrue(before.isNotEmpty() && again.isNotEmpty(), "${before.size}, ${again.size}")
        assertTrue(container.askedQuestions.of(Trainer.SmallWords).size == 10)
    }

    private fun nothingMarked(page: @Composable () -> Unit, starts: Boolean = false) = play(page) {
        if (starts) start()
        assertTrue(wholeRound().all { it.mark == null && it.note == null })
    }

    @Test
    fun theSettingTurnsItOff() {
        runBlocking { container.settings.update { it.copy(mixLevels = false) } }
        nothingMarked({ GenderDrillScreen(onBack = {}, infinite = false) })
        nothingMarked({ PhraseScreen(PhraseKind.Constructions, onBack = {}) }, starts = true)
        assertTrue(container.askedQuestions.of(Trainer.SmallWords).isEmpty())
    }

    @Test
    fun whatTheLearnerPickedStaysAsItIs() {
        container.smallWordsSetup.choose(SmallWordsPractice(setOf(WordGroup.YEn)))
        nothingMarked({ SmallWordsDrillScreen(null, endless = false, onBack = {}, onOpenEntry = {}, onOpenLink = {}) })
        container.conjugationSetup.update { it.copy(tenses = ConjugationDrill.defaultTenses(Level.B2), tensesPicked = true) }
        nothingMarked({ ConjugationScreen(onBack = {}) }, starts = true)
        container.phraseSetup.update(PhraseKind.Expressions) { it.copy(levels = setOf(Level.B2), levelsPicked = true) }
        nothingMarked({ PhraseScreen(PhraseKind.Expressions, onBack = {}) }, starts = true)
    }
}
