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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.data.LookUpsKept
import app.ouilearn.data.LookedUp
import app.ouilearn.data.LookedUpKind
import app.ouilearn.data.Settings
import app.ouilearn.ui.AppLanguage
import app.ouilearn.ui.Launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

@OptIn(ExperimentalTestApi::class)
class LookedUpWordsTest {
    private val settings: (Settings) -> Settings = { pastSetup(it).copy(firstDays = false) }

    @Test
    fun wordsFromASearchAndASentenceAreListedAndTheListIsEasyToEmpty() = withDesktopApp(settings) { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Find, onLaunchHandled = {}) }
            waitFor("Find a word in French or English")
            assertFalse(shows(TITLE))

            search("chien")
            click("un chien / une chienne")
            listed(app, "lx-chien-noun")
            // A word tapped in a sentence of its page.
            val sentence = tapAWord()
            waitUntil(sentence, timeoutMillis = 30_000) { words(app).size == 2 }
            assertEquals("lx-chien-noun", words(app).last())
            closeSheet()
            click("Back")

            search("")
            waitFor(TITLE)
            waitFor("un chien / une chienne")
            click("Add un chien / une chienne to my cards")
            runBlocking { withTimeout(30_000) { app.container.study.observeInQueue().first { "lx-chien-noun" in it } } }
            waitForTheCheck()

            click("Remove un chien / une chienne")
            waitUntil("one left", timeoutMillis = 30_000) { words(app).size == 1 }
            click("Undo")
            waitUntil("both again", timeoutMillis = 30_000) { words(app).size == 2 && words(app).last() == "lx-chien-noun" }

            // Both are here, so there are no others to go to.
            assertFalse(shows("Full history"))
            // Going back to a word leaves it where it is.
            search("history")
            click(TITLE)
            waitFor("Today")
            val before = words(app)
            click("un chien / une chienne")
            waitFor("dog")
            click("Back")
            waitFor("Keep the history of looked-up words")
            assertEquals(before, words(app))

            click("Clear the history")
            waitFor("Words you open from a search")
            assertEquals(emptyList(), words(app))
            click("Undo")
            waitUntil("all again", timeoutMillis = 30_000) { words(app) == before }

            click("Keep the history of looked-up words")
            click("Don’t keep it")
            waitFor("OuiLearn isn’t keeping the words")
            assertEquals(emptyList(), words(app))
            assertEquals(LookUpsKept.None, runBlocking { app.container.settings.current().lookUpsKept })
            click("Back")
            search("chat")
            click("un chat")
            waitFor("cat")
            waitForIdle()
            assertEquals(emptyList(), words(app))
        }
    }

    @Test
    fun besideTheListOnlyWordsThatArePickedCount() = withDesktopApp(settings) { app ->
        runDesktopComposeUiTest(width = 1440, height = 915) {
            setContent { Screens(app, launch = Launch.Find, onLaunchHandled = {}) }
            waitFor("Find a word in French or English")
            search("chien")
            click("un chien / une chienne")
            listed(app, "lx-chien-noun")
            search("chat")
            click("un chat")
            listed(app, "lx-chat-noun", "lx-chien-noun")

            search("history")
            click(TITLE)
            waitFor("Pick a word in the list to see it here.")
            click("un chien / une chienne")
            waitFor("dog")
            waitForIdle()
            assertEquals(listOf("lx-chat-noun", "lx-chien-noun"), words(app))
        }
    }

    @Test
    fun passingWordsWithTheArrowKeysIsNotLookingThemUp() = withDesktopApp(settings) { app ->
        runDesktopComposeUiTest(width = 1440, height = 915) {
            setContent { Screens(app, launch = Launch.LookUp("chien"), onLaunchHandled = {}) }
            waitFor("un chien")
            repeat(3) { onNode(hasSetTextAction()).performKeyInput { pressKey(Key.DirectionDown) } }
            waitUntil("a page beside the list", timeoutMillis = 30_000) { onAllNodes(hasContentDescription("Listen")).fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            assertEquals(emptyList(), words(app))
        }
    }

    @Test
    fun aWordThatOnlyATextExplainsOpensItsMeaningAndCanBeAdded() = withDesktopApp(settings) { app ->
        runBlocking {
            app.container.lookUps.record(LookedUp(LookedUpKind.Glossary, "hennin", "a tall pointed hat")).join()
            app.container.lookUps.record(LookedUp(LookedUpKind.Grammar, "de")).join()
            app.container.lookUps.record(LookedUp(LookedUpKind.Card, "lx-gone-nom")).join()
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Find, onLaunchHandled = {}) }
            click("hennin")
            waitFor("You can make it your own")
            closeSheet()
            click("Add hennin to my cards")
            val id = runBlocking { withTimeout(30_000) { app.container.study.observeInQueue().first { it.isNotEmpty() }.single() } }
            assertEquals(listOf("a tall pointed hat"), runBlocking { app.container.deck.get(id) }?.en)
            waitForTheCheck()
            // Its card is the same word, so it stays one line, and leaves as one.
            click("hennin")
            waitUntil("its page", timeoutMillis = 30_000) { onAllNodes(hasContentDescription("Remove hennin")).fetchSemanticsNodes().isEmpty() }
            click("Back")
            runBlocking { app.container.lookUps.record(LookedUp(LookedUpKind.Card, id)).join() }
            waitUntil("hennin on top", timeoutMillis = 30_000) { top("Remove hennin") < top("Remove de") }
            assertEquals(1, onAllNodes(hasContentDescription("Remove hennin")).fetchSemanticsNodes().size)
            click("Remove hennin")
            waitUntil("both gone", timeoutMillis = 30_000) { words(app) == listOf("lx-gone-nom", "de") }
        }
    }

    @Test
    fun anExplicitMeaningIsNotInTheList() = withDesktopApp({ settings(it).copy(showExplicit = true) }) { app ->
        runBlocking { app.container.lookUps.record(LookedUp(LookedUpKind.Card, "lx-brouter-verb")).join() }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Find, onLaunchHandled = {}) }
            waitFor("to graze")
            assertFalse(shows("cunnilingus"))
        }
    }

    @Test
    fun aCardSeenInASessionIsNotLookedUp() = withDesktopApp(settings) { app ->
        runBlocking { app.container.study.prioritise("lx-chien-noun") }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Study, onLaunchHandled = {}) }
            click("Show answer")
            waitFor("dog")
            waitForIdle()
            assertEquals(emptyList(), words(app))
        }
    }

    @Test
    fun browseLeadsToTheListOnceThereIsOne() = withDesktopApp(settings) { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Page(2), onLaunchHandled = {}) }
            waitFor("My notes")
            assertFalse(shows(TITLE))
            runBlocking { app.container.lookUps.record(LookedUp(LookedUpKind.Card, "lx-chien-noun")).join() }
            click(TITLE)
            waitFor("For one week")
            assertTrue(shows("un chien / une chienne"))
        }
    }

    @Test
    fun aSwearWordShowsOnTheListsOwnPageAndNotInTheSearch() = withDesktopApp(settings) { app ->
        runBlocking {
            app.container.lookUps.record(LookedUp(LookedUpKind.Card, "lx-chien-noun")).join()
            app.container.lookUps.record(LookedUp(LookedUpKind.Card, "lx-merde-noun")).join()
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Find, onLaunchHandled = {}) }
            waitFor("un chien / une chienne")
            assertFalse(shows("merde"))
            click("Full history")
            waitFor("merde")
            click("Back")
            waitFor("un chien / une chienne")
            runBlocking { app.container.study.prioritise("lx-merde-noun") }
            waitFor("merde")
        }
    }

    @Test
    fun aDeletedCardLeavesTheListAndUndoPutsItBack() = withDesktopApp(settings) { app ->
        val id = runBlocking { app.container.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "bidouille", en = listOf("tinkering"))) }
        runBlocking { app.container.lookUps.record(LookedUp(LookedUpKind.Card, id)).join() }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Page(2), onLaunchHandled = {}) }
            click(TITLE)
            click("bidouille")
            waitFor("tinkering")
            click("Delete")
            waitFor("Delete this card?")
            click("Delete")
            waitFor("Words you open from a search")
            assertEquals(emptyList(), words(app))
            // The offer goes along to the page before.
            click("Back")
            waitFor("My notes")
            waitUntil("no way to an empty list", timeoutMillis = 30_000) { !shows(TITLE) }
            click("Undo")
            waitFor(TITLE)
            assertEquals(listOf(id), words(app))
        }
    }

    @Test
    fun wordsStayWholeInLargeTextOnASmallPhone() = withDesktopApp(settings) { app ->
        app.languages.setLanguage(AppLanguage.QuebecFrench)
        val long = listOf("lx-developpement-noun", "lx-malheureusement-adv")
        runBlocking { long.forEach { app.container.lookUps.record(LookedUp(LookedUpKind.Card, it)).join() } }
        runDesktopComposeUiTest(width = 320, height = 2400) {
            setContent { CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 2f)) { Screens(app, launch = Launch.Find, onLaunchHandled = {}) } }
            waitFor("malheureusement")
            assertWhole("le développement", "malheureusement")
            search("historique")
            click("Historique")
            waitFor("Garder l’historique")
            assertWhole("le développement", "malheureusement")
        }
    }

    private fun words(app: DesktopApp) = app.container.lookUps.current.value.orEmpty().map { it.word }

    private fun DesktopComposeUiTest.listed(app: DesktopApp, vararg ids: String) =
        waitUntil(ids.joinToString(), timeoutMillis = 30_000) { words(app) == ids.toList() }

    private fun DesktopComposeUiTest.search(text: String) {
        waitUntil("the field", timeoutMillis = 30_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction()).performTextReplacement(text)
        waitForIdle()
    }

    /** Opens the first word that a sentence on the page offers to a screen reader, and returns the action's name. */
    private fun DesktopComposeUiTest.tapAWord(): String {
        val sentences = SemanticsMatcher("a sentence with words") { node ->
            node.config.getOrNull(SemanticsActions.CustomActions).orEmpty().any { it.label.startsWith("Meaning of ") }
        }
        waitUntil("a sentence", timeoutMillis = 60_000) { onAllNodes(sentences).fetchSemanticsNodes().isNotEmpty() }
        val action = onAllNodes(sentences).fetchSemanticsNodes().first().config[SemanticsActions.CustomActions].first { "chien" !in it.label }
        runOnIdle { action.action() }
        waitForIdle()
        return action.label
    }

    /** No line of [texts] ends inside a word. */
    private fun DesktopComposeUiTest.assertWhole(vararg texts: String) = texts.forEach { text ->
        val results = mutableListOf<TextLayoutResult>()
        onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { val _ = it(results) }
        val ends = results.single().let { result -> (0 until result.lineCount - 1).map(result::getLineEnd) }
        assertTrue(ends.none { text[it - 1].isLetter() && text[it].isLetter() }, "$text breaks at $ends")
    }

    private fun DesktopComposeUiTest.top(name: String) = onAllNodes(hasContentDescription(name)).fetchSemanticsNodes().first().positionInRoot.y

    private fun DesktopComposeUiTest.waitForTheCheck() =
        waitUntil("the check", timeoutMillis = 30_000) { onAllNodes(hasContentDescription("In my cards")).fetchSemanticsNodes().isNotEmpty() }

    private fun DesktopComposeUiTest.closeSheet() {
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss)).onLast().performSemanticsAction(SemanticsActions.Dismiss)
        waitForIdle()
    }

    private fun DesktopComposeUiTest.shows(text: String) = onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 30_000) { shows(text) }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil(name, timeoutMillis = 30_000) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        val _ = runCatching { onAllNodes(button).onLast().performScrollTo() }
        onAllNodes(button).onLast().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private companion object {
        const val TITLE = "History"
    }
}
