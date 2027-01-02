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
import androidx.lifecycle.viewModelScope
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
import app.ouilearn.data.Autoplay
import app.ouilearn.data.BackFromBreak
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckInstaller
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Extra
import app.ouilearn.data.Offered
import app.ouilearn.data.Pitfall
import app.ouilearn.data.Saver
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.Spread
import app.ouilearn.data.StatsRepository
import app.ouilearn.data.Streak
import app.ouilearn.data.StudiedDay
import app.ouilearn.data.AnswerMode
import app.ouilearn.data.StudyDirections
import app.ouilearn.data.StudyMode
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.TodayProgress
import app.ouilearn.data.appClock
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.OuiDatabase
import app.ouilearn.data.db.ReviewEntity
import app.ouilearn.ui.MainThread
import app.ouilearn.ui.platform.AnswerClock
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.platform.Sounds
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.SpeechEnd
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.settled
import java.io.File
import java.nio.file.Files
import java.time.LocalTime
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * The end of the day's cards: cards in their learning steps wait, and the learner can go through
 * them at once or take a few cards past the day's allowance, from the same queue.
 */
class StudyFlowTest {
    @get:Rule
    val main = MainThread()
    private lateinit var db: OuiDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var deck: DeckRepository

    private object NoSounds : Sounds {
        override fun play(sound: Sound, settings: Settings) = Unit

        override fun preview(volume: Float) = Unit
    }

    private open class Quiet : Speaker {
        override val speaking: StateFlow<String?> = MutableStateFlow(null)

        override fun say(text: String, settings: Settings) = Unit

        override suspend fun read(texts: List<String>, settings: Settings, onStart: (Int) -> Unit) = SpeechEnd.NoVoice

        override fun stop() = Unit
    }

    private object NoSpeech : Quiet()

    private class Heard : Quiet() {
        val words = mutableListOf<String>()

        override fun say(text: String, settings: Settings) {
            words += text
        }
    }

    private object NoAssets : AssetLoader {
        override fun read(path: String): String = when (path) {
            ContentRepository.DIFFERENCES_ASSET -> """{"differences":[{"words":["w11","w12"],"text":"One is eleven, the other twelve."}]}"""
            ContentRepository.MISTAKES_ASSET ->
                """{"version":1,"categories":[],"mistakes":[{"id":"ten","category":"c","level":"A1","title":"Ten","summary":"","explanation":"","words":["w10","w12"]}]}"""
            ContentRepository.GRAMMAR_ASSET -> """{"format":1,"words":[]}"""
            else -> error("not used: $path")
        }
    }

    /** What checking a typed answer reads, with nothing in it. The word forms are not there until [arrived], so no check is through before that. */
    private class SlowWordForms : AssetLoader {
        val arrived = CountDownLatch(1)

        override fun read(path: String): String {
            if (path == ContentRepository.GRAMMAR_ASSET) return """{"format":1,"words":[]}"""
            check(arrived.await(30, TimeUnit.SECONDS)) { "the word forms never came" }
            return """{"format":1,"forms":{}}"""
        }
    }

    @Before
    fun setUp() = runBlocking {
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
    fun tearDown() = runBlocking {
        main.stopModels()
        db.close()
    }

    private fun viewModel(study: StudyRepository = StudyRepository(db), more: Boolean = false, whole: Boolean = false, speaker: Speaker = NoSpeech) =
        main.model(StudyViewModel(deck, MutableStateFlow(true), settings, NoSounds, speaker, StatsRepository(db, settings), study, startWithMore = more, whole = whole))

    private suspend fun open(more: Boolean = false, whole: Boolean = false): StudyViewModel = viewModel(more = more, whole = whole).also { vm -> vm.settled { !it.loading } }

    private suspend fun StudyViewModel.settled(condition: (StudyUiState) -> Boolean): StudyUiState = state.settled(condition)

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
    fun anAnswerThatCantBeSavedKeepsItsCard() = runBlocking(Dispatchers.Main) {
        val gate = Gate()
        val study = StudyRepository(db, gate)
        val vm = viewModel(study)
        val shown = vm.settled { !it.loading }
        gate.open.value = false
        vm.reveal()
        vm.grade(Rating.Good)
        assertFalse(vm.state.value.saving)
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
    fun aNounHeardWithItsArticleIsNotTakenForAVerb() = runBlocking(Dispatchers.Main) {
        val market = Entry(id = "market", type = EntryType.Word, level = Level.A1, term = "marché", en = listOf("market"), pos = "nom", gender = Gender.Masculine)
        DeckInstaller(db).install(Deck(id = "core", version = 2, name = "Core", license = "CC BY-SA 4.0", entries = listOf(market)))
        val assets = object : AssetLoader {
            override fun read(path: String) = when (path) {
                ContentRepository.HOMOPHONES_ASSET -> """{"words":{"market":{"like":["marcher"],"bare":["marcher"]}}}"""
                ContentRepository.GRAMMAR_ASSET -> """{"format":1,"words":[]}"""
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

    /** « Sale » for « salé » is right but for its accent, and the learner sees that it means "dirty". */
    @Test
    fun aMissingAccentThatMakesAnotherWordSaysWhatItMeans() = runBlocking(Dispatchers.Main) {
        fun word(id: String, term: String, en: String) = Entry(id = id, type = EntryType.Word, level = Level.A1, term = term, en = listOf(en), pos = "adjectif")
        val words = listOf(word("salty", "salé", "salty"), word("dirty", "sale", "dirty"), word("hurt", "blessé", "injured"), word("hurting", "blesser", "to injure"))
        DeckInstaller(db).install(Deck(id = "core", version = 2, name = "Core", license = "CC BY-SA 4.0", entries = words))
        val assets = object : AssetLoader {
            override fun read(path: String) =
                if (path in listOf(ContentRepository.DIFFERENCES_ASSET, ContentRepository.GRAMMAR_ASSET)) NoAssets.read(path) else """{"format":1,"forms":{"blesse":["hurting"]}}"""
        }
        deck = DeckRepository(db, settings, ContentRepository(assets))
        settings.update { it.copy(answerMode = AnswerMode.Type, newPerDay = 0) }
        for ((id, typed, means) in listOf(Triple("salty", "sale", listOf("dirty")), Triple("hurt", "blesse", null))) {
            val asked = db.cards().forEntry(id).first { it.direction == Direction.Production }
            db.cards().upsert(asked.copy(state = CardState.Review, due = 1, stability = 5.0, difficulty = 5.0, reps = 3, lastReview = 1))
            val vm = open()
            assertEquals(id, vm.state.value.card?.entryId)
            vm.onTyped(typed)
            vm.check()
            val shown = vm.settled { it.revealed }
            assertEquals(Verdict.CorrectWithAccentSlip, shown.answer?.verdict)
            assertEquals(means, shown.typedWord?.meanings)
            vm.grade(Rating.Good)
            vm.settled { it.card == null }
        }
    }

    @Test
    fun studyingTheWaitingCardsNowGoesThroughAllOfThem() = runBlocking(Dispatchers.Main) {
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
    fun theTimeInTheBackgroundIsNoStudyTime() = runBlocking(Dispatchers.Main) {
        var now = Clock.System.now()
        try {
            appClock = object : Clock {
                override fun now() = now
            }
            val clock = AnswerClock()
            val vm = main.model(StudyViewModel(deck, MutableStateFlow(true), settings, NoSounds, NoSpeech, StatsRepository(db, settings), StudyRepository(db), clock = clock))
            vm.settled { !it.loading }
            now += 4.seconds
            clock.stop()
            now += 5.minutes
            clock.goOn()
            now += 3.seconds
            vm.answer()
            now += 6.seconds
            vm.answer()
            val reviews = db.reviews().all().sortedBy { it.reviewedAt }
            assertEquals(listOf(7_000L, 6_000L), reviews.map { it.durationMs })
            // The answers themselves are given when they are given.
            assertEquals(now.toEpochMilliseconds(), reviews.last().reviewedAt)
        } finally {
            appClock = Clock.System
        }
    }

    /** A session left open into another day counts that day's answers towards its goal, and not those of the day before. */
    @Test
    fun aNewDayHasItsOwnGoal() = runBlocking(Dispatchers.Main) {
        settings.update { it.copy(dailyGoal = NEW_PER_DAY) }
        val vm = open()
        vm.learnTheDaysCards()
        vm.settled { it.celebration != null }
        vm.dismissCelebration()
        vm.studyAhead()
        vm.settled { it.card != null }
        repeat(NEW_PER_DAY) { vm.answer() }

        try {
            appClock = object : Clock {
                override fun now() = Clock.System.now() + 1.days
            }
            vm.more()
            vm.settled { it.card != null }
            repeat(NEW_PER_DAY - 1) {
                vm.answer()
                assertNull(vm.state.value.celebration)
            }
            vm.answer()
            assertEquals(2, vm.settled { it.celebration != null }.celebration?.streak)
        } finally {
            appClock = Clock.System
        }
    }

    @Test
    fun moreAddsAFewNewCardsPastTheDaysAllowance() = runBlocking(Dispatchers.Main) {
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

    /** The numbers beside the card, for All, To review, and New. */
    private suspend fun StudyViewModel.choices(): List<Int> {
        val today = StatsRepository(db, settings).today().first()
        return studyModes(today, StudyMode.All, state.value.remaining, state.value.newLeft).map { it.count }
    }

    /** Cards taken past the day's allowance used to be missing beside the card: "11 left" stood over "All 9". */
    @Test
    fun theChoicesCountWhatTheSessionHolds() = runBlocking(Dispatchers.Main) {
        val vm = open()
        suspend fun undo() {
            val token = vm.state.value.cardToken
            vm.undo()
            vm.settled { it.cardToken != token }
        }
        // Without extra cards the day and the session agree, before and after Undo.
        fun ofSession() = vm.state.value.run { listOf(remaining, remaining - newLeft, newLeft) }
        suspend fun ofDay() = StatsRepository(db, settings).today().first().let { listOf(it.dueNow + it.newAvailable, it.dueNow, it.newAlone) }
        assertEquals(ofDay(), ofSession())
        repeat(NEW_PER_DAY - 1) { vm.answer() }
        assertEquals(ofDay(), ofSession())
        repeat(NEW_PER_DAY - 1) {
            undo()
            assertEquals(ofDay(), ofSession())
        }
        vm.learnTheDaysCards()

        vm.more()
        vm.settled { it.card != null }
        val all = NEW_PER_DAY + StudyRepository.MORE_NEW
        assertEquals(listOf(NEW_PER_DAY, NEW_PER_DAY, 0), ofDay())
        assertEquals(listOf(all, NEW_PER_DAY, StudyRepository.MORE_NEW), vm.choices())
        vm.answer()
        assertEquals(listOf(all, NEW_PER_DAY + 1, StudyRepository.MORE_NEW - 1), vm.choices())
        undo()
        assertEquals(listOf(all, NEW_PER_DAY, StudyRepository.MORE_NEW), vm.choices())
        // A session of new cards alone would start without them.
        val today = StatsRepository(db, settings).today().first()
        assertEquals(listOf(true, true, false), studyModes(today, StudyMode.All, vm.state.value.remaining, vm.state.value.newLeft).map { it.enabled })
    }

    @Test
    fun theEndListsTheNewWordsAndTheOnesThatSlipped() = runBlocking(Dispatchers.Main) {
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

    /** From **Study them now** on Today: the cards in their steps come without a wait. */
    @Test
    fun openedAheadTheSessionDoesNotWaitForTheFirstSteps() = runBlocking(Dispatchers.Main) {
        val first = open()
        while (first.state.value.card != null) first.answer()
        assertNotNull(first.state.value.waitingUntil)

        val ahead = main.model(StudyViewModel(deck, MutableStateFlow(true), settings, NoSounds, NoSpeech, StatsRepository(db, settings), StudyRepository(db), startAhead = true))
        val now = ahead.settled { !it.loading }
        assertNull(now.waitingUntil)
        assertEquals(CardState.Learning, now.card!!.state)
        assertEquals(NEW_PER_DAY, now.remaining)
        repeat(NEW_PER_DAY) { ahead.answer() }
        assertTrue(ahead.state.value.finished)
        assertEquals(NEW_PER_DAY * 2, StatsRepository(db, settings).today().first().reviewedToday)
    }

    @Test
    fun theEndNamesKnownWordsAskedInANewDirection() = runBlocking(Dispatchers.Main) {
        settings.update { it.copy(newPerDay = 12) }
        val old = db.cards().forEntry("w12").first { it.direction == Direction.Recognition }
        db.cards().upsert(old.copy(state = CardState.Review, due = Long.MAX_VALUE / 2, stability = 90.0, difficulty = 5.0, reps = 3, lastReview = 1, introducedAt = 1))
        val vm = open()
        while (vm.state.value.card != null) vm.answer()
        assertEquals(listOf("w12"), vm.state.value.turnedWords.map { it.id })
        assertEquals(11, vm.state.value.metWords.size)
        assertEquals("every new card has a name", vm.state.value.cardsDone, vm.state.value.turnedWords.size + vm.state.value.metWords.size)
    }

    /** A missed word says what it is taken for or often got wrong, once for two words that say the same, and a known one nothing. */
    @Test
    fun aMissedWordSaysWhatToLookOutFor() = runBlocking(Dispatchers.Main) {
        settings.update { it.copy(newPerDay = 0) }
        for (id in listOf("w9", "w10", "w11", "w12")) {
            val old = db.cards().forEntry(id).first { it.direction == Direction.Recognition }
            db.cards().upsert(old.copy(state = CardState.Review, due = 1, stability = 5.0, difficulty = 5.0, reps = 3, lastReview = 1))
        }
        val vm = open()
        while (vm.state.value.card != null) vm.answer(Rating.Again)
        val end = vm.settled { it.pitfalls.size == 2 }
        assertEquals(setOf("w9", "w10", "w11", "w12"), end.slippedWords.map { it.id }.toSet())
        assertEquals("ten", (end.pitfalls["w10"] as Pitfall.Common).mistake.id)
        val first = end.slippedWords.first { it.id == "w11" || it.id == "w12" }.id
        assertEquals(setOf("w11", "w12") - first, (end.pitfalls.getValue(first) as Pitfall.MixedUp).others.map { it.id }.toSet())
    }

    @Test
    fun anUndoneAnswerIsNotListedAtTheEnd() = runBlocking(Dispatchers.Main) {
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
    fun aWordMarkedNotSureStaysInTheListAndAKnownOneLeavesIt() = runBlocking(Dispatchers.Main) {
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
    fun moreSaysSoWhenNothingIsLeft() = runBlocking(Dispatchers.Main) {
        settings.update { it.copy(newPerDay = 12) }
        val vm = open()
        repeat(12) { vm.answer() }
        assertNotNull(vm.state.value.waitingUntil)
        vm.more()
        assertTrue(vm.settled { it.noMore }.waitingUntil != null)
    }

    @Test
    fun keepingGoingFromTodayStartsWithTheNextBatch() = runBlocking(Dispatchers.Main) {
        open().learnTheDaysCards()

        assertNotNull("a plain session has only the cards that wait", open().state.value.waitingUntil)
        val going = open(more = true).state.value
        assertNull(going.waitingUntil)
        assertEquals(CardState.New, going.card?.state)
        assertEquals(StudyRepository.MORE_NEW + NEW_PER_DAY, going.remaining)
    }

    @Test
    fun undoLeavesAWordThatWasMarkedOnItsPageSinceItsAnswer() = runBlocking(Dispatchers.Main) {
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
    fun undoWithNothingLeftToTakeBackKeepsTheCardOnScreen() = runBlocking(Dispatchers.Main) {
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
    fun cardsAnsweredInAnotherSessionAreNotAskedAgain() = runBlocking(Dispatchers.Main) {
        val first = open()
        val second = open()
        repeat(NEW_PER_DAY) { second.answer(Rating.Easy) }

        // The card on screen and the rest of the queue were all answered there.
        val state = first.settled { it.finished }
        assertEquals(0, state.reviewed)
        assertEquals(NEW_PER_DAY, db.reviews().all().size)
    }

    /** As when the learner changed the card direction there: one direction of a word comes a day. */
    @Test
    fun aWordAnsweredTheOtherWayRoundInAnotherSessionIsNotAsked() = runBlocking(Dispatchers.Main) {
        settings.update { it.copy(newPerDay = 0) }
        due("w1", "w2", "w3")
        val vm = open()
        assertEquals(3, vm.state.value.remaining)
        val study = StudyRepository(db)
        for (word in setOf("w1", "w2", "w3") - vm.state.value.card!!.entryId + vm.state.value.card!!.entryId) {
            val other = db.cards().forEntry(word).first { it.direction == Direction.Production }
            study.grade(other, Rating.Good, settings.current(), durationMs = 1000)
        }
        assertEquals(0, vm.settled { it.finished }.reviewed)
        assertEquals(3, db.reviews().all().size)
    }

    /** A mark dates the word's other card as an answer does. */
    @Test
    fun aWordMarkedSinceItsAnswerIsStillAsked() = runBlocking(Dispatchers.Main) {
        settings.update { it.copy(newPerDay = 0) }
        val now = nowMillis()
        val (asked, other) = db.cards().forEntry("w1").partition { it.direction == Direction.Recognition }
        db.cards().upsert(asked.single().copy(state = CardState.Relearning, stability = 1.0, difficulty = 5.0, due = now - 60_000, lastReview = now - 120_000, reps = 3, introducedAt = now - 86_400_000L * 9))
        db.cards().upsert(other.first { it.direction == Direction.Production }.copy(state = CardState.Review, stability = 20.0, difficulty = 5.0, due = now + 86_400_000L * 9, lastReview = now - 86_400_000L * 9, reps = 3, introducedAt = now - 86_400_000L * 20))
        StudyRepository(db).setFlag("w1", Flag.Shaky, settings.current())
        val vm = open()
        vm.answer(Rating.Easy)
        assertEquals(1, vm.settled { it.finished }.reviewed)
        assertEquals(Direction.Recognition, db.reviews().all().single().direction)
    }

    @Test
    fun cardsLeftInTheirStepsByAnotherSessionWaitForTheirStep() = runBlocking(Dispatchers.Main) {
        val first = open()
        val second = open()
        second.learnTheDaysCards()

        val state = first.settled { it.waitingUntil != null }
        assertEquals(NEW_PER_DAY, state.remaining)
        assertEquals(NEW_PER_DAY, db.reviews().all().size)
    }

    /** A card of the learner's own for the deck's first word, answered [ago] and due. */
    private suspend fun ownCardDue(ago: Int): String {
        val id = deck.own.save(Entry(id = "", type = EntryType.Word, level = Level.A1, term = "mot1", en = listOf("word 1")))
        val now = appClock.now().toEpochMilliseconds()
        val card = db.cards().forEntry(id).single { it.direction == Direction.Recognition }
        StudyRepository(db).grade(card, Rating.Easy, settings.current(), durationMs = 1000, now = now - ago.days.inWholeMilliseconds)
        return id
    }

    /** The word's page, opened from the card, offers to join the two. */
    @Test
    fun theLearnersCardOnScreenGoesOnAsTheDecks() = runBlocking(Dispatchers.Main) {
        val id = ownCardDue(ago = 60)
        settings.update { it.copy(newPerDay = 0) }
        val session = open()
        assertEquals(id, session.state.value.card?.entryId)

        val joined = deck.joiner.join(deck.observeSame(id).first()!!)!!
        val state = session.settled { it.card?.entryId == "w1" }
        assertEquals(CardState.Review, state.card?.state)
        assertFalse(state.revealed)
        assertEquals(1, db.reviews().all().size)
        assertTrue(session.answer().finished)
        assertEquals(2, db.cards().forEntry("w1").single { it.direction == Direction.Recognition }.reps)

        deck.joiner.undo(joined)
        assertEquals("the learner's card is back as it was", 1, db.cards().forEntry(id).sumOf { it.reps })
        assertEquals(2, db.reviews().all().size)
    }

    /** Joined into the deck's word, the session holds that word both ways. The one answered first keeps its steps. */
    @Test
    fun aCardThatGivesWayLeavesTheOtherDirectionItsSteps() = runBlocking(Dispatchers.Main) {
        val id = ownCardDue(ago = 60)
        settings.update { it.copy(newPerDay = 0) }
        val other = db.cards().forEntry("w1").first { it.direction == Direction.Production }
        db.cards().upsert(other.copy(state = CardState.Review, due = 1, stability = 5.0, difficulty = 5.0, reps = 3, lastReview = 1))
        var session = open()
        while (session.state.value.card?.entryId != id) session = open()

        deck.joiner.join(deck.observeSame(id).first()!!)
        assertEquals(Direction.Production, session.settled { it.card?.entryId == "w1" }.card?.direction)
        session.reveal()
        session.grade(Rating.Again)
        val state = session.settled { it.card == null }
        assertNotNull(state.waitingUntil)
        assertEquals(1, state.remaining)
        assertEquals(2, db.reviews().all().size)
    }

    @Test
    fun theDecksCardOnScreenStaysWhenItTakesOverAReviewStillDue() = runBlocking(Dispatchers.Main) {
        StudyRepository(db).prioritise("w1")
        val session = open()
        assertEquals("w1", session.state.value.card?.entryId)
        val id = ownCardDue(ago = 60)
        val token = session.state.value.cardToken

        deck.joiner.join(deck.observeSame(id).first()!!)
        val state = session.settled { it.card?.reps == 1 }
        assertEquals("w1", state.card?.entryId)
        assertEquals(token, state.cardToken)
        assertEquals(CardState.Review, state.card?.state)
    }

    /** Every mark goes back in the order it was made, with the answers between, and its card comes back on screen. */
    @Test
    fun undoTakesBackMarksAndAnswersInTheirOrder() = runBlocking(Dispatchers.Main) {
        // A word in review among the new ones, which Not sure moves.
        val old = db.cards().forEntry("w12").first { it.direction == Direction.Recognition }
        db.cards().upsert(old.copy(state = CardState.Review, due = 1, stability = 5.0, difficulty = 5.0, reps = 3, lastReview = 1))
        val before = db.cards().touched()
        val vm = open()
        val start = vm.state.value
        val shown = mutableListOf(start.card)
        suspend fun step(act: suspend () -> Unit) {
            val token = vm.state.value.cardToken
            act()
            shown += vm.settled { it.card == null || it.cardToken != token }.card
        }
        step { vm.flag(Flag.Shaky) }
        step { vm.answer() }
        step { vm.flag(Flag.Ignored) }
        step { vm.flag(Flag.Mastered) }
        assertEquals(1, vm.state.value.reviewed)
        while (shown.size > 1) {
            shown.removeLast()
            assertTrue(vm.state.value.canUndo)
            val token = vm.state.value.cardToken
            vm.undo()
            assertEquals(shown.last(), vm.settled { it.cardToken != token && it.card != null }.card)
        }
        val end = vm.state.value
        assertFalse(end.canUndo)
        assertEquals(0, end.reviewed)
        assertEquals(start.remaining, end.remaining)
        assertEquals(before, db.cards().touched())
        assertEquals(0, db.reviews().all().size)
    }

    /** A card in its steps stays due when it is marked Not sure, so asking for more brings it back before Undo does. */
    @Test
    fun aWordMarkedAndBroughtBackByMoreIsAskedOnceAfterUndo() = runBlocking(Dispatchers.Main) {
        settings.update { it.copy(newPerDay = 2) }
        val vm = open()
        repeat(2) { vm.answer(Rating.Again) }
        val before = db.cards().touched()
        vm.studyAhead()
        repeat(2) {
            assertEquals(2 - it, vm.settled { s -> s.card != null }.remaining)
            val token = vm.state.value.cardToken
            vm.flag(Flag.Shaky)
            vm.settled { s -> s.card == null || s.cardToken != token }
        }
        assertTrue(vm.settled { it.finished }.finished)
        vm.more()
        assertEquals(2 + StudyRepository.MORE_NEW, vm.settled { it.card != null }.remaining)
        repeat(2) {
            val token = vm.state.value.cardToken
            vm.undo()
            vm.settled { it.cardToken != token }
        }
        assertEquals(before.toSet(), db.cards().touched().toSet())
        assertEquals(2 + StudyRepository.MORE_NEW, vm.state.value.remaining)
        while (vm.state.value.card != null) vm.answer(Rating.Easy)
        assertTrue(vm.state.value.finished)
        assertEquals(2 * 2 + StudyRepository.MORE_NEW, db.reviews().all().size)
    }

    /** [count] words in review and due, last answered longer ago than a break takes. */
    private suspend fun backFromABreak(count: Int) {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        for (n in 1..count) {
            val card = db.cards().forEntry("w$n").first { it.direction == Direction.Recognition }
            db.cards().upsert(card.copy(state = CardState.Review, due = now - 9 * day, stability = n * 3.0, difficulty = 5.0, reps = 3, lastReview = now - 12 * day))
        }
        db.reviews().insert(ReviewEntity(entryId = "w1", direction = Direction.Recognition, reviewedAt = now - 12 * day, rating = 3, stateBefore = CardState.Review, intervalMinutes = 1, durationMs = 1))
    }

    /** What the app's own tracker does: the break lasts until the goal is left. */
    private suspend fun note(onBreak: Boolean) {
        val last = if (onBreak) db.reviews().last(before = Long.MAX_VALUE) else null
        settings.record { it.copy(afterBreak = last) }
    }

    @Test
    fun afterABreakTheSessionHoldsTheGoalAndGoesOnByIt() = runBlocking(Dispatchers.Main) {
        settings.update { it.copy(dailyGoal = 3) }
        backFromABreak(9)
        note(true)
        val vm = open()
        assertTrue(vm.state.value.batch)
        assertEquals(3, vm.state.value.remaining)
        val asked = mutableListOf<String>()
        repeat(3) {
            asked += vm.state.value.card!!.entryId
            vm.answer(Rating.Easy)
        }
        assertTrue(vm.state.value.finished)
        assertEquals(3, vm.state.value.cardsDone)
        assertEquals("the likeliest to be remembered first", listOf("w9", "w8", "w7"), asked)

        vm.more()
        assertEquals(3, vm.settled { it.card != null }.remaining)
        repeat(3) { vm.answer(Rating.Easy) }
        assertTrue(vm.state.value.finished)
        // Three are left, which ends the break, so the rest of the day comes at once, new words with it.
        note(false)
        vm.more()
        val rest = vm.settled { it.card != null }
        assertFalse(rest.batch)
        assertEquals(3 + NEW_PER_DAY, rest.remaining)
    }

    @Test
    fun studyAllTakesTheWholeDay() = runBlocking(Dispatchers.Main) {
        settings.update { it.copy(dailyGoal = 3) }
        backFromABreak(9)
        val all = open(whole = true).state.value
        assertFalse(all.batch)
        assertEquals(9, all.remaining)
    }

    /** What the end of a batch offers, and what every other end offers as before. */
    @Test
    fun theEndOfABatchOffersTheSameNumberAgain() {
        val back = BackFromBreak(offered = Offered(20, 0), away = false, lastStudied = StudiedDay(0, 20), askNewWait = false)
        fun today(due: Int, fresh: Int = 0, held: Int = 0, back: BackFromBreak? = null) = TodayProgress(
            reviewedToday = 20, dueNow = due, newAvailable = fresh, newToday = 0, streak = Streak(1, 1, true), reviewsHeld = held, newBeyond = 40, back = back,
        )
        fun end(today: TodayProgress, noMore: Boolean = false) = onwardFrom(StudyMode.All, today, noMore, inBatches = true, dailyGoal = 20)
        assertEquals(Onward(batch = Batch(20, left = 164)), end(today(due = 164, back = back)))
        assertEquals(Onward(batch = Batch(20, left = 164)), end(today(due = 100, held = 64, back = back)))
        assertEquals("the maximum leaves fewer", Onward(batch = Batch(4, left = 164)), end(today(due = 4, held = 160, back = back)))
        assertEquals("new words that don't wait are left too", Onward(batch = Batch(20, left = 179)), end(today(due = 164, fresh = 15, back = back)))
        assertEquals("the break is over", Onward(batch = Batch(34, left = 34)), end(today(due = 19, fresh = 15)))
        assertEquals(null, end(today(due = 164, back = back), noMore = true).batch)
        assertEquals(null, end(today(due = 0)).batch)
        assertEquals(
            "new cards alone lead to a batch, not to every review",
            Onward(batch = Batch(20, left = 164), extraIn = StudyMode.All), onwardFrom(StudyMode.NewOnly, today(due = 164, back = back), noMore = false, dailyGoal = 20),
        )
        assertEquals("on any other day to the reviews", Onward(next = StudyMode.ReviewsOnly to 41), onwardFrom(StudyMode.NewOnly, today(due = 41), noMore = false, dailyGoal = 20))
        assertEquals("Study all", null, onwardFrom(StudyMode.All, today(due = 164, back = back), noMore = false).batch)
        val tomorrow = today(due = 19, fresh = 15).copy(reviewedToday = 0)
        assertEquals("left open into another day", Onward(batch = Batch(34, left = 34)), onwardFrom(StudyMode.All, tomorrow, noMore = false))
        assertEquals(Onward(), onwardFrom(StudyMode.All, tomorrow, noMore = true))
    }

    /** Settings can be opened with the session left on its tab. */
    @Test
    fun aSettingChangedMeanwhileCountsForTheSessionLeftOpen() = runBlocking(Dispatchers.Main) {
        fun old(word: String, direction: Direction) = CardEntity(
            entryId = word, direction = direction, state = CardState.Review, stability = 30.0, difficulty = 5.0,
            due = nowMillis() - 1.days.inWholeMilliseconds, lastReview = nowMillis() - 30.days.inWholeMilliseconds, reps = 5, introducedAt = nowMillis() - 90.days.inWholeMilliseconds,
        )
        settings.update { it.copy(newPerDay = 0) }
        db.cards().upsertAll(listOf("w1", "w2").map { old(it, Direction.Recognition) } + listOf("w3", "w4").map { old(it, Direction.Production) })
        val vm = open()
        val first = vm.state.value
        assertEquals(4, first.remaining)

        settings.update { it.copy(desiredRetention = 0.8f) }
        val later = vm.settled { it.settings.desiredRetention == 0.8f && it.intervals != first.intervals }
        assertTrue(later.intervals.getValue(Rating.Good) > first.intervals.getValue(Rating.Good))
        assertEquals("the card stays", first.cardToken, later.cardToken)

        val kept = first.card!!.direction
        val off = if (kept == Direction.Recognition) StudyDirections.FrenchToEnglish else StudyDirections.EnglishToFrench
        settings.update { it.copy(directions = off) }
        vm.settled { it.remaining == 2 }
        assertEquals(kept, vm.answer().card?.direction)
        assertTrue(vm.answer().finished)

        // Turned back on, its cards are the day's again.
        settings.update { it.copy(directions = StudyDirections.Both) }
        vm.settled { it.settings.directions == StudyDirections.Both }
        vm.more()
        assertEquals(2, vm.settled { it.card != null }.remaining)
    }

    /** The first check of a session reads large files. Someone who goes back to flipping meanwhile has the card as it was. */
    @Test
    fun anAnswerIsNotCheckedOnceTypingIsOff() = runBlocking(Dispatchers.Main) {
        val off = checkAnd { setTyping(false) }.state.value
        assertFalse(off.revealed)
        assertNull(off.answer)
        val onAgain = checkAnd {
            setTyping(false)
            setTyping(true)
        }
        assertFalse("nor once it is on again, with nothing typed", onAgain.state.value.revealed)
        val session = checkAnd {
            setTyping(false)
            setTyping(true)
            onTyped("m")
        }
        assertFalse("nor with the start of another answer typed", session.state.value.revealed)
        session.onTyped("mot")
        session.check()
        assertNotNull(session.settled { it.revealed }.answer)
    }

    @Test
    fun theAnswerIsNotReadOverTheNextCard() = runBlocking(Dispatchers.Main) {
        val voice = Talking()
        settings.update { it.copy(autoplay = Autoplay.Never) }
        val vm = viewModel(speaker = voice)
        vm.onScreen(true)
        vm.settled { !it.loading }
        vm.reveal()
        vm.speak("mot")
        assertEquals("mot", voice.speaking.value)
        vm.answer()
        assertNull(voice.speaking.value)
    }

    /** The page over the session may be reading a text when the next card comes. */
    @Test
    fun aCardThatComesWhileThePageIsAwayLeavesTheVoiceAlone() = runBlocking(Dispatchers.Main) {
        val voice = Talking()
        val vm = viewModel(speaker = voice)
        vm.onScreen(true)
        val first = vm.settled { !it.loading }
        vm.onScreen(false)
        voice.speak("un texte", settings.current())
        StudyRepository(db).mark(first.card!!.entryId, Flag.Mastered, settings.current())
        vm.settled { it.entry != null && it.entry != first.entry }
        assertEquals("un texte", voice.speaking.value)
    }

    /** A voice that goes on until it is stopped. */
    private class Talking : Quiet() {
        override val speaking = MutableStateFlow<String?>(null)

        override fun say(text: String, settings: Settings) { speaking.value = text }

        override fun stop() { speaking.value = null }
    }

    /** A letter typed after **Check** would stand under the verdict on the answer without it. */
    @Test
    fun theAnswerShownIsTheOneThatWasChecked() = runBlocking(Dispatchers.Main) {
        val checked = checkAnd { onTyped("mots bleus") }.settled { it.revealed }
        assertEquals("mot", checked.typed)
        assertNotNull(checked.answer)
    }

    /** Opens a session, checks what is typed, does [then] before the check is through, and waits for its end. */
    private suspend fun checkAnd(then: StudyViewModel.() -> Unit): StudyViewModel {
        val forms = SlowWordForms()
        deck = DeckRepository(db, settings, ContentRepository(forms))
        settings.update { it.copy(answerMode = AnswerMode.Type) }
        val session = open()
        val running = session.viewModelScope.coroutineContext.job.children.toSet()
        session.onTyped("mot")
        session.check()
        val check = session.viewModelScope.coroutineContext.job.children.toSet() - running
        assertTrue("the check is under way", check.isNotEmpty())
        session.then()
        forms.arrived.countDown()
        check.joinAll()
        return session
    }

    /** A session in one direction ends on the day's other cards, and once there are none on what any other session offers. */
    @Test
    fun theEndOfOneDirectionLeadsToTheDay() {
        fun today(due: Int, held: Int = 0, back: BackFromBreak? = null) =
            TodayProgress(reviewedToday = 20, dueNow = due, newAvailable = 0, newToday = 0, streak = Streak(1, 1, true), reviewsHeld = held, newBeyond = 40, back = back)
        val back = BackFromBreak(offered = Offered(20, 0), away = false, lastStudied = StudiedDay(0, 20), askNewWait = false)
        assertEquals(Onward(batch = Batch(41, left = 41), extraIn = StudyMode.All), onwardFromDirection(today(due = 41), dailyGoal = 20))
        assertEquals(Onward(batch = Batch(20, left = 164), extraIn = StudyMode.All), onwardFromDirection(today(due = 164, back = back), dailyGoal = 20))
        assertEquals(Onward(extra = Extra(reviews = 20), extraIn = StudyMode.All), onwardFromDirection(today(due = 0, held = 30), dailyGoal = 20))
        assertEquals(Onward(extra = Extra(fresh = StudyRepository.MORE_NEW), extraIn = StudyMode.All), onwardFromDirection(today(due = 0), dailyGoal = 20))
    }

    /** Reviews alone stay reviews alone until none is left, and new cards likewise. */
    @Test
    fun theEndOfOneDirectionKeepsToReviewsOrNewCards() {
        val today = TodayProgress(reviewedToday = 5, dueNow = 7, newAvailable = 4, newToday = 0, streak = Streak(1, 1, true))
        fun onward(mode: StudyMode, day: TodayProgress = today) = onwardFromDirection(day, dailyGoal = 20, mode = mode)
        assertEquals(Onward(batch = Batch(7, left = 7), extraIn = StudyMode.ReviewsOnly), onward(StudyMode.ReviewsOnly))
        assertEquals(Onward(batch = Batch(4, left = 4), extraIn = StudyMode.NewOnly), onward(StudyMode.NewOnly))
        assertEquals(Onward(next = StudyMode.All to 4), onward(StudyMode.ReviewsOnly, today.copy(dueNow = 0)))
        assertEquals(Onward(next = StudyMode.ReviewsOnly to 7), onward(StudyMode.NewOnly, today.copy(newAvailable = 0)))
        val held = today.copy(dueNow = 0, newAvailable = 0, reviewsHeld = 3)
        assertEquals(Onward(extra = Extra(reviews = 3), extraIn = StudyMode.ReviewsOnly), onward(StudyMode.ReviewsOnly, held))
    }

    /** Reviews that are spread have no batches: the end of the day's part offers a few of the rest, and says what they are. */
    @Test
    fun theEndOfASpreadDayOffersAFewMore() {
        val back = BackFromBreak(offered = Offered(0, 0), away = false, lastStudied = StudiedDay(0, 20), askNewWait = false, spread = Spread(perDay = 40, days = 14))
        val today = TodayProgress(reviewedToday = 40, dueNow = 0, newAvailable = 0, newToday = 0, streak = Streak(1, 1, true), reviewsHeld = 200, back = back)
        assertEquals(Onward(extra = Extra(reviews = 20), spread = true), onwardFrom(StudyMode.All, today, noMore = false, dailyGoal = 20))
        assertEquals("cut short", Onward(next = StudyMode.ReviewsOnly to 15), onwardFrom(StudyMode.NewOnly, today.copy(dueNow = 15), noMore = false, dailyGoal = 20))
        assertEquals("a place that a known word left", Batch(1, 1), onwardFrom(StudyMode.All, today.copy(newAvailable = 1), noMore = false, dailyGoal = 20).batch)
    }

    /** A session has the whole of the day's part. */
    @Test
    fun aSpreadSessionIsNotCutToTheGoal() = runBlocking(Dispatchers.Main) {
        settings.update { it.copy(dailyGoal = 3) }
        backFromABreak(9)
        val from = db.reviews().last(before = Long.MAX_VALUE)!!
        settings.update { Spread.choose(it, from, perDay = 6, now = from) }
        val session = open().state.value
        assertFalse(session.batch)
        assertEquals(6, session.remaining)
    }

    /** The end of a session of everything, or null when no card is left to go on with. */
    private suspend fun StudyViewModel.end(mode: StudyMode = StudyMode.All): Onward {
        val s = settled { it.counted != null }
        assertEquals(s.counted, StatsRepository(db, settings).today().first())
        return onwardFrom(mode, s.counted!!, s.noMore, s.batch, s.settings.dailyGoal, waiting = !s.finished)
    }

    private suspend fun due(vararg words: String) = words.forEach { word ->
        val card = db.cards().forEntry(word).first { it.direction == Direction.Recognition }
        db.cards().upsert(card.copy(state = CardState.Review, due = 1, stability = 5.0, difficulty = 5.0, reps = 3, lastReview = 1))
    }

    /** The new words paused by a pile of reviews come back once the pile is done, and Today counts them at once. */
    @Test
    fun theNewWordsThatReturnAreOfferedAtTheEnd() = runBlocking(Dispatchers.Main) {
        settings.update { it.copy(maxReviewsPerDay = 2, pauseNewWhenBehind = true) }
        due("w10", "w11", "w12")
        val vm = open()
        repeat(2) { vm.answer(Rating.Easy) }
        assertEquals(1, vm.end().extra.reviews)
        vm.more()
        vm.settled { it.card != null }
        vm.answer(Rating.Easy)
        assertEquals(Batch(NEW_PER_DAY, NEW_PER_DAY), vm.end().batch)
        vm.more()
        assertEquals(CardState.New, vm.settled { it.card != null }.card?.state)
        repeat(NEW_PER_DAY) { vm.answer(Rating.Easy) }
        assertNull(vm.end().batch)
        assertEquals(NEW_PER_DAY, db.cards().introducedSince(0, Long.MAX_VALUE))
    }

    /** A word marked I know it leaves its place among the day's new words, in either kind of session that has them. */
    @Test
    fun aPlaceThatAKnownWordLeavesIsOfferedAtTheEnd() = runBlocking(Dispatchers.Main) {
        for (mode in listOf(StudyMode.All, StudyMode.NewOnly)) {
            val before = db.cards().introducedSince(0, Long.MAX_VALUE)
            settings.update { it.copy(newPerDay = before + 2) }
            val vm = main.model(StudyViewModel(deck, MutableStateFlow(true), settings, NoSounds, NoSpeech, StatsRepository(db, settings), StudyRepository(db), mode = mode))
            vm.settled { !it.loading }
            val token = vm.state.value.cardToken
            vm.flag(Flag.Mastered)
            vm.settled { it.cardToken != token }
            vm.answer(Rating.Easy)
            assertEquals("$mode", Batch(1, 1), vm.end(mode).batch)
            vm.more()
            assertEquals(CardState.New, vm.settled { it.card != null }.card?.state)
            vm.answer(Rating.Easy)
            assertNull("$mode", vm.end(mode).batch)
        }
    }

    /** A session from last night that is finished in the morning, with some answers on each side of the night. */
    @Test
    fun aSessionFinishedTheNextDayOffersThatDay() = runBlocking(Dispatchers.Main) {
        val vm = open()
        repeat(NEW_PER_DAY - 1) { vm.answer(Rating.Easy) }
        try {
            appClock = object : Clock {
                override fun now() = Clock.System.now() + 1.days
            }
            vm.answer(Rating.Easy)
            val batch = vm.end().batch
            assertEquals(NEW_PER_DAY - 1, batch?.cards)
            vm.more()
            assertEquals(CardState.New, vm.settled { it.card != null }.card?.state)
        } finally {
            appClock = Clock.System
        }
    }

    /** A session under another page goes on, and what it read aloud was heard over that page. */
    @Test
    fun aCardThatComesWhileThePageIsAwayIsReadOnceItIsBack() = runBlocking(Dispatchers.Main) {
        val heard = Heard()
        val vm = viewModel(speaker = heard)
        val first = vm.settled { !it.loading }
        assertEquals(emptyList<String>(), heard.words)
        vm.onScreen(true)
        assertEquals(listOf(first.entry?.term), heard.words)
        vm.onScreen(false)
        vm.onScreen(true)
        assertEquals("a card seen before isn't read again", 1, heard.words.size)

        vm.onScreen(false)
        StudyRepository(db).mark(first.card!!.entryId, Flag.Mastered, settings.current())
        val second = vm.settled { it.entry != null && it.entry != first.entry }
        assertEquals("nothing is read while the page is away", 1, heard.words.size)
        vm.onScreen(true)
        assertEquals(listOf(first.entry?.term, second.entry?.term), heard.words)
        val third = vm.answer(Rating.Easy)
        assertEquals("a card that comes on screen is read at once", third.entry?.term, heard.words.last())
        assertEquals(3, heard.words.size)
    }

    /** The end of a learning step brings its card by itself, also in a session left for another page. */
    @Test
    fun aCardWhoseStepEndsWhileThePageIsAwayIsReadOnceItIsBack() = runBlocking(Dispatchers.Main) {
        val heard = Heard()
        val vm = viewModel(speaker = heard)
        vm.onScreen(true)
        vm.settled { !it.loading }
        repeat(NEW_PER_DAY - 1) { vm.answer(Rating.Easy) }
        assertNotNull(vm.answer(Rating.Good).waitingUntil)
        vm.onScreen(false)
        val before = heard.words.size
        try {
            appClock = object : Clock {
                override fun now() = Clock.System.now() + 11.minutes
            }
            val back = vm.settled { it.card != null }
            assertEquals("nothing is read while the page is away", before, heard.words.size)
            vm.onScreen(true)
            assertEquals(back.entry?.term, heard.words.last())
            assertEquals(before + 1, heard.words.size)
        } finally {
            appClock = Clock.System
        }
    }

    /** The card whose step has just ended comes by itself a moment later, so no button may offer it. */
    @Test
    fun aCardOfTheSessionIsNotOfferedWhileItWaits() {
        val today = TodayProgress(reviewedToday = 20, dueNow = 1, newAvailable = 0, newToday = 3, streak = Streak(1, 1, true))
        assertEquals(Onward(), onwardFrom(StudyMode.All, today, noMore = false, waiting = true))
        assertEquals(Batch(1, 1), onwardFrom(StudyMode.All, today, noMore = false).batch)
        assertEquals(Batch(2, 2), onwardFrom(StudyMode.All, today.copy(newAvailable = 2), noMore = false, waiting = true).batch)
    }

    private companion object {
        const val NEW_PER_DAY = 3
    }
}
