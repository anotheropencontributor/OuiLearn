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

import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.text
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.deck.Region
import app.ouilearn.core.phrases.PhraseDrill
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
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.PhraseChoices
import app.ouilearn.data.PhraseSetup
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyRepository
import app.ouilearn.ui.components.harder
import app.ouilearn.ui.components.keepResult
import app.ouilearn.ui.entry.addGrammarWord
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
