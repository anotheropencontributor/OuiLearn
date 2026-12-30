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

package app.ouilearn.ui.components

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.MarkWord
import app.ouilearn.data.AssetLoader
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckInstaller
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The sheet that opens on a tapped word, for the words that aren't cards until the learner adds them. */
class WordToolsTest {
    private lateinit var db: OuiDatabase
    private lateinit var decks: DeckRepository
    private lateinit var tools: WordTools
    private val scope = CoroutineScope(Dispatchers.Default + Job())

    private object NoSpeech : Speaker {
        override val speaking: StateFlow<String?> = MutableStateFlow(null)

        override fun say(text: String, settings: Settings) = Unit

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = SpeechEnd.NoVoice

        override fun stop() = Unit
    }

    private object NoAssets : AssetLoader {
        override fun read(path: String): String = error("not used: $path")
    }

    @Before
    fun setUp() {
        db = OuiDatabase.configure(Room.inMemoryDatabaseBuilder<OuiDatabase>())
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val folder = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
        // The decks are never ready here: the sheet doesn't need the words of a text.
        decks = DeckRepository(db, settings, ContentRepository(NoAssets))
        tools = WordTools(decks, MutableStateFlow(false), settings, NoSpeech, StudyRepository(db), scope)
    }

    @After
    fun tearDown() = runBlocking {
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    private fun sheet(ready: (WordSheetUi) -> Boolean = { true }): WordSheetUi =
        runBlocking { withTimeout(30_000) { tools.sheet.first { it != null && ready(it) }!! } }

    @Test
    fun aWordAddedFromItsSheetIsNotOfferedAgain() {
        val word = MarkWord("grammar:à", "à", "to, at", Level.A1, grammar = true)
        tools.open(word)
        assertEquals(WordStatus.Grammar, sheet().status)
        tools.learn()
        val added = sheet { it.added }.id
        tools.close()

        // The text still has the word as it was found when it opened.
        tools.open(word)
        val again = sheet()
        assertEquals(added, again.id)
        assertEquals(WordStatus.Queued, again.status)
        tools.learn()
        assertEquals(1, runBlocking { db.entries().custom() }.size)
    }

    /** « Avec » has a card in the deck, so adding it asks for that one. The sheet still leads to the page of the word. */
    @Test
    fun aSmallWordWithACardAddsThatCard() {
        val card = Entry(id = "mot-avec", type = EntryType.Word, term = "avec", en = listOf("with"), level = Level.A1, pos = "préposition")
        runBlocking { DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = listOf(card))) }
        tools.open(MarkWord("grammar:avec", "avec", "with", Level.A1, grammar = true, card = card.id))
        val sheet = sheet()
        assertEquals(WordStatus.New to null, sheet.status to sheet.id)
        tools.learn()
        assertEquals(WordStatus.Queued, sheet { it.added }.status)
        assertTrue(runBlocking { db.entries().custom() }.isEmpty())
        assertTrue(runBlocking { db.cards().forEntry(card.id) }.any { it.priority > 0 })
    }

    @Test
    fun anOwnCardShowsWhatTheTextSaysOnlyWhenItDiffers() {
        val old = MarkWord(WordMarks.GLOSSARY_PREFIX + "point", "point", "not at all", Level.C2)
        tools.open(old)
        sheet()
        tools.learn()
        sheet { it.added }
        tools.close()

        tools.open(old)
        assertNull(sheet().textNote)
        tools.close()
        tools.open(old.copy(gloss = "a stitch"))
        assertEquals("a stitch", sheet().textNote)
    }

    @Test
    fun aFormWithTwoReadingsLeadsFromOneToTheOtherAndBack() {
        val (adjective, verb) = runBlocking {
            study("déplacé", "inappropriate", "adjective") to study("déplacer", "to move", "verb")
        }
        tools.open(adjective.copy(surface = "déplacé", other = verb))
        val first = sheet()
        assertEquals("inappropriate", first.gloss)
        assertEquals("déplacer", first.other?.term)

        tools.openOther()
        val second = sheet { it.id == verb.id }
        assertEquals("to move", second.gloss)
        assertEquals("déplacé", second.surface)
        assertEquals(adjective.id, second.other?.id)

        tools.openOther()
        assertEquals(verb.id, sheet { it.id == adjective.id }.other?.id)
    }

    /** A card in the decks, as a text finds it. */
    private suspend fun study(term: String, meaning: String, pos: String): MarkWord {
        val id = decks.own.save(Entry(id = "", type = EntryType.Word, term = term, en = listOf(meaning), level = Level.B2, pos = pos))
        return MarkWord(id, term, meaning, Level.B2, pos)
    }

    @Test
    fun theOtherReadingIsOnlyThereForTheWordTapped() {
        val moved = MarkWord("verb", "déplacer", "to move", Level.B2, "verb")
        val out = MarkWord("adjective", "déplacé", "inappropriate", Level.C1, "adjective")
        assertEquals(moved, FoundWord(0, 7, "Déplacé", out, underline = false, other = moved).tapped().other)
        assertNull(FoundWord(0, 7, "Déplacé", out, underline = false).tapped().other)
    }
}
