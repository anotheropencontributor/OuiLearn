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

package app.ouilearn.ui.browse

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
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.ui.platform.Speaker
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Searching lists the best matches first, an order the learner picks holds while they search, and
 * the verb forms are those of verbs only.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BrowseSortTest {
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var deck: DeckRepository

    private object NoSpeech : Speaker {
        override val speaking: StateFlow<String?> = MutableStateFlow(null)

        override fun speak(text: String, settings: Settings) = Unit

        override fun stop() = Unit
    }

    /** The app's own grammar words and word forms, which Browse searches along with the cards. */
    private object SourceAssets : AssetLoader {
        private val root = listOf(File("../app/src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }

        override fun read(path: String): String = File(root, path).readText()
    }

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = OuiDatabase.configure(Room.inMemoryDatabaseBuilder<OuiDatabase>())
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val folder = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }
        settings = SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
        // Made-up words, so no grammar word or form of a real one gets in among them.
        val entries = listOf(
            Entry(id = "w1", type = EntryType.Word, level = Level.A1, term = "abrimbal", en = listOf("first thing")),
            Entry(id = "w2", type = EntryType.Word, level = Level.A1, term = "brimbalet", en = listOf("second thing")),
            Entry(id = "w3", type = EntryType.Word, level = Level.B2, term = "brimbal", en = listOf("third thing")),
            Entry(id = "v1", type = EntryType.Word, level = Level.A1, term = "glomber", en = listOf("to glomb"), pos = "verbe"),
            Entry(id = "a1", type = EntryType.Word, level = Level.A1, term = "glombier", en = listOf("glombish"), pos = "adjectif"),
        )
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
        deck = DeckRepository(db, settings, ContentRepository(SourceAssets))
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun browse(test: suspend BrowseViewModel.() -> Unit) = runBlocking {
        val vm = BrowseViewModel(deck, MutableStateFlow(true), settings, NoSpeech, StudyRepository(db))
        try {
            vm.test()
        } finally {
            vm.viewModelScope.cancel()
        }
    }

    /** The test words in the order of the list made for the filter now set. */
    private suspend fun BrowseViewModel.shown(): List<String> = withTimeout(20_000) {
        val now = filter.value
        results.filterNotNull().first { it.filter == now }.items
            .filterIsInstance<BrowseItem.Entry>()
            .map { it.browseRow.row.term }
            .filter { "brimbal" in it }
    }

    @Test
    fun withNothingTypedTheListIsAToZ() = browse {
        assertEquals(BrowseSort.Alphabetical, filter.value.shownSort)
        assertEquals(listOf("abrimbal", "brimbal", "brimbalet"), shown())
    }

    @Test
    fun searchingPutsTheWordItselfFirst() = browse {
        query("brimbal")
        assertEquals(BrowseSort.BestMatch, filter.value.shownSort)
        assertEquals("brimbal", shown().first())
    }

    @Test
    fun aToZPickedWhileSearchingIsKept() = browse {
        query("brimbal")
        sort(BrowseSort.Alphabetical)
        assertEquals(listOf("abrimbal", "brimbal", "brimbalet"), shown())

        query("brimba")
        assertEquals(BrowseSort.Alphabetical, filter.value.shownSort)
        assertEquals(listOf("abrimbal", "brimbal", "brimbalet"), shown())
    }

    @Test
    fun levelPickedBeforeSearchingIsKept() = browse {
        sort(BrowseSort.Level)
        query("brimbal")
        assertEquals(listOf("abrimbal", "brimbalet", "brimbal"), shown())
    }

    @Test
    fun bestMatchCanBePickedAgain() = browse {
        query("brimbal")
        sort(BrowseSort.Level)
        sort(BrowseSort.BestMatch)
        assertNull(filter.value.sort)
        assertEquals("brimbal", shown().first())
    }

    @Test
    fun clearingTheFiltersGoesBackToTheUsualOrder() = browse {
        sort(BrowseSort.Level)
        clearFilters()
        assertNull(filter.value.sort)
        query("brimbal")
        assertEquals(BrowseSort.BestMatch, filter.value.shownSort)
    }

    @Test
    fun verbFormsComeFromVerbsOnly() = browse {
        // The learner's own cards have no part of speech, so their forms are still listed.
        deck.saveCustom(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "glombiner", en = listOf("to glombine")))
        toggleVerbForms()
        query("glomb")
        val now = filter.value
        val forms = withTimeout(20_000) {
            results.filterNotNull().first { it.filter == now && it.items.any { item -> item is BrowseItem.VerbForm } }.items
        }.filterIsInstance<BrowseItem.VerbForm>()
        assertEquals(setOf("glomber", "glombiner"), forms.map { it.infinitive }.toSet())
        assertTrue(forms.any { it.form == "glombons" })
    }

    @Test
    fun aToZPickedWithNothingTypedLeavesSearchesOnBestMatch() {
        val picked = BrowseFilter().sortedBy(BrowseSort.Alphabetical)
        assertNull(picked.sort)
        assertEquals(BrowseSort.BestMatch, picked.copy(query = "maison").shownSort)
    }

    @Test
    fun bestMatchNeedsSomethingToMatch() {
        val searched = BrowseFilter(query = "maison").sortedBy(BrowseSort.Level)
        assertEquals(BrowseSort.Level, searched.copy(query = "").shownSort)
        assertEquals(BrowseSort.Alphabetical, BrowseFilter(query = "   ", sort = BrowseSort.BestMatch).shownSort)
    }
}
