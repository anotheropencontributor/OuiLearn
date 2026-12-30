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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.deck.Region
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.phrases.LinkFunction
import app.ouilearn.core.phrases.PhraseDrill
import app.ouilearn.core.phrases.PhraseExample
import app.ouilearn.core.phrases.PhraseExercise
import app.ouilearn.core.phrases.PhraseItem
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.core.phrases.PhrasePool
import app.ouilearn.core.phrases.PhraseQuestion
import app.ouilearn.core.phrases.PhraseResult
import app.ouilearn.core.practice.Aside
import app.ouilearn.core.practice.LevelMix
import app.ouilearn.core.practice.Mixed
import app.ouilearn.core.practice.Round
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.NotePage
import app.ouilearn.data.PhraseChoices
import app.ouilearn.data.PhraseSetup
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.Trainer
import app.ouilearn.ui.components.AddButton
import app.ouilearn.ui.components.AnswerChoice
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.AnswerLink
import app.ouilearn.ui.components.AnswerPanel
import app.ouilearn.ui.components.Ask
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.CentredLine
import app.ouilearn.ui.components.CheckRow
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndChoices
import app.ouilearn.ui.components.EndPage
import app.ouilearn.ui.components.EndScore
import app.ouilearn.ui.components.EndSound
import app.ouilearn.ui.components.FamilyChip
import app.ouilearn.ui.components.FamilyChoice
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FrenchHeading
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.KeepRound
import app.ouilearn.ui.components.LocalAside
import app.ouilearn.ui.components.NotePanel
import app.ouilearn.ui.components.NotePanelToCome
import app.ouilearn.ui.components.OptionRow
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.QuestionPage
import app.ouilearn.ui.components.QuietAfterwards
import app.ouilearn.ui.components.ReviewItem
import app.ouilearn.ui.components.ReviewList
import app.ouilearn.ui.components.RoundBar
import app.ouilearn.ui.components.RoundOverview
import app.ouilearn.ui.components.RoundPlace
import app.ouilearn.ui.components.SetupPage
import app.ouilearn.ui.components.SetupTitle
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.TrainerCard
import app.ouilearn.ui.components.TrainerChoice
import app.ouilearn.ui.components.TrainerChoices
import app.ouilearn.ui.components.TrainerColumn
import app.ouilearn.ui.components.TrainerHeading
import app.ouilearn.ui.components.TrainerLayout
import app.ouilearn.ui.components.TrainerPage
import app.ouilearn.ui.components.TypedAnswer
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.asTallAsLetters
import app.ouilearn.ui.components.detailLine
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.familyLabel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.harder
import app.ouilearn.ui.components.infoItem
import app.ouilearn.ui.components.keepResult
import app.ouilearn.ui.components.missedHeading
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readWhole
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.rewardsItem
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.setupItem
import app.ouilearn.ui.components.studyToday
import app.ouilearn.ui.entry.addGrammarWord
import app.ouilearn.ui.entry.reportItem
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.PinButton
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_next
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.conj_again_badge
import app.ouilearn.ui.res.conj_change_setup
import app.ouilearn.ui.res.conj_count_right
import app.ouilearn.ui.res.family_help_trainer
import app.ouilearn.ui.res.family_near_levels
import app.ouilearn.ui.res.family_setup_help
import app.ouilearn.ui.res.family_setup_title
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
import app.ouilearn.ui.res.phrase_blank
import app.ouilearn.ui.res.phrase_card_constructions
import app.ouilearn.ui.res.phrase_card_every
import app.ouilearn.ui.res.phrase_card_expressions
import app.ouilearn.ui.res.phrase_card_linking
import app.ouilearn.ui.res.phrase_card_typed
import app.ouilearn.ui.res.phrase_choice_gloss
import app.ouilearn.ui.res.phrase_choice_yours
import app.ouilearn.ui.res.phrase_comes_back
import app.ouilearn.ui.res.phrase_constructions_title
import app.ouilearn.ui.res.phrase_day_another_construction
import app.ouilearn.ui.res.phrase_day_another_expression
import app.ouilearn.ui.res.phrase_day_another_linking
import app.ouilearn.ui.res.phrase_day_construction
import app.ouilearn.ui.res.phrase_day_expression
import app.ouilearn.ui.res.phrase_day_linking
import app.ouilearn.ui.res.phrase_day_open
import app.ouilearn.ui.res.phrase_ex_function
import app.ouilearn.ui.res.phrase_ex_function_help
import app.ouilearn.ui.res.phrase_ex_function_row
import app.ouilearn.ui.res.phrase_ex_gap
import app.ouilearn.ui.res.phrase_ex_gap_help
import app.ouilearn.ui.res.phrase_ex_in_french
import app.ouilearn.ui.res.phrase_ex_in_french_help
import app.ouilearn.ui.res.phrase_ex_meaning
import app.ouilearn.ui.res.phrase_ex_meaning_help
import app.ouilearn.ui.res.phrase_exercises_title
import app.ouilearn.ui.res.phrase_expressions_title
import app.ouilearn.ui.res.phrase_gaps_choose
import app.ouilearn.ui.res.phrase_gaps_choose_help
import app.ouilearn.ui.res.phrase_gaps_title
import app.ouilearn.ui.res.phrase_gaps_type
import app.ouilearn.ui.res.phrase_gaps_type_help
import app.ouilearn.ui.res.phrase_levels_for
import app.ouilearn.ui.res.phrase_levels_help
import app.ouilearn.ui.res.phrase_levels_help_mixed
import app.ouilearn.ui.res.phrase_levels_title
import app.ouilearn.ui.res.phrase_linking_title
import app.ouilearn.ui.res.phrase_loading
import app.ouilearn.ui.res.phrase_not_enough
import app.ouilearn.ui.res.phrase_one_kind
import app.ouilearn.ui.res.phrase_other_choices
import app.ouilearn.ui.res.phrase_q_function
import app.ouilearn.ui.res.phrase_q_gap
import app.ouilearn.ui.res.phrase_q_gap_type
import app.ouilearn.ui.res.phrase_q_in_french
import app.ouilearn.ui.res.phrase_q_meaning
import app.ouilearn.ui.res.phrase_results_all_right
import app.ouilearn.ui.res.phrase_round_size
import app.ouilearn.ui.res.phrase_round_title
import app.ouilearn.ui.res.phrase_see_results
import app.ouilearn.ui.res.phrase_sentence_used
import app.ouilearn.ui.res.phrase_study_all
import app.ouilearn.ui.res.phrase_type_missing
import app.ouilearn.ui.res.report_title_question
import app.ouilearn.ui.res.round_first_try
import app.ouilearn.ui.res.round_question_of
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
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
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What the learner answered: the [result] after any "Count it as right", and what they picked or typed. */
data class PhraseAnswer(val result: PhraseResult, val right: Boolean, val given: String)

/** The end of a round: first-try score and the phrases missed. */
data class PhraseResults(val right: Int, val total: Int, val missed: List<PhraseItem>)

/**
 * What a round is made of: the [seed] it is drawn with, the phrases at [levels] and those in [extra]
 * whatever their level, and the kinds of question. [first] asks [extra] before the rest, and [only]
 * leaves out every other phrase. With a [family] it asks only about that one's. [mixesAt] is the learner's
 * level when some come from the levels beside it ([LevelMix]), more of them once it is [done], and gaps are
 * typed up to [typeUpTo] only. [own] is false for a round that isn't what the trainer is set to.
 */
private data class RoundPlan(
    val seed: Int,
    val levels: Set<Level>,
    val exercises: Set<PhraseExercise>,
    val typeGaps: Boolean,
    val size: Int,
    val extra: Set<String> = emptySet(),
    val first: Boolean = false,
    val only: Set<String>? = null,
    val own: Boolean = true,
    val family: PhraseFamily? = null,
    val mixesAt: Level? = null,
    val done: Boolean = false,
    val typeUpTo: Level = Level.entries.last(),
) {
    fun saved(): List<String> = listOf(
        "$seed,$typeGaps,$size,$first,$own,${family?.name.orEmpty()},${mixesAt?.name.orEmpty()},$done,${typeUpTo.name}",
        levels.joinToString(",") { it.name },
        exercises.joinToString(",") { it.name },
        extra.joinToString("\n"),
        only?.joinToString("\n").orEmpty(),
    )

    companion object {
        const val PARTS = 5

        fun of(saved: List<String>): RoundPlan? {
            val (numbers, levels, exercises, extra, only) = saved
            val n = numbers.split(',')
            return RoundPlan(
                seed = n.getOrNull(0)?.toIntOrNull() ?: return null,
                levels = Level.entries.filter { it.name in levels.split(',') }.toSet(),
                exercises = PhraseExercise.entries.filter { it.name in exercises.split(',') }.toSet(),
                typeGaps = n.getOrNull(1).toBoolean(),
                size = n.getOrNull(2)?.toIntOrNull() ?: return null,
                extra = extra.lines().filter { it.isNotEmpty() }.toSet(),
                first = n.getOrNull(3).toBoolean(),
                only = only.lines().filter { it.isNotEmpty() }.toSet().ifEmpty { null },
                own = n.getOrNull(4).toBoolean(),
                family = PhraseFamily.entries.firstOrNull { it.name == n.getOrNull(5) },
                mixesAt = Level.entries.firstOrNull { it.name == n.getOrNull(6) },
                done = n.getOrNull(7).toBoolean(),
                typeUpTo = Level.entries.firstOrNull { it.name == n.getOrNull(8) } ?: Level.entries.last(),
            )
        }
    }
}

/** The share of a level's phrases that counts as all of them, for someone who has left out a few. */
private const val NEARLY_ALL = 0.98

class PhraseViewModel(
    val kind: PhraseKind,
    private val activityProgress: ActivityProgress,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val setup: PhraseSetup,
    private val appScope: CoroutineScope,
    private val study: StudyRepository,
    /** Told of every finished round. */
    private val finished: () -> Unit = {},
    /** Keeps how a round of the trainer's own choices went. */
    private val keepResult: (right: Int, asked: Int) -> Unit = { _, _ -> },
    family: PhraseFamily? = null,
) : ViewModel() {
    val choices: StateFlow<Map<PhraseKind, PhraseChoices>> = setup.choices

    /** The family rounds ask about, or null for every phrase. Kept for this visit only: it isn't one of the trainer's choices. */
    val family = MutableStateFlow(family)

    private val _items = MutableStateFlow<List<PhraseItem>?>(null)
    /** Every phrase this trainer has for the learner's region, at every level; null while loading. */
    val items: StateFlow<List<PhraseItem>?> = _items.asStateFlow()
    private var itemsRegion: Region? = null
    /** The kind of question pressed before the phrases were there, which starts once they are. */
    private var pressed: PhraseExercise? = null

    private val _own = MutableStateFlow<Set<String>>(emptySet())
    /** The small words, by id, that the learner has made a card for, of those the decks have none for. */
    val own: StateFlow<Set<String>> = _own.asStateFlow()
    /** Held while such cards are read or made: a second tap finds the first one's card, and a slow read can't hide it. */
    private val ownCards = Mutex()

    private val _level = MutableStateFlow(Level.A1)
    val level: StateFlow<Level> = _level.asStateFlow()

    private val _mixes = MutableStateFlow(false)
    /** Whether a round mixes in phrases of the levels beside the learner's, unless they chose what it asks about. */
    val mixes: StateFlow<Boolean> = _mixes.asStateFlow()
    private var levelDone = false
    /** The learner has started nearly every phrase of their level that has a card. */
    private var phrasesDone = false

    private var plan: RoundPlan? = null
    /** A round Android put away with the app, until the phrases it asks about are loaded. */
    private var kept: List<String>? = null
        set(value) {
            field = value
            _comingBack.value = value != null
        }
    private val _comingBack = MutableStateFlow(false)
    /** Whether such a round is still to come back. */
    val comingBack: StateFlow<Boolean> = _comingBack.asStateFlow()
    private var questions: List<Mixed<PhraseQuestion>> = emptyList()
    private val _round = MutableStateFlow(Round(0))
    /** Where the learner is in the round. */
    val round: StateFlow<Round> = _round.asStateFlow()
    private val _asked = MutableStateFlow<PhraseQuestion?>(null)
    /** The question on screen, its choices moved when it comes back. */
    val asked: StateFlow<PhraseQuestion?> = _asked.asStateFlow()
    private val _aside = MutableStateFlow<Aside?>(null)
    /** The mark of the question on screen when it is from another level than the learner's. */
    val aside: StateFlow<Aside?> = _aside.asStateFlow()
    private val _number = MutableStateFlow(0)
    /** Counts every question shown, so each one gets fresh input state. */
    val number: StateFlow<Int> = _number.asStateFlow()
    private val _answer = MutableStateFlow<PhraseAnswer?>(null)
    val answer: StateFlow<PhraseAnswer?> = _answer.asStateFlow()
    private val _results = MutableStateFlow<PhraseResults?>(null)
    val results: StateFlow<PhraseResults?> = _results.asStateFlow()
    private val _started = MutableStateFlow(false)
    val started: StateFlow<Boolean> = _started.asStateFlow()

    fun load(settings: Settings) {
        _level.value = settings.startLevel
        _mixes.value = settings.mixesAt != null
        levelDone = settings.levelDone
        if (itemsRegion == settings.region) {
            // Such a card can be made or deleted on the word's own page.
            viewModelScope.launch {
                readDone()
                ownCards.withLock { readOwn() }
            }
            return
        }
        itemsRegion = settings.region
        viewModelScope.launch {
            deckReady.first { it }
            val items = deck.trainers.phraseItems(kind, settings.region)
            readDone(items)
            _items.value = items
            kept?.let(::goOn)
            pressed?.takeIf { !_started.value && it in askable() }?.let(::start)
            pressed = null
            ownCards.withLock { readOwn() }
        }
    }

    private suspend fun readDone(items: List<PhraseItem> = _items.value.orEmpty()) {
        val cards = items.filter { it.card && it.level == _level.value }.map { it.id }
        phrasesDone = _mixes.value && cards.isNotEmpty() && deck.startedAmong(cards).size >= cards.size * NEARLY_ALL
    }

    private suspend fun readOwn() {
        val small = _items.value.orEmpty().filterNot { it.card }
        if (small.isEmpty()) return
        val terms = deck.own.termsWithCard(small.map { it.term })
        _own.value = small.filter { it.term in terms }.map { it.id }.toSet()
    }

    /** This trainer's choices, with the defaults for the learner's level where they left them alone. */
    fun choices(): PhraseChoices = setup.choices(kind).forLevel(kind, _level.value)

    fun update(change: (PhraseChoices) -> PhraseChoices) = setup.update(kind, change)

    /** The levels a round asks about, but for the few questions from beside them. A family has too few phrases to keep to one. */
    fun levels(all: List<PhraseItem>, choices: PhraseChoices): Set<Level> =
        choices.levelsFor(_level.value, all.map { it.level }.toSet(), mixed = _mixes.value && family.value == null)

    /** The phrases a round draws on, at the levels picked for this trainer and of the family picked. */
    fun pool(all: List<PhraseItem>, choices: PhraseChoices): PhrasePool = PhrasePool(all, levels(all, choices), family.value)

    /** How many questions a round starts with, 0 when nothing can be asked. A level or a family can have fewer phrases than a round has questions. */
    fun questionCount(all: List<PhraseItem>, choices: PhraseChoices): Int {
        val pool = pool(all, choices)
        return pool.drill(choices.exercises, choices.typeGaps).askable(pool.asked, atMost = choices.roundSize)
    }

    /** Every kind of question that can fill a round of its own from the phrases picked, in the order they are listed. */
    fun askable(): List<PhraseExercise> {
        val c = choices()
        val pool = pool(_items.value.orEmpty(), c)
        return PhraseChoices.exercisesFor(kind).sortedBy { it.ordinal }
            .filter { pool.drill(setOf(it), c.typeGaps).askable(pool.asked, atMost = PhraseDrill.LEAST_OF_ONE_KIND) == PhraseDrill.LEAST_OF_ONE_KIND }
    }

    /** A round of the trainer's choices, or of one kind of question ([exercise]) with the rest of them, which leaves them as they are. */
    fun start(exercise: PhraseExercise? = null) {
        if (_items.value == null) pressed = exercise
        begin(newPlan().let { if (exercise == null) it else it.copy(exercises = setOf(exercise), own = false) })
    }

    /**
     * A round with [ids] asked first, for a lesson's "Practise it" link. They join the learner's
     * selection for this round even at a level it leaves out, since the lesson has just taught them;
     * the trainer's choices stay as they were.
     */
    fun startFocused(ids: Set<String>) = begin(newPlan(mixed = false).copy(extra = ids, first = true, own = false, family = null))

    /** A round of the phrases just missed, with wrong choices from the whole selection. */
    fun practiseMissed() {
        val p = plan ?: return
        val missed = _results.value?.missed?.takeIf { it.isNotEmpty() } ?: return
        begin(p.copy(seed = Random.nextInt(), size = missed.size, only = missed.map { it.id }.toSet(), own = false))
    }

    fun again() {
        val p = plan ?: return start()
        val back = whole ?: p
        begin(back.copy(seed = Random.nextInt(), first = false))
    }

    private fun newPlan(mixed: Boolean = _mixes.value): RoundPlan {
        val c = choices()
        val level = _level.value
        val all = _items.value.orEmpty()
        val plan = RoundPlan(Random.nextInt(), levels(all, c), c.exercises, c.typeGaps, c.roundSize, own = family.value == null, family = family.value)
        if (!mixed) return plan.copy(levels = c.levelsFor(level, all.map { it.level }.toSet()))
        if (family.value != null || c.levelsPicked) return plan
        return plan.copy(
            levels = setOf(LevelMix.easier(level), level, LevelMix.harder(level)),
            mixesAt = level,
            done = levelDone || phrasesDone,
            // A harder one is chosen, unless the learner said that they want to type.
            typeUpTo = if (c.typeGapsPicked) plan.typeUpTo else level,
        )
    }

    /** The round before the learner practised only what they missed, which **Another round** goes back to. */
    private var whole: RoundPlan? = null

    private fun questions(plan: RoundPlan): List<Mixed<PhraseQuestion>> {
        val all = _items.value ?: return emptyList()
        val pool = PhrasePool(all, plan.levels, plan.family, plan.extra)
        val drill = pool.drill(plan.exercises, plan.typeGaps, plan.typeUpTo)
        if (drill.isEmpty) return emptyList()
        val mixesAt = plan.mixesAt
        if (mixesAt != null && plan.only == null) return pool.mixed(drill, mixesAt, plan.size, plan.done, Random(plan.seed))
        return drill.round(plan.size, Random(plan.seed), only = plan.only ?: pool.asked, first = if (plan.first) plan.extra else emptySet())
            .map { q -> Mixed(q, mixesAt?.let { LevelMix.aside(q.item.level, it) }) }
    }

    private fun begin(plan: RoundPlan) {
        val questions = questions(plan)
        if (questions.isEmpty()) return
        this.plan = plan
        if (plan.only == null) whole = plan
        this.questions = questions
        _round.value = Round(questions.size, Round.AT_THE_END)
        _results.value = null
        _started.value = true
        show()
    }

    /** The round as text, for [restore] once Android has closed the app. Empty without one. */
    fun saved(): List<String> {
        kept?.let { return it }
        val p = plan?.takeIf { _started.value } ?: return emptyList()
        val r = _round.value
        return p.saved() + (whole ?: p).saved() + listOf(
            questions.joinToString("\n") { it.question.item.id },
            "${r.index},${r.right},${_results.value != null}",
            r.order.joinToString(","),
            r.missed.joinToString(","),
            r.putRight.joinToString(","),
            _answer.value?.let { "${it.result.name}|${it.right}|${it.given}" }.orEmpty(),
        )
    }

    fun restore(saved: List<String>) {
        if (_started.value || saved.size != RoundPlan.PARTS * 2 + 6) return
        if (_items.value == null) kept = saved else goOn(saved)
    }

    private fun goOn(saved: List<String>) {
        kept = null
        val p = RoundPlan.of(saved.take(RoundPlan.PARTS)) ?: return
        val state = saved.drop(RoundPlan.PARTS * 2)
        val again = questions(p)
        // An update may have changed the phrases, and then the round is another one.
        if (again.isEmpty() || again.joinToString("\n") { it.question.item.id } != state[0]) return
        fun numbers(text: String) = text.split(',').mapNotNull { it.toIntOrNull() }
        val (index, right, over) = state[1].split(',')
        plan = p
        whole = RoundPlan.of(saved.subList(RoundPlan.PARTS, RoundPlan.PARTS * 2))
        questions = again
        _round.value = Round(again.size, Round.AT_THE_END, numbers(state[2]), index.toIntOrNull() ?: 0, right.toIntOrNull() ?: 0, numbers(state[3]), numbers(state[4]))
        _started.value = true
        if (over.toBoolean()) {
            _results.value = results()
            return
        }
        show()
        val answer = state[5].split('|', limit = 3)
        if (answer.size == 3) _answer.value = PhraseAnswer(PhraseResult.valueOf(answer[0]), answer[1].toBoolean(), answer[2])
    }

    private fun results() = _round.value.let { round -> PhraseResults(round.right, round.size, round.missed.map { questions[it].question.item }.distinctBy { it.id }) }

    fun stop() {
        _started.value = false
        _asked.value = null
        _aside.value = null
        _answer.value = null
        _results.value = null
    }

    fun answer(given: String, strictAccents: Boolean) {
        val current = _asked.value ?: return
        if (_answer.value != null) return
        val result = PhraseDrill.check(current, given, strictAccents)
        val right = result != PhraseResult.Wrong
        _round.update { it.answer(right) }
        _answer.value = PhraseAnswer(result, right, given)
        if (right && !_round.value.isRepeat) activityProgress.recordPhraseRight(kind)
    }

    /** A typed gap the check didn't accept that the learner says was right. */
    fun overrule() {
        val previous = _answer.value ?: return
        if (previous.right) return
        _round.update { it.overrule() }
        _answer.value = previous.copy(right = true)
        if (!_round.value.isRepeat) activityProgress.recordPhraseRight(kind)
    }

    fun next() {
        if (_answer.value == null) return
        val round = _round.value
        if (round.isLast) {
            _answer.value = null
            _asked.value = null
            _results.value = results()
            finished()
            if (plan?.own == true) keepResult(round.right, round.size)
            return
        }
        _round.value = round.next(questions.map { it.aside }.harder)
        show()
    }

    private fun show() {
        val round = _round.value
        val (question, aside) = round.current?.let(questions::get) ?: return
        _answer.value = null
        _number.value = _number.value + 1
        _aside.value = aside
        _asked.value = if (round.isRepeat) question.reshuffled(Random((plan?.seed ?: 0) + round.index)) else question
    }

    /**
     * Puts the phrases first among the new cards. A small word the decks have no card for gets
     * one of its own, or its card back if the learner had ignored it.
     */
    fun add(items: Collection<PhraseItem>) {
        appScope.launch {
            study.prioritiseAll(items.filter { it.card }.map { it.id })
            val small = items.filterNot { it.card }
            if (small.isEmpty()) return@launch
            ownCards.withLock {
                readOwn()
                val words = deck.finder.wordMarker().allGrammarWords().associateBy { it.id }
                for (item in small) {
                    if (item.id in _own.value) continue
                    val ignored = deck.own.idForTerm(item.term)
                    if (ignored != null) study.prioritise(ignored) else addGrammarWord(words[item.id] ?: continue, deck, study)
                    _own.update { it + item.id }
                }
            }
        }
    }
}

/**
 * One of the three phrase trainers: a first page with a round to start and a phrase worth keeping,
 * every choice behind **Change**, then rounds of questions, each ending with the score and the
 * phrases missed.
 */
@Composable
fun PhraseScreen(
    kind: PhraseKind,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit = {},
    onOpenGrammar: (String) -> Unit = {},
    focus: Set<String> = emptySet(),
    family: PhraseFamily? = null,
) {
    val container = appContainer()
    // Outlives the page's view model when Android closes the app meanwhile.
    var picked by rememberSaveable { mutableStateOf(family?.name) }
    val vm = appViewModel(key = "phrases-${kind.name}") {
        val start = PhraseFamily.entries.firstOrNull { f -> f.name == picked && f.group.type in kind.types }
        PhraseViewModel(kind, it.activityProgress, it.deck, it.deckReady, it.phraseSetup, it.scope, it.study, { it.lastActivity.finished(ActivityKind.Phrases, kind.name) }, { right, asked -> it.keepResult(Trainer.of(kind), right, asked) }, start)
    }
    val settings by container.settingsState.collectAsStateWithLifecycle()
    val started by vm.started.collectAsStateWithLifecycle()
    val asked by vm.asked.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    var changing by rememberSaveable { mutableStateOf(false) }
    QuietAfterwards()
    KeepRound(vm::saved, vm::restore)
    LaunchedEffect(settings?.region, settings?.startLevel, settings?.mixLevels, settings?.finishedLevels) { settings?.let { vm.load(it) } }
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
    // The page stays empty until a round that starts by itself is there: its first page would only flash by.
    val comingBack by vm.comingBack.collectAsStateWithLifecycle()
    val starting = !started && (comingBack || focus.isNotEmpty() && !focusUsed)
    ComeInWith(ready = !starting)

    val leave = {
        when {
            started -> {
                changing = false
                vm.stop()
            }
            changing -> changing = false
            else -> onBack()
        }
    }
    val change = {
        vm.stop()
        changing = true
    }

    TrainerColumn(starts = !started && !changing && !starting) {
        PageScaffold(
            topBar = {
                if (started) {
                    val round by vm.round.collectAsStateWithLifecycle()
                    val report = asked?.let { q ->
                        reportItem(
                            "Phrases",
                            "${q.item.term} (${q.exercise.name}): ${q.example?.fr ?: q.item.meaning}",
                            "${kind.name}|${q.item.id}|${q.exercise.name}",
                            Res.string.report_title_question,
                            CardProblem.forQuestions,
                        )
                    }
                    RoundBar(
                        stringResource(kind.title),
                        onClose = leave,
                        place = if (results != null) null else RoundPlace.Question(round.index + 1, round.length),
                        menu = listOfNotNull(setupItem(change), report, rewardsItem(), infoItem(kind.info)),
                    )
                } else {
                    BackBar(stringResource(kind.title), onBack = leave) { InfoButton(kind.info) }
                }
            },
        ) { padding ->
            val s = settings ?: return@PageScaffold
            if (starting) return@PageScaffold StillReading(padding)
            if (!started && !changing) {
                Start(vm, kind, padding, s, onChange = { changing = true }, open)
                return@PageScaffold
            }
            val done = results
            CentredColumn(padding, Modifier.imePadding(), overview = if (started && done == null) { { QuestionStatus(vm, change) } } else null, halves = started) {
                when {
                    !started -> Setup(vm, kind) { choice ->
                        picked = choice?.name
                        vm.family.value = choice
                    }
                    done != null -> Results(vm, done, s, open, onDone = leave)
                    else -> Question(vm, s, open)
                }
            }
        }
    }
    app.ouilearn.ui.platform.BackHandler(enabled = started || changing) { leave() }
}

internal val PhraseKind.title: StringResource
    get() = when (this) {
        PhraseKind.Expressions -> Res.string.phrase_expressions_title
        PhraseKind.Constructions -> Res.string.phrase_constructions_title
        PhraseKind.LinkingWords -> Res.string.phrase_linking_title
    }

private val PhraseKind.counted: PluralStringResource
    get() = when (this) {
        PhraseKind.Expressions -> Res.plurals.phrase_card_expressions
        PhraseKind.Constructions -> Res.plurals.phrase_card_constructions
        PhraseKind.LinkingWords -> Res.plurals.phrase_card_linking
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

/** The first page: what a round will ask, one kind of question to start at once, and a phrase of the learner's level. */
@Composable
private fun Start(vm: PhraseViewModel, kind: PhraseKind, padding: PaddingValues, settings: Settings, onChange: () -> Unit, onOpen: (PhraseItem) -> Unit) {
    val items by vm.items.collectAsStateWithLifecycle()
    val choiceMap by vm.choices.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    val saved = choiceMap[kind] ?: PhraseChoices.defaults(kind)
    val choices = saved.forLevel(kind, level)
    val family by vm.family.collectAsStateWithLifecycle()
    val mixes by vm.mixes.collectAsStateWithLifecycle()
    val levels = remember(items, choices, level, family, mixes) { vm.levels(items.orEmpty(), choices) }
    val pool = remember(items, choices, level, family, mixes) { vm.pool(items.orEmpty(), choices) }
    val asks = remember(items, choices, level, family, mixes) { vm.questionCount(items.orEmpty(), choices) }
    val ready = asks > 0
    val askable = remember(items, choices, level, family, mixes) { if (items == null) PhraseChoices.exercisesFor(kind).sortedBy { it.ordinal } else vm.askable() }
    val result = settings.trainerResults[Trainer.of(kind)].takeIf { family == null }
    val questionCount = if (ready) asks else choices.roundSize
    val totals by appContainer().activityProgress.totals.collectAsStateWithLifecycle()
    val today = studyToday()
    val phrases = remember(items, level, today) { items?.let { phrasesOfTheDay(it, level, today) } ?: List(MOST_PHRASES) { null } }
    val every = choices.exercises.size == PhraseChoices.exercisesFor(kind).size
    val questions: @Composable (Dp) -> Unit = { top ->
        if (askable.isNotEmpty()) {
            TrainerHeading(stringResource(Res.string.phrase_one_kind), top = top)
            TrainerChoices(
                askable.map { exercise ->
                    val (name, help) = exerciseLabel(exercise)
                    TrainerChoice(stringResource(name), stringResource(if (exercise == PhraseExercise.Function) Res.string.phrase_ex_function_row else help)) { vm.start(exercise) }
                },
            )
        }
    }
    TrainerPage(
        padding,
        card = {
            TrainerCard(
                title = pluralStringResource(
                    kind.counted,
                    questionCount, questionCount,
                ),
                lines = listOf(detailLine(
                    family?.let { familyLabel(it) },
                    levelSpan(if (items == null) levels else pool.levels).ifEmpty { null },
                    if (every) {
                        stringResource(Res.string.phrase_card_every)
                    } else {
                        choices.exercises.sortedBy { it.ordinal }.map { stringResource(exerciseLabel(it).first).replaceFirstChar(Char::lowercase) }.joinToString(", ")
                    },
                    if (choices.typeGaps && PhraseExercise.Gap in choices.exercises) stringResource(Res.string.phrase_card_typed) else null,
                )),
                onStart = { vm.start() },
                onChange = onChange,
                result = result,
                ready = ready,
                loading = items == null,
                problem = if (items != null && !ready) stringResource(Res.string.phrase_not_enough) else null,
            )
        },
        choices = { layout ->
            if (layout == TrainerLayout.Large) {
                // Two columns of phrases, each as long as its own phrases make it.
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                    repeat(2) { column ->
                        Column(Modifier.weight(1f).readWhole()) {
                            phrases.filterIndexed { i, _ -> i % 2 == column }.forEachIndexed { i, item ->
                                PhraseOfTheDay(item, kind, another = column + i > 0, settings, onOpen, top = if (i == 0) 0.dp else Spacing.m)
                            }
                        }
                    }
                }
                return@TrainerPage
            }
            val columns = layout == TrainerLayout.Two
            questions(if (columns) 0.dp else Spacing.m)
            // The questions are shorter than the card with two phrases under it, so the third evens the columns out.
            if (columns) phrases.drop(2).take(1).forEach { PhraseOfTheDay(it, kind, another = true, settings, onOpen) }
        },
        worth = { layout ->
            if (layout == TrainerLayout.Large) questions(Spacing.m)
            else phrases.take(if (layout == TrainerLayout.Two) 2 else 1).forEachIndexed { i, item -> PhraseOfTheDay(item, kind, another = i > 0, settings, onOpen) }
        },
    )
}

/** « A2–B1 » for levels next to each other, and « A1, C2 » for others. */
internal fun levelSpan(levels: Set<Level>): String {
    val sorted = levels.sorted()
    val together = sorted.size > 1 && sorted.last().ordinal - sorted.first().ordinal == sorted.size - 1
    return if (together) "${sorted.first()}–${sorted.last()}" else sorted.joinToString(", ")
}

/**
 * Phrases with an example at the learner's [level], or the nearest one that has any, others each [day].
 * The first is the only one on a phone. Those after it are far from it in the list, so that tomorrow
 * doesn't bring one of them again.
 */
internal fun phrasesOfTheDay(items: List<PhraseItem>, level: Level, day: Long): List<PhraseItem> {
    val shown = items.filter { item -> item.card && item.examples.any { it.hasGap } }
    val near = shown.map { it.level }.toSet().minByOrNull { kotlin.math.abs(it.ordinal - level.ordinal) } ?: return emptyList()
    // In an order of its own, since the deck lists its phrases by subject.
    val order = shown.filter { it.level == near }.sortedBy { it.id }.shuffled(Random(DAY_SEED))
    val count = minOf(PHRASES_A_DAY, order.size)
    val step = order.size / count
    // The first three are the same on any page, and those only a large window shows come from between them.
    val places = List(count) { it * step } + List(count) { it * step + step / 2 } + List(count) { it * step + step / 4 }
    return places.map { order[(day + it).mod(order.size)] }.distinct().take(MOST_PHRASES)
}

/** How many phrases a page in two columns shows, and how many a large window does. */
private const val PHRASES_A_DAY = 3
private const val MOST_PHRASES = 8

private const val DAY_SEED = 1

/** About how high the panel of a phrase is. */
private val PHRASE_HEIGHT = 150.dp

/** One of the day's phrases under its heading, with the way to its card, or its place until it is read. */
@Composable
private fun PhraseOfTheDay(item: PhraseItem?, kind: PhraseKind, another: Boolean, settings: Settings, onOpen: (PhraseItem) -> Unit, top: Dp = Spacing.m) {
    val heading = when (kind) {
        PhraseKind.Expressions -> if (another) Res.string.phrase_day_another_expression else Res.string.phrase_day_expression
        PhraseKind.Constructions -> if (another) Res.string.phrase_day_another_construction else Res.string.phrase_day_construction
        PhraseKind.LinkingWords -> if (another) Res.string.phrase_day_another_linking else Res.string.phrase_day_linking
    }
    if (item == null) {
        TrainerHeading(stringResource(heading), stringResource(Res.string.phrase_day_open), top, waiting = true)
        NotePanelToCome(PHRASE_HEIGHT)
        return
    }
    TrainerHeading(stringResource(heading), stringResource(Res.string.phrase_day_open), top) { onOpen(item) }
    PhrasePanel(item, settings)
}

/** A phrase with its meaning and one example, on yellow. The speaker reads the phrase, then the example. */
@Composable
private fun PhrasePanel(item: PhraseItem, settings: Settings) {
    val container = appContainer()
    val example = item.examples.first { it.hasGap }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    NotePanel(
        french = { FrenchHeading(fr(item.term)) },
        onListen = { container.speaker.speak("${item.term}. ${example.fr}", settings) },
        pin = { PinButton(item.term, listOf(en(item.meaning), fr(example.fr), en(example.en)).joinToString("\n"), NotePage(NoteLinkKind.Entry, item.id)) },
    ) {
        Text(en(item.meaning), color = quiet)
        FrenchText(highlighted(example), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true, modifier = Modifier.padding(top = Spacing.s))
        Text(en(example.en), color = quiet)
    }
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
private fun Setup(vm: PhraseViewModel, kind: PhraseKind, onFamily: (PhraseFamily?) -> Unit) {
    val all by vm.items.collectAsStateWithLifecycle()
    val choiceMap by vm.choices.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    val choices = (choiceMap[kind] ?: PhraseChoices.defaults(kind)).forLevel(kind, level)
    val items = all
    val byLevel = items.orEmpty().groupingBy { it.level }.eachCount()
    val family by vm.family.collectAsStateWithLifecycle()
    val mixes by vm.mixes.collectAsStateWithLifecycle()
    val levels = remember(items, choices, level, family, mixes) { vm.levels(items.orEmpty(), choices) }
    val ready = remember(items, choices, level, family, mixes) { items != null && vm.questionCount(items, choices) > 0 }
    val families = PhraseFamily.entries.filter { it.group.type in kind.types }
    SetupPage(ready, onStart = { vm.start() }, problem = if (items != null && !ready) stringResource(Res.string.phrase_not_enough) else null) {
        if (families.isNotEmpty()) {
            SetupTitle(stringResource(Res.string.family_setup_title))
            Text(stringResource(Res.string.family_setup_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val counts = remember(items) { items?.flatMap { it.families }?.groupingBy { FamilyChoice(it) }?.eachCount() }
            FamilyChip(family?.let(::FamilyChoice), families, counts, stringResource(Res.string.family_help_trainer)) { onFamily(it?.family) }
            val joined = remember(items, choices, level, family, mixes) { vm.pool(items.orEmpty(), choices).levels - levels }
            if (family != null && joined.isNotEmpty()) {
                Text(stringResource(Res.string.family_near_levels, levelSpan(joined)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SetupTitle(stringResource(Res.string.phrase_exercises_title))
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
            SetupTitle(stringResource(Res.string.phrase_gaps_title))
            OptionRow(stringResource(Res.string.phrase_gaps_choose), stringResource(Res.string.phrase_gaps_choose_help), !choices.typeGaps) {
                vm.update { it.copy(typeGaps = false, typeGapsPicked = true) }
            }
            OptionRow(stringResource(Res.string.phrase_gaps_type), stringResource(Res.string.phrase_gaps_type_help), choices.typeGaps) {
                vm.update { it.copy(typeGaps = true, typeGapsPicked = true) }
            }
        }
        SetupTitle(stringResource(Res.string.phrase_levels_title))
        Text(stringResource(if (mixes && family == null) Res.string.phrase_levels_help_mixed else Res.string.phrase_levels_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (items == null) {
            Text(stringResource(Res.string.phrase_loading), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Level.entries.filter { it in byLevel }.forEach { l ->
            val checked = l in levels
            val count = byLevel[l] ?: 0
            CheckRow(l.name, pluralStringResource(kind.counted, count, grouped(count)), checked, enabled = !checked || levels.size > 1) { on ->
                vm.update { it.copy(levels = if (on) levels + l else levels - l, levelsPicked = true) }
            }
        }
        if (choices.levelsPicked && (mixes || levels != PhraseDrill.defaultLevels(level, byLevel.keys))) {
            TextButton(onClick = { vm.update { it.copy(levelsPicked = false) } }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.phrase_levels_for, level.name))
            }
        }
        SetupTitle(stringResource(Res.string.phrase_round_title))
        PhraseDrill.ROUND_SIZES.forEach { size ->
            OptionRow(pluralStringResource(Res.plurals.phrase_round_size, size, size), null, choices.roundSize == size) {
                vm.update { it.copy(roundSize = size) }
            }
        }
    }
}

/** The question's number in the corner panel of a wide page, with the way back to the setup. */
@Composable
private fun QuestionStatus(vm: PhraseViewModel, onSetup: () -> Unit) {
    val round by vm.round.collectAsStateWithLifecycle()
    RoundOverview(stringResource(Res.string.round_question_of, round.index + 1, round.length), progress = round.index.toFloat() / round.length.coerceAtLeast(1)) {
        OutlinedButton(onClick = onSetup, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.conj_change_setup))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Question(vm: PhraseViewModel, settings: Settings, onOpen: (PhraseItem) -> Unit) {
    val container = appContainer()
    val asked by vm.asked.collectAsStateWithLifecycle()
    val aside by vm.aside.collectAsStateWithLifecycle()
    val answer by vm.answer.collectAsStateWithLifecycle()
    val number by vm.number.collectAsStateWithLifecycle()
    val round by vm.round.collectAsStateWithLifecycle()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    val own by vm.own.collectAsStateWithLifecycle()
    val feedback = rememberHaptics(settings.haptics)
    val q = asked ?: return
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

    fun submit(given: String) = vm.answer(given, settings.strictAccents)

    AnswerKeys(
        count = if (q.typed) 0 else q.choices.size,
        choosing = answer == null,
        onChoose = { submit(q.choices[it]) },
        onNext = vm::next,
    )
    CompositionLocalProvider(LocalAside provides aside) { QuestionPage(
        key = number,
        answered = answer != null,
        onNext = vm::next,
        feedback = {
            answer?.let { a ->
                val item = q.item
                val added = item.id in inQueue || item.id in own
                Feedback(
                    q, a,
                    firstTry = !round.isRepeat,
                    onListen = { speak(item.term) },
                    countRight = if (!a.right && q.typed && a.given.isNotBlank()) AnswerLink(stringResource(Res.string.conj_count_right), onClick = vm::overrule) else null,
                    add = AnswerLink(stringResource(if (added) Res.string.gender_in_fsrs else Res.string.word_add), done = added) { vm.add(listOf(item)) },
                    open = AnswerLink(stringResource(Res.string.action_open_entry)) { onOpen(item) },
                    next = stringResource(if (round.isLast) Res.string.phrase_see_results else Res.string.action_next),
                    onNext = vm::next,
                )
            }
        },
        typed = q.typed,
        ask = {
            Prompt(q, repeat = round.isRepeat, answered = answer != null, onSpeak = speak)
        },
    ) {
        if (q.typed) {
            TypedAnswer(number, stringResource(Res.string.phrase_type_missing), open = answer == null, onShow = { submit(" ") }, onCheck = ::submit)
        } else {
            q.choices.forEachIndexed { index, choice ->
                val right = answer != null && choice in q.right
                AnswerChoice(choiceText(q, choice), index, answered = answer != null, right = right, wrong = answer != null && !right && choice == answer?.given, french = q.answersInFrench) { submit(choice) }
            }
        }
    } }
}

private val PhraseQuestion.answersInFrench get() = exercise == PhraseExercise.InFrench || exercise == PhraseExercise.Gap

@Composable
private fun choiceText(q: PhraseQuestion, choice: String): String = when (q.exercise) {
    PhraseExercise.Meaning -> en(choice)
    PhraseExercise.Function -> functionLabel(choice)
    PhraseExercise.InFrench, PhraseExercise.Gap -> fr(choice)
}

@Composable
private fun Prompt(q: PhraseQuestion, repeat: Boolean, answered: Boolean, onSpeak: (String) -> Unit) {
    val example = q.example
    val gap = q.exercise == PhraseExercise.Gap
    if (gap && example == null) return
    val shown = when {
        gap -> withBlank(example!!, stringResource(Res.string.phrase_blank))
        q.exercise == PhraseExercise.InFrench -> en(q.item.meaning)
        else -> fr(q.item.term)
    }
    // A word with one job is shown at work; with several, the example might show another job than the
    // one offered among the choices.
    val atWork = example?.takeIf { q.exercise == PhraseExercise.Function && q.item.functions.size == 1 && it.hasGap }
    Ask(
        line = stringResource(
            when (q.exercise) {
                PhraseExercise.Meaning -> Res.string.phrase_q_meaning
                PhraseExercise.InFrench -> Res.string.phrase_q_in_french
                PhraseExercise.Gap -> if (q.typed) Res.string.phrase_q_gap_type else Res.string.phrase_q_gap
                PhraseExercise.Function -> Res.string.phrase_q_function
            },
        ),
        asked = shown,
        onListen = if (gap || q.exercise == PhraseExercise.InFrench) null else { { onSpeak(q.item.term) } },
        tags = {
            if (LocalAside.current == null) Tag(q.item.level.name, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            if (repeat) {
                Tag(stringResource(Res.string.conj_again_badge), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
            }
        },
        under = when {
            gap -> {
                { CentredLine(en(example!!.en), MaterialTheme.typography.bodyMedium) }
            }
            atWork != null -> {
                {
                    val sentence = highlighted(atWork)
                    val style = ExampleStyle.copy(fontFamily = LocalCardFont.current, textAlign = TextAlign.Center)
                    FrenchText(sentence, style, answered = answered, modifier = Modifier.asTallAsLetters(sentence.text, style, balanced = true))
                }
            }
            else -> null
        },
    ) { style ->
        when {
            gap && answered -> FrenchText(highlighted(example!!), style, answered = true)
            gap -> {
                // Read aloud with a pause for the gap rather than the underscores.
                val spoken = saidInFrench(withBlank(example!!, " … "))
                Text(shown, style = style, modifier = Modifier.clearAndSetSemantics { text = spoken })
            }
            q.exercise == PhraseExercise.InFrench -> Text(shown, style = style)
            else -> FrenchText(shown, style, answered)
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
        links = listOfNotNull(add, countRight, showOthers, open),
        asked = !good && answer.given.isBlank(),
    ) {
        if (q.typed && answer.result == PhraseResult.AlsoRight) {
            Text(stringResource(Res.string.phrase_sentence_used, fr(q.example?.missing.orEmpty())), style = MaterialTheme.typography.bodySmall)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FrenchText(fr(q.item.term), MaterialTheme.typography.titleMedium.copy(fontFamily = LocalCardFont.current), answered = true)
            Text(en(q.item.meaning), style = MaterialTheme.typography.bodyMedium)
            if (q.item.functions.isNotEmpty()) {
                Text(q.item.functions.sortedBy { it.ordinal }.map { functionLabel(it.name) }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            }
        }
        picked.forEach { YourChoice(q, it) }
        q.item.note?.let { Text(fr(it), style = MaterialTheme.typography.bodySmall) }
        // A gap's sentence is whole again in the question above.
        q.example?.takeIf { q.exercise != PhraseExercise.Gap }?.let { ex ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FrenchText(highlighted(ex), exampleStyle, answered = true)
                Text(en(ex.en), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (!good && q.typed && answer.given.isNotBlank()) {
            Text(stringResource(Res.string.mistakes_you_answered, fr(answer.given)), style = MaterialTheme.typography.bodySmall)
        }
        if (othersShown) {
            Text(stringResource(Res.string.phrase_other_choices), style = MaterialTheme.typography.labelLarge)
            rest.forEach { ChoiceGloss(q, it) }
        }
        if (!good && firstTry) Text(stringResource(Res.string.phrase_comes_back), style = MaterialTheme.typography.bodySmall)
    }
}

/** The wrong [choice] the learner made, with what it is, so it doesn't read as one more meaning of the right phrase. */
@Composable
private fun YourChoice(q: PhraseQuestion, choice: String) {
    val gloss = q.glosses.getValue(choice)
    val line = when (q.exercise) {
        PhraseExercise.Meaning -> stringResource(Res.string.phrase_choice_yours, en(choice), fr(gloss))
        PhraseExercise.Function -> stringResource(Res.string.phrase_choice_yours, functionLabel(choice), fr(gloss))
        else -> stringResource(Res.string.phrase_choice_yours, fr(choice), en(gloss))
    }
    Text(line, style = MaterialTheme.typography.bodySmall)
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
    EndSound(settings)
    EndPage(
        foot = { EndChoices(if (results.missed.isEmpty()) null else ({ vm.practiseMissed() }), { vm.again() }, onDone) },
    ) {
        EndScore(results.right, results.total, stringResource(if (results.missed.isEmpty()) Res.string.phrase_results_all_right else Res.string.round_first_try))
        ReviewList(
            missedHeading(results.missed.size),
            results.missed.map { item ->
                val added = item.id in inQueue || item.id in own
                ReviewItem(
                    AnnotatedString(fr(item.term)), en(item.meaning),
                    onOpen = { onOpen(item) },
                    end = { AddButton(added) { vm.add(listOf(item)) } },
                )
            },
            // The button that adds them all. Its room stays once it is gone, so no row goes with it.
            below = if (results.missed.size > 1) 60.dp else 0.dp,
        )
        val toAdd = results.missed.filter { it.id !in inQueue && it.id !in own }
        if (toAdd.size > 1) {
            FilledTonalButton(onClick = { vm.add(toAdd) }, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.phrase_study_all))
            }
        }
    }
}
