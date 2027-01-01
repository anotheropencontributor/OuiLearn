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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.notes.NoteLimits
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.today.TodayTile
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.DataServices
import app.ouilearn.data.NotePage
import app.ouilearn.data.SettingsRepository
import app.ouilearn.ui.Launch
import app.ouilearn.ui.LocalDesktopLanguage
import app.ouilearn.ui.Navigator
import app.ouilearn.ui.RouteScreen
import app.ouilearn.ui.SettingsRoute
import app.ouilearn.ui.TabState
import app.ouilearn.ui.notes.KeepTextDialog
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.NoteStart
import app.ouilearn.ui.notes.OpenNotes
import app.ouilearn.ui.notes.TakeNotesViewModel
import app.ouilearn.ui.notes.Taking
import app.ouilearn.ui.notes.noteLines
import app.ouilearn.ui.platform.LocalAppServices
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.note_deleted
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** My notes in the app: written beside a lesson, on a word, kept with a pin, shared from outside, and taken from a backup. */
@OptIn(ExperimentalTestApi::class)
class MyNotesTest {
    private val dir: File = Files.createTempDirectory("ouilearn").toFile()

    @Test
    fun aNoteIsWrittenBesideALessonAndStaysOpen() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Lessons")
            click("Introduce yourself")
            click("Note")
            waitFor("New note")
            // The cursor is in it from the start.
            onNode(isFocused() and hasSetTextAction()).performTextInput("je m’appelle")
            waitUntil(timeoutMillis = 30_000) { free(app).singleOrNull()?.text == "je m’appelle" }
            val note = free(app).single()
            assertEquals(listOf(NotePage(NoteLinkKind.Lesson, "a1-introduce")), runBlocking { app.container.deck.notes.observePages(note.id).first() })
            // A shortcut with Ctrl (⌘ on a Mac) still works from inside it, and the next page has the note beside it too.
            onRoot().performKeyInput { withKeyDown(commandKey) { pressKey(Key.Two) } }
            click("Count to sixty")
            waitFor("New note")
            onAllNodes(hasSetTextAction() and hasText("je m’appelle")).onFirst().performTextInput(" Anne")
            waitUntil(timeoutMillis = 30_000) { free(app).single().text.length == "je m’appelle Anne".length }
            assertEquals(2, runBlocking { app.container.deck.notes.observePages(note.id).first() }.size)
            click("Close")
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("New note")).fetchSemanticsNodes().isEmpty() }
        }
    }

    @Test
    fun aNoteIsWrittenOnAGrammarWord() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("Search words, lessons, and texts")
            field().performTextInput("dont")
            click("dont")
            waitFor("Grammar word")
            click("Note")
            field().performTextInput("la fille dont je parle")
            waitUntil(timeoutMillis = 30_000) { free(app).singleOrNull()?.text == "la fille dont je parle" }
            assertEquals(listOf(NotePage(NoteLinkKind.GrammarWord, "dont")), runBlocking { app.container.deck.notes.observePages(free(app).single().id).first() })
            // The note names the page it belongs to, and the page lists the note.
            waitFor("With dont")
            click("Back")
            waitFor("Your notes")
        }
    }

    /** Only one note a day by itself, and nothing at all of one that was opened and left. */
    @Test
    fun aNoteLeftEmptyLeavesNothing() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Lessons")
            click("Introduce yourself")
            click("Note")
            waitFor("Write or paste anything")
            click("Back")
            click("Note")
            field().performTextInput("bonjour")
            waitUntil(timeoutMillis = 30_000) { free(app).size == 1 }
            click("Back")
            click("Note")
            noteWith("bonjour").performTextClearance()
            waitFor("Put the text back")
            click("Back")
            click("Undo")
            waitUntil(timeoutMillis = 30_000) { free(app).singleOrNull()?.text == "bonjour" }
        }
    }

    @Test
    fun whatWasTypedJustBeforeTheAppClosesIsThereAgain() {
        withApp { app ->
            runDesktopComposeUiTest(width = 412, height = 915) {
                setContent { Screens(app, launch = null, onLaunchHandled = {}) }
                click("My notes")
                click("New note")
                field().performTextInput("la dernière lettre")
            }
        }
        // Two apps on one folder aren't allowed, not even one after the other in the same process.
        val copy = Files.createTempDirectory("ouilearn").toFile().also { dir.copyRecursively(it, overwrite = true) }
        withApp(copy) { app -> assertEquals("la dernière lettre", free(app).single().text) }
    }

    @Test
    fun aNoteOnAWordSavesItselfAndIsTheSameInTheList() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            val id = runBlocking { app.container.deck.finder.noteWords().at("une étagère", 6) }!!.word.id
            fun onWord() = runBlocking { app.container.deck.observeNote(id).first() }
            click("Browse")
            click("Search words, lessons, and texts")
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("etagere")
            click("une étagère")
            click("Add a note")
            onAllNodes(hasSetTextAction()).onLast().performTextInput("like étage ")
            waitUntil(timeoutMillis = 30_000) { onWord() == "like étage" }
            // The space at the end is still there for the next word.
            onAllNodes(hasSetTextAction()).onLast().performTextInput("a floor")
            waitUntil(timeoutMillis = 30_000) { onWord()?.length == "like étage a floor".length }
            onAllNodes(hasSetTextAction()).onLast().performTextInput("x".repeat(NoteLimits.TEXT))
            waitFor("too long for a note")
            assertEquals("like étage a floor".length, onWord()?.length)
            click("Done")
            click("Edit note")
            onAllNodes(hasSetTextAction()).onLast().performTextClearance()
            click("Done")
            click("Undo")
            waitUntil(timeoutMillis = 30_000) { onWord()?.length == "like étage a floor".length }
            waitFor("My note")
        }
    }

    /** What is typed while nothing can be saved shows as written, and isn't written over with the older note. */
    @Test
    fun aNoteOnAWordThatWaitsIsThereWhenThePageOpensAgain() = withApp { app ->
        val deck = app.container.deck
        val id = runBlocking { deck.finder.noteWords().at("une étagère", 6) }!!.word.id
        runBlocking { deck.saveNote(id, "a shelf") }
        fun onWord() = runBlocking { deck.observeNote(id).first() }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("Search words, lessons, and texts")
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("etagere")
            click("une étagère")
            app.withSavesHeld {
                click("Edit note")
                field().performTextReplacement("like étage")
                click("Done")
                waitFor("like étage")
                click("Back")
                click("une étagère")
                waitFor("like étage")
                click("Edit note")
                field().assertTextContains("like étage")
                field().performTextReplacement("like étage, a floor")
                click("Done")
                waitFor("like étage, a floor")
                assertEquals("a shelf", onWord())
            }
            waitUntil(timeoutMillis = 30_000) { onWord() == "like étage, a floor" }
            waitFor("like étage, a floor")
        }
    }

    @Test
    fun todaysNoteIsFoundBeforeItIsSaved() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Lessons")
            click("Introduce yourself")
            app.withSavesHeld {
                click("Note")
                field().performTextInput("bonjour")
                click("Back")
                click("Note")
                field().assertTextContains("bonjour")
            }
            waitUntil(timeoutMillis = 30_000) { free(app).singleOrNull()?.text == "bonjour" }
        }
    }

    @Test
    fun thePinKeepsAVerbAndLetsItGo() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Conjugation")
            click("Keep in My notes")
            waitUntil(timeoutMillis = 30_000) { free(app).size == 1 }
            val kept = free(app).single()
            assertEquals(NoteKind.Kept.name, kept.kind)
            assertTrue(kept.title.isNotBlank() && kept.text.lines().size > 6, kept.text)
            onAllNodes(hasContentDescription("Take out of My notes")).onFirst().assertIsOn()
            click("Take out of My notes")
            waitUntil(timeoutMillis = 30_000) { free(app).isEmpty() }
            click("Undo")
            waitUntil(timeoutMillis = 30_000) { free(app).singleOrNull() == kept }
        }
    }

    @Test
    fun thePinKeepsAnEndingAndItsNoteLeadsBack() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(startLevel = Level.B2) } }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Le or la?")
            click("Keep in My notes")
            waitUntil(timeoutMillis = 30_000) { free(app).size == 1 }
            val kept = free(app).single()
            assertEquals(NoteKind.Kept.name, kept.kind)
            assertTrue(kept.title.startsWith("-"), kept.title)
            assertTrue(kept.text.lines().size == 5 && "xceptions" in kept.text, kept.text)
            click("Take out of My notes")
            waitUntil(timeoutMillis = 30_000) { free(app).isEmpty() }
            click("Undo")
            waitUntil(timeoutMillis = 30_000) { free(app).singleOrNull() == kept }
            click("Back")
            click("Browse")
            click("My notes")
            click(kept.title)
            waitFor("Le or la?")
        }
    }

    /** The search doesn't take a note away while it is written in, and a deleted one gives way to the next. */
    @Test
    fun theNoteBesideTheListStaysWhileItIsWrittenIn() = withApp { app ->
        runBlocking {
            // The search comes with the sixth note.
            repeat(4) { app.container.deck.notes.add("Note $it", "une lampe") }
            app.container.deck.notes.add("Lundi", "un fauteuil")
            app.container.deck.notes.add("Mardi", "un fauteuil aussi")
        }
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("My notes")
            waitFor("Mardi")
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("fauteuil")
            click("Lundi")
            noteWith("un fauteuil", exact = true).performTextReplacement("une chaise")
            waitUntil(timeoutMillis = 30_000) { free(app).any { it.text == "une chaise" } }
            waitForIdle()
            onNode(hasSetTextAction() and hasText("une chaise")).assertExists()
            onAllNodes(hasContentDescription("More options")).onLast().performClick()
            click("Delete note")
            noteWith("un fauteuil aussi")
            click("Undo")
            waitUntil(timeoutMillis = 30_000) { free(app).size == 6 }
        }
    }

    /** On a phone the note says to tap a word, so one tap in a note that was only opened to read is enough. */
    @Test
    fun oneTapShowsWhatAWordMeans() = withApp { app ->
        runBlocking { app.container.deck.notes.add("Lundi", "étagère") }
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("My notes")
            click("Lundi")
            val note = noteWith("étagère")
            waitFor("Put the cursor on a word to see what it means")
            note.performTouchInput { click(Offset(30f, 30f)) }
            waitFor("Add to my cards")
            onNode(hasText("shelf", substring = true)).assertExists()
        }
    }

    /** The sizes are what a keyboard leaves of a small phone, upright and on its side, with ordinary and large text. */
    @Test
    fun aPhonesKeyboardLeavesLinesToWriteIn() = withApp { app ->
        runBlocking { app.container.deck.notes.add("Lundi, cours de français", "un chien difficile\nune valise\nbrouter\nla maison\nle jardin") }
        for ((width, height, font) in listOf(Triple(360, 370, 1f), Triple(361, 480, 1.3f), Triple(360, 380, 1.3f), Triple(362, 480, 2f), Triple(320, 330, 2f), Triple(800, 170, 1f), Triple(412, 560, 1f))) {
            runDesktopComposeUiTest(width = width, height = height) {
                setContent { CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = font)) { Screens(app, launch = Launch.Page(2), onLaunchHandled = {}) } }
                waitFor("My notes")
                // In the lowest window the bar at the bottom covers the row, and a tap would land on the bar.
                onNode(hasText("My notes") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
                click("Lundi, cours de français")
                val field = noteWith("brouter")
                field.performTextInputSelection(TextRange("un chien difficile\nune valise\nbr".length))
                waitForIdle()
                waitUntil("the word", timeoutMillis = 30_000) { onAllNodes(hasContentDescription("Back")).fetchSemanticsNodes().isNotEmpty() }
                Thread.sleep(500)
                waitForIdle()
                val lines = field.fetchSemanticsNode().boundsInRoot.height / (27 * font)
                assertTrue(lines >= if (height < 200) 2.5f else 3f, "$width x $height at $font leaves $lines lines")
            }
        }
    }

    /** Tab goes on to the line with the word, and Esc back to the page. */
    @Test
    fun theKeyboardGetsOutOfANote() = withApp { app ->
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Lessons")
            click("Introduce yourself")
            click("Note")
            waitFor("New note")
            onNode(isFocused() and hasSetTextAction()).performTextInput("une étagère")
            waitFor("Add to my cards")
            onRoot().performKeyInput { pressKey(Key.Tab) }
            onNode(isFocused() and hasText("shelf", substring = true)).assertExists()
            onRoot().performKeyInput { pressKey(Key.Tab) }
            onNode(isFocused() and hasText("Add to my cards")).assertExists()
            // The letters are still there for whoever goes on to them.
            assertTrue(onAllNodes(hasText("œ")).fetchSemanticsNodes().isNotEmpty())
            // Held down, a letter takes the focus from the text and must still be there when the button is let go.
            onNode(hasText("œ") and hasClickAction()).performMouseInput { moveTo(center); press() }
            waitForIdle()
            onNode(hasText("œ") and hasClickAction()).performMouseInput { release() }
            onNode(isFocused() and hasSetTextAction()).assertTextContains("une étagèreœ")
            onNode(isFocused() and hasSetTextAction()).performTextReplacement("une étagère")
            waitFor("Add to my cards")
            onRoot().performKeyInput { pressKey(Key.Tab); pressKey(Key.Tab) }
            onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab); pressKey(Key.Tab) } }
            onNode(isFocused() and hasSetTextAction()).assertTextContains("une étagère")
            onRoot().performKeyInput { pressKey(Key.Escape) }
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("œ")).fetchSemanticsNodes().isEmpty() }
            waitUntil(timeoutMillis = 30_000) { free(app).single().text == "une étagère" }
        }
    }

    /** Enter goes on to the text, Tab to the next button, and Esc stays on the page. None of them writes into the name. */
    @Test
    fun theKeyboardGetsOutOfTheNameOfANote() = withApp { app ->
        val id = runBlocking { app.container.deck.notes.add("Lundi", "un accord") }
        fun title() = free(app).single { it.id == id }.title
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Lessons")
            click("Introduce yourself")
            click("Note")
            waitFor("un accord")
            for (key in listOf(Key.Tab, Key.Enter)) {
                onNode(hasSetTextAction() and hasText("Lundi")).performClick()
                onRoot().performKeyInput { pressKey(key) }
                onNode(isFocused() and hasSetTextAction() and hasText("Lundi")).assertDoesNotExist()
                if (key == Key.Enter) onNode(isFocused() and hasSetTextAction()).assertTextContains("un accord")
                Thread.sleep(500)
                assertEquals("Lundi", title())
            }
            onNode(hasSetTextAction() and hasText("Lundi")).performClick()
            onRoot().performKeyInput { pressKey(Key.Escape) }
            waitForIdle()
            assertTrue(onAllNodes(isFocused() and hasSetTextAction()).fetchSemanticsNodes().isEmpty())
            onNode(hasSetTextAction() and hasText("un accord")).assertExists()
            waitFor("Introduce yourself")
        }
    }

    /** What stands in the name alone is a note too, also when it begins with the date. */
    @Test
    fun aNoteWithOnlyItsNameChangedStays() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("My notes")
            click("New note")
            waitFor("Write or paste anything")
            val name = onAllNodes(hasSetTextAction()).onFirst()
            val day = name.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
            name.performTextReplacement("$day: ask Marie")
            waitUntil(timeoutMillis = 30_000) { free(app).size == 1 }
            click("Back")
            Thread.sleep(1_000)
            waitForIdle()
            assertEquals("$day: ask Marie", free(app).single().title)
        }
    }

    @Test
    fun aCardDeletedByMistakeComesBackWithItsNote() = withApp { app ->
        val deck = app.container.deck
        val id = runBlocking {
            deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "papoter", en = listOf("to chat"))).also { deck.saveNote(it, "like « parler »") }
        }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("My notes")
            click("papoter")
            click("Delete")
            waitFor("Delete this card?")
            onAllNodes(hasText("Delete") and hasClickAction()).onLast().performClick()
            waitUntil(timeoutMillis = 30_000) { runBlocking { deck.get(id) } == null }
            click("Undo")
            waitUntil(timeoutMillis = 30_000) { runBlocking { deck.observeNote(id).first() } == "like « parler »" }
            click("papoter")
        }
    }

    /** Someone who chose their own tiles is asked once. For everyone else the tile is there already. */
    @Test
    fun theTileIsOfferedOnceToThoseWithTilesOfTheirOwn() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(todayTiles = listOf(TodayTile.Gender.name, TodayTile.Conjugation.name)) } }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            waitFor("Practice")
            click("Conjugation")
            click("Keep in My notes")
            waitFor("Kept in My notes")
            click("Add to Today")
            waitUntil(timeoutMillis = 30_000) { TodayTile.Notes.name in runBlocking { app.container.settings.current() }.todayTiles }
            click("Back")
            waitFor("Practice and notes")
            assertEquals(listOf("Gender", "Conjugation", "Notes"), runBlocking { app.container.settings.current() }.todayTiles)
        }
    }

    /** Tiles that only a newer version has don't show, so Today has the usual ones, My notes among them. */
    @Test
    fun theTileIsNotOfferedBesideTheUsualOnes() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(todayTiles = listOf("Horoscope")) } }
        val notes = OpenNotes(app.container)
        runBlocking { notes.offerTile() }
        assertNull(notes.message.value)
    }

    /** With no room to keep that the tile was offered, the offer waits for a later note, and the app goes on. */
    @Test
    fun theTileIsNotOfferedOnAFullDevice() = withApp { app ->
        val disk = PreferenceDataStoreFactory.create { File(dir, "tiles.preferences_pb") }
        runBlocking { SettingsRepository(disk).update { it.copy(todayTiles = listOf(TodayTile.Gender.name)) } }
        val full = object : DataStore<Preferences> by disk {
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) = throw IOException("No space left on device")
        }
        val notes = OpenNotes(object : DataServices by app.container.data { override val settings = SettingsRepository(full) })
        runBlocking { notes.offerTile() }
        assertNull(notes.message.value)
    }

    /** Picked again, a word shows itself, and not the one its links led to. */
    @Test
    fun aWordPickedAmongTheNotesShowsWhereverItsLinksLed() = withApp { app ->
        runBlocking {
            app.container.deck.saveNote("lx-difficile-adj", "deux f")
            app.container.deck.saveNote(app.container.deck.finder.noteWords().at("une étagère", 6)!!.word.id, "a shelf")
        }
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("My notes")
            click("deux f")
            waitFor("choosy, fussy, picky")
            click("facile")
            waitFor("easy, simple")
            click("a shelf")
            waitFor("shelf")
            click("deux f")
            waitFor("choosy, fussy, picky")
            click("facile")
            waitFor("easy, simple")
            click("deux f")
            waitFor("choosy, fussy, picky")
        }
    }

    /** Setup after a reset has no note beside it, nothing to undo, and no text still to ask about. */
    @Test
    fun aResetLeavesNothingOfTheNotes() = withApp { app ->
        val notes = OpenNotes(app.container)
        var restarted = false
        val nav = object : Navigator {
            override fun open(route: Any) = Unit
            override fun close() = false
            override fun replace(route: Any) = Unit
            override fun showTab(index: Int) = Unit
            override fun openSettings(folder: String) = Unit
            override fun finishSetup() = Unit
            override fun restart() {
                restarted = true
            }
        }
        val id = runBlocking { app.container.deck.notes.add("Cours", "un accord") }
        runDesktopComposeUiTest(width = 1440, height = 900) {
            setContent {
                CompositionLocalProvider(LocalAppServices provides app.container, LocalDesktopLanguage provides app.languages, LocalOpenNotes provides notes) {
                    RouteScreen(SettingsRoute, nav, TabState(learnTab = 0, onLearnTab = {}))
                }
            }
            notes.openBeside(NoteStart(id), page = null)
            notes.say(Res.string.note_deleted) {}
            notes.shared = "Bonjour"
            click("Backups and data")
            click("Reset OuiLearn")
            click("I understand this can’t be undone")
            click("Erase everything")
            waitUntil(timeoutMillis = 60_000) { restarted }
            assertNull(notes.beside)
            assertNull(notes.message.value)
            assertNull(notes.shared)
        }
    }

    /** Android can close the app while the learner copies something elsewhere, and keeps only what the page saves. */
    @Test
    fun theQuestionAboutASharedTextComesBack() = withApp { app ->
        fun question(saved: Map<String, List<Any?>>?, text: String?, test: DesktopComposeUiTest.(OpenNotes) -> Unit): Map<String, List<Any?>> {
            val notes = OpenNotes(app.container).also { it.shared = text }
            val registry = SaveableStateRegistry(saved) { true }
            var kept = emptyMap<String, List<Any?>>()
            runDesktopComposeUiTest(width = 412, height = 915) {
                setContent { CompositionLocalProvider(LocalSaveableStateRegistry provides registry) { KeepTextDialog(notes, onCards = {}) {} } }
                waitForIdle()
                test(notes)
                // While the page is still there, as Android does.
                kept = registry.performSave()
            }
            return kept
        }
        val text = "Cours déplacé\nBonjour à tous,\nà jeudi !"
        val asked = question(null, text) { waitFor("Make a note") }
        val answered = question(asked, null) { notes ->
            waitFor("Make a note")
            assertEquals(text, notes.shared)
            click("Cancel")
            waitForIdle()
        }
        val _ = question(answered, null) { notes -> assertNull(notes.shared) }
        // There is nothing to answer about one that is too long, which would weigh on what the system keeps.
        val long = question(null, "mot ".repeat(20_000)) { waitFor("Close") }
        val _ = question(long, null) { notes -> assertNull(notes.shared) }
    }

    @Test
    fun aTextSharedFromOutsideMakesANote() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Keep("Cours déplacé\nBonjour à tous,\nà jeudi !"), onLaunchHandled = {}) }
            click("Make a note")
            waitFor("Bonjour à tous")
            waitUntil(timeoutMillis = 30_000) { free(app).size == 1 }
            free(app).single().let {
                assertEquals(NoteKind.Pasted.name, it.kind)
                assertEquals("Cours déplacé" to "Bonjour à tous,\nà jeudi !", it.title to it.text)
            }
        }
    }

    /** The question about a shared text comes alone, and the tour after its answer. */
    @Test
    fun theTourWaitsForASharedText() = withApp { app ->
        runBlocking { app.container.settings.update { it.copy(tutorialSeen = false) } }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Keep("Bonjour à tous,\nà jeudi !"), onLaunchHandled = {}) }
            waitFor("Keep this text in My notes?")
            assertTrue(onAllNodes(hasContentDescription("Skip the tour")).fetchSemanticsNodes().isEmpty())
            click("Cancel")
            waitFor("Skip the tour")
        }
    }

    /** What is shared next isn't behind the question about the text before it, which comes again on Today. */
    @Test
    fun aQuestionLeftOpenMakesWayForWhatIsSharedNext() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            var launch by mutableStateOf<Launch?>(Launch.Keep("Bonjour à tous,\nà jeudi !"))
            setContent { Screens(app, launch = launch, onLaunchHandled = { launch = null }) }
            waitFor("Keep this text in My notes?")
            launch = Launch.NotRead()
            waitFor("This file couldn’t be opened.")
            assertTrue(onAllNodes(hasText("Keep this text in My notes?")).fetchSemanticsNodes().isEmpty())
            launch = Launch.LookUp("chat")
            waitFor("cat")
            assertTrue(onAllNodes(hasText("This file couldn’t be opened.")).fetchSemanticsNodes().isEmpty())
            click("Back")
            waitFor("Keep this text in My notes?")
            click("Cancel")
            waitUntil(timeoutMillis = 30_000) { app.container.waitingTexts.current.value.isEmpty() }
        }
    }

    @Test
    fun aSharedTextThatIsTooLongIsRefused() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = Launch.Keep("mot ".repeat(NoteLimits.TEXT)), onLaunchHandled = {}) }
            waitFor("This text is too long for a note")
            click("Close")
            assertTrue(free(app).isEmpty())
        }
    }

    @Test
    fun theSearchFindsNotesAndTheListItself() = withApp { app ->
        runBlocking { app.container.deck.notes.add("Lundi", "une phrase entendue au café") }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Browse")
            click("Search words, lessons, and texts")
            onAllNodes(hasSetTextAction()).onFirst().performTextInput("entendue cafe")
            click("Lundi")
            noteWith("une phrase entendue au café")
        }
    }

    /** The search comes with the sixth note, and doesn't go from under the cursor when one is deleted. */
    @Test
    fun theSearchOfTheListStaysOnceItIsThere() = withApp { app ->
        val notes = app.container.deck.notes
        val ids = runBlocking { List(5) { notes.add("Note $it", "phrase $it") } }
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            fun fields() = onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size
            click("My notes")
            waitFor("Note 4")
            assertEquals(0, fields())
            runBlocking { notes.add("Note 5", "phrase 5") }
            waitUntil(timeoutMillis = 30_000) { fields() == 1 }
            field().performTextInput("phrase")
            runBlocking { notes.delete(setOf(ids.first())) }
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasText("Note 0")).fetchSemanticsNodes().isEmpty() }
            field().performTextClearance()
            waitForIdle()
            assertEquals(1, fields())
        }
    }

    /** The notes come, and nothing else does; Undo takes out just those. */
    @Test
    fun notesAreTakenFromABackupAndGivenBack() = withApp { app ->
        val data = app.container
        val backup = File(dir, "notes.ouilearn")
        runBlocking {
            data.deck.notes.add("On the phone", "un mot")
            data.backups.export(backup.path, null)
            data.backups.reset()
            data.deck.notes.add("Here", "deux mots")
            data.settings.update { it.copy(dailyGoal = 40) }
            val here = free(app)
            val taking = TakeNotesViewModel(data)

            taking.picked(backup.path)
            val ask = assertIs<Taking.Ask>(taking.settled())
            assertEquals(1, ask.would.added)
            assertEquals(here, free(app), "nothing comes before the learner says so")
            taking.take(ask)
            val taken = assertIs<Taking.Taken>(taking.settled { it is Taking.Taken })
            assertEquals(setOf("Here", "On the phone"), free(app).mapTo(HashSet()) { it.title })
            assertEquals(40, data.settings.current().dailyGoal)
            taking.undo(taken)
            taking.settled { it is Taking.Told }
            assertEquals(here, free(app))

            // A file that isn't a backup changes nothing and says so.
            val other = File(dir, "other.ouilearn").apply { writeText("not a backup") }
            taking.dismiss()
            taking.picked(other.path)
            assertIs<Taking.Told>(taking.settled())
            assertEquals(here, free(app))
        }
    }

    @Test
    fun notesInABackupWithAPasswordWaitForTheRightOne() = withApp { app ->
        val data = app.container
        val backup = File(dir, "locked.ouilearn")
        runBlocking {
            data.deck.notes.add("On the phone", "un mot")
            data.backups.export(backup.path, "bonjour".toCharArray())
            data.backups.reset()
            val taking = TakeNotesViewModel(data)

            taking.picked(backup.path)
            assertEquals(Taking.Password(backup.path, wrong = false), taking.settled())
            val typed = "bonsoir".toCharArray()
            taking.unlock(backup.path, typed)
            assertEquals(Taking.Password(backup.path, wrong = true), taking.settled { it is Taking.Password && it.wrong })
            assertTrue(typed.all { it == ' ' }, "the password doesn't stay in memory")
            taking.unlock(backup.path, "bonjour".toCharArray())
            taking.take(assertIs<Taking.Ask>(taking.settled { it is Taking.Ask }))
            taking.settled { it is Taking.Taken }
            assertEquals(listOf("On the phone"), free(app).map { it.title })
        }
    }

    /** The lesson a note was written with is opened to be read again, not to be finished. */
    @Test
    fun aLessonOpenedFromANoteKeepsTheOneLeftHalfway() = withApp { app ->
        runDesktopComposeUiTest(width = 412, height = 915) {
            setContent { Screens(app, launch = null, onLaunchHandled = {}) }
            click("Learn")
            click("Lessons")
            click("Introduce yourself")
            click("Note")
            field().performTextInput("bonjour")
            waitUntil(timeoutMillis = 30_000) { free(app).size == 1 }
            click("Back")
            click("Back")
            click("Today")
            click("My notes")
            waitFor("bonjour")
            app.container.lastActivity.record(ActivityKind.Lesson, "a1-greetings")
            val left = app.container.lastActivity.leftLesson()
            onNode(hasText("bonjour", substring = true) and hasClickAction()).performClick()
            click("Introduce yourself")
            // The button in the lesson's bar.
            waitUntil(timeoutMillis = 30_000) { onAllNodes(hasContentDescription("Note") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
            assertEquals(left, app.container.lastActivity.leftLesson())
        }
    }

    /** Today names the last note and My notes lists them all, so years of notes must not hold up a page. */
    @OptIn(ExperimentalForInheritanceCoroutinesApi::class)
    @Test
    fun theNotesAreReadOffTheMainThread() = withApp { app ->
        val data = app.container
        val threads = CopyOnWriteArraySet<Thread>()
        val watched = object : DataServices by data {
            override val deckReady = object : StateFlow<Boolean> by data.deckReady {
                override suspend fun collect(collector: FlowCollector<Boolean>): Nothing {
                    threads += Thread.currentThread()
                    data.deckReady.collect(collector)
                }
            }
        }
        runBlocking { watched.noteLines().first() }
        assertTrue(threads.isNotEmpty())
        assertFalse(Thread.currentThread() in threads)
    }

    private suspend fun TakeNotesViewModel.settled(done: (Taking) -> Boolean = { true }): Taking = withTimeout(30_000) {
        while (state?.let(done) != true) delay(20)
        state!!
    }

    /** Every save during [block] waits for its end, as on a device with no room left. */
    private fun DesktopApp.withSavesHeld(block: () -> Unit) {
        val end = CompletableDeferred<Unit>()
        CoroutineScope(Dispatchers.IO).launch { container.data.progress.writer.exclusive { end.await() } }
        try {
            block()
        } finally {
            end.complete(Unit)
        }
    }

    private fun free(app: DesktopApp) = runBlocking { app.container.deck.notes.observeFree().first() }

    private fun DesktopComposeUiTest.field() = onAllNodes(hasSetTextAction()).onLast()

    private fun DesktopComposeUiTest.waitFor(text: String) = waitUntil(text, timeoutMillis = 30_000) {
        onAllNodes(hasText(text, substring = true) or hasContentDescription(text)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun DesktopComposeUiTest.click(name: String) {
        val button = (hasContentDescription(name) or hasText(name)) and hasClickAction() and !hasSetTextAction()
        fun shown() = onAllNodes(button).fetchSemanticsNodes().isNotEmpty()
        waitUntil(name, timeoutMillis = 30_000) {
            if (!shown()) { val _ = runCatching { onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(button) } }
            shown()
        }
        val _ = runCatching { onAllNodes(button).onFirst().performScrollTo() }
        onAllNodes(button).onFirst().performClick()
        waitForIdle()
    }

    private fun withApp(dir: File = this.dir, test: (DesktopApp) -> Unit) = withDesktopApp({ pastSetup(it).copy(firstDays = false) }, folder = dir, test = test)
}
