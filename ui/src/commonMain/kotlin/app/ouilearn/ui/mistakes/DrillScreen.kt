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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.answer.Choices
import app.ouilearn.core.deck.Region
import app.ouilearn.core.mistakes.Drill
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.answerColors
import app.ouilearn.ui.components.answerField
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
import app.ouilearn.ui.components.cornerOverview
import app.ouilearn.ui.components.rememberArrival
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.shownTitle
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.components.springProgress
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.action_next
import app.ouilearn.ui.res.conj_count_right
import app.ouilearn.ui.res.mistakes_accent
import app.ouilearn.ui.res.mistakes_again
import app.ouilearn.ui.res.mistakes_also
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.mistakes_mix_title
import app.ouilearn.ui.res.mistakes_score
import app.ouilearn.ui.res.mistakes_score_body
import app.ouilearn.ui.res.mistakes_score_perfect
import app.ouilearn.ui.res.mistakes_type_here
import app.ouilearn.ui.res.mistakes_why_right
import app.ouilearn.ui.res.mistakes_why_wrong
import app.ouilearn.ui.res.mistakes_you_answered
import app.ouilearn.ui.res.report_title_question
import app.ouilearn.ui.res.round_question_of
import app.ouilearn.ui.res.study_check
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
            // On a wide page the corner panel has the round.
            if (!cornerOverview()) {
                LinearProgressIndicator(
                    progress = springProgress(index.toFloat() / drills.size),
                    modifier = Modifier.fillMaxWidth(),
                    drawStopIndicator = {},
                )
            }
            if (done) {
                Finished(score, drills.size, onAgain = { round++ }, onDone = onBack)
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
                        }
                    },
                    onOverruled = {
                        score++
                        missed = null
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
    var typed by rememberSaveable(key) { mutableStateOf("") }
    var field by remember(key) { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(typed, androidx.compose.ui.text.TextRange(typed.length))) }
    var result by rememberSaveable(key) { mutableStateOf<DrillResult?>(null) }
    var picked by rememberSaveable(key) { mutableStateOf<String?>(null) }
    val feedback = rememberHaptics(haptics)
    val choices = remember(key) { Choices.order(drill.choices, key) }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    // Region-specific punctuation, except in the lesson that is about punctuation itself.
    val show: @Composable (String) -> String = { if (mistake.verbatim) it else fr(it) }

    fun answer(given: String) {
        if (result != null) return
        keyboard?.hide()
        val r = if (drill.isChoice) (if (given == drill.answer) DrillResult.Correct else DrillResult.Wrong) else Mistakes.check(drill, given, strictAccents)
        picked = given
        result = r
        onAnswered(r != DrillResult.Wrong)
        feedback.answer(r != DrillResult.Wrong)
    }

    // A typed answer lets go of the field once checked, so Space or Enter reach Next.
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(result != null) { if (result != null && !drill.isChoice) focus.clearFocus() }
    AnswerKeys(
        count = if (drill.isChoice) choices.size else 0,
        choosing = result == null,
        onChoose = { answer(choices[it]) },
        onNext = onNext,
    )
    val cueScroll = rememberScrollState()
    ScrollCueBox(
        state = cueScroll,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            // Once answered, a swipe to the left is the same as Next.
            .sideSwipe(accepts = { it == Swipe.Next && result != null }) { onNext() },
    ) {
        Column(
            Modifier.fillMaxSize().entrance(rememberArrival(key), rise = 16.dp).verticalScroll(cueScroll).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(show(drill.prompt), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
            drill.en?.let { Text(en(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Spacer(Modifier.height(4.dp))

            if (drill.isChoice) {
                choices.forEachIndexed { index, choice ->
                    val shown = result != null
                    val isAnswer = choice == drill.answer
                    val colors = answerColors(right = shown && isAnswer, wrong = shown && !isAnswer && choice == picked)
                    OutlinedButton(
                        onClick = { answer(choice) },
                        shapes = pressShapes(),
                        colors = colors,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        ChoiceKeyHint(index, Modifier.padding(end = 12.dp))
                        Text(show(choice))
                    }
                }
            } else {
                OutlinedTextField(
                    value = field,
                    onValueChange = {
                        if (result == null) {
                            field = it
                            typed = it.text
                        }
                    },
                    label = { Text(stringResource(Res.string.mistakes_type_here)) },
                    singleLine = true,
                    readOnly = result != null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done,
                        // Answers are French: ask for a French keyboard layout, with its accents, where one is installed.
                        hintLocales = LocaleList(if (LocalRegion.current == Region.Quebec) "fr-CA" else "fr-FR"),
                    ),
                    keyboardActions = KeyboardActions(onDone = { if (typed.isNotBlank()) answer(typed) }),
                    modifier = Modifier.fillMaxWidth().answerField(key, open = result == null),
                )
                if (result == null) {
                    app.ouilearn.ui.components.FrenchAccentBar(
                        onInsert = { accent ->
                            field = app.ouilearn.ui.components.insertAccent(field, accent)
                            typed = field.text
                        },
                    )
                    Button(onClick = { answer(typed) }, shapes = pressShapes(), enabled = typed.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(Res.string.study_check))
                    }
                }
            }

            result?.let { r ->
                Feedback(r, drill, mistake, picked, show)
                // A typed answer can be right in a way the drill didn't list.
                if (r == DrillResult.Wrong && !drill.isChoice) {
                    OutlinedButton(
                        onClick = {
                            result = DrillResult.Correct
                            onOverruled()
                        },
                        shapes = pressShapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(stringResource(Res.string.conj_count_right)) }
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
private fun Feedback(result: DrillResult, drill: Drill, mistake: Mistake, picked: String?, show: @Composable (String) -> String) {
    val good = result != DrillResult.Wrong
    Surface(
        color = if (good) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
        contentColor = if (good) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().entrance(rememberArrival(), rise = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(
                    when (result) {
                        DrillResult.Correct -> Res.string.mistakes_correct
                        DrillResult.AccentSlip -> Res.string.mistakes_accent
                        DrillResult.Wrong -> Res.string.mistakes_incorrect
                    },
                ),
                style = MaterialTheme.typography.titleSmall,
            )
            if (result == DrillResult.Wrong && picked != null && picked.isNotBlank()) {
                Text(stringResource(Res.string.mistakes_you_answered, show(picked)), style = MaterialTheme.typography.bodySmall)
            }
            if (result != DrillResult.Correct || drill.accept.isNotEmpty()) {
                Text(show(drill.answer), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
            }
            if (!drill.isChoice && drill.accept.isNotEmpty()) {
                Text(stringResource(Res.string.mistakes_also, drill.accept.map { show(it) }.joinToString(" · ")), style = MaterialTheme.typography.bodySmall)
            }
            Text(
                stringResource(if (result == DrillResult.Wrong) Res.string.mistakes_why_wrong else Res.string.mistakes_why_right),
                style = MaterialTheme.typography.labelLarge,
            )
            // Every bundled drill explains itself; the mistake's summary covers any that doesn't.
            Text(show(drill.why ?: mistake.summary), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Finished(score: Int, total: Int, onAgain: () -> Unit, onDone: () -> Unit) {
    val cueScroll = rememberScrollState()
    ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(cueScroll).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(Res.string.mistakes_score, score, total), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(if (score == total) Res.string.mistakes_score_perfect else Res.string.mistakes_score_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Button(onClick = onAgain, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(Res.string.mistakes_again)) }
            OutlinedButton(onClick = onDone, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(Res.string.action_done)) }
        }
    }
}
