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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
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
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.answerBorder
import app.ouilearn.ui.components.answerColors
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.labelsFit
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.AnswerLink
import app.ouilearn.ui.components.AnswerMark
import app.ouilearn.ui.components.AnswerPanel
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.ChoiceKeyHint
import app.ouilearn.ui.components.EndPage
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.QuestionPage
import app.ouilearn.ui.components.ReviewItem
import app.ouilearn.ui.components.ReviewList
import app.ouilearn.ui.components.RoundLine
import app.ouilearn.ui.components.RoundOverview
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.rightAnswer
import app.ouilearn.ui.components.roundScore
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.gender_add_rule_to_fsrs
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
import app.ouilearn.ui.res.mistakes_score
import app.ouilearn.ui.res.mistakes_score_perfect
import app.ouilearn.ui.res.report_title_question
import app.ouilearn.ui.res.report_title_rule
import app.ouilearn.ui.res.round_question_of
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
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
            if (!done) {
                if (infinite) RoundLine(score = stringResource(Res.string.gender_infinite_status, totalCorrect, totalAnswered)) else RoundLine(index + 1, ids.size)
            }
            if (done) {
                androidx.compose.runtime.SideEffect { shown = null }
                Finished(
                    score, questions.size,
                    missed.mapNotNull { byId[it] }.map { q ->
                        val id = if (q.kind == GenderQuestion.Kind.Word) q.id else nounCards[q.term to q.gender]
                        ReviewItem(AnnotatedString(GenderTrainer.withArticle(q.term, q.gender)), en(q.meaning).ifBlank { null }, onOpen = id?.let { { onOpenEntry(it) } })
                    },
                    onAgain = { round++ },
                    onDone = onBack,
                )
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
    var missedEndings by rememberSaveable(round) { mutableStateOf("") }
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
            if (!done) {
                if (infinite) RoundLine(score = stringResource(Res.string.gender_infinite_status, correctCount, answered)) else RoundLine(index + 1, rules.size)
            }
            if (done) {
                Finished(
                    correctCount, answered,
                    missedEndings.split(',').mapNotNull { ending -> rules.firstOrNull { it.ending == ending } }.map { rule ->
                        ReviewItem(AnnotatedString("-${rule.ending}"), rule.examples.joinToString(", ") { GenderTrainer.withArticle(it, rule.gender) })
                    },
                    onAgain = { round++; index = 0; answered = 0; correctCount = 0 },
                    onDone = onBack,
                )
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
                    } else {
                        missedEndings = listOf(missedEndings, rule.ending).filter { it.isNotEmpty() }.joinToString(",")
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
                AnswerKeys(count = 2, choosing = picked == null, onChoose = { answer(NounGender.entries[it]) }, onNext = { next() })
                QuestionPage(
                    key = key,
                    answered = picked != null,
                    onNext = { next() },
                    feedback = {
                        picked?.let { p ->
                            val link = AnswerLink(stringResource(if (ruleAdded) Res.string.gender_in_fsrs else Res.string.gender_add_rule_to_fsrs), done = ruleAdded) {
                                addedEndings = (addedSet + rule.ending).joinToString(",")
                                onAddRule(rule)
                            }
                            AnswerPanel(good = p == rule.gender, onNext = { next() }, links = listOf(link)) { RuleReason(rule) }
                        }
                    },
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
                    GenderChoiceRow(picked = picked, correct = rule.gender, onPick = { answer(it) })
                }
            }
        }
    }
}

/** What an ending says about a noun's gender, with its examples and exceptions. */
@Composable
private fun RuleReason(rule: EndingRule) {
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
    rule.note?.let { Text(fr(if (frenchUi()) it.fr else it.en), style = MaterialTheme.typography.bodyMedium) }
    if (rule.exceptions.isNotEmpty()) {
        Text(
            stringResource(Res.string.gender_exceptions, rule.exceptions.joinToString(", ") { GenderTrainer.withArticle(it.term, it.gender) }),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun GenderChoiceRow(picked: NounGender?, correct: NounGender, onPick: (NounGender) -> Unit) {
    val labels = listOf(stringResource(Res.string.gender_pick_m), stringResource(Res.string.gender_pick_f))
    val names = listOf(stringResource(Res.string.gender_masculine), stringResource(Res.string.gender_feminine))
    val labelStyle = MaterialTheme.typography.titleLarge
    val nameStyle = MaterialTheme.typography.labelMedium
    BoxWithConstraints {
        // Room for the tick or the cross beside the words, or for the key hint before them.
        val room = (maxWidth - CHOICE_GAP) / 2 - CHOICE_PADDING * 2 - 34.dp
        val inARow = labelsFit(labels, room, labelStyle, min = labelStyle.fontSize) && labelsFit(names, room, nameStyle, min = nameStyle.fontSize)
        val choices: @Composable (Modifier) -> Unit = { share ->
            NounGender.entries.forEachIndexed { index, gender ->
                val right = picked != null && gender == correct
                val wrong = picked == gender && gender != correct
                OutlinedButton(
                    onClick = { onPick(gender) },
                    shapes = pressShapes(),
                    colors = answerColors(right),
                    border = answerBorder(wrong),
                    contentPadding = PaddingValues(horizontal = CHOICE_PADDING, vertical = 8.dp),
                    modifier = share.heightIn(min = 72.dp).rightAnswer(right).semantics { contentDescription = "${names[index]}, ${labels[index]}" },
                ) {
                    // The key does nothing once answered, and the tick or the cross needs its room.
                    if (picked == null) ChoiceKeyHint(index, Modifier.padding(end = 12.dp))
                    Column(Modifier.weight(1f, fill = false), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(labels[index], style = labelStyle, textAlign = TextAlign.Center)
                        Text(names[index], style = nameStyle)
                    }
                    AnswerMark(right, wrong)
                }
            }
        }
        if (inARow) {
            Row(horizontalArrangement = Arrangement.spacedBy(CHOICE_GAP)) { choices(Modifier.weight(1f)) }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(CHOICE_GAP)) { choices(Modifier.fillMaxWidth()) }
        }
    }
}

private val CHOICE_GAP = 12.dp
private val CHOICE_PADDING = 12.dp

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
    QuestionPage(
        key = key,
        answered = picked != null,
        onNext = onNext,
        feedback = {
            picked?.let { p ->
                val add = AnswerLink(stringResource(if (inFsrs) Res.string.gender_in_fsrs else Res.string.word_add), done = inFsrs, onClick = onAddToFsrs)
                // The word's own page, with its meanings and examples; the question waits here.
                val open = onOpenWord?.let { AnswerLink(stringResource(Res.string.action_open_entry), onClick = it) }
                Feedback(
                    file, question,
                    right = p == question.gender,
                    cameBack = cameBack,
                    // Heard again on demand, also when sound doesn't play by itself.
                    onListen = { container.speaker.speak(GenderTrainer.withArticle(question.term, question.gender), settings) },
                    links = listOfNotNull(add, open),
                    onNext = onNext,
                )
            }
        },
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
        GenderChoiceRow(picked = picked, correct = question.gender, onPick = { answer(it) })
    }
}

@Composable
private fun Feedback(
    file: GenderFile,
    question: GenderQuestion,
    right: Boolean,
    cameBack: Boolean,
    onListen: () -> Unit,
    links: List<AnswerLink>,
    onNext: () -> Unit,
) {
    val french = frenchUi()
    val hint = remember(file, question) { GenderTrainer.hint(file, question.term, question.gender) }
    val isException = question.kind == GenderQuestion.Kind.Exception || (hint != null && !hint.follows) ||
        (GenderTrainer.isVerbCompound(question.term) && question.gender == NounGender.Feminine)
    // Tagged the same way as an exception: le tour and la tour are different words.
    val isDouble = question.kind == GenderQuestion.Kind.Double || file.doubles.any { it.term == question.term }
    AnswerPanel(
        good = right,
        onNext = onNext,
        onListen = onListen,
        links = links,
        tags = {
            if (isException) Tag(stringResource(Res.string.gender_exception_badge), MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface)
            if (isDouble) Tag(stringResource(Res.string.gender_double_badge), MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface)
        },
    ) {
        Text(GenderTrainer.withArticle(question.term, question.gender), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
        Text(reason(file, question, french), style = MaterialTheme.typography.bodyMedium)
        // h is left out: before an aspirated h (le héros) the article stays whole.
        if (GenderTrainer.elides(question.term) && !question.term.trim().startsWith('h', ignoreCase = true)) {
            Text(stringResource(Res.string.gender_elision_hint, GenderTrainer.withArticle(question.term, question.gender)), style = MaterialTheme.typography.bodyMedium)
        }
        if (!right && !cameBack) Text(stringResource(Res.string.gender_comes_back), style = MaterialTheme.typography.bodySmall)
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
private fun Finished(score: Int, total: Int, missed: List<ReviewItem>, onAgain: () -> Unit, onDone: () -> Unit) {
    val big = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    EndPage(
        foot = {
            Button(onClick = onAgain, shapes = pressShapes(), modifier = big) { Text(stringResource(Res.string.mistakes_again)) }
            OutlinedButton(onClick = onDone, shapes = pressShapes(), modifier = big) { Text(stringResource(Res.string.action_done)) }
        },
    ) {
        Text(stringResource(Res.string.mistakes_score, score, total), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        if (missed.isEmpty()) {
            Text(stringResource(Res.string.mistakes_score_perfect), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ReviewList(stringResource(Res.string.gender_to_review), missed)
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
