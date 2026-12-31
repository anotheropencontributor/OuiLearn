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

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import app.ouilearn.core.conjugation.ConjugationMode
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.near
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.mistakes.Drill
import app.ouilearn.core.phrases.PhraseExercise
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.DeckRepository
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.Choosing
import app.ouilearn.data.LastActivity
import app.ouilearn.data.StudyDay
import app.ouilearn.data.Trainer
import app.ouilearn.ui.conjugation.ConjugationScreen
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.gender.GenderDrillScreen
import app.ouilearn.ui.gender.GenderScreen
import app.ouilearn.ui.mistakes.DrillScreen
import app.ouilearn.ui.phrasebook.PractiseScreen
import app.ouilearn.ui.phrases.PhraseScreen
import app.ouilearn.ui.reading.ReadingScreen
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.report_title_question
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Whole rounds of Le or la, Common mistakes, and phrases, and the pages of a long text, on their screens, as a learner presses the buttons. */
@OptIn(ExperimentalTestApi::class)
class PracticeRoundsTest : RoundTests() {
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
                assertEquals(wrong && !again, shows("This one comes back later."))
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
            assertTrue(shows("Look at these again"))
            // The three missed are a round of their own, which leaves the result of the whole one alone.
            press("Practise what you missed")
            waitUntil(timeoutMillis = 30_000) { shows("1 of 3") }
            val terms = missed.map { id -> genders.entries.first { (_, all) -> all.any { it.id == id } }.key }
            repeat(3) {
                assertTrue(texts().any { it in terms }, "${texts()}")
                val term = texts().first { it in terms }
                val question = genders.getValue(term).first { it.id in missed }
                press(if (question.gender == NounGender.Masculine) "Masculine" else "Feminine")
                waitForIdle()
                press("Next")
                waitForIdle()
            }
            assertTrue(shows("3 out of 3") && !shows("Practise what you missed"), "${texts()}")
            press("Another round")
            waitUntil(timeoutMillis = 30_000) { shows("1 of 20") }
        }
    }

    /** The page forgot it once it was left, and pressed again the button put its first text back over the learner's. */
    @Test
    fun anEndingAmongMyCardsStaysAsItWasChanged() {
        val ending = runBlocking { container.content.genderFile().endings }.first()
        val id = DeckRepository.endingRuleId(ending.ending)
        runBlocking {
            container.deck.own.save(Entry(id = id, type = EntryType.Expression, term = "-${ending.ending}", en = listOf("in my own words"), level = Level.A2))
            container.study.prioritise(id)
        }
        play({ GenderDrillScreen(onBack = {}, infinite = true, endingsMode = true) }) {
            waitUntil(timeoutMillis = 60_000) { shows("Masculine") }
            while ("-${ending.ending}" !in texts()) {
                press("Masculine")
                press("Next")
                waitForIdle()
            }
            press("Masculine")
            waitForIdle()
            assertTrue(shows("In my cards"))
            assertFalse(shows("Add this ending to my cards"))
        }
        assertEquals(listOf("in my own words"), runBlocking { container.deck.get(id) }?.en)
    }

    @Test
    fun anEndingsRoundScoresFirstTriesAndNothingComesBack() {
        val endings = runBlocking { container.content.genderFile().endings }.associateBy { "-${it.ending}" }
        val chosen = container.lastActivity.chosen
        container.lastActivity.choose(LastActivity(ActivityKind.Gender), 20_000)
        play({ GenderDrillScreen(onBack = {}, infinite = false, endingsMode = true) }) {
            waitUntil(timeoutMillis = 60_000) { shows("1 of ${endings.size}") }
            val asked = ArrayList<String>()
            while (!shows("Another round")) {
                assertTrue(shows("${asked.size + 1} of ${endings.size}"))
                assertEquals(ActivityKind.Gender, chosen.value?.activity?.kind)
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
            assertEquals(null, chosen.value, "a round that is done leaves Today")
            assertEquals(endings.keys, asked.toSet())
            assertEquals(endings.size, asked.size)
            assertTrue(shows("${endings.size - 2} out of ${endings.size}"))
            assertTrue(shows(asked.first()))
            assertTrue(shows(asked.last()))
            press("Practise what you missed")
            waitForIdle()
            assertTrue(shows("1 of 2") && texts().any { it == asked.first() || it == asked.last() }, "${texts()}")
            repeat(2) {
                press("Masculine")
                waitForIdle()
                press("Next")
                waitForIdle()
            }
            press("Another round")
            waitForIdle()
            assertTrue(shows("1 of ${endings.size}"))
        }
    }

    @Test
    fun leOrLaShowsEveryEndingAndEachHasItsNouns() {
        val file = runBlocking { container.content.genderFile() }.withExceptions(advanced = false)
        val nouns = runBlocking {
            container.deckReady.first { it }
            container.deck.trainers.allGenderWords(container.settings.current())
        }.filter { it.level < Level.C1 && GenderTrainer.hint(file, it.term, it.gender)?.let { hint -> hint.follows && hint.rule.ending == "ette" } == true }
        play({ GenderScreen(onBack = {}, onPractise = { _, _ -> }) }) {
            fun allThere() = texts().let { on -> file.endings.all { "-${it.ending}" in on } && file.doubles.all { d -> on.any { it.startsWith("la ${d.term} · ") } } }
            waitUntil(timeoutMillis = 30_000) { allThere() }
            leaveAndComeBack()
            waitUntil(timeoutMillis = 30_000) { allThere() }
            onNode(hasText("-ette") and hasClickAction()).performScrollTo().performClick()
            waitUntil(timeoutMillis = 30_000) { shows("${nouns.size} words ending in -ette") }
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
        val mistake = mistakes.first { m -> m.drills.size >= 3 && m.drills.any { !it.isChoice } && m.drills.any { it.isChoice } && m.drills.map { it.prompt }.toSet().size == m.drills.size }
        val byPrompt = mistake.drills.associateBy { plain(it.prompt) }
        play({ DrillScreen(mistake.id, onBack = {}, onOpenMistake = {}) }) {
            val size = mistake.drills.size
            waitUntil(timeoutMillis = 60_000) { shows("1 of $size") }
            var overruled = false
            var choiceMissed = false
            val missed = ArrayList<Drill>()
            var place = 0
            while (!shows("Another round")) {
                place++
                assertTrue(shows("$place of ${size + missed.size}"))
                val on = texts()
                val drill = byPrompt.getValue(on.first { it in byPrompt })
                val again = place > size
                if (again) {
                    // A miss is asked once more at the end, and what it earns there isn't in the score.
                    assertEquals(missed[place - size - 1], drill)
                    press(drill.answer)
                } else if (drill.isChoice) {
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
                assertTrue(shows(if (drill in missed && !again) "Not quite" else "Right"))
                if (place == 1) {
                    leaveAndComeBack(closed = true)
                    waitUntil(timeoutMillis = 30_000) { shows("Next") }
                    assertTrue(shows("1 of ${size + missed.size}"))
                }
                press("Next")
                waitForIdle()
            }
            assertTrue(shows("${size - missed.size} out of $size"))
            assertEquals(size + missed.size, place)
            assertTrue(shows("One to look at again"))
            assertTrue(shows("Right when it came back"))
            assertEquals(1, container.activityProgress.totals.value.mistakeDrills)
            // What was missed is a round of its own, which isn't another drill done.
            press("Practise what you missed")
            waitForIdle()
            assertTrue(shows("1 of 1") && plain(missed.single().prompt) in texts(), "${texts()}")
            leaveAndComeBack(closed = true)
            waitUntil(timeoutMillis = 30_000) { shows("1 of 1") }
            press(missed.single().answer)
            waitForIdle()
            press("Next")
            waitForIdle()
            assertTrue(shows("1 out of 1") && !shows("Practise what you missed"), "${texts()}")
            assertEquals(1, container.activityProgress.totals.value.mistakeDrills)
            press("Another round")
            waitForIdle()
            assertTrue(shows("1 of $size"), "${texts()}")
        }
    }

    @Test
    fun goingOverAMixLeavesItsResult() {
        val drills = runBlocking { container.content.mistakes().mistakes }.flatMap { it.drills }.groupBy { plain(it.prompt) }
        play({ DrillScreen(null, onBack = {}, onOpenMistake = {}) }) {
            waitUntil(timeoutMillis = 60_000) { shows("1 of 12") }
            /** Asks for the answer to every typed question and gets the choices wrong the first time. */
            fun answerAll(right: Boolean) {
                while (!shows("Another round")) {
                    val on = texts()
                    val drill = on.firstNotNullOf { drills[it] }.first { d -> d.choices.all { plain(it) in on } }
                    press(if (!drill.isChoice) "Show answer" else if (right) drill.answer else drill.choices.first { it != drill.answer })
                    waitForIdle()
                    press("Next")
                    waitForIdle()
                }
            }
            answerAll(right = false)
            assertTrue(shows("0 out of 12"), "${texts()}")
            fun result() = runBlocking { container.settings.current() }.trainerResults[Trainer.Mistakes]
            waitUntil(timeoutMillis = 30_000) { result() != null }
            val kept = result()
            press("Practise what you missed")
            waitForIdle()
            assertTrue(shows("1 of 12"), "${texts()}")
            answerAll(right = true)
            assertEquals(kept, result())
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
            waitUntil(timeoutMillis = 60_000) { onAllNodes(hasText("Start") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            press("Start")
            waitUntil(timeoutMillis = 30_000) { texts().any { it.startsWith("1 of ") } }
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
                if (asked.size == 2) {
                    // The system closing the app keeps the round, with the question as it was answered.
                    leaveAndComeBack(closed = true)
                    waitUntil(timeoutMillis = 30_000) { shows("Next") }
                    assertTrue(shows("2 of ${size + missed.size}"))
                    assertTrue(shows("Not quite"))
                    assertTrue(plain(item.term) in texts())
                }
                press(if (asked.size == size + missed.size) "See results" else "Next")
                waitForIdle()
            }
            assertEquals(missed, asked.drop(size))
            assertEquals(size, asked.take(size).toSet().size)
            assertTrue(shows("${size - 2} out of $size"))
            assertTrue(missed.all { plain(it) in texts() })
        }
    }

    @Test
    fun aRoundFromALessonStartsWithoutTheTrainersFirstPage() {
        val phrases = runBlocking { container.content.lessons().lessons }.map { it.practice.phrases(PhraseKind.Expressions).toSet() }.first { it.size > 3 }
        play({ PhraseScreen(PhraseKind.Expressions, onBack = {}, focus = phrases) }) {
            waitUntil(timeoutMillis = 30_000) {
                assertFalse(shows("Change"), "${texts()}")
                shows("1 of 10")
            }
            // Nor does it show before a round that Android put away with the app.
            leaveAndComeBack(closed = true)
            waitUntil(timeoutMillis = 30_000) {
                assertFalse(shows("Change"), "${texts()}")
                shows("1 of 10")
            }
        }
    }

    /** Le or la asks for the learner's own nouns too, and a report is a public issue. */
    @Test
    fun aQuestionOnACardOfOnesOwnHasNoReport() {
        val own = runBlocking {
            container.deck.own.save(Entry(id = "", type = EntryType.Word, term = "ornithorynque", en = listOf("platypus"), level = Level.A1, gender = Gender.Masculine))
            container.deck.trainers.allGenderWords(container.settings.current()).single { it.term == "ornithorynque" }
        }
        play({
            Row {
                ReportButton("Le or la question", own.term, own.id, Res.string.report_title_question)
                ReportButton("Le or la question", "chien", "lx-chien-noun", Res.string.report_title_question)
            }
        }) {
            fun reports() = onAllNodes(hasContentDescription("Report a problem with this question")).fetchSemanticsNodes().size
            waitUntil(timeoutMillis = 30_000) { reports() > 0 }
            assertEquals(1, reports())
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

    @Test
    fun aConjugationRoundSurvivesTheAppBeingClosedAndShowAnswerEarnsNothing() = typing({ ConjugationScreen(onBack = {}) }) {
        waitUntil(timeoutMillis = 60_000) { onAllNodes(hasText("Start") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        press("Start")
        waitUntil(timeoutMillis = 30_000) { shows("1 of 10") }
        press("Show answer")
        waitForIdle()
        assertTrue(shows("Here’s the answer") && !shows("Not quite"))
        assertEquals(0, container.activityProgress.totals.value.conjugationRight)
        // The link to the lesson shows once the lessons are read, which can be after the answer.
        val link = "See the lesson on this tense"
        waitUntil(timeoutMillis = 30_000) { shows(link) }
        val before = texts()
        leaveAndComeBack(closed = true)
        waitUntil(timeoutMillis = 30_000) { shows("Next") && shows(link) }
        assertEquals(before, texts())
        // Ten new questions, and each one missed once more, are the whole round.
        var asked = 1
        while (true) {
            press("Next")
            waitForIdle()
            if (shows("Another round")) break
            asked++
            press("Show answer")
            waitForIdle()
        }
        assertEquals(20, asked)
        assertTrue(shows("0 out of 10"))
        assertEquals(0, container.activityProgress.totals.value.conjugationRight)
        // The page shows the result before it is saved.
        fun saved() = runBlocking { container.settings.current().trainerResults }[Trainer.Conjugation]
        waitUntil(timeoutMillis = 30_000) { saved() != null }
        assertEquals(10, saved()?.asked)
        // What was missed is asked again on its own, also after the app was closed, and then a round is a new one.
        press("Practise what you missed")
        waitUntil(timeoutMillis = 30_000) { shows("1 of 10") }
        press("Show answer")
        waitForIdle()
        press("Next")
        waitForIdle()
        leaveAndComeBack(closed = true)
        waitUntil(timeoutMillis = 30_000) { shows("2 of 11") }
    }

    /** The link goes once it's used, and Enter stays with Next instead of opening the word's page from the link beside it. */
    @Test
    fun countingAnAnswerAsRightLeavesEnterToNext() = typing({ ConjugationScreen(onBack = {}) }) {
        waitUntil(timeoutMillis = 60_000) { onAllNodes(hasText("Start") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        press("Start")
        waitUntil(timeoutMillis = 30_000) { shows("1 of 10") }
        onAllNodes(hasSetTextAction()).onFirst().performTextInput("zzz")
        onAllNodes(hasSetTextAction()).onFirst().performImeAction()
        waitForIdle()
        // A click with the mouse gives a button the focus, and the tap of a test doesn't.
        onNode(hasText("Count it as right")).requestFocus()
        press("Count it as right")
        waitForIdle()
        assertTrue(shows("Right"))
        assertEquals(0, onAllNodes(isFocused()).fetchSemanticsNodes().size)
    }

    /** A verb opened from the search is the only one asked, also after the app was closed, and leaves the learner's own result alone. */
    @Test
    fun aRoundWithOneVerbAsksOnlyThatVerb() = pastThePresent({ ConjugationScreen(onBack = {}, verb = "finir") }) {
        waitUntil(timeoutMillis = 60_000) { shows("1 of 10") }
        assertTrue(shows("finir"), "${texts()}")
        leaveAndComeBack(closed = true)
        waitUntil(timeoutMillis = 30_000) { shows("1 of 10") }
        while (true) {
            assertTrue(shows("finir"), "${texts()}")
            press("Show answer")
            waitForIdle()
            press("Next")
            waitForIdle()
            if (shows("Another round")) break
        }
        assertTrue(shows("0 out of 10"))
        assertEquals(null, runBlocking { container.settings.current().trainerResults }[Trainer.Conjugation])
        press("Another round")
        waitForIdle()
        assertTrue(shows("finir"), "${texts()}")
    }

    /** « falloir » has one form in each of two tenses of an A1 learner, and no passé récent, so the round has two questions, and not the same ones over again. */
    @Test
    fun aRoundWithOneVerbIsNoLongerThanTheVerbHasForms() = pastThePresent({ ConjugationScreen(onBack = {}, verb = "falloir") }) {
        waitUntil(timeoutMillis = 60_000) { shows("1 of 2") }
    }

    /** Before the lesson on the present, a round asks for that alone: « finir » has six forms in it. */
    @Test
    fun aBeginnersRoundAsksForThePresent() = play({ ConjugationScreen(onBack = {}, verb = "finir") }) {
        waitUntil(timeoutMillis = 60_000) { shows("1 of 6") }
    }

    /** A beginner picks from three forms, by a tap or by number, until they ask to type. */
    @Test
    fun aBeginnerChoosesAFormAndCanTypeInstead() = play({ ConjugationScreen(onBack = {}, verb = "finir") }) {
        waitUntil(timeoutMillis = 60_000) { shows("1 of 6") }
        val table = FrenchConjugator.conjugate("finir")!!.tenses.getValue(VerbTense.Present)
        val forms = table.map { it.form }.toSet()
        fun offered() = texts().filter { it in forms }
        fun right() = texts().first { it.endsWith(" …") }.removeSuffix(" …").let { subject -> table.first { plain(it.pronoun) == subject }.form }
        assertEquals(3, offered().size, "${texts()}")
        assertTrue(right() in offered() && !shows("Show answer"), "${texts()}")
        press(right())
        waitForIdle()
        assertTrue(shows("Right"))
        press("Next")
        waitForIdle()
        assertEquals(1, container.activityProgress.totals.value.conjugationRight)

        // A wrong one is explained, and can't be counted as right. The round is the same once the app comes back.
        val before = offered()
        leaveAndComeBack(closed = true)
        waitUntil(timeoutMillis = 30_000) { shows("2 of 6") }
        assertEquals(before, offered())
        val wrong = offered().first { it != right() }
        press(wrong)
        waitForIdle()
        assertTrue(shows("Not quite") && texts().any { it.startsWith("That form goes with ") } && !shows("Count it as right"), "${texts()}")
        press("Next")
        waitForIdle()

        press("Type the answers instead")
        waitForIdle()
        assertTrue(shows("Type the French") && shows("Show answer"), "${texts()}")
        press("Show answer")
        waitForIdle()
        press("Next")
        waitForIdle()
        assertTrue(shows("Type the French"), "for the rest of the round")
    }

    /** What a form means in English doesn't show that the learner can find it, so it isn't a step towards typing it. */
    @Test
    fun answersInEnglishDontEndTheChoosing() {
        container.conjugationSetup.update { it.copy(mode = ConjugationMode.Translate, length = 10, choosing = Choosing.Beginner) }
        play({ ConjugationScreen(onBack = {}, verb = "finir") }) {
            waitUntil(timeoutMillis = 60_000) { shows("1 of 6") }
            onNode(hasSetTextAction()).performTextInput("finish")
            press("Check")
            waitForIdle()
            if (shows("Count it as right")) press("Count it as right")
            waitForIdle()
            assertEquals(1, container.activityProgress.totals.value.conjugationRight)
            assertEquals(0, container.conjugationSetup.rightIn(VerbTense.Present))
        }
    }

    /** As someone who has practised before, or chose to type. */
    private fun typing(page: @Composable () -> Unit, test: DesktopComposeUiTest.() -> Unit) {
        container.conjugationSetup.update { it.copy(length = 10, choosing = Choosing.Off) }
        play(page, test = test)
    }

    /** The common verbs are for those who still learn them. From B1 the page writes out an irregular verb near the learner's level. */
    @Test
    fun theVerbWrittenOutFollowsTheLevel() = play({ ConjugationScreen(onBack = {}) }) {
        waitUntil(timeoutMillis = 60_000) { shows("A common verb") }
        runBlocking { container.settings.update { it.copy(startLevel = Level.B1) } }
        leaveAndComeBack()
        waitUntil(timeoutMillis = 60_000) { shows("An irregular verb") }
        assertFalse(shows("A common verb"))
        val irregular = runBlocking { container.deck.trainers.conjugationVerbs(container.settings.current()) }
            .filter { it.level == Level.B1 && FrenchConjugator.isIrregular(it.infinitive) }.map { plain(it.infinitive) }
        assertTrue(texts().any { it in irregular }, "${texts()}")
    }

    /** -elle is news at A1 and not at B2, so what stands under the ending is near the learner's level. */
    @Test
    fun theEndingShownFollowsTheLevel() = play({ GenderScreen(onBack = {}, onPractise = { _, _ -> }) }) {
        val bundled = runBlocking { container.content.genderFile() }
        val levels = runBlocking { container.deck.trainers.nounLevels(bundled.endings.flatMap { rule -> rule.exceptions.map { it.term } }) }
        for (level in listOf(Level.A1, Level.B2, Level.C1)) {
            runBlocking { container.settings.update { it.copy(startLevel = level) } }
            leaveAndComeBack()
            fun expected() = GenderTrainer.endingOfTheDay(
                bundled.withExceptions(advanced = level >= Level.C1), StudyDay(runBlocking { container.settings.current() }.dayStartHour).dayNumber(System.currentTimeMillis()), level, levels,
            )!!
            waitUntil(timeoutMillis = 60_000) {
                val ending = expected()
                val listed = plain(ending.rule.exceptions.joinToString(", ") { GenderTrainer.withArticle(it.term, it.gender) })
                val lesson = plain(bundled.endings.first { it.ending == ending.rule.ending }.examples.joinToString(", ") { GenderTrainer.withArticle(it, ending.rule.gender) })
                // The examples stand over the exceptions. The list of endings further down has those of the lesson at every level.
                val label = texts().indexOf(if (ending.all) "Exceptions" else "Some exceptions")
                label > 0 && texts().any { it == listed } && (level < Level.B1) == (texts()[label - 1] == lesson)
            }
        }
    }

    @Test
    fun aMixAsksAboutMistakesNearTheLevel() {
        runBlocking { container.settings.update { it.copy(startLevel = Level.C1) } }
        val near = runBlocking { container.content.mistakes().mistakes }.filter { it.level in setOf(Level.B2, Level.C1) }.flatMap { it.drills }.map { plain(it.prompt) }.toSet()
        play({ DrillScreen(null, onBack = {}, onOpenMistake = {}) }) {
            waitUntil(timeoutMillis = 60_000) { shows("1 of 12") }
            assertTrue(texts().any { it in near }, "${texts()}")
        }
    }

    /** Settings is a shortcut away from any page, and the level can change there while a round waits behind it. */
    @Test
    fun aRoundThatWaitsKeepsItsQuestionsWhenTheLevelChanges() {
        val prompts = runBlocking { container.content.mistakes().mistakes }.flatMap { it.drills }.map { plain(it.prompt) }.toSet()
        play({ DrillScreen(null, onBack = {}, onOpenMistake = {}) }) {
            waitUntil(timeoutMillis = 60_000) { shows("1 of 12") }
            val asked = texts().filter { it in prompts }
            assertTrue(asked.isNotEmpty(), "${texts()}")
            leaveAndComeBack { container.settings.update { it.copy(startLevel = Level.C2) } }
            waitUntil(timeoutMillis = 60_000) { shows("1 of 12") }
            assertEquals(asked, texts().filter { it in prompts })
        }
    }

    /** The exceptions at C1 and C2 go with the level, and a round picked with them still asks them after a change to B2. */
    @Test
    fun aRoundWithRarerExceptionsWaitsThroughALowerLevel() {
        val rare = runBlocking {
            container.settings.update { it.copy(startLevel = Level.C1) }
            GenderTrainer.specials(container.content.genderFile(), english = true).filter { it.id in setOf("x:apogée", "x:scarabée", "x:mausolée") }
        }
        assertEquals(3, rare.size)
        rare.forEach { container.genderHistory.record(it.id, correct = false) }
        play({ GenderDrillScreen(onBack = {}, infinite = false) }) {
            waitUntil(timeoutMillis = 60_000) { shows("1 of 20") }
            press("Masculine")
            waitForIdle()
            press("Next")
            waitForIdle()
            val place = texts().first { Regex("2 of \\d+").matches(it) }
            leaveAndComeBack { container.settings.update { it.copy(startLevel = Level.B2) } }
            waitUntil(timeoutMillis = 30_000) { shows("Masculine") }
            assertTrue(shows(place), "${texts()}")
            val terms = rare.map { plain(it.term) }
            val asked = HashSet<String>()
            while (!shows("Another round")) {
                texts().filterTo(asked) { it in terms }
                press("Masculine")
                waitForIdle()
                press("Next")
                waitForIdle()
            }
            // The first question of the round can be one of the three.
            assertTrue(asked.size >= 2, "$asked")
        }
    }

    @Test
    fun endingsKeepTheirOrderWhenTheLevelChanges() = play({ GenderDrillScreen(onBack = {}, infinite = false, endingsMode = true) }) {
        val size = runBlocking { container.content.genderFile().endings.size }
        waitUntil(timeoutMillis = 60_000) { shows("1 of $size") }
        val asked = ArrayList<String>()
        for (level in listOf(Level.C1, Level.A1, Level.B1, Level.B2)) repeat(5) {
            val ending = texts().first { it.startsWith("-") }
            leaveAndComeBack { container.settings.update { it.copy(startLevel = level) } }
            waitUntil(timeoutMillis = 60_000) { shows("Masculine") }
            assertEquals(ending, texts().first { it.startsWith("-") })
            asked += ending
            press("Masculine")
            waitForIdle()
            press("Next")
            waitForIdle()
        }
        assertEquals(asked.size, asked.toSet().size, "$asked")
    }

    @Test
    fun everySituationNearA1ComesUpBeforeOneIsBack() = situations(Level.A1)

    /** « Saying hello » isn't one of C2's, and still comes first from its own page. */
    @Test
    fun everySituationNearC2ComesUpBeforeOneIsBack() = situations(Level.C2)

    private fun situations(level: Level) {
        val titles = runBlocking {
            container.settings.update { it.copy(startLevel = level, region = Region.Quebec, showOtherRegion = false) }
            val entries = container.deck.trainers.situationEntries().filter { it.region == Region.All || it.region == Region.Quebec }
            container.content.situations().associateWith { s -> entries.filter { s.id in it.uses } }.near(level, least = 2).map { plain(it.title(false)) }.toSet()
        }
        play({ PractiseScreen("greet", onOpenSituation = {}, onBack = {}) }) {
            waitUntil(timeoutMillis = 60_000) { shows("Show expressions") }
            val asked = ArrayList<String>()
            repeat(titles.size * 2 + 1) {
                asked += texts().first { it in titles || it == "Saying hello" }
                press("Show expressions")
                waitForIdle()
                // Under forty expressions at the most.
                onNodeWithText("Next").performScrollTo()
                press("Next")
                waitForIdle()
            }
            assertEquals("Saying hello", asked.first())
            val near = if (asked.first() in titles) asked else asked.drop(1)
            for (turn in near.chunked(titles.size).take(2)) assertEquals(titles, turn.toSet(), "$level $asked")
            assertTrue(asked.zipWithNext().none { (one, next) -> one == next }, "$asked")
        }
    }

    private fun pastThePresent(page: @Composable () -> Unit, test: DesktopComposeUiTest.() -> Unit) {
        container.lessonProgress.mark("a1-verbs", true)
        typing(page, test)
    }
}
