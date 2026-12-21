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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import app.ouilearn.core.answer.Choices
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.Exercise
import app.ouilearn.core.lessons.ExerciseType
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.data.Autoplay
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.LocalRegion
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.answerColors
import app.ouilearn.ui.components.answerField
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.ChoiceKeyHint
import app.ouilearn.ui.components.NextKeyHint
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.RoundOverview
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.centredPage
import app.ouilearn.ui.components.cornerOverview
import app.ouilearn.ui.components.rememberArrival
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.components.springProgress
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.action_next
import app.ouilearn.ui.res.conj_again_badge
import app.ouilearn.ui.res.conj_count_right
import app.ouilearn.ui.res.lesson_build_clear
import app.ouilearn.ui.res.lesson_build_prompt
import app.ouilearn.ui.res.lesson_build_tap
import app.ouilearn.ui.res.lesson_gap_prompt
import app.ouilearn.ui.res.lesson_reply_prompt
import app.ouilearn.ui.res.lesson_streak
import app.ouilearn.ui.res.lesson_translate_prompt
import app.ouilearn.ui.res.mistakes_accent
import app.ouilearn.ui.res.mistakes_also
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.mistakes_type_here
import app.ouilearn.ui.res.mistakes_why_right
import app.ouilearn.ui.res.mistakes_why_wrong
import app.ouilearn.ui.res.mistakes_you_answered
import app.ouilearn.ui.res.phrase_comes_back
import app.ouilearn.ui.res.round_question_of
import app.ouilearn.ui.res.study_check
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlin.random.Random
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PractisePage(
    ui: LessonUi,
    onAnswered: (Boolean) -> Unit,
    onOverruled: () -> Unit,
    onNext: () -> Unit,
    onSpeak: (String) -> Unit,
) {
    val exercise = ui.round[ui.index] ?: return
    val corner = cornerOverview()
    Column(Modifier.centredPage().imePadding()) {
        // On a wide page the corner panel has the round.
        if (!corner) {
            LinearProgressIndicator(
                progress = springProgress(ui.index.toFloat() / ui.round.size),
                modifier = Modifier.fillMaxWidth(),
                drawStopIndicator = {},
            )
        }
        ExerciseCard(
            exercise = exercise,
            key = "${ui.roundSeed}-${ui.roundId}-${ui.index}",
            settings = ui.settings,
            streak = ui.streak,
            repeat = ui.round.isRepeat(ui.index),
            typedGap = Lessons.typesGap(exercise, ui.lesson?.level ?: Level.A1, ui.settings.lessonTypedGaps),
            onAnswered = onAnswered,
            onOverruled = onOverruled,
            onNext = onNext,
            onSpeak = onSpeak,
        )
    }
    Overview(corner) {
        RoundOverview(stringResource(Res.string.round_question_of, ui.index + 1, ui.round.size), progress = ui.index.toFloat() / ui.round.size)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseCard(
    exercise: Exercise,
    key: String,
    settings: Settings,
    streak: Int,
    repeat: Boolean,
    typedGap: Boolean,
    onAnswered: (Boolean) -> Unit,
    onOverruled: () -> Unit,
    onNext: () -> Unit,
    onSpeak: (String) -> Unit,
) {
    var result by rememberSaveable(key) { mutableStateOf<DrillResult?>(null) }
    var picked by rememberSaveable(key) { mutableStateOf<String?>(null) }
    var typed by rememberSaveable(key) { mutableStateOf("") }
    // Tiles chosen so far, as positions in the shuffled list, kept as text so rotation keeps them.
    var chosen by rememberSaveable(key) { mutableStateOf("") }
    val tiles = remember(key) { if (exercise.type == ExerciseType.Build) Lessons.shuffledTiles(exercise, Random(key.hashCode())) else emptyList() }
    val choices = remember(key) { Choices.order(exercise.choices, key) }
    val chosenIdx = chosen.split(',').mapNotNull { it.toIntOrNull() }
    val haptics = rememberHaptics(settings.haptics)

    fun answer(given: String, r: DrillResult) {
        if (result != null) return
        picked = given
        result = r
        onAnswered(r != DrillResult.Wrong)
        haptics.answer(r != DrillResult.Wrong)
        if (r != DrillResult.Wrong && settings.autoplay != Autoplay.Never) onSpeak(exercise.sentence)
    }

    val picks = (exercise.type == ExerciseType.Gap || exercise.type == ExerciseType.Reply) && !typedGap
    // A typed answer lets go of the field once checked, so Space or Enter reach Next.
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(result != null) { if (result != null && !picks) focus.clearFocus() }
    AnswerKeys(
        count = if (picks) choices.size else 0,
        choosing = result == null,
        onChoose = { val choice = choices[it]; answer(choice, Lessons.check(exercise, choice)) },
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(
                        when (exercise.type) {
                            ExerciseType.Gap -> Res.string.lesson_gap_prompt
                            ExerciseType.Reply -> Res.string.lesson_reply_prompt
                            ExerciseType.Build -> Res.string.lesson_build_prompt
                            ExerciseType.Translate -> Res.string.lesson_translate_prompt
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                if (repeat) {
                    Tag(stringResource(Res.string.conj_again_badge), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    Spacer(Modifier.width(8.dp))
                }
                if (settings.lessonRewards && streak >= 2) StreakBadge(streak)
            }

            when (exercise.type) {
                ExerciseType.Gap -> {
                    val shown = exercise.fr.orEmpty().replace(Lessons.GAP, if (result != null) exercise.answer else "_____")
                    Text(fr(shown), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                    Text(en(exercise.en), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ExerciseType.Reply -> {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large) {
                        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(fr(exercise.line.orEmpty()), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                                exercise.lineEn?.let { Text(en(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                            Tip(stringResource(Res.string.action_listen)) {
                                IconButton(onClick = { onSpeak(exercise.line.orEmpty()) }) {
                                    Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(Res.string.action_listen))
                                }
                            }
                        }
                    }
                }
                ExerciseType.Build, ExerciseType.Translate -> Text(en(exercise.en), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(4.dp))

            when (exercise.type) {
                ExerciseType.Gap, ExerciseType.Reply -> if (typedGap) {
                    TypedAnswer(key, typed, { typed = it }, open = result == null, sentence = false) {
                        answer(typed, Lessons.checkTyped(exercise, typed, settings.strictAccents))
                    }
                } else {
                    choices.forEachIndexed { index, choice ->
                        val shown = result != null
                        val colors = answerColors(right = shown && choice == exercise.answer, wrong = shown && choice != exercise.answer && choice == picked)
                        OutlinedButton(
                            onClick = { answer(choice, Lessons.check(exercise, choice)) },
                            shapes = pressShapes(),
                            colors = colors,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) {
                            ChoiceKeyHint(index, Modifier.padding(end = 12.dp))
                            Text(fr(choice))
                        }
                    }
                }
                ExerciseType.Build -> {
                    val ending = Lessons.ending(exercise.answer)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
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
                                Tile(fr(tiles[i]), enabled = result == null) {
                                    chosen = chosenIdx.filterIndexed { p, _ -> p != pos }.joinToString(",")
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
                                if (i !in chosenIdx) Tile(fr(tile), enabled = true) { chosen = (chosenIdx + i).joinToString(",") }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = { chosen = "" }, shapes = pressShapes(), enabled = chosenIdx.isNotEmpty(), modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                                Text(stringResource(Res.string.lesson_build_clear))
                            }
                            Button(
                                onClick = {
                                    val words = chosenIdx.map { tiles[it] }
                                    answer(words.joinToString(" ") + if (ending.isEmpty()) "" else " $ending", if (Lessons.checkTiles(exercise, words)) DrillResult.Correct else DrillResult.Wrong)
                                },
                                shapes = pressShapes(),
                                enabled = chosenIdx.isNotEmpty(),
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                            ) { Text(stringResource(Res.string.study_check)) }
                        }
                    }
                }
                ExerciseType.Translate -> TypedAnswer(key, typed, { typed = it }, open = result == null, sentence = true) {
                    answer(typed, Lessons.check(exercise, typed, settings.strictAccents))
                }
            }

            result?.let { r ->
                Feedback(r, exercise, picked, typedGap, onSpeak)
                if (r == DrillResult.Wrong && !repeat) {
                    Text(stringResource(Res.string.phrase_comes_back), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // A typed translation can be right in a way the lesson didn't list.
                if (r == DrillResult.Wrong && exercise.type == ExerciseType.Translate) {
                    OutlinedButton(
                        onClick = {
                            result = DrillResult.Correct
                            if (!repeat) onOverruled()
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

/** A French answer typed in, with the accent bar and Check until it is answered. */
@Composable
private fun TypedAnswer(key: String, typed: String, onTyped: (String) -> Unit, open: Boolean, sentence: Boolean, onCheck: () -> Unit) {
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var field by remember(key) {
        mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(typed, androidx.compose.ui.text.TextRange(typed.length)))
    }
    OutlinedTextField(
        value = field,
        onValueChange = {
            if (open) {
                field = it
                onTyped(it.text)
            }
        },
        label = { Text(stringResource(Res.string.mistakes_type_here)) },
        singleLine = true,
        readOnly = !open,
        keyboardOptions = KeyboardOptions(
            capitalization = if (sentence) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
            hintLocales = LocaleList(if (LocalRegion.current == Region.Quebec) "fr-CA" else "fr-FR"),
        ),
        keyboardActions = KeyboardActions(onDone = {
            if (typed.isNotBlank()) {
                keyboard?.hide()
                onCheck()
            }
        }),
        modifier = Modifier.fillMaxWidth().answerField(key, open),
    )
    if (open) {
        app.ouilearn.ui.components.FrenchAccentBar(
            onInsert = { accent ->
                field = app.ouilearn.ui.components.insertAccent(field, accent)
                onTyped(field.text)
            },
        )
        Button(
            onClick = {
                keyboard?.hide()
                onCheck()
            },
            shapes = pressShapes(),
            enabled = typed.isNotBlank(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text(stringResource(Res.string.study_check)) }
    }
}

@Composable
private fun Tile(text: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        shapes = pressShapes(MaterialTheme.shapes.small),
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge.copy(fontFamily = LocalCardFont.current))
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

@Composable
private fun Feedback(result: DrillResult, exercise: Exercise, picked: String?, typed: Boolean, onSpeak: (String) -> Unit) {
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
            if (!good && !picked.isNullOrBlank() && (typed || !exercise.isChoice)) {
                Text(stringResource(Res.string.mistakes_you_answered, fr(picked)), style = MaterialTheme.typography.bodySmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(fr(exercise.sentence), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                    if (exercise.type != ExerciseType.Build && exercise.type != ExerciseType.Translate) {
                        Text(en(exercise.en), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Tip(stringResource(Res.string.action_listen)) {
                    IconButton(onClick = { onSpeak(exercise.sentence) }) {
                        Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(Res.string.action_listen))
                    }
                }
            }
            if (exercise.type == ExerciseType.Translate && exercise.accept.isNotEmpty()) {
                Text(stringResource(Res.string.mistakes_also, exercise.accept.map { fr(it) }.joinToString(" · ")), style = MaterialTheme.typography.bodySmall)
            }
            exercise.why?.let { why ->
                Text(
                    stringResource(if (good) Res.string.mistakes_why_right else Res.string.mistakes_why_wrong),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(fr(why), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
