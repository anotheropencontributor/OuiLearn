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

package app.ouilearn.ui.lessons

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Situation
import app.ouilearn.core.lessons.Exercise
import app.ouilearn.core.lessons.ExerciseType
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.LessonLine
import app.ouilearn.core.lessons.LessonRecord
import app.ouilearn.core.lessons.LessonScore
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.text.MarkWord
import app.ouilearn.data.Autoplay
import app.ouilearn.data.Settings
import app.ouilearn.sound.Sound
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.Confetti
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.MarkedText
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.WordMarks
import app.ouilearn.ui.components.WordSheetHost
import app.ouilearn.ui.components.WordTools
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.animSpring
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LessonStage { Learn, Practise, Finished }

/** A word the lesson uses, as the learner's region writes it. */
data class LessonWord(val id: String, val term: String, val known: Boolean, val touched: Boolean)

data class LessonUi(
    val lesson: Lesson? = null,
    val settings: Settings = Settings(),
    val stage: LessonStage = LessonStage.Learn,
    val round: List<Exercise> = emptyList(),
    val roundId: Int = 0,
    val index: Int = 0,
    val correct: Int = 0,
    val streak: Int = 0,
    val record: LessonRecord? = null,
    val newBest: Boolean = false,
    val words: List<LessonWord> = emptyList(),
    val wordsAdded: Boolean = false,
    val next: Lesson? = null,
    val situations: List<Situation> = emptyList(),
    val mistakes: List<Mistake> = emptyList(),
    val readings: List<ReadingText> = emptyList(),
) {
    /** Words never studied, flagged or queued: the ones "add to my new cards" would add. */
    val newWords: List<LessonWord> get() = words.filter { !it.touched }
}

class LessonViewModel(private val container: AppContainer, private val id: String) : ViewModel() {
    private val _state = MutableStateFlow(LessonUi())
    val state: StateFlow<LessonUi> = _state.asStateFlow()
    private var library: List<Lesson> = emptyList()
    val words = WordTools(container, viewModelScope) { added ->
        _state.update { s -> s.copy(words = s.words.map { if (it.id == added) it.copy(touched = true) else it }) }
    }

    init {
        viewModelScope.launch {
            container.settings.settings.collect { s -> _state.update { it.copy(settings = s) } }
        }
        viewModelScope.launch {
            container.lessonProgress.records.collect { r -> _state.update { it.copy(record = r[id]) } }
        }
        viewModelScope.launch {
            library = container.deck.lessons().lessons
            val lesson = library.firstOrNull { it.id == id } ?: return@launch
            _state.update { it.copy(lesson = lesson) }
            loadLinks(lesson)
            loadWords(lesson)
        }
    }

    private suspend fun loadLinks(lesson: Lesson) {
        val situations = container.deck.situations().filter { it.id in lesson.situations }
        val mistakes = container.deck.mistakes().mistakes.filter { it.id in lesson.mistakes }
        val readings = container.deck.reading().texts.filter { lesson.id in it.lessons }
        _state.update { it.copy(situations = situations, mistakes = mistakes, readings = readings) }
    }

    private suspend fun loadWords(lesson: Lesson) {
        container.deckReady.first { it }
        val region = container.settings.current().region
        val entries = container.deck.getAll(lesson.words)
        val known = container.deck.knownAmong(lesson.words)
        val touched = container.database.cards().touchedAmong(lesson.words).toSet()
        val words = lesson.words.mapNotNull { wid ->
            entries[wid]?.let { LessonWord(wid, it.termFor(region), wid in known, wid in touched) }
        }
        _state.update { it.copy(words = words) }
    }

    fun start(more: Boolean) {
        val lesson = _state.value.lesson ?: return
        val round = Lessons.round(lesson, more, Random(System.nanoTime()))
        _state.update {
            it.copy(stage = LessonStage.Practise, round = round, roundId = it.roundId + 1, index = 0, correct = 0, streak = 0, newBest = false)
        }
    }

    fun answered(correct: Boolean) {
        _state.update { if (correct) it.copy(correct = it.correct + 1, streak = it.streak + 1) else it.copy(streak = 0) }
        if (correct) container.sounds.play(Sound.Correct, _state.value.settings)
    }

    fun next(fromIndex: Int) {
        val s = _state.value
        if (s.stage != LessonStage.Practise || s.index != fromIndex) return
        if (s.index + 1 < s.round.size) {
            _state.update { it.copy(index = it.index + 1) }
            return
        }
        val lesson = s.lesson ?: return
        val newBest = container.lessonProgress.record(lesson.id, LessonScore(s.correct, s.round.size))
        val records = container.lessonProgress.records.value
        val next = Lessons.next(library, lesson.id, records)
        _state.update { it.copy(stage = LessonStage.Finished, newBest = newBest, next = next) }
        container.sounds.play(Sound.Done, s.settings)
        viewModelScope.launch { loadWords(lesson) }
    }

    fun review() = _state.update { it.copy(stage = LessonStage.Learn) }

    private var addingWords = false

    /** Moves the lesson's unstudied words to the front of the new cards, like "learn it" when sorting. */
    fun learnWords() {
        val ids = _state.value.newWords.map { it.id }
        if (addingWords || ids.isEmpty()) return
        addingWords = true
        container.scope.launch {
            try {
                ids.forEach { container.study.prioritise(it) }
                _state.update { s -> s.copy(wordsAdded = true, words = s.words.map { if (it.id in ids) it.copy(touched = true) else it }) }
            } finally {
                addingWords = false
            }
        }
    }

    fun speak(text: String) = container.speaker.speak(text, _state.value.settings)

    override fun onCleared() {
        container.speaker.stop()
    }
}

@Composable
fun LessonScreen(
    id: String,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit = {},
    onOpenEntry: (String) -> Unit = {},
    onMakeOwn: (String) -> Unit = {},
) {
    val vm = appViewModel(key = "lesson-$id") { LessonViewModel(it, id) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val marks by vm.words.marks.collectAsStateWithLifecycle()
    val sheet by vm.words.sheet.collectAsStateWithLifecycle()
    val lesson = ui.lesson
    val french = frenchUi()

    WordSheetHost(vm.words, sheet, onOpenEntry = onOpenEntry, onMakeOwn = onMakeOwn)
    // Swiping right leaves the lesson while reading it or once it is finished, and swiping left on
    // the last page opens the next lesson. During the exercises only "next question" is a swipe,
    // so a stray swipe never throws away a round.
    val swipes = Modifier.sideSwipe(
        accepts = { way ->
            when (ui.stage) {
                LessonStage.Learn -> way == Swipe.Previous
                LessonStage.Practise -> false
                LessonStage.Finished -> way == Swipe.Previous || ui.next != null
            }
        },
    ) { way ->
        if (way == Swipe.Previous) onBack() else ui.next?.let { onOpenLesson(it.id) }
    }
    val handleBack: () -> Unit = {
        if (ui.stage == LessonStage.Practise) vm.review() else onBack()
    }
    val lifecycleState by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
    androidx.activity.compose.BackHandler(enabled = resumed && ui.stage == LessonStage.Practise) { vm.review() }
    Scaffold(
        modifier = swipes,
        topBar = { BackBar(lesson?.title(french).orEmpty(), handleBack) { InfoButton(FeatureInfo.Lessons) } },
    ) { padding ->
        if (lesson == null) return@Scaffold
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (ui.stage) {
                LessonStage.Learn -> LearnPage(
                    lesson, ui, french, vm::speak, onStart = vm::start, onLearnWords = vm::learnWords,
                    marks = marks, onWord = vm.words::open, onWordChip = vm.words::openEntry, onOpenLink = onOpenLink,
                )
                LessonStage.Practise -> PractisePage(ui, onAnswered = vm::answered, onNext = { vm.next(ui.index) }, onSpeak = vm::speak)
                LessonStage.Finished -> FinishedPage(
                    ui,
                    french,
                    onNext = { ui.next?.let { onOpenLesson(it.id) } },
                    onAgain = { vm.start(more = true) },
                    onReview = vm::review,
                    onLearnWords = vm::learnWords,
                    onDone = onBack,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LearnPage(
    lesson: Lesson,
    ui: LessonUi,
    french: Boolean,
    onSpeak: (String) -> Unit,
    onStart: (Boolean) -> Unit,
    onLearnWords: () -> Unit,
    marks: WordMarks?,
    onWord: (MarkWord) -> Unit,
    onWordChip: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${lesson.level.name} · ${levelTitle(lesson.level)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(lesson.goal(french), style = MaterialTheme.typography.titleMedium)
                if (ui.record != null && ui.settings.lessonRewards) Stars(ui.record.stars)
            }
        }
        if (lesson.exercises.isNotEmpty()) {
            item {
                Button(
                    onClick = { onStart(false) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(pluralStringResource(R.plurals.lesson_start, lesson.exercises.size, lesson.exercises.size))
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.lesson_tip), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(fr(lesson.tip), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SectionTitle(stringResource(R.string.lesson_phrases))
                Text(
                    stringResource(R.string.lesson_tap_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        lesson.phrases.forEach { line -> item { Example(line, onSpeak, marks, onWord) } }
        lesson.sections.forEach { section ->
            item {
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionTitle(section.title(french))
                    Text(fr(section.text), style = MaterialTheme.typography.bodyMedium)
                }
            }
            section.examples.forEach { line -> item { Example(line, onSpeak, marks, onWord) } }
        }
        if (lesson.dialogue.isNotEmpty()) {
            item { Box(Modifier.padding(top = 8.dp)) { SectionTitle(stringResource(R.string.lesson_dialogue)) } }
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        lesson.dialogue.forEach { line ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(line.speaker, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Example(LessonLine(line.fr, line.en), onSpeak, marks, onWord)
                            }
                        }
                    }
                }
            }
        }
        if (ui.words.isNotEmpty()) {
            item {
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(stringResource(R.string.lesson_words))
                    val studied = stringResource(R.string.lesson_word_studied)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ui.words.forEach { w ->
                            AssistChip(
                                onClick = { onWordChip(w.id) },
                                label = { Text(fr(w.term)) },
                                // The tick alone says nothing to TalkBack.
                                modifier = if (w.known) Modifier.semantics { stateDescription = studied } else Modifier,
                                leadingIcon = if (w.known) {
                                    { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                    Text(stringResource(R.string.lesson_words_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    WordsButton(ui, onLearnWords)
                }
            }
        }
        val links = ui.situations.map { AppLink(LinkKind.Situation, it.id, it.title(french)) } +
            ui.mistakes.map { AppLink(LinkKind.Mistake, it.id, it.title) } +
            ui.readings.map { AppLink(LinkKind.Reading, it.id, it.title) }
        if (links.isNotEmpty()) {
            item { RelatedLinks(stringResource(R.string.links_go_further), links, onOpenLink, Modifier.padding(top = 8.dp)) }
        }
        if (lesson.exercises.isNotEmpty()) {
            item {
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val count = lesson.exercises.size
                    Button(onClick = { onStart(false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(pluralStringResource(R.plurals.lesson_start, count, count))
                    }
                    if (ui.record != null) {
                        OutlinedButton(onClick = { onStart(true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                            Text(stringResource(R.string.lesson_more))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WordsButton(ui: LessonUi, onLearnWords: () -> Unit) {
    val fresh = ui.newWords.size
    when {
        ui.wordsAdded -> Text(stringResource(R.string.lesson_words_added), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        fresh > 0 -> OutlinedButton(onClick = onLearnWords, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(pluralStringResource(R.plurals.lesson_words_add, fresh, fresh))
        }
        ui.words.all { it.known } -> Text(stringResource(R.string.lesson_words_all_known), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}

@Composable
private fun Example(line: LessonLine, onSpeak: (String) -> Unit, marks: WordMarks?, onWord: (MarkWord) -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MarkedText(fr(line.fr), marks, ExampleStyle.copy(fontFamily = LocalCardFont.current), onWord)
            Text(line.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            line.note?.let {
                Text(fr(it), style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IconButton(onClick = { onSpeak(line.fr) }) {
            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(R.string.action_listen))
        }
    }
}

@Composable
private fun PractisePage(ui: LessonUi, onAnswered: (Boolean) -> Unit, onNext: () -> Unit, onSpeak: (String) -> Unit) {
    val exercise = ui.round.getOrNull(ui.index) ?: return
    Column(Modifier.fillMaxSize().imePadding()) {
        LinearProgressIndicator(
            progress = { ui.index.toFloat() / ui.round.size },
            modifier = Modifier.fillMaxWidth(),
            drawStopIndicator = {},
        )
        ExerciseCard(
            exercise = exercise,
            key = "${ui.roundId}-${ui.index}",
            settings = ui.settings,
            streak = ui.streak,
            onAnswered = onAnswered,
            onNext = onNext,
            onSpeak = onSpeak,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseCard(
    exercise: Exercise,
    key: String,
    settings: Settings,
    streak: Int,
    onAnswered: (Boolean) -> Unit,
    onNext: () -> Unit,
    onSpeak: (String) -> Unit,
) {
    var result by rememberSaveable(key) { mutableStateOf<DrillResult?>(null) }
    var picked by rememberSaveable(key) { mutableStateOf<String?>(null) }
    var typed by rememberSaveable(key) { mutableStateOf("") }
    // Tiles chosen so far, as positions in the shuffled list, kept as text so rotation keeps them.
    var chosen by rememberSaveable(key) { mutableStateOf("") }
    val tiles = remember(key) { if (exercise.type == ExerciseType.Build) Lessons.shuffledTiles(exercise, Random(key.hashCode())) else emptyList() }
    val chosenIdx = chosen.split(',').mapNotNull { it.toIntOrNull() }
    val haptics = rememberHaptics(settings.haptics)

    fun answer(given: String, r: DrillResult) {
        if (result != null) return
        picked = given
        result = r
        onAnswered(r != DrillResult.Wrong)
        haptics.answer(r != DrillResult.Wrong)
        if (r != DrillResult.Wrong && settings.autoplay != Autoplay.Never) onSpeak(exercise.sentence)
    }

    Column(
        Modifier
            .fillMaxSize()
            // Once answered, a swipe to the left is the same as Next.
            .sideSwipe(accepts = { it == Swipe.Next && result != null }) { onNext() }
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(
                    when (exercise.type) {
                        ExerciseType.Gap -> R.string.lesson_gap_prompt
                        ExerciseType.Reply -> R.string.lesson_reply_prompt
                        ExerciseType.Build -> R.string.lesson_build_prompt
                        ExerciseType.Translate -> R.string.lesson_translate_prompt
                    },
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            if (settings.lessonRewards && streak >= 2) StreakBadge(streak)
        }

        when (exercise.type) {
            ExerciseType.Gap -> {
                val shown = exercise.fr.orEmpty().replace(Lessons.GAP, if (result != null) exercise.answer else "_____")
                Text(fr(shown), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                Text(exercise.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ExerciseType.Reply -> {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(fr(exercise.line.orEmpty()), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                            exercise.lineEn?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        IconButton(onClick = { onSpeak(exercise.line.orEmpty()) }) {
                            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(R.string.action_listen))
                        }
                    }
                }
            }
            ExerciseType.Build, ExerciseType.Translate -> Text(exercise.en, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(4.dp))

        when (exercise.type) {
            ExerciseType.Gap, ExerciseType.Reply -> exercise.choices.forEach { choice ->
                val shown = result != null
                val colors = when {
                    shown && choice == exercise.answer -> ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    shown && choice == picked -> ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    )
                    else -> ButtonDefaults.outlinedButtonColors()
                }
                OutlinedButton(
                    onClick = { answer(choice, Lessons.check(exercise, choice)) },
                    colors = colors,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(fr(choice)) }
            }
            ExerciseType.Build -> {
                val ending = Lessons.ending(exercise.answer)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                ) {
                    FlowRow(
                        Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (chosenIdx.isEmpty()) {
                            Text(
                                stringResource(R.string.lesson_build_tap),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(6.dp),
                            )
                        }
                        chosenIdx.forEachIndexed { pos, i ->
                            Tile(fr(tiles[i]), enabled = result == null) {
                                chosen = chosenIdx.filterIndexed { p, _ -> p != pos }.joinToString(",")
                            }
                        }
                        if (chosenIdx.isNotEmpty() && ending.isNotEmpty()) {
                            Text(fr(" $ending").trim(), style = ExampleStyle.copy(fontFamily = LocalCardFont.current), modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
                if (result == null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tiles.forEachIndexed { i, tile ->
                            if (i !in chosenIdx) Tile(fr(tile), enabled = true) { chosen = (chosenIdx + i).joinToString(",") }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = { chosen = "" }, enabled = chosenIdx.isNotEmpty(), modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                            Text(stringResource(R.string.lesson_build_clear))
                        }
                        Button(
                            onClick = {
                                val words = chosenIdx.map { tiles[it] }
                                answer(words.joinToString(" ") + if (ending.isEmpty()) "" else " $ending", if (Lessons.checkTiles(exercise, words)) DrillResult.Correct else DrillResult.Wrong)
                            },
                            enabled = chosenIdx.isNotEmpty(),
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        ) { Text(stringResource(R.string.study_check)) }
                    }
                }
            }
            ExerciseType.Translate -> {
                val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
                var field by remember(key) {
                    mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(typed, androidx.compose.ui.text.TextRange(typed.length)))
                }
                OutlinedTextField(
                    value = field,
                    onValueChange = {
                        if (result == null) {
                            field = it
                            typed = it.text
                        }
                    },
                    label = { Text(stringResource(R.string.mistakes_type_here)) },
                    singleLine = true,
                    readOnly = result != null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done,
                        hintLocales = LocaleList(if (LocalRegion.current == Region.Quebec) "fr-CA" else "fr-FR"),
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        if (typed.isNotBlank()) {
                            keyboard?.hide()
                            answer(typed, Lessons.check(exercise, typed))
                        }
                    }),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (result == null) {
                    app.ouilearn.ui.components.FrenchAccentBar(
                        onInsert = { accent ->
                            field = app.ouilearn.ui.components.insertAccent(field, accent)
                            typed = field.text
                        },
                    )
                    Button(
                        onClick = {
                            keyboard?.hide()
                            answer(typed, Lessons.check(exercise, typed))
                        },
                        enabled = typed.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text(stringResource(R.string.study_check)) }
                }
            }
        }

        result?.let { r ->
            Feedback(r, exercise, picked, onSpeak)
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.action_next))
            }
        }
    }
}

@Composable
private fun Tile(text: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.small,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontFamily = LocalCardFont.current))
    }
}

@Composable
private fun StreakBadge(streak: Int) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer, shape = MaterialTheme.shapes.small) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(pluralStringResource(R.plurals.lesson_streak, streak, streak), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun Feedback(result: DrillResult, exercise: Exercise, picked: String?, onSpeak: (String) -> Unit) {
    val good = result != DrillResult.Wrong
    Surface(
        color = if (good) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
        contentColor = if (good) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(
                    when (result) {
                        DrillResult.Correct -> R.string.mistakes_correct
                        DrillResult.AccentSlip -> R.string.mistakes_accent
                        DrillResult.Wrong -> R.string.mistakes_incorrect
                    },
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            if (!good && !picked.isNullOrBlank() && !exercise.isChoice) {
                Text(stringResource(R.string.mistakes_you_answered, fr(picked)), style = MaterialTheme.typography.bodySmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(fr(exercise.sentence), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                    if (exercise.type != ExerciseType.Build && exercise.type != ExerciseType.Translate) {
                        Text(exercise.en, style = MaterialTheme.typography.bodySmall)
                    }
                }
                IconButton(onClick = { onSpeak(exercise.sentence) }) {
                    Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(R.string.action_listen))
                }
            }
            if (exercise.type == ExerciseType.Translate && exercise.accept.isNotEmpty()) {
                Text(stringResource(R.string.mistakes_also, exercise.accept.map { fr(it) }.joinToString(" · ")), style = MaterialTheme.typography.bodySmall)
            }
            exercise.why?.let { why ->
                Text(
                    stringResource(if (good) R.string.mistakes_why_right else R.string.mistakes_why_wrong),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(fr(why), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun FinishedPage(
    ui: LessonUi,
    french: Boolean,
    onNext: () -> Unit,
    onAgain: () -> Unit,
    onReview: () -> Unit,
    onLearnWords: () -> Unit,
    onDone: () -> Unit,
) {
    val total = ui.round.size
    val score = LessonScore(ui.correct, total)
    val rewards = ui.settings.lessonRewards
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (rewards) {
                val animate = LocalAnimations.current
                val pop = remember { Animatable(if (animate) 0.4f else 1f) }
                val bounce = animSpring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)
                LaunchedEffect(ui.roundId) { if (animate) pop.animateTo(1f, bounce) }
                Stars(
                    score.stars,
                    size = 44.dp,
                    modifier = Modifier.graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    },
                )
            }
            Text(stringResource(R.string.mistakes_score, ui.correct, total), style = MaterialTheme.typography.headlineSmall)
            if (rewards) {
                Text(
                    "+" + pluralStringResource(R.plurals.lessons_points, score.points, score.points),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (ui.newBest) Text(stringResource(R.string.lesson_new_best), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Text(
                stringResource(if (ui.correct >= total) R.string.mistakes_score_perfect else R.string.lesson_finished_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (ui.words.isNotEmpty()) WordsButton(ui, onLearnWords)
            Spacer(Modifier.height(8.dp))
            ui.next?.let { next ->
                Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.lesson_next, next.title(french)))
                }
            }
            OutlinedButton(onClick = onAgain, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.lesson_more))
            }
            TextButton(onClick = onReview, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.lesson_review)) }
            TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.lesson_back_to_list)) }
        }
        if (rewards && ui.settings.celebrations) Confetti(trigger = ui.roundId, modifier = Modifier.fillMaxSize())
    }
}
