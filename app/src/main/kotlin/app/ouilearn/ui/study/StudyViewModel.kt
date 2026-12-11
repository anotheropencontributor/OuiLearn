/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui.study

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.answer.AnswerResult
import app.ouilearn.core.answer.Verdict
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.AnswerMode
import app.ouilearn.data.Autoplay
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.Undo
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.sound.Sound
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
    val intervals: Map<Rating, Duration> = emptyMap(),
    val remaining: Int = 0,
    val reviewed: Int = 0,
    val canUndo: Boolean = false,
    val finished: Boolean = false,
    /** Only learning cards are left and the next one isn't due yet: when it is, in epoch ms. */
    val waitingUntil: Long? = null,
    val celebration: Celebration? = null,
    val cardToken: Long = 0,
) {
    val typing get() = settings.answerMode == AnswerMode.Type
}

data class Celebration(val streak: Int, val record: Boolean)

class StudyViewModel(
    private val container: AppContainer,
    private val topic: String? = null,
    private val mode: app.ouilearn.data.StudyMode = app.ouilearn.data.StudyMode.All,
) : ViewModel() {
    private val repo = container.study
    private val _state = MutableStateFlow(StudyUiState())
    val state: StateFlow<StudyUiState> = _state.asStateFlow()

    private val queue = ArrayDeque<CardEntity>()
    private val learning = mutableListOf<CardEntity>()
    private val entries = mutableMapOf<String, Entry>()
    private val notes = mutableMapOf<String, String>()
    private val undoStack = ArrayDeque<Undo>()
    private var shownAt = 0L
    private var cardCounter = 0L
    private var saving = false
    private var goalPending = false
    private var reviewedBefore = 0
    private var bestBefore = 0
    private var waitJob: Job? = null
    private var watchJob: Job? = null

    init {
        viewModelScope.launch {
            container.deckReady.first { it }
            val today = container.stats.today().first()
            goalPending = !today.streak.goalMetToday
            reviewedBefore = today.reviewedToday
            bestBefore = today.streak.best
            val settings = container.settings.current()
            _state.update { it.copy(settings = settings) }
            val cards = repo.buildQueue(settings, topic, mode)
            entries.putAll(container.deck.getAll(cards.map { it.entryId }.toSet()))
            notes.putAll(container.deck.notesFor(entries.keys))
            cards.filter { it.entryId in entries }.forEach { card ->
                if (card.state == CardState.Learning || card.state == CardState.Relearning) learning += card else queue += card
            }
            learning.sortBy { it.due }
            showNext()
        }
        viewModelScope.launch {
            container.settings.settings.collect { s -> _state.update { it.copy(settings = s) } }
        }
    }

    fun onTyped(text: String) = _state.update { it.copy(typed = text) }

    fun check() {
        val s = _state.value
        // A second tap, or Done on the keyboard with nothing typed, must not check again.
        if (s.revealed || s.typed.isBlank()) return
        val entry = s.entry ?: return
        val card = s.card ?: return
        val checker = AnswerChecker(strictAccents = s.settings.strictAccents)
        viewModelScope.launch {
            val result = if (card.direction == Direction.Production) {
                checker.checkFrench(s.typed, entry, s.settings.region, container.deck.sameMeaning(entry))
            } else {
                checker.checkEnglish(s.typed, entry)
            }
            if (_state.value.card != card || _state.value.revealed) return@launch
            _state.update { it.copy(answer = result) }
            if (result.verdict.countsAsRight()) container.sounds.play(Sound.Correct, s.settings)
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
            speak(entry.termFor(s.settings.region))
        }
    }

    fun grade(rating: Rating) {
        val s = _state.value
        val card = s.card ?: return
        if (!s.revealed) return
        busy {
            val (updated, undo) = repo.grade(card, rating, s.settings, System.currentTimeMillis() - shownAt)
            undoStack.addLast(undo)
            if (undoStack.size > MAX_UNDO) undoStack.removeFirst()
            if (updated.state == CardState.Learning || updated.state == CardState.Relearning) {
                learning += updated
                learning.sortBy { it.due }
            }
            _state.update { it.copy(reviewed = it.reviewed + 1) }
            checkGoal()
            showNext()
        }
    }

    private suspend fun checkGoal() {
        val s = _state.value
        if (!goalPending || reviewedBefore + s.reviewed < s.settings.dailyGoal) return
        val streak = container.stats.today().first().streak
        if (!streak.goalMetToday) return
        goalPending = false
        _state.update { it.copy(celebration = Celebration(streak.current, streak.current > bestBefore && bestBefore > 0)) }
        container.sounds.play(Sound.Goal, s.settings)
    }

    fun dismissCelebration() = _state.update { it.copy(celebration = null) }

    fun undo() {
        if (saving) return
        val undo = undoStack.removeLastOrNull() ?: return
        busy {
            repo.undo(undo)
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
            queue.removeAll { it.entryId == card.entryId }
            learning.removeAll { it.entryId == card.entryId }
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
            try {
                block()
            } finally {
                saving = false
            }
        }
    }

    fun speak(text: String) = container.speaker.speak(text, _state.value.settings)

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
     * of the session goes first; if nothing else is left, the screen says when the next card is due.
     */
    private fun showNext() {
        waitJob?.cancel()
        watchJob?.cancel()
        val now = System.currentTimeMillis()
        val next = when {
            learning.firstOrNull()?.let { it.due <= now } == true -> learning.removeAt(0)
            queue.isNotEmpty() -> queue.removeFirst()
            else -> null
        }
        if (next != null) return show(next)
        val waiting = learning.firstOrNull()
        if (waiting != null) {
            _state.update {
                it.copy(
                    loading = false, finished = false, card = null, entry = null, waitingUntil = waiting.due,
                    canUndo = undoStack.isNotEmpty(), remaining = learning.size,
                )
            }
            waitJob = viewModelScope.launch {
                // A coroutine's delay stops counting while the phone sleeps, so wait in short steps
                // and check the clock, or a phone left locked for ten minutes would wait ten more.
                val until = waiting.due + 500
                while (true) {
                    val left = until - System.currentTimeMillis()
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
                canUndo = undoStack.isNotEmpty(), remaining = 0,
            )
        }
    }

    /** Shows the next learning card now, without waiting for its step to end. */
    fun studyAhead() {
        if (saving || _state.value.waitingUntil == null) return
        waitJob?.cancel()
        learning.removeFirstOrNull()?.let(::show)
    }

    private fun show(card: CardEntity) {
        val entry = entries[card.entryId] ?: return showNext()
        waitJob?.cancel()
        val settings = _state.value.settings
        shownAt = System.currentTimeMillis()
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
                intervals = repo.preview(card, settings).mapValues { (_, v) -> v.interval },
                remaining = queue.size + learning.size + 1,
                canUndo = undoStack.isNotEmpty(),
                cardToken = token,
            )
        }
        if (card.direction == Direction.Recognition && settings.autoplay == Autoplay.WhenShown) {
            speak(entry.termFor(settings.region))
        }
        watch(card)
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
            combine(repo.observeCards(id), container.deck.observe(id), container.deck.observeNote(id)) { c, e, n -> Triple(c, e, n) }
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
        if (latest == null || entry == null || flaggedOut || latest.flag == Flag.Ignored || (latest.flag == Flag.Mastered && !settings.reviewMastered)) {
            queue.removeAll { it.entryId == id }
            learning.removeAll { it.entryId == id }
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
                intervals = if (latest == shown) it.intervals else repo.preview(latest, settings).mapValues { (_, v) -> v.interval },
                canUndo = undoStack.isNotEmpty(),
            )
        }
    }

    override fun onCleared() {
        container.speaker.stop()
    }

    companion object {
        private const val MAX_UNDO = 20
        private const val WAIT_STEP_MS = 2_000L
    }
}

/** The verdicts shown in green: the answer is right, maybe with a slip in the accents or as another word with the same meaning. */
internal fun Verdict.countsAsRight(): Boolean =
    this == Verdict.Correct || this == Verdict.CorrectWithAccentSlip || this == Verdict.Alternative
