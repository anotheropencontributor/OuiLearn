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
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.LessonLine
import app.ouilearn.core.lessons.LessonRecord
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.NextStep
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
import app.ouilearn.ui.platform.SpeechEnd
import app.ouilearn.ui.study.Finished
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LessonStage { Learn, Practise, Finished }

/** A word the lesson uses, as its card shows it. */
data class LessonWord(val id: String, val term: String, val started: Boolean, val known: Boolean, val touched: Boolean)

data class LessonUi(
    val lesson: Lesson? = null,
    val settings: Settings = Settings(),
    val stage: LessonStage = LessonStage.Learn,
    val exercises: List<Exercise> = emptyList(),
    val round: Round = Round(0),
    /** Whether [round] was left for the lesson's text before its end, and waits there. */
    val waits: Boolean = false,
    /** How the round of the lesson went, while the learner goes over what they missed in it. Null in the lesson's own rounds. */
    val whole: LessonScore? = null,
    val roundId: Int = 0,
    /** Picked anew for each round, so a lesson's answers aren't in the same places on every visit. */
    val roundSeed: Int = 0,
    val streak: Int = 0,
    val record: LessonRecord? = null,
    /** Done by a run or marked done by hand. */
    val done: Boolean = false,
    val newBest: Boolean = false,
    /** The points the round just finished added. A lesson counts its best round, so another one adds only what it is better by. */
    val earned: Int = 0,
    val words: List<LessonWord> = emptyList(),
    /** Whether the page has [words], or no longer waits for them. A lesson may have none. */
    val wordsRead: Boolean = false,
    val wordsAdded: Boolean = false,
    /** The lesson's sentences the passing run just added to the new cards. */
    val joined: List<LessonLine> = emptyList(),
    /** What was answered at first to each exercise of [Round.missed], or null where the learner asked for the answer. */
    val given: Map<Int, String?> = emptyMap(),
    /** The line of the dialogue being read aloud by "Play the conversation", or null. */
    val playingLine: Int? = null,
    val next: Lesson? = null,
    /** The name of the grammar point [next] is about, in the interface's language. */
    val nextPoint: GrammarPoint? = null,
    /** The grammar point the lesson teaches, if it teaches one. */
    val point: GrammarPoint? = null,
    val situations: List<Situation> = emptyList(),
    val mistakes: List<Mistake> = emptyList(),
    val readings: List<ReadingText> = emptyList(),
    /** The lessons this one builds on. */
    val before: List<Lesson> = emptyList(),
    /** Whether the learner is at their first lessons, see [NextStep.beginning]. Set with [next]. */
    val beginning: Boolean = false,
    /** The topics the lesson's words belong to. */
    val topics: List<Topic> = emptyList(),
) {
    val exercise: Exercise? get() = round.current?.let(exercises::get)

    val score: LessonScore get() = LessonScore(round.right, round.size)

    /** What the lesson's end goes by: going over what was missed doesn't change how the lesson went. */
    val result: LessonScore get() = whole ?: score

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

    /** The voice as the words of the page ask for it. */
    private val wordSpeaker = object : Speaker by speaker {
        override fun say(text: String, settings: Settings) {
            conversation?.cancel()
            speaker.say(text, settings)
        }
    }
    val words = WordTools(deck, deckReady, settingsRepo, wordSpeaker, study, viewModelScope) { added ->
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
            val point = content.grammarPoints().of(id)
            _state.update { it.copy(lesson = lesson, point = point) }
            kept?.let(::goOn)
            // The first start and an update put the word list in place, which takes a while. The questions don't need it.
            launch {
                delay(WAIT_FOR_WORDS_MS)
                _state.update { it.copy(wordsRead = true) }
            }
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
        val entries = deck.getAll(lesson.words)
        startedWords = deck.startedAmong(library.flatMapTo(HashSet()) { it.words })
        val known = deck.knownAmong(lesson.words)
        val touched = study.touchedAmong(lesson.words)
        val words = lesson.words.mapNotNull { wid ->
            entries[wid]?.let { LessonWord(wid, it.shownTerm(), wid in startedWords, wid in known, wid in touched) }
        }
        _state.update { it.copy(words = words, wordsRead = true) }
        // A page brought back after Android closed the app has no next lesson yet.
        if (_state.value.let { it.stage == LessonStage.Finished && it.next == null }) suggestNext(lesson)
    }

    fun start(more: Boolean) {
        val lesson = _state.value.lesson ?: return
        stopConversation()
        val seed = Random.nextInt()
        this.more = more
        only = emptyList()
        ask(Lessons.round(lesson, more, Random(seed)), seed, whole = null)
    }

    /** Asks what the round just finished got wrong. The lesson keeps the result it has. */
    fun practiseMissed() {
        val s = _state.value
        val missed = s.round.missed
        if (s.stage != LessonStage.Finished || missed.isEmpty()) return
        only = if (only.isEmpty()) missed else missed.map(only::get)
        ask(missed.map(s.exercises::get), s.roundSeed, whole = s.result)
    }

    private fun ask(exercises: List<Exercise>, seed: Int, whole: LessonScore?) {
        answeredAt = -1
        _state.update {
            it.copy(
                stage = LessonStage.Practise, exercises = exercises, round = Round(exercises.size, Round.AT_THE_END), waits = false, whole = whole,
                roundId = it.roundId + 1, roundSeed = seed, streak = 0, newBest = false, earned = 0, given = emptyMap(), joined = emptyList(),
            )
        }
    }

    private var more = false
    /** The places in the lesson's round of the questions asked, when they are those missed in it. */
    private var only: List<Int> = emptyList()
    /** The place in the round of the last answer, so one question can't be answered twice after a restore. */
    private var answeredAt = -1
    /** A round Android put away with the app, until the lesson is loaded. */
    private var kept: List<String>? = null

    /** The round as text, for [restore] once Android has closed the app. Empty without one. */
    fun saved(): List<String> {
        kept?.let { return it }
        val s = _state.value
        if (s.stage == LessonStage.Learn && !s.waits) return emptyList()
        val r = s.round
        return listOf(
            listOf(s.stage.name, s.roundSeed, more, s.roundId, s.streak, s.newBest, r.index, r.right, answeredAt, s.earned).joinToString(","),
            r.order.joinToString(","),
            r.missed.joinToString(","),
            r.putRight.joinToString(","),
            s.given.entries.joinToString("\n") { (at, text) -> if (text == null) "$at" else "$at=" + text.lines().joinToString(" ") },
            s.joined.joinToString("\n") { it.fr + "\t" + it.en },
            only.joinToString(","),
            s.whole?.let { "${it.correct},${it.total}" }.orEmpty(),
        )
    }

    fun restore(saved: List<String>) {
        if (saved.size != SAVED_PARTS || _state.value.stage != LessonStage.Learn) return
        if (_state.value.lesson == null) kept = saved else goOn(saved)
    }

    private fun goOn(saved: List<String>) {
        kept = null
        val lesson = _state.value.lesson ?: return
        val state = saved[0].split(',')
        fun int(at: Int) = state.getOrNull(at)?.toIntOrNull() ?: 0
        fun numbers(text: String) = text.split(',').mapNotNull { it.toIntOrNull() }
        more = state.getOrNull(2).toBoolean()
        val all = Lessons.round(lesson, more, Random(int(1)))
        only = numbers(saved[6])
        val exercises = if (only.isEmpty()) all else only.mapNotNull(all::getOrNull)
        val order = numbers(saved[1])
        // An update may have changed the lesson, and then the round is another one.
        if (order.isEmpty() || order.toSet().size != exercises.size || order.max() >= exercises.size) return
        answeredAt = int(8)
        _state.update { s ->
            s.copy(
                stage = LessonStage.valueOf(state[0]), waits = state[0] == LessonStage.Learn.name, exercises = exercises, roundSeed = int(1), roundId = int(3), streak = int(4),
                newBest = state.getOrNull(5).toBoolean(),
                earned = int(9),
                round = Round(exercises.size, Round.AT_THE_END, order, int(6), int(7), numbers(saved[2]), numbers(saved[3])),
                whole = numbers(saved[7]).takeIf { it.size == 2 }?.let { (correct, total) -> LessonScore(correct, total) },
                given = saved[4].lines().filter { it.isNotEmpty() }.associate { line -> line.substringBefore('=').toInt() to if ('=' in line) line.substringAfter('=') else null },
                joined = saved[5].lines().filter { '\t' in it }.map { LessonLine(it.substringBefore('\t'), it.substringAfter('\t')) },
            )
        }
    }

    /** The learner says a typed answer marked wrong was right after all: it counts, the streak stays broken. */
    fun overruled() {
        _state.update { it.copy(round = it.round.overrule()) }
    }

    /**
     * A miss is asked once more at the end of the round; only first tries count towards the score.
     * [given] is what was answered, or null when the learner asked for the answer.
     */
    fun answered(correct: Boolean, given: String?) {
        val at = _state.value.round.index
        if (answeredAt == at) return
        answeredAt = at
        _state.update {
            val question = it.round.current
            it.copy(
                round = it.round.answer(correct),
                streak = if (correct) it.streak + 1 else 0,
                given = if (correct || question == null || it.round.isRepeat) it.given else it.given + (question to given),
            )
        }
        if (correct) sounds.play(Sound.Correct, _state.value.settings)
    }

    fun next(fromIndex: Int) {
        val s = _state.value
        if (s.stage != LessonStage.Practise || s.round.index != fromIndex || answeredAt != fromIndex) return
        if (!s.round.isLast) {
            _state.update { it.copy(round = it.round.next()) }
            return
        }
        val lesson = s.lesson ?: return
        if (s.whole != null) {
            _state.update { it.copy(stage = LessonStage.Finished) }
            suggestNext(lesson)
            sounds.play(Sound.Done, s.settings)
            return
        }
        val before = lessonProgress.records.value[lesson.id]?.points ?: 0
        val newBest = lessonProgress.record(lesson.id, s.score)
        val earned = (lessonProgress.records.value[lesson.id]?.points ?: 0) - before
        activityProgress.recordLesson()
        _state.update { it.copy(stage = LessonStage.Finished, newBest = newBest, earned = earned, joined = emptyList()) }
        suggestNext(lesson)
        sounds.play(Sound.Done, s.settings)
        viewModelScope.launch { loadWords(lesson) }
        if (s.settings.lessonCards && s.score.stars >= Lessons.DONE_STARS) {
            appScope.launch {
                val ids = study.joinLessonSentences(lesson.id)
                val entries = deck.getAll(ids)
                val joined = ids.mapNotNull(entries::get).map { LessonLine(it.term, it.en.firstOrNull().orEmpty()) }
                _state.update { it.copy(joined = joined) }
            }
        }
    }

    /** The lesson to do after [lesson], for its end page. */
    private fun suggestNext(lesson: Lesson) {
        val done = LessonProgress.done(lessonProgress.records.value, lessonProgress.marks.value)
        val next = Lessons.follow(library, lesson, _state.value.settings.startLevel, done) { l ->
            if (l.words.isEmpty()) 0f else l.words.count { it in startedWords }.toFloat() / l.words.size
        }
        val beginning = NextStep.beginning(_state.value.settings.startLevel, done.size + activityProgress.totals.value.readingsDone.size)
        _state.update { it.copy(next = next, nextPoint = null, beginning = beginning) }
        if (next != null) viewModelScope.launch {
            val point = content.grammarPoints().of(next.id)
            _state.update { if (it.next == next) it.copy(nextPoint = point) else it }
        }
    }

    /** Opens the lesson's text. A round with an answer in it that isn't at its end waits for [resume]. */
    fun review() = _state.update {
        val waits = it.stage == LessonStage.Practise && answeredAt >= 0
        it.copy(stage = LessonStage.Learn, waits = waits, round = if (waits && answeredAt == it.round.index && !it.round.isLast) it.round.next() else it.round)
    }

    /** Goes on with the round that waits. */
    fun resume() {
        if (!_state.value.waits) return
        stopConversation()
        _state.update { it.copy(stage = LessonStage.Practise, waits = false) }
        // The last question was answered already.
        next(_state.value.round.index)
    }

    private var conversation: Job? = null

    /** How the conversation ended, each time it did. */
    val conversationEnds = Channel<SpeechEnd>(Channel.CONFLATED)

    /** Reads the dialogue aloud line by line, or stops it if it is already playing. */
    fun playConversation() {
        val lines = _state.value.lesson?.dialogue.orEmpty()
        if (stopConversation()) return
        conversation = viewModelScope.launch {
            try {
                // As one text, which a call or headphones pulled out bring to an end.
                val end = speaker.read(lines.map { Speaker.speakable(it.fr) }, _state.value.settings) { i -> _state.update { it.copy(playingLine = i) } }
                conversationEnds.send(end)
            } finally {
                _state.update { it.copy(playingLine = null) }
            }
        }
    }

    /** Stops the conversation, and says whether it was playing. */
    fun stopConversation(): Boolean {
        val playing = conversation?.takeIf { it.isActive } ?: return false
        playing.cancel()
        speaker.stop()
        return true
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

    /** Reads [text], in place of the rest of the conversation if that is playing. */
    fun speak(text: String) {
        conversation?.cancel()
        speaker.speak(text, _state.value.settings)
    }

    override fun onCleared() {
        speaker.stop()
    }
}

/** How many texts [LessonViewModel.saved] writes. */
private const val SAVED_PARTS = 8

/** How long a lesson's page waits for its words before it shows the rest without them. */
private const val WAIT_FOR_WORDS_MS = 2_000L
