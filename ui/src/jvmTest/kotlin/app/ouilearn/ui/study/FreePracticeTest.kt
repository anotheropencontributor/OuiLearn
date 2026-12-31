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

package app.ouilearn.ui.study

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.AssetLoader
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckInstaller
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Saver
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StatsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.ui.MainThread
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.platform.Sounds
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import app.ouilearn.ui.settled
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Free topic practice leaves reviews and scheduling alone, but what the learner asks for on
 * purpose, a mark from the ⋮ menu or a note, is saved as it is anywhere else.
 */
class FreePracticeTest {
    @get:Rule
    val main = MainThread()
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var vm: StudyViewModel

    private object NoSounds : Sounds {
        override fun play(sound: Sound, settings: Settings) = Unit

        override fun preview(volume: Float) = Unit
    }

    private object NoSpeech : Speaker {
        override val speaking: StateFlow<String?> = MutableStateFlow(null)

        override fun say(text: String, settings: Settings) = Unit

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = SpeechEnd.NoVoice

        override fun stop() = Unit
    }

    /** No bundled files: the cards come from the small deck installed below. */
    private object NoAssets : AssetLoader {
        override fun read(path: String): String = error("not used: $path")
    }

    @Before
    fun setUp(): Unit = runBlocking(Dispatchers.Main) {
        db = OuiDatabase.configure(Room.inMemoryDatabaseBuilder<OuiDatabase>())
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val folder = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }
        settings = SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
        settings.update { it.copy(topicPracticeCounts = false) }
        val entries = (1..6).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A1, term = "mot$it", en = listOf("word $it")) }
        val topic = Topic(id = "tp-food", title = "Food", summary = "Food", entries = entries.map { it.id })
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries, topics = listOf(topic)))
        vm = session()
        vm.settled { it.card != null }
    }

    /** The topic words the routine was told of. */
    private var practised = 0

    private fun session(): StudyViewModel {
        val deck = DeckRepository(db, settings, ContentRepository(NoAssets))
        return main.model(StudyViewModel(deck, MutableStateFlow(true), settings, NoSounds, NoSpeech, StatsRepository(db, settings), StudyRepository(db), topic = "tp-food") { topic, words ->
            assertEquals("tp-food", topic)
            practised += words
        })
    }

    @After
    fun tearDown() = runBlocking {
        main.stopModels()
        db.close()
    }

    private suspend fun StudyViewModel.settled(condition: (StudyUiState) -> Boolean): StudyUiState = state.settled(condition)

    /** Time for something that mustn't happen. */
    private suspend fun aMoment() = delay(300)

    @Test
    fun isFreePracticeAndRatingsWriteNothing() = runBlocking(Dispatchers.Main) {
        assertTrue(vm.state.value.practice)
        vm.reveal()
        vm.grade(Rating.Good)
        // What it had begun to save is saved once it has stopped.
        main.stopModels()
        assertEquals(emptyList<Any>(), db.cards().touched())
    }

    /** No review says that these words were answered, so the routine's topic step has to be told. */
    @Test
    fun theRoutineHearsOfEachWordOnce() = runBlocking(Dispatchers.Main) {
        val first = vm.state.value.card!!.entryId
        fun answer(rating: Rating) {
            vm.reveal()
            vm.grade(rating)
        }
        answer(Rating.Again)
        assertEquals(1, practised)
        while (vm.state.value.card!!.entryId != first) answer(Rating.Good)
        val before = practised
        answer(Rating.Good)
        assertEquals(before, practised)
        // Undo takes back the second answer to the first word, which still counts by its first.
        vm.undo()
        assertEquals(before, practised)
        vm.undo()
        assertEquals(before - 1, practised)
    }

    /** On a full device the note a card comes back with is the one just written, not the older one still stored. */
    @Test
    fun aNoteThatWaitsToBeSavedStaysOnItsCard() = runBlocking(Dispatchers.Main) {
        val room = CompletableDeferred<Unit>()
        val full = object : Saver {
            override suspend fun <R> save(block: suspend (again: Boolean) -> R): R {
                room.await()
                return block(false)
            }
        }
        val deck = DeckRepository(db, settings, ContentRepository(NoAssets), full)
        val practice = main.model(StudyViewModel(deck, MutableStateFlow(true), settings, NoSounds, NoSpeech, StatsRepository(db, settings), StudyRepository(db), words = listOf("w1", "w2")))
        val first = practice.settled { it.card != null }.card!!.entryId
        practice.saveNote("au marché")
        practice.reveal()
        practice.grade(Rating.Again)
        practice.reveal()
        practice.grade(Rating.Good)
        assertEquals(first, practice.state.value.card!!.entryId)
        aMoment()
        assertEquals("au marché", practice.state.value.note)
        val shown = mutableSetOf<String?>()
        val watching = launch { practice.state.collect { shown += it.note } }
        room.complete(Unit)
        withTimeout(30_000) { while (deck.notesFor(listOf(first))[first] != "au marché") delay(20) }
        aMoment()
        watching.cancelAndJoin()
        assertEquals("the note stays while it goes from waiting to saved", setOf<String?>("au marché"), shown)
    }

    /** Practise these on Progress: the words asked for, shuffled, whatever their state. */
    @Test
    fun chosenWordsArePractisedWithoutReviews() = runBlocking(Dispatchers.Main) {
        StudyRepository(db).setFlag("w2", Flag.Ignored, settings.current())
        val before = db.cards().touched()
        val deck = DeckRepository(db, settings, ContentRepository(NoAssets))
        val practice = main.model(StudyViewModel(deck, MutableStateFlow(true), settings, NoSounds, NoSpeech, StatsRepository(db, settings), StudyRepository(db), topic = null, words = listOf("w5", "w2", "w3", "gone")))
        practice.settled { it.card != null }
        assertTrue(practice.state.value.practice)
        assertEquals(2, practice.state.value.remaining)
        val asked = mutableSetOf<String>()
        repeat(2) {
            asked += practice.state.value.card!!.entryId
            val token = practice.state.value.cardToken
            practice.reveal()
            practice.grade(Rating.Good)
            practice.settled { s -> s.finished || s.cardToken != token }
        }
        assertTrue(practice.state.value.finished)
        assertEquals(setOf("w3", "w5"), asked)
        assertEquals(before, db.cards().touched())
        assertEquals(0, practised)
        // They end there, and don't run on into the day's cards.
        practice.more()
        aMoment()
        assertTrue(practice.state.value.finished)
    }

    /** Practising the slipped words again at the end is the same words, so the topic's step stays where it was. */
    @Test
    fun goingOverTheSlippedWordsCountsNoneTwice() = runBlocking(Dispatchers.Main) {
        // A word met for the first time never slips, so these were studied before.
        val study = StudyRepository(db)
        for (card in study.practiceSession(settings.current(), "tp-food")) study.grade(card, Rating.Good, settings.current(), 1_000)
        val again = session()
        again.settled { it.card != null }
        fun answer(rating: Rating) {
            again.reveal()
            again.grade(rating)
        }
        answer(Rating.Again)
        while (!again.state.value.finished) answer(Rating.Good)
        assertEquals(6, practised)
        again.practiseSlipped()
        assertFalse(again.state.value.finished)
        answer(Rating.Good)
        assertTrue(again.state.value.finished)
        assertEquals(6, practised)
        again.undo()
        assertEquals(6, practised)
    }

    @Test
    fun aMarkFromTheMenuIsSaved() = runBlocking(Dispatchers.Main) {
        val shown = vm.state.value
        val id = shown.card!!.entryId
        vm.flag(Flag.Mastered)
        vm.settled { it.cardToken != shown.cardToken }
        assertTrue(db.cards().touched().filter { it.entryId == id }.all { it.flag == Flag.Mastered })
        assertTrue(db.cards().touched().any { it.entryId == id })
    }

    @Test
    fun aMarkCanBeTakenBack() = runBlocking(Dispatchers.Main) {
        val shown = vm.state.value
        vm.flag(Flag.Ignored)
        val next = vm.settled { it.cardToken != shown.cardToken }
        assertEquals(shown.remaining - 1, next.remaining)
        vm.undo()
        assertEquals(shown.card, vm.settled { it.cardToken != next.cardToken }.card)
        assertEquals(shown.remaining, vm.state.value.remaining)
        assertEquals(emptyList<Any>(), db.cards().touched())
        assertFalse(vm.state.value.canUndo)
    }

    @Test
    fun masteredWordsArePractisedEvenWhenTheyArentReviewed(): Unit = runBlocking(Dispatchers.Main) {
        settings.update { it.copy(reviewMastered = false) }
        StudyRepository(db).setFlagAll((1..6).map { "w$it" }, Flag.Mastered, settings.current())
        val practice = session()
        practice.settled { !it.loading }
        aMoment()
        // Each card was dropped as it came up, so the session ended before it began.
        assertFalse(practice.state.value.finished)
        assertEquals(6, practice.state.value.remaining)
        practice.reveal()
        practice.grade(Rating.Good)
        practice.settled { it.remaining == 5 }
    }

    /** A note written after another was deleted stays, on the card as in the notes. */
    @Test
    fun undoLeavesANoteWrittenSince() = runBlocking(Dispatchers.Main) {
        val id = vm.state.value.entry!!.id
        val deck = DeckRepository(db, settings, ContentRepository(NoAssets))
        suspend fun saved(note: String?) = withTimeout(30_000) { while (deck.notesFor(listOf(id))[id] != note) delay(20) }
        vm.saveNote("au marché")
        saved("au marché")
        val undo = CompletableDeferred<suspend () -> Unit>()
        vm.saveNote("") { undo.complete(it) }
        withTimeout(30_000) { undo.await() }
        vm.saveNote("à la gare")
        saved("à la gare")
        undo.await()()
        assertEquals("à la gare", vm.state.value.note)
        saved("à la gare")
    }

    @Test
    fun aNoteIsSaved() = runBlocking(Dispatchers.Main) {
        val id = vm.state.value.entry!!.id
        vm.saveNote("au marché")
        val deck = DeckRepository(db, settings, ContentRepository(NoAssets))
        withTimeout(30_000) { while (deck.notesFor(listOf(id)) != mapOf(id to "au marché")) delay(20) }
    }
}
