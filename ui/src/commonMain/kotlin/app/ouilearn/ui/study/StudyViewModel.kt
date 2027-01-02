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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.AnswerResult
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.core.text.Homophones
import app.ouilearn.core.text.SoundsLike
import app.ouilearn.data.AnswerMode
import app.ouilearn.data.Autoplay
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Pitfall
import app.ouilearn.data.SessionCards
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StatsRepository
import app.ouilearn.data.StudyDay
import app.ouilearn.data.StudyDirections
import app.ouilearn.data.StudyMode
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.TodayProgress
import app.ouilearn.data.TypedWord
import app.ouilearn.data.WordInContext
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.components.headwordFor
import app.ouilearn.ui.platform.AnswerClock
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.platform.Sounds
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.nowMillis
import kotlin.time.Duration
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudyUiState(
    val loading: Boolean = true,
    val settings: Settings = Settings(),
    val card: CardEntity? = null,
    val entry: Entry? = null,
    val note: String? = null,
    val revealed: Boolean = false,
    val typed: String = "",
    val answer: AnswerResult? = null,
    /** What was typed, when it is another card's word. */
    val typedWord: TypedWord? = null,
    val intervals: Map<Rating, Duration> = emptyMap(),
    val remaining: Int = 0,
    /** Of [remaining], the new cards. */
    val newLeft: Int = 0,
    val reviewed: Int = 0,
    val canUndo: Boolean = false,
    val finished: Boolean = false,
    /** Only learning cards are left and the next one isn't due yet: when it is, in epoch ms. */
    val waitingUntil: Long? = null,
    /** While no card is left to show: the day as it stands after the last answer. The page's own counts can be a moment behind. */
    val counted: TodayProgress? = null,
    val celebration: Celebration? = null,
    val cardToken: Long = 0,
    /** The card is an easier word mixed in from below the learner's level, to check they know it. */
    val easier: Boolean = false,
    /** The learner has never studied this word, in either direction. */
    val newWord: Boolean = false,
    /** A free practice session: ratings are kept in memory and show no intervals. Marks and notes still save. */
    val practice: Boolean = false,
    /** On a listening card, the other words that could be what was heard, article and all, if any. */
    val soundsLike: SoundsLike? = null,
    /** On a listening card, another listed card is spelled the same, so it sounds the same too. */
    val sameSpelling: Boolean = false,
    /** An example for the front of a French to English card whose word isn't clear by itself. */
    val inContext: WordInContext? = null,
    /** The learner asked for more cards and none came, so the session stops offering them. */
    val noMore: Boolean = false,
    /** Set when no card is left to show: the words met for the first time in this session. */
    val metWords: List<Entry> = emptyList(),
    /** Set with [metWords]: the words known before whose card in another direction was new. The day counts those as new cards too. */
    val turnedWords: List<Entry> = emptyList(),
    /** And the ones already known that were answered Again. */
    val slippedWords: List<Entry> = emptyList(),
    /** What to look out for with some of [slippedWords], by their ids. */
    val pitfalls: Map<String, Pitfall> = emptyMap(),
    /** Set with [metWords]: how many cards were answered, where [reviewed] counts each time one was. */
    val cardsDone: Int = 0,
    /** Set with [metWords]: the ids of every word answered. */
    val answeredWords: Set<String> = emptySet(),
    /** The learner is back from a break, and the session holds as many cards as the daily goal at a time. */
    val batch: Boolean = false,
    /** An answer or a mark is taking long to save, on a full disk say, so another can't be given yet. */
    val saving: Boolean = false,
) {
    val typing get() = settings.answerMode == AnswerMode.Type

    /**
     * Whether this card's answer can be typed. A lesson sentence shown in French is turned over
     * instead: an English sentence has too many right wordings to check by letters.
     */
    val canType get() = !(entry?.type == EntryType.Sentence && card?.direction == Direction.Recognition)

    /** Whether this card asks for a typed answer. */
    val asksTyping get() = typing && canType
}

/** What the Card direction menu offers: the size of the session in each direction, null being all of them, of the reviews or new cards alone if it holds only those, and how many words there are to practise. */
data class DirectionCounts(val cards: Map<Direction?, Int>, val practice: Int, val englishWaits: Boolean = false)

data class Celebration(val streak: Int, val record: Boolean)

class StudyViewModel(
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val settingsRepo: SettingsRepository,
    private val sounds: Sounds,
    private val speaker: Speaker,
    private val stats: StatsRepository,
    private val study: StudyRepository,
    private val topic: String? = null,
    private val mode: StudyMode = StudyMode.All,
    /** True or false to choose free practice for a [topic] session; null follows the setting. */
    private val practiceChoice: Boolean? = null,
    /** Opened to keep going after the day's cards: when none of those is ready, the next batch starts at once. */
    private val startWithMore: Boolean = false,
    /** Words to go through as free practice, whatever their state, instead of the day's cards. */
    private val words: List<String> = emptyList(),
    /** After a break, all of the day's cards rather than as many as the daily goal at a time. */
    private val whole: Boolean = false,
    /** The one direction this session asks, or null for those of the settings. */
    val direction: Direction? = null,
    /** Free practice of known words in [direction] instead of the day's cards. */
    val practisesDirection: Boolean = false,
    /** Opened to go through the cards in their first steps now: when no other is ready, the session doesn't wait for them. */
    private val startAhead: Boolean = false,
    private val clock: AnswerClock = AnswerClock(),
    /** Told of each of the topic's words the first time it is answered in free practice, and of one taken back (-1). */
    private val onPractised: (topic: String, words: Int) -> Unit = { _, _ -> },
) : ViewModel() {
    private val repo = study
    private val _state = MutableStateFlow(StudyUiState())
    val state: StateFlow<StudyUiState> = _state.asStateFlow()

    private val _directions = MutableStateFlow<DirectionCounts?>(null)

    /** For the Card direction menu. Null until [countDirections] has counted. */
    val directions: StateFlow<DirectionCounts?> = _directions.asStateFlow()
    private var directionsJob: Job? = null

    /** The day's counts as the page last showed them. */
    internal var countsSeen: TodayProgress? = null

    private var cards = SessionCards()
    private val entries = mutableMapOf<String, Entry>()
    private val notes = mutableMapOf<String, String>()
    private val foundPitfalls = mutableMapOf<String, Pitfall>()
    private val easierIds = mutableSetOf<String>()

    /** The session's words that had never been studied when it took them in. */
    private val newWords = mutableSetOf<String>()

    /** Words that sound like other words, for listening cards; read only when the session has some. */
    private var homophones: Homophones? = null
    private val spelledLikeAnother = HashSet<String>()
    private val inContext = HashMap<String, WordInContext>()

    /**
     * Free practice of [topic], of [words], or of a [direction]: their cards in any state, graded only in memory. Again brings a
     * card back a few cards later. Ratings write no reviews, so when each word comes up stays the
     * same; marks from the menu and notes still save.
     */
    private var practice = false

    /** Whether the session is the day's cards, and not those of a topic or chosen words. */
    val ofTheDay: Boolean get() = topic == null && words.isEmpty() && !practisesDirection

    /** The words answered in free practice so far, one for each answer. */
    private val practised = mutableListOf<String>()

    /** False once the session's words are gone over again, which have counted towards the topic already. */
    private var countsForTopic = true
    private var shownAt = 0L

    /** Whether the page is on screen. It isn't under a word's page, nor once the learner went to another tab, where the session goes on waiting. */
    private var onScreen = false

    /** The card on screen now came while the page wasn't. */
    private var cameUnseen = false
    private var cardCounter = 0L
    private var saving = false
    private var goalPending = false
    private var reviewedBefore = 0
    private var bestBefore = 0
    private var waitJob: Job? = null
    private var watchJob: Job? = null
    private var countJob: Job? = null

    /** The check of a typed answer that is still under way. */
    private var checking: Job? = null

    init {
        viewModelScope.launch {
            deckReady.first { it }
            repo.settle()
            val today = stats.today().first()
            countFrom(today)
            val settings = settingsRepo.current()
            practice = words.isNotEmpty() || practisesDirection || topic != null && (practiceChoice ?: !settings.topicPracticeCounts)
            _state.update { it.copy(settings = settings, practice = practice) }
            cards = SessionCards(practice)
            val first = if (words.isNotEmpty()) {
                repo.practiceWords(settings, words)
            } else if (practisesDirection && direction != null) {
                repo.practiceDirection(settings, direction)
            } else if (practice && topic != null) {
                repo.practiceSession(settings, topic)
            } else {
                val session = repo.buildSession(settings, topic, mode, only = direction)
                easierIds += session.easier
                val batch = session.inBatches && !whole && topic == null && mode == StudyMode.All
                _state.update { it.copy(batch = batch) }
                if (batch) session.cards.take(settings.dailyGoal) else session.cards
            }
            admit(first)
            if (startWithMore && !cards.hasReady(nowMillis())) admit(nextBatch())
            if (startAhead && !cards.hasReady(nowMillis())) cards.studyAhead()
            showNext()
            // The first answer shows its word's forms from a large file, and would move once they are read.
            _state.value.entry?.let { deck.answers.inflection(it) }
            if (settings.answerMode == AnswerMode.Type) deck.answers.prepare()
        }
        viewModelScope.launch {
            settingsRepo.settings.collect { s ->
                _state.update { it.copy(settings = s) }
                follow(s)
            }
        }
    }

    /**
     * Brings a session left open in step with [settings] changed since. The cards still to come that they leave out
     * go, such as those of a direction turned off, and come with the day's cards again if it is turned back on. The
     * one on screen stays, since it's already shown, and its buttons say when it would be back now.
     */
    private fun follow(settings: Settings) {
        if (_state.value.loading || practice || topic != null) return
        val left = cards.removeAll { card ->
            direction == null && card.direction !in settings.studyDirections ||
                entries[card.entryId]?.let { settings.excludes(it.region.name, card.priority) } == true ||
                card.flag == Flag.Mastered && !settings.reviewMastered ||
                !settings.mixEasierWords && card.entryId in easierIds && card.state == CardState.New
        }
        val card = _state.value.card
        if (card != null) {
            _state.update {
                it.copy(intervals = repo.preview(card, settings).mapValues { (_, v) -> v.interval }, remaining = cards.left + 1, newLeft = cards.newLeft)
            }
        } else if (left && _state.value.waitingUntil != null) {
            showNext()
        }
    }

    /** Takes [more] cards into the session, with their words and notes, and returns how many were new to it. */
    private suspend fun admit(more: List<CardEntity>): Int {
        val added = cards.newTo(more)
        val unknown = added.map { it.entryId }.toSet() - entries.keys
        if (unknown.isNotEmpty()) {
            entries.putAll(deck.getAll(unknown))
            notes.putAll(deck.notesFor(unknown))
        }
        val fresh = added.filter { it.state == CardState.New }.map { it.entryId }.toSet()
        if (fresh.isNotEmpty()) newWords += fresh - deck.startedAmong(fresh)
        if (homophones == null && added.any { it.direction == Direction.Listening }) homophones = deck.answers.homophones()
        val heard = added.filter { it.direction == Direction.Listening }.mapNotNull { entries[it.entryId] }
        if (heard.isNotEmpty()) spelledLikeAnother += deck.answers.spelledLikeAnother(heard)
        val settings = settingsRepo.current()
        for (card in added) {
            val entry = entries[card.entryId]?.takeIf { card.direction == Direction.Recognition } ?: continue
            deck.answers.inContext(entry, settings.region, settings.showOtherRegion)?.let { inContext[entry.id] = it }
        }
        val shown = added.filter { it.entryId in entries }
        cards.add(shown)
        return shown.size
    }

    /**
     * The next cards: after a break as many as the daily goal again, or all that is left once the break is
     * over, and otherwise the day's own while there are any ([restOfDay]). Then those past the day's limits,
     * from the same queue in the same order: reviews the daily maximum held back, or else a few new cards.
     * Empty when the day has nothing more to give, and for a session in one [direction], which leads to the whole one instead.
     */
    private suspend fun nextBatch(): List<CardEntity> {
        if (practice || topic != null || direction != null) return emptyList()
        val today = stats.today().first()
        // Fewer answers than the session has counted: a new study day has begun.
        if (today.untouched(mode) || today.reviewedToday < reviewedBefore + _state.value.reviewed) countFrom(today)
        if (_state.value.batch || today.untouched(mode)) {
            val settings = settingsRepo.current()
            val session = repo.buildSession(settings)
            easierIds += session.easier
            _state.update { it.copy(batch = session.inBatches) }
            val next = cards.newTo(session.cards)
            if (next.isNotEmpty()) return if (session.inBatches) next.take(settings.dailyGoal) else next
        }
        if (today.restOfDay(mode) > 0) {
            val session = repo.buildSession(settingsRepo.current(), mode = mode)
            easierIds += session.easier
            val next = cards.newTo(session.cards)
            if (next.isNotEmpty()) return next
        }
        val extra = today.more(mode)
        if (extra.none) return emptyList()
        val session = repo.buildSession(_state.value.settings, mode = mode, extra = extra)
        easierIds += session.easier
        return session.cards
    }

    /** Starts the count towards the goal of [today], which can be a later day than the one the session began on. */
    private fun countFrom(today: TodayProgress) {
        goalPending = !today.streak.goalMetToday
        reviewedBefore = today.reviewedToday - _state.value.reviewed
        bestBefore = today.streak.best
    }

    /**
     * Goes over the words that slipped once more, as free practice: no review is saved. The session's
     * end comes back after them, and [more] goes on with the day from there.
     */
    fun practiseSlipped() {
        if (saving || !_state.value.finished) return
        val slipped = cards.slipped(newWords)
        if (slipped.isNotEmpty()) switchTo(practice = true, slipped)
    }

    /** Starts a new run of cards on the same page. The answers saved so far still count towards the day's goal. */
    private fun switchTo(practice: Boolean, first: List<CardEntity>) {
        if (!this.practice) reviewedBefore += _state.value.reviewed
        this.practice = practice
        practised.clear()
        countsForTopic = false
        cards = SessionCards(practice).apply { add(first) }
        _state.update { it.copy(practice = practice, reviewed = 0) }
        showNext()
    }

    /** Adds the next batch to this session, at the learner's request, once the day's cards are done. */
    fun more() {
        if (!ofTheDay) return
        if (practice) switchTo(practice = false, emptyList())
        busy {
            if (admit(nextBatch()) == 0) _state.update { it.copy(noMore = true) }
            showNext()
        }
    }

    /** Counts the day's cards in each direction, or its reviews or new cards in a session of those, and the words to practise in the one [practiceDirection] names. */
    fun countDirections() {
        directionsJob?.cancel()
        directionsJob = viewModelScope.launch {
            repo.settle()
            val settings = settingsRepo.current()
            val cards = listOf(null, Direction.Recognition, Direction.Production).associateWith { repo.sessionSize(settings, it, mode) }
            _directions.value = DirectionCounts(cards, repo.practiceDirection(settings, practiceDirection(settings)).size, repo.englishWaits(settings))
        }
    }

    /** The direction there is practice for: this session's own, or else the harder one, unless it is the only one studied. */
    fun practiceDirection(settings: Settings): Direction =
        direction ?: if (settings.directions == StudyDirections.EnglishToFrench) Direction.Recognition else Direction.Production

    fun onTyped(text: String) = _state.update { it.copy(typed = text) }

    /** Switches between flipping the card and typing the answer, for this session and the next. */
    fun setTyping(on: Boolean) {
        val mode = if (on) AnswerMode.Type else AnswerMode.Flip
        checking?.cancel()
        _state.update { it.copy(settings = it.settings.copy(answerMode = mode), typed = "") }
        viewModelScope.launch {
            settingsRepo.update { it.copy(answerMode = mode) }
            if (on) deck.answers.prepare()
        }
    }

    /** Folds the overview beside the card down to the day's goal or opens it again, for this session and the next. */
    fun setOverviewFolded(folded: Boolean) {
        _state.update { it.copy(settings = it.settings.copy(studyOverviewFolded = folded)) }
        viewModelScope.launch { settingsRepo.update { it.copy(studyOverviewFolded = folded) } }
    }

    /**
     * Turns mixing easier words into new cards on or off. Turned off, the easier words still
     * waiting in this session leave it too; the one on screen stays, since it's already shown.
     */
    fun setMixEasier(on: Boolean) {
        _state.update { it.copy(settings = it.settings.copy(mixEasierWords = on)) }
        follow(_state.value.settings)
        viewModelScope.launch { settingsRepo.update { it.copy(mixEasierWords = on) } }
    }

    fun check() {
        val s = _state.value
        // A second tap, or Done on the keyboard with nothing typed, must not check again.
        if (s.revealed || s.typed.isBlank()) return
        val entry = s.entry ?: return
        val card = s.card ?: return
        checking?.cancel()
        checking = viewModelScope.launch {
            val checker = AnswerChecker(
                strictAccents = s.settings.strictAccents,
                // Dictation asks for the article only when it was heard.
                requireArticle = s.settings.genderWhenTyping && (card.direction != Direction.Listening || s.settings.showArticles),
                formsOf = deck.answers.readingsOf(s.typed),
                isEnglishWord = if (card.direction == Direction.Recognition) deck.answers.isEnglishWord() else { _ -> false },
                genderOf = if (card.direction == Direction.Production) deck.answers.gendersIn(s.typed) else { _ -> null },
            )
            val result = when (card.direction) {
                Direction.Production -> {
                    val same = deck.answers.sameMeaning(entry, s.typed)
                    checker.checkFrench(s.typed, entry, s.settings.region, same, deck.answers.mixedUp(entry, s.typed, same))
                }
                // Typing a listening card is dictation: what was heard, not another word that means the
                // same. A word that sounds the same was heard right.
                Direction.Listening -> checker.checkHeard(
                    s.typed, entry, s.settings.region, s.soundsLike?.all.orEmpty(),
                    ruledOut = homophones?.of(entry.id)?.bare.orEmpty(),
                )
                Direction.Recognition -> checker.checkEnglish(s.typed, entry, deck.answers.opposites(entry))
            }
            val another = when (result.verdict) {
                Verdict.CorrectWithAccentSlip, Verdict.Alternative, Verdict.SameEnglish, Verdict.SameSound, Verdict.Close, Verdict.Wrong -> true
                else -> false
            } && card.direction != Direction.Recognition && entry.type != EntryType.Sentence
            val typedWord = if (another) {
                deck.answers.typedWord(s.typed, entry)
                    // « Sale » for « salé » misses only an accent, and is a word with a meaning of its own. « Blesse » for « blessé » is no news.
                    ?.takeIf { result.verdict != Verdict.CorrectWithAccentSlip || AnswerChecker.normalize(it.term, accents = true) == AnswerChecker.bareWord(s.typed) }
            } else {
                null
            }
            // The card can change, or its answer be shown, while the first check reads its files.
            if (_state.value.card != card || _state.value.revealed || _state.value.typed.isBlank()) return@launch
            // What was typed meanwhile wasn't checked, and would stand under the verdict on another answer.
            _state.update { it.copy(answer = result, typed = s.typed, typedWord = typedWord) }
            if (result.verdict.countsAsRight()) sounds.play(Sound.Correct, s.settings)
            reveal()
        }
    }

    fun reveal() {
        val s = _state.value
        if (s.revealed) return
        _state.update { it.copy(revealed = true) }
        val entry = s.entry ?: return
        val auto = s.settings.autoplay
        if (auto == Autoplay.AfterReveal || (auto == Autoplay.WhenShown && s.card?.direction == Direction.Production)) {
            speak(entry.headwordFor(s.settings))
        }
    }

    fun grade(rating: Rating) {
        val s = _state.value
        val card = s.card ?: return
        if (!s.revealed) return
        if (practice) return practiceGrade(rating)
        busy {
            val (updated, undo) = repo.grade(card, rating, s.settings, clock.now() - shownAt)
            cards.answered(updated, rating, undo)
            if (rating == Rating.Again) lookOut(s.entry)
            _state.update { it.copy(reviewed = it.reviewed + 1) }
            checkGoal()
            showNext()
        }
    }

    private fun practiceGrade(rating: Rating) {
        if (saving) return
        val word = _state.value.card?.entryId
        if (word != null && topic != null && countsForTopic && word !in practised) onPractised(topic, 1)
        if (word != null) practised += word
        cards.practised(rating)
        if (rating == Rating.Again) lookOut(_state.value.entry)
        _state.update { it.copy(reviewed = it.reviewed + 1) }
        showNext()
    }

    /** Finds the pitfall of a word just missed while the session goes on, so the end has it at once. */
    private fun lookOut(entry: Entry?) {
        if (entry == null || entry.id in foundPitfalls) return
        viewModelScope.launch {
            foundPitfalls[entry.id] = deck.answers.pitfall(entry) ?: return@launch
            _state.update { if (it.slippedWords.isEmpty()) it else it.withWords() }
        }
    }

    /** What the session was about, for the page it ends or waits on. */
    private fun StudyUiState.withWords(): StudyUiState {
        val (met, slipped) = cards.words(newWords)
        // « savoir » and « connaître » both missed say it once.
        val told = slipped.mapNotNull { id -> foundPitfalls[id]?.let { id to it } }.distinctBy { (_, it) -> if (it is Pitfall.MixedUp) it.text else it }.toMap()
        return copy(metWords = met.mapNotNull(entries::get), slippedWords = slipped.mapNotNull(entries::get), turnedWords = if (practice) emptyList() else cards.askedAnew(newWords).mapNotNull(entries::get), pitfalls = told, cardsDone = cards.answered, answeredWords = cards.answeredWords)
    }

    private suspend fun checkGoal() {
        val s = _state.value
        if (!goalPending || reviewedBefore + s.reviewed < s.settings.dailyGoal) return
        val streak = stats.today().first().streak
        if (!streak.goalMetToday) return
        goalPending = false
        _state.update { it.copy(celebration = Celebration(streak.current, streak.current > bestBefore && bestBefore > 0)) }
        sounds.play(Sound.Goal, s.settings)
    }

    fun dismissCelebration() = _state.update { it.copy(celebration = null) }

    /** Takes back the last answer or mark. The cards are as they were before it, and its card is on screen again. */
    fun undo() {
        if (!cards.canUndo) return
        busy {
            // One whose word was changed since, on its page say, stays, and the one before it goes back.
            var step = cards.lastStep()
            while (step != null && !undone(step)) step = cards.lastStep()
            if (step == null) {
                _state.update { it.copy(canUndo = cards.canUndo) }
                // Nothing went back, so the card on screen stays, or the wait for the next one goes on.
                _state.value.card?.let(::watch) ?: showNext()
                return@busy
            }
            show(cards.takeBack(step))
            if (step !is SessionCards.Step.Mark) _state.update { it.copy(reviewed = (it.reviewed - 1).coerceAtLeast(0)) }
        }
    }

    private suspend fun undone(step: SessionCards.Step): Boolean = when (step) {
        is SessionCards.Step.Answer -> repo.undo(step.undo)
        is SessionCards.Step.Mark -> repo.undoMark(step.undo)
        is SessionCards.Step.Practised -> {
            practised.removeAt(practised.lastIndexOf(step.id))
            if (topic != null && countsForTopic && step.id !in practised) onPractised(topic, -1)
            true
        }
    }

    fun flag(flag: Flag) {
        val card = _state.value.card ?: return
        busy {
            cards.marked(flag, repo.mark(card.entryId, flag, _state.value.settings))
            showNext()
        }
    }

    /** Runs one database change at a time, so a double tap can't grade the same card twice. */
    private fun busy(block: suspend () -> Unit) {
        if (saving) return
        saving = true
        // The change below is this screen's own: the card shown next starts watching again.
        waitJob?.cancel()
        watchJob?.cancel()
        viewModelScope.launch {
            val slow = launch {
                delay(SLOW_SAVE_MILLIS)
                _state.update { it.copy(saving = true) }
            }
            try {
                block()
            } finally {
                slow.cancel()
                saving = false
                _state.update { it.copy(saving = false) }
            }
        }
    }

    fun speak(text: String) = speaker.speak(text, _state.value.settings)

    /**
     * Saves the learner's note on the word shown, the same note its page keeps. A blank note removes it,
     * and [removed] is told how to bring it back.
     */
    fun saveNote(text: String, removed: (undo: suspend () -> Unit) -> Unit = {}) {
        val id = _state.value.entry?.id ?: return
        val kept = text.trim().ifEmpty { null }
        val before = notes[id]
        show(id, kept)
        viewModelScope.launch {
            val change = deck.saveNote(id, text)
            if (kept == null && change != null) {
                removed {
                    deck.notes.undo(change)
                    // One written since stays, here as in the notes.
                    if (notes[id] == null) show(id, before)
                }
            }
        }
    }

    private fun show(id: String, note: String?) {
        if (note != null) notes[id] = note else notes.remove(id)
        _state.update { if (it.entry?.id == id) it.copy(note = note) else it }
    }

    /** Shows the next card, or says when it is due if only cards in their learning steps are left. */
    private fun showNext() {
        waitJob?.cancel()
        watchJob?.cancel()
        when (val next = cards.next(nowMillis())) {
            is SessionCards.Next.Show -> show(next.card)
            is SessionCards.Next.Wait -> {
                pause { it.copy(finished = false, waitingUntil = next.until) }
                waitJob = viewModelScope.launch {
                    // A coroutine's delay stops counting while the phone sleeps, so wait in short steps
                    // and check the clock, or a phone left locked for ten minutes would wait ten more.
                    val until = next.until + 500
                    while (true) {
                        val left = until - nowMillis()
                        if (left <= 0) break
                        delay(minOf(left, WAIT_STEP_MS))
                    }
                    if (_state.value.waitingUntil != null) showNext()
                }
            }
            SessionCards.Next.Done -> pause { it.copy(finished = true, waitingUntil = null) }
        }
    }

    /** No card on screen: the session waits, or is over. */
    private fun pause(change: (StudyUiState) -> StudyUiState) {
        countJob?.cancel()
        _state.update {
            change(it).copy(loading = false, card = null, entry = null, canUndo = cards.canUndo, remaining = cards.left, newLeft = cards.newLeft, counted = null).withWords()
        }
        if (ofTheDay) countJob = viewModelScope.launch {
            val today = stats.today().first()
            _state.update { it.copy(counted = today) }
        }
    }

    /**
     * Goes through the cards in their learning steps now, without waiting for each step to end, for
     * the rest of the session. Cards that are due, and any added with [more], still come first.
     */
    fun studyAhead() {
        if (saving || _state.value.waitingUntil == null) return
        cards.studyAhead()
        showNext()
    }

    private fun show(card: CardEntity) {
        val entry = entries[card.entryId] ?: return showNext()
        waitJob?.cancel()
        countJob?.cancel()
        val settings = _state.value.settings
        shownAt = clock.now()
        val token = ++cardCounter
        _state.update {
            it.copy(
                loading = false,
                finished = false,
                waitingUntil = null,
                counted = null,
                card = card,
                entry = entry,
                note = notes[card.entryId],
                revealed = false,
                typed = "",
                answer = null,
                typedWord = null,
                intervals = if (practice) emptyMap() else repo.preview(card, settings).mapValues { (_, v) -> v.interval },
                remaining = cards.left + 1,
                newLeft = cards.newLeft,
                canUndo = cards.canUndo,
                cardToken = token,
                easier = card.entryId in easierIds && card.state == CardState.New,
                newWord = card.entryId in newWords && card.state == CardState.New,
                soundsLike = if (card.direction == Direction.Listening) soundsLike(entry, settings) else null,
                sameSpelling = card.direction == Direction.Listening && card.entryId in spelledLikeAnother,
                inContext = if (card.direction == Direction.Recognition) inContext[card.entryId] else null,
            )
        }
        cameUnseen = !onScreen
        if (onScreen) {
            // The last card's answer would go on over this one. Away from the page, the voice is another page's.
            speaker.stop()
            speakQuestion()
        }
        watch(card)
    }

    private fun speakQuestion() {
        val s = _state.value
        val entry = s.entry ?: return
        // A listening card is its sound, so it plays whatever the autoplay setting says.
        if (s.card?.direction == Direction.Listening || (s.card?.direction == Direction.Recognition && s.settings.autoplay == Autoplay.WhenShown)) {
            speak(entry.headwordFor(s.settings))
        }
    }

    /**
     * The page has come on screen or left it. A card can take its turn while the page is away, when its
     * learning step ends or its word is marked elsewhere, and is read aloud and timed once it can be seen.
     */
    fun onScreen(shown: Boolean) {
        onScreen = shown
        if (!shown || !cameUnseen) return
        cameUnseen = false
        if (_state.value.card == null) return
        shownAt = clock.now()
        speakQuestion()
    }

    /** The words [entry] could be taken for by ear: with its article, « un marché », only other nouns. */
    private fun soundsLike(entry: Entry, settings: Settings): SoundsLike? {
        val sounds = homophones?.of(entry.id) ?: return null
        val articleHeard = settings.showArticles && Articles.withArticle(entry) != null
        return if (articleHeard) sounds.afterArticle() else sounds
    }

    /**
     * Keeps the card on screen in step with the database. Its page, opened from the menu, can flag,
     * reset or delete it, or change its note or text, and grading the copy loaded at the start of
     * the session would write the old state back.
     */
    private fun watch(card: CardEntity) {
        watchJob?.cancel()
        val id = card.entryId
        watchJob = viewModelScope.launch {
            combine(repo.observeCards(id), deck.observe(id), deck.notes.observeOnWord(id), ::Triple).collect { (all, entry, note) -> changed(card, all, entry, note) }
        }
    }

    private suspend fun changed(watched: CardEntity, all: List<CardEntity>, entry: Entry?, note: String?) {
        val shown = _state.value.card ?: return
        if (shown.entryId != watched.entryId || shown.direction != watched.direction) return
        val id = shown.entryId
        val latest = all.firstOrNull { it.direction == shown.direction }
        if (latest != shown) cards.keepAnswersTo(id)
        val settings = _state.value.settings
        val flaggedOut = latest != null && latest.flag != shown.flag &&
            (latest.flag == Flag.Mastered || latest.flag == Flag.Shaky || latest.flag == Flag.Ignored)
        // Free practice takes a topic's words whatever their state, mastered ones too.
        val notReviewed = latest != null && latest.flag == Flag.Mastered && !settings.reviewMastered && !practice
        if (latest == null || entry == null || flaggedOut || latest.flag == Flag.Ignored || notReviewed) {
            cards.remove(id, forget = latest == null || entry == null || latest.flag != Flag.Shaky)
            val into = if (latest == null || entry == null) deck.joiner.joinedInto(id) else null
            if (into != null) goOnWith(into, shown.direction) else showNext()
            return
        }
        // Answered in another session since this one read it, such as a topic's session opened from the word's
        // page. A review that is still due wasn't: it holds the answers to the learner's own card, just joined.
        if (!practice && latest.reps > shown.reps && !(latest.state == CardState.Review && dueToday(latest))) {
            cards.answeredElsewhere(latest)
            showNext()
            return
        }
        // So was its other direction, and one direction of a word comes a day. That one keeps its steps in this session.
        if (!practice && repo.answeredOtherWay(latest, all, settings)) {
            showNext()
            return
        }
        entries[id] = entry
        if (note != null) notes[id] = note else notes.remove(id)
        cards.refresh(latest, all)
        _state.update {
            it.copy(
                card = latest,
                entry = entry,
                note = note,
                answer = if (entry != it.entry) null else it.answer,
                typedWord = if (entry != it.entry) null else it.typedWord,
                intervals = if (latest == shown || practice) it.intervals else repo.preview(latest, settings).mapValues { (_, v) -> v.interval },
                canUndo = cards.canUndo,
                newLeft = cards.newLeft,
            )
        }
    }

    /** The learner's own card on screen was joined into the deck's card [id], which has its turn later in the session. */
    private fun goOnWith(id: String, direction: Direction) = busy {
        val card = repo.observeCards(id).first().firstOrNull { it.direction == direction }
        if (card != null && card.flag != Flag.Ignored && (practice || dueToday(card))) admit(listOf(card))
        showNext()
    }

    private fun dueToday(card: CardEntity) = card.due < StudyDay(_state.value.settings.dayStartHour).end(nowMillis())

    override fun onCleared() {
        speaker.stop()
    }

    companion object {
        private const val WAIT_STEP_MS = 2_000L

        /** A save that takes longer than this shows: the rating buttons turn grey. */
        private const val SLOW_SAVE_MILLIS = 500L
    }
}

/** The verdicts shown in green: the answer is right, maybe with a slip in the accents or as another word with the same meaning. */
internal fun Verdict.countsAsRight(): Boolean =
    this == Verdict.Correct || this == Verdict.CorrectWithAccentSlip || this == Verdict.Alternative || this == Verdict.SameEnglish || this == Verdict.SameSound
