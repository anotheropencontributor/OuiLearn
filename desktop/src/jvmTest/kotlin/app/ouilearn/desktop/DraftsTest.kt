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
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.reading.OwnParagraph
import app.ouilearn.core.reading.OwnText
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.data.FormKind
import app.ouilearn.ui.Launch
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** What was being written when the app closed, in the whole app started again on the same files. */
@OptIn(ExperimentalTestApi::class)
class DraftsTest {
    private val folders = mutableListOf(newFolder())

    private fun newFolder(): File = Files.createTempDirectory("ouilearn").toFile()

    @AfterTest
    fun tidy() {
        folders.forEach { it.deleteRecursively() }
    }

    private fun DesktopComposeUiTest.shows(text: String) =
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 30_000) { shows(text) }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasText(name) or hasContentDescription(name)) and hasClickAction() and !hasSetTextAction()
        waitUntil("$name to press", 30_000) { inFront(button).fetchSemanticsNodes().isNotEmpty() }
        inFront(button).onFirst().performClick()
        waitForIdle()
    }

    private fun DesktopComposeUiTest.write(field: String, text: String) {
        val named = hasSetTextAction() and hasText(field)
        waitUntil(field, 30_000) { onAllNodes(named).fetchSemanticsNodes().isNotEmpty() }
        onNode(named).performTextReplacement(text)
        waitForIdle()
    }

    /** One run of the app, which ends without the page being left. The next one has a copy of its files, since the settings file belongs to this process until it ends. */
    private fun run(width: Int = 412, height: Int = 1600, launch: Launch? = null, test: DesktopComposeUiTest.(DesktopApp) -> Unit) {
        val folder = folders.last()
        withDesktopApp(folder = folder) { app ->
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { Screens(app, launch = launch, onLaunchHandled = {}) }
                test(app)
            }
        }
        folders += newFolder().also { folder.copyRecursively(it, overwrite = true) }
    }

    private val DesktopApp.drafts: List<String> get() = runBlocking { container.forms.waiting.first() }.map { it.name }

    private val DesktopApp.cards: List<Entry> get() = runBlocking { container.deck.own.all() }

    @Test
    fun aCardIsOnTodayAfterTheAppClosed() {
        run {
            click("Add a card")
            write("French", "un dépanneur")
            write("English", "corner shop")
            click("Feminine")
        }
        run { app ->
            waitFor("Not finished yet · New card")
            waitFor("un dépanneur")
            waitFor("You were writing this, and it isn’t saved yet.")
            click("Continue")
            waitFor("Not saved yet")
            waitFor("Draft · Today")
            // The gender chosen by hand is there too.
            waitFor("On the card: une dépanneur")
            click("Save")
            waitUntil("the card", 30_000) { app.cards.size == 1 }
            assertEquals(listOf("corner shop"), app.cards.single().en)
        }
        run {
            waitFor("Next for you")
            assertFalse(shows("You were writing this, and it isn’t saved yet."))
            click("Add a card")
            waitFor("Make cards from a list")
            assertFalse(shows("Not saved yet"))
        }
    }

    @Test
    fun aDraftIsEasyToThrowAwayAndToGetBack() {
        run {
            click("Add a card")
            write("French", "chat")
        }
        run { app ->
            waitFor("You were writing this, and it isn’t saved yet.")
            click("Discard")
            waitFor("Draft discarded")
            waitUntil("gone", 30_000) { !shows("You were writing this, and it isn’t saved yet.") }
            click("Undo")
            click("Continue")
            waitFor("Not saved yet")
            click("Discard")
            waitUntil("an empty form", 30_000) { !shows("Not saved yet") && shows("Make cards from a list") }
            click("Undo")
            waitFor("Not saved yet")
            onNode(hasSetTextAction() and hasText("chat")).assertExists()
            click("Cancel")
            waitFor("Draft kept")
            // One that was left isn't asked about on Today.
            assertFalse(shows("You were writing this, and it isn’t saved yet."))
            click("Discard")
            waitFor("Draft discarded")
            waitUntil("nothing kept", 30_000) { app.container.forms.saveNow() && "chat" !in File(app.folder, "form_drafts.json").readText() }
        }
    }

    /** The message stays while another tab takes the page's place, and the page isn't there to be filled any more. */
    @Test
    fun undoOnAnotherTabKeepsTheDraft() {
        run(width = 1400, height = 1000) {
            click("Add a card")
            write("French", "chat")
        }
        run(width = 1400, height = 1000) { app ->
            waitFor("Not finished yet · New card")
            click("chat")
            waitFor("Not saved yet")
            click("Discard")
            waitUntil("an empty form", 30_000) { !shows("Not saved yet") }
            click("Learn")
            waitUntil("the other tab", 30_000) { !shows("New card") }
            click("Undo")
            waitUntil("the draft", 10_000) { app.drafts == listOf("chat") }
            click("Today")
            click("Add a card")
            onNode(hasSetTextAction() and hasText("chat")).assertExists()
        }
    }

    @Test
    fun aCardSavedOtherwiseSinceIsNotOverwritten() {
        run { app -> runBlocking { app.container.deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "zorglub", en = listOf("cat"))) } }
        run(launch = Launch.LookUp("zorglub")) {
            click("zorglub")
            click("Edit")
            write("English", "cat; tomcat")
        }
        // As a backup would.
        run { app -> runBlocking { app.container.deck.own.save(app.cards.single().copy(en = listOf("kitty"))) } }
        run { app ->
            waitFor("Not finished yet · Edit card")
            click("Continue")
            waitFor("What is saved has changed since.")
            onNode(hasSetTextAction() and hasText("kitty")).assertExists()
            click("Show")
            onNode(hasSetTextAction() and hasText("cat; tomcat")).assertExists()
            click("Discard")
            onNode(hasSetTextAction() and hasText("kitty")).assertExists()
            assertEquals(listOf("kitty"), app.cards.single().en)
        }
    }

    /** A wide window has the draft under Continue. */
    @Test
    fun aListComesBackWithItsAnswers() {
        run(width = 1400, height = 1000) {
            click("Add a card")
            click("Make cards from a list")
            write("Your list", "zorglub = thingy")
            click("Feminine")
        }
        run(width = 1400, height = 1000) { app ->
            waitFor("Not finished yet · Cards from a list")
            click("zorglub = thingy")
            waitFor("Not saved yet")
            click("Add 1 card")
            waitUntil("the card", 30_000) { app.cards.singleOrNull()?.gender == Gender.Feminine }
            waitUntil("no draft", 30_000) { runBlocking { app.container.forms.waiting.first().isEmpty() } }
        }
    }

    @Test
    fun aTextBeingChangedComesBack() {
        val saved = OwnText("Le week-end", listOf(OwnParagraph("Il pleut.")))
        run { app ->
            runBlocking { app.container.texts.add(saved) }
            click("Learn")
            click("Reading")
            click("Le week-end")
            click("More options")
            click("Change this text")
            write("The text", "Il pleut encore.")
        }
        run { app ->
            waitFor("Not finished yet · Change this text")
            assertEquals(saved, runBlocking { app.container.texts.all() }.single().own)
            click("Continue")
            waitFor("Not saved yet")
            click("Save")
            waitUntil("the change", 30_000) { runBlocking { app.container.texts.all() }.single().own?.paragraphs?.single()?.fr == "Il pleut encore." }
        }
    }

    @Test
    fun aRoutineHalfPastedComesBack() {
        run {
            click("Settings")
            click("Routine")
            click("Change")
            click("Paste a routine")
            write("The message", "Voici la routine de la semaine")
            click("Close")
            waitFor("Draft kept")
            click("Paste a routine")
            waitFor("Not saved yet")
        }
        run {
            waitFor("Not finished yet · New routine")
            click("Continue")
            waitFor("Voici la routine de la semaine")
            waitFor("Not saved yet")
        }
    }

    @Test
    fun whatWasWrittenBesideAnOlderDraftStays() {
        run { app ->
            runBlocking { app.container.deck.own.save(Entry(id = "custom-1", type = EntryType.Word, level = Level.A1, term = "zorglub", en = listOf("cat"))) }
            app.container.forms.open(FormKind.Card, of = "custom-1").run {
                write("zorglub", mapOf("term" to "zorglub", "english" to "tomcat", "level" to "A1"), base = mapOf("term" to "zorglub"))
                close()
            }
            click("Continue")
            waitFor("What is saved has changed since.")
            click("Discard")
            waitUntil("gone", 30_000) { !shows("What is saved has changed since.") }
            click("Undo")
            waitFor("What is saved has changed since.")
            write("English", "kitten")
            click("Show")
            onNode(hasSetTextAction() and hasText("tomcat")).assertExists()
            click("Save")
            waitUntil("the card", 30_000) { app.cards.single().en == listOf("tomcat") }
            waitUntil("the other draft", 30_000) { runBlocking { app.container.forms.waiting.first() }.singleOrNull()?.fields?.get("english") == "kitten" }
        }
    }

    @Test
    fun aLevelAloneMakesNoDraft() {
        run { app ->
            click("Add a card")
            click("More details")
            click("B2")
            click("Cancel")
            waitFor("Next for you")
            assertFalse(shows("Draft kept"))
            assertEquals(emptyList(), app.drafts)
        }
    }

    /** The page for a list opens in the place of the form. **Discard** over it would read as being about the list. */
    @Test
    fun theListOpensWithoutAWordAboutTheCard() {
        run { app ->
            click("Add a card")
            write("French", "chat")
            click("Cancel")
            waitFor("Draft kept")
            click("Add a card")
            waitUntil("nothing more to say", 30_000) { !shows("Draft kept") }
            click("Make cards from a list")
            waitFor("Your list")
            assertFalse(shows("Draft kept"))
            assertTrue(app.container.forms.saveNow() && "chat" in File(app.folder, "form_drafts.json").readText())
        }
        run {
            click("Add a card")
            waitFor("Not saved yet")
            onNode(hasSetTextAction() and hasText("chat")).assertExists()
        }
    }

    @Test
    fun todayOffersADraftForTwoWeeks() {
        fun draft(name: String, daysAgo: Int) = """{"id":"$name","kind":"Card","name":"$name","fields":{"term":"$name"},"changedAt":${System.currentTimeMillis() - daysAgo * 86_400_000L}}"""
        FileKeyValueStore(File(folders.last(), "form_drafts.json").path).edit { putString("drafts", "[${draft("vieux", 15)}]") }
        run { app ->
            waitFor("Study")
            assertFalse(shows("You were writing this, and it isn’t saved yet."))
            assertEquals(listOf("vieux"), app.drafts)
            click("Add a card")
            onNode(hasSetTextAction() and hasText("vieux")).assertExists()
        }
    }
}
