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
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.intl.LocaleList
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
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FrenchAccentBar
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.answerField
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.answerColors
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.insertAccent
import app.ouilearn.ui.components.keepsScrollArrowOff
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.ChoiceKeyHint
import app.ouilearn.ui.components.NextKeyHint
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RoundOverview
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.cornerOverview
import app.ouilearn.ui.components.rememberArrival
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.entry.ReportButton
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
import app.ouilearn.ui.res.conj_study_verb
import app.ouilearn.ui.res.gender_in_fsrs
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
import app.ouilearn.ui.res.phrase_no_card
import app.ouilearn.ui.res.phrase_not_enough
import app.ouilearn.ui.res.phrase_other_choices
import app.ouilearn.ui.res.phrase_practise_missed
import app.ouilearn.ui.res.phrase_progress
import app.ouilearn.ui.res.phrase_q_function
import app.ouilearn.ui.res.phrase_q_gap
import app.ouilearn.ui.res.phrase_q_gap_type
import app.ouilearn.ui.res.phrase_q_in_french
import app.ouilearn.ui.res.phrase_q_meaning
import app.ouilearn.ui.res.phrase_results_all_right
import app.ouilearn.ui.res.phrase_results_missed
import app.ouilearn.ui.res.phrase_results_score
import app.ouilearn.ui.res.phrase_round_size
import app.ouilearn.ui.res.phrase_round_title
import app.ouilearn.ui.res.phrase_see_results
import app.ouilearn.ui.res.phrase_sentence_used
import app.ouilearn.ui.res.phrase_study
import app.ouilearn.ui.res.phrase_study_all
import app.ouilearn.ui.res.phrase_type_missing
import app.ouilearn.ui.res.report_title_question
import app.ouilearn.ui.res.study_check
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
        if (itemsRegion == settings.region) return
        itemsRegion = settings.region
        viewModelScope.launch {
            deckReady.first { it }
            _items.value = deck.phraseItems(kind, settings.region)
        }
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
        _answer.value = PhraseAnswer(result, right, given)
        if (right && current.firstTry) activityProgress.recordPhraseRight(kind)
    }

    /** A typed gap the check didn't accept that the learner says was right. */
    fun overrule() {
        val current = _asked.value ?: return
        val previous = _answer.value ?: return
        if (previous.right) return
        round?.overrule(current)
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
        _asked.value = question
    }

    /** True when the question on screen is the last one in the round. */
    fun isLast(): Boolean = (round?.pending ?: 0) == 0

    fun study(id: String) {
        appScope.launch { study.prioritise(id) }
    }

    fun studyAll(ids: Collection<String>) {
        appScope.launch { study.prioritiseAll(ids) }
    }
}

/**
 * One of the three phrase trainers: a setup screen, then rounds of questions, each round ending
 * with the score and the phrases missed. Opened from Today, under Conjugation.
 */
@Composable
fun PhraseScreen(kind: PhraseKind, onBack: () -> Unit, onOpenEntry: (String) -> Unit = {}, focus: Set<String> = emptySet()) {
    val container = appContainer()
    val vm = appViewModel(key = "phrases-${kind.name}") {
        PhraseViewModel(kind, it.activityProgress, it.deck, it.deckReady, it.phraseSetup, it.scope, it.study)
    }
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val started by vm.started.collectAsStateWithLifecycle()
    val asked by vm.asked.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    LaunchedEffect(settings?.region, settings?.startLevel) { settings?.let { vm.load(it) } }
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
                results != null -> Results(vm, results!!, s, onOpenEntry, onDone = vm::stop)
                else -> Question(vm, s, onOpenEntry)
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
    RoundOverview(stringResource(Res.string.phrase_progress, minOf(position, 999))) {
        OutlinedButton(onClick = vm::stop, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.conj_change_setup))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Question(vm: PhraseViewModel, settings: Settings, onOpenEntry: (String) -> Unit) {
    val container = appContainer()
    val asked by vm.asked.collectAsStateWithLifecycle()
    val answer by vm.answer.collectAsStateWithLifecycle()
    val number by vm.number.collectAsStateWithLifecycle()
    val position by vm.position.collectAsStateWithLifecycle()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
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

    // On a wide page the corner panel has the question's number and the way back to the setup.
    if (!cornerOverview()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Res.string.phrase_progress, minOf(position, 999)),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = vm::stop, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.conj_change_setup)) }
        }
        HorizontalDivider()
    }

    var field by rememberSaveable(number, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current

    fun submit(given: String) {
        if (given.isBlank() || answer != null) return
        keyboard?.hide()
        vm.answer(given, settings.strictAccents)
    }

    // A typed answer lets go of the field once checked, so Space or Enter reach Next.
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(answer != null) { if (answer != null && q.typed) focus.clearFocus() }
    AnswerKeys(
        count = if (q.typed) 0 else q.choices.size,
        choosing = answer == null,
        onChoose = { submit(q.choices[it]) },
        onNext = vm::next,
    )
    val scroll = rememberScrollState()
    // The verdict, the explanation and Next come in under the choices, often below the screen's edge.
    // Once per answer the page moves down just enough to show them; when they are taller than the
    // screen, the verdict goes to the top and the rest is a scroll away.
    val animate = LocalAnimations.current
    val scrollSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val edge = with(LocalDensity.current) { PAGE_PADDING.roundToPx() }
    var feedbackSpan by remember(number) { mutableStateOf<IntRange?>(null) }
    var broughtUp by rememberSaveable(number) { mutableStateOf(false) }
    LaunchedEffect(number, answer != null) {
        if (answer == null || broughtUp) return@LaunchedEffect
        val span = snapshotFlow { feedbackSpan }.filterNotNull().first()
        broughtUp = true
        val room = scroll.viewportSize
        val target = (if (span.last - span.first > room) span.first else span.last - room).coerceIn(0, scroll.maxValue)
        if (target > scroll.value) {
            if (animate) scroll.animateScrollTo(target, scrollSpec) else scroll.scrollTo(target)
        }
    }
    ScrollCueBox(
        state = scroll,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            // Once answered, a swipe to the left is the same as Next.
            .sideSwipe(accepts = { it == Swipe.Next && answer != null }) { vm.next() },
    ) {
        Column(
            Modifier.fillMaxSize().entrance(rememberArrival(number), rise = 16.dp).verticalScroll(scroll).padding(PAGE_PADDING),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Prompt(current, onSpeak = speak)

            if (q.typed) {
                OutlinedTextField(
                    value = field,
                    onValueChange = { if (answer == null) field = it },
                    label = { Text(stringResource(Res.string.phrase_type_missing)) },
                    singleLine = true,
                    readOnly = answer != null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done,
                        hintLocales = LocaleList(if (LocalRegion.current == Region.Quebec) "fr-CA" else "fr-FR"),
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit(field.text) }),
                    modifier = Modifier.fillMaxWidth().answerField(number, open = answer == null),
                )
                if (answer == null) {
                    FrenchAccentBar(onInsert = { field = insertAccent(field, it) })
                    Button(onClick = { submit(field.text) }, shapes = pressShapes(), enabled = field.text.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(Res.string.study_check))
                    }
                    // Not knowing is an answer too: it counts as missed and shows the words.
                    TextButton(onClick = { vm.answer(" ", settings.strictAccents) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(Res.string.conj_show_answer))
                    }
                }
            } else {
                q.choices.forEachIndexed { index, choice ->
                    val shown = answer != null
                    val isRight = choice in q.right
                    val colors = answerColors(right = shown && isRight, wrong = shown && !isRight && choice == answer?.given)
                    OutlinedButton(
                        onClick = { submit(choice) },
                        shapes = pressShapes(),
                        colors = colors,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        ChoiceKeyHint(index, Modifier.padding(end = 12.dp))
                        Text(choiceText(q, choice))
                    }
                }
            }

            answer?.let { a ->
                Column(
                    // Where this sits in the scrolled page, the page's own padding included below it.
                    Modifier.onGloballyPositioned {
                        val top = it.positionInParent().y.roundToInt() + edge
                        feedbackSpan = top..top + it.size.height + edge
                    },
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Feedback(q, a, firstTry = current.firstTry, onSpeak = speak, onOverrule = vm::overrule)
                    val item = q.item
                    if (item.card) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val queued = item.id in inQueue
                            FilledTonalButton(onClick = { vm.study(item.id) }, shapes = pressShapes(), enabled = !queued, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(if (queued) stringResource(Res.string.gender_in_fsrs) else stringResource(Res.string.conj_study_verb, fr(item.term)))
                            }
                            OutlinedButton(onClick = { onOpenEntry(item.id) }, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(stringResource(Res.string.action_open_entry))
                            }
                        }
                    } else {
                        Text(stringResource(Res.string.phrase_no_card), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick = vm::next, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(if (vm.isLast()) Res.string.phrase_see_results else Res.string.action_next))
                        NextKeyHint(Modifier.padding(start = 10.dp))
                    }
                }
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
private fun Prompt(asked: RoundQuestion, onSpeak: (String) -> Unit) {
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
                    Text(withBlank(example, blank), style = exampleStyle, modifier = Modifier.semantics { contentDescription = spoken })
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

@Composable
private fun Feedback(q: PhraseQuestion, answer: PhraseAnswer, firstTry: Boolean, onSpeak: (String) -> Unit, onOverrule: () -> Unit) {
    val good = answer.right
    val exampleStyle = ExampleStyle.copy(fontFamily = LocalCardFont.current)
    Surface(
        color = if (good) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
        contentColor = if (good) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().entrance(rememberArrival(), rise = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(
                    when {
                        answer.result == PhraseResult.AccentSlip -> Res.string.mistakes_accent
                        answer.result == PhraseResult.AlsoRight -> Res.string.phrase_also_right
                        good -> Res.string.mistakes_correct
                        else -> Res.string.mistakes_incorrect
                    },
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            if (!good && answer.given.isNotBlank()) {
                Text(stringResource(Res.string.mistakes_you_answered, choiceText(q, answer.given)), style = MaterialTheme.typography.bodySmall)
            }
            if (q.typed && answer.result == PhraseResult.AlsoRight) {
                Text(stringResource(Res.string.phrase_sentence_used, fr(q.example?.missing.orEmpty())), style = MaterialTheme.typography.bodySmall)
            } else if (q.typed && answer.result != PhraseResult.Correct) {
                Text(fr(q.example?.missing.orEmpty()), style = exampleStyle)
            }
            // The phrase, what it means and, for a linking word, what it does: the point of the question.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(fr(q.item.term), style = MaterialTheme.typography.titleMedium.copy(fontFamily = LocalCardFont.current), modifier = Modifier.weight(1f))
                ListenButton { onSpeak(q.item.term) }
            }
            Text(en(q.item.meaning), style = MaterialTheme.typography.bodyMedium)
            if (q.item.functions.isNotEmpty()) {
                Text(q.item.functions.sortedBy { it.ordinal }.map { functionLabel(it.name) }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            }
            q.item.note?.let { Text(fr(it), style = MaterialTheme.typography.bodySmall) }
            // What the other choices are, right answer or not, so a learner who guessed sees why they didn't fit.
            val others = q.choices.filter { it !in q.right && it in q.glosses }
            if (others.isNotEmpty()) {
                Text(stringResource(Res.string.phrase_other_choices), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                others.forEach { choice ->
                    val gloss = q.glosses.getValue(choice)
                    val line = when (q.exercise) {
                        PhraseExercise.Meaning -> stringResource(Res.string.phrase_choice_gloss, fr(gloss), en(choice))
                        PhraseExercise.Function -> stringResource(Res.string.phrase_choice_gloss, functionLabel(choice), fr(gloss))
                        else -> stringResource(Res.string.phrase_choice_gloss, fr(choice), en(gloss))
                    }
                    Text(line, style = MaterialTheme.typography.bodySmall)
                }
            }
            q.example?.let { ex ->
                Text(highlighted(ex), style = exampleStyle)
                if (q.exercise != PhraseExercise.Gap) Text(en(ex.en), style = MaterialTheme.typography.bodySmall)
            }
            if (!good && firstTry) {
                Text(stringResource(Res.string.phrase_comes_back), style = MaterialTheme.typography.bodySmall)
            }
            if (!good && q.typed && answer.given.isNotBlank()) {
                TextButton(onClick = onOverrule, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.conj_count_right))
                }
            }
        }
    }
}

@Composable
private fun Results(vm: PhraseViewModel, results: PhraseResults, settings: Settings, onOpenEntry: (String) -> Unit, onDone: () -> Unit) {
    val container = appContainer()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    val round by vm.rounds.collectAsStateWithLifecycle()
    var announced by rememberSaveable(round) { mutableStateOf(false) }
    LaunchedEffect(results) {
        if (announced) return@LaunchedEffect
        announced = true
        container.sounds.play(Sound.Done, settings)
    }
    val scroll = rememberScrollState()
    ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(Res.string.phrase_results_score, results.right, results.total),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            if (results.missed.isEmpty()) {
                Text(stringResource(Res.string.phrase_results_all_right), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                SectionTitle(stringResource(Res.string.phrase_results_missed))
                Panel(Modifier.fillMaxWidth()) {
                    results.missed.forEachIndexed { index, item ->
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                        MissedRow(item, queued = item.id in inQueue, onStudy = { vm.study(item.id) }, onOpen = { onOpenEntry(item.id) })
                    }
                }
                val cards = results.missed.filter { it.card && it.id !in inQueue }
                if (cards.isNotEmpty()) {
                    FilledTonalButton(onClick = { vm.studyAll(cards.map { it.id }) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(Res.string.phrase_study_all))
                    }
                }
                Button(onClick = vm::practiseMissed, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(Res.string.phrase_practise_missed))
                }
            }
            val anotherRound: @Composable () -> Unit = { Text(stringResource(Res.string.phrase_another_round)) }
            if (results.missed.isEmpty()) {
                Button(onClick = vm::again, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { anotherRound() }
            } else {
                OutlinedButton(onClick = vm::again, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { anotherRound() }
            }
            TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(Res.string.action_done)) }
            Spacer(Modifier.height(56.dp))
        }
    }
}

@Composable
private fun MissedRow(item: PhraseItem, queued: Boolean, onStudy: () -> Unit, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(fr(item.term), style = MaterialTheme.typography.titleSmall.copy(fontFamily = LocalCardFont.current))
            Text(en(item.meaning), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (item.card) {
            TextButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.action_open_entry)) }
            FilledTonalButton(onClick = onStudy, shapes = pressShapes(), enabled = !queued, modifier = Modifier.heightIn(min = 48.dp).widthIn(max = 160.dp)) {
                Text(stringResource(if (queued) Res.string.gender_in_fsrs else Res.string.phrase_study))
            }
        }
    }
}
