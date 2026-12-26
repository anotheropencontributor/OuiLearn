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

import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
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
        waitUntil(timeoutMillis = 60_000) { onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText(start))
        press(start)
        waitForIdle()
        val order = lesson.exercises.indices + missed.sorted()
        order.forEachIndexed { place, at ->
            assertTrue(shows("${place + 1} of ${lesson.exercises.size + missed.count { it < place }}"), "question ${place + 1}: ${texts()}")
            answer(lesson.exercises[at], right = place >= lesson.exercises.size || at !in missed)
            waitForIdle()
            assertTrue(shows("Next"), "${lesson.exercises[at]}: ${texts()}")
            onAnswered(place)
            press("Next")
            waitForIdle()
        }
    }

    private fun DesktopComposeUiTest.answer(exercise: Exercise, right: Boolean) {
        when (exercise.type) {
            ExerciseType.Gap, ExerciseType.Reply -> press(if (right) exercise.answer else exercise.choices.first { it != exercise.answer })
            ExerciseType.Build -> {
                val words = Lessons.tiles(exercise.answer)
                (if (right) words else words.take(1)).forEach {
                    press(it)
                    waitForIdle()
                }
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
            assertTrue(shows("Practise again with new sentences"))
            assertTrue(shows("Read the lesson"))
            assertTrue(shows("Done"))
            assertFalse(shows("Next for you"))
            assertEquals(right, container.lessonProgress.records.value.getValue(lesson.id).best.correct)
            // The end page is still there after the system closed the app.
            leaveAndComeBack(closed = true)
            waitUntil(timeoutMillis = 30_000) { shows("Practise again with new sentences") }
            assertEquals(1, texts().count { it == "You asked for the answer" })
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
            waitUntil(timeoutMillis = 60_000) { onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText(start))
            press(start)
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
            waitUntil(timeoutMillis = 60_000) { onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText(start))
            press(start)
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
            assertTrue(shows("Another round"))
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
            assertTrue(shows("Another round"))
            assertFalse(shows("Start the next lesson"))
        }
    }

    @Test
    fun aPerfectResultShowsTheSentencesThatJoinedTheCards() {
        val lesson = lesson(tenseLesson)
        play({ LessonScreen(lesson.id, onBack = {}, onOpenLesson = {}) }) {
            practise(lesson, missed = emptySet())
            assertTrue(texts().any { it.startsWith("Lesson finished, with nothing to look at again.") }, "${texts()}")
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
