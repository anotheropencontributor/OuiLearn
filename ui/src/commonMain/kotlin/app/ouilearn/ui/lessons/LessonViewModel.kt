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

package app.ouilearn.ui.lessons

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Situation
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.Exercise
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.LessonRecord
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.practice.Round
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.LessonProgress
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.ui.components.WordTools
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.platform.Sounds
import app.ouilearn.ui.platform.Speaker
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class LessonStage { Learn, Practise, Finished }

/** A word the lesson uses, as the learner's region writes it. */
data class LessonWord(val id: String, val term: String, val started: Boolean, val known: Boolean, val touched: Boolean)

data class LessonUi(
    val lesson: Lesson? = null,
    val settings: Settings = Settings(),
    val stage: LessonStage = LessonStage.Learn,
    val exercises: List<Exercise> = emptyList(),
    val round: Round = Round(0),
    val roundId: Int = 0,
    /** Picked anew for each round, so a lesson's answers aren't in the same places on every visit. */
    val roundSeed: Int = 0,
    val streak: Int = 0,
    val record: LessonRecord? = null,
    /** Done by a run or marked done by hand. */
    val done: Boolean = false,
    val newBest: Boolean = false,
    val words: List<LessonWord> = emptyList(),
    val wordsAdded: Boolean = false,
    /** How many of the lesson's sentences the passing run just added to the new cards. */
    val sentencesAdded: Int = 0,
    /** The line of the dialogue being read aloud by "Play the conversation", or null. */
    val playingLine: Int? = null,
    val next: Lesson? = null,
    val situations: List<Situation> = emptyList(),
    val mistakes: List<Mistake> = emptyList(),
    val readings: List<ReadingText> = emptyList(),
    /** The lessons this one builds on. */
    val before: List<Lesson> = emptyList(),
    /** The topics the lesson's "Practise it" links open. */
    val topics: List<Topic> = emptyList(),
) {
    val exercise: Exercise? get() = round.current?.let(exercises::get)

    /** The exercises answered wrong the first time, in the order they were asked. */
    val missed: List<Exercise> get() = round.missed.map(exercises::get)
    val score: LessonScore get() = LessonScore(round.right, round.size)

    /** Words never studied, flagged or queued: the ones **Add to my cards** would add. */
    val newWords: List<LessonWord> get() = words.filter { !it.touched }
}

class LessonViewModel(
    private val activityProgress: ActivityProgress,
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val lessonProgress: LessonProgress,
    private val appScope: CoroutineScope,
    private val settingsRepo: SettingsRepository,
    private val sounds: Sounds,
    private val speaker: Speaker,
    private val study: StudyRepository,
    private val id: String,
) : ViewModel() {
    private val _state = MutableStateFlow(LessonUi())
    val state: StateFlow<LessonUi> = _state.asStateFlow()
    private var library: List<Lesson> = emptyList()
    /** Of every lesson's words, the ones the learner has started: what to suggest after this lesson depends on them. */
    private var startedWords: Set<String> = emptySet()
    val words = WordTools(deck, deckReady, settingsRepo, speaker, study, viewModelScope) { added ->
        _state.update { s -> s.copy(words = s.words.map { if (it.id == added) it.copy(touched = true) else it }) }
    }

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { s -> _state.update { it.copy(settings = s) } }
        }
        viewModelScope.launch {
            combine(lessonProgress.records, lessonProgress.marks) { r, m -> r to m }.collect { (r, m) ->
                _state.update { it.copy(record = r[id], done = id in LessonProgress.done(r, m)) }
            }
        }
        viewModelScope.launch {
            library = content.lessons().lessons
            val lesson = library.firstOrNull { it.id == id } ?: return@launch
            _state.update { it.copy(lesson = lesson) }
            loadLinks(lesson)
            loadWords(lesson)
        }
    }

    private suspend fun loadLinks(lesson: Lesson) {
        val situations = content.situations().filter { it.id in lesson.situations }
        val mistakes = content.mistakes().mistakes.filter { it.id in lesson.mistakes }
        val readings = content.reading().texts.filter { lesson.id in it.lessons }
        val topics = content.topics().filter { it.id in lesson.practice.topics }
        val before = library.filter { it.id in lesson.after }
        _state.update { it.copy(situations = situations, mistakes = mistakes, readings = readings, topics = topics, before = before) }
    }

    private suspend fun loadWords(lesson: Lesson) {
        deckReady.first { it }
        val region = settingsRepo.current().region
        val entries = deck.getAll(lesson.words)
        startedWords = deck.startedAmong(library.flatMapTo(HashSet()) { it.words })
        val known = deck.knownAmong(lesson.words)
        val touched = study.touchedAmong(lesson.words)
        val words = lesson.words.mapNotNull { wid ->
            entries[wid]?.let { LessonWord(wid, it.shownTerm(region), wid in startedWords, wid in known, wid in touched) }
        }
        _state.update { it.copy(words = words) }
    }

    fun start(more: Boolean) {
        val lesson = _state.value.lesson ?: return
        if (conversation?.isActive == true) {
            conversation?.cancel()
            speaker.stop()
        }
        val exercises = Lessons.round(lesson, more, Random.Default)
        _state.update {
            it.copy(
                stage = LessonStage.Practise, exercises = exercises, round = Round(exercises.size, Round.AT_THE_END),
                roundId = it.roundId + 1, roundSeed = Random.nextInt(), streak = 0, newBest = false,
            )
        }
    }

    /** The learner says a typed answer marked wrong was right after all: it counts, the streak stays broken. */
    fun overruled() {
        _state.update { it.copy(round = it.round.overrule()) }
    }

    /** A miss is asked once more at the end of the round; only first tries count towards the score. */
    fun answered(correct: Boolean) {
        _state.update {
            it.copy(round = it.round.answer(correct), streak = if (correct) it.streak + 1 else 0)
        }
        if (correct) sounds.play(Sound.Correct, _state.value.settings)
    }

    fun next(fromIndex: Int) {
        val s = _state.value
        if (s.stage != LessonStage.Practise || s.round.index != fromIndex) return
        if (!s.round.isLast) {
            _state.update { it.copy(round = it.round.next()) }
            return
        }
        val lesson = s.lesson ?: return
        val newBest = lessonProgress.record(lesson.id, s.score)
        activityProgress.recordLesson()
        val done = LessonProgress.done(lessonProgress.records.value, lessonProgress.marks.value)
        val next = Lessons.follow(library, lesson, s.settings.startLevel, done) { l ->
            if (l.words.isEmpty()) 0f else l.words.count { it in startedWords }.toFloat() / l.words.size
        }
        _state.update { it.copy(stage = LessonStage.Finished, newBest = newBest, next = next, sentencesAdded = 0) }
        sounds.play(Sound.Done, s.settings)
        viewModelScope.launch { loadWords(lesson) }
        if (s.settings.lessonCards && s.score.stars >= Lessons.DONE_STARS) {
            appScope.launch {
                val added = study.addLessonSentences(listOf(lesson.id))
                _state.update { it.copy(sentencesAdded = added) }
            }
        }
    }

    fun review() = _state.update { it.copy(stage = LessonStage.Learn) }

    private var conversation: Job? = null

    /** Reads the dialogue aloud line by line, or stops it if it is already playing. */
    fun playConversation() {
        val lines = _state.value.lesson?.dialogue.orEmpty()
        if (conversation?.isActive == true) {
            conversation?.cancel()
            speaker.stop()
            return
        }
        conversation = viewModelScope.launch {
            try {
                for ((i, line) in lines.withIndex()) {
                    _state.update { it.copy(playingLine = i) }
                    speaker.speak(line.fr, _state.value.settings)
                    // Without a voice nothing starts: stop rather than run through the lines silently.
                    withTimeoutOrNull(SPEECH_START_MS) { speaker.speaking.first { it != null } } ?: break
                    speaker.speaking.first { it == null }
                    delay(LINE_PAUSE_MS)
                }
            } finally {
                _state.update { it.copy(playingLine = null) }
            }
        }
    }

    /** Words get studied on their own pages between visits, so which ones are known is read again on return. */
    fun refreshWords() {
        val lesson = _state.value.lesson ?: return
        viewModelScope.launch { loadWords(lesson) }
    }

    fun mark(done: Boolean) = lessonProgress.mark(id, done)

    private var addingWords = false

    /** Moves the lesson's unstudied words to the front of the new cards, like "learn it" when sorting. */
    fun learnWords() {
        val ids = _state.value.newWords.map { it.id }
        if (addingWords || ids.isEmpty()) return
        addingWords = true
        appScope.launch {
            try {
                study.prioritiseAll(ids)
                _state.update { s -> s.copy(wordsAdded = true, words = s.words.map { if (it.id in ids) it.copy(touched = true) else it }) }
            } finally {
                addingWords = false
            }
        }
    }

    fun speak(text: String) = speaker.speak(text, _state.value.settings)

    override fun onCleared() {
        speaker.stop()
    }
}

private const val SPEECH_START_MS = 3_000L
private const val LINE_PAUSE_MS = 400L
