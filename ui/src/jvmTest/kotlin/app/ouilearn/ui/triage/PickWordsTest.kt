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
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.Sort
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.TriageHistory
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import java.io.File
import java.nio.file.Files
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PickWordsTest {
    private object SourceAssets : AssetLoader {
        private val root = listOf(File("../app/src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }

        override fun read(path: String): String = File(root, path).readText()
    }

    // One thread, as in the app. Otherwise the test sees a new list before the undo that made it has ended.
    private val main = Executors.newSingleThreadExecutor().asCoroutineDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(main)

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        main.close()
    }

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
            withTimeout(20_000) { vm.state.first { it.selected.size == 40 } }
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
            withTimeout(20_000) { vm.state.first { it.words.size == 30 } }
            assertNull(study.offer(settings.current()))

            withContext(Dispatchers.Main) { vm.undo(batch) }
            withTimeout(20_000) { vm.state.first { it.words.size == 40 } }
            assertEquals(Offer.KnownWords(KnownLevel(Level.A2, 40)), study.offer(settings.current()))
        } finally {
            vm.viewModelScope.coroutineContext.job.cancelAndJoin()
            db.close()
        }
    }
}
