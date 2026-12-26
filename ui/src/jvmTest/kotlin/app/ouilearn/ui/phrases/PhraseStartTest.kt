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
import app.ouilearn.core.deck.Level
import app.ouilearn.core.phrases.LinkingWords
import app.ouilearn.core.phrases.PhraseDrill
import app.ouilearn.core.phrases.PhraseExercise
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** What a trainer's first page offers, with the decks as they are. */
class PhraseStartTest {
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

    private val ready = MutableStateFlow(false)

    private fun model(kind: PhraseKind) = main.model(PhraseViewModel(
        kind, ActivityProgress(db, ProgressWriter(scope)), deck, ready,
        PhraseSetup(FileKeyValueStore(File(folder, "phrases.json").path)), scope, study,
    ))

    @Test
    fun aRoundHasAsManyQuestionsAsItsCardSays() = runBlocking(Dispatchers.Main) {
        deck.installBundledDecks()
        ready.value = true
        for (kind in PhraseKind.entries) {
            val vm = model(kind)
            vm.load(settings.current())
            val items = withTimeout(30_000) { vm.items.first { it != null } }!!
            for (level in items.map { it.level }.toSet()) {
                vm.update { it.copy(levels = setOf(level), levelsPicked = true, roundSize = 20) }
                val said = vm.questionCount(items, vm.choices())
                if (said == 0) {
                    assertTrue("$kind at $level", vm.askable().isEmpty())
                    continue
                }
                vm.start()
                assertEquals("$kind at $level", said, vm.round.value.size)
                // One kind alone is only offered where it makes a round, not a single question.
                for (exercise in vm.askable()) {
                    vm.start(exercise)
                    assertTrue("$kind at $level, $exercise: ${vm.round.value.size}", vm.round.value.size >= PhraseDrill.LEAST_OF_ONE_KIND)
                }
            }
            if (kind == PhraseKind.LinkingWords) {
                vm.update { it.copy(levels = setOf(Level.A1), levelsPicked = true) }
                assertFalse(PhraseExercise.Gap in vm.askable())
                assertTrue(PhraseExercise.Meaning in vm.askable())
            }
        }
    }

    @Test
    fun aKindPressedBeforeThePhrasesAreThereStartsOnceTheyAre() = runBlocking(Dispatchers.Main) {
        deck.installBundledDecks()
        val vm = model(PhraseKind.Expressions)
        vm.load(settings.current())
        vm.start(PhraseExercise.InFrench)
        assertFalse(vm.started.value)
        ready.value = true
        val asked = withTimeout(30_000) { vm.asked.first { it != null } }
        assertEquals(PhraseExercise.InFrench, asked?.exercise)
    }
}
