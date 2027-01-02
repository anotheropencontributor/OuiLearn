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

package app.ouilearn.ui.conjugation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.conjugation.ConjugationMode
import app.ouilearn.core.conjugation.ConjugationQuestion
import app.ouilearn.core.conjugation.ConjugationResult
import app.ouilearn.core.conjugation.ConjugationSession
import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.conjugation.SessionQuestion
import app.ouilearn.core.conjugation.TensesBeside
import app.ouilearn.core.conjugation.TranslationDirection
import app.ouilearn.core.conjugation.VerbMeanings
import app.ouilearn.core.conjugation.VerbOfTheDay
import app.ouilearn.core.conjugation.VerbSource
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Example
import app.ouilearn.core.deck.Level
import app.ouilearn.core.practice.Aside
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbConjugation
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.Choosing
import app.ouilearn.data.ConjugationChoices
import app.ouilearn.data.ConjugationSetup
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyRepository
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.components.en
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The question on screen, numbered so each one gets fresh input state. With [options], the answer is one of them rather than typed. [aside] marks a tense of the level below or above. */
data class AskedQuestion(val asked: SessionQuestion, val number: Int, val options: List<String>? = null, val aside: Aside? = null) {
    val question: ConjugationQuestion get() = asked.question
    /** False when it came back after a miss: it earns no point. */
    val firstTry: Boolean get() = asked.firstTry
}

/** How the learner answered: [right] after any override, and what they typed or chose, unless they turned a card. */
data class Answer(val result: ConjugationResult, val right: Boolean, val typed: String?)

/** How a round with an end went, and the forms missed the first time. */
data class ConjugationEnd(val right: Int, val asked: Int, val missed: List<ConjugationQuestion>)

/** A verb written out in full: its [table], an [example] from its card, and where it comes from. */
data class WrittenVerb(val verb: ConjugationVerb, val table: VerbConjugation, val example: Example?, val source: VerbSource)

/**
 * [keepResult] is told how the learner's own choice went, but not a single tense or a lesson's practice.
 * [finished] is told of every round. [beginsVerbs] says whether the learner has yet to meet the forms of a verb.
 */
class ConjugationViewModel(
    private val activityProgress: ActivityProgress,
    private val conjugationSetup: ConjugationSetup,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val appScope: CoroutineScope,
    private val study: StudyRepository,
    private val finished: () -> Unit = {},
    private val beginsVerbs: suspend () -> Boolean = { false },
    private val keepResult: (right: Int, asked: Int) -> Unit = { _, _ -> },
) : ViewModel() {
    val choices: StateFlow<ConjugationChoices> = conjugationSetup.choices

    private val _verbs = MutableStateFlow<List<ConjugationVerb>?>(null)
    val verbs: StateFlow<List<ConjugationVerb>?> = _verbs.asStateFlow()
    private var verbsKey: String? = null
    private var loading: Job? = null
    private var writing: Job? = null
    private var allVerbs: List<ConjugationVerb>? = null
    private var meanings = VerbMeanings.NONE
    private val _ready = MutableStateFlow(false)
    /** Whether questions can be asked. The first page shows once [verbs] are there, a moment before. */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    /** Every verb the trainer knows, at any level, for looking one up. */
    val everyVerb: List<ConjugationVerb> get() = allVerbs.orEmpty()

    private val _written = MutableStateFlow<WrittenVerb?>(null)
    /** The verb of the day, or null while it is looked for. */
    val written: StateFlow<WrittenVerb?> = _written.asStateFlow()

    private var session: ConjugationSession? = null
    private var asks: Asks? = null
    private var kept: List<String>? = null
    private val _asked = MutableStateFlow<AskedQuestion?>(null)
    val asked: StateFlow<AskedQuestion?> = _asked.asStateFlow()
    private val _answer = MutableStateFlow<Answer?>(null)
    val answer: StateFlow<Answer?> = _answer.asStateFlow()
    private val _score = MutableStateFlow(0 to 0)
    val score: StateFlow<Pair<Int, Int>> = _score.asStateFlow()
    private val _place = MutableStateFlow<Pair<Int, Int>?>(null)
    /** Which question this is, and of how many with those that come back; null in a round without an end. */
    val place: StateFlow<Pair<Int, Int>?> = _place.asStateFlow()
    private val _started = MutableStateFlow(false)
    val started: StateFlow<Boolean> = _started.asStateFlow()
    private val _end = MutableStateFlow<ConjugationEnd?>(null)
    val end: StateFlow<ConjugationEnd?> = _end.asStateFlow()
    private val _ranOut = MutableStateFlow(false)
    val ranOut: StateFlow<Boolean> = _ranOut.asStateFlow()

    /** Forms the learner made cards for in this session, by their French text. */
    private val _made = MutableStateFlow<Set<String>>(emptySet())
    val made: StateFlow<Set<String>> = _made.asStateFlow()
    private var askedCount = 0
    private var drill: ConjugationDrill? = null

    /** The verbs the learner has a card of, as it was when the page opened. */
    private var startedVerbs: Set<String> = emptySet()

    /** The learner has asked to type the rest of the round. */
    private var typesNow = false

    /** The tenses beside the learner's own, while rounds mix them in. */
    private var beside: TensesBeside? = null

    private val _level = MutableStateFlow(Level.A1)
    /** The learner's level, which sets the tenses ticked until they pick their own. */
    val level: StateFlow<Level> = _level.asStateFlow()

    /** What was pressed before everything was [ready], which starts once it is. */
    private var pressed: (() -> Unit)? = null
    private val _beginning = MutableStateFlow(false)
    /** Whether the page starts with the present alone. It stays as it was when the page opened. */
    val beginning: StateFlow<Boolean> = _beginning.asStateFlow()

    fun loadVerbs(settings: Settings) {
        _level.value = settings.startLevel
        beside = settings.mixesAt?.let { TensesBeside(it, settings.levelDone) }
        val key = settings.levels.sorted().joinToString() + "/" + settings.region
        if (key == verbsKey) return
        verbsKey = key
        // For another region, the meanings come a moment after the verbs, and a round must not start with the old ones.
        _ready.value = false
        loading?.cancel()
        loading = viewModelScope.launch {
            // First, and without the deck: the card names its tenses while it still says that it is loading.
            _beginning.value = beginsVerbs()
            deckReady.first { it }
            allVerbs = deck.trainers.conjugationVerbs(settings, allLevels = true)
            _verbs.value = deck.trainers.conjugationVerbs(settings)
            startedVerbs = deck.startedAmong(everyVerb.map { it.id })
            meanings = deck.trainers.verbMeanings(settings)
            _ready.value = true
            kept?.let(::goOn)
            pressed?.takeIf { session == null }?.invoke()
            pressed = null
        }
    }

    /** Whether the learner has practised here, or set anything up, so the card can speak of their last choice. */
    val practised: Boolean get() = conjugationSetup.isTouched || activityProgress.totals.value.conjugationRight > 0

    /** How many questions a round has, or [ConjugationChoices.KEEP_GOING]. */
    val length: Int get() = choices.value.lengthFor(practised)

    /** Whether new forms are chosen before they are typed. */
    val choosesFirst: Boolean get() = choices.value.choosesFirst(practised, _level.value)

    fun update(change: (ConjugationChoices) -> ConjugationChoices) {
        // Settled before anything else is saved, which would make a new learner look like one who has practised.
        val now = length
        val choosing = choices.value.choosingFor(practised)
        conjugationSetup.update { change(it.copy(length = now, choosing = choosing)) }
    }

    /** Looks for the verb of [day], see [VerbOfTheDay.choose]. */
    fun writeVerb(day: Long) {
        val common = _verbs.value ?: return
        val every = allVerbs.orEmpty()
        val level = _level.value
        writing?.cancel()
        writing = viewModelScope.launch {
            _written.value = withContext(Dispatchers.Default) {
                val started = deck.startedAmong(every.map { it.id })
                val (verb, source) = VerbOfTheDay.choose(every, started, common.take(COMMON_VERBS), level, day) ?: return@withContext null
                val table = FrenchConjugator.conjugate(verb.infinitive) ?: return@withContext null
                WrittenVerb(verb, table, deck.get(verb.id)?.examples?.firstOrNull(), source)
            }
        }
    }

    /**
     * What a round asks. [own] is false for a single tense, a lesson's practice, or one [verb], which leave the
     * learner's choice and its result alone. [beside] are the tenses mixed in, for one who hasn't picked their own.
     */
    private data class Asks(
        val tenses: Set<VerbTense>,
        val mode: ConjugationMode,
        val direction: TranslationDirection,
        val common: Boolean,
        val length: Int,
        val own: Boolean,
        val verb: String?,
        val beside: TensesBeside?,
    )

    /**
     * Starts asking. [tenses], from a tile or a "Practise it" link, stand in for the learner's ticked
     * tenses until they stop; their own choice is left as it was. With [verb], an infinitive, only that
     * verb is asked.
     */
    fun start(tenses: Set<VerbTense>? = null, verb: String? = null) {
        if (!_ready.value) {
            pressed = { start(tenses, verb) }
            return
        }
        if (choices.value.length == null) update { it }
        val c = choices.value
        val one = verb?.takeIf { v -> everyVerb.any { it.infinitive == v } }
        val common = one == null && c.commonVerbsFirst(_level.value)
        val own = tenses == null && one == null
        val mixed = beside.takeIf { own && !c.tensesPicked }
        begin(Asks(tenses ?: c.tensesFor(_level.value, _beginning.value), c.mode, c.direction, common, length, own, one, mixed))
    }

    fun again() {
        asks?.let(::begin)
    }

    private fun begin(of: Asks) {
        val drill = drill(of) ?: return
        // One verb can have fewer forms than a round has questions: « il faut » is all of its present.
        val asks = if (of.verb == null || of.length == ConjugationChoices.KEEP_GOING) of else of.copy(length = drill.forms().coerceIn(1, of.length))
        this.asks = asks
        run(drill, ConjugationSession(drill, length = asks.length.takeIf { it != ConjugationChoices.KEEP_GOING }))
    }

    /** Asks what the round just finished got wrong. [again] then goes back to a round like that one. */
    fun practiseMissed() {
        val missed = _end.value?.missed?.takeIf { it.isNotEmpty() } ?: return
        val drill = asks?.let(::drill) ?: return
        run(drill, ConjugationSession(drill, given = missed))
    }

    private fun run(drill: ConjugationDrill, of: ConjugationSession) {
        this.drill = drill
        typesNow = false
        session = of
        _end.value = null
        showScore()
        _started.value = true
        askedCount = 0
        advance()
    }

    private fun drill(asks: Asks): ConjugationDrill? {
        val verbs = when {
            asks.verb != null -> everyVerb.filter { it.infinitive == asks.verb }
            asks.common -> allVerbs ?: _verbs.value.orEmpty()
            else -> _verbs.value.orEmpty()
        }
        if (verbs.isEmpty()) return null
        return ConjugationDrill(verbs, asks.tenses, asks.mode, asks.direction, asks.common, EnglishChoice.variant, meanings, asks.beside, ConjugationDrill.commonUpTo(_level.value))
    }

    /** The round as text, for a page Android may close; empty when there is none. See [restore]. */
    fun saved(): List<String> {
        kept?.let { return it }
        val s = session ?: return emptyList()
        val a = asks ?: return emptyList()
        val answer = _answer.value?.let { "${it.result.name}|${it.right}|${it.typed != null}|${it.typed.orEmpty()}" }.orEmpty()
        return listOf(
            a.tenses.joinToString(",") { it.name },
            listOf(a.mode.name, a.direction.name, a.common, a.length, a.own, askedCount, a.verb.orEmpty(), typesNow, a.beside?.level?.name.orEmpty(), a.beside?.done == true).joinToString(","),
            answer,
            _asked.value?.options.orEmpty().joinToString("|"),
        ) + s.saved()
    }

    /** Goes on with a [saved] round, once the verbs are there. */
    fun restore(saved: List<String>) {
        if (session != null) return
        kept = saved
        if (_ready.value) goOn(saved)
    }

    private fun goOn(saved: List<String>) {
        kept = null
        if (session != null || saved.size < SAVED_LINES) return
        val of = saved[1].split(',').takeIf { it.size >= 8 } ?: return
        val a = Asks(
            tenses = saved[0].split(',').mapNotNullTo(LinkedHashSet()) { name -> VerbTense.entries.firstOrNull { it.name == name } },
            mode = ConjugationMode.entries.firstOrNull { it.name == of[0] } ?: return,
            direction = TranslationDirection.entries.firstOrNull { it.name == of[1] } ?: return,
            common = of[2].toBoolean(),
            length = of[3].toIntOrNull() ?: return,
            own = of[4].toBoolean(),
            verb = of[6].ifEmpty { null },
            beside = Level.entries.firstOrNull { it.name == of.getOrNull(8) }?.let { TensesBeside(it, of.getOrNull(9).toBoolean()) },
        )
        val d = drill(a) ?: return
        val s = ConjugationSession.restore(d, saved.drop(SAVED_LINES)) ?: return
        asks = a
        drill = d
        typesNow = of[7].toBoolean()
        session = s
        askedCount = of[5].toIntOrNull() ?: s.answered
        showScore()
        _answer.value = saved[2].split('|', limit = 4).takeIf { it.size == 4 }?.let { (result, right, typed, text) ->
            Answer(ConjugationResult.entries.firstOrNull { it.name == result } ?: ConjugationResult.Wrong, right.toBoolean(), text.takeIf { typed.toBoolean() })
        }
        _started.value = true
        val question = s.current
        if (question != null) _asked.value = AskedQuestion(question, askedCount, saved[3].split('|').takeIf { it.size > 1 }, aside(question.question)) else showEnd(s)
        showPlace()
    }

    /** A question that comes back can't add a point, so it isn't counted as another answer either. */
    private fun showScore() {
        val s = session ?: return
        _score.value = s.right to s.right + s.missed.size
    }

    private fun showPlace() {
        val s = session
        _place.value = s?.length?.let { askedCount to it + s.missed.size }
    }

    private fun showEnd(s: ConjugationSession) {
        _asked.value = null
        if (s.complete) _end.value = ConjugationEnd(s.right, s.asked, s.missed) else _ranOut.value = true
    }

    /** Leaves the round. One without an end is over then, so this is where its result is kept. */
    fun stop() {
        pressed = null
        session?.takeIf { asks?.length == ConjugationChoices.KEEP_GOING }?.let(::keep)
        _started.value = false
        _asked.value = null
        _answer.value = null
        _end.value = null
        _ranOut.value = false
        session = null
        asks = null
        drill = null
    }

    private fun keep(s: ConjugationSession) {
        if (s.right + s.missed.size > 0) finished()
        if (asks?.own == true && s.given.isEmpty()) keepResult(s.right, s.right + s.missed.size)
    }

    fun submit(typed: String, strictAccents: Boolean) {
        val current = _asked.value ?: return
        if (_answer.value != null) return
        val result = ConjugationDrill.check(current.question, typed, strictAccents)
        record(Answer(result, result != ConjugationResult.Wrong, typed))
    }

    /** Flip cards: the learner says whether they knew it. */
    fun selfGrade(knew: Boolean) {
        if (_answer.value != null) return
        record(Answer(if (knew) ConjugationResult.Correct else ConjugationResult.Wrong, knew, null))
    }

    /** A typed answer the check didn't accept that the learner says was right, such as another translation. */
    fun overrule() {
        val current = _asked.value ?: return
        val previous = _answer.value ?: return
        if (previous.right) return
        session?.overrule(current.asked)
        _answer.value = previous.copy(right = true)
        if (current.firstTry) countRight(current.question)
        showScore()
        showPlace()
    }

    private fun record(answer: Answer) {
        val current = _asked.value ?: return
        session?.record(current.asked, answer.right)
        _answer.value = answer
        if (answer.right && current.firstTry) countRight(current.question)
        showScore()
        showPlace()
    }

    private fun countRight(question: ConjugationQuestion) {
        // Reading a form in French says nothing yet about finding it.
        if (choosesFor(question) && !question.answerInEnglish) conjugationSetup.countRight(question.tense)
        activityProgress.recordConjugationRight(question.tense)
    }

    private fun aside(question: ConjugationQuestion): Aside? = asks?.beside?.aside(question.tense)

    /** Whether [question] is chosen while its forms are new. A tense of the level above is too, unless the learner said that they want to type. */
    private fun choosesFor(question: ConjugationQuestion): Boolean =
        choosesFirst || choices.value.typing && choices.value.choosing != Choosing.Off && aside(question)?.harder == true

    /** The forms to choose from, for a question whose forms are new to the learner, or null for one to type. */
    private fun options(question: ConjugationQuestion): List<String>? {
        if (typesNow) return null
        if (!choosesFor(question)) return null
        if (!ConjugationChoices.isNew(conjugationSetup.rightIn(question.tense), question.verbId in startedVerbs)) return null
        return drill?.options(question, Random.Default)
    }

    /** The question on screen is typed instead, and so is the rest of the round. */
    fun typeInstead() {
        if (_answer.value != null) return
        typesNow = true
        _asked.value = _asked.value?.copy(options = null)
    }

    fun next() {
        if (_answer.value == null) return
        advance()
    }

    private fun advance() {
        val s = session ?: return
        val question = s.next()
        _answer.value = null
        if (question == null) {
            if (s.complete) keep(s)
            showEnd(s)
            return
        }
        _ranOut.value = false
        askedCount++
        _asked.value = AskedQuestion(question, askedCount, options(question.question), aside(question.question))
        showPlace()
    }

    override fun onCleared() {
        // Leaving the page by a tab or a link ends a round as Close does.
        if (session != null) stop()
    }

    fun studyVerb(id: String) {
        appScope.launch { study.prioritise(id) }
    }

    fun makeCard(question: ConjugationQuestion, note: String) {
        if (question.french in _made.value) return
        _made.value = _made.value + question.french
        // More of the common verbs also asks about verbs outside the learner's levels.
        val level = (allVerbs ?: _verbs.value)?.firstOrNull { it.id == question.verbId }?.level ?: Level.A1
        // In the app's scope, so stopping or leaving straight away still saves the card.
        appScope.launch {
            val exists = deck.own.all().any { it.term == question.french }
            if (exists) return@launch
            val id = deck.own.save(
                Entry(
                    id = "",
                    type = EntryType.Expression,
                    term = question.french,
                    en = listOf(question.english),
                    level = level,
                    pos = "verbe",
                    notes = note,
                ),
            )
            study.prioritise(id)
        }
    }
}

/** What the page keeps of a round before the lines of its [ConjugationSession]. */
private const val SAVED_LINES = 4

/** How many of the most common verbs at the learner's levels the verb of the day is picked from up to A2, while they have none of their own. */
private const val COMMON_VERBS = 60
