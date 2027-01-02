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

package app.ouilearn.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.placement.CheckWord
import app.ouilearn.core.placement.FirstWords
import app.ouilearn.core.placement.VocabularyCheck
import app.ouilearn.core.srs.Rating
import app.ouilearn.data.Autoplay
import app.ouilearn.data.DataServices
import app.ouilearn.data.Settings
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.ui.components.headwordFor
import app.ouilearn.ui.components.listedFor
import app.ouilearn.ui.platform.AnswerClock
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.nowMillis
import kotlin.random.Random
import kotlin.time.Duration
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How many cards a day. */
internal enum class Pace(val newPerDay: Int, val goal: Int) { Light(8, 15), Steady(15, 25), Intense(30, 50) }

/**
 * What setup saves, all at once: when the first word is answered, or on **Skip**, which keeps what was
 * chosen by then. The pace and the reminder start here and are changed on the page after the word.
 * Someone [returning] knows the app, and isn't shown the tour.
 */
internal fun Settings.setUp(level: Level, region: Region, returning: Boolean = false): Settings = copy(
    onboarded = true,
    tutorialSeen = tutorialSeen || returning,
    startLevel = level,
    region = region,
    newPerDay = Pace.Steady.newPerDay,
    dailyGoal = Pace.Steady.goal,
    remindersEnabled = false,
)

/** The card of setup, as studying would show it: [intervals] is what each answer leads to. */
internal data class FirstWord(val entry: Entry, val card: CardEntity, val settings: Settings, val intervals: Map<Rating, Duration>)

/** A word of the level check, as its card writes it. */
internal data class WordToKnow(val word: CheckWord, val shown: String)

internal class SetupViewModel(private val data: DataServices, private val speaker: Speaker, private val clock: AnswerClock) : ViewModel() {
    private val _word = MutableStateFlow<FirstWord?>(null)

    /** The word to learn; null while the cards are being put in place. */
    val word: StateFlow<FirstWord?> = _word.asStateFlow()

    private val _none = MutableStateFlow(false)

    /** There is no card to show, which leaves only going on without it. */
    val none: StateFlow<Boolean> = _none.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _progress = MutableStateFlow<Boolean?>(null)

    /** Whether there is progress here from before, as when only the settings were lost. Null until that is known. */
    val progress: StateFlow<Boolean?> = _progress.asStateFlow()

    init {
        viewModelScope.launch { _progress.value = data.backups.hasProgressSoFar() }
    }

    private var finding: Job? = null
    private var foundFor: Pair<Level, Region>? = null

    /** Gets the card of the first word at [level], while the learner is still choosing one. */
    fun find(level: Level, region: Region) {
        if (foundFor == level to region) return
        foundFor = level to region
        finding?.cancel()
        _word.value = null
        _none.value = false
        // The same word in the other French is read again, in its voice.
        heard = null
        finding = viewModelScope.launch {
            data.deckReady.first { it }
            val settings = data.settings.current().setUp(level, region)
            val card = data.study.cards(FirstWords.id(level)).firstOrNull { it.direction == Direction.Recognition }
            val entry = card?.let { data.deck.get(it.entryId) }
            if (card == null || entry == null) {
                _none.value = true
                return@launch
            }
            _word.value = FirstWord(entry, card, settings, data.study.preview(card, settings).mapValues { it.value.interval })
            // The forms shown with the answer come from a large file, and the line would push the example down.
            data.deck.answers.inflection(entry)
        }
    }

    private var heard: String? = null

    /** Reads the first word aloud as its card is shown, unless the learner has listened to it already. */
    fun sayWord() {
        val (entry, _, settings) = _word.value ?: return
        if (settings.autoplay == Autoplay.WhenShown && heard != entry.id) speak(entry.headwordFor(settings))
    }

    fun speak(text: String) {
        val first = _word.value
        heard = first?.entry?.id
        speaker.speak(text, first?.settings ?: Settings())
    }

    /** Saves the choices of someone whose progress is here already, who has no first word to answer. */
    fun save(level: Level, region: Region, onSaved: () -> Unit) {
        if (_saving.value) return
        _saving.value = true
        viewModelScope.launch {
            try {
                withContext(NonCancellable) { data.settings.update { it.setUp(level, region, returning = true) } }
                onSaved()
            } finally {
                _saving.value = false
            }
        }
    }

    private var answered = false

    /**
     * Saves the choices, and then the answer as the word's first review. It does so once: the card can still
     * be tapped while the next page slides in.
     */
    fun answer(rating: Rating, shownAt: Long, onSaved: (term: String, back: Duration) -> Unit) {
        val first = _word.value ?: return
        if (_saving.value || answered) return
        _saving.value = true
        viewModelScope.launch {
            try {
                withContext(NonCancellable) {
                    data.settings.update { it.setUp(first.settings.startLevel, first.settings.region) }
                    val now = nowMillis()
                    data.study.grade(first.card, rating, first.settings, durationMs = clock.now() - shownAt, now = now)
                }
                answered = true
                onSaved(first.entry.term, first.intervals.getValue(rating))
            } finally {
                _saving.value = false
            }
        }
    }

    private val _check = MutableStateFlow<List<List<WordToKnow>>>(emptyList())

    /** The pages of the level check, once they are read. */
    val check: StateFlow<List<List<WordToKnow>>> = _check.asStateFlow()

    private var checking: Job? = null
    private var checkingFor: Pair<Int, Region>? = null

    /** Picks the words of a check. The same [seed] gives the same words, so they stay when the app comes back to them. */
    fun startCheck(seed: Int, region: Region) {
        if (checkingFor == seed to region) return
        checkingFor = seed to region
        checking?.cancel()
        _check.value = emptyList()
        checking = viewModelScope.launch {
            val pages = VocabularyCheck.pages(data.content.vocabularyCheck(), Random(seed))
            // A noun has its article, as on its card. The words come before the cards on a first start, and then do without.
            val entries = if (data.deckReady.value) data.deck.getAll(pages.flatten().map { it.id }) else emptyMap()
            val settings = data.settings.current().copy(region = region)
            _check.value = pages.map { page -> page.map { WordToKnow(it, entries[it.id]?.listedFor(settings) ?: it.term) } }
        }
    }

    override fun onCleared() = speaker.stop()
}
