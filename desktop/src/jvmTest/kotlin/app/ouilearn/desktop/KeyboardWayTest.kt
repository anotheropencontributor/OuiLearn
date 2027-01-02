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

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.ouilearn.data.Autoplay
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.data.RailSide
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The way through the whole app with the keyboard alone: where it stands after going back, and how it crosses to a page beside its list. */
@OptIn(ExperimentalTestApi::class)
class KeyboardWayTest {
    private val back = DirectNavigationEventInput()

    @Test
    fun goingBackReturnsToTheTileItLeft() = inApp {
        waitFor("Conjugation")
        tabTo("Conjugation")
        press(Key.Enter)
        waitFor("Recommended for A1")
        waitFor("Start")
        escape()
        waitUntilFocused("Conjugation")
        press(Key.Tab)
        assertContains(focused(), "Le or la?")
    }

    /** Its choices take the page's place without being a page of their own, and so does what a step of a routine is chosen from. */
    @Test
    fun goingBackFromTheChoicesReturnsToTheButtonThatOpenedThem() = inApp {
        waitFor("Conjugation")
        tabTo("Conjugation")
        press(Key.Enter)
        waitFor("Recommended for A1")
        tabTo("Change")
        press(Key.Enter)
        waitUntil("the choices", timeoutMillis = 30_000) { !shows("Recommended for A1") }
        press(Key.Tab)
        escape()
        waitUntilFocused("Change")
    }

    @Test
    fun arrowsWalkAWordListAndEnterGoesIntoTheWord() = inApp(Launch.LookUp("faire")) {
        waitFor("Pick a word in the list to see it here.")
        waitForRow("faire, to do")
        tabTo("faire, to do")
        press(Key.DirectionDown)
        val second = focused()
        assertTrue("faire, to do" !in second)
        press(Key.DirectionDown)
        val third = focused()
        assertTrue(third != second)
        press(Key.DirectionUp)
        assertEquals(second, focused())
        press(Key.Enter)
        waitUntil("the word's page", timeoutMillis = 30_000) { focused() != second }
        escape()
        waitUntilFocused(second)
        press(Key.F6)
        assertTrue(focused() != second)
        press(Key.F6)
        assertEquals(second, focused())
    }

    @Test
    fun theSearchHandsOverToItsResults() = inApp {
        waitFor("Conjugation")
        press(Key.F, commandKey)
        onNode(hasSetTextAction()).performTextInput("maison")
        waitForRow("une maison")
        press(Key.DirectionDown)
        waitUntilFocused("une maison")
        press(Key.Enter)
        waitFor("Add to my cards")
        press(Key.Enter)
        waitUntil("the word's page", timeoutMillis = 30_000) { focused().isNotEmpty() && "une maison" !in focused() }
    }

    @Test
    fun holdingEnterChecksAnAnswerAndStaysOnIt() = inApp {
        waitFor("Conjugation")
        click("Conjugation")
        click("Start")
        // A beginner chooses a form until they ask to type.
        waitFor("Type the answers instead")
        click("Type the answers instead")
        waitFor("Check")
        onNode(hasSetTextAction()).performTextInput("je")
        onAllNodes(isRoot()).onFirst().performKeyInput {
            keyDown(Key.Enter)
            advanceEventTime(3_000)
            keyUp(Key.Enter)
        }
        waitFor("Not quite")
        press(Key.Enter)
        waitFor("Check")
    }

    /** The question moves aside for its answer in a low window, and the keyboard still goes on from there. */
    @Test
    fun enterGoesOnFromAnAnswerBesideItsQuestion() = inApp(width = 900, height = 440, autoplay = Autoplay.Never) {
        waitFor("Conjugation")
        click("Conjugation")
        click("Start")
        waitFor("Type the answers instead")
        press(Key.DirectionDown)
        press(Key.Enter)
        waitFor("Next")
        assertTrue(onNode(hasText("Next") and hasClickAction()).fetchSemanticsNode().positionInRoot.x > 450f, "the answer is beside the question")
        press(Key.Enter)
        waitFor("Type the answers instead")
        // Under a long question it is out of the window at first.
        onNode(hasText("Type the answers instead") and hasClickAction()).performScrollTo().performClick()
        waitFor("Check")
        onNode(hasSetTextAction()).performTextInput("je")
        onAllNodes(isRoot()).onFirst().performKeyInput {
            keyDown(Key.Enter)
            advanceEventTime(3_000)
            keyUp(Key.Enter)
        }
        waitFor("Not quite")
        press(Key.Enter)
        waitFor("Check")
    }

    @Test
    fun theMenuKeyOpensTheMenuOfTheCard() = inApp(Launch.Study) {
        waitFor("Show answer")
        press(Key.F10, Key.ShiftLeft)
        waitFor("Open full entry")
    }

    /** The meaning of a word lies over the answered card, and its keys aren't the card's. */
    @Test
    fun aKeyPressedOverAMeaningGradesNothing() = inApp(Launch.Study) {
        fun meanings() = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)).fetchSemanticsNodes()
            .flatMap { it.config[SemanticsActions.CustomActions] }.filter { it.label.startsWith("Meaning of ") }
        waitFor("Show answer")
        press(Key.Spacebar)
        waitUntil("the words of the example can be tapped", timeoutMillis = 30_000) { meanings().isNotEmpty() }
        val before = meanings().map { it.label }
        runOnIdle { meanings().first().action() }
        waitFor("Open the word")
        press(Key.Three)
        waitForIdle()
        escape()
        waitForIdle()
        assertEquals(before, meanings().map { it.label })
    }

    @Test
    fun tabGoesFromTheFrenchPastTheAccentsToTheEnglish() = inApp {
        click("Browse")
        click("Add a card")
        onNode(hasSetTextAction() and hasText("French")).performClick()
        press(Key.Tab)
        assertContains(focused(), "English")
        press(Key.Tab, Key.ShiftLeft)
        assertContains(focused(), "œ")
    }

    @Test
    fun arrowsMoveBetweenTheChoicesOfASetting() = inApp {
        click("Settings")
        tabTo("Your French, France")
        press(Key.Enter)
        waitUntilFocused("France")
        press(Key.DirectionDown)
        waitUntilFocused("Québec")
        press(Key.DirectionUp)
        press(Key.DirectionDown)
        press(Key.Enter)
        waitForRow("Your French, Québec")
    }

    @Test
    fun escapeComesBackToTheRowTheWordsPageHasMovedTo() = inApp(Launch.LookUp("faire")) {
        waitForRow("faire, to do")
        tabTo("faire, to do")
        press(Key.DirectionDown)
        val first = focused()
        press(Key.Enter)
        waitUntil("the word's page", timeoutMillis = 30_000) { focused() != first }
        // The list goes on by a row, and the page with it. The keyboard stays in the page.
        press(Key.DirectionDown)
        waitUntil("the next word's page", timeoutMillis = 30_000) { focused().isNotEmpty() }
        assertTrue(first !in focused())
        escape()
        waitUntil("the row below", timeoutMillis = 30_000) { focused().isNotEmpty() && focused() != first }
        press(Key.DirectionUp)
        assertEquals(first, focused())
    }

    @Test
    fun escapeComesBackToTheListWhenTheButtonPressedIsGone() = inApp {
        click("Browse")
        click("Situations")
        waitForRow("Saying hello")
        tabTo("Saying hello")
        press(Key.Enter)
        waitUntil("the page beside", timeoutMillis = 30_000) { "Saying hello" !in focused() }
        // Tab would go past the button and through the list while the page is still being read.
        waitForRow("new expressions to my cards")
        tabTo("new expressions to my cards")
        press(Key.Enter)
        waitUntil("the button to go", timeoutMillis = 30_000) { focused().isEmpty() }
        escape()
        waitUntilFocused("Saying hello")
    }

    @Test
    fun theCultureBarAndItsPageKeepThePlace() = inApp {
        click("Learn")
        click("Reading")
        waitForRow("and a joke")
        tabTo("and a joke")
        press(Key.Enter)
        waitFor("See all")
        assertContains(focused(), "Culture")
        tabTo("See all")
        press(Key.Enter)
        waitFor("How people live")
        tabTo("Add to Today")
        press(Key.Enter)
        waitFor("Added to Today")
        // Each button goes once it is pressed, and the keyboard goes on to what comes after it.
        waitUntilFocused("Add to your routine")
        press(Key.Enter)
        waitFor("Added to your routine")
        waitUntilFocused("Une fin de semaine au chalet")
        escape()
        waitUntilFocused("See all")
    }

    @Test
    fun theWordsOfASentenceArePickedWithoutLosingThePlace() = inApp {
        click("Start the lesson")
        click("Practise (9 questions)")
        repeat(9) {
            waitUntil("a question", timeoutMillis = 30_000) { shows("Fill the gap") || shows("Pick the best answer") || shows(EXTRA_WORD) }
            if (!shows(EXTRA_WORD)) {
                press(Key.One)
                press(Key.Enter)
            }
        }
        waitFor(EXTRA_WORD)
        tabTo("More options")
        press(Key.Tab)
        val words = mutableListOf(focused())
        while ("Check" !in words.last()) {
            press(Key.Enter)
            words += focused()
            assertTrue(words.last().isNotEmpty() && words.size < 12, "$words")
        }
        assertEquals(words.distinct(), words)
        press(Key.Tab, Key.ShiftLeft)
        assertContains(focused(), "Start again")
        press(Key.Enter)
        assertEquals(words.first(), focused())
    }

    @Test
    fun aPageInsideAnotherGivesThePlaceBackToo() = inApp(width = 560) {
        click("Settings")
        tabTo("Appearance")
        press(Key.Enter)
        waitFor("Theme")
        escape()
        waitUntilFocused("Appearance")
        press(Key.Tab)
        assertContains(focused(), "Motion")
    }

    @Test
    fun shiftTabGoesFromTheTopOfAPageToItsEnd() = inApp {
        click("Conjugation")
        waitFor("Recommended for A1")
        tabTo("Back")
        press(Key.Tab, Key.ShiftLeft)
        press(Key.Tab, Key.ShiftLeft)
        assertTrue(focused().isNotEmpty() && "Back" !in focused(), focused())
    }

    @Test
    fun aHeldEnterTurnsOnePageOfTheTour() = inApp(tour = true) {
        waitUntil("the keyboard on the tour", timeoutMillis = 30_000) {
            onAllNodes(isFocused() and hasAnyDescendant(hasText("1 of 7"))).fetchSemanticsNodes().isNotEmpty()
        }
        onAllNodes(isRoot()).onLast().performKeyInput {
            keyDown(Key.Enter)
            advanceEventTime(2_000)
            keyUp(Key.Enter)
        }
        waitFor("2 of 7")
        // Back goes with the first page, and the keys stay with the tour.
        tabTo("Back")
        press(Key.Enter)
        waitFor("1 of 7")
        press(Key.DirectionRight)
        waitFor("2 of 7")
    }

    @Test
    fun arrowsGoThroughTodayAndTheSidebar() = inApp {
        waitFor("Conjugation")
        fun arrow(key: Key, to: String) {
            press(key)
            assertContains(focused(), to)
        }
        arrow(Key.DirectionDown, "Study")
        arrow(Key.DirectionRight, "Start the lesson")
        arrow(Key.DirectionLeft, "Study")
        arrow(Key.DirectionDown, "Conjugation")
        arrow(Key.DirectionRight, "Le or la?")
        arrow(Key.DirectionLeft, "Conjugation")
        arrow(Key.DirectionLeft, "Today")
        arrow(Key.DirectionDown, "Learn")
        press(Key.DirectionRight)
        waitUntilFocused("Conjugation")
        press(Key.Enter)
        waitFor("Recommended for A1")
        waitFor("Start")
        escape()
        waitUntilFocused("Conjugation")
    }

    @Test
    fun aClickEndsTheSelectionButNotTheWriting() = inApp {
        waitFor("Conjugation")
        press(Key.DirectionDown)
        assertContains(focused(), "Study")
        clickAt(860f, 360f)
        assertEquals("", focused())
        press(Key.DirectionDown)
        assertTrue(focused().isNotEmpty() && "Study" !in focused(), focused())
        press(Key.F, commandKey)
        waitUntilFocused("Search")
        val field = focused()
        onNode(hasSetTextAction()).performTextInput("m")
        clickAt(700f, 890f)
        assertContains(focused(), field.substringBefore(","))
    }

    @Test
    fun arrowsScrollALessonAndSelectNothing() = inApp {
        click("Start the lesson")
        waitFor("Practise (9 questions)")
        fun tops() = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes().map { it.positionInRoot.y }
        val before = tops()
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        assertEquals("", focused())
        assertNotEquals(before, tops())
        press(Key.DirectionUp)
        press(Key.DirectionUp)
        // The list has kept a paragraph below that it didn't have at first.
        assertTrue(tops().containsAll(before))
    }

    @Test
    fun arrowsReachTheTabsUnderANarrowWindow() = inApp(width = 500) {
        waitFor("Conjugation")
        repeat(40) { if ("Today" !in focused()) press(Key.DirectionDown) }
        assertContains(focused(), "Today")
        press(Key.DirectionRight)
        assertContains(focused(), "Learn")
        press(Key.DirectionUp)
        waitUntil("the page", timeoutMillis = 30_000) { focused().isNotEmpty() && "Learn" !in focused() }
    }

    @Test
    fun arrowsWorkInADialogOpenedByAClick() = inApp {
        click("Settings")
        click("Interface language")
        waitFor("Cancel")
        press(Key.DirectionDown)
        assertContains(focused(), "English")
        press(Key.DirectionDown)
        assertContains(focused(), "Français (France)")
    }

    @Test
    fun tabGoesOnFromWhereAClickEndedTheSelection() = inApp {
        waitFor("Conjugation")
        tabTo("Conjugation")
        clickAt(860f, 360f)
        assertEquals("", focused())
        press(Key.Tab)
        assertContains(focused(), "Le or la?")
    }

    @Test
    fun arrowsReachTheTabsOnTheRight() = inApp(tabs = RailSide.Right) {
        waitFor("Conjugation")
        press(Key.DirectionDown)
        repeat(5) { if ("Today" !in focused()) press(Key.DirectionRight) }
        assertContains(focused(), "Today")
        press(Key.DirectionDown)
        assertContains(focused(), "Learn")
        press(Key.DirectionLeft)
        waitUntil("the page", timeoutMillis = 30_000) { focused().isNotEmpty() && "Learn" !in focused() }
    }

    @Test
    fun arrowsComeBackFromTheFiltersAndTheTabsToTheWords() = inApp(Launch.LookUp("ma")) {
        waitForRow("maison, ")
        press(Key.DirectionDown)
        val first = focused()
        press(Key.DirectionUp)
        assertContains(focused(), "Filters")
        press(Key.DirectionDown)
        assertEquals(first, focused())
        press(Key.DirectionLeft)
        assertContains(focused(), "Today")
        press(Key.DirectionDown)
        assertContains(focused(), "Learn")
    }

    /** Or Space would play the next word's sound, and not show its answer. */
    @Test
    fun aGradeEndsTheSelectionOnTheCard() = inApp(Launch.Study) {
        waitFor("Show answer")
        press(Key.Spacebar)
        waitUntil("the grades", timeoutMillis = 30_000) { !shows("Show answer") }
        press(Key.DirectionDown)
        assertTrue(focused().isNotEmpty())
        press(Key.Three)
        waitFor("Show answer")
        assertEquals("", focused())
        press(Key.Spacebar)
        waitUntil("the grades", timeoutMillis = 30_000) { !shows("Show answer") }
    }

    /** A button clicked with the mouse keeps the focus without a frame, and Space used to press it again. */
    @Test
    fun spaceAfterAClickOnUndoShowsTheAnswer() = inApp(Launch.Study) {
        repeat(2) { gradeByKey() }
        click("Undo")
        waitFor("Show answer")
        assertTrue(canUndo(), "one of the two answers is left")
        showAnswer()
        assertTrue(canUndo())
        // Nor does it press Undo on the card's other side.
        click("Undo")
        waitFor("Show answer")
        assertTrue(!canUndo())
    }

    @Test
    fun spaceOnlyShowsTheAnswerAfterAClickOnAGrade() = inApp(Launch.Study) {
        waitFor("Show answer")
        click("Show answer")
        waitForGrades()
        onNode(hasContentDescription("Good", substring = true) and hasClickAction()).performClick()
        waitForIdle()
        waitFor("Show answer")
        press(Key.Spacebar)
        waitForGrades()
        repeat(2) { press(Key.Spacebar) }
        press(Key.Enter)
        assertTrue(!shows("Show answer"), "neither key grades")
        click("Listen")
        press(Key.Spacebar)
        assertTrue(!shows("Show answer"))
    }

    @Test
    fun undoReachedWithTheKeyboardIsPressedWithSpace() = inApp(Launch.Study) {
        repeat(2) { gradeByKey() }
        // Also after a click.
        click("Undo")
        waitFor("Show answer")
        assertTrue(canUndo())
        press(Key.Tab, Key.ShiftLeft)
        tabTo("Undo")
        undoAll { press(Key.Spacebar) }
        assertTrue(shows("Show answer"))
    }

    /** The cursor is in the next card's field by then, and a field keeps the key for what was typed in it. */
    @Test
    fun undoWorksWhileAnswersAreTyped() = inApp(Launch.Study) {
        gradeByKey()
        press(Key.T, commandKey)
        waitUntilCursor()
        type("x")
        press(Key.Z, commandKey)
        assertTrue(canUndo(), "the letter goes first")
        gradeTyped()
        undoAll { press(Key.Z, commandKey) }
    }

    /** The keys gave the tile its frame, so the click made on the page in between has no say. */
    @Test
    fun aFrameThatComesBackAfterAClickKeepsEnter() = inApp {
        waitFor("Conjugation")
        tabTo("Conjugation")
        press(Key.Enter)
        waitFor("Recommended for A1")
        waitFor("Start")
        clickAt(860f, 890f)
        escape()
        waitUntilFocused("Conjugation")
        press(Key.Enter)
        waitUntil("the tile's page or the cards", timeoutMillis = 30_000) { shows("Look one up") || shows("Show answer") }
        assertTrue(shows("Look one up"), "Enter opens what has the frame")
    }

    @Test
    fun enterStartsTheCardsAfterAClickOnToday() = inApp {
        waitFor("Conjugation")
        click("Browse")
        click("Today")
        waitFor("Conjugation")
        press(Key.Enter)
        waitFor("Show answer")
    }

    @Test
    fun theNumberPadOpensThePages() = inApp {
        waitFor("Conjugation")
        press(Key.NumPad5, commandKey)
        waitFor("Appearance")
        press(Key.NumPad1, commandKey)
        waitFor("Conjugation")
    }

    private fun DesktopComposeUiTest.gradeByKey() {
        waitFor("Show answer")
        showAnswer()
        press(Key.Three)
        waitFor("Show answer")
    }

    private fun DesktopComposeUiTest.gradeTyped() {
        waitUntilCursor()
        type("x")
        click("Check")
        waitForGrades()
        press(Key.One)
        waitUntilCursor()
    }

    private fun DesktopComposeUiTest.type(text: String) = onAllNodes(hasSetTextAction() and isFocused()).onFirst().performTextInput(text)

    private fun DesktopComposeUiTest.waitUntilCursor() =
        waitUntil("the cursor in the field", timeoutMillis = 30_000) { onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().isNotEmpty() }

    private fun DesktopComposeUiTest.showAnswer() {
        press(Key.Spacebar)
        waitForGrades()
    }

    private fun DesktopComposeUiTest.waitForGrades() = waitUntil("the grades", timeoutMillis = 30_000) { !shows("Show answer") }

    /** Goes back to the first card. While one undo is being saved, the app ignores the next [press], which then comes again. */
    private fun DesktopComposeUiTest.undoAll(press: () -> Unit) = waitUntil("the first card again", timeoutMillis = 30_000) {
        if (canUndo()) press()
        !canUndo()
    }

    private fun DesktopComposeUiTest.canUndo() = onAllNodes(hasContentDescription("Undo") and isEnabled()).fetchSemanticsNodes().isNotEmpty()

    /** With [autoplay] on, a computer without a French voice says so once at the foot of the page, over what stands there. */
    private fun inApp(launch: Launch? = null, width: Int = 1440, height: Int = 900, tour: Boolean = false, tabs: RailSide = RailSide.Left, autoplay: Autoplay = Autoplay.WhenShown, test: DesktopComposeUiTest.() -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false, tutorialSeen = !tour, railSide = tabs, autoplay = autoplay) }, EnglishChoice.UK) { app ->
        runDesktopComposeUiTest(width = width, height = height) {
            setContent {
                val dispatcher = LocalNavigationEventDispatcherOwner.current!!.navigationEventDispatcher
                DisposableEffect(dispatcher) {
                    dispatcher.addInput(back)
                    onDispose { dispatcher.removeInput(back) }
                }
                Screens(app, launch = launch, onLaunchHandled = {})
            }
            test()
        }
    }

    private fun DesktopComposeUiTest.clickAt(x: Float, y: Float) {
        onAllNodes(isRoot()).onFirst().performMouseInput { click(Offset(x, y)) }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.press(key: Key, with: Key? = null) {
        onAllNodes(isRoot()).onLast().performKeyInput { if (with == null) pressKey(key) else withKeyDown(with) { pressKey(key) } }
        waitForIdle()
    }

    /** The key as the app's window handles it, which hands it on as a step back. */
    private fun DesktopComposeUiTest.escape() {
        press(Key.Escape)
        runOnIdle { back.backCompleted() }
        waitForIdle()
    }

    private fun DesktopComposeUiTest.tabTo(name: String) {
        repeat(40) {
            if (name in focused()) return
            press(Key.Tab)
        }
        error("Tab never came to $name, but to ${focused()}")
    }

    /** What the place with the keyboard says, or nothing while only the window has it. */
    private fun DesktopComposeUiTest.focused(): String = onAllNodes(isFocused()).fetchSemanticsNodes().joinToString(" ", transform = ::said)

    private fun said(node: SemanticsNode): String {
        val said = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        return said.ifEmpty { node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } }.joinToString(", ")
    }

    private fun DesktopComposeUiTest.waitUntilFocused(name: String) = waitUntil("the keyboard on $name", timeoutMillis = 30_000) { name in focused() }

    private fun DesktopComposeUiTest.waitFor(name: String) = waitUntil(name, timeoutMillis = 30_000) { shows(name) }

    private fun DesktopComposeUiTest.shows(name: String) = onAllNodes(hasText(name) or hasContentDescription(name)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitForRow(name: String) = waitUntil("the row $name", timeoutMillis = 30_000) {
        onAllNodes(hasClickAction()).fetchSemanticsNodes().any { name in said(it) }
    }

    private fun DesktopComposeUiTest.click(name: String) {
        waitFor(name)
        onAllNodes((hasText(name) or hasContentDescription(name)) and hasClickAction()).onFirst().performClick()
        waitForIdle()
    }
}

private const val EXTRA_WORD = "Put the words in order. One word is extra."
