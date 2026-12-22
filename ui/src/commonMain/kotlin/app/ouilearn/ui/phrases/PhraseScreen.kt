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

package app.ouilearn.ui.phrases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.phrases.LinkFunction
import app.ouilearn.core.phrases.PhraseDrill
import app.ouilearn.core.phrases.PhraseExample
import app.ouilearn.core.phrases.PhraseExercise
import app.ouilearn.core.phrases.PhraseItem
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.phrases.PhraseQuestion
import app.ouilearn.core.phrases.PhraseResult
import app.ouilearn.core.phrases.PhraseRound
import app.ouilearn.core.phrases.RoundQuestion
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.PhraseChoices
import app.ouilearn.data.PhraseSetup
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyRepository
import app.ouilearn.ui.components.AnswerChoice
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.keepsScrollArrowOff
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.AnswerLink
import app.ouilearn.ui.components.AnswerPanel
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.EndPage
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.QuestionPage
import app.ouilearn.ui.components.ReviewItem
import app.ouilearn.ui.components.ReviewList
import app.ouilearn.ui.components.RoundLine
import app.ouilearn.ui.components.RoundOverview
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.TypedAnswer
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.entry.addGrammarWord
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.action_next
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.conj_again_badge
import app.ouilearn.ui.res.conj_change_setup
import app.ouilearn.ui.res.conj_count_right
import app.ouilearn.ui.res.conj_show_answer
import app.ouilearn.ui.res.conj_start
import app.ouilearn.ui.res.gender_add_to_fsrs
import app.ouilearn.ui.res.gender_in_fsrs
import app.ouilearn.ui.res.gender_to_review
import app.ouilearn.ui.res.link_addition
import app.ouilearn.ui.res.link_cause
import app.ouilearn.ui.res.link_choice
import app.ouilearn.ui.res.link_conclusion
import app.ouilearn.ui.res.link_condition
import app.ouilearn.ui.res.link_consequence
import app.ouilearn.ui.res.link_contrast
import app.ouilearn.ui.res.link_purpose
import app.ouilearn.ui.res.link_rephrasing
import app.ouilearn.ui.res.link_time
import app.ouilearn.ui.res.link_topic
import app.ouilearn.ui.res.mistakes_accent
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.mistakes_you_answered
import app.ouilearn.ui.res.phrase_also_right
import app.ouilearn.ui.res.phrase_another_round
import app.ouilearn.ui.res.phrase_blank
import app.ouilearn.ui.res.phrase_choice_gloss
import app.ouilearn.ui.res.phrase_comes_back
import app.ouilearn.ui.res.phrase_constructions_title
import app.ouilearn.ui.res.phrase_constructions_today
import app.ouilearn.ui.res.phrase_count
import app.ouilearn.ui.res.phrase_ex_function
import app.ouilearn.ui.res.phrase_ex_function_help
import app.ouilearn.ui.res.phrase_ex_gap
import app.ouilearn.ui.res.phrase_ex_gap_help
import app.ouilearn.ui.res.phrase_ex_in_french
import app.ouilearn.ui.res.phrase_ex_in_french_help
import app.ouilearn.ui.res.phrase_ex_meaning
import app.ouilearn.ui.res.phrase_ex_meaning_help
import app.ouilearn.ui.res.phrase_exercises_title
import app.ouilearn.ui.res.phrase_expressions_title
import app.ouilearn.ui.res.phrase_expressions_today
import app.ouilearn.ui.res.phrase_gaps_choose
import app.ouilearn.ui.res.phrase_gaps_choose_help
import app.ouilearn.ui.res.phrase_gaps_title
import app.ouilearn.ui.res.phrase_gaps_type
import app.ouilearn.ui.res.phrase_gaps_type_help
import app.ouilearn.ui.res.phrase_levels_for
import app.ouilearn.ui.res.phrase_levels_help
import app.ouilearn.ui.res.phrase_levels_title
import app.ouilearn.ui.res.phrase_linking_title
import app.ouilearn.ui.res.phrase_linking_today
import app.ouilearn.ui.res.phrase_loading
import app.ouilearn.ui.res.phrase_not_enough
import app.ouilearn.ui.res.phrase_other_choices
import app.ouilearn.ui.res.phrase_practise_missed
import app.ouilearn.ui.res.phrase_q_function
import app.ouilearn.ui.res.phrase_q_gap
import app.ouilearn.ui.res.phrase_q_gap_type
import app.ouilearn.ui.res.phrase_q_in_french
import app.ouilearn.ui.res.phrase_q_meaning
import app.ouilearn.ui.res.phrase_results_all_right
import app.ouilearn.ui.res.phrase_results_score
import app.ouilearn.ui.res.phrase_round_size
import app.ouilearn.ui.res.phrase_round_title
import app.ouilearn.ui.res.phrase_see_results
import app.ouilearn.ui.res.phrase_sentence_used
import app.ouilearn.ui.res.phrase_study_all
import app.ouilearn.ui.res.phrase_type_missing
import app.ouilearn.ui.res.report_title_question
import app.ouilearn.ui.res.round_question_of
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What the learner answered: the [result] after any "Count it as right", and what they picked or typed. */
data class PhraseAnswer(val result: PhraseResult, val right: Boolean, val given: String)

/** The end of a round: first-try score and the phrases missed. */
data class PhraseResults(val right: Int, val total: Int, val missed: List<PhraseItem>)

class PhraseViewModel(
    val kind: PhraseKind,
    private val activityProgress: ActivityProgress,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val setup: PhraseSetup,
    private val appScope: CoroutineScope,
    private val study: StudyRepository,
) : ViewModel() {
    val choices: StateFlow<Map<PhraseKind, PhraseChoices>> = setup.choices

    private val _items = MutableStateFlow<List<PhraseItem>?>(null)
    /** Every phrase this trainer has for the learner's region, at every level; null while loading. */
    val items: StateFlow<List<PhraseItem>?> = _items.asStateFlow()
    private var itemsRegion: Region? = null

    private val _own = MutableStateFlow<Set<String>>(emptySet())
    /** The small words, by id, that the learner has made a card for. The decks have none for them. */
    val own: StateFlow<Set<String>> = _own.asStateFlow()
    /** Held while such cards are read or made: a second tap finds the first one's card, and a slow read can't hide it. */
    private val ownCards = Mutex()

    private val _level = MutableStateFlow(Level.A1)
    val level: StateFlow<Level> = _level.asStateFlow()

    private var round: PhraseRound? = null
    private var drill: PhraseDrill? = null
    private val _asked = MutableStateFlow<RoundQuestion?>(null)
    val asked: StateFlow<RoundQuestion?> = _asked.asStateFlow()
    private val _number = MutableStateFlow(0)
    /** Counts every question shown, so each one gets fresh input state. */
    val number: StateFlow<Int> = _number.asStateFlow()
    private val _position = MutableStateFlow(0)
    /** The question on screen is number [position] in its round. */
    val position: StateFlow<Int> = _position.asStateFlow()
    private val _size = MutableStateFlow(0)
    /** How many questions the round has, the missed ones that come back included. */
    val size: StateFlow<Int> = _size.asStateFlow()
    private val _rounds = MutableStateFlow(0)
    /** Counts the rounds started, so each round's results are announced once. */
    val rounds: StateFlow<Int> = _rounds.asStateFlow()
    private val _answer = MutableStateFlow<PhraseAnswer?>(null)
    val answer: StateFlow<PhraseAnswer?> = _answer.asStateFlow()
    private val _results = MutableStateFlow<PhraseResults?>(null)
    val results: StateFlow<PhraseResults?> = _results.asStateFlow()
    private val _started = MutableStateFlow(false)
    val started: StateFlow<Boolean> = _started.asStateFlow()

    fun load(settings: Settings) {
        _level.value = settings.startLevel
        if (itemsRegion == settings.region) {
            // Such a card can be made or deleted on the word's own page.
            viewModelScope.launch { ownCards.withLock { readOwn() } }
            return
        }
        itemsRegion = settings.region
        viewModelScope.launch {
            deckReady.first { it }
            _items.value = deck.phraseItems(kind, settings.region)
            ownCards.withLock { readOwn() }
        }
    }

    private suspend fun readOwn() {
        val small = _items.value.orEmpty().filterNot { it.card }
        if (small.isEmpty()) return
        val terms = deck.termsWithOwnCard(small.map { it.term })
        _own.value = small.filter { it.term in terms }.map { it.id }.toSet()
    }

    /** This trainer's choices, with the defaults for the learner's level where they left them alone. */
    fun choices(): PhraseChoices = setup.choices(kind).forLevel(kind, _level.value)

    fun update(change: (PhraseChoices) -> PhraseChoices) = setup.update(kind, change)

    /** The phrases at the levels picked for this trainer. */
    fun selected(all: List<PhraseItem>, choices: PhraseChoices): List<PhraseItem> {
        val levels = choices.levelsFor(_level.value, all.map { it.level }.toSet())
        return all.filter { it.level in levels }
    }

    fun start() {
        val all = _items.value ?: return
        val c = choices()
        val d = PhraseDrill(selected(all, c), c.exercises, c.typeGaps)
        if (d.isEmpty) return
        drill = d
        begin(d.round(c.roundSize, Random.Default))
    }

    /**
     * A round with [ids] asked first, for a lesson's "Practise it" link. They join the learner's
     * selection for this round even at a level it leaves out, since the lesson has just taught them;
     * the trainer's choices stay as they were.
     */
    fun startFocused(ids: Set<String>) {
        val all = _items.value ?: return
        val c = choices()
        val chosen = selected(all, c)
        val have = chosen.mapTo(HashSet()) { it.id }
        val pool = chosen + all.filter { it.id in ids && it.id !in have }
        val d = PhraseDrill(pool, c.exercises, c.typeGaps)
        if (d.isEmpty) return
        drill = d
        begin(d.round(c.roundSize, Random.Default, first = ids))
    }

    /** A round of the phrases just missed, with wrong choices from the whole selection. */
    fun practiseMissed() {
        val d = drill ?: return
        val missed = _results.value?.missed?.takeIf { it.isNotEmpty() } ?: return
        begin(d.round(missed.size, Random.Default, only = missed.map { it.id }.toSet()))
    }

    fun again() {
        val d = drill ?: return start()
        begin(d.round(choices().roundSize, Random.Default))
    }

    private fun begin(questions: List<PhraseQuestion>) {
        if (questions.isEmpty()) return
        round = PhraseRound(questions)
        _rounds.value = _rounds.value + 1
        _results.value = null
        _started.value = true
        advance()
    }

    fun stop() {
        _started.value = false
        _asked.value = null
        _answer.value = null
        _results.value = null
        round = null
    }

    fun answer(given: String, strictAccents: Boolean) {
        val current = _asked.value ?: return
        if (_answer.value != null) return
        val result = PhraseDrill.check(current.question, given, strictAccents)
        val right = result != PhraseResult.Wrong
        round?.record(current, right)
        countSize()
        _answer.value = PhraseAnswer(result, right, given)
        if (right && current.firstTry) activityProgress.recordPhraseRight(kind)
    }

    /** A typed gap the check didn't accept that the learner says was right. */
    fun overrule() {
        val current = _asked.value ?: return
        val previous = _answer.value ?: return
        if (previous.right) return
        round?.overrule(current)
        countSize()
        _answer.value = previous.copy(right = true)
        if (current.firstTry) activityProgress.recordPhraseRight(kind)
    }

    fun next() {
        if (_answer.value == null) return
        advance()
    }

    private fun advance() {
        val r = round ?: return
        _answer.value = null
        val question = r.next()
        if (question == null) {
            _asked.value = null
            _results.value = PhraseResults(r.right, r.total, r.missedItems)
            return
        }
        _number.value = _number.value + 1
        _position.value = r.shown
        countSize()
        _asked.value = question
    }

    /** A missed question joins the end of the round, and leaves it again if it is counted as right. */
    private fun countSize() {
        round?.let { _size.value = it.shown + it.pending }
    }

    /** True when the question on screen is the last one in the round. */
    fun isLast(): Boolean = (round?.pending ?: 0) == 0

    /**
     * Puts the phrases first among the new cards. A small word gets a card of its own, since the decks
     * have none, or its card back if the learner had ignored it.
     */
    fun add(items: Collection<PhraseItem>) {
        appScope.launch {
            study.prioritiseAll(items.filter { it.card }.map { it.id })
            val small = items.filterNot { it.card }
            if (small.isEmpty()) return@launch
            ownCards.withLock {
                readOwn()
                val words = deck.wordMarker().allGrammarWords().associateBy { it.id }
                for (item in small) {
                    if (item.id in _own.value) continue
                    val ignored = deck.customIdForTerm(item.term)
                    if (ignored != null) study.prioritise(ignored) else addGrammarWord(words[item.id] ?: continue, deck, study)
                    _own.update { it + item.id }
                }
            }
        }
    }
}

/**
 * One of the three phrase trainers: a setup screen, then rounds of questions, each round ending
 * with the score and the phrases missed. Opened from Today, under Conjugation.
 */
@Composable
fun PhraseScreen(
    kind: PhraseKind,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit = {},
    onOpenGrammar: (String) -> Unit = {},
    focus: Set<String> = emptySet(),
) {
    val container = appContainer()
    val vm = appViewModel(key = "phrases-${kind.name}") {
        PhraseViewModel(kind, it.activityProgress, it.deck, it.deckReady, it.phraseSetup, it.scope, it.study)
    }
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val started by vm.started.collectAsStateWithLifecycle()
    val asked by vm.asked.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    LaunchedEffect(settings?.region, settings?.startLevel) { settings?.let { vm.load(it) } }
    val open: (PhraseItem) -> Unit = { if (it.card) onOpenEntry(it.id) else onOpenGrammar(it.term) }
    // Opened from a lesson's "Practise it": one round with the lesson's own phrases first, once.
    val items by vm.items.collectAsStateWithLifecycle()
    var focusUsed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(items, focus) {
        if (!focusUsed && focus.isNotEmpty() && items != null) {
            focusUsed = true
            vm.startFocused(focus)
        }
    }

    PageScaffold(
        topBar = {
            BackBar(stringResource(kind.title), onBack = { if (started) vm.stop() else onBack() }) {
                asked?.question?.takeIf { started }?.let { q ->
                    ReportButton(
                        "Phrases",
                        "${q.item.term} (${q.exercise.name}): ${q.example?.fr ?: q.item.meaning}",
                        "${kind.name}|${q.item.id}|${q.exercise.name}",
                        Res.string.report_title_question,
                        CardProblem.forQuestions,
                    )
                }
                InfoButton(kind.info)
            }
        },
    ) { padding ->
        val s = settings ?: return@PageScaffold
        val asking = started && results == null
        CentredColumn(padding, Modifier.imePadding(), overview = if (asking) { { QuestionStatus(vm) } } else null) {
            when {
                !started -> Setup(vm, kind)
                results != null -> Results(vm, results!!, s, open, onDone = vm::stop)
                else -> Question(vm, s, open)
            }
        }
    }
    app.ouilearn.ui.platform.BackHandler(enabled = started) { vm.stop() }
}

internal val PhraseKind.title: StringResource
    get() = when (this) {
        PhraseKind.Expressions -> Res.string.phrase_expressions_title
        PhraseKind.Constructions -> Res.string.phrase_constructions_title
        PhraseKind.LinkingWords -> Res.string.phrase_linking_title
    }

internal val PhraseKind.todayBody: StringResource
    get() = when (this) {
        PhraseKind.Expressions -> Res.string.phrase_expressions_today
        PhraseKind.Constructions -> Res.string.phrase_constructions_today
        PhraseKind.LinkingWords -> Res.string.phrase_linking_today
    }

private val PhraseKind.info: FeatureInfo
    get() = when (this) {
        PhraseKind.Expressions -> FeatureInfo.Expressions
        PhraseKind.Constructions -> FeatureInfo.Constructions
        PhraseKind.LinkingWords -> FeatureInfo.LinkingWords
    }

private fun exerciseLabel(exercise: PhraseExercise): Pair<StringResource, StringResource> = when (exercise) {
    PhraseExercise.Meaning -> Res.string.phrase_ex_meaning to Res.string.phrase_ex_meaning_help
    PhraseExercise.InFrench -> Res.string.phrase_ex_in_french to Res.string.phrase_ex_in_french_help
    PhraseExercise.Gap -> Res.string.phrase_ex_gap to Res.string.phrase_ex_gap_help
    PhraseExercise.Function -> Res.string.phrase_ex_function to Res.string.phrase_ex_function_help
}

@Composable
private fun functionLabel(name: String): String {
    val function = LinkFunction.entries.firstOrNull { it.name == name } ?: return name
    return stringResource(
        when (function) {
            LinkFunction.Addition -> Res.string.link_addition
            LinkFunction.Contrast -> Res.string.link_contrast
            LinkFunction.Cause -> Res.string.link_cause
            LinkFunction.Consequence -> Res.string.link_consequence
            LinkFunction.Condition -> Res.string.link_condition
            LinkFunction.Purpose -> Res.string.link_purpose
            LinkFunction.Time -> Res.string.link_time
            LinkFunction.Conclusion -> Res.string.link_conclusion
            LinkFunction.Rephrasing -> Res.string.link_rephrasing
            LinkFunction.Topic -> Res.string.link_topic
            LinkFunction.Choice -> Res.string.link_choice
        },
    )
}

@Composable
private fun Setup(vm: PhraseViewModel, kind: PhraseKind) {
    val all by vm.items.collectAsStateWithLifecycle()
    val choiceMap by vm.choices.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    val choices = (choiceMap[kind] ?: PhraseChoices.defaults(kind)).forLevel(kind, level)
    val items = all
    val byLevel = items.orEmpty().groupingBy { it.level }.eachCount()
    val levels = choices.levelsFor(level, byLevel.keys)
    val ready = remember(items, choices, level) { items != null && !PhraseDrill(vm.selected(items, choices), choices.exercises, choices.typeGaps).isEmpty }
    val startButton: @Composable () -> Unit = {
        Button(
            onClick = vm::start,
            shapes = pressShapes(),
            enabled = ready,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).keepsScrollArrowOff(),
        ) {
            Text(stringResource(Res.string.conj_start))
        }
    }
    val scroll = rememberScrollState()
    ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            startButton()
            Spacer(Modifier.height(8.dp))
            SectionTitle(stringResource(Res.string.phrase_exercises_title))
            PhraseChoices.exercisesFor(kind).sortedBy { it.ordinal }.forEach { exercise ->
                val checked = exercise in choices.exercises
                val (title, help) = exerciseLabel(exercise)
                // The last kind of question can't be unticked: a round needs one.
                val enabled = !checked || choices.exercises.size > 1
                CheckRow(stringResource(title), stringResource(help), checked, enabled) { on ->
                    vm.update { it.copy(exercises = if (on) choices.exercises + exercise else choices.exercises - exercise, exercisesPicked = true) }
                }
            }
            if (PhraseExercise.Gap in choices.exercises) {
                SectionTitle(stringResource(Res.string.phrase_gaps_title))
                OptionRow(stringResource(Res.string.phrase_gaps_choose), stringResource(Res.string.phrase_gaps_choose_help), !choices.typeGaps) {
                    vm.update { it.copy(typeGaps = false, typeGapsPicked = true) }
                }
                OptionRow(stringResource(Res.string.phrase_gaps_type), stringResource(Res.string.phrase_gaps_type_help), choices.typeGaps) {
                    vm.update { it.copy(typeGaps = true, typeGapsPicked = true) }
                }
            }
            SectionTitle(stringResource(Res.string.phrase_levels_title))
            Text(stringResource(Res.string.phrase_levels_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (items == null) {
                Text(stringResource(Res.string.phrase_loading), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Level.entries.filter { it in byLevel }.forEach { l ->
                val checked = l in levels
                val count = byLevel[l] ?: 0
                CheckRow(l.name, pluralStringResource(Res.plurals.phrase_count, count, grouped(count)), checked, enabled = !checked || levels.size > 1) { on ->
                    vm.update { it.copy(levels = if (on) levels + l else levels - l, levelsPicked = true) }
                }
            }
            if (choices.levelsPicked && levels != PhraseDrill.defaultLevels(level, byLevel.keys)) {
                TextButton(onClick = { vm.update { it.copy(levelsPicked = false) } }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.phrase_levels_for, level.name))
                }
            }
            SectionTitle(stringResource(Res.string.phrase_round_title))
            PhraseDrill.ROUND_SIZES.forEach { size ->
                OptionRow(pluralStringResource(Res.plurals.phrase_round_size, size, size), null, choices.roundSize == size) {
                    vm.update { it.copy(roundSize = size) }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (items != null && !ready) {
                Text(stringResource(Res.string.phrase_not_enough), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            startButton()
            // Room for the scroll cue, so it never covers the button at the end.
            Spacer(Modifier.height(56.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp).semantics { heading() },
    )
}

@Composable
private fun CheckRow(title: String, summary: String?, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            summary?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun OptionRow(title: String, summary: String?, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            summary?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

private val PAGE_PADDING = 20.dp

/** The question's number in the corner panel of a wide page, with the way back to the setup. */
@Composable
private fun QuestionStatus(vm: PhraseViewModel) {
    val position by vm.position.collectAsStateWithLifecycle()
    val size by vm.size.collectAsStateWithLifecycle()
    RoundOverview(stringResource(Res.string.round_question_of, position, size), progress = (position - 1f) / size.coerceAtLeast(1)) {
        OutlinedButton(onClick = vm::stop, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.conj_change_setup))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Question(vm: PhraseViewModel, settings: Settings, onOpen: (PhraseItem) -> Unit) {
    val container = appContainer()
    val asked by vm.asked.collectAsStateWithLifecycle()
    val answer by vm.answer.collectAsStateWithLifecycle()
    val number by vm.number.collectAsStateWithLifecycle()
    val position by vm.position.collectAsStateWithLifecycle()
    val size by vm.size.collectAsStateWithLifecycle()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    val own by vm.own.collectAsStateWithLifecycle()
    val feedback = rememberHaptics(settings.haptics)
    val current = asked ?: return
    val q = current.question
    val speak: (String) -> Unit = { container.speaker.speak(it, settings) }

    // Once per answer, and again only when "Count it as right" changes it: not each time the
    // question comes back on screen, after the word's page or a rotation.
    var cued by rememberSaveable(number) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(answer) {
        val a = answer ?: return@LaunchedEffect
        if (cued == a.right) return@LaunchedEffect
        cued = a.right
        feedback.answer(a.right)
        if (a.right) container.sounds.play(Sound.Correct, settings)
    }

    RoundLine(position, size, onSetup = vm::stop)

    fun submit(given: String) = vm.answer(given, settings.strictAccents)

    AnswerKeys(
        count = if (q.typed) 0 else q.choices.size,
        choosing = answer == null,
        onChoose = { submit(q.choices[it]) },
        onNext = vm::next,
    )
    QuestionPage(
        key = number,
        answered = answer != null,
        onNext = vm::next,
        feedback = {
            answer?.let { a ->
                val item = q.item
                val added = item.id in inQueue || item.id in own
                Feedback(
                    q, a,
                    firstTry = current.firstTry,
                    onListen = { speak(item.term) },
                    countRight = if (!a.right && q.typed && a.given.isNotBlank()) AnswerLink(stringResource(Res.string.conj_count_right), onClick = vm::overrule) else null,
                    add = AnswerLink(stringResource(if (added) Res.string.gender_in_fsrs else Res.string.word_add), done = added) { vm.add(listOf(item)) },
                    open = AnswerLink(stringResource(Res.string.action_open_entry)) { onOpen(item) },
                    next = stringResource(if (vm.isLast()) Res.string.phrase_see_results else Res.string.action_next),
                    onNext = vm::next,
                )
            }
        },
    ) {
        Prompt(current, answered = answer != null, onSpeak = speak)

        if (q.typed) {
            TypedAnswer(number, stringResource(Res.string.phrase_type_missing), open = answer == null, onCheck = ::submit)
            if (answer == null) {
                // Not knowing is an answer too: it counts as missed and shows the words.
                TextButton(onClick = { submit(" ") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.conj_show_answer))
                }
            }
        } else {
            q.choices.forEachIndexed { index, choice ->
                val right = answer != null && choice in q.right
                AnswerChoice(choiceText(q, choice), index, right = right, wrong = answer != null && !right && choice == answer?.given) { submit(choice) }
            }
        }
    }
}

@Composable
private fun choiceText(q: PhraseQuestion, choice: String): String = when (q.exercise) {
    PhraseExercise.Meaning -> en(choice)
    PhraseExercise.Function -> functionLabel(choice)
    PhraseExercise.InFrench, PhraseExercise.Gap -> fr(choice)
}

@Composable
private fun Prompt(asked: RoundQuestion, answered: Boolean, onSpeak: (String) -> Unit) {
    val q = asked.question
    val cardStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current)
    val exampleStyle = ExampleStyle.copy(fontFamily = LocalCardFont.current)
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Tag(q.item.level.name, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                if (!asked.firstTry) {
                    Tag(stringResource(Res.string.conj_again_badge), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                }
            }
            Text(
                stringResource(
                    when (q.exercise) {
                        PhraseExercise.Meaning -> Res.string.phrase_q_meaning
                        PhraseExercise.InFrench -> Res.string.phrase_q_in_french
                        PhraseExercise.Gap -> if (q.typed) Res.string.phrase_q_gap_type else Res.string.phrase_q_gap
                        PhraseExercise.Function -> Res.string.phrase_q_function
                    },
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when (q.exercise) {
                PhraseExercise.Meaning, PhraseExercise.Function -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(fr(q.item.term), style = cardStyle, modifier = Modifier.weight(1f))
                        ListenButton { onSpeak(q.item.term) }
                    }
                    // A word with one job is shown at work; with several, the example might show
                    // another job than the one offered among the choices.
                    val example = q.example
                    if (q.exercise == PhraseExercise.Function && q.item.functions.size == 1 && example != null && example.hasGap) {
                        Text(highlighted(example), style = exampleStyle)
                    }
                }
                PhraseExercise.InFrench -> Text(en(q.item.meaning), style = cardStyle)
                PhraseExercise.Gap -> {
                    val example = q.example ?: return@Column
                    val blank = stringResource(Res.string.phrase_blank)
                    // Read aloud with a pause for the gap rather than the underscores.
                    val spoken = withBlank(example, " … ")
                    if (answered) Text(highlighted(example), style = exampleStyle)
                    else Text(withBlank(example, blank), style = exampleStyle, modifier = Modifier.semantics { contentDescription = spoken })
                    Text(en(example.en), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * The example with its gap shown as a blank. Each side is spaced for the learner's region on its own.
 * A gap that took an elided word's apostrophe is followed by a space, so the blank doesn't run into
 * the next word: « _____ il fasse beau ».
 */
@Composable
private fun withBlank(example: PhraseExample, blank: String): String =
    fr(example.fr.substring(0, example.gapStart)) + blank + (if (example.elided && !blank.endsWith(' ')) " " else "") +
        fr(example.fr.substring(example.gapEnd))

/** The example with the phrase in bold, or as it is when the phrase wasn't found in it. */
@Composable
private fun highlighted(example: PhraseExample): AnnotatedString {
    if (!example.hasGap) return AnnotatedString(fr(example.fr))
    val before = fr(example.fr.substring(0, example.gapStart))
    val missing = fr(example.missing)
    val after = fr(example.fr.substring(example.gapEnd))
    return buildAnnotatedString {
        append(before)
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(missing) }
        append(after)
    }
}

@Composable
private fun ListenButton(onClick: () -> Unit) {
    Tip(stringResource(Res.string.action_listen)) {
        IconButton(onClick = onClick) {
            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(Res.string.action_listen))
        }
    }
}

/**
 * The verdict, then the phrase, what it means and, for a linking word, what it does: the point of
 * the question. After a wrong pick, it also says what that choice is. What the others are waits
 * behind a link, for a learner who guessed and wants to see why they didn't fit.
 */
@Composable
private fun Feedback(
    q: PhraseQuestion,
    answer: PhraseAnswer,
    firstTry: Boolean,
    onListen: () -> Unit,
    countRight: AnswerLink?,
    add: AnswerLink,
    open: AnswerLink,
    next: String,
    onNext: () -> Unit,
) {
    val good = answer.right
    val exampleStyle = ExampleStyle.copy(fontFamily = LocalCardFont.current)
    val others = q.choices.filter { it !in q.right && it in q.glosses }
    val (picked, rest) = others.partition { it == answer.given }
    var othersShown by rememberSaveable { mutableStateOf(false) }
    val showOthers = if (rest.isNotEmpty() && !othersShown) AnswerLink(stringResource(Res.string.phrase_other_choices)) { othersShown = true } else null
    AnswerPanel(
        good = good,
        onNext = onNext,
        title = stringResource(
            when {
                answer.result == PhraseResult.AccentSlip -> Res.string.mistakes_accent
                answer.result == PhraseResult.AlsoRight -> Res.string.phrase_also_right
                good -> Res.string.mistakes_correct
                else -> Res.string.mistakes_incorrect
            },
        ),
        next = next,
        onListen = onListen,
        links = listOfNotNull(countRight, add, showOthers, open),
    ) {
        if (!good && q.typed && answer.given.isNotBlank()) {
            Text(stringResource(Res.string.mistakes_you_answered, fr(answer.given)), style = MaterialTheme.typography.bodySmall)
        }
        if (q.typed && answer.result == PhraseResult.AlsoRight) {
            Text(stringResource(Res.string.phrase_sentence_used, fr(q.example?.missing.orEmpty())), style = MaterialTheme.typography.bodySmall)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(fr(q.item.term), style = MaterialTheme.typography.titleMedium.copy(fontFamily = LocalCardFont.current))
            Text(en(q.item.meaning), style = MaterialTheme.typography.bodyMedium)
            if (q.item.functions.isNotEmpty()) {
                Text(q.item.functions.sortedBy { it.ordinal }.map { functionLabel(it.name) }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            }
        }
        picked.forEach { ChoiceGloss(q, it) }
        q.item.note?.let { Text(fr(it), style = MaterialTheme.typography.bodySmall) }
        // A gap's sentence is whole again in the question above.
        q.example?.takeIf { q.exercise != PhraseExercise.Gap }?.let { ex ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(highlighted(ex), style = exampleStyle)
                Text(en(ex.en), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (othersShown) {
            Text(stringResource(Res.string.phrase_other_choices), style = MaterialTheme.typography.labelLarge)
            rest.forEach { ChoiceGloss(q, it) }
        }
        if (!good && firstTry) Text(stringResource(Res.string.phrase_comes_back), style = MaterialTheme.typography.bodySmall)
    }
}

/** What a wrong [choice] is: the phrase it means, or what it means itself. */
@Composable
private fun ChoiceGloss(q: PhraseQuestion, choice: String) {
    val gloss = q.glosses.getValue(choice)
    val line = when (q.exercise) {
        PhraseExercise.Meaning -> stringResource(Res.string.phrase_choice_gloss, fr(gloss), en(choice))
        PhraseExercise.Function -> stringResource(Res.string.phrase_choice_gloss, functionLabel(choice), fr(gloss))
        else -> stringResource(Res.string.phrase_choice_gloss, fr(choice), en(gloss))
    }
    Text(line, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Results(vm: PhraseViewModel, results: PhraseResults, settings: Settings, onOpen: (PhraseItem) -> Unit, onDone: () -> Unit) {
    val container = appContainer()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    val own by vm.own.collectAsStateWithLifecycle()
    val round by vm.rounds.collectAsStateWithLifecycle()
    var announced by rememberSaveable(round) { mutableStateOf(false) }
    LaunchedEffect(results) {
        if (announced) return@LaunchedEffect
        announced = true
        container.sounds.play(Sound.Done, settings)
    }
    val big = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    EndPage(
        foot = {
            if (results.missed.isEmpty()) {
                Button(onClick = vm::again, shapes = pressShapes(), modifier = big) { Text(stringResource(Res.string.phrase_another_round)) }
            } else {
                Button(onClick = vm::practiseMissed, shapes = pressShapes(), modifier = big) { Text(stringResource(Res.string.phrase_practise_missed)) }
                OutlinedButton(onClick = vm::again, shapes = pressShapes(), modifier = big) { Text(stringResource(Res.string.phrase_another_round)) }
            }
            TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(Res.string.action_done)) }
        },
    ) {
        Text(
            stringResource(Res.string.phrase_results_score, results.right, results.total),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        if (results.missed.isEmpty()) {
            Text(stringResource(Res.string.phrase_results_all_right), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ReviewList(
            stringResource(Res.string.gender_to_review),
            results.missed.map { item ->
                val added = item.id in inQueue || item.id in own
                ReviewItem(
                    AnnotatedString(fr(item.term)), en(item.meaning),
                    onOpen = { onOpen(item) },
                    end = { AddButton(added) { vm.add(listOf(item)) } },
                )
            },
        )
        val toAdd = results.missed.filter { it.id !in inQueue && it.id !in own }
        if (toAdd.size > 1) {
            FilledTonalButton(onClick = { vm.add(toAdd) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.phrase_study_all))
            }
        }
    }
}

/** Adds a missed phrase to the learner's cards, or says that it is there. */
@Composable
private fun AddButton(added: Boolean, onAdd: () -> Unit) {
    FilledTonalButton(
        onClick = onAdd,
        shapes = pressShapes(),
        enabled = !added,
        // Nothing left to press, so it reads as a note.
        colors = ButtonDefaults.filledTonalButtonColors(
            disabledContainerColor = Color.Transparent,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = Modifier.heightIn(min = 48.dp).widthIn(max = 160.dp),
    ) {
        Text(stringResource(if (added) Res.string.gender_in_fsrs else Res.string.gender_add_to_fsrs), textAlign = TextAlign.Center)
    }
}
