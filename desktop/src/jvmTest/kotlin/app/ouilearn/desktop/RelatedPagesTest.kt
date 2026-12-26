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
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.ExerciseType
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.PointPractice
import app.ouilearn.core.lessons.PointQuestion
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.entry.EntryScreen
import app.ouilearn.ui.grammar.GrammarPointScreen
import app.ouilearn.ui.grammar.PointPracticeScreen
import app.ouilearn.ui.study.StudyScreen
import app.ouilearn.ui.topics.TopicScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Pages that lead to what else the app has on their subject. */
@OptIn(ExperimentalTestApi::class)
class RelatedPagesTest : RoundTests() {
    private val opened = mutableListOf<AppLink>()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil("shows $text", timeoutMillis = 30_000) { texts().any { it == text } }

    /** A word in dozens of expressions shows the first few, and the rest where they stand. */
    @Test
    fun aWordShowsItsExpressionsAFewAtATime() = play({ EntryScreen("lx-tete-noun", onBack = {}, onEdit = {}, onOpenLink = { opened += it }) }) {
        waitFor("Expressions and idioms")
        val all = texts().first { it.startsWith("Show all ") }
        val count = all.removePrefix("Show all ").toInt()
        val before = texts().size
        onAllNodesWithText(all).onFirst().performScrollTo()
        press(all)
        waitForIdle()
        assertFalse(shows(all))
        assertTrue(texts().size - before >= count - 4, "$count: ${texts()}")
        press("perdre la tête")
        assertEquals(LinkKind.Word, opened.single().kind)
    }

    /** « En raison de » is a linking word in Browse and in the trainer of that name, and no idiom here. */
    @Test
    fun linkingWordsHaveAHeadingOfTheirOwn() = play({ EntryScreen("lx-raison-noun", onBack = {}, onEdit = {}, onOpenLink = { opened += it }) }) {
        waitFor("Linking words")
        val shown = texts()
        assertTrue(shown.indexOf("en raison de") > shown.indexOf("Linking words"), "$shown")
        assertTrue(shown.indexOf("Expressions and idioms") > shown.indexOf("en raison de"), "$shown")
    }

    /** The expressions of the first word opened take a moment to work out, and come in above the note. */
    @Test
    fun nothingMovesWhileANoteIsWritten() = play({ EntryScreen("lx-tete-noun", onBack = {}, onEdit = {}) }) {
        val late = "Expressions and idioms"
        waitFor("Add a note")
        press("Add a note")
        waitForIdle()
        // On a slow machine they can be there first, and nothing is left to move.
        if (shows(late)) return@play
        onAllNodes(hasSetTextAction()).onFirst().performTextInput("the head")
        runBlocking {
            container.deck.finder.expressionWords()
            container.deck.finder.sentences.of("lx-tete-noun", Level.A1)
        }
        repeat(10) {
            Thread.sleep(50)
            waitForIdle()
        }
        assertFalse(shows(late))
        press("Done")
        waitFor(late)
    }

    @Test
    fun anExpressionLeadsToItsWords() = play({ EntryScreen("avoir-besoin-de", onBack = {}, onEdit = {}, onOpenLink = { opened += it }) }) {
        waitFor("Word by word")
        onAllNodesWithText("besoin").onFirst().performScrollTo()
        press("besoin")
        assertEquals("lx-besoin-noun", opened.single().id)
    }

    @Test
    fun aWordOpensTheOnesItIsMixedUpWith() = play({ EntryScreen("lx-voir-verb", onBack = {}, onEdit = {}, onOpenLink = { opened += it }) }) {
        waitFor("Easily mixed up")
        // The line of forms comes in above it.
        waitFor("passé composé il a vu")
        onAllNodesWithText("regarder").onFirst().performScrollTo()
        press("regarder")
        assertEquals("lx-regarder-verb", opened.single().id)
    }

    @Test
    fun aGrammarPointLeadsToItsSmallWords() = play({ GrammarPointScreen("dont-lequel", onBack = {}, onOpenLink = { opened += it }, onOpenText = { _, _ -> }, onPractise = {}) }) {
        waitFor("The words it’s about")
        onAllNodesWithText("dont").onFirst().performScrollTo()
        press("dont")
        assertEquals(LinkKind.GrammarWord to "dont", opened.single().let { it.kind to it.id })
    }

    @Test
    fun aTopicLeadsToItsLessonsAndTexts() = play({ TopicScreen("shopping", onBack = {}, onPractise = {}, onOpenEntry = {}, onOpenLink = { opened += it }) }) {
        val content = container.content
        val lessons = runBlocking { content.lessons().lessons.filter { "shopping" in it.practice.topics } }
        val texts = runBlocking { content.reading().texts.filter { "shopping" in it.topics } }
        waitFor("${lessons.size} lessons on this")
        press("${lessons.size} lessons on this")
        waitForIdle()
        press(lessons.first().title)
        press("${lessons.size} lessons on this")
        waitForIdle()
        assertFalse(texts().any { it == plain(lessons.first().title) })
        press("${texts.size} texts to read")
        waitForIdle()
        press("${texts.first().title} · ${texts.first().level.name}")
        assertEquals(listOf(lessons.first().id, texts.first().id), opened.map { it.id })
    }

    /** A whole round leaves the lessons' scores and everything a backup keeps of practice as they were. */
    @Test
    fun practisingAPointKeepsNothing() {
        val questions = runBlocking {
            val content = container.content
            val point = content.grammarPoints().points.first { it.id == "passe-compose" }
            val library = content.lessons().lessons.associateBy { it.id }
            container.lessonProgress.record(point.lessons.first(), LessonScore(5, 10))
            PointPractice.questions(point.lessons.mapNotNull(library::get), content.mistakes().mistakes.filter { it.id in point.mistakes })
        }
        val choices = questions.mapNotNull {
            when (it) {
                is PointQuestion.OfLesson -> it.exercise.choices to it.exercise.answer
                is PointQuestion.OfMistake -> it.drill.choices to it.drill.answer
            }.takeIf { (all, _) -> all.isNotEmpty() }
        }
        val tiles = questions.mapNotNull { (it as? PointQuestion.OfLesson)?.exercise?.takeIf { e -> e.type == ExerciseType.Build }?.answer }.flatMap(Lessons::tiles).toSet()
        val lessons = container.lessonProgress.export()
        val activity = container.activityProgress.export()
        play({ PointPracticeScreen("passe-compose", onBack = {}, onOpenMistake = {}) }) {
            // The last few of a point go into its last round.
            waitFor("1 of ${questions.size}")
            var asked = 0
            while (!shows("Done")) {
                assertTrue(asked++ < 2 * questions.size, "the round never ends: ${texts()}")
                val shown = texts().toSet()
                val choice = choices.firstOrNull { (all, _) -> all.all { plain(it) in shown } }
                when {
                    shows("Show answer") -> press("Show answer")
                    choice != null -> press(choice.second)
                    else -> {
                        press(tiles.first { plain(it) in shown })
                        waitForIdle()
                        press("Check")
                    }
                }
                waitForIdle()
                press("Next")
                waitForIdle()
            }
            assertTrue(texts().any { it.endsWith("out of ${questions.size}") }, "${texts()}")
            assertTrue(shows("You’ve now had every question on this point."))
            assertFalse(shows("Another round"))
        }
        assertEquals(lessons, container.lessonProgress.export())
        assertEquals(activity, container.activityProgress.export())
    }

    /** The end of a session suggests a text with the words just studied, below what it shows already. */
    @Test
    fun aSessionEndsOnATextWithItsWords() {
        runBlocking {
            container.settings.update { it.copy(newPerDay = 3) }
            container.study.prioritiseAll(listOf("lx-fromage-noun", "lx-renard-noun", "lx-corbeau-noun"))
            // A session has been through its cards for a while by then.
            container.deck.finder.prepareTexts(Level.A1, emptySet())
        }
        var text: String? = null
        play({ StudyScreen(topic = null, onClose = {}, onOpenEntry = {}, onOpenText = { text = it }) }) {
            waitFor("Show answer")
            repeat(3) {
                press("Show answer")
                waitForIdle()
                onAllNodes(hasContentDescription("Easy, comes back in", substring = true)).onFirst().performClick()
                waitUntil(timeoutMillis = 30_000) { shows("Show answer") || shows("Done") }
            }
            val line = "A text to read, with"
            waitUntil(line, timeoutMillis = 30_000) { texts().any { it.startsWith(line) } }
            onAllNodesWithText(line, substring = true).onFirst().performScrollTo().performClick()
            assertTrue(text != null)
        }
    }
}
