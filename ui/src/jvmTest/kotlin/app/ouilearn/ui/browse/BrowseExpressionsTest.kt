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
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.text.BrowseSearch
import app.ouilearn.data.AssetLoader
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.ui.MainThread
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Every expression of the decks, typed whole in Browse the ways learners type it. */
class BrowseExpressionsTest {
    @get:Rule
    val main = MainThread()

    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var deck: DeckRepository

    private object NoSpeech : Speaker {
        override val speaking: StateFlow<String?> = MutableStateFlow(null)
        override fun say(text: String, settings: Settings) = Unit
        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = SpeechEnd.NoVoice
        override fun stop() = Unit
    }

    private object SourceAssets : AssetLoader {
        private val root = listOf(File("../app/src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        override fun read(path: String): String = File(root, path).readText()
    }

    @Before
    fun setUp() {
        db = OuiDatabase.configure(Room.inMemoryDatabaseBuilder<OuiDatabase>())
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val folder = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }
        settings = SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
        deck = DeckRepository(db, settings, ContentRepository(SourceAssets))
    }

    @After
    fun tearDown() = runBlocking {
        main.stopModels()
        db.close()
    }

    private fun plain(text: String) = BrowseSearch.normalize(text, strictAccents = false)

    /** Goes through [typed] in eight lists at once, as each search waits for the typing to stop. More would fill the memory of the tests. */
    private suspend fun search(typed: Collection<String>, onResult: (String, List<BrowseItem>) -> Unit) = withContext(Dispatchers.Main) {
        val left = ConcurrentLinkedQueue(typed)
        List(8) {
            launch {
                val list = main.model(BrowseViewModel(deck, MutableStateFlow(true), settings, NoSpeech, StudyRepository(db)))
                while (true) {
                    val query = left.poll() ?: break
                    list.query(query)
                    onResult(query, withTimeout(60_000) { list.results.filterNotNull().first { it.filter.query == query } }.items)
                }
            }
        }.joinAll()
        // Each list holds every word of the decks, too much memory to keep until the test ends.
        main.stopModels()
    }

    @Test
    fun anExpressionTypedWholeComesFirst() = runBlocking {
        deck.installBundledDecks()
        val expressions = deck.allEntries().filter { it.type == EntryType.Expression || it.type == EntryType.Idiom }
        assertTrue(expressions.size > 700)

        // Its names, as « se casser la tête » and « casser la tête », with and without accents.
        val names = expressions.flatMap { BrowseSearch.names(it.term) }.filter { ' ' in it }
        val misplaced = ConcurrentLinkedQueue<String>()
        search(names.flatMapTo(LinkedHashSet()) { listOf(it, plain(it)) }) { query, items ->
            val first = (items.firstOrNull() as? BrowseItem.Entry)?.browseRow?.row?.term.orEmpty()
            if (BrowseSearch.names(first).none { plain(it) == plain(query) }) misplaced += "$query: $first"
        }
        assertEquals(emptyList<String>(), misplaced.sorted())

        // Its first meaning, after nothing but others that hold the same meaning: « il pleut », on the page of
        // « pleuvoir », is "it's raining" before « il mouille ».
        val meanings = expressions.groupBy({ it.en.first() }, { it.id })
        search(meanings.keys) { query, items ->
            val meaning = BrowseSearch(query)
            val above = items.takeWhile { it !is BrowseItem.Entry || it.browseRow.row.id !in meanings.getValue(query) }
            val other = above.firstOrNull {
                when (it) {
                    is BrowseItem.Entry -> it.browseRow.said == null && !meaning.matches(it.browseRow.row.searchText)
                    is BrowseItem.Grammar -> !meaning.matchesText(it.word.gloss)
                    is BrowseItem.VerbForm -> true
                }
            }
            if (other != null || above.size == items.size) misplaced += "$query: ${other?.displayTerm ?: "not found"}"
        }
        assertEquals(emptyList<String>(), misplaced.sorted())
    }

    /** Study never brings these up, so a search is one of the two ways to them. */
    @Test
    fun aRareCardIsFoundByItsName() = runBlocking {
        deck.installBundledDecks()
        val (unlisted, listed) = deck.allEntries().partition { it.unlisted }
        val rare = unlisted.filter { it.rare }
        assertTrue(rare.size > 200)
        // « couture » is a search for sewing, not for « couturé ».
        val ordinary = listed.mapTo(HashSet()) { it.term }

        val byName = rare.groupBy({ it.term }, { it.id })
        val missing = ConcurrentLinkedQueue<String>()
        search(byName.keys + byName.keys.map { plain(it) }.filter { it !in ordinary }) { query, items ->
            val ids = byName.filterKeys { it == query || plain(it) == query }.values.flatten()
            if (items.none { it is BrowseItem.Entry && it.browseRow.row.id in ids }) missing += "$query: ${items.firstOrNull()?.displayTerm}"
        }
        assertEquals(emptyList<String>(), missing.sorted())
    }

    @Test
    fun strictAccentsNeedTheAccentsOfTheExpression() = runBlocking {
        deck.installBundledDecks()
        settings.update { it.copy(strictAccentsSearch = true) }
        search(listOf("casser la tête", "casser la tete")) { query, items ->
            assertEquals(query, query == "casser la tête", items.firstOrNull()?.displayTerm == "se casser la tête")
        }
    }
}
