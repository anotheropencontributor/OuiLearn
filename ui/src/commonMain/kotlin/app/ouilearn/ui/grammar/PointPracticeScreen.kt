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

package app.ouilearn.ui.grammar

import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.PointPractice
import app.ouilearn.core.lessons.PointQuestion
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.practice.Round
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.NotePage
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndChoices
import app.ouilearn.ui.components.EndPage
import app.ouilearn.ui.components.EndScore
import app.ouilearn.ui.components.EndSound
import app.ouilearn.ui.components.MissedSentences
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.QuietAfterwards
import app.ouilearn.ui.components.RoundBar
import app.ouilearn.ui.components.RoundOverview
import app.ouilearn.ui.components.RoundPlace
import app.ouilearn.ui.components.RuleLink
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.practiceStep
import app.ouilearn.ui.components.rememberRound
import app.ouilearn.ui.components.rememberRounds
import app.ouilearn.ui.entry.reportItem
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.lessons.ExerciseCard
import app.ouilearn.ui.lessons.missedSentence
import app.ouilearn.ui.mistakes.DrillCard
import app.ouilearn.ui.mistakes.GIVEN
import app.ouilearn.ui.mistakes.missedSentence
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.grammar_practise_all
import app.ouilearn.ui.res.mistake_rule
import app.ouilearn.ui.res.phrase_another_round
import app.ouilearn.ui.res.phrase_results_all_right
import app.ouilearn.ui.res.report_title_question
import app.ouilearn.ui.res.round_comes_back_here
import app.ouilearn.ui.res.round_first_try
import app.ouilearn.ui.res.round_question_of
import kotlin.random.Random
import org.jetbrains.compose.resources.stringResource

/** Every question on [point], from its lessons and its common mistakes. */
internal suspend fun ContentRepository.questionsOn(point: GrammarPoint): List<PointQuestion> {
    val library = lessons().lessons.associateBy { it.id }
    return PointPractice.questions(point.lessons.mapNotNull(library::get), mistakes().mistakes.filter { it.id in point.mistakes })
}

/**
 * A round on one point of grammar, with the questions of its lessons and of its common mistakes. It keeps
 * nothing: a lesson's stars are for its own run, and the cards are for study.
 */
@Composable
fun PointPracticeScreen(id: String, onBack: () -> Unit, onOpenMistake: (String) -> Unit, onOpenLesson: (String) -> Unit, onOpenLink: (AppLink) -> Unit) {
    val container = appContainer()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val point by produceState<GrammarPoint?>(null, id) {
        value = container.content.run { grammarPoints().point(idChanges().points.current(id)) }
    }
    val all by produceState(emptyList<PointQuestion>(), point) { value = point?.let { container.content.questionsOn(it) }.orEmpty() }
    val practice by produceState<Practice?>(null, point) {
        value = point?.let { of -> practiceOn(of, container.content.lessons().lessons.filter { it.id in of.lessons }) }
    }
    QuietAfterwards()
    val rounds = rememberRounds()
    val seed by rememberSaveable(rounds.number) { mutableIntStateOf(Random.nextInt()) }
    // The questions of the rounds before this one, on a line each.
    var asked by rememberSaveable { mutableStateOf("") }
    val questions = remember(all, rounds.number, seed) {
        if (rounds.ofMissed) all.associateBy { it.key }.let { byKey -> rounds.only.mapNotNull(byKey::get) }
        else PointPractice.round(all, asked.lines().toSet(), Random(seed))
    }
    val held = if (questions.isEmpty()) null else rememberRound(rounds.number, questions.size, Round.AT_THE_END)
    var given by rememberSaveable(rounds.number, stateSaver = GIVEN) { mutableStateOf(emptyMap<Int, String?>()) }
    val speak: (String) -> Unit = { text -> settings?.let { container.speaker.speak(text, it) } }

    ComeInWith(ready = questions.isNotEmpty())
    PageScaffold(
        topBar = {
            val report = when (val question = held?.value?.current?.let(questions::getOrNull)) {
                is PointQuestion.OfMistake -> reportItem("Common mistake question", question.drill.prompt, question.mistake.id, Res.string.report_title_question, CardProblem.forQuestions)
                is PointQuestion.OfLesson -> reportItem("Lesson question", question.exercise.sentence, question.lesson.id, Res.string.report_title_question, CardProblem.forQuestions)
                null -> null
            }
            RoundBar(
                point?.title(frenchUi()).orEmpty(),
                onClose = onBack,
                place = held?.value?.takeIf { !it.done }?.let { RoundPlace.Question(it.index + 1, it.length) },
                menu = listOfNotNull(report),
            )
        },
    ) { padding ->
        var turns by held ?: return@PageScaffold StillReading(padding)
        val chosen = settings ?: return@PageScaffold
        CentredColumn(
            padding,
            Modifier.imePadding(),
            overview = if (turns.done) null else { {
                RoundOverview(stringResource(Res.string.round_question_of, turns.index + 1, turns.length), progress = turns.index.toFloat() / turns.length)
            } },
            halves = true,
        ) {
            val at = turns.current
            if (at == null) {
                EndSound(chosen)
                val missed = turns.missed.map { missed ->
                    val putRight = missed in turns.putRight
                    when (val question = questions[missed]) {
                        is PointQuestion.OfMistake -> missedSentence(question.mistake, question.drill, given[missed], putRight) { onOpenMistake(question.mistake.id) }
                        is PointQuestion.OfLesson -> missedSentence(question.exercise, given[missed], putRight, NotePage(NoteLinkKind.Lesson, question.lesson.id)) { onOpenLesson(question.lesson.id) }
                    }
                }
                val sofar = (asked.lines() + questions.map { it.key }).filter { it.isNotEmpty() }.distinct()
                val more = remember(all, sofar) { PointPractice.round(all, sofar.toSet(), Random(seed)).isNotEmpty() }
                // The point's trainer goes on where its questions end.
                val step = practice?.let { practiceStep(it) }
                val startNext = { start: () -> Unit ->
                    asked = sofar.joinToString("\n")
                    start()
                }
                val onward = when {
                    more -> stringResource(Res.string.phrase_another_round) to { startNext(rounds::again) }
                    step != null -> step.label to { onOpenLink(step) }
                    else -> null
                }
                val again = { startNext { rounds.practise(turns.missed.map { questions[it].key }) } }
                EndPage(foot = { EndChoices(again.takeIf { missed.isNotEmpty() }, onward, onBack) }) {
                    EndScore(turns.right, turns.size, stringResource(if (missed.isEmpty()) Res.string.phrase_results_all_right else Res.string.round_first_try))
                    if (!more) {
                        Text(
                            stringResource(Res.string.grammar_practise_all),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    MissedSentences(missed, speak)
                }
                return@CentredColumn
            }
            val index = turns.index
            val key = "$seed-${rounds.number}-$index"
            val answered: (Boolean, String?) -> Unit = { correct, answer ->
                if (!correct && !turns.isRepeat) given = given + (at to answer)
                turns = turns.answer(correct)
                if (correct) container.sounds.play(Sound.Correct, chosen)
            }
            val overruled = { turns = turns.overrule() }
            val next = { if (turns.index == index) turns = turns.next() }
            when (val question = questions[at]) {
                is PointQuestion.OfMistake -> DrillCard(
                    mistake = question.mistake,
                    drill = question.drill,
                    key = key,
                    haptics = chosen.haptics,
                    strictAccents = chosen.strictAccents,
                    repeat = turns.isRepeat,
                    rule = RuleLink(stringResource(Res.string.mistake_rule), stringResource(Res.string.round_comes_back_here)) { onOpenMistake(question.mistake.id) },
                    onAnswered = answered,
                    onOverruled = overruled,
                    onNext = next,
                )
                is PointQuestion.OfLesson -> ExerciseCard(
                    exercise = question.exercise,
                    key = key,
                    settings = chosen,
                    streak = 0,
                    repeat = turns.isRepeat,
                    typedGap = Lessons.typesGap(question.exercise, question.lesson.level, chosen.lessonTypedGaps),
                    rule = RuleLink(stringResource(Res.string.mistake_rule), stringResource(Res.string.round_comes_back_here)) { onOpenLesson(question.lesson.id) },
                    onAnswered = answered,
                    onOverruled = overruled,
                    onNext = next,
                    onSpeak = speak,
                )
            }
        }
    }
}
