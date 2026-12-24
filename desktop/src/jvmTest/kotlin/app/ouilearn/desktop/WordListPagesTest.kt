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
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Gender
import app.ouilearn.data.WordPlace
import app.ouilearn.ui.Launch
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
            click("Undo")
            waitFor { app.own.isEmpty() && app.notes.isEmpty() }
            waitFor("Add a card")
            assertEquals(WordPlace.Among, runBlocking { app.container.deck.lists.places(listOf("lx-billet-noun")) }.values.single())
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
            waitFor("What you wrote on this page has not been saved.")
            click("Discard")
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
            click("Close")
            waitFor("Cards from a list")
            click("Check the list")
            click("Add 2 cards")
            waitFor { app.notes.size == 1 }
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
            un guichet = ticket window
            une salle d’embarquement = departure lounge
            zorglub = thing
            un tapis volant
            chevaux = horses
             = nothing
        """.trimIndent() + "\n"
    }
}
