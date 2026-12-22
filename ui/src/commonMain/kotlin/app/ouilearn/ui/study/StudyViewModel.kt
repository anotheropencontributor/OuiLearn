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
import app.ouilearn.core.text.Homophones
import app.ouilearn.core.text.SoundsLike
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.AnswerMode
import app.ouilearn.data.Autoplay
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StatsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.TypedWord
import app.ouilearn.data.Undo
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.components.headwordFor
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.platform.Sounds
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.nowMillis
import kotlin.time.Duration
import kotlinx.coroutines.Job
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
    val reviewed: Int = 0,
    val canUndo: Boolean = false,
    val finished: Boolean = false,
    /** Only learning cards are left and the next one isn't due yet: when it is, in epoch ms. */
    val waitingUntil: Long? = null,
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
    /** The learner asked for more cards and none came, so the session stops offering them. */
    val noMore: Boolean = false,
    /** Set when no card is left to show: the words met for the first time in this session. */
    val metWords: List<Entry> = emptyList(),
    /** And the ones already known that were answered Again. */
    val slippedWords: List<Entry> = emptyList(),
    /** An answer or a mark is taking long to save, on a full disk say, so another can't be given yet. */
    val saving: Boolean = false,
) {
    val typing get() = settings.answerMode == AnswerMode.Type

    /**
     * Whether this card asks for a typed answer. A lesson sentence shown in French is turned over
     * instead: an English sentence has too many right wordings to check by letters.
     */
    val asksTyping get() = typing && !(entry?.type == EntryType.Sentence && card?.direction == Direction.Recognition)
}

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
    private val mode: app.ouilearn.data.StudyMode = app.ouilearn.data.StudyMode.All,
    /** True or false to choose free practice for a [topic] session; null follows the setting. */
    private val practiceChoice: Boolean? = null,
    /** Opened to keep going after the day's cards: when none of those is ready, the next batch starts at once. */
    private val startWithMore: Boolean = false,
) : ViewModel() {
    private val repo = study
    private val _state = MutableStateFlow(StudyUiState())
    val state: StateFlow<StudyUiState> = _state.asStateFlow()

    private val queue = ArrayDeque<CardEntity>()
    private val learning = mutableListOf<CardEntity>()
    private val entries = mutableMapOf<String, Entry>()
    private val notes = mutableMapOf<String, String>()
    private val easierIds = mutableSetOf<String>()

    /** The session's words that had never been studied when it took them in. */
    private val newWords = mutableSetOf<String>()
    private val answers = mutableListOf<Answered>()

    /** Words that sound like other words, for listening cards; read only when the session has some. */
    private var homophones: Homophones? = null
    private val spelledLikeAnother = HashSet<String>()
    private val undoStack = ArrayDeque<Undo>()
    private val practiceSteps = ArrayDeque<PracticeStep>()

    /**
     * Free practice of [topic]: the topic's cards in any state, graded only in memory. Again brings a
     * card back a few cards later. Ratings write no reviews, so when each word comes up stays the
     * same; marks from the menu and notes still save.
     */
    private var practice = false
    private var shownAt = 0L
    private var cardCounter = 0L
    private var saving = false
    private var goalPending = false

    /** The learner chose not to wait for learning steps: once nothing else is left, those cards come early. */
    private var ahead = false
    private var lastShown: Pair<String, Direction>? = null
    private var reviewedBefore = 0
    private var bestBefore = 0
    private var waitJob: Job? = null
    private var watchJob: Job? = null

    init {
        viewModelScope.launch {
            deckReady.first { it }
            repo.settle()
            val today = stats.today().first()
            goalPending = !today.streak.goalMetToday
            reviewedBefore = today.reviewedToday
            bestBefore = today.streak.best
            val settings = settingsRepo.current()
            practice = topic != null && (practiceChoice ?: !settings.topicPracticeCounts)
            _state.update { it.copy(settings = settings, practice = practice) }
            val cards = if (practice && topic != null) repo.practiceSession(settings, topic) else {
                val session = repo.buildSession(settings, topic, mode)
                easierIds += session.easier
                session.cards
            }
            admit(cards)
            if (startWithMore && queue.isEmpty() && learning.none { it.due <= nowMillis() }) admit(nextBatch())
            showNext()
        }
        viewModelScope.launch {
            settingsRepo.settings.collect { s -> _state.update { it.copy(settings = s) } }
        }
    }

    /**
     * Takes [cards] into the session and returns how many were new to it. Cards in their learning
     * steps wait apart from the rest, in due order.
     */
    private suspend fun admit(cards: List<CardEntity>): Int {
        val held = (queue + learning + listOfNotNull(_state.value.card)).mapTo(HashSet()) { it.entryId to it.direction }
        val added = cards.filter { held.add(it.entryId to it.direction) }
        val unknown = added.map { it.entryId }.toSet() - entries.keys
        if (unknown.isNotEmpty()) {
            entries.putAll(deck.getAll(unknown))
            notes.putAll(deck.notesFor(unknown))
        }
        val fresh = added.filter { it.state == CardState.New }.map { it.entryId }.toSet()
        if (fresh.isNotEmpty()) newWords += fresh - deck.knownAmong(fresh)
        if (homophones == null && added.any { it.direction == Direction.Listening }) homophones = deck.answers.homophones()
        val heard = added.filter { it.direction == Direction.Listening }.mapNotNull { entries[it.entryId] }
        if (heard.isNotEmpty()) spelledLikeAnother += deck.answers.spelledLikeAnother(heard)
        val shown = added.filter { it.entryId in entries }
        shown.forEach { card ->
            val stepping = card.state == CardState.Learning || card.state == CardState.Relearning
            if (stepping && !practice) learning += card else queue += card
        }
        learning.sortBy { it.due }
        return shown.size
    }

    /**
     * The next cards past the day's limits, from the same queue in the same order: reviews the daily
     * maximum held back, or else a few new cards. Empty when the day has nothing more to give.
     */
    private suspend fun nextBatch(): List<CardEntity> {
        if (practice || topic != null) return emptyList()
        val extra = stats.today().first().more(mode)
        if (extra.none) return emptyList()
        val session = repo.buildSession(_state.value.settings, mode = mode, extra = extra)
        easierIds += session.easier
        return session.cards
    }

    /** Adds the next batch to this session, at the learner's request, once the day's cards are done. */
    fun more() {
        if (practice || topic != null) return
        busy {
            if (admit(nextBatch()) == 0) _state.update { it.copy(noMore = true) }
            showNext()
        }
    }

    fun onTyped(text: String) = _state.update { it.copy(typed = text) }

    /** Switches between flipping the card and typing the answer, for this session and the next. */
    fun setTyping(on: Boolean) {
        val mode = if (on) AnswerMode.Type else AnswerMode.Flip
        _state.update { it.copy(settings = it.settings.copy(answerMode = mode), typed = "") }
        viewModelScope.launch { settingsRepo.update { it.copy(answerMode = mode) } }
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
        viewModelScope.launch { settingsRepo.update { it.copy(mixEasierWords = on) } }
        if (!on) {
            queue.removeAll { it.entryId in easierIds && it.state == CardState.New }
            _state.update { s -> if (s.card == null) s else s.copy(remaining = queue.size + learning.size + 1) }
        }
    }

    fun check() {
        val s = _state.value
        // A second tap, or Done on the keyboard with nothing typed, must not check again.
        if (s.revealed || s.typed.isBlank()) return
        val entry = s.entry ?: return
        val card = s.card ?: return
        viewModelScope.launch {
            val checker = AnswerChecker(
                strictAccents = s.settings.strictAccents,
                // Dictation asks for the article only when it was heard.
                requireArticle = s.settings.genderWhenTyping && (card.direction != Direction.Listening || s.settings.showArticles),
                formsOf = deck.answers.readingsOf(s.typed),
            )
            val result = when (card.direction) {
                Direction.Production -> checker.checkFrench(
                    s.typed, entry, s.settings.region, deck.answers.sameMeaning(entry), deck.answers.mixedUp(entry, s.settings.region),
                )
                // Typing a listening card is dictation: what was heard, not another word that means the
                // same. A word that sounds the same was heard right.
                Direction.Listening -> checker.checkHeard(
                    s.typed, entry, s.settings.region, s.soundsLike?.all.orEmpty(),
                    ruledOut = homophones?.of(entry.id)?.bare.orEmpty(),
                )
                Direction.Recognition -> checker.checkEnglish(s.typed, entry)
            }
            val another = when (result.verdict) {
                Verdict.Alternative, Verdict.SameEnglish, Verdict.SameSound, Verdict.Close, Verdict.Wrong -> true
                else -> false
            } && card.direction != Direction.Recognition && entry.type != EntryType.Sentence
            val typedWord = if (another) deck.answers.typedWord(s.typed, entry, s.settings.region) else null
            if (_state.value.card != card || _state.value.revealed) return@launch
            _state.update { it.copy(answer = result, typedWord = typedWord) }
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
        if (practice) return practiceGrade(card, rating)
        busy {
            val (updated, undo) = repo.grade(card, rating, s.settings, nowMillis() - shownAt)
            undoStack.addLast(undo)
            if (undoStack.size > MAX_UNDO) undoStack.removeFirst()
            if (updated.state == CardState.Learning || updated.state == CardState.Relearning) {
                learning += updated
                learning.sortBy { it.due }
            }
            answers += Answered(card, again = rating == Rating.Again)
            _state.update { it.copy(reviewed = it.reviewed + 1) }
            checkGoal()
            showNext()
        }
    }

    /** Grades a practice card in memory only: Again brings it back a few cards later. */
    private fun practiceGrade(card: CardEntity, rating: Rating) {
        if (saving) return
        val again = rating == Rating.Again
        practiceSteps.addLast(PracticeStep(card, again))
        if (practiceSteps.size > MAX_UNDO) practiceSteps.removeFirst()
        answers += Answered(card, again)
        if (again) queue.add(minOf(PRACTICE_AGAIN_GAP, queue.size), card)
        _state.update { it.copy(reviewed = it.reviewed + 1) }
        showNext()
    }

    private fun practiceUndo() {
        val step = practiceSteps.removeLastOrNull() ?: return
        val card = step.card
        takeBack(card)
        if (step.requeued) {
            val i = queue.indexOfFirst { it.entryId == card.entryId && it.direction == card.direction }
            if (i >= 0) queue.removeAt(i)
        }
        _state.value.card?.let { current ->
            if (current.entryId != card.entryId || current.direction != card.direction) queue.addFirst(current)
        }
        show(card)
        _state.update { it.copy(reviewed = (it.reviewed - 1).coerceAtLeast(0)) }
    }

    /** Forgets the last answer to [card], which was undone. */
    private fun takeBack(card: CardEntity) {
        val at = answers.indexOfLast { it.id == card.entryId && it.direction == card.direction }
        if (at >= 0) answers.removeAt(at)
    }

    /** Marked as known, put away, or deleted, a word isn't one to look at again at the end. One marked Not sure is. */
    private fun leaveOut(id: String) {
        answers.removeAll { it.id == id }
    }

    /** What the session was about, for the page it ends or waits on. */
    private fun StudyUiState.withWords(): StudyUiState {
        val met = answers.map { it.id }.filterTo(LinkedHashSet()) { it in newWords }
        val slipped = answers.filter { it.again }.mapTo(LinkedHashSet()) { it.id } - met
        return copy(metWords = met.mapNotNull(entries::get), slippedWords = slipped.mapNotNull(entries::get))
    }

    private fun canUndo() = undoStack.isNotEmpty() || practiceSteps.isNotEmpty()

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

    fun undo() {
        if (saving) return
        if (practice) return practiceUndo()
        if (undoStack.isEmpty()) return
        busy {
            // An answer whose word was changed since, on its page say, stays, and the one before it goes back.
            var undo = undoStack.removeLastOrNull()
            while (undo != null && !repo.undo(undo)) undo = undoStack.removeLastOrNull()
            if (undo == null) {
                _state.update { it.copy(canUndo = canUndo()) }
                // Nothing went back, so the card on screen stays, or the wait for the next one goes on.
                _state.value.card?.let(::watch) ?: showNext()
                return@busy
            }
            takeBack(undo.before)
            learning.removeAll { it.entryId == undo.before.entryId && it.direction == undo.before.direction }
            _state.value.card?.let { current ->
                if (current.entryId != undo.before.entryId || current.direction != undo.before.direction) {
                    pushFront(current)
                }
            }
            show(undo.before)
            _state.update { it.copy(reviewed = (it.reviewed - 1).coerceAtLeast(0)) }
        }
    }

    fun flag(flag: Flag) {
        val card = _state.value.card ?: return
        busy {
            repo.setFlag(card.entryId, flag, _state.value.settings)
            undoStack.clear()
            practiceSteps.removeAll { it.card.entryId == card.entryId }
            queue.removeAll { it.entryId == card.entryId }
            learning.removeAll { it.entryId == card.entryId }
            if (flag != Flag.Shaky) leaveOut(card.entryId)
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

    /** Saves the learner's note on the word shown, the same note its page keeps. A blank note removes it. */
    fun saveNote(text: String) {
        val id = _state.value.entry?.id ?: return
        val kept = text.trim().ifEmpty { null }
        if (kept != null) notes[id] = kept else notes.remove(id)
        _state.update { if (it.entry?.id == id) it.copy(note = kept) else it }
        viewModelScope.launch { deck.saveNote(id, text) }
    }

    private fun pushFront(card: CardEntity) {
        if (card.state == CardState.Learning || card.state == CardState.Relearning) {
            // Kept in due order: a card studied ahead must not hold back one that is already due.
            learning.add(0, card)
            learning.sortBy { it.due }
        } else {
            queue.addFirst(card)
        }
    }

    /**
     * Picks the next card. A card in its learning steps comes back only once its step is over, so
     * the time shown under each rating button is when the card really returns. Until then the rest
     * of the session goes first; if nothing else is left, the screen says when the next card is due,
     * unless the learner chose to go through those cards early ([studyAhead]).
     */
    private fun showNext() {
        waitJob?.cancel()
        watchJob?.cancel()
        val now = nowMillis()
        val next = when {
            learning.firstOrNull()?.let { it.due <= now } == true -> learning.removeAt(0)
            queue.isNotEmpty() -> queue.removeFirst()
            // Going ahead, the card just answered isn't the next one while another is waiting.
            ahead && learning.isNotEmpty() ->
                learning.removeAt(learning.indexOfFirst { (it.entryId to it.direction) != lastShown }.coerceAtLeast(0))
            else -> null
        }
        if (next != null) return show(next)
        val waiting = learning.firstOrNull()
        if (waiting != null) {
            _state.update {
                it.copy(
                    loading = false, finished = false, card = null, entry = null, waitingUntil = waiting.due,
                    canUndo = canUndo(), remaining = learning.size,
                ).withWords()
            }
            waitJob = viewModelScope.launch {
                // A coroutine's delay stops counting while the phone sleeps, so wait in short steps
                // and check the clock, or a phone left locked for ten minutes would wait ten more.
                val until = waiting.due + 500
                while (true) {
                    val left = until - nowMillis()
                    if (left <= 0) break
                    delay(minOf(left, WAIT_STEP_MS))
                }
                if (_state.value.waitingUntil != null) showNext()
            }
            return
        }
        _state.update {
            it.copy(
                loading = false, finished = true, card = null, entry = null, waitingUntil = null,
                canUndo = canUndo(), remaining = 0,
            ).withWords()
        }
    }

    /**
     * Goes through the cards in their learning steps now, without waiting for each step to end, for
     * the rest of the session. Cards that are due, and any added with [more], still come first.
     */
    fun studyAhead() {
        if (saving || _state.value.waitingUntil == null) return
        ahead = true
        showNext()
    }

    private fun show(card: CardEntity) {
        val entry = entries[card.entryId] ?: return showNext()
        waitJob?.cancel()
        val settings = _state.value.settings
        shownAt = nowMillis()
        lastShown = card.entryId to card.direction
        val token = ++cardCounter
        _state.update {
            it.copy(
                loading = false,
                finished = false,
                waitingUntil = null,
                card = card,
                entry = entry,
                note = notes[card.entryId],
                revealed = false,
                typed = "",
                answer = null,
                typedWord = null,
                intervals = if (practice) emptyMap() else repo.preview(card, settings).mapValues { (_, v) -> v.interval },
                remaining = queue.size + learning.size + 1,
                canUndo = canUndo(),
                cardToken = token,
                easier = card.entryId in easierIds && card.state == CardState.New,
                newWord = card.entryId in newWords && card.state == CardState.New,
                soundsLike = if (card.direction == Direction.Listening) soundsLike(entry, settings) else null,
                sameSpelling = card.direction == Direction.Listening && card.entryId in spelledLikeAnother,
            )
        }
        // A listening card is its sound, so it plays whatever the autoplay setting says.
        if (card.direction == Direction.Listening || (card.direction == Direction.Recognition && settings.autoplay == Autoplay.WhenShown)) {
            speak(entry.headwordFor(settings))
        }
        watch(card)
    }

    /** The words [entry] could be taken for by ear: with its article, « un marché », only other nouns. */
    private fun soundsLike(entry: Entry, settings: Settings): SoundsLike? {
        val sounds = homophones?.of(entry.id) ?: return null
        val articleHeard = settings.showArticles && Articles.withArticle(entry, settings.region) != null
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
            combine(repo.observeCards(id), deck.observe(id), deck.observeNote(id)) { c, e, n -> Triple(c, e, n) }
                .collect { (cards, entry, note) -> changed(card, cards, entry, note) }
        }
    }

    private fun changed(watched: CardEntity, cards: List<CardEntity>, entry: Entry?, note: String?) {
        val shown = _state.value.card ?: return
        if (shown.entryId != watched.entryId || shown.direction != watched.direction) return
        val id = shown.entryId
        val latest = cards.firstOrNull { it.direction == shown.direction }
        if (latest != shown) {
            // An undo from before the change would put the old state back.
            undoStack.removeAll { it.before.entryId == id }
        }
        val settings = _state.value.settings
        val flaggedOut = latest != null && latest.flag != shown.flag &&
            (latest.flag == Flag.Mastered || latest.flag == Flag.Shaky || latest.flag == Flag.Ignored)
        // Free practice takes a topic's words whatever their state, mastered ones too.
        val notReviewed = latest != null && latest.flag == Flag.Mastered && !settings.reviewMastered && !practice
        if (latest == null || entry == null || flaggedOut || latest.flag == Flag.Ignored || notReviewed) {
            queue.removeAll { it.entryId == id }
            learning.removeAll { it.entryId == id }
            if (latest == null || entry == null || latest.flag != Flag.Shaky) leaveOut(id)
            showNext()
            return
        }
        // Answered in another session since this one read it, such as a topic's session opened from
        // the word's page: it has had its turn, and comes back here only for a step still to do.
        if (!practice && latest.reps > shown.reps) {
            queue.removeAll { it.entryId == id }
            learning.removeAll { it.entryId == id }
            if (latest.state == CardState.Learning || latest.state == CardState.Relearning) {
                learning += latest
                learning.sortBy { it.due }
            }
            showNext()
            return
        }
        entries[id] = entry
        if (note != null) notes[id] = note else notes.remove(id)
        // The word's other direction may be waiting further on in the session.
        for (i in queue.indices) {
            if (queue[i].entryId == id) cards.firstOrNull { it.direction == queue[i].direction }?.let { queue[i] = it }
        }
        for (i in learning.indices) {
            if (learning[i].entryId == id) cards.firstOrNull { it.direction == learning[i].direction }?.let { learning[i] = it }
        }
        _state.update {
            it.copy(
                card = latest,
                entry = entry,
                note = note,
                answer = if (entry != it.entry) null else it.answer,
                typedWord = if (entry != it.entry) null else it.typedWord,
                intervals = if (latest == shown || practice) it.intervals else repo.preview(latest, settings).mapValues { (_, v) -> v.interval },
                canUndo = canUndo(),
            )
        }
    }

    override fun onCleared() {
        speaker.stop()
    }

    companion object {
        private const val MAX_UNDO = 20
        private const val WAIT_STEP_MS = 2_000L

        /** A save that takes longer than this shows: the rating buttons turn grey. */
        private const val SLOW_SAVE_MILLIS = 500L

        /** A practice card answered Again comes back after this many others, or at the end. */
        private const val PRACTICE_AGAIN_GAP = 3
    }
}

/** One answer of the session: which card it was for, and whether it was Again. */
private class Answered(card: CardEntity, val again: Boolean) {
    val id = card.entryId
    val direction = card.direction
}

/** One answer in free practice, so it can be undone: the card, and whether Again put it back in the queue. */
private data class PracticeStep(val card: CardEntity, val requeued: Boolean)

/** The verdicts shown in green: the answer is right, maybe with a slip in the accents or as another word with the same meaning. */
internal fun Verdict.countsAsRight(): Boolean =
    this == Verdict.Correct || this == Verdict.CorrectWithAccentSlip || this == Verdict.Alternative || this == Verdict.SameEnglish || this == Verdict.SameSound
