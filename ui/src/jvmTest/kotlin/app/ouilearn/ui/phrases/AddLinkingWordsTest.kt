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

package app.ouilearn.ui.phrases

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.phrases.LinkingWords
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.AssetLoader
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.FileKeyValueStore
import app.ouilearn.data.PhraseSetup
import app.ouilearn.data.ProgressWriter
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.ASKED
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.ui.MainThread
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The small linking words have no card in the decks, so adding one makes a card of the learner's own. */
class AddLinkingWordsTest {
    @get:Rule
    val main = MainThread()

    private object SourceAssets : AssetLoader {
        private val root = listOf(File("../app/src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }

        override fun read(path: String): String = File(root, path).readText()
    }

    private val db = OuiDatabase.configure(Room.inMemoryDatabaseBuilder<OuiDatabase>())
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
    private val folder = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }
    private val settings = SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
    private val deck = DeckRepository(db, settings, ContentRepository(SourceAssets))
    private val study = StudyRepository(db)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @After
    fun tearDown() = runBlocking {
        main.stopModels()
        scope.coroutineContext.job.cancelAndJoin()
        db.close()
    }

    @Test
    fun eachWordGetsOneCardThatComesFirstAndCanComeBack() = runBlocking(Dispatchers.Main) {
        val vm = main.model(PhraseViewModel(
            PhraseKind.LinkingWords, ActivityProgress(db, ProgressWriter(scope)), deck, MutableStateFlow(true),
            PhraseSetup(FileKeyValueStore(File(folder, "phrases.json").path)), scope, study,
        ))
        suspend fun own(count: Int) = withTimeout(30_000) { vm.own.first { it.size == count } }
        vm.load(settings.current())
        val words = withTimeout(30_000) { vm.items.first { it != null } }!!
        assertEquals(LinkingWords.grammar.keys, words.map { it.term }.toSet())

        // Tapped again before the first tap is saved.
        vm.add(words.take(1))
        vm.add(words.take(1))
        vm.add(words)
        own(words.size)
        val cards = deck.own.all()
        assertEquals(words.map { it.term }.sorted(), cards.map { it.term }.sorted())
        assertTrue(cards.all { card -> study.cards(card.id).all { it.priority == ASKED } })

        val (ignored, deleted) = cards
        study.setFlag(ignored.id, Flag.Ignored, settings.current())
        deck.own.delete(deleted.id)
        vm.load(settings.current())
        own(words.size - 2)

        vm.add(words)
        own(words.size)
        assertEquals(words.size, deck.own.all().size)
        assertTrue(study.cards(ignored.id).all { it.flag == Flag.None && it.priority == ASKED })
    }
}
