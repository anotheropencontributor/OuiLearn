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
import app.ouilearn.core.deck.Level
import app.ouilearn.core.text.MarkWord
import app.ouilearn.data.AssetLoader
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.ui.platform.Speaker
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** The sheet that opens on a tapped word, for the words that aren't cards until the learner adds them. */
class WordToolsTest {
    private lateinit var db: OuiDatabase
    private lateinit var tools: WordTools
    private val scope = CoroutineScope(Dispatchers.Default + Job())

    private object NoSpeech : Speaker {
        override val speaking: StateFlow<String?> = MutableStateFlow(null)

        override fun speak(text: String, settings: Settings) = Unit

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
        tools = WordTools(DeckRepository(db, settings, ContentRepository(NoAssets)), MutableStateFlow(false), settings, NoSpeech, StudyRepository(db), scope)
    }

    @After
    fun tearDown() {
        scope.cancel()
        db.close()
    }

    private fun sheet(ready: (WordSheetUi) -> Boolean = { true }): WordSheetUi =
        runBlocking { withTimeout(10_000) { tools.sheet.first { it != null && ready(it) }!! } }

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
}
