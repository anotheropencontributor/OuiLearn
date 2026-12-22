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
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Deck
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.srs.CardState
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
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.platform.Sounds
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import java.io.File
import java.nio.file.Files
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The end of the day's cards: cards in their learning steps wait, and the learner can go through
 * them at once or take a few cards past the day's allowance, from the same queue.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StudyFlowTest {
    private val main = UnconfinedTestDispatcher()
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var deck: DeckRepository

    private object NoSounds : Sounds {
        override fun play(sound: Sound, settings: Settings) = Unit

        override fun preview(volume: Float) = Unit
    }

    private object NoSpeech : Speaker {
        override val speaking: StateFlow<String?> = MutableStateFlow(null)

        override fun speak(text: String, settings: Settings) = Unit

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = SpeechEnd.NoVoice

        override fun stop() = Unit
    }

    private object NoAssets : AssetLoader {
        override fun read(path: String): String = error("not used: $path")
    }

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(main)
        db = OuiDatabase.configure(Room.inMemoryDatabaseBuilder<OuiDatabase>())
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        val folder = Files.createTempDirectory("ouilearn").toFile().apply { deleteOnExit() }
        settings = SettingsRepository(PreferenceDataStoreFactory.create(produceFile = { File(folder, "settings.preferences_pb") }))
        // The study day starts twelve hours from now, so a ten-minute learning step never crosses
        // into the next day, whatever the time the tests run.
        settings.update { it.copy(newPerDay = NEW_PER_DAY, dayStartHour = (LocalTime.now().hour + 12) % 24) }
        val entries = (1..12).map { Entry(id = "w$it", type = EntryType.Word, level = Level.A1, term = "mot$it", en = listOf("word $it")) }
        DeckInstaller(db).install(Deck(id = "core", version = 1, name = "Core", license = "CC BY-SA 4.0", entries = entries))
        deck = DeckRepository(db, settings, ContentRepository(NoAssets))
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(study: StudyRepository = StudyRepository(db), more: Boolean = false) =
        StudyViewModel(deck, MutableStateFlow(true), settings, NoSounds, NoSpeech, StatsRepository(db, settings), study, startWithMore = more)

    private suspend fun open(more: Boolean = false): StudyViewModel = viewModel(more = more).also { vm -> vm.settled { !it.loading } }

    /** Waits for [condition], then a moment more, so the save that led to it has finished. */
    private suspend fun StudyViewModel.settled(condition: (StudyUiState) -> Boolean): StudyUiState {
        withTimeout(10_000) { while (!condition(state.value)) delay(20) }
        delay(100)
        return state.value
    }

    /** Answers the card on screen and waits for the next card or an end screen. */
    private suspend fun StudyViewModel.answer(rating: Rating = Rating.Good): StudyUiState {
        val token = state.value.cardToken
        assertNotNull(state.value.card)
        reveal()
        grade(rating)
        return settled { it.card == null || it.cardToken != token }
    }

    /** Holds every save until it is opened, as a full disk does. */
    private class Gate : Saver {
        val open = MutableStateFlow(true)

        override suspend fun <R> save(block: suspend (again: Boolean) -> R): R {
            open.first { it }
            return block(false)
        }
    }

    /** While an answer can't be saved the card stays, a second tap does nothing, and no other session starts. */
    @Test
    fun anAnswerThatCantBeSavedKeepsItsCard() = runBlocking {
        val gate = Gate()
        val study = StudyRepository(db, gate)
        val vm = viewModel(study)
        val shown = vm.settled { !it.loading }
        gate.open.value = false
        vm.reveal()
        vm.grade(Rating.Good)
        assertFalse(vm.state.value.saving)
        main.scheduler.advanceTimeBy(1_000)
        assertEquals(shown.cardToken, vm.settled { it.saving }.cardToken)
        vm.grade(Rating.Again)

        val next = viewModel(study)
        delay(300)
        assertTrue(next.state.value.loading)

        gate.open.value = true
        val after = vm.settled { it.cardToken != shown.cardToken }
        assertFalse(after.saving)
        assertEquals(1, after.reviewed)
        assertEquals(1, db.reviews().all().size)
        val first = next.settled { !it.loading }.card
        assertFalse(first?.entryId == shown.card?.entryId && first?.state == CardState.New)
    }

    /** The day's new cards, each answered once, so each is in a step that ends in ten minutes. */
    private suspend fun StudyViewModel.learnTheDaysCards() {
        repeat(NEW_PER_DAY) {
            assertEquals(CardState.New, state.value.card?.state)
            answer()
        }
        assertNotNull("cards in their steps wait", state.value.waitingUntil)
        assertEquals(NEW_PER_DAY, state.value.remaining)
    }

    /** « un marché » can't be « un marcher », but « marché » heard alone can. */
    @Test
    fun aNounHeardWithItsArticleIsNotTakenForAVerb() = runBlocking {
        val market = Entry(id = "market", type = EntryType.Word, level = Level.A1, term = "marché", en = listOf("market"), pos = "nom", gender = Gender.Masculine)
        DeckInstaller(db).install(Deck(id = "core", version = 2, name = "Core", license = "CC BY-SA 4.0", entries = listOf(market)))
        val assets = object : AssetLoader {
            override fun read(path: String) = when (path) {
                ContentRepository.HOMOPHONES_ASSET -> """{"words":{"market":{"like":["marcher"],"bare":["marcher"]}}}"""
                else -> """{"format":1,"forms":{}}"""
            }
        }
        deck = DeckRepository(db, settings, ContentRepository(assets))
        for ((articles, verdict) in listOf(true to Verdict.Close, false to Verdict.SameSound)) {
            settings.update { it.copy(listeningCards = true, showArticles = articles, newPerDay = 0) }
            db.cards().addListeningCards()
            val heard = db.cards().forEntry("market").first { it.direction == Direction.Listening }
            db.cards().upsert(heard.copy(state = CardState.Review, due = 1, stability = 5.0, difficulty = 5.0, reps = 3, lastReview = 1))
            val vm = open()
            assertEquals(Direction.Listening, vm.state.value.card?.direction)
            assertEquals(articles, vm.state.value.soundsLike == null)
            vm.onTyped("marcher")
            vm.check()
            assertEquals(verdict, vm.settled { it.revealed }.answer?.verdict)
        }
    }

    @Test
    fun studyingTheWaitingCardsNowGoesThroughAllOfThem() = runBlocking {
        val vm = open()
        vm.learnTheDaysCards()

        vm.studyAhead()
        val seen = mutableListOf(vm.settled { it.card != null }.card!!.entryId)
        repeat(NEW_PER_DAY - 1) {
            val next = vm.answer()
            assertNull("no second wait once the learner chose to go on", next.waitingUntil)
            seen += next.card!!.entryId
        }
        assertEquals(NEW_PER_DAY, seen.toSet().size)
        assertTrue(vm.answer().finished)
        assertTrue(db.cards().touched().all { it.state == CardState.Review })
    }

    @Test
    fun moreAddsAFewNewCardsPastTheDaysAllowance() = runBlocking {
        val vm = open()
        vm.learnTheDaysCards()

        vm.more()
        vm.settled { it.card != null }
        repeat(StudyRepository.MORE_NEW) {
            assertEquals(CardState.New, vm.state.value.card?.state)
            vm.answer()
        }
        // The batch is over: every card of the session is in a step, and the screen offers the next batch.
        val end = vm.state.value
        assertNotNull(end.waitingUntil)
        assertEquals(NEW_PER_DAY + StudyRepository.MORE_NEW, end.remaining)
        assertFalse(end.noMore)
        assertEquals(NEW_PER_DAY + StudyRepository.MORE_NEW, db.cards().introducedSince(0, Long.MAX_VALUE))
    }

    @Test
    fun theEndListsTheNewWordsAndTheOnesThatSlipped() = runBlocking {
        // A word studied before, due again. It is no new word, even in the direction never asked.
        val old = db.cards().forEntry("w12").first { it.direction == Direction.Recognition }
        db.cards().upsert(old.copy(state = CardState.Review, due = 1, stability = 5.0, difficulty = 5.0, reps = 3, lastReview = 1))
        val vm = open()
        while (vm.state.value.card != null) {
            val state = vm.state.value
            assertEquals(state.card!!.entryId != "w12", state.newWord)
            vm.answer(if (state.newWord) Rating.Good else Rating.Again)
        }
        val waiting = vm.state.value
        assertNotNull(waiting.waitingUntil)
        assertEquals(NEW_PER_DAY, waiting.metWords.size)
        assertEquals(listOf("w12"), waiting.slippedWords.map { it.id })

        vm.studyAhead()
        vm.settled { it.card != null }
        while (vm.state.value.card != null) vm.answer(Rating.Easy)
        val end = vm.state.value
        assertTrue(end.finished)
        assertEquals(waiting.metWords, end.metWords)
        assertEquals(waiting.slippedWords, end.slippedWords)
    }

    @Test
    fun anUndoneAnswerIsNotListedAtTheEnd() = runBlocking {
        val vm = open()
        vm.learnTheDaysCards()
        val last = vm.state.value.metWords.last()
        vm.undo()
        val again = vm.settled { it.card != null }
        assertEquals(last.id, again.card!!.entryId)
        assertTrue(again.newWord)
        vm.flag(Flag.Mastered)
        assertEquals(NEW_PER_DAY - 1, vm.settled { it.waitingUntil != null }.metWords.size)
    }

    @Test
    fun aWordMarkedNotSureStaysInTheListAndAKnownOneLeavesIt() = runBlocking {
        val vm = open()
        vm.learnTheDaysCards()
        vm.studyAhead()
        val unsure = vm.settled { it.card != null }.card!!
        vm.flag(Flag.Shaky)
        val known = vm.settled { it.card != null && it.card.entryId != unsure.entryId }.card!!
        // Marked on its own page, as from the menu's Open the word.
        StudyRepository(db).setFlag(known.entryId, Flag.Mastered, settings.current())
        vm.settled { it.card?.entryId != known.entryId }
        while (vm.state.value.card != null) vm.answer(Rating.Easy)
        val met = vm.state.value.metWords.map { it.id }
        assertTrue(unsure.entryId in met)
        assertFalse(known.entryId in met)
    }

    @Test
    fun moreSaysSoWhenNothingIsLeft() = runBlocking {
        settings.update { it.copy(newPerDay = 12) }
        val vm = open()
        repeat(12) { vm.answer() }
        assertNotNull(vm.state.value.waitingUntil)
        vm.more()
        assertTrue(vm.settled { it.noMore }.waitingUntil != null)
    }

    @Test
    fun keepingGoingFromTodayStartsWithTheNextBatch() = runBlocking {
        open().learnTheDaysCards()

        assertNotNull("a plain session has only the cards that wait", open().state.value.waitingUntil)
        val going = open(more = true).state.value
        assertNull(going.waitingUntil)
        assertEquals(CardState.New, going.card?.state)
        assertEquals(StudyRepository.MORE_NEW + NEW_PER_DAY, going.remaining)
    }

    @Test
    fun undoLeavesAWordThatWasMarkedOnItsPageSinceItsAnswer() = runBlocking {
        val vm = open()
        val first = vm.state.value.card!!.entryId
        vm.answer()
        val second = vm.state.value.card!!.entryId
        vm.answer()
        // The second word's page, opened from another word, marks it while the third is on screen.
        StudyRepository(db).setFlag(second, Flag.Ignored, settings.current())

        vm.undo()
        assertEquals(first, vm.settled { it.reviewed == 1 }.card?.entryId)
        assertFalse(vm.state.value.canUndo)
        assertTrue(db.cards().forEntry(second).all { it.flag == Flag.Ignored })
        assertEquals(listOf(second), db.reviews().all().map { it.entryId })
    }

    @Test
    fun undoWithNothingLeftToTakeBackKeepsTheCardOnScreen() = runBlocking {
        val vm = open()
        val first = vm.state.value.card!!.entryId
        vm.answer()
        val shown = vm.state.value.card
        StudyRepository(db).reset(first)

        vm.undo()
        val state = vm.settled { !it.canUndo }
        assertEquals(shown, state.card)
        assertEquals(1, state.reviewed)
        assertTrue(db.cards().forEntry(first).all { it.state == CardState.New })
    }

    /** A second session over the first: a topic's from a word's page, or Study now from the menu or the widget. */
    @Test
    fun cardsAnsweredInAnotherSessionAreNotAskedAgain() = runBlocking {
        val first = open()
        val second = open()
        repeat(NEW_PER_DAY) { second.answer(Rating.Easy) }

        // The card on screen and the rest of the queue were all answered there.
        val state = first.settled { it.finished }
        assertEquals(0, state.reviewed)
        assertEquals(NEW_PER_DAY, db.reviews().all().size)
    }

    @Test
    fun cardsLeftInTheirStepsByAnotherSessionWaitForTheirStep() = runBlocking {
        val first = open()
        val second = open()
        second.learnTheDaysCards()

        val state = first.settled { it.waitingUntil != null }
        assertEquals(NEW_PER_DAY, state.remaining)
        assertEquals(NEW_PER_DAY, db.reviews().all().size)
    }

    private companion object {
        const val NEW_PER_DAY = 3
    }
}
