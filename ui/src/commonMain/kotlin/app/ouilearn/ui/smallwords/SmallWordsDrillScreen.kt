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

package app.ouilearn.ui.smallwords

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.places.Place
import app.ouilearn.core.places.PlaceQuestion
import app.ouilearn.core.places.PlaceReason
import app.ouilearn.core.places.PlaceSentence
import app.ouilearn.core.places.PlaceTrainer
import app.ouilearn.core.places.PlaceWord
import app.ouilearn.core.practice.Mixed
import app.ouilearn.core.practice.Round
import app.ouilearn.core.smallwords.SmallWordQuestion
import app.ouilearn.core.smallwords.SmallWords
import app.ouilearn.core.smallwords.WordChoice
import app.ouilearn.core.smallwords.WordReason
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.Autoplay
import app.ouilearn.data.NotePage
import app.ouilearn.data.Settings
import app.ouilearn.data.SmallWordsPractice
import app.ouilearn.data.Trainer
import app.ouilearn.ui.components.AnswerButton
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.AnswerLink
import app.ouilearn.ui.components.AnswerPanel
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.Ask
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.CentredLine
import app.ouilearn.ui.components.ChoiceKeyHint
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndChoices
import app.ouilearn.ui.components.EndPage
import app.ouilearn.ui.components.EndScore
import app.ouilearn.ui.components.EndSound
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.LocalAside
import app.ouilearn.ui.components.MissedSentence
import app.ouilearn.ui.components.MissedSentences
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.QuestionPage
import app.ouilearn.ui.components.RoundBar
import app.ouilearn.ui.components.RoundOverview
import app.ouilearn.ui.components.RoundPlace
import app.ouilearn.ui.components.RuleLink
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TypedAnswer
import app.ouilearn.ui.components.answerStyle
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.arrowsStartHere
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.harder
import app.ouilearn.ui.components.infoItem
import app.ouilearn.ui.components.keepResult
import app.ouilearn.ui.components.labelsFit
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.rememberRound
import app.ouilearn.ui.components.rememberRounds
import app.ouilearn.ui.components.rewardsItem
import app.ouilearn.ui.components.rightAnswer
import app.ouilearn.ui.components.roundScore
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.entry.reportItem
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.lessons.ExerciseCard
import app.ouilearn.ui.mistakes.GIVEN
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.conj_type_instead
import app.ouilearn.ui.res.gender_in_fsrs
import app.ouilearn.ui.res.gender_mode_infinite
import app.ouilearn.ui.res.mistake_rule
import app.ouilearn.ui.res.mistakes_accent
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.mistakes_type_here
import app.ouilearn.ui.res.mistakes_you_answered
import app.ouilearn.ui.res.phrase_results_all_right
import app.ouilearn.ui.res.places_also
import app.ouilearn.ui.res.places_city
import app.ouilearn.ui.res.places_from_bare
import app.ouilearn.ui.res.places_from_bare_vowel
import app.ouilearn.ui.res.places_from_feminine
import app.ouilearn.ui.res.places_from_keeps
import app.ouilearn.ui.res.places_from_masculine
import app.ouilearn.ui.res.places_from_masculine_e
import app.ouilearn.ui.res.places_from_plural
import app.ouilearn.ui.res.places_from_republic
import app.ouilearn.ui.res.places_from_vowel
import app.ouilearn.ui.res.places_question
import app.ouilearn.ui.res.places_why_bare
import app.ouilearn.ui.res.places_why_bare_en
import app.ouilearn.ui.res.places_why_feminine
import app.ouilearn.ui.res.places_why_feminine_e
import app.ouilearn.ui.res.places_why_keeps
import app.ouilearn.ui.res.places_why_masculine
import app.ouilearn.ui.res.places_why_masculine_e
import app.ouilearn.ui.res.places_why_plural
import app.ouilearn.ui.res.places_why_vowel
import app.ouilearn.ui.res.report_title_question
import app.ouilearn.ui.res.round_first_try
import app.ouilearn.ui.res.round_question_of
import app.ouilearn.ui.res.small_words_title
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.res.words_among
import app.ouilearn.ui.res.words_choose_instead
import app.ouilearn.ui.res.words_comes_back
import app.ouilearn.ui.res.words_not_counted
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlin.random.Random
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val ROUND_SIZE = 10

/** How many questions back a new round looks, so that they don't come again soon. */
private const val REMEMBERED = 200

/** A wrong answer comes back this many questions later, once. */
private const val COME_BACK_AFTER = 3

@Composable
internal fun smallWords(): SmallWords? {
    val container = appContainer()
    val words by produceState<SmallWords?>(null) { value = container.content.smallWords() }
    return words
}

/**
 * A round, or an [endless] stream, of sentences with a small word missing or with pronouns to put in order.
 * [words] says what is asked, as [WordChoice] writes it. Without it, that is the learner's own choice.
 */
@Composable
fun SmallWordsDrillScreen(
    words: String?,
    endless: Boolean,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
) {
    val container = appContainer()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val trainer = smallWords()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    val practice = remember { container.smallWordsSetup.practice.value ?: SmallWordsPractice() }
    val level = settings?.startLevel
    val given = remember(words) { WordChoice.parse(words) }
    val keep: (Int, Int, Boolean) -> Unit = { right, asked, whole ->
        if (asked > 0) container.lastActivity.finished(ActivityKind.SmallWords)
        // Only what the first page's card starts leaves its result there, and not a round of what was missed.
        if (whole && given.isEmpty()) container.keepResult(Trainer.SmallWords, right, asked)
    }

    val rounds = rememberRounds()
    // Two groups or more, or none picked: a round about a single one stays as it was asked for.
    val mixesAt = settings?.mixesAt
    val mixed = mixesAt != null && given.isEmpty() && practice.groups.size != 1
    // The questions of the rounds so far, latest at the end.
    var asked by rememberSaveable { mutableStateOf("") }
    val first = if (trainer == null || level == null) null else {
        val choices = remember(given) { given.ifEmpty { practice.groupsFor(level).map(::WordChoice) } }
        // Picked once and kept by key, so that a rotation or another level doesn't change the round.
        val keys = rememberSaveable(rounds.number) {
            if (rounds.ofMissed) return@rememberSaveable rounds.only.joinToString("\n")
            val round = if (mixed) {
                val before = container.askedQuestions.of(Trainer.SmallWords)
                val done = settings?.levelDone == true || trainer.hasAskedAll(choices, level, before)
                trainer.mixed(choices, level, ROUND_SIZE, Random.Default, before, done)
            } else {
                trainer.round(choices, level, ROUND_SIZE, Random.Default, asked.split("\n")).map { Mixed(it) }
            }
            Mixed.write(round.map { it.with(it.question.key) })
        }
        remember(keys, trainer) {
            val round = Mixed.read(keys)
            val asides = round.associate { it.question to it.aside }
            trainer.questions(round.map { it.question }, given).map { Mixed(it, asides[it.key]) }
        }
    }
    val harder = remember(first) { first.orEmpty().map { it.aside }.harder }
    // What was answered at first to each question missed, or null where the learner asked for the answer.
    var wrong by rememberSaveable(rounds.number, stateSaver = GIVEN) { mutableStateOf(emptyMap<Int, String?>()) }
    val notePage = notePages(trainer)
    val held = first?.let { rememberRound(rounds.number, it.size, COME_BACK_AFTER) }
    fun keepAsked() {
        val now = first.orEmpty().map { it.question.key }
        asked = ((asked.split("\n") - now.toSet()) + now).takeLast(REMEMBERED).joinToString("\n")
    }
    fun again() {
        keepAsked()
        rounds.again()
    }
    // Chosen on the question itself, for the rest of the round.
    var typingNow by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var answered by rememberSaveable { mutableIntStateOf(0) }
    var correct by rememberSaveable { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        onDispose {
            container.speaker.stop()
            if (endless) keep(correct, answered, true)
        }
    }
    fun add(place: Place) {
        container.scope.launch { container.study.prioritise(place.id) }
    }
    // The question whose rule is open over the page.
    var explained by rememberSaveable(rounds.number) { mutableStateOf<Int?>(null) }
    val places = placesFile()?.places
    val end = held?.value?.done == true
    val shown = first?.let { questions -> held?.value?.current?.let(questions::getOrNull)?.question }

    ComeInWith(ready = settings != null && first != null)
    PageScaffold(
        topBar = {
            val report = shown?.let { q ->
                reportItem("Small words question", q.sentence, q.key, Res.string.report_title_question, CardProblem.forSmallWords)
            }
            RoundBar(
                stringResource(Res.string.small_words_title),
                onClose = onBack,
                place = held?.value?.takeIf { !end }?.let { if (endless) RoundPlace.Score(correct, answered) else RoundPlace.Question(it.index + 1, it.length) },
                menu = listOfNotNull(report, rewardsItem(), infoItem(FeatureInfo.SmallWords)),
            )
        },
    ) { padding ->
        val s = settings ?: return@PageScaffold
        val asking = trainer ?: return@PageScaffold StillReading(padding)
        val questions = first ?: return@PageScaffold StillReading(padding)
        var turns by held ?: return@PageScaffold
        CentredColumn(
            padding,
            overview = if (turns.done) null else { { RoundStatus(endless, correct, answered, turns) } },
            halves = true,
            pairs = turns.done,
        ) {
            val current = turns.current
            if (current == null) {
                EndSound(s)
                Finished(
                    turns.right, turns.size,
                    turns.missed.map { at ->
                        val q = questions[at].question
                        MissedSentence(
                            french = if (q is SmallWordQuestion.Gap) filledSentence(q, q.answer) else AnnotatedString(fr(q.sentence)),
                            spoken = q.sentence,
                            reason = en(q.english) + "\n" + whyOf(asking, q),
                            answered = wrong[at]?.let { wordLabel(it) },
                            putRight = at in turns.putRight,
                            page = notePage(q),
                            onRule = { explained = at },
                        )
                    },
                    onListen = { container.speaker.speak(it, s) },
                    onMissed = {
                        keepAsked()
                        rounds.practise(turns.missed.map { at -> Mixed.write(listOf(questions[at].let { it.with(it.question.key) })) })
                    },
                    onAgain = ::again,
                    onDone = onBack,
                )
            } else key(turns.size) {
                val index = turns.index
                val (question, aside) = questions[current]
                val key = "${rounds.number}-$index"
                val rule = RuleLink(stringResource(Res.string.mistake_rule)) { explained = current }
                val onAnswered = { right: Boolean, said: String? ->
                    if (!turns.isRepeat) {
                        if (mixesAt != null) container.askedQuestions.add(Trainer.SmallWords, listOf(question.key))
                        if (!right) wrong = wrong + (current to said)
                        answered++
                        if (right) {
                            correct++
                            container.activityProgress.recordSmallWordsRight(question.group)
                        }
                    }
                    if (right) container.sounds.play(Sound.Correct, s)
                    turns = turns.answer(right)
                }
                val onNext = {
                    if (turns.index == index) {
                        turns = turns.next(harder)
                        if (turns.done) {
                            if (endless) again() else keep(turns.right, turns.size, !rounds.ofMissed)
                        }
                    }
                }
                CompositionLocalProvider(LocalAside provides aside) { when (question) {
                    is SmallWordQuestion.Gap -> {
                        val place = (question as? SmallWordQuestion.OfCountry)?.place?.place
                        Question(
                            question,
                            why = whyOf(asking, question),
                            about = { word -> asking.aboutAnswer(question, word) },
                            aboutTyped = { word -> asking.aboutTyped(question, word) },
                            key = key,
                            settings = s,
                            // A harder one is chosen, unless the learner said that they want to type.
                            typing = question.typable && (typingNow ?: practice.typing ?: (aside?.harder != true && practice.typesFor(s.startLevel))),
                            cameBack = turns.isRepeat,
                            links = if (place == null) emptyList() else listOf(
                                AnswerLink(stringResource(if (place.id in inQueue) Res.string.gender_in_fsrs else Res.string.word_add), done = place.id in inQueue) { add(place) },
                                AnswerLink(stringResource(Res.string.action_open_entry)) { onOpenEntry(place.id) },
                            ),
                            rule = rule,
                            letters = asking.accents,
                            onTyping = { typingNow = it },
                            onAnswered = onAnswered,
                            onNext = onNext,
                        )
                    }
                    is SmallWordQuestion.ToOrder -> {
                        val why = whyOf(asking, question)
                        ExerciseCard(
                            exercise = remember(question, why) { question.exercise.copy(why = why) },
                            key = key,
                            settings = s,
                            streak = 0,
                            repeat = turns.isRepeat,
                            typedGap = false,
                            onAnswered = onAnswered,
                            onOverruled = {},
                            onNext = onNext,
                            onSpeak = { container.speaker.speak(it, s) },
                            comesBack = Res.string.words_comes_back,
                            rule = rule,
                            // Shown only when that tile is in the sentence.
                            aboutExtra = remember(question) { asking.aboutExtra(question) }?.let { said(it) },
                        )
                    }
                } }
            }
        }
        explained?.let(questions::getOrNull)?.question?.let { question ->
            if (places != null) RuleSheet(question.group, places, asking, onDismiss = { explained = null }, onOpenLink = { explained = null; onOpenLink(it) }, point = question.point)
        }
    }
}

/** The grammar point it belongs to. Its page gathers the lessons, and the rule itself is in [RuleSheet]. */
private val SmallWordQuestion.point: String?
    get() = when (this) {
        is SmallWordQuestion.OfCountry -> null
        is SmallWordQuestion.OfSentence -> row.point
        is SmallWordQuestion.ToOrder -> row.point
    }

internal val SmallWordQuestion.english: String
    get() = when (this) {
        is SmallWordQuestion.OfCountry -> meaning(place)
        is SmallWordQuestion.OfSentence -> row.en
        is SmallWordQuestion.ToOrder -> row.en
    }

/** Why the answer of [question] is right, in the language of the app. */
@Composable
internal fun whyOf(words: SmallWords, question: SmallWordQuestion): String {
    val row = when (question) {
        is SmallWordQuestion.OfCountry -> return reason(question.place.place, question.place.going)
        is SmallWordQuestion.OfSentence -> question.row
        is SmallWordQuestion.ToOrder -> question.row
    }
    val why = remember(words, row) { words.reason(row) } ?: return ""
    return said(why)
}

@Composable
private fun said(reason: WordReason): String = fr(if (frenchUi()) reason.fr else reason.en)

/** The page a sentence is kept from in My notes: the lesson or the common mistake that practises it, best one that teaches just that. */
@Composable
internal fun notePages(words: SmallWords?): (SmallWordQuestion) -> NotePage? {
    val content = appContainer().content
    val taught by produceState(emptyList<Pair<WordChoice, NotePage>>()) {
        val lessons = content.lessons().lessons.flatMap { lesson -> lesson.practice.wordChoices.map { it to NotePage(NoteLinkKind.Lesson, lesson.id) } }
        val mistakes = content.mistakes().mistakes.flatMap { mistake -> mistake.practice.wordChoices.map { it to NotePage(NoteLinkKind.Mistake, mistake.id) } }
        value = (lessons + mistakes).sortedBy { (choice, _) -> choice.only.isEmpty() }
    }
    return { question -> taught.firstOrNull { (choice, _) -> words?.asks(choice, question) == true }?.second }
}

@Composable
private fun Question(
    question: SmallWordQuestion.Gap,
    why: String,
    about: (String) -> WordReason?,
    aboutTyped: (String) -> WordReason?,
    key: String,
    settings: Settings,
    typing: Boolean,
    cameBack: Boolean,
    links: List<AnswerLink>,
    rule: RuleLink?,
    letters: List<String>,
    onTyping: (Boolean) -> Unit,
    onAnswered: (right: Boolean, said: String?) -> Unit,
    onNext: () -> Unit,
) {
    val container = appContainer()
    var result by rememberSaveable(key) { mutableStateOf<DrillResult?>(null) }
    var picked by rememberSaveable(key) { mutableStateOf<String?>(null) }
    // Typed, and good French perhaps, but not one of the words that are asked about.
    var stray by rememberSaveable(key) { mutableStateOf<String?>(null) }
    val haptics = rememberHaptics(settings.haptics)
    val words = question.choices
    val good = result != null && result != DrillResult.Wrong
    // The learner's own word when it is right, which it can be beside the usual one.
    val shown = picked?.takeIf(question::accepts) ?: question.answer

    fun answer(word: String?, worth: DrillResult) {
        if (result != null) return
        picked = word
        result = worth
        val right = worth != DrillResult.Wrong
        onAnswered(right, word)
        haptics.answer(right)
        // Spoken only after answering, because it gives the answer away.
        if (settings.autoplay != Autoplay.Never) container.speaker.speak(question.with(word?.takeIf(question::accepts) ?: question.answer), settings)
    }
    fun pick(word: String) = answer(word, if (question.accepts(word)) DrillResult.Correct else DrillResult.Wrong)
    fun check(typed: String) {
        val worth = question.check(typed, settings.strictAccents)
        stray = typed.takeIf { worth == null }
        if (worth != null) answer(if (worth == DrillResult.Wrong) typed.trim() else question.meant(typed), worth)
    }

    AnswerKeys(count = if (typing) 0 else words.size, choosing = result == null, onChoose = { pick(words[it]) }, onNext = onNext)
    QuestionPage(
        key = key,
        answered = result != null,
        onNext = onNext,
        typed = typing,
        feedback = {
            result?.let { worth ->
                AnswerPanel(
                    good = good,
                    onNext = onNext,
                    title = stringResource(
                        when (worth) {
                            DrillResult.Correct -> Res.string.mistakes_correct
                            DrillResult.AccentSlip -> Res.string.mistakes_accent
                            DrillResult.Wrong -> Res.string.mistakes_incorrect
                        },
                    ),
                    onListen = { container.speaker.speak(question.with(shown), settings) },
                    links = links,
                    rule = if (good) null else rule,
                    asked = !good && picked == null,
                ) {
                    FrenchText(filledSentence(question, shown), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true)
                    Text(why, style = MaterialTheme.typography.bodyMedium)
                    // Beside why the right word fits, why the other one doesn't.
                    val other = picked?.takeIf { !good }?.let(about)
                    if (other != null) Text(said(other), style = MaterialTheme.typography.bodyMedium)
                    val others = (listOf(question.answer) + question.also) - shown
                    if (others.isNotEmpty()) {
                        Text(stringResource(Res.string.places_also, others.map { wordLabel(it) }.joinToString(", ")), style = MaterialTheme.typography.bodyMedium)
                    }
                    (question as? SmallWordQuestion.OfCountry)?.place?.takeIf { it.place.city }?.let {
                        val city = (if (it.going) PlaceWord.A else PlaceWord.De).before(it.place.name)
                        Text(stringResource(Res.string.places_city, city), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (typing && !good) picked?.let { Text(stringResource(Res.string.mistakes_you_answered, fr(it)), style = MaterialTheme.typography.bodySmall) }
                    if (!good && !cameBack) Text(stringResource(Res.string.words_comes_back), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        ask = {
            val gap = fr(question.text.replace(Lessons.GAP, GAP))
            Ask(
                line = stringResource(Res.string.places_question),
                asked = gap,
                filled = fr(question.sentence),
                under = { CentredLine(en(question.english), MaterialTheme.typography.bodyMedium) },
            ) { style ->
                if (result != null) FrenchText(filledSentence(question, shown), style, answered = true)
                else {
                    // Read aloud with a pause for the gap rather than the underscores.
                    val spoken = saidInFrench(gap.replace(GAP, "…"))
                    Text(gap, style = style, modifier = Modifier.clearAndSetSemantics { text = spoken })
                }
            }
        },
    ) {
        if (typing) {
            val reply: (@Composable () -> Unit)? = stray?.takeIf { result == null }?.let { other -> { NotCounted(other, aboutTyped(other)?.let { said(it) }, words) } }
            TypedAnswer(key, stringResource(Res.string.mistakes_type_here), open = result == null, onShow = { answer(null, DrillResult.Wrong) }, letters = letters, reply = reply, onCheck = ::check)
        } else {
            WordChoices(question, picked) { pick(it) }
        }
        if (result == null && question.typable) {
            TextButton(onClick = { onTyping(!typing) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(if (typing) Res.string.words_choose_instead else Res.string.conj_type_instead), textAlign = TextAlign.Center)
            }
        }
    }
}

/** The reply to [typed], a word that isn't one of the [words] to choose from: that it doesn't count, [why] it doesn't fit if it is a usual one, and what there is to choose from. */
@Composable
private fun NotCounted(typed: String, why: String?, words: List<String>) {
    val view = remember { BringIntoViewRequester() }
    LaunchedEffect(typed) {
        // The page is as long as the reply makes it from the next frame on.
        withFrameNanos {}
        view.bringIntoView()
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = panelOutline(),
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(view).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.words_not_counted, fr(typed.trim())), style = MaterialTheme.typography.titleSmall)
            if (why != null) Text(why, style = MaterialTheme.typography.bodyMedium)
            // « Ce dont » stays on one line.
            Text(stringResource(Res.string.words_among, words.map { wordLabel(it).replace(' ', '\u00A0') }.joinToString(", ")), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private const val GAP = "_____"

/** The sentence with [word] in it, which stands out. */
@Composable
internal fun filledSentence(question: SmallWordQuestion.Gap, word: String): AnnotatedString {
    val whole = fr(question.with(word))
    val start = fr(question.text.substringBefore(Lessons.GAP)).length
    val said = fr(word)
    val style = answerStyle()
    return remember(whole, style) {
        buildAnnotatedString {
            append(whole)
            // Nothing stands out where nothing goes in the gap.
            if (whole.startsWith(said, start)) addStyle(style, start, start + said.length)
        }
    }
}

/** What the sentence means, in English like the meanings on the cards. */
private fun meaning(question: PlaceQuestion): String {
    val place = question.place.en
    return when (question.sentence) {
        PlaceSentence.Lives -> "My cousin lives in $place."
        PlaceSentence.Goes -> "I’m going to $place."
        PlaceSentence.Works -> "My cousin works in $place."
        PlaceSentence.Comes -> "My cousin is from $place."
        PlaceSentence.Returns -> "My cousin is coming back from $place."
    }
}

/** The words to choose from, side by side, or in as many rows as long words and large letters need. */
@Composable
private fun WordChoices(question: SmallWordQuestion.Gap, picked: String?, onPick: (String) -> Unit) {
    val words = question.choices
    val labels = words.map { wordLabel(it) }
    val large = MaterialTheme.typography.titleLarge
    val small = large.copy(fontSize = 18.sp, lineHeight = 24.sp)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        fun width(count: Int): Dp = (maxWidth - CHOICE_GAP * (count - 1)) / count
        val fits = listOf(words.size, 3, 2).filter { it <= words.size && (it == words.size || words.size % it != 1) }.distinct().map { count ->
            val room = width(count) - CHOICE_PADDING * 2
            Triple(count, labelsFit(labels, room, large, min = large.fontSize), labelsFit(labels, room, small, min = small.fontSize))
        }
        val (across, wide) = fits.firstOrNull { it.third } ?: Triple(1, true, true)
        val style = if (wide) large else small
        val share = width(across)
        val solved = picked != null && !question.accepts(picked)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(CHOICE_GAP), horizontalAlignment = Alignment.CenterHorizontally) {
            words.withIndex().chunked(across).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(CHOICE_GAP)) {
                    row.forEach { (index, word) ->
                        val right = if (solved) word == question.answer else word == picked
                        val wrong = solved && word == picked
                        AnswerButton(
                            onClick = { onPick(word) },
                            answered = picked != null,
                            right = right,
                            wrong = wrong,
                            contentPadding = PaddingValues(horizontal = CHOICE_PADDING, vertical = 8.dp),
                            // Short words side by side would be nearly round in the shape of the other answers.
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.width(share).heightIn(min = 72.dp).then(if (index == 0 && picked == null) Modifier.arrowsStartHere() else Modifier).rightAnswer(right),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                // The tick or the cross takes the key's place, which does nothing once answered.
                                if (right || wrong) SmallMark(right) else if (picked == null) ChoiceKeyHint(index)
                                Text(if (word == SmallWordQuestion.NO_WORD) AnnotatedString(labels[index]) else saidInFrench(labels[index]), style = style.copy(lineHeight = style.fontSize * 1.1f), softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }
}

private val CHOICE_GAP = 8.dp
private val CHOICE_PADDING = 10.dp

@Composable
private fun SmallMark(right: Boolean) = Icon(
    if (right) Icons.Outlined.Check else Icons.Outlined.Close,
    contentDescription = stringResource(if (right) Res.string.mistakes_correct else Res.string.mistakes_incorrect),
    tint = if (right) LocalContentColor.current else MaterialTheme.colorScheme.error,
    // Its drawing has room under it, which would keep it away from its word.
    modifier = Modifier.size(20.dp).offset(y = 3.dp),
)

/** Why [place] takes the word it does. */
@Composable
internal fun reason(place: Place, going: Boolean): String {
    val reason = PlaceTrainer.reason(place)
    val name = place.withArticle.replaceFirstChar(Char::uppercase)
    val text = if (going) {
        when (reason) {
            PlaceReason.Feminine -> if (place.name.endsWith('e')) Res.string.places_why_feminine_e else Res.string.places_why_feminine
            PlaceReason.Vowel -> Res.string.places_why_vowel
            PlaceReason.Masculine -> Res.string.places_why_masculine
            PlaceReason.MasculineInE -> Res.string.places_why_masculine_e
            PlaceReason.Plural -> Res.string.places_why_plural
            PlaceReason.NoArticle -> Res.string.places_why_bare
            PlaceReason.NoArticleEn -> Res.string.places_why_bare_en
            PlaceReason.KeepsArticle -> Res.string.places_why_keeps
        }
    } else {
        when (reason) {
            PlaceReason.Feminine, PlaceReason.Vowel -> when (place.from) {
                PlaceWord.DeLa -> Res.string.places_from_republic
                PlaceWord.D -> Res.string.places_from_vowel
                else -> Res.string.places_from_feminine
            }
            PlaceReason.Masculine -> Res.string.places_from_masculine
            PlaceReason.MasculineInE -> Res.string.places_from_masculine_e
            PlaceReason.Plural -> Res.string.places_from_plural
            PlaceReason.NoArticle, PlaceReason.NoArticleEn -> if (place.from == PlaceWord.D) Res.string.places_from_bare_vowel else Res.string.places_from_bare
            PlaceReason.KeepsArticle -> Res.string.places_from_keeps
        }
    }
    return stringResource(text, name)
}

@Composable
private fun Finished(score: Int, total: Int, missed: List<MissedSentence>, onListen: (String) -> Unit, onMissed: () -> Unit, onAgain: () -> Unit, onDone: () -> Unit) {
    EndPage(
        foot = { EndChoices(onMissed.takeIf { missed.isNotEmpty() }, onAgain, onDone) },
    ) {
        EndScore(score, total, stringResource(if (missed.isEmpty()) Res.string.phrase_results_all_right else Res.string.round_first_try))
        MissedSentences(missed, onListen)
    }
}

/** The round in the corner panel of a wide page: the running score, or the question's place among the round's. */
@Composable
private fun RoundStatus(endless: Boolean, correct: Int, answered: Int, round: Round) {
    if (endless) {
        RoundOverview(roundScore(correct, answered), note = stringResource(Res.string.gender_mode_infinite))
    } else {
        RoundOverview(stringResource(Res.string.round_question_of, round.index + 1, round.length), progress = round.index.toFloat() / round.length)
    }
}
