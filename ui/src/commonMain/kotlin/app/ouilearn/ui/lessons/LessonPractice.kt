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

package app.ouilearn.ui.lessons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ouilearn.core.answer.Choices
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Exercise
import app.ouilearn.core.lessons.ExerciseType
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.data.Autoplay
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.AlsoRight
import app.ouilearn.ui.components.AnswerChoice
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.AnswerLink
import app.ouilearn.ui.components.AnswerPanel
import app.ouilearn.ui.components.Ask
import app.ouilearn.ui.components.CentredLine
import app.ouilearn.ui.components.ChoiceKeyHint
import app.ouilearn.ui.components.EqualButtons
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.QuestionPage
import app.ouilearn.ui.components.RoundOverview
import app.ouilearn.ui.components.RuleLink
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.TypedAnswer
import app.ouilearn.ui.components.centredPage
import app.ouilearn.ui.components.cornerOverview
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.conj_again_badge
import app.ouilearn.ui.res.conj_count_right
import app.ouilearn.ui.res.lesson_build_clear
import app.ouilearn.ui.res.lesson_build_hyphen
import app.ouilearn.ui.res.lesson_build_more
import app.ouilearn.ui.res.lesson_build_prompt
import app.ouilearn.ui.res.lesson_build_prompt_extra
import app.ouilearn.ui.res.lesson_build_prompt_some
import app.ouilearn.ui.res.lesson_build_tap
import app.ouilearn.ui.res.lesson_gap_prompt
import app.ouilearn.ui.res.lesson_reply_prompt
import app.ouilearn.ui.res.lesson_streak
import app.ouilearn.ui.res.lesson_translate_prompt
import app.ouilearn.ui.res.mistakes_accent
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.mistakes_incorrect_accents
import app.ouilearn.ui.res.mistakes_type_here
import app.ouilearn.ui.res.mistakes_you_answered
import app.ouilearn.ui.res.phrase_comes_back
import app.ouilearn.ui.res.round_question_of
import app.ouilearn.ui.res.study_check
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlin.random.Random
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PractisePage(
    ui: LessonUi,
    onAnswered: (correct: Boolean, given: String?) -> Unit,
    onOverruled: () -> Unit,
    onNext: () -> Unit,
    onSpeak: (String) -> Unit,
) {
    val exercise = ui.exercise ?: return
    val corner = cornerOverview()
    Column(Modifier.centredPage(halves = true).imePadding()) {
        ExerciseCard(
            exercise = exercise,
            key = "${ui.roundSeed}-${ui.roundId}-${ui.round.index}",
            settings = ui.settings,
            streak = ui.streak,
            repeat = ui.round.isRepeat,
            typedGap = Lessons.typesGap(exercise, ui.lesson?.level ?: Level.A1, ui.settings.lessonTypedGaps),
            onAnswered = onAnswered,
            onOverruled = onOverruled,
            onNext = onNext,
            onSpeak = onSpeak,
        )
    }
    Overview(corner) {
        RoundOverview(stringResource(Res.string.round_question_of, ui.round.index + 1, ui.round.length), progress = ui.round.index.toFloat() / ui.round.length)
    }
}

/** The Check button, among the positions of the words. */
private const val CHECK = -1

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExerciseCard(
    exercise: Exercise,
    key: String,
    settings: Settings,
    streak: Int,
    repeat: Boolean,
    typedGap: Boolean,
    onAnswered: (correct: Boolean, given: String?) -> Unit,
    onOverruled: () -> Unit,
    onNext: () -> Unit,
    onSpeak: (String) -> Unit,
    rule: RuleLink? = null,
    aboutExtra: String? = null,
    comesBack: StringResource = Res.string.phrase_comes_back,
) {
    var result by rememberSaveable(key) { mutableStateOf<DrillResult?>(null) }
    var picked by rememberSaveable(key) { mutableStateOf<String?>(null) }
    // Tiles chosen so far, as positions in the shuffled list, kept as text so rotation keeps them.
    var chosen by rememberSaveable(key) { mutableStateOf("") }
    val tiles = remember(key) { if (exercise.type == ExerciseType.Build) Lessons.shuffledTiles(exercise, Random(key.hashCode())) else emptyList() }
    val choices = remember(key) { Choices.order(exercise.choices, key) }
    val chosenIdx = chosen.split(',').mapNotNull { it.toIntOrNull() }
    val toGo = Lessons.tilesToGo(exercise, chosenIdx.size)
    val haptics = rememberHaptics(settings.haptics)

    fun answer(given: String, r: DrillResult) {
        if (result != null) return
        picked = given
        result = r
        onAnswered(r != DrillResult.Wrong, given.ifBlank { null })
        haptics.answer(r != DrillResult.Wrong)
        if (r != DrillResult.Wrong && settings.autoplay != Autoplay.Never) onSpeak(exercise.sentence)
    }

    /** Checks the sentence that the tiles make. */
    fun check() {
        if (toGo > 0) return
        val words = chosenIdx.map { tiles[it] }
        answer((listOf(Lessons.joined(exercise, words)) + Lessons.ending(exercise.answer)).joinToString(" ").trim().replace(" .", "."), if (Lessons.checkTiles(exercise, words)) DrillResult.Correct else DrillResult.Wrong)
    }

    // Where the focus goes as a tile that had it moves: its position, or CHECK.
    var goTo by remember(key) { mutableStateOf<Int?>(null) }
    val pageKeys = LocalPageKeys.current
    val focusNow = LocalFocusManager.current

    /** Changes the sentence from the number keys. No tile keeps the focus then, or Enter would press it. */
    fun put(to: List<Int>) {
        goTo = null
        if (pageKeys?.idle != true) focusNow.clearFocus()
        chosen = to.joinToString(",")
    }

    val picks = (exercise.type == ExerciseType.Gap || exercise.type == ExerciseType.Reply) && !typedGap
    AnswerKeys(
        count = if (picks) choices.size else tiles.size,
        choosing = result == null,
        onChoose = {
            if (picks) {
                val choice = choices[it]
                answer(choice, Lessons.check(exercise, choice))
            } else if (it !in chosenIdx) {
                put(chosenIdx + it)
            }
        },
        onNext = onNext,
        onCheck = ::check,
    )
    KeyHandler(enabled = result == null && chosenIdx.isNotEmpty()) { event ->
        (event.key == Key.Backspace && event.isPlainPress()).also { if (it) put(chosenIdx.dropLast(1)) }
    }
    QuestionPage(
        key = key,
        answered = result != null,
        onNext = onNext,
        feedback = {
            result?.let { r ->
                Feedback(
                    r, exercise, picked, typedGap, comesBack = comesBack.takeUnless { repeat }, rule = rule,
                    aboutExtra = aboutExtra.takeIf { chosenIdx.any { tiles.getOrNull(it) == exercise.extra.firstOrNull() } }, onSpeak = onSpeak, onNext = onNext,
                    onCountRight = {
                        result = DrillResult.Correct
                        onOverruled()
                    },
                )
            }
        },
        typed = typedGap || exercise.type == ExerciseType.Translate,
        ask = {
            val gap = exercise.type == ExerciseType.Gap
            val shown = when (exercise.type) {
                ExerciseType.Gap -> fr(if (result != null) exercise.sentence else exercise.fr.orEmpty().replace(Lessons.GAP, "_____"))
                ExerciseType.Reply -> fr(exercise.line.orEmpty())
                ExerciseType.Build, ExerciseType.Translate -> en(exercise.en)
            }
            val rewarded = settings.lessonRewards && streak >= 2
            val under = if (gap) exercise.en else if (exercise.type == ExerciseType.Reply) exercise.lineEn else null
            Ask(
                line = stringResource(
                    when (exercise.type) {
                        ExerciseType.Gap -> Res.string.lesson_gap_prompt
                        ExerciseType.Reply -> Res.string.lesson_reply_prompt
                        ExerciseType.Build -> when (exercise.extra.size) {
                            0 -> Res.string.lesson_build_prompt
                            1 -> Res.string.lesson_build_prompt_extra
                            else -> Res.string.lesson_build_prompt_some
                        }
                        ExerciseType.Translate -> Res.string.lesson_translate_prompt
                    },
                ),
                asked = shown,
                filled = if (gap) exercise.sentence else shown,
                onListen = if (exercise.type == ExerciseType.Reply) { { onSpeak(exercise.line.orEmpty()) } } else null,
                tags = if (!repeat && !rewarded) null else {
                    {
                        if (repeat) Tag(stringResource(Res.string.conj_again_badge), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                        if (rewarded) StreakBadge(streak)
                    }
                },
                under = under?.let { text ->
                    { CentredLine(en(text), MaterialTheme.typography.bodyMedium) }
                },
            ) { style ->
                if (gap || exercise.type == ExerciseType.Reply) FrenchText(shown, style, answered = result != null) else Text(shown, style = style)
            }
        },
    ) {
        when (exercise.type) {
            ExerciseType.Gap, ExerciseType.Reply -> if (typedGap) {
                TypedAnswer(key, stringResource(Res.string.mistakes_type_here), open = result == null, onShow = { answer("", DrillResult.Wrong) }) {
                    answer(it, Lessons.checkTyped(exercise, it, settings.strictAccents))
                }
            } else {
                choices.forEachIndexed { index, choice ->
                    AnswerChoice(
                        fr(choice), index,
                        answered = result != null,
                        right = result != null && choice == exercise.answer,
                        wrong = result != null && choice != exercise.answer && choice == picked,
                    ) { answer(choice, Lessons.check(exercise, choice)) }
                }
            }
            ExerciseType.Build -> {
                val ending = Lessons.ending(exercise.answer)
                // With the keyboard, a word that goes up into the sentence takes the focus along, and Tab
                // would start again from the top of the page. It goes on to the word beside it instead.
                val focus = remember(key) { FocusRequester() }
                fun change(to: List<Int>, next: Int) {
                    goTo = next.takeIf { pageKeys?.byKeys == true }
                    chosen = to.joinToString(",")
                }
                LaunchedEffect(key, chosen) { if (goTo != null && result == null) { val _ = runCatching { focus.requestFocus() } } }
                fun Modifier.nextStop(stop: Int) = if (goTo == stop) focusRequester(focus) else this
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    border = panelOutline(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp),
                ) {
                    FlowRow(
                        Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (chosenIdx.isEmpty()) {
                            Text(
                                stringResource(pointerWording(Res.string.lesson_build_tap)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(6.dp),
                            )
                        }
                        chosenIdx.forEachIndexed { pos, i ->
                            WordTile(fr(tiles[i]), enabled = result == null, Modifier.nextStop(i)) {
                                val left = chosenIdx.filterIndexed { p, _ -> p != pos }
                                change(left, left.getOrNull(pos) ?: left.lastOrNull() ?: i)
                            }
                        }
                        if (chosenIdx.isNotEmpty() && ending.isNotEmpty()) {
                            Text(fr(" $ending").trim(), style = ExampleStyle.copy(fontFamily = LocalCardFont.current), modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
                if (result == null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tiles.forEachIndexed { i, tile ->
                            // A chosen tile leaves its place empty, so the others stay under the finger.
                            val taken = i in chosenIdx
                            WordTile(fr(tile), enabled = !taken, modifier = if (taken) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier.nextStop(i), number = i) {
                                val left = tiles.indices - chosenIdx.toSet() - i
                                change(chosenIdx + i, left.firstOrNull { it > i } ?: left.lastOrNull() ?: CHECK)
                            }
                        }
                    }
                    EqualButtons(Modifier.fillMaxWidth(), spacing = 12.dp) {
                        OutlinedButton(onClick = { change(emptyList(), 0) }, shapes = pressShapes(), enabled = chosenIdx.isNotEmpty(), modifier = Modifier.heightIn(min = 52.dp)) {
                            Text(stringResource(Res.string.lesson_build_clear))
                        }
                        Button(
                            onClick = ::check,
                            shapes = pressShapes(),
                            enabled = toGo == 0,
                            modifier = Modifier.heightIn(min = 52.dp).nextStop(CHECK),
                        ) { Text(stringResource(Res.string.study_check)) }
                    }
                    // Under the buttons, so they stay in place when it goes.
                    if (chosenIdx.isNotEmpty() && toGo > 0) {
                        Text(
                            pluralStringResource(Res.plurals.lesson_build_more, toGo, toGo),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            ExerciseType.Translate -> {
                TypedAnswer(key, stringResource(Res.string.mistakes_type_here), open = result == null, onShow = { answer("", DrillResult.Wrong) }, sentence = true) {
                    answer(it, Lessons.check(exercise, it, settings.strictAccents))
                }
            }
        }
    }
}

/** How many tiles have a number key. */
private const val NUMBERED = 9

@Composable
private fun WordTile(text: String, enabled: Boolean, modifier: Modifier = Modifier, number: Int? = null, onClick: () -> Unit) {
    val hyphen = if (text == "-") stringResource(Res.string.lesson_build_hyphen) else null
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        shapes = pressShapes(MaterialTheme.shapes.small),
    ) {
        // A screen reader would pass over the sign.
        val named = if (hyphen == null) Modifier else Modifier.clearAndSetSemantics { contentDescription = hyphen }
        if (number != null && number < NUMBERED) ChoiceKeyHint(number, Modifier.padding(end = 8.dp))
        Text(saidInFrench(text), named, style = MaterialTheme.typography.bodyLarge.copy(fontFamily = LocalCardFont.current))
    }
}

@Composable
private fun StreakBadge(streak: Int) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer, shape = MaterialTheme.shapes.small) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(pluralStringResource(Res.plurals.lesson_streak, streak, streak), style = MaterialTheme.typography.labelMedium)
        }
    }
}

/**
 * The answer's verdict and reason. The sentence is written out, so its words can be tapped, unless
 * a gap above has it whole already; after a wrong pick or a slip there, only the missing word is.
 */
@Composable
private fun Feedback(
    result: DrillResult,
    exercise: Exercise,
    picked: String?,
    typed: Boolean,
    comesBack: StringResource?,
    rule: RuleLink?,
    aboutExtra: String?,
    onSpeak: (String) -> Unit,
    onNext: () -> Unit,
    onCountRight: () -> Unit,
) {
    val good = result != DrillResult.Wrong
    // A typed translation or word can be right in a way the lesson didn't list.
    val unlisted = !picked.isNullOrBlank() && (exercise.type == ExerciseType.Translate || (typed && !Lessons.isWrongChoice(exercise, picked)))
    val overrule = if (!good && unlisted) AnswerLink(stringResource(Res.string.conj_count_right), onClick = onCountRight) else null
    val accentsOnly = !good && picked != null && (typed || !exercise.isChoice) && Lessons.accentsOnly(exercise, picked)
    AnswerPanel(
        good = good,
        onNext = onNext,
        title = if (accentsOnly) stringResource(Res.string.mistakes_incorrect_accents) else stringResource(
            when (result) {
                DrillResult.Correct -> Res.string.mistakes_correct
                DrillResult.AccentSlip -> Res.string.mistakes_accent
                DrillResult.Wrong -> Res.string.mistakes_incorrect
            },
        ),
        onListen = { onSpeak(exercise.sentence) },
        links = listOfNotNull(overrule),
        rule = rule,
        asked = !good && picked.isNullOrBlank(),
    ) {
        if (exercise.type != ExerciseType.Gap || result != DrillResult.Correct) {
            FrenchText(fr(if (exercise.type == ExerciseType.Gap) exercise.answer else exercise.sentence), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true)
        }
        if (exercise.type == ExerciseType.Reply) Text(en(exercise.en), style = MaterialTheme.typography.bodySmall)
        exercise.why?.let { Text(fr(it), style = MaterialTheme.typography.bodyMedium) }
        if (!good && aboutExtra != null) Text(aboutExtra, style = MaterialTheme.typography.bodyMedium)
        if (typed || !exercise.isChoice) AlsoRight(exercise.accept.map { fr(it) })
        if (!good && !picked.isNullOrBlank() && (typed || !exercise.isChoice)) {
            Text(stringResource(Res.string.mistakes_you_answered, fr(picked)), style = MaterialTheme.typography.bodySmall)
        }
        if (!good && comesBack != null) Text(stringResource(comesBack), style = MaterialTheme.typography.bodySmall)
    }
}
