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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.StudyDirections
import app.ouilearn.data.db.Direction
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.Launch
import app.ouilearn.ui.platform.nowMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** The Card direction button in Study: the day's cards in both directions or in one, and practice that isn't saved. */
@OptIn(ExperimentalTestApi::class)
class CardDirectionMenuTest {
    private val button = hasContentDescription("Card direction") and hasClickAction()
    private val show = hasText("Show answer") and hasClickAction()
    private val practise = hasText("Practise English → French") and hasClickAction()
    private fun way(label: String) = hasText(label, substring = true) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)

    @Test
    fun itAsksOneDirectionAndGoesBackToBoth() = study { app ->
        val before = settings(app)
        open()
        onNode(way("Both directions")).assertIsSelected()
        choose(way("English → French · 3"))
        // Three cards that ask for the French, and then the rest of the day.
        repeat(3) {
            waitFor("How do you say it in French?")
            onNode(show).performSemanticsAction(SemanticsActions.OnClick)
            rate()
        }
        waitFor("3 cards done")
        assertTrue(onAllNodes(hasText("Study", substring = true) and hasText("more", substring = true) and hasClickAction()).fetchSemanticsNodes().isNotEmpty())
        assertEquals(before, settings(app), "the setting stays")
    }

    @Test
    fun practiceSavesNoReview() = study { app ->
        val before = answers(app)
        open()
        choose(practise)
        waitFor("Free practice: this won’t change your reviews")
        waitFor("How do you say it in French?")
        onNode(show).performSemanticsAction(SemanticsActions.OnClick)
        rate()
        waitForIdle()
        assertEquals(before, answers(app))
        open()
        onNode(practise).assertIsNotEnabled()
        onNode(way("Both directions")).assertIsEnabled()
    }

    /** Reviews alone, chosen in the menu of the bar, stay so in one direction, after practice, and back in both. */
    @Test
    fun reviewsAloneStayReviewsAlone() = study(newPerDay = 2) {
        onNode(hasContentDescription("More options") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        val reviews = way("To review · 7")
        waitUntil("the session's kinds", 30_000) { onAllNodes(reviews).fetchSemanticsNodes().isNotEmpty() }
        choose(reviews)
        open()
        onNode(way("Both directions · 7")).assertIsSelected()
        choose(way("English → French · 3"))
        open()
        choose(practise)
        waitFor("Free practice: this won’t change your reviews")
        open()
        choose(way("Both directions · 7"))
        assertEquals(1, onAllNodes(hasContentDescription("Reviews · 7 left")).fetchSemanticsNodes().size)
    }

    /** With one direction set, the other has no cards of the day and is there to practise. */
    @Test
    fun aDirectionThatIsOffCanBePractised() = study(StudyDirections.FrenchToEnglish) {
        open()
        assertEquals(1, onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected) and hasText(" · ", substring = true)).fetchSemanticsNodes().size)
        waitFor("English → French is off in Settings, under Card direction. You can still practise it here.")
        onNode(practise).assertIsEnabled()
    }

    /** Every word is new on the first day, so there is nothing to ask from English until its French has been seen. */
    @Test
    fun theFirstDaySaysWhenEnglishToFrenchStarts() = study(newPerDay = 15, known = false) {
        open("no words to practise")
        onNode(way("English → French · 0")).assertIsNotEnabled()
        waitFor(LATER)
    }

    /** Once cards were asked from English, a day without any says nothing about the first day. */
    @Test
    fun aDayWithoutEnglishToFrenchIsNotTheFirstDay() = study(newPerDay = 0) { app ->
        runBlocking {
            val settings = app.container.settings.current()
            for (card in app.container.study.buildSession(settings, only = Direction.Production).cards) app.container.study.grade(card, Rating.Easy, settings, 1_000, nowMillis())
        }
        open()
        onNode(way("English → French · 0")).assertIsNotEnabled()
        waitFor("For this session only. The other cards stay due.")
        assertTrue(onAllNodes(hasText(LATER)).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun withoutSeeingTheFrenchFirstBothDirectionsStartOnTheFirstDay() = study(newPerDay = 15, known = false, frenchFirst = false) {
        open("no words to practise")
        onNode(way("English → French")).assertIsEnabled()
        assertTrue(onAllNodes(hasText(LATER)).fetchSemanticsNodes().isEmpty())
        choose(way("English → French"))
        waitFor("How do you say it in French?")
    }

    @Test
    fun theBarKeepsItsLineOnASmallPhoneWithLargeText() = study(width = 320, height = 568, font = 2f) {
        val left = onNode(hasContentDescription(" left", substring = true)).fetchSemanticsNode()
        assertTrue(left.config.getOrNull(SemanticsProperties.Text)!!.single().text.all { it.isDigit() })
        assertTrue(left.boundsInRoot.right <= onNode(button).fetchSemanticsNode().boundsInRoot.left)
        open()
        onNode(practise).assertExists()
    }

    private fun settings(app: DesktopApp) = runBlocking { app.container.settings.current().directions }

    private fun answers(app: DesktopApp) = runBlocking { app.container.stats.today().first().reviewedToday }

    private fun DesktopComposeUiTest.open(counted: String = "This practice saves no review.") {
        onNode(button).performSemanticsAction(SemanticsActions.OnClick)
        waitUntil("the counts", 30_000) { onAllNodes(hasText(counted, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.choose(item: SemanticsMatcher) {
        onNode(item).performSemanticsAction(SemanticsActions.OnClick)
        waitUntil("the session", 30_000) { onAllNodes(show).fetchSemanticsNodes().size == 1 && onAllNodes(practise).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.rate() {
        val good = hasContentDescription("Good", substring = true) and hasClickAction()
        waitUntil("the ratings", 30_000) { onAllNodes(good).fetchSemanticsNodes().isNotEmpty() }
        onNode(good).performSemanticsAction(SemanticsActions.OnClick)
        waitUntil("the next card", 30_000) { onAllNodes(good).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, 30_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun study(directions: StudyDirections = StudyDirections.Both, width: Int = 360, height: Int = 740, font: Float = 1f, newPerDay: Int = 0, known: Boolean = true, frenchFirst: Boolean = true, test: DesktopComposeUiTest.(DesktopApp) -> Unit) =
        withDesktopApp({ pastSetup(it).copy(directions = directions, newPerDay = newPerDay, staggerDirections = frenchFirst) }, english = EnglishChoice.UK) { app ->
            if (known) seed(app)
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = font)) { Screens(app, launch = Launch.Study, onLaunchHandled = {}) } }
                waitUntil("the first card", 60_000) { onAllNodes(show).fetchSemanticsNodes().isNotEmpty() }
                waitForIdle()
                test(app)
            }
        }

    /** Eight words learned a while ago: four to review from French, three from English, and the rest later. */
    private fun seed(app: DesktopApp) = runBlocking {
        val study = app.container.study
        val now = nowMillis()
        val both = app.container.settings.current().copy(directions = StudyDirections.Both, newPerDay = 15)
        val words = study.buildQueue(both, now = now - 60 * DAY).map { it.entryId }.distinct().take(12)
        suspend fun answered(word: String, direction: Direction, daysAgo: Int) {
            val card = study.observeCards(word).first().first { it.direction == direction }
            study.grade(card, Rating.Easy, both, 1_000, now - daysAgo * DAY)
        }
        for ((n, word) in words.withIndex()) when {
            n < 4 -> answered(word, Direction.Recognition, 40)
            n < 7 -> answered(word, Direction.Production, 40)
            else -> answered(word, Direction.Recognition, 2)
        }
    }

    private companion object {
        const val DAY = 86_400_000L
        const val LATER = "A word’s English → French card comes at the earliest the day after you first see it in French. To change that, turn off “See the French first” in Settings, under Study."
    }
}
