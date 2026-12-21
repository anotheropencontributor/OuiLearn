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

package app.ouilearn.ui.gender

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Level
import app.ouilearn.core.gender.EndingRule
import app.ouilearn.core.gender.GenderFile
import app.ouilearn.core.gender.GenderQuestion
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.gender.Strength
import app.ouilearn.data.Autoplay
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.answerColors
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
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
import app.ouilearn.ui.components.roundScore
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.components.springProgress
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.action_next
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.gender_add_rule_to_fsrs
import app.ouilearn.ui.res.gender_add_word_to_fsrs
import app.ouilearn.ui.res.gender_added_to_fsrs
import app.ouilearn.ui.res.gender_comes_back
import app.ouilearn.ui.res.gender_double_hint
import app.ouilearn.ui.res.gender_double_question
import app.ouilearn.ui.res.gender_elision_hint
import app.ouilearn.ui.res.gender_empty
import app.ouilearn.ui.res.gender_ending_prompt
import app.ouilearn.ui.res.gender_double_badge
import app.ouilearn.ui.res.gender_exception_badge
import app.ouilearn.ui.res.gender_exception_f
import app.ouilearn.ui.res.gender_exception_m
import app.ouilearn.ui.res.gender_exceptions
import app.ouilearn.ui.res.gender_feminine
import app.ouilearn.ui.res.gender_in_fsrs
import app.ouilearn.ui.res.gender_infinite_status
import app.ouilearn.ui.res.gender_masculine
import app.ouilearn.ui.res.gender_mode_endings
import app.ouilearn.ui.res.gender_mode_infinite
import app.ouilearn.ui.res.gender_no_rule
import app.ouilearn.ui.res.gender_pick_f
import app.ouilearn.ui.res.gender_pick_m
import app.ouilearn.ui.res.gender_rule_always_f
import app.ouilearn.ui.res.gender_rule_always_m
import app.ouilearn.ui.res.gender_rule_usually_f
import app.ouilearn.ui.res.gender_rule_usually_m
import app.ouilearn.ui.res.gender_title
import app.ouilearn.ui.res.gender_to_review
import app.ouilearn.ui.res.gender_verb_compound
import app.ouilearn.ui.res.gender_verb_compound_exception
import app.ouilearn.ui.res.mistakes_again
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.mistakes_score
import app.ouilearn.ui.res.mistakes_score_perfect
import app.ouilearn.ui.res.report_title_question
import app.ouilearn.ui.res.report_title_rule
import app.ouilearn.ui.res.round_question_of
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val ROUND_SIZE = 20

/** A wrong answer comes back this many questions later, once. */
private const val COME_BACK_AFTER = 3

/** A round (or endless stream) of le or la questions, with the reason and FSRS integration after each answer. */
@Composable
fun GenderDrillScreen(
    onBack: () -> Unit,
    infinite: Boolean = true,
    endingsMode: Boolean = false,
    onOpenEntry: (String) -> Unit = {},
) {
    val container = appContainer()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val bundled = genderFile()
    val advanced = settings?.genderAdvancedExceptionsOn == true
    val file = remember(bundled, advanced) { bundled?.withExceptions(advanced) }
    val english = !frenchUi()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())

    if (endingsMode) {
        EndingsFlashcardScreen(
            file = file,
            settings = settings,
            infinite = infinite,
            onBack = onBack,
            onAddRule = { rule -> container.scope.launch { addEndingRuleToFsrs(container, rule) } },
        )
        return
    }

    val pool by produceState<List<GenderQuestion>?>(null, settings?.levels, settings?.region) {
        val current = settings ?: return@produceState
        container.deckReady.first { it }
        value = container.deck.genderWords(current)
    }
    val nounCards = lessonNounCards(bundled, settings?.region, inQueue)
    // The screen can be in French; a card made from a question keeps its meaning in English.
    val englishMeanings = remember(file) { file?.let { GenderTrainer.specials(it, english = true) }.orEmpty().associate { it.id to it.meaning } }

    DisposableEffect(Unit) {
        onDispose { container.speaker.stop() }
    }
    var round by rememberSaveable { mutableIntStateOf(0) }
    val seed by rememberSaveable(round) { mutableIntStateOf(Random.nextInt()) }
    // The missed words are read once per round and saved with it: answering changes them, so reading
    // them again after a rotation would build a different round under the saved order and index.
    val missedBefore by rememberSaveable(round) { mutableStateOf(container.genderHistory.missed().joinToString("\n")) }
    // Nouns up to one level above the learner's own come up as well as the most frequent ones.
    val upTo = settings?.startLevel?.let { Level.entries[minOf(it.ordinal + 1, Level.entries.lastIndex)] }
    val first = remember(file, pool, seed, missedBefore, english, upTo) {
        if (file == null || pool == null) null
        else GenderTrainer.round(file, pool.orEmpty(), missedBefore.split("\n").filter { it.isNotEmpty() }.toSet(), ROUND_SIZE, Random(seed), english, upTo)
    }
    // The order can grow as missed words come back, so it's kept as ids that survive rotation.
    var order by rememberSaveable(round) { mutableStateOf("") }
    var index by rememberSaveable(round) { mutableIntStateOf(0) }
    var score by rememberSaveable(round) { mutableIntStateOf(0) }
    var totalAnswered by rememberSaveable { mutableIntStateOf(0) }
    var totalCorrect by rememberSaveable { mutableIntStateOf(0) }
    var missedIds by rememberSaveable(round) { mutableStateOf("") }
    // The question on screen, for the report flag in the top bar.
    var shown by remember { mutableStateOf<GenderQuestion?>(null) }

    PageScaffold(
        topBar = {
            BackBar(stringResource(Res.string.gender_title), onBack) {
                if (infinite && totalAnswered > 0) {
                    val done = stringResource(Res.string.action_done)
                    BarButton(done, "", onClick = onBack) { TextButton(onClick = onBack) { Text(done) } }
                }
                shown?.let { q ->
                    ReportButton(
                        "Le or la question",
                        "${q.term} (${q.gender.name.lowercase()}, ${q.meaning})",
                        q.id,
                        Res.string.report_title_question,
                        CardProblem.forGenderQuestions,
                    )
                }
            }
        },
    ) { padding ->
        val s = settings ?: return@PageScaffold
        val questions = first ?: return@PageScaffold
        if (questions.isEmpty()) {
            Text(stringResource(Res.string.gender_empty), Modifier.padding(padding).padding(20.dp), style = MaterialTheme.typography.bodyLarge)
            return@PageScaffold
        }
        val byId = remember(questions) { questions.associateBy { it.id } }
        val ids = order.ifEmpty { questions.joinToString("\n") { it.id } }
            .split("\n")
            .filter { it in byId }
            .ifEmpty { questions.map { it.id } }
        val missed = missedIds.split("\n").filter { it in byId }
        val done = !infinite && index >= ids.size
        CentredColumn(
            padding,
            overview = if (done) null else { { RoundStatus(infinite, totalCorrect, totalAnswered, index, ids.size) } },
        ) {
            // On a wide page the corner panel has the round.
            if (!cornerOverview()) {
                if (infinite) {
                    EndlessStatus(totalCorrect, totalAnswered)
                } else {
                    LinearProgressIndicator(
                        progress = springProgress(index.toFloat() / ids.size.coerceAtLeast(1)),
                        modifier = Modifier.fillMaxWidth(),
                        drawStopIndicator = {},
                    )
                }
            }
            if (done) {
                androidx.compose.runtime.SideEffect { shown = null }
                Finished(score, questions.size, missed.mapNotNull { byId[it] }, onAgain = { round++ }, onDone = onBack)
            } else {
                val safeIndex = index.coerceIn(0, (ids.size - 1).coerceAtLeast(0))
                val question = byId.getValue(ids[safeIndex])
                androidx.compose.runtime.SideEffect { shown = question }
                val deckEntryId = when (question.kind) {
                    GenderQuestion.Kind.Word -> question.id
                    else -> nounCards[question.term to question.gender]
                }
                var addedHere by rememberSaveable("$round-$safeIndex") { mutableStateOf(false) }
                val isQueued = addedHere || (deckEntryId != null && deckEntryId in inQueue)
                Question(
                    file = file ?: return@CentredColumn,
                    question = question,
                    key = "$round-$safeIndex",
                    settings = s,
                    cameBack = ids.take(safeIndex).contains(ids[safeIndex]),
                    inFsrs = isQueued,
                    onOpenWord = deckEntryId?.let { id -> { onOpenEntry(id) } },
                    onAddToFsrs = {
                        if (!isQueued) {
                            addedHere = true
                            container.scope.launch {
                                if (deckEntryId != null) container.study.prioritise(deckEntryId)
                                else addExceptionToFsrs(container, question.term, question.gender, englishMeanings[question.id].orEmpty())
                            }
                        }
                    },
                    onAnswered = { correct ->
                        val q = ids[safeIndex]
                        val firstTry = !ids.take(safeIndex).contains(q)
                        if (firstTry) {
                            container.genderHistory.record(q, correct)
                            totalAnswered++
                            if (correct) totalCorrect++
                        }
                        if (correct) {
                            if (firstTry) {
                                score++
                                container.activityProgress.recordGenderRight()
                            }
                            container.sounds.play(Sound.Correct, s)
                        } else if (firstTry) {
                            missedIds = (missed + q).joinToString("\n")
                            val at = minOf(ids.size, safeIndex + 1 + COME_BACK_AFTER)
                            order = (ids.take(at) + q + ids.drop(at)).joinToString("\n")
                        }
                    },
                    onNext = {
                        if (index != safeIndex) return@Question
                        if (infinite && safeIndex + 1 >= ids.size) {
                            round++
                            index = 0
                            order = ""
                            missedIds = ""
                        } else {
                            index++
                            if (!infinite && index >= ids.size) container.sounds.play(Sound.Done, s)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun EndingsFlashcardScreen(
    file: GenderFile?,
    settings: Settings?,
    infinite: Boolean,
    onBack: () -> Unit,
    onAddRule: (EndingRule) -> Unit,
) {
    val container = appContainer()
    var round by rememberSaveable { mutableIntStateOf(0) }
    val seed by rememberSaveable(round) { mutableIntStateOf(Random.nextInt()) }
    val rules = remember(file, seed) { file?.endings?.shuffled(Random(seed)).orEmpty() }
    var index by rememberSaveable(round) { mutableIntStateOf(0) }
    var answered by rememberSaveable { mutableIntStateOf(0) }
    var correctCount by rememberSaveable { mutableIntStateOf(0) }
    var addedEndings by rememberSaveable { mutableStateOf("") }
    val addedSet = remember(addedEndings) { addedEndings.split(',').filter { it.isNotEmpty() }.toSet() }

    PageScaffold(
        topBar = {
            BackBar(stringResource(Res.string.gender_mode_endings), onBack) {
                if (infinite && answered > 0) {
                    val done = stringResource(Res.string.action_done)
                    BarButton(done, "", onClick = onBack) { TextButton(onClick = onBack) { Text(done) } }
                }
                rules.getOrNull(index)?.let { rule ->
                    ReportButton(
                        "Le or la rule",
                        "-${rule.ending} (${rule.gender.name.lowercase()})",
                        rule.ending,
                        Res.string.report_title_rule,
                        CardProblem.forGenderQuestions,
                    )
                }
            }
        },
    ) { padding ->
        val s = settings ?: return@PageScaffold
        if (rules.isEmpty()) return@PageScaffold
        val done = !infinite && index >= rules.size
        CentredColumn(
            padding,
            overview = if (done) null else { { RoundStatus(infinite, correctCount, answered, index, rules.size) } },
        ) {
            // On a wide page the corner panel has the round.
            if (!cornerOverview()) {
                if (infinite) {
                    EndlessStatus(correctCount, answered)
                } else {
                    LinearProgressIndicator(
                        progress = springProgress(index.toFloat() / rules.size.coerceAtLeast(1)),
                        modifier = Modifier.fillMaxWidth(),
                        drawStopIndicator = {},
                    )
                }
            }
            if (done) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(Res.string.mistakes_score, correctCount, answered), style = MaterialTheme.typography.headlineSmall)
                    if (correctCount == answered) {
                        Text(stringResource(Res.string.mistakes_score_perfect), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                    }
                    Button(onClick = { round++; index = 0; answered = 0; correctCount = 0 }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(Res.string.mistakes_again))
                    }
                    OutlinedButton(onClick = onBack, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(Res.string.action_done))
                    }
                }
            } else {
                val safeIndex = index.coerceIn(0, rules.lastIndex)
                val rule = rules[safeIndex]
                val key = "end-$round-$safeIndex"
                var picked by rememberSaveable(key) { mutableStateOf<NounGender?>(null) }
                val haptics = rememberHaptics(s.haptics)
                val ruleAdded = rule.ending in addedSet

                fun answer(g: NounGender) {
                    if (picked != null) return
                    picked = g
                    val right = g == rule.gender
                    answered++
                    if (right) {
                        correctCount++
                        container.activityProgress.recordGenderRight()
                        container.sounds.play(Sound.Correct, s)
                    }
                    haptics.answer(right)
                }

                fun next() {
                    if (infinite && safeIndex + 1 >= rules.size) {
                        round++
                        index = 0
                    } else {
                        index++
                        if (!infinite && index >= rules.size) container.sounds.play(Sound.Done, s)
                    }
                }
                AnswerKeys(count = 2, choosing = picked == null, onChoose = { answer(NounGender.entries[it]) }, onNext = ::next)
                val cueScroll = rememberScrollState()
                ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().sideSwipe(accepts = { it == Swipe.Next && picked != null }) {
                    next()
                }) {
                    Column(
                        Modifier.fillMaxSize().entrance(rememberArrival(key), rise = 16.dp).verticalScroll(cueScroll).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "-${rule.ending}",
                            style = MaterialTheme.typography.displayMedium.copy(fontFamily = LocalCardFont.current),
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                        Text(
                            stringResource(Res.string.gender_ending_prompt),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                        Spacer(Modifier.height(8.dp))
                        GenderChoiceRow(picked = picked, correct = rule.gender, onPick = ::answer)
                        picked?.let { p ->
                            val right = p == rule.gender
                            Surface(
                                color = if (right) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                                contentColor = if (right) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth().entrance(rememberArrival(), rise = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(stringResource(if (right) Res.string.mistakes_correct else Res.string.mistakes_incorrect), style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        stringResource(
                                            when {
                                                rule.gender == NounGender.Masculine && rule.strength == Strength.Always -> Res.string.gender_rule_always_m
                                                rule.gender == NounGender.Masculine -> Res.string.gender_rule_usually_m
                                                rule.strength == Strength.Always -> Res.string.gender_rule_always_f
                                                else -> Res.string.gender_rule_usually_f
                                            },
                                            rule.ending,
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        rule.examples.joinToString(", ") { GenderTrainer.withArticle(it, rule.gender) },
                                        style = ExampleStyle.copy(fontFamily = LocalCardFont.current),
                                    )
                                    rule.note?.let { note ->
                                        Text(fr(if (frenchUi()) note.fr else note.en), style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (rule.exceptions.isNotEmpty()) {
                                        Text(
                                            stringResource(Res.string.gender_exceptions, rule.exceptions.joinToString(", ") { GenderTrainer.withArticle(it.term, it.gender) }),
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    if (!ruleAdded) {
                                        addedEndings = (addedSet + rule.ending).joinToString(",")
                                        onAddRule(rule)
                                    }
                                },
                                shapes = pressShapes(),
                                enabled = !ruleAdded,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(if (ruleAdded) Icons.Outlined.Check else Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(if (ruleAdded) Res.string.gender_added_to_fsrs else Res.string.gender_add_rule_to_fsrs))
                            }
                            Button(
                                onClick = ::next,
                                shapes = pressShapes(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            ) {
                                Text(stringResource(Res.string.action_next))
                                NextKeyHint(Modifier.padding(start = 10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenderChoiceRow(picked: NounGender?, correct: NounGender, onPick: (NounGender) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NounGender.entries.forEachIndexed { index, gender ->
            val label = stringResource(if (gender == NounGender.Masculine) Res.string.gender_pick_m else Res.string.gender_pick_f)
            val name = stringResource(if (gender == NounGender.Masculine) Res.string.gender_masculine else Res.string.gender_feminine)
            val colors = answerColors(right = picked != null && gender == correct, wrong = picked == gender && gender != correct)
            OutlinedButton(
                onClick = { onPick(gender) },
                shapes = pressShapes(),
                colors = colors,
                modifier = Modifier.weight(1f).heightIn(min = 72.dp).semantics { contentDescription = "$name, $label" },
            ) {
                ChoiceKeyHint(index, Modifier.padding(end = 12.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.titleLarge)
                    Text(name, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun Question(
    file: GenderFile,
    question: GenderQuestion,
    key: String,
    settings: Settings,
    cameBack: Boolean,
    inFsrs: Boolean,
    onAddToFsrs: () -> Unit,
    onAnswered: (Boolean) -> Unit,
    onNext: () -> Unit,
    onOpenWord: (() -> Unit)? = null,
) {
    val container = appContainer()
    var picked by rememberSaveable(key) { mutableStateOf<NounGender?>(null) }
    val haptics = rememberHaptics(settings.haptics)

    fun answer(gender: NounGender) {
        if (picked != null) return
        picked = gender
        val right = gender == question.gender
        onAnswered(right)
        haptics.answer(right)
        // Spoken only after answering, because the article gives the answer away.
        if (settings.autoplay != Autoplay.Never) container.speaker.speak(GenderTrainer.withArticle(question.term, question.gender), settings)
    }

    // 1 is le and 2 is la, as the buttons are laid out; then Space or Enter is Next.
    AnswerKeys(count = 2, choosing = picked == null, onChoose = { answer(NounGender.entries[it]) }, onNext = onNext)
    val cueScroll = rememberScrollState()
    ScrollCueBox(
        state = cueScroll,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            // Once answered, a swipe to the left is the same as Next.
            .sideSwipe(accepts = { it == Swipe.Next && picked != null }) { onNext() },
    ) {
        Column(
            Modifier.fillMaxSize().entrance(rememberArrival(key), rise = 16.dp).verticalScroll(cueScroll).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Text(
                fr(question.term),
                style = MaterialTheme.typography.displaySmall.copy(fontFamily = LocalCardFont.current),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            if (question.kind == GenderQuestion.Kind.Double) {
                Text(
                    stringResource(Res.string.gender_double_question),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
            if (question.meaning.isNotBlank()) {
                // For a word that changes meaning with its gender, the meaning is what decides the
                // answer, so it stands out.
                val double = question.kind == GenderQuestion.Kind.Double
                Text(
                    en(question.meaning),
                    style = if (double) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyLarge,
                    color = if (double) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
            Spacer(Modifier.height(8.dp))
            GenderChoiceRow(picked = picked, correct = question.gender, onPick = ::answer)
            picked?.let { p ->
                Feedback(file, question, right = p == question.gender, cameBack = cameBack)
                // Heard again on demand, also when sound doesn't play by itself. Listen is an icon
                // beside Add, so the answer isn't followed by a stack of outlined buttons before Next.
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val listen = stringResource(Res.string.action_listen)
                    Tip(listen) {
                        OutlinedIconButton(
                            onClick = { container.speaker.speak(GenderTrainer.withArticle(question.term, question.gender), settings) },
                            modifier = Modifier.size(48.dp),
                            // The outlined buttons' own border, so the pair reads as one row.
                            border = ButtonDefaults.outlinedButtonBorder(enabled = true),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = listen)
                        }
                    }
                    OutlinedButton(
                        onClick = onAddToFsrs,
                        shapes = pressShapes(),
                        enabled = !inFsrs,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(
                            if (inFsrs) Icons.Outlined.Check else Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(if (inFsrs) Res.string.gender_in_fsrs else Res.string.gender_add_word_to_fsrs),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                // The word's own page, with its meanings and examples; the question waits here.
                onOpenWord?.let { open ->
                    TextButton(onClick = open, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(stringResource(Res.string.action_open_entry))
                    }
                }
                Button(onClick = onNext, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(Res.string.action_next))
                    NextKeyHint(Modifier.padding(start = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun Feedback(file: GenderFile, question: GenderQuestion, right: Boolean, cameBack: Boolean) {
    val french = frenchUi()
    val hint = remember(file, question) { GenderTrainer.hint(file, question.term, question.gender) }
    val isException = question.kind == GenderQuestion.Kind.Exception || (hint != null && !hint.follows) ||
        (GenderTrainer.isVerbCompound(question.term) && question.gender == NounGender.Feminine)
    // Tagged the same way as an exception: le tour and la tour are different words.
    val isDouble = question.kind == GenderQuestion.Kind.Double || file.doubles.any { it.term == question.term }
    Surface(
        color = if (right) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
        contentColor = if (right) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().entrance(rememberArrival(), rise = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Wraps at large text sizes, where the result and both tags don't fit on one line.
            FlowRow(itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(if (right) Res.string.mistakes_correct else Res.string.mistakes_incorrect), style = MaterialTheme.typography.titleSmall)
                if (isException) {
                    Tag(
                        stringResource(Res.string.gender_exception_badge),
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                if (isDouble) {
                    Tag(
                        stringResource(Res.string.gender_double_badge),
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
            Text(GenderTrainer.withArticle(question.term, question.gender), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
            Text(reason(file, question, french), style = MaterialTheme.typography.bodyMedium)
            // h is left out: before an aspirated h (le héros) the article stays whole.
            if (GenderTrainer.elides(question.term) && !question.term.trim().startsWith('h', ignoreCase = true)) {
                Text(stringResource(Res.string.gender_elision_hint, GenderTrainer.withArticle(question.term, question.gender)), style = MaterialTheme.typography.bodyMedium)
            }
            if (!right && !cameBack) Text(stringResource(Res.string.gender_comes_back), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * Why the word has its gender: the ending rule, the exception to it, or the meaning for a double.
 * For a double, the sentence for the right gender is in bold, so the answer stands out from the other meaning.
 */
@Composable
private fun reason(file: GenderFile, question: GenderQuestion, french: Boolean): AnnotatedString {
    if (question.kind == GenderQuestion.Kind.Double) {
        val d = file.doubles.firstOrNull { it.term == question.term } ?: return AnnotatedString(stringResource(Res.string.gender_no_rule))
        val masculine = if (french) d.masculine.fr else d.masculine.en
        val feminine = if (french) d.feminine.fr else d.feminine.en
        val text = stringResource(Res.string.gender_double_hint, d.term, masculine, feminine)
        val (lead, meaning) = if (question.gender == NounGender.Masculine) "Le ${d.term}" to masculine else "La ${d.term}" to feminine
        return boldPart(text, lead, meaning)
    }
    return AnnotatedString(ruleReason(file, question, french))
}

/** [text] with the part from [lead] to the end of [meaning] after it in bold, or plain if either is missing. */
fun boldPart(text: String, lead: String, meaning: String): AnnotatedString {
    val start = text.indexOf(lead)
    val at = if (start < 0) -1 else text.indexOf(meaning, start + lead.length)
    if (start < 0 || at < 0 || meaning.isEmpty()) return AnnotatedString(text)
    val end = (at + meaning.length).let { if (text.getOrNull(it) == '.') it + 1 else it }
    return buildAnnotatedString {
        append(text)
        addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, end)
    }
}

@Composable
private fun ruleReason(file: GenderFile, question: GenderQuestion, french: Boolean): String {
    if (GenderTrainer.isVerbCompound(question.term)) {
        return stringResource(if (question.gender == NounGender.Masculine) Res.string.gender_verb_compound else Res.string.gender_verb_compound_exception)
    }
    val hint = GenderTrainer.hint(file, question.term, question.gender) ?: return stringResource(Res.string.gender_no_rule)
    val rule = hint.rule
    val sentence = when {
        !hint.follows && question.gender == NounGender.Masculine -> stringResource(Res.string.gender_exception_m, rule.ending)
        !hint.follows -> stringResource(Res.string.gender_exception_f, rule.ending)
        rule.gender == NounGender.Masculine && rule.strength == Strength.Always -> stringResource(Res.string.gender_rule_always_m, rule.ending)
        rule.gender == NounGender.Masculine -> stringResource(Res.string.gender_rule_usually_m, rule.ending)
        rule.strength == Strength.Always -> stringResource(Res.string.gender_rule_always_f, rule.ending)
        else -> stringResource(Res.string.gender_rule_usually_f, rule.ending)
    }
    // For -eur, what the noun means says more than the ending does, so that rule comes after it.
    return rule.note?.let { sentence + " " + fr(if (french) it.fr else it.en) } ?: sentence
}

@Composable
private fun Finished(score: Int, total: Int, missed: List<GenderQuestion>, onAgain: () -> Unit, onDone: () -> Unit) {
    val cueScroll = rememberScrollState()
    ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(cueScroll).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(Res.string.mistakes_score, score, total), style = MaterialTheme.typography.headlineSmall)
            if (missed.isEmpty()) {
                Text(stringResource(Res.string.mistakes_score_perfect), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            } else {
                Text(stringResource(Res.string.gender_to_review), style = MaterialTheme.typography.titleMedium)
                missed.forEach { q ->
                    Text(
                        GenderTrainer.withArticle(q.term, q.gender) + if (q.meaning.isNotBlank()) " · ${en(q.meaning)}" else "",
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = onAgain, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(Res.string.mistakes_again))
            }
            OutlinedButton(onClick = onDone, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(Res.string.action_done))
            }
        }
    }
}

/**
 * The round in the corner panel of a wide page: the running score of an endless round, or the
 * question's place among the round's with a bar.
 */
@Composable
private fun RoundStatus(infinite: Boolean, correct: Int, answered: Int, index: Int, size: Int) {
    if (infinite) {
        RoundOverview(roundScore(correct, answered), note = stringResource(Res.string.gender_mode_infinite))
    } else {
        val total = size.coerceAtLeast(1)
        RoundOverview(stringResource(Res.string.round_question_of, minOf(index + 1, total), total), progress = index.toFloat() / total)
    }
}

/**
 * Right answers out of those given so far in an endless run, with the mode's name at the other end,
 * or under it when large text leaves no room beside it.
 */
@Composable
private fun EndlessStatus(correct: Int, answered: Int) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(Res.string.gender_infinite_status, correct, answered),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = Spacing.l),
        )
        Text(
            stringResource(Res.string.gender_mode_infinite),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HorizontalDivider()
}
