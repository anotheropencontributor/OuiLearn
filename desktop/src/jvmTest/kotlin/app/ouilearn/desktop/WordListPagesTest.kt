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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineCode
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.data.LookedUp
import app.ouilearn.data.LookedUpKind
import app.ouilearn.data.WordPlace
import app.ouilearn.ui.Launch
import app.ouilearn.ui.platform.LocalOpenDialog
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Cards from a list in the whole app: pasted, checked, answered, added, and taken back. */
@OptIn(ExperimentalTestApi::class)
class WordListPagesTest {
    private fun DesktopComposeUiTest.openList() {
        waitFor("Browse")
        click("Browse")
        click("Add a card")
        click("Make cards from a list")
        waitFor("Cards from a list")
    }

    private fun DesktopComposeUiTest.paste(list: String) = onNode(hasSetTextAction() and hasText("Your list")).performTextReplacement(list)

    private val DesktopApp.own: List<Entry> get() = runBlocking { container.deck.own.all() }
    private val DesktopApp.notes get() = runBlocking { container.deck.notes.observeFree().first() }

    @Test
    fun aListIsPastedCheckedAddedAndTakenBack() = withApp { app ->
        runBlocking { app.container.study.prioritise("lx-billet-noun") }
        runDesktopComposeUiTest(width = 412, height = 3000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openList()
            paste(LIST)
            click("Check the list")
            waitFor("To look at · 4")
            waitFor("Cards OuiLearn has · 2")
            waitFor("New cards of your own · 2")
            waitFor("un billet. Nothing changes for them.")
            waitFor("Lines that give no card · 1")
            // The two cards the decks have, the two new ones, and the guichet, which has OuiLearn's card unless the learner says otherwise.
            waitFor("Add 5 cards")
            waitFor("They come before other new words. 3 lines still need an answer.")
            click("costs, expenses, fees", substring = true)
            onNode(hasSetTextAction() and hasText("English")).performTextReplacement("flying carpet")
            waitFor("Add 7 cards")
            click("un cheval", substring = true)
            waitFor("Add 8 cards")
            waitFor("They come before other new words.")
            // The first word whose gender isn't on the list.
            click("Feminine")
            click("une valise")
            waitFor("Add 7 cards")
            click("Add 7 cards")
            waitFor("List added")
            assertEquals(mapOf("salle d’embarquement" to Gender.Feminine, "tapis volant" to Gender.Masculine, "zorglub" to Gender.Feminine), app.own.associate { it.term to it.gender })
            // It opens as the note that keeps it, under a name of its own.
            waitFor("Word list")
            assertEquals(LIST.trim(), app.notes.single().text)
            // Two of its words looked up from there: a new card, which goes with the list, and one that stays.
            val zorglub = app.own.single { it.term == "zorglub" }.id
            runBlocking { listOf("lx-billet-noun", zorglub).forEach { app.container.lookUps.record(LookedUp(LookedUpKind.Card, it)).join() } }
            click("Undo")
            waitFor { app.own.isEmpty() && app.notes.isEmpty() }
            waitFor { app.container.lookUps.current.value?.map { it.word } == listOf("lx-billet-noun") }
            waitFor("Add a card")
            assertEquals(WordPlace.Among, runBlocking { app.container.deck.lists.places(listOf("lx-billet-noun")) }.values.single())
            // The list waits with its answers, to be put right and added again.
            waitFor("Draft kept")
            openList()
            waitFor("Not saved yet")
            onNode(hasSetTextAction() and hasText(LIST, substring = true)).assertExists()
            click("Check the list")
            waitFor("Add 7 cards")
            waitFor("They come before other new words.")
            click("Add 7 cards")
            waitFor("List added")
            assertEquals(3, app.own.size)
            waitFor { runBlocking { app.container.forms.waiting.first() }.isEmpty() }
        }
    }

    @Test
    fun aWideWindowShowsWhatTheListGivesBesideIt() = withApp { app ->
        runDesktopComposeUiTest(width = 1400, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openList()
            waitFor("What each line gives shows here as you write.")
            paste("suitcase = valise\nthe station = la gare\nto eat = manger")
            waitFor("Cards OuiLearn has · 3")
            waitFor("Add 3 cards")
            paste((1..501).joinToString("\n") { "mot $it" })
            waitFor("This list has 501 lines. The most is 500, so add it in parts.")
            assertFalse(shows("Add 3 cards"))
            click("Close")
            waitFor("Draft kept")
            click("Discard")
            waitFor("Draft discarded")
            waitFor("Add a card")
            assertTrue(app.notes.isEmpty())
        }
    }

    @Test
    fun aListSharedFromAnotherAppCanBecomeCards() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = Launch.shared("une valise\tsuitcase\nla gare\tstation"), onLaunchHandled = {}) }
            waitFor("Keep this text in My notes?")
            click("Make cards")
            waitFor("Cards OuiLearn has · 2")
            // The second step goes back to the first, and says so.
            assertFalse(shows("Close"))
            click("Back")
            waitFor("Cards from a list")
            click("Check the list")
            click("Add 2 cards")
            waitFor { app.notes.size == 1 }
        }
    }

    /** With a keyboard the list can be written or pasted at once, and a file that takes its place can be undone. */
    @Test
    fun aFileInPlaceOfAListCanBeUndone() = withApp { app ->
        val file = Files.createTempFile("mots", ".txt").toFile().apply { writeText("une valise = suitcase\n") }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { CompositionLocalProvider(LocalOpenDialog provides { file.absolutePath }) { Screens(app, launch = null, onLaunchHandled = {}) } }
            openList()
            onNode(hasSetTextAction() and isFocused()).performTextInput("la gare = station")
            click("Open a file instead")
            waitFor("List replaced")
            waitFor("une valise = suitcase")
            click("Undo")
            waitFor("la gare = station")
            assertFalse(shows("une valise = suitcase"))
        }
    }

    /** Undo would take the words written since with it. */
    @Test
    fun undoGoesOnceTheListOfAFileIsChanged() = withApp { app ->
        val file = Files.createTempFile("mots", ".txt").toFile().apply { writeText("une valise = suitcase\n") }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { CompositionLocalProvider(LocalOpenDialog provides { file.absolutePath }) { Screens(app, launch = null, onLaunchHandled = {}) } }
            openList()
            onNode(hasSetTextAction() and isFocused()).performTextInput("la gare = station")
            click("Open a file instead")
            waitFor("List replaced")
            waitFor("une valise = suitcase")
            // Without the clock, it can't have gone by itself.
            mainClock.autoAdvance = false
            assertTrue(shows("List replaced"))
            paste("une valise = suitcase\nle quai = platform")
            mainClock.advanceTimeBy(500)
            assertFalse(shows("List replaced"))
            assertTrue(shows("le quai = platform"))
        }
    }

    /** The name that a file gave goes with its list. One that was written stays. */
    @Test
    fun anotherFileBringsItsOwnName() = withApp { app ->
        val folder = Files.createTempDirectory("listes").toFile()
        val files = listOf("lundi", "mardi", "mercredi", "jeudi").map { File(folder, "$it.txt").apply { writeText("$it = day\n") } }.toMutableList()
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { CompositionLocalProvider(LocalOpenDialog provides { files.removeFirst().absolutePath }) { Screens(app, launch = null, onLaunchHandled = {}) } }
            openList()
            click("Open a file instead")
            waitFor("lundi")
            click("Open a file instead")
            waitFor("mardi")
            assertFalse(shows("lundi"))
            click("Undo")
            waitFor("lundi")
            click("Open a file instead")
            waitFor("mercredi")
            assertFalse(shows("lundi"))
            onNode(hasSetTextAction() and hasText("mercredi")).performTextReplacement("Ma semaine")
            click("Open a file instead")
            waitFor { files.isEmpty() }
            waitFor("Ma semaine")
        }
    }

    /** Swapped sides are those of one list: the next one is read as it stands. */
    @Test
    fun anotherListIsntSwappedLikeTheOneBefore() = withApp { app ->
        runDesktopComposeUiTest(width = 1400, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openList()
            paste("zorglub = blurp\nzorglin = blurpy")
            waitFor("Swap French and English")
            click("Swap French and English")
            waitFor("New cards of your own · 2")
            paste("une valise = suitcase\nla gare = station")
            waitFor("Cards OuiLearn has · 2")
        }
    }

    /** Another tab ends the page, since Browse then opens on its own. The list stays as a draft, and the page opened again has it. */
    @Test
    fun aListLeftForAnotherTabIsKept() = withApp { app ->
        runDesktopComposeUiTest(width = 1400, height = 1000) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openList()
            paste("la gare = station")
            onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(commandKey) { pressKey(Key.Four) } }
            waitFor { !shows("Cards from a list") }
            waitFor("Draft kept")
            assertTrue(app.container.forms.saveNow())
            assertTrue("la gare = station" in File(app.folder, "form_drafts.json").readText())
            onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(commandKey) { pressKey(Key.Three) } }
            waitFor("Find by")
            openList()
            waitFor("Not saved yet")
            onNode(hasSetTextAction() and hasText("Your list")).assertTextContains("la gare = station")
            click("Discard")
            waitFor { app.container.forms.saveNow() && "la gare" !in File(app.folder, "form_drafts.json").readText() }
        }
    }

    @Test
    fun aListThatGivesNothingNewLeadsBackToIt() = withApp { app ->
        runBlocking { app.container.study.prioritise("lx-billet-noun") }
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openList()
            paste("un billet")
            click("Check the list")
            waitFor("Nothing changes for")
            click("Back to the list")
            waitFor("Check the list")
        }
    }

    /** A class gets routines, texts, and words in much the same messages, and each has a page of its own to paste it on. */
    @Test
    fun aRoutineOrATextPastedAsWordsOpensOnItsOwnPage() = withApp { app ->
        val messages = mapOf(
            RoutineCode.write(Routine(name = "Avant le voyage", items = listOf(RoutineItem(RoutineKind.LeOuLa, 10)))) to "Avant le voyage",
            "OuiLearn-text:1:\ntitle | Chez nous\nfr | Il neige.\n:end" to "Add to Reading",
        )
        for (width in listOf(412, 1440)) for ((message, shown) in messages) runDesktopComposeUiTest(width = width, height = 1400) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openList()
            paste("Bonjour,\n$message")
            waitFor(shown)
            assertTrue(!shows("Cards from a list"))
        }
    }

    @Test
    fun aListWithNoWordsCantBeChecked() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 1600) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            openList()
            paste("---\n\n...")
            onNode(hasText("Check the list") and hasClickAction()).assertIsNotEnabled()
        }
    }

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, 30_000) { shows(text) }

    private fun DesktopComposeUiTest.waitFor(condition: () -> Boolean) = waitUntil(timeoutMillis = 30_000, condition = condition)

    private fun DesktopComposeUiTest.click(name: String, substring: Boolean = false) {
        val button = (hasContentDescription(name) or hasText(name, substring)) and hasClickAction() and !hasSetTextAction()
        waitUntil(name, 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        val _ = runCatching { onAllNodes(button).onFirst().performScrollTo() }
        onAllNodes(button).onFirst().performClick()
        waitForIdle()
    }

    private fun withApp(test: (DesktopApp) -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false) }, test = test)

    private companion object {
        val LIST = """
            une valise = suitcase
            un billet = ticket
            un quai = platform
            frais
            un guichet = peephole
            une salle d’embarquement = departure lounge
            zorglub = thing
            un tapis volant
            chevaux = horses
             = nothing
        """.trimIndent() + "\n"
    }
}
