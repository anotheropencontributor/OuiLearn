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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level
import app.ouilearn.core.routine.Course
import app.ouilearn.core.routine.CourseWeek
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.Settings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** A window that changes its size with a page open, as a phone turned, a device folded, or a window dragged does. */
@OptIn(ExperimentalTestApi::class)
class ResizedWindowTest {
    /** The pages change what stands where at 600 and at 840 dp, and what is typed stays through both. */
    @Test
    fun aFormBeingWrittenStaysThroughEveryWidth() = window { _, resize ->
        val forms = listOf(
            Triple("French", listOf("Browse", "Add a card"), listOf("Cancel")),
            Triple("Your list", listOf("Add a card", "Make cards from a list"), listOf("Close")),
            Triple("The text", listOf("Learn", "Reading", "Add a text"), emptyList()),
        )
        for ((field, way, back) in forms) {
            resize(700, 900)
            way.forEach { click(it) }
            val named = hasSetTextAction() and hasText(field)
            waitUntil(field, 30_000) { onAllNodes(named).fetchSemanticsNodes().isNotEmpty() }
            onNode(named).performClick()
            onNode(named).performTextInput("chat")
            for (width in listOf(610, 590, 412, 700, 1000, 1280, 800, 412)) {
                resize(width, 900)
                assertEquals("chat", onNode(hasSetTextAction() and isFocused()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text, "$field at $width")
            }
            back.forEach { click(it) }
        }
    }

    /** Beside an open folder a search leaves it open. Alone, the page is the list's, or what was found would stand under the folder's name without the field. */
    @Test
    fun aSearchInSettingsKeepsItsFieldInANarrowWindow() = window { _, resize ->
        resize(1280, 800)
        click("Settings")
        click("Appearance")
        val field = hasSetTextAction() and hasText("Search settings")
        waitUntil("the field", 30_000) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        onNode(field).performTextInput("accent")
        resize(412, 900)
        waitUntil("the field with what was typed", 30_000) { onAllNodes(hasSetTextAction() and hasText("accent")).fetchSemanticsNodes().isNotEmpty() }
        waitFor("Strict accents in search")
    }

    /** The tiles on Today can still be moved after a turn, though the tabs go to the side then. */
    @Test
    fun theTilesStillMoveAfterATurn() = window { _, resize ->
        resize(412, 915)
        click("Edit")
        for ((width, height) in listOf(915 to 412, 412 to 915, 1280 to 800, 700 to 900, 412 to 915)) {
            resize(width, height)
            waitFor("Done")
        }
        click("Done")
        waitFor("Edit")
    }

    /** On a phone on its side the word is what the page is for, and all four answers are in reach. */
    @Test
    fun easierWordsShowTheirWordOnAPhoneOnItsSide() = window({ it.copy(startLevel = Level.B1) }) { _, resize ->
        resize(412, 915)
        click("Settings")
        click("What you study")
        click("Easier words")
        waitFor("I know it")
        for (height in listOf(345, 350, 355, 360, 365, 370, 375, 411)) {
            resize(780, height)
            // The word is the first text of the page: what explains the page comes under it here.
            val word = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).onFirst().fetchSemanticsNode()
            // The page starts at the letters, so the empty height of the line over them reaches past its edge.
            assertTrue(word.size.height > 40 && word.boundsInRoot.height > word.size.height * 0.8f, "the word doesn’t show whole in $height")
            for (answer in listOf("I know it", "Learn it")) {
                val at = onAllNodes(hasText(answer, substring = true) and hasClickAction()).onFirst().fetchSemanticsNode().boundsInRoot
                assertTrue(at.height >= 48f && at.bottom <= height, "$answer is at $at in $height")
            }
        }
    }

    /** On a low page the choices above the words are part of the list, and one that has the keyboard's focus leaves it with them. */
    @Test
    fun theOrderOfTheWordsKeepsWorkingWhenALowWindowGrows() = window { _, resize ->
        val order = hasContentDescription("Sort order", substring = true)
        resize(780, 345)
        click("Browse")
        click("All words")
        waitUntil("the order", 30_000) { onAllNodes(order).fetchSemanticsNodes().isNotEmpty() }
        onNode(order).requestFocus()
        waitForIdle()
        resize(412, 915)
        onNode(order).performClick()
        onNode(hasText("Level") and hasClickAction()).assertExists()
    }

    /** The choices stand above the list on a high page and in it on a low one, and the menu of one stays open through both. */
    @Test
    fun theOrdersOfTheWordsStayOpenWhenAPhoneIsTurned() = window { _, resize ->
        val order = hasContentDescription("Sort order", substring = true)
        resize(412, 915)
        click("Browse")
        click("All words")
        waitUntil("the order", 30_000) { onAllNodes(order).fetchSemanticsNodes().isNotEmpty() }
        onNode(order).performClick()
        waitFor("Most common")
        for ((width, height) in listOf(780 to 345, 412 to 915)) {
            resize(width, height)
            waitFor("Most common")
        }
        onNode(hasText("Most common") and hasClickAction()).performClick()
        waitUntil("the order picked", 30_000) { onAllNodes(hasContentDescription("Sort order: Most common")).fetchSemanticsNodes().isNotEmpty() }
        resize(780, 345)
        onNode(hasText("A–Z") and hasClickAction()).assertDoesNotExist()
    }

    /** With no room for a note beside the page any more, the one being written goes on as a page of its own. */
    @Test
    fun aNoteBeingWrittenGoesOnWhenTheWindowNarrows() = window { app, resize ->
        resize(1280, 800)
        click("Learn")
        click("Lessons")
        click("Introduce yourself")
        click("Note")
        waitFor("New note")
        onNode(isFocused() and hasSetTextAction()).performTextInput("je m’appelle")
        resize(412, 600)
        waitUntil("the note on its page", 30_000) { onAllNodes(hasSetTextAction() and hasText("je m’appelle") and isFocused()).fetchSemanticsNodes().isNotEmpty() }
        onNode(isFocused() and hasSetTextAction()).performTextInput(" Anne")
        waitUntil("the note saved", 30_000) { runBlocking { app.container.deck.notes.observeFree().first() }.singleOrNull()?.text?.length == "je m’appelle Anne".length }
    }

    /** Beside the page and over its lower half the note has a field of its own, and the cursor goes from one to the other. */
    @Test
    fun aNoteBeingWrittenKeepsItsCursorOnATabletThatIsTurned() = window { _, resize ->
        resize(1280, 800)
        click("Learn")
        click("Lessons")
        click("Introduce yourself")
        click("Note")
        waitFor("New note")
        onNode(isFocused() and hasSetTextAction()).performTextInput("je m’appelle")
        for ((width, height) in listOf(800 to 1280, 1280 to 800)) {
            resize(width, height)
            waitUntil("the cursor at $width", 30_000) { onAllNodes(hasSetTextAction() and hasText("je m’appelle") and isFocused()).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    @Test
    fun aNameBeingTypedStaysWhenAPhoneIsTurned() = window({ it.copy(savedRoutines = listOf(Routine(name = "Mornings", items = listOf(RoutineItem(RoutineKind.LeOuLa, 5))))) }) { app, resize ->
        val week = CourseWeek(1, items = listOf(RoutineItem(RoutineKind.LeOuLa, 5)))
        runBlocking { app.container.courses.keep(Course(name = "Class", weeks = listOf(week, week.copy(number = 2)))) }
        fun turnWhileTyping(name: String) {
            onNode(hasSetTextAction() and isFocused()).performTextReplacement(name)
            for ((width, height) in listOf(915 to 412, 412 to 915)) {
                resize(width, height)
                assertEquals(name, onNode(hasSetTextAction()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text, "at $width")
            }
            click("Save")
        }
        resize(412, 915)
        listOf("Settings", "Routine", "Change", "More for Mornings", "Rename").forEach { click(it) }
        turnWhileTyping("Evenings")
        waitFor("Evenings")
        listOf("More for Class", "Rename").forEach { click(it) }
        turnWhileTyping("French class")
        listOf("French class", "More options", "Rename").forEach { click(it) }
        turnWhileTyping("My class")
        waitFor("My class")
    }

    /** These pages are laid out anew at another width, each in its own way. None may start again from its top. */
    @Test
    fun aPageScrolledDownStaysThereWhenAPhoneIsTurned() = window { _, resize ->
        val pages = listOf(
            listOf("Settings", "Appearance") to "Higher contrast",
            listOf("Browse", "Topics") to "Work and careers",
            listOf("Learn", "Practice", "Le or la?") to "-d",
        )
        for ((way, text) in pages) {
            resize(412, 915)
            way.forEach { click(it) }
            waitFor(text)
            mainClock.advanceTimeBy(1_000)
            waitForIdle()
            val page = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes().maxBy { it.config[SemanticsProperties.VerticalScrollAxisRange].maxValue() }
            val _ = runOnUiThread { page.config[SemanticsActions.ScrollBy].action?.invoke(0f, 600f) }
            waitUntil("$text scrolled") { scrolled() > 300 }
            for ((width, height) in listOf(915 to 412, 412 to 915, 1280 to 700, 412 to 915)) {
                resize(width, height)
                mainClock.advanceTimeBy(500)
                waitForIdle()
                assertTrue(scrolled() > 0, "$text: back at the top at $width dp")
            }
            if (way.last() != "Appearance") click("Back")
        }
    }

    /** Opening and closing a phone over and over doesn't move Topics on by a topic each time. */
    @Test
    fun topicsKeepTheirPlaceHoweverOftenAPhoneIsOpened() = window { _, resize ->
        resize(412, 915)
        listOf("Browse", "Topics").forEach { click(it) }
        waitFor("Work and careers")
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        val page = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes().maxBy { it.config[SemanticsProperties.VerticalScrollAxisRange].maxValue() }
        val _ = runOnUiThread { page.config[SemanticsActions.ScrollBy].action?.invoke(0f, 900f) }
        waitForIdle()
        val places = List(5) {
            resize(1280, 700)
            mainClock.advanceTimeBy(500)
            resize(412, 915)
            mainClock.advanceTimeBy(500)
            waitForIdle()
            scrolled()
        }
        // The first turn puts the top of a row at the top of the page.
        assertTrue(places.last() > 0f, "back at the top: $places")
        assertEquals(places[1], places.last(), "$places")
    }

    /** Rows of two and rows of three begin at different topics. Going from one to the other must not lose a row each time. */
    @Test
    fun topicsKeepTheirPlaceBetweenTwoAndThreeColumns() = window { _, resize ->
        resize(412, 600)
        listOf("Browse", "Topics").forEach { click(it) }
        waitFor("Open one to see its words")
        // Below the line at the top and five rows of two, so that the topic at the top begins no row of three.
        onNode(hasScrollToNodeAction()).performScrollToIndex(6)
        waitForIdle()
        val places = List(4) {
            for (width in listOf(700, 412)) {
                resize(width, 600)
                mainClock.advanceTimeBy(500)
                waitForIdle()
            }
            scrolled()
        }
        assertTrue(places.last() > 0f, "back at the top: $places")
        assertEquals(1, places.distinct().size, "$places")
    }

    @Test
    fun aLowWindowReachesEveryTab() = window { _, resize ->
        resize(1000, 300)
        click("Settings")
        waitFor("Appearance")
        click("Learn")
        waitFor("Reading")
    }

    /** The calendar stands in another column at each of these widths, or on a page of its own on a phone. */
    @Test
    fun theMonthPickedInProgressStaysWhenATabletIsTurned() = window { _, resize ->
        resize(800, 1280)
        click("Progress")
        click("Previous month")
        val month = hasText("February", substring = true)
        waitUntil("the month before", 30_000) { onAllNodes(month).fetchSemanticsNodes().isNotEmpty() }
        for ((width, height) in listOf(1280 to 800, 851 to 883, 412 to 915, 800 to 1280)) {
            resize(width, height)
            if (width > 600) assertTrue(onAllNodes(month).fetchSemanticsNodes().isNotEmpty(), "another month at $width")
        }
    }

    /** What is under More details on a phone stands in a second column on a tablet. */
    @Test
    fun theLastFieldOfACardKeepsItsCursorWhenAPhoneIsFolded() = window { _, resize ->
        resize(851, 883)
        click("Browse")
        click("Add a card")
        for (name in listOf("Notes", "Example sentence (French)")) {
            val field = hasSetTextAction() and hasText(name)
            waitUntil(name, 30_000) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
            onNode(field).performScrollTo().performClick()
            onNode(field).performTextInput("chat")
            for (width in listOf(412, 851)) {
                resize(width, 900)
                mainClock.advanceTimeBy(500)
                waitForIdle()
                onNode(field and isFocused()).assertIsDisplayed().performTextInput("s")
            }
            assertEquals("chatss", onNode(field).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text, name)
        }
    }

    /** An answer about a story stands beside it on a tablet, and under it on a phone. */
    @Test
    fun anAnswerBeingTypedKeepsItsCursorWhenAPhoneIsFolded() = window { _, resize ->
        resize(851, 883)
        listOf("Learn", "Practice", "Which tense?", "Start", "Type the answers instead").forEach { click(it) }
        val field = hasSetTextAction()
        waitUntil("the field", 30_000) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        onNode(field).performScrollTo().performClick()
        onNode(field).performTextInput("chat")
        for (width in listOf(412, 851, 412)) {
            resize(width, 883)
            mainClock.advanceTimeBy(500)
            waitForIdle()
            onNode(field and isFocused()).assertIsDisplayed().performTextInput("s")
        }
        assertEquals("chatsss", onNode(field).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text)
    }

    /** Beside its routine or on a page of its own, the step that is open is the same one. */
    @Test
    fun theStepThatIsOpenIsTheSameOneWhenAPhoneIsFolded() = window({ it.copy(routine = THREE_STEPS) }) { _, resize ->
        resize(412, 915)
        listOf("Settings", "Routine", "Small words").forEach { click(it) }
        waitFor("Remove this step")
        resize(1000, 915)
        click("Constructions")
        resize(412, 915)
        waitFor("Remove this step")
        assertTrue(onAllNodes(hasText("Constructions")).fetchSemanticsNodes().isNotEmpty(), "the step opened last has gone")
    }

    @Test
    fun aStepTakenOutOnATabletHasNoPageWhenItIsFolded() = window({ it.copy(routine = THREE_STEPS) }) { app, resize ->
        resize(412, 915)
        listOf("Settings", "Routine", "Small words").forEach { click(it) }
        waitFor("Remove this step")
        resize(1000, 915)
        click("Remove this step")
        waitUntil("the step taken out", 30_000) { runBlocking { app.container.settings.current() }.routine.items.size == 2 }
        resize(412, 915)
        waitFor("Constructions")
        assertTrue(onAllNodes(hasContentDescription("Remove this step")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun theWeekThatIsOpenIsTheSameOneWhenAPhoneIsFolded() = window { app, resize ->
        val kinds = listOf(RoutineKind.LeOuLa, RoutineKind.SmallWords, RoutineKind.Constructions)
        val weeks = kinds.mapIndexed { i, kind -> CourseWeek(i + 1, items = listOf(RoutineItem(kind, 5), RoutineItem(RoutineKind.LinkingWords, 5))) }
        runBlocking { app.container.courses.keep(Course(name = "Class", weeks = weeks)) }
        fun shows(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        resize(412, 915)
        listOf("Settings", "Routine", "Change", "Class", "Week 1").forEach { click(it) }
        waitFor("Le or la?")
        resize(1000, 915)
        click("Week 3")
        waitFor("Constructions")
        resize(412, 915)
        waitFor("Constructions")
        assertTrue(!shows("Le or la?"))
        click("Constructions")
        waitFor("Remove this step")
        resize(1400, 915)
        click("Remove this step")
        waitUntil("the step taken out", 30_000) { runBlocking { app.container.courses.all() }.single().course.week(3)?.items?.size == 1 }
        resize(412, 915)
        assertTrue(onAllNodes(hasContentDescription("Remove this step")).fetchSemanticsNodes().isEmpty(), "a step that was taken out has a page")
        waitFor("Linking words")
    }

    /** Two columns are the weeks and one of them, so a step has a page of its own there. */
    @Test
    fun aStepOfAWeekOpensWhereThereIsRoomForTwoColumns() = window { app, resize ->
        runBlocking { app.container.courses.keep(Course(name = "Class", weeks = listOf(CourseWeek(1, items = listOf(RoutineItem(RoutineKind.SmallWords, 5)))))) }
        resize(1000, 915)
        listOf("Settings", "Routine", "Change", "Class", "Small words").forEach { click(it) }
        waitFor("Remove this step")
        click("Back")
        waitFor("Small words")
        assertTrue(onAllNodes(hasContentDescription("Remove this step")).fetchSemanticsNodes().isEmpty())
    }

    private companion object {
        val THREE_STEPS = Routine(items = listOf(RoutineItem(RoutineKind.LeOuLa, 5), RoutineItem(RoutineKind.SmallWords, 10), RoutineItem(RoutineKind.Constructions, 5)))
    }

    private fun window(change: (Settings) -> Settings = { it }, test: DesktopComposeUiTest.(DesktopApp, (Int, Int) -> Unit) -> Unit) =
        withDesktopApp({ change(pastSetup(it).copy(firstDays = false)) }) { app ->
            var size by mutableStateOf(DpSize(1280.dp, 915.dp))
            val info = object : WindowInfo {
                override val isWindowFocused = true
                override val containerSize get() = IntSize(size.width.value.toInt(), size.height.value.toInt())
                override val containerDpSize get() = size
            }
            runDesktopComposeUiTest(width = 1280, height = 915) {
                setContent {
                    CompositionLocalProvider(LocalWindowInfo provides info) {
                        Box(Modifier.size(size)) { Screens(app, launch = null, onLaunchHandled = {}) }
                    }
                }
                test(app) { width, height ->
                    size = DpSize(width.dp, height.dp)
                    waitForIdle()
                }
            }
        }

    /** How far down the page is, whichever of its areas scrolls. */
    private fun DesktopComposeUiTest.scrolled(): Float =
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes().maxOf { it.config[SemanticsProperties.VerticalScrollAxisRange].value() }

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, 30_000) {
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        fun shown() = onAllNodes(button).fetchSemanticsNodes().isNotEmpty()
        waitUntil(name, 30_000) {
            if (!shown()) { val _ = runCatching { onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(button) } }
            shown()
        }
        val _ = runCatching { onAllNodes(button).onFirst().performScrollTo() }
        onAllNodes(button).onFirst().performClick()
        waitForIdle()
    }
}
