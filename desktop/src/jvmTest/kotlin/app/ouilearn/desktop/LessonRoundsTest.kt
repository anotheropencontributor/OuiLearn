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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import app.ouilearn.core.lessons.Exercise
import app.ouilearn.core.lessons.ExerciseType
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.ui.lessons.LessonScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** The questions of a lesson and what its end page offers after each result. */
@OptIn(ExperimentalTestApi::class)
class LessonRoundsTest : RoundTests() {
    /** Practised with a topic's words only, so it ends on the next lesson. */
    private val plainLesson = "a2-restaurant"

    /** Practised in Conjugation too, in the passé composé. */
    private val tenseLesson = "a2-weekend"

    private fun lesson(id: String): Lesson = runBlocking { container.content.lessons().lessons.first { it.id == id } }

    /** Answers the lesson's questions, those at [missed] wrong the first time, and stops on the end page. */
    private fun DesktopComposeUiTest.practise(lesson: Lesson, missed: Set<Int>, onAnswered: (place: Int) -> Unit = {}) {
        val start = "Practise (${lesson.exercises.size} questions)"
        startLesson(start)
        waitForIdle()
        round(lesson.exercises, missed, onAnswered)
    }

    private fun DesktopComposeUiTest.round(exercises: List<Exercise>, missed: Set<Int>, onAnswered: (place: Int) -> Unit = {}) {
        val order = exercises.indices + missed.sorted()
        order.forEachIndexed { place, at ->
            assertTrue(shows("${place + 1} of ${exercises.size + missed.count { it < place }}"), "question ${place + 1}: ${texts()}")
            answer(exercises[at], right = place >= exercises.size || at !in missed)
            waitForIdle()
            assertTrue(shows("Next"), "${exercises[at]}: ${texts()}")
            onAnswered(place)
            press("Next")
            waitForIdle()
        }
    }

    /** The sentence with its gap filled had another size or another line, and the count of right answers came in over it. */
    @Test
    fun theQuestionStaysWhereItIsOnceAnswered() {
        // The filled sentence is short enough for a single word in the first, and a line longer than with its gap in the second.
        for (id in listOf("a1-introduce", "a2-savoir-connaitre")) {
            val lesson = lesson(id)
            play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
                startLesson("Practise (${lesson.exercises.size} questions)")
                waitForIdle()
                lesson.exercises.takeWhile { it.type == ExerciseType.Gap }.forEachIndexed { at, exercise ->
                    fun top() = onNodeWithText(plain(exercise.en)).fetchSemanticsNode().positionInRoot.y
                    val before = top()
                    answer(exercise, right = true)
                    waitForIdle()
                    assertEquals(before, top(), exercise.fr)
                    assertEquals(at > 0, shows("${at + 1} in a row"), "${texts()}")
                    press("Next")
                    waitForIdle()
                }
            }
        }
    }

    /** At the largest text size, the stars left the score and its line a column of single words. */
    @Test
    fun theStarsGoUnderTheScoreWhereTheyWouldBreakIt() {
        val lesson = lesson(plainLesson)
        play({
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) { LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }
        }, width = 320, height = 2000) {
            practise(lesson, missed = setOf(0, 1, 4))
            val score = onNodeWithText("${lesson.exercises.size - 3} out of ${lesson.exercises.size}").fetchSemanticsNode().boundsInRoot
            val stars = onNode(hasContentDescription("1 of 3 stars")).fetchSemanticsNode().boundsInRoot
            assertTrue(stars.top >= score.bottom && stars.left < score.right, "$score $stars")
        }
    }

    /** Going back to read something again used to throw the answers away. */
    @Test
    fun aRoundThatIsLeftForTheLessonGoesOn() {
        val lesson = lesson(tenseLesson)
        val count = lesson.exercises.size
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
            val close = hasContentDescription("Close") and hasClickAction()
            startLesson("Practise ($count questions)")
            waitForIdle()
            // Nothing is answered yet, so there is nothing to go on with.
            onNode(close).performClick()
            waitForIdle()
            assertFalse(texts().any { it.startsWith("Continue from") }, "${texts()}")
            startLesson("Practise ($count questions)")
            waitForIdle()
            answer(lesson.exercises[0], right = true)
            waitForIdle()
            press("Next")
            waitForIdle()
            answer(lesson.exercises[1], right = true)
            waitForIdle()
            // The second question is answered, so it goes on with the third.
            onNode(close).performClick()
            waitForIdle()
            leaveAndComeBack(closed = true)
            scrollPastTheWords(hasText("Practise ($count questions)"))
            press("Continue from question 3")
            waitForIdle()
            assertTrue(shows("3 of $count"), "${texts()}")
            lesson.exercises.drop(2).forEach {
                answer(it, right = true)
                waitForIdle()
                press("Next")
                waitForIdle()
            }
            assertTrue(shows("$count out of $count"), "${texts()}")
        }
    }

    private fun DesktopComposeUiTest.answer(exercise: Exercise, right: Boolean) {
        when (exercise.type) {
            ExerciseType.Gap, ExerciseType.Reply -> press(if (right) exercise.answer else exercise.choices.first { it != exercise.answer })
            ExerciseType.Build -> {
                val words = Lessons.tiles(exercise.answer)
                place(if (right) words else words.reversed())
                press("Check")
            }
            ExerciseType.Translate -> if (right) {
                onAllNodes(hasSetTextAction()).onFirst().performTextInput(exercise.answer)
                onAllNodes(hasSetTextAction()).onFirst().performImeAction()
            } else {
                press("Show answer")
            }
        }
    }

    /** Answers the longer round that comes after the lesson's own, the first [missed] questions wrong. */
    private fun DesktopComposeUiTest.longerRound(lesson: Lesson, missed: Int = 0) {
        val built = lesson.examples.map { Exercise(ExerciseType.Build, en = it.en, answer = it.fr) }
        var answered = 0
        while (!texts().any { " out of " in it }) {
            val on = texts().toSet()
            val asked = (lesson.exercises + built).first { e -> if (e.isChoice) e.choices.all { plain(it) in on } else plain(e.en) in on }
            answer(asked, right = answered++ >= missed)
            waitForIdle()
            press("Next")
            waitForIdle()
        }
    }

    /** « Saignant, s'il vous plaît. » says little without what it answers. */
    @Test
    fun aMissedReplyHasItsQuestionOnTheEndPage() {
        val lesson = lesson(plainLesson)
        val reply = lesson.exercises.indexOfFirst { it.type == ExerciseType.Reply }
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
            practise(lesson, missed = setOf(reply))
            assertTrue(texts().any { plain(it) == plain(lesson.exercises[reply].line.orEmpty()) }, "${texts()}")
        }
    }

    @Test
    fun aWeakResultEndsOnWhatWasMissedAndTheSameLessonAgain() {
        val lesson = lesson(plainLesson)
        val last = lesson.exercises.lastIndex
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
            practise(lesson, missed = setOf(0, 1, 4, last)) { place ->
                if (place == 1) {
                    // The system closing the app keeps the round and the answer on the page.
                    leaveAndComeBack(closed = true)
                    waitUntil(timeoutMillis = 30_000) { shows("Next") }
                    assertTrue(shows("2 of ${lesson.exercises.size + 2}"), "${texts()}")
                }
            }
            val right = lesson.exercises.size - 4
            assertTrue(shows("$right out of ${lesson.exercises.size}"), "${texts()}")
            assertTrue(shows("Look at these again"))
            // Asking for the answer is a miss, and the page says so where it would say what was answered.
            assertEquals(1, texts().count { it == "You asked for the answer" })
            assertEquals(3, texts().count { it.startsWith("You answered: ") })
            assertEquals(4, texts().count { it == "Right when it came back" })
            assertTrue(shows("Practise what you missed"))
            assertTrue(shows("Another round"))
            assertTrue(shows("Read the lesson"))
            assertFalse(shows("Next for you"))
            assertEquals(right, container.lessonProgress.records.value.getValue(lesson.id).best.correct)
            // The end page is still there after the system closed the app.
            leaveAndComeBack(closed = true)
            waitUntil(timeoutMillis = 30_000) { shows("Practise what you missed") }
            assertEquals(1, texts().count { it == "You asked for the answer" })
        }
    }

    @Test
    fun anAnswerPastedInTwoLinesIsStillThereAfterTheSystemClosedTheApp() {
        val lesson = lesson(plainLesson)
        val typed = lesson.exercises.indexOfFirst { it.type == ExerciseType.Translate }
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
            startLesson("Practise (${lesson.exercises.size} questions)")
            waitForIdle()
            repeat(typed) {
                answer(lesson.exercises[it], right = true)
                waitForIdle()
                press("Next")
                waitForIdle()
            }
            // Some programs end a line with both characters.
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("zut\r\nalors")
            press("Check")
            waitForIdle()
            leaveAndComeBack(closed = true)
            waitUntil(timeoutMillis = 30_000) { shows("Next") }
            assertTrue(shows("${typed + 1} of ${lesson.exercises.size + 1}"), "${texts()}")
        }
    }

    @Test
    fun anotherRoundNamesOnlyThePointsItAdds() {
        val lesson = lesson(plainLesson)
        fun points() = container.lessonProgress.records.value.getValue(lesson.id).points
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
            practise(lesson, missed = setOf(0, 1, 2, 3))
            val first = points()
            assertTrue(texts().any { it.endsWith("\n+$first points") }, "${texts()}")

            // One no better adds nothing to what the lesson counts for.
            press("Another round")
            waitForIdle()
            longerRound(lesson, missed = 8)
            assertEquals(first, points())
            assertFalse(texts().any { Regex("\\+\\d+ point") in it }, "${texts()}")

            press("Another round")
            waitForIdle()
            longerRound(lesson, missed = 1)
            val added = "\n+${points() - first} points · New best"
            assertTrue(texts().any { it.endsWith(added) }, "${texts()}")
            leaveAndComeBack(closed = true)
            waitUntil(timeoutMillis = 30_000) { texts().any { it.endsWith(added) } }
        }
    }

    @Test
    fun theLessonIsReadAgainFromItsTop() {
        val lesson = lesson(plainLesson)
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }, height = 600) {
            practise(lesson, missed = setOf(0, 1, 4))
            assertFalse(plain(lesson.tip) in texts())
            press("Read the lesson")
            waitForIdle()
            assertTrue(plain(lesson.tip) in texts(), "${texts()}")
        }
    }

    @Test
    fun goingOverWhatWasMissedLeavesTheLessonAsItWas() {
        val lesson = lesson(plainLesson)
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
            practise(lesson, missed = setOf(1, 2, 4, 5))
            val record = container.lessonProgress.records.value.getValue(lesson.id)
            val activity = container.activityProgress.export()
            press("Practise what you missed")
            waitForIdle()
            val again = listOf(1, 2, 4, 5).map(lesson.exercises::get)
            round(again, missed = setOf(0, 3)) { place ->
                if (place == 1) {
                    leaveAndComeBack(closed = true)
                    waitUntil(timeoutMillis = 30_000) { shows("Next") }
                    assertTrue(shows("2 of 5"), "${texts()}")
                }
            }
            val unfinished = "To finish the lesson, get four in five right in a whole round."
            assertTrue(shows("2 out of 4") && shows("Right the first time\n$unfinished"), "${texts()}")
            assertFalse(texts().any { "point" in it }, "${texts()}")
            // What is still missed can be gone over once more, and after that the lesson goes on as its own round ended.
            press("Practise what you missed")
            waitForIdle()
            round(listOf(again[0], again[3]), missed = emptySet())
            assertTrue(shows("2 out of 2") && shows("Every one right first time.\n$unfinished"), "${texts()}")
            assertTrue(shows("Practise again with new sentences") && shows("Read the lesson") && shows("Done"), "${texts()}")
            assertFalse(shows("Practise what you missed") || shows("Next for you"), "${texts()}")
            leaveAndComeBack(closed = true)
            waitUntil(timeoutMillis = 30_000) { shows("2 out of 2") }
            assertTrue(shows("Practise again with new sentences"), "${texts()}")
            // The lesson's own rounds count again after it.
            press("Practise again with new sentences")
            waitForIdle()
            assertEquals(record, container.lessonProgress.records.value.getValue(lesson.id))
            assertEquals(activity, container.activityProgress.export())
            longerRound(lesson)
            assertTrue(container.lessonProgress.records.value.getValue(lesson.id).let { it.runs == record.runs + 1 && it.passed })
        }
    }

    @Test
    fun aLessonWithEveryAnswerMissedIsNotDoneByGoingOverThemAll() {
        val lesson = lesson(plainLesson)
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
            practise(lesson, missed = lesson.exercises.indices.toSet())
            assertTrue(shows("0 out of ${lesson.exercises.size}"), "${texts()}")
            press("Practise what you missed")
            waitForIdle()
            round(lesson.exercises, missed = emptySet())
            assertTrue(shows("${lesson.exercises.size} out of ${lesson.exercises.size}"), "${texts()}")
            assertTrue(texts().any { it.endsWith("To finish the lesson, get four in five right in a whole round.") }, "${texts()}")
            assertFalse(container.lessonProgress.records.value.getValue(lesson.id).passed)
            assertEquals(1, container.lessonProgress.records.value.getValue(lesson.id).runs)
        }
    }

    @Test
    fun aTypedGapTakesOtherWordsThatFitAndCanBeCountedAsRight() {
        val lesson = lesson("b1-travel-trouble")
        runBlocking { container.settings.update { it.copy(lessonTypedGaps = true) } }
        val gaps = lesson.exercises.take(3)
        assertEquals(listOf("annulé", "retard", "raté"), gaps.map { it.answer })
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
            val start = "Practise (${lesson.exercises.size} questions)"
            startLesson(start)
            waitForIdle()
            fun type(text: String) {
                onAllNodes(hasSetTextAction()).onFirst().performTextInput(text)
                onAllNodes(hasSetTextAction()).onFirst().performImeAction()
                waitForIdle()
            }
            // A word the lesson doesn't list may be right; one of its own wrong choices isn't.
            type("déprogrammé")
            assertTrue(shows("Count it as right"), "${texts()}")
            press("Next")
            waitForIdle()
            type("délai")
            assertFalse(shows("Count it as right"), "${texts()}")
            press("Next")
            waitForIdle()
            type("manqué")
            assertTrue(texts().any { it.startsWith("Also right: manqué") }, "${texts()}")
            assertFalse(shows("Count it as right"))
            assertFalse(texts().any { it.startsWith("You answered") })
        }
    }

    /** The words left to choose from stay where they are, under the finger that is on its way to one. */
    @Test
    fun aChosenWordLeavesItsPlaceEmpty() {
        fun Exercise.wordsApart() = type == ExerciseType.Build && Lessons.tiles(answer).let { it.toSet().size == it.size }
        val lesson = runBlocking { container.content.lessons().lessons }.filter { l -> l.exercises.any { it.wordsApart() } }.minBy { l -> l.exercises.indexOfFirst { it.wordsApart() } }
        val at = lesson.exercises.indexOfFirst { it.wordsApart() }
        val words = Lessons.tiles(lesson.exercises[at].answer)
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
            val start = "Practise (${lesson.exercises.size} questions)"
            startLesson(start)
            waitForIdle()
            lesson.exercises.take(at).forEach {
                answer(it, right = true)
                waitForIdle()
                press("Next")
                waitForIdle()
            }
            fun places() = words.drop(1).associateWith { word -> onAllNodes(hasText(word) and hasClickAction()).fetchSemanticsNodes().single().positionInRoot }
            val before = places()
            press(words.first())
            waitForIdle()
            assertEquals(before, places())
        }
    }

    @Test
    fun aGoodResultOffersTheNextLesson() {
        val lesson = lesson(plainLesson)
        var opened: String? = null
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = { opened = it }) }) {
            practise(lesson, missed = setOf(2))
            assertTrue(texts().any { it.startsWith("Lesson finished.") }, "${texts()}")
            assertTrue(shows("One to look at again"))
            waitUntil(timeoutMillis = 30_000) { shows("Start the next lesson") }
            assertTrue(shows("Next for you"))
            assertTrue(shows("Practise what you missed"))
            assertTrue(shows("Done"))
            waitUntil(timeoutMillis = 30_000) { texts().any { it.endsWith("sentences join your cards") } }
            press("Start the next lesson")
            waitForIdle()
            assertTrue(opened != null && opened != lesson.id)
        }
    }

    @Test
    fun aGoodResultOffersPracticeOfTheSamePointWhereTheLessonHasOne() {
        val lesson = lesson(tenseLesson)
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
            practise(lesson, missed = setOf(0))
            waitUntil(timeoutMillis = 30_000) { shows("Next lesson") }
            assertTrue(shows("Start practising"))
            assertTrue(shows("Practise the passé composé"), "${texts()}")
            assertTrue(shows("Practise what you missed"))
            assertFalse(shows("Start the next lesson"))
            press("Practise what you missed")
            waitForIdle()
            round(lesson.exercises.take(1), missed = emptySet())
            waitUntil(timeoutMillis = 30_000) { shows("Next lesson") }
            // Two stars can still become three, so another round stands where the misses were.
            assertTrue(shows("1 out of 1") && shows("Start practising") && shows("Another round"), "${texts()}")
            assertFalse(shows("Practise what you missed") || texts().any { it.startsWith("To finish the lesson") }, "${texts()}")
        }
    }

    @Test
    fun aPerfectResultShowsTheSentencesThatJoinedTheCards() {
        val lesson = lesson(tenseLesson)
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
            practise(lesson, missed = emptySet())
            assertTrue(texts().any { it.startsWith("Lesson finished, with no mistakes.") }, "${texts()}")
            waitUntil(timeoutMillis = 30_000) { texts().any { it.endsWith("sentences join your cards") } }
            val all = texts().first { it.startsWith("Show all ") }
            val shown = texts().size
            onAllNodesWithText(all).onFirst().performScrollTo()
            press(all)
            waitForIdle()
            assertTrue(texts().size > shown)
            assertTrue(shows("Start practising"))
            assertTrue(shows("Next lesson"))
            assertTrue(shows("Done"))
            assertFalse(shows("Look at these again"))
        }
    }
}
