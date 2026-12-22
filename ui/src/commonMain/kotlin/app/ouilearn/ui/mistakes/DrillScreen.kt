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

package app.ouilearn.ui.mistakes

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.answer.Choices
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.Drill
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.ui.components.AnswerChoice
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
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
import app.ouilearn.ui.components.TypedAnswer
import app.ouilearn.ui.components.filledIn
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.shownTitle
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.conj_count_right
import app.ouilearn.ui.res.gender_to_review
import app.ouilearn.ui.res.mistakes_accent
import app.ouilearn.ui.res.mistakes_again
import app.ouilearn.ui.res.mistakes_also
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.mistakes_mix_title
import app.ouilearn.ui.res.mistakes_score
import app.ouilearn.ui.res.mistakes_score_perfect
import app.ouilearn.ui.res.mistakes_type_here
import app.ouilearn.ui.res.mistakes_you_answered
import app.ouilearn.ui.res.report_title_question
import app.ouilearn.ui.res.round_question_of
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlin.random.Random
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private const val MIX_SIZE = 12

/** Drills for one mistake, or a shuffled mix across all of them when [mistakeId] is null. */
@Composable
fun DrillScreen(mistakeId: String?, onBack: () -> Unit) {
    val file = mistakeFile()
    val container = appContainer()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    var round by rememberSaveable { mutableIntStateOf(0) }
    val seed by rememberSaveable(round) { mutableIntStateOf(Random.nextInt()) }
    val drills = remember(file, seed) {
        val all = file?.mistakes.orEmpty()
        val random = Random(seed)
        val pairs = all.flatMap { m -> m.drills.map { m to it } }
        if (mistakeId != null) pairs.filter { it.first.id == mistakeId }.shuffled(random)
        else pairs.shuffled(random).take(MIX_SIZE)
    }
    var index by rememberSaveable(round) { mutableIntStateOf(0) }
    var score by rememberSaveable(round) { mutableIntStateOf(0) }
    // The mistake of the question on screen, once it was answered wrong and not counted as right after all.
    var missed by rememberSaveable(round) { mutableStateOf<String?>(null) }
    // Every question of the round answered wrong, by its place in the round, for the end page.
    var missedPlaces by rememberSaveable(round) { mutableStateOf(emptyList<Int>()) }
    val title = mistakeId?.let { id -> file?.mistakes?.firstOrNull { it.id == id }?.shownTitle() } ?: stringResource(Res.string.mistakes_mix_title)

    PageScaffold(
        topBar = {
            BackBar(title, onBack) {
                drills.getOrNull(index)?.let { (mistake, drill) ->
                    ReportButton("Common mistake question", drill.prompt, mistake.id, Res.string.report_title_question, CardProblem.forQuestions)
                }
            }
        },
    ) { padding ->
        if (file == null || drills.isEmpty()) return@PageScaffold
        val done = index >= drills.size
        CentredColumn(
            padding,
            Modifier.imePadding(),
            overview = if (done) null else { {
                RoundOverview(stringResource(Res.string.round_question_of, index + 1, drills.size), progress = index.toFloat() / drills.size)
            } },
        ) {
            if (!done) RoundLine(index + 1, drills.size)
            if (done) {
                Finished(score, drills.size, missedPlaces.mapNotNull(drills::getOrNull), onAgain = { round++ }, onDone = onBack)
            } else {
                val currentIndex = index
                DrillCard(
                    mistake = drills[currentIndex].first,
                    drill = drills[currentIndex].second,
                    key = "$seed-$round-$currentIndex",
                    haptics = settings?.haptics == true,
                    strictAccents = settings?.strictAccents == true,
                    onAnswered = { correct ->
                        if (correct) {
                            score++
                            settings?.let { container.sounds.play(Sound.Correct, it) }
                        } else {
                            missed = drills[currentIndex].first.id
                            missedPlaces = missedPlaces + currentIndex
                        }
                    },
                    onOverruled = {
                        score++
                        missed = null
                        missedPlaces = missedPlaces - currentIndex
                    },
                    onNext = {
                        if (index != currentIndex) return@DrillCard
                        // A mistake the learner makes brings its right sentences into the new cards.
                        missed?.let { id ->
                            if (settings?.lessonCards == true) container.scope.launch { container.study.addMistakeSentences(listOf(id)) }
                        }
                        missed = null
                        index++
                        if (index >= drills.size) {
                            container.activityProgress.recordMistakeDrill()
                            settings?.let { container.sounds.play(Sound.Done, it) }
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun DrillCard(
    mistake: Mistake,
    drill: Drill,
    key: String,
    haptics: Boolean,
    strictAccents: Boolean,
    onAnswered: (Boolean) -> Unit,
    onOverruled: () -> Unit,
    onNext: () -> Unit,
) {
    var result by rememberSaveable(key) { mutableStateOf<DrillResult?>(null) }
    var picked by rememberSaveable(key) { mutableStateOf<String?>(null) }
    val feedback = rememberHaptics(haptics)
    val choices = remember(key) { Choices.order(drill.choices, key) }
    // Region-specific punctuation, except in the lesson that is about punctuation itself.
    val show: @Composable (String) -> String = { if (mistake.verbatim) it else fr(it) }

    fun answer(given: String) {
        if (result != null) return
        val r = if (drill.isChoice) (if (given == drill.answer) DrillResult.Correct else DrillResult.Wrong) else Mistakes.check(drill, given, strictAccents)
        picked = given
        result = r
        onAnswered(r != DrillResult.Wrong)
        feedback.answer(r != DrillResult.Wrong)
    }

    AnswerKeys(
        count = if (drill.isChoice) choices.size else 0,
        choosing = result == null,
        onChoose = { answer(choices[it]) },
        onNext = onNext,
    )
    QuestionPage(
        key = key,
        answered = result != null,
        onNext = onNext,
        feedback = {
            result?.let { r ->
                Feedback(r, drill, mistake, picked, show, onNext) {
                    result = DrillResult.Correct
                    onOverruled()
                }
            }
        },
    ) {
        // A gap is filled in once answered, so the sentence can be read whole above the reason.
        Text(if (result == null) AnnotatedString(show(drill.prompt)) else filledIn(drill.prompt, Lessons.GAP, drill.answer, show), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
        drill.en?.let { Text(en(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Spacer(Modifier.height(4.dp))

        if (drill.isChoice) {
            choices.forEachIndexed { index, choice ->
                AnswerChoice(
                    show(choice), index,
                    right = result != null && choice == drill.answer,
                    wrong = result != null && choice != drill.answer && choice == picked,
                ) { answer(choice) }
            }
        } else {
            TypedAnswer(key, stringResource(Res.string.mistakes_type_here), open = result == null, sentence = true) { answer(it) }
        }
    }
}

@Composable
private fun Feedback(
    result: DrillResult,
    drill: Drill,
    mistake: Mistake,
    picked: String?,
    show: @Composable (String) -> String,
    onNext: () -> Unit,
    onCountRight: () -> Unit,
) {
    // A typed answer can be right in a way the drill didn't list.
    val overrule = if (result == DrillResult.Wrong && !drill.isChoice) AnswerLink(stringResource(Res.string.conj_count_right), onClick = onCountRight) else null
    AnswerPanel(
        good = result != DrillResult.Wrong,
        onNext = onNext,
        title = stringResource(
            when (result) {
                DrillResult.Correct -> Res.string.mistakes_correct
                DrillResult.AccentSlip -> Res.string.mistakes_accent
                DrillResult.Wrong -> Res.string.mistakes_incorrect
            },
        ),
        links = listOfNotNull(overrule),
    ) {
        if (result == DrillResult.Wrong && !drill.isChoice && !picked.isNullOrBlank()) {
            Text(stringResource(Res.string.mistakes_you_answered, show(picked)), style = MaterialTheme.typography.bodySmall)
        }
        if (result != DrillResult.Correct || drill.accept.isNotEmpty()) {
            Text(show(drill.answer), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
        }
        if (!drill.isChoice && drill.accept.isNotEmpty()) {
            Text(stringResource(Res.string.mistakes_also, drill.accept.map { show(it) }.joinToString(" · ")), style = MaterialTheme.typography.bodySmall)
        }
        // Every bundled drill explains itself; the mistake's summary covers any that doesn't.
        Text(show(drill.why ?: mistake.summary), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Finished(score: Int, total: Int, missed: List<Pair<Mistake, Drill>>, onAgain: () -> Unit, onDone: () -> Unit) {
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
        ReviewList(
            stringResource(Res.string.gender_to_review),
            missed.map { (mistake, drill) ->
                val show: @Composable (String) -> String = { if (mistake.verbatim) it else fr(it) }
                // The French half of "My brother is 30. → Mon frère ___ 30 ans.", or the whole answer.
                val french = drill.prompt.substringAfter("→ ")
                ReviewItem(
                    if (Lessons.GAP in french) filledIn(french, Lessons.GAP, drill.answer, show) else AnnotatedString(show(drill.answer)),
                    show(drill.why ?: mistake.summary),
                )
            },
        )
    }
}
