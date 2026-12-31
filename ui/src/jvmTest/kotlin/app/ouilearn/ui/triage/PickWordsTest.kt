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

package app.ouilearn.ui.triage

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.data.AssetLoader
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckInstaller
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.data.KnownLevel
import app.ouilearn.data.Offer
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.Sort
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.TriageHistory
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.ui.MainThread
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class PickWordsTest {
    private object SourceAssets : AssetLoader {
        private val root = listOf(File("../app/src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }

        override fun read(path: String): String = File(root, path).readText()
    }

    @get:Rule
    val main = MainThread()

    @Test
    fun theWordsLeftUntickedDontBringTheOfferBack() = runBlocking {
        val db = OuiDatabase.configure(Room.inMemoryDatabaseBuilder<OuiDatabase>())
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val folder = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
        val entries = (1..50).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A2, term = "mot$it", en = listOf("word $it")) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
        settings.update { it.copy(startLevel = Level.B1) }
        val study = StudyRepository(db)
        (1..10).forEach { study.setFlag("w$it", Flag.Mastered, settings.current()) }
        assertEquals(Offer.KnownWords(KnownLevel(Level.A2, 40)), study.offer(settings.current()))

        val deck = DeckRepository(db, settings, ContentRepository(SourceAssets))
        val vm = PickWordsViewModel(deck, MutableStateFlow(true), settings, study, TriageHistory(FileKeyValueStore(File(folder, "sorted.json").path)), known = "A2")
        try {
            withTimeout(30_000) { vm.state.first { it.selected.size == 40 } }
            (11..40).forEach { vm.toggle("w$it") }
            val batch = withContext(Dispatchers.Main) { vm.apply(Sort.Familiar)!! }
            assertEquals(10, batch.ids.size)
            assertEquals("still many to check", KnownLevel(Level.A2, 30), study.knownLevel(settings.current()))
            assertNull(study.offer(settings.current()))

            // Taking back a second batch leaves the first one's answer.
            withContext(Dispatchers.Main) {
                vm.select(listOf("w11", "w12"))
                vm.undo(vm.apply(Sort.Familiar)!!)
            }
            withTimeout(30_000) { vm.state.first { it.words.size == 30 } }
            assertNull(study.offer(settings.current()))

            withContext(Dispatchers.Main) { vm.undo(batch) }
            withTimeout(30_000) { vm.state.first { it.words.size == 40 } }
            assertEquals(Offer.KnownWords(KnownLevel(Level.A2, 40)), study.offer(settings.current()))
        } finally {
            vm.viewModelScope.coroutineContext.job.cancelAndJoin()
            db.close()
        }
    }

    @Test
    fun anUndoIsDoneAlsoWhenThePageClosesAtOnce() = runBlocking {
        val db = OuiDatabase.configure(Room.inMemoryDatabaseBuilder<OuiDatabase>())
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val folder = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
        val entries = (1..5).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A1, term = "mot$it", en = listOf("word $it")) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
        settings.update { it.copy(startLevel = Level.B1) }
        val study = StudyRepository(db)
        val history = TriageHistory(FileKeyValueStore(File(folder, "sorted.json").path))
        study.setFlag("w1", Flag.Mastered, settings.current())
        history.push("w1", Sort.Familiar)
        suspend fun flags() = db.cards().forEntries(listOf("w1")).map { it.flag }.toSet()
        assertEquals(setOf(Flag.Mastered), flags())
        val vm = TriageViewModel(DeckRepository(db, settings, ContentRepository(SourceAssets)), MutableStateFlow(true), settings, NoSpeaker, study, history)
        try {
            withTimeout(30_000) { vm.state.first { it.canUndo && it.entry != null } }
            withContext(Dispatchers.Main) {
                vm.undo()
                vm.viewModelScope.cancel()
            }
            vm.viewModelScope.coroutineContext.job.join()
            assertEquals(emptyList<Pair<String, Sort>>(), history.all())
            assertEquals(setOf(Flag.None), flags())
        } finally {
            vm.viewModelScope.coroutineContext.job.cancelAndJoin()
            db.close()
        }
    }

    private object NoSpeaker : Speaker {
        override val speaking: StateFlow<String?> = MutableStateFlow(null)

        override fun say(text: String, settings: Settings) = Unit

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = SpeechEnd.NoVoice

        override fun stop() = Unit
    }
}
