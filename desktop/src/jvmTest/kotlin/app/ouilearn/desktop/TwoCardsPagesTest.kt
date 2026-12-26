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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.Settings
import app.ouilearn.data.db.Direction
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * What an update leaves behind, on the pages: a card of the learner's own for a word that the deck has now,
 * and cards that an earlier version paused.
 */
@OptIn(ExperimentalTestApi::class)
class TwoCardsPagesTest {
    private val past: (Settings) -> Settings = { pastSetup(it).copy(firstDays = false) }

    /** « la valise », made by the learner and answered once, beside the deck's « valise ». */
    private fun ownCard(app: DesktopApp, english: String = "travelling bag, suitcase"): String = runBlocking {
        val container = app.container
        val id = container.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.B1, term = "valise", en = listOf(english), gender = Gender.Feminine, notes = "from my class"))
        val card = container.study.cards(id).single { it.direction == Direction.Recognition }
        container.study.grade(card, Rating.Good, container.settings.current(), durationMs = 1000)
        id
    }

    private fun reps(app: DesktopApp, id: String) = runBlocking { app.container.study.cards(id) }.sumOf { it.reps }
    private fun note(app: DesktopApp, id: String) = runBlocking { app.container.deck.notesFor(listOf(id)).values.singleOrNull() }

    @Test
    fun theLearnersCardBecomesTheDecks() = withDesktopApp(past) { app ->
        val own = ownCard(app)
        val deck = assertNotNull(runBlocking { app.container.deck.observeSame(own).first() }).deck.id
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.LookUp("valise"), onLaunchHandled = {}) }
            pick("travelling bag, suitcase")
            waitFor(JOIN)
            assertEquals(0, reps(app, deck), "nothing happens without a tap")
            // Half a note is part of what the learner wrote.
            click("Add a note")
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("à roulettes")
            click(JOIN)
            waitFor("The two cards are now one")
            waitUntil("the deck's page", timeoutMillis = 30_000) { !shows(JOIN) && !shows("Edit") && shows("à roulettes") }
            assertEquals(1, reps(app, deck))
            assertEquals("à roulettes\n\nune valise = travelling bag, suitcase\n\nfrom my class", note(app, deck))
            assertNull(runBlocking { app.container.deck.get(own) })

            click("Undo")
            waitFor(JOIN)
            assertEquals(listOf(1, 0), listOf(reps(app, own), reps(app, deck)))
            assertEquals(listOf("à roulettes", null), listOf(note(app, own), note(app, deck)))

            // From the deck's page, which stays.
            click(JOIN)
            waitUntil("joined again", timeoutMillis = 30_000) { !shows(JOIN) && reps(app, deck) == 1 }
            click("Back")
            waitFor("Clear search")
        }
    }

    /** Beside a list too, the deck's page takes the place of the one that went. */
    @Test
    fun besideAListTheOtherCardOpensInThePane() = withDesktopApp(past) { app ->
        val own = ownCard(app)
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = Launch.LookUp("valise"), onLaunchHandled = {}) }
            pick("travelling bag, suitcase")
            click(JOIN)
            waitUntil("the deck's page", timeoutMillis = 30_000) { !shows(JOIN) && !shows("Edit") && shows("from my class") }
            assertTrue(shows("Clear search"))
            assertNull(runBlocking { app.container.deck.get(own) })
        }
    }

    @Test
    fun anotherMeaningIsNotOffered() = withDesktopApp(past) { app ->
        val own = ownCard(app, english = "a stroke of luck")
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.LookUp("valise"), onLaunchHandled = {}) }
            pick("a stroke of luck")
            waitForIdle()
            assertFalse(shows(JOIN))
            assertNull(runBlocking { app.container.deck.observeSame(own).first() })
        }
    }

    /** A card brought back with Undo is a card like before: a note written on its page is kept. */
    @Test
    fun aNoteOnACardBroughtBackIsKept() = withDesktopApp(past) { app ->
        val own = ownCard(app, english = "a stroke of luck")
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = Launch.LookUp("valise"), onLaunchHandled = {}) }
            pick("a stroke of luck")
            click("Delete")
            waitFor("Delete this card?")
            click("Delete") { onLast() }
            click("Undo")
            waitUntil("the card", timeoutMillis = 30_000) { runBlocking { app.container.deck.get(own) } != null }
            pick("a stroke of luck")
            click("Add a note")
            onAllNodes(hasSetTextAction()).onLast().performTextInput("un coup de chance")
            click("Done")
            waitUntil("the note", timeoutMillis = 30_000) { note(app, own) == "un coup de chance" }
        }
    }

    private val inQuebec: (Settings) -> Settings = { past(it).copy(region = Region.Quebec, studyOtherRegion = false) }

    /** Answers « canoë » and « flemme », which were for both regions until an update marked them France. */
    private fun startPaused(app: DesktopApp) = runBlocking {
        for (id in listOf("lx-canoe-noun", "lx-flemme-noun")) {
            val card = app.container.study.cards(id).single { it.direction == Direction.Recognition }
            app.container.study.grade(card, Rating.Easy, app.container.settings.current(), durationMs = 1000)
        }
    }

    private fun priorities(app: DesktopApp) = runBlocking { listOf("lx-canoe-noun", "lx-flemme-noun").map { id -> app.container.study.cards(id).maxOf { it.priority } } }

    @Test
    fun todayNamesTheCardsAnUpdatePaused() = withDesktopApp(inQuebec) { app ->
        startPaused(app)
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("2 cards you had started have paused")
            click("Show the cards")
            waitFor("canoe")
            waitFor("laziness")
            assertEquals(listOf(0, 0), priorities(app))
            click("Keep them")
            waitUntil("the question is answered", timeoutMillis = 30_000) { !shows("have paused") }
            assertTrue(priorities(app).all { it > 0 })
            assertTrue(runBlocking { app.container.study.cards("lx-canoe-noun") }.any { it.state == CardState.Review }, "with the memory it had")
            assertEquals(emptySet(), runBlocking { app.container.settings.current() }.declinedOffers)
        }
    }

    @Test
    fun cardsLeftPausedAreNotAskedAboutAgain() = withDesktopApp(inQuebec) { app ->
        startPaused(app)
        runDesktopComposeUiTest(width = 360, height = 640) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Leave them paused")
            waitUntil("the question is answered", timeoutMillis = 30_000) { !shows("have paused") }
            assertEquals(listOf(0, 0), priorities(app))
            assertNull(runBlocking { app.container.deck.paused.offer() })
        }
    }

    private fun DesktopComposeUiTest.shows(text: String) =
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 30_000) { shows(text) }

    /** Opens, of the results for « valise », the learner's own, which means [english]. */
    private fun DesktopComposeUiTest.pick(english: String) {
        val results = onAllNodes(hasText(english, substring = true) and hasClickAction() and !hasSetTextAction())
        waitUntil("the learner's card in the list", timeoutMillis = 30_000) { results.fetchSemanticsNodes().isNotEmpty() }
        results.onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitFor("Edit")
    }

    private fun DesktopComposeUiTest.click(name: String, which: SemanticsNodeInteractionCollection.() -> SemanticsNodeInteraction = { onFirst() }) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil(name, timeoutMillis = 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        val _ = runCatching { onAllNodes(button).which().performScrollTo() }
        onAllNodes(button).which().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private companion object {
        const val JOIN = "Join the two cards"
    }
}
