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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Example
import app.ouilearn.core.deck.Level
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.AnswerMode
import app.ouilearn.data.db.Direction
import app.ouilearn.ui.Launch
import app.ouilearn.ui.MOST_LINKED
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** Going from word to word, there and back. *facile* and *difficile* are each other's opposite, so their pages lead round in a circle. */
@OptIn(ExperimentalTestApi::class)
class LinkedPagesTest {
    private val back = DirectNavigationEventInput()

    @Test
    fun backGoesOnePageAtATimeRoundACircle() = opened {
        circle(1..4)
        for (page in 3 downTo 1) {
            click("Back")
            waitFor(meaning(page))
            assertEquals(page >= 3, shows(LEAVE))
        }
        click("Back")
        waitFor(LIST)
    }

    @Test
    fun fromTheThirdPageOneButtonLeavesThemAll() = opened {
        circle(1..2)
        assertFalse(shows(LEAVE))
        circle(3..5)
        click(LEAVE)
        waitFor(LIST)
        // The next row counts from the start.
        circle(1..2)
        assertFalse(shows(LEAVE))
    }

    @Test
    fun aWordOfAnExampleIsPartOfTheRow() = opened {
        circle(1..3)
        val example = onAllNodes(hasText("C’est une question difficile.")).onFirst()
        openWordAt(example, 0.38f)
        click("Open the word")
        waitFor("une question")
        assertTrue(shows(LEAVE))
        click("Back")
        waitFor(meaning(3))
        // The word's sheet doesn't come back with the page.
        assertFalse(shows("Open the word"))
        click(LEAVE)
        waitFor(LIST)
    }

    @Test
    fun aLongRowKeepsItsLastPagesAndItsStart() = opened {
        circle(1..MOST_LINKED + 5)
        val last = MOST_LINKED + 5
        // The page in front took the place of the ones before it past the limit.
        click("Back")
        waitFor(meaning(MOST_LINKED - 1))
        circle(MOST_LINKED..last)
        click(LEAVE)
        waitFor(LIST)
    }

    /** A search opened over the row starts one of its own, and leaving that one leads back to the first. */
    @Test
    fun aSearchOverTheRowGoesBackToIt() = opened {
        circle(1..3)
        command(Key.K)
        onAllNodes(hasSetTextAction()).onFirst().performTextInput("complexe")
        click("complexe")
        waitFor("complex, complicated")
        assertFalse(shows(LEAVE))
        click("compliqué")
        waitFor("complicated, intricate, convoluted")
        click("difficile")
        waitFor(meaning(1))
        click(LEAVE)
        waitFor(LIST)
        click("Back")
        waitFor(meaning(3))
        assertTrue(shows(LEAVE))
        click("Back")
        waitFor(meaning(2))
        assertFalse(shows(LEAVE))
    }

    /** A card of one's own opened twice in a row and deleted on the second page: the first one has nothing left to show. */
    @Test
    fun aDeletedCardsOtherPagesCloseOnTheWayBack() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        fun card(term: String, meaning: String, example: String) =
            Entry(id = "", type = EntryType.Word, level = Level.A1, term = term, en = listOf(meaning), examples = listOf(Example(example, "An example.")))
        val ids = runBlocking {
            listOf(card("zibouille", "first of my own", "Zabouille !"), card("zabouille", "second of my own", "Zibouille !")).map { app.container.deck.own.save(it) }
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            fun follow(example: String, meaning: String) {
                val sentence = onAllNodes(hasText(example, substring = true)).onLast()
                openWordAt(sentence, 0.2f)
                click("Open the word")
                waitFor(meaning)
            }
            setContent { Screens(app, launch = Launch.LookUp("zibouille"), onLaunchHandled = {}) }
            click("zibouille")
            waitFor("first of my own")
            follow("Zabouille", "second of my own")
            follow("Zibouille", "first of my own")
            click("Delete")
            waitFor("Delete this card?")
            clickLast("Delete")
            waitFor("second of my own")
            assertEquals(null, runBlocking { app.container.deck.get(ids.first()) })
            click("Back")
            // The list, and not the empty page before it.
            waitUntil("the list", timeoutMillis = 30_000) { !shows("second of my own") && !shows("Edit") && onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    /** « subjonctif » is in the names of many constructions, and whoever types it wants the lesson's point first. */
    @Test
    fun aPointOfGrammarComesBeforeTheConstructionsNamedAfterIt() = opened {
        command(Key.K)
        onAllNodes(hasSetTextAction()).onFirst().performTextInput("subjonctif")
        waitFor("Subjonctif présent")
        waitForIdle()
        val top = { text: String -> onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().minOf { it.boundsInRoot.top } }
        assertTrue(top("Subjonctif présent") < top("+ subjonctif"), "the point is under the constructions")
    }

    /** The row beside a list goes back to the word it began on. Another tab ends it, since Browse then opens on its own page. */
    @Test
    fun aRowBesideAListEndsWithItsList() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("Search words, lessons, and texts")
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("difficile")
            // They open beside the list.
            circle(1..4)
            assertTrue(shows(LEAVE))
            paneBack()
            waitFor(meaning(3))
            clickLast("facile")
            waitFor(LEAVE)
            click(LEAVE)
            waitFor(LIST)
            // The word the row began on is still beside its list.
            waitFor(meaning(1))
            click("Add a note")
            // The page's field comes before the search's own.
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("comme difficult")
            command(Key.Two)
            waitUntil("Learn", timeoutMillis = 30_000) { !shows(LIST) }
            command(Key.Three)
            waitFor("Find by")
            assertFalse(shows(LIST) || shows(meaning(1)), "the search is open again")
            waitUntil("the note", timeoutMillis = 30_000) {
                runBlocking { app.container.deck.notesFor(listOf("lx-difficile-adj")).values.singleOrNull() } == "comme difficult"
            }
        }
    }

    /** A note on a word is typed as the learner leaves, on a page that is open twice. */
    @Test
    fun aHalfTypedNoteIsKeptOnEveryWayOut() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        fun note() = runBlocking { app.container.deck.notesFor(listOf("lx-difficile-adj")).values.singleOrNull() }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.LookUp("difficile"), onLaunchHandled = {}) }
            waitFor(LIST)
            circle(1..3)
            click("Add a note")
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("comme difficult")
            click(LEAVE)
            waitFor(LIST)
            waitUntil("the note", timeoutMillis = 30_000) { note() == "comme difficult" }
            circle(1..3)
            click("Edit note")
            onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("deux f")
            click("Back")
            click("Back")
            waitFor("deux f")
            assertEquals("deux f", note())
        }
    }

    /** A session waits at the same card, with its answer still shown. */
    @Test
    fun theRowLeadsBackToTheSessionItBeganIn() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        runBlocking { app.container.study.prioritise("lx-difficile-adj") }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Study, onLaunchHandled = {}) }
            click("Show answer")
            waitFor(GRADE)
            click("More options")
            click("Open full entry")
            waitFor("Add a note")
            circle(2..3)
            click(LEAVE)
            waitFor(GRADE)
            waitFor(meaning(1))
        }
    }

    /** The end of a session stands where it was left, read down to its last note, once a link of it has been followed. */
    @Test
    fun aNoteUnderAMissedWordLeadsBackToItsPlace() = withDesktopApp({ pastSetup(it).copy(firstDays = false, newPerDay = 0) }) { app ->
        runBlocking {
            val cards = app.container.data.database.cards()
            for (word in listOf("lx-rendre-verb", "lx-nombre-noun", "lx-billet-noun", "lx-savoir-verb")) {
                val card = cards.forEntry(word).first { it.direction == Direction.Recognition }
                cards.upsert(card.copy(state = CardState.Review, due = 1, stability = 5.0, difficulty = 5.0, reps = 3, lastReview = 1))
            }
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Study, onLaunchHandled = {}) }
            repeat(4) {
                click("Show answer")
                val again = hasContentDescription("Again", substring = true) and hasClickAction()
                waitUntil("the grades", timeoutMillis = 30_000) { onAllNodes(again).fetchSemanticsNodes().isNotEmpty() }
                onAllNodes(again).onFirst().performSemanticsAction(SemanticsActions.OnClick)
                waitForIdle()
            }
            // The foot of the page comes with the day's counts.
            waitFor("Stop for now")
            waitFor("retourner")
            waitForIdle()
            val page = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy)
            fun place() = onAllNodes(page).onFirst().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
            onAllNodes(page).onFirst().performSemanticsAction(SemanticsActions.ScrollBy) { val _ = it(0f, 9_000f) }
            waitForIdle()
            val left = place()
            assertTrue(left > 0)
            onAllNodes(hasText("retourner") and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
            waitFor("Add to my cards")
            click("Back")
            waitFor("Stop for now")
            waitForIdle()
            assertEquals(left, place())
        }
    }

    /** A word's page, read down to its end, stands there again after one of its links. « une place » has much at its end that other files say. */
    @Test
    fun aWordsPageKeepsItsPlaceUnderALink() = keepsItsPlace("place", at = "Topics", link = "siège", then = "un siège")

    /** So does the page of a grammar word, which ends with the notes written beside it. */
    @Test
    fun aGrammarWordsPageKeepsItsPlaceUnderANote() = keepsItsPlace("depuis", at = NOTE, link = NOTE, then = "More options", height = 560) { app ->
        repeat(3) { app.container.deck.notes.add(if (it == 0) NOTE else "Another note $it", "Since, or for a time that goes on.", links = listOf(NoteLinkKind.GrammarWord to "depuis")) }
    }

    /** The page of a common mistake ends with where to go next. */
    @Test
    fun aMistakesPageKeepsItsPlaceUnderALesson() =
        keepsItsPlace("faim", at = "Eat at a restaurant", link = "Eat at a restaurant", then = "More options", height = 560, through = "Avoir faim, soif, peur, raison")

    /** Opens the page of [word], or the one it leads to [through] a link, which ends with [at], goes to its end, follows [link] to a page with [then] on it, and comes back. */
    private fun keepsItsPlace(word: String, at: String, link: String, then: String, height: Int = 915, through: String? = null, before: suspend (DesktopApp) -> Unit = {}) =
        withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
            runBlocking { before(app) }
            runDesktopComposeUiTest(width = 412, height = height) {
                setContent { Screens(app, launch = Launch.LookUp(word), onLaunchHandled = {}) }
                val page = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy)
                fun place() = onAllNodes(page).onLast().fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
                click(word)
                through?.let { click(it) }
                waitFor(at)
                waitForIdle()
                onAllNodes(page).onLast().performSemanticsAction(SemanticsActions.ScrollBy) { val _ = it(0f, 9_000f) }
                waitForIdle()
                val left = place()
                assertTrue(left > 0)
                onAllNodes(hasText(link) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick)
                waitUntil("the other page", timeoutMillis = 30_000) { onAllNodes(hasText(then) or hasContentDescription(then)).fetchSemanticsNodes().isNotEmpty() }
                waitForIdle()
                click("Back")
                waitFor(at)
                waitForIdle()
                assertEquals(left, place())
            }
        }

    /** The other words of a card open once it is answered. What was typed, its verdict, and the place on the page wait. */
    @Test
    fun anAnsweredCardOpensItsOtherWords() = withDesktopApp({ pastSetup(it).copy(firstDays = false, answerMode = AnswerMode.Type) }) { app ->
        runBlocking { app.container.study.prioritise("lx-difficile-adj") }
        runDesktopComposeUiTest(width = 360, height = 640) {
            fun place() = onAllNodes(hasText("facile")).onFirst().fetchSemanticsNode().boundsInRoot.top
            setContent { Screens(app, launch = Launch.Study, onLaunchHandled = {}) }
            waitFor("difficile")
            assertFalse(shows("facile"))
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("difficult")
            click("Check")
            waitFor(GRADE)
            waitUntil("the opposite opens", timeoutMillis = 30_000) { onAllNodes(hasText("facile") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(hasText("facile")).onFirst().performScrollTo()
            waitForIdle()
            val before = place()
            circle(2..2)
            assertFalse(shows(GRADE))
            click("Back")
            waitFor(GRADE)
            waitFor("Right")
            waitForIdle()
            assertEquals(before, place(), 1f)
            click(GRADE)
            waitUntil("the next card", timeoutMillis = 30_000) { !shows(GRADE) }
            val answered = runBlocking { app.container.study.cards("lx-difficile-adj") }.filter { it.reps > 0 }
            assertEquals(listOf(Direction.Recognition to 1), answered.map { it.direction to it.reps })
        }
    }

    /** Keys and a second tap while the other word slides in, and keys on its page, grade nothing. Back is the same card. */
    @Test
    fun nothingPressedOnTheOtherWordsPageGradesTheCard() {
        for (width in listOf(360, 1440)) withDesktopApp({ pastSetup(it).copy(firstDays = false, animations = true) }) { app ->
            runBlocking { app.container.study.prioritise("lx-difficile-adj") }
            fun answered() = runBlocking { app.container.study.cards("lx-difficile-adj") }.sumOf { it.reps }
            runDesktopComposeUiTest(width = width, height = 800) {
                fun press(key: Key) = onRoot().performKeyInput { pressKey(key) }
                setContent { Screens(app, launch = Launch.Study, onLaunchHandled = {}) }
                waitFor("difficile")
                waitForIdle()
                press(Key.Spacebar)
                waitFor(GRADE)
                val other = hasText("facile") and hasClickAction()
                waitUntil("the opposite opens", timeoutMillis = 30_000) { onAllNodes(other).fetchSemanticsNodes().isNotEmpty() }
                onAllNodes(other).onFirst().performScrollTo()
                assertFalse(shows("Back"))
                mainClock.autoAdvance = false
                onAllNodes(other).onFirst().performTouchInput { click() }
                // The other word slides in, with the card still beside it. Its bar is there from the start, while its
                // text is read meanwhile and can come after the slide, which goes by the clock of the test.
                waitUntil("both pages", timeoutMillis = 30_000) { mainClock.advanceTimeByFrame(); shows("Back") && shows(GRADE) }
                press(Key.Three)
                onAllNodes(other).onFirst().performTouchInput { click() }
                mainClock.advanceTimeByFrame()
                press(Key.Enter)
                mainClock.autoAdvance = true
                waitFor(meaning(2))
                waitForIdle()
                listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Enter, Key.Spacebar).forEach(::press)
                waitForIdle()
                assertEquals(0, answered())
                click("Back")
                waitFor(GRADE)
                assertTrue(shows("difficile"))
                press(Key.Three)
                waitUntil("the answer is saved", timeoutMillis = 30_000) { answered() == 1 }
            }
        }
    }

    private fun DesktopComposeUiTest.command(key: Key) {
        onRoot().performKeyInput { withKeyDown(commandKey) { pressKey(key) } }
        waitForIdle()
    }

    @Test
    fun besideAListTheRowKeepsToItsPane() = opened(width = 1440) {
        circle(1..2)
        // The list is still there, and the word picked in it is the page the row began on.
        assertTrue(shows(LIST))
        assertFalse(shows(LEAVE))
        circle(3..4)
        click(LEAVE)
        waitFor(meaning(1))
        assertTrue(shows(LIST))
        circle(2..3)
        for (page in 2 downTo 1) {
            paneBack()
            waitFor(meaning(page))
        }
        assertEquals(1, onAllNodes(hasContentDescription("Back")).fetchSemanticsNodes().size)
        // Esc and a back swipe take the pane's pages first, then the list.
        circle(2..2)
        runOnIdle { back.backCompleted() }
        waitFor(meaning(1))
        assertTrue(shows(LIST))
        // Picking the word in the list goes back to it from wherever its links led.
        circle(2..2)
        onAllNodes(hasText("difficile") and hasClickAction() and !hasSetTextAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitFor(meaning(1))
        assertEquals(1, onAllNodes(hasContentDescription("Back")).fetchSemanticsNodes().size)
    }

    /** What Android puts aside when it closes the app holds the word beside the list, not every one looked at before it. */
    @Test
    fun walkingThroughTheListLeavesNothingBehind() = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        val saved = SaveableStateRegistry(null) { true }
        fun keysIn(value: Any?): List<String> = when (value) {
            is Map<*, *> -> value.flatMap { (key, inside) -> listOf(key.toString()) + keysIn(inside) }
            is Iterable<*> -> value.flatMap(::keysIn)
            is State<*> -> keysIn(value.value)
            else -> emptyList()
        }
        /** The words whose pages are still among what is saved. */
        fun kept() = keysIn(saved.performSave()).count { "word:" in it }
        runDesktopComposeUiTest(width = 1440, height = 915) {
            setContent {
                CompositionLocalProvider(LocalSaveableStateRegistry provides saved) {
                    Screens(app, launch = Launch.LookUp("faire"), onLaunchHandled = {})
                }
            }
            waitFor(LIST)
            click("faire")
            fun walk(key: Key, times: Int) = repeat(times) {
                onRoot().performKeyInput { pressKey(key) }
                waitForIdle()
            }
            walk(Key.DirectionDown, 1)
            val once = runOnIdle { kept() }
            assertTrue(once > 0, "nothing of the word beside the list is saved")
            walk(Key.DirectionDown, 12)
            walk(Key.DirectionUp, 12)
            assertEquals(once, runOnIdle { kept() }, "it grows with each word")
        }
    }

    /** Opens the pages numbered [pages]: the odd ones are *difficile*, from the list first, the even ones *facile*. */
    private fun DesktopComposeUiTest.circle(pages: IntRange) = pages.forEach {
        val name = if (it % 2 == 1) "difficile" else "facile"
        // Beside a list, the word's own row there has the same name, and the page's link comes a moment after the page.
        val inList = if (name == "difficile" && shows(LIST)) 1 else 0
        if (it > 1) waitUntil("the link to $name", timeoutMillis = 30_000) { onAllNodes(button(name)).fetchSemanticsNodes().size > inList }
        if (it > 1) clickLast(name) else click(name)
        waitFor(meaning(it))
    }

    private fun meaning(page: Int) = if (page % 2 == 1) "choosy, fussy, picky" else "easy, simple"

    private fun opened(width: Int = 412, test: DesktopComposeUiTest.() -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false) }) { app ->
        runDesktopComposeUiTest(width = width, height = 915) {
            setContent {
                val dispatcher = LocalNavigationEventDispatcherOwner.current!!.navigationEventDispatcher
                DisposableEffect(dispatcher) {
                    dispatcher.addInput(back)
                    onDispose { dispatcher.removeInput(back) }
                }
                Screens(app, launch = Launch.LookUp("difficile"), onLaunchHandled = {})
            }
            waitFor(LIST)
            test()
        }
    }

    private fun DesktopComposeUiTest.shows(text: String) =
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    /**
     * Taps the word [across] a sentence until its sheet is there: words can be tapped once the word list is
     * read, and what loads above the sentence meanwhile moves it away. Each tap has time to open the sheet,
     * since another one starts it over.
     */
    private fun DesktopComposeUiTest.openWordAt(sentence: SemanticsNodeInteraction, across: Float) {
        val end = System.nanoTime() + 30_000_000_000
        while (!shows("Open the word")) {
            assertTrue(System.nanoTime() < end, "the word's sheet didn't open")
            sentence.performScrollTo()
            sentence.performTouchInput { click(Offset(width * across, height / 2f)) }
            val next = System.nanoTime() + 2_000_000_000
            waitUntil("the word's sheet, or time for another tap", timeoutMillis = 30_000) { shows("Open the word") || System.nanoTime() > next }
        }
    }

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 30_000) { shows(text) }

    /** The arrow of the pane, which is to the right of the list's own. */
    private fun DesktopComposeUiTest.paneBack() {
        val arrows = onAllNodes(hasContentDescription("Back") and hasClickAction())
        val lefts = arrows.fetchSemanticsNodes().map { it.boundsInRoot.left }
        arrows[lefts.indexOf(lefts.max())].performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun DesktopComposeUiTest.clickLast(name: String) = click(name) { onLast() }

    private fun button(name: String) = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()

    private fun DesktopComposeUiTest.click(name: String, which: SemanticsNodeInteractionCollection.() -> SemanticsNodeInteraction = { onFirst() }) {
        val button = button(name)
        waitUntil(name, timeoutMillis = 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        val _ = runCatching { onAllNodes(button).which().performScrollTo() }
        onAllNodes(button).which().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private companion object {
        const val LEAVE = "Back to where you started"

        const val NOTE = "How long it has been"

        /** One of the grades a session offers once the answer shows. */
        const val GRADE = "Again, comes back in 1 minute"

        /** The search field of the list the row starts on. */
        const val LIST = "Clear search"
    }
}
