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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.phrases.PhraseDrill
import app.ouilearn.core.phrases.PhraseExercise
import app.ouilearn.core.phrases.PhraseItem
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.data.NotePage
import app.ouilearn.data.PhraseChoices
import app.ouilearn.data.PhraseSetup
import app.ouilearn.data.Settings
import app.ouilearn.data.Trainer
import app.ouilearn.ui.components.CheckRow
import app.ouilearn.ui.components.FamilyChip
import app.ouilearn.ui.components.FamilyChoice
import app.ouilearn.ui.components.FrenchHeading
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.NotePanel
import app.ouilearn.ui.components.NotePanelToCome
import app.ouilearn.ui.components.OptionRow
import app.ouilearn.ui.components.SetupPage
import app.ouilearn.ui.components.SetupTitle
import app.ouilearn.ui.components.TrainerCard
import app.ouilearn.ui.components.TrainerChoice
import app.ouilearn.ui.components.TrainerChoices
import app.ouilearn.ui.components.TrainerHeading
import app.ouilearn.ui.components.TrainerLayout
import app.ouilearn.ui.components.TrainerPage
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.detailLine
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.familyLabel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.readWhole
import app.ouilearn.ui.components.studyToday
import app.ouilearn.ui.notes.PinButton
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.family_help_trainer
import app.ouilearn.ui.res.family_near_levels
import app.ouilearn.ui.res.family_setup_help
import app.ouilearn.ui.res.family_setup_title
import app.ouilearn.ui.res.phrase_card_every
import app.ouilearn.ui.res.phrase_card_typed
import app.ouilearn.ui.res.phrase_day_another_construction
import app.ouilearn.ui.res.phrase_day_another_expression
import app.ouilearn.ui.res.phrase_day_another_linking
import app.ouilearn.ui.res.phrase_day_construction
import app.ouilearn.ui.res.phrase_day_expression
import app.ouilearn.ui.res.phrase_day_linking
import app.ouilearn.ui.res.phrase_day_open
import app.ouilearn.ui.res.phrase_ex_function
import app.ouilearn.ui.res.phrase_ex_function_help
import app.ouilearn.ui.res.phrase_ex_function_row
import app.ouilearn.ui.res.phrase_ex_gap
import app.ouilearn.ui.res.phrase_ex_gap_help
import app.ouilearn.ui.res.phrase_ex_in_french
import app.ouilearn.ui.res.phrase_ex_in_french_help
import app.ouilearn.ui.res.phrase_ex_meaning
import app.ouilearn.ui.res.phrase_ex_meaning_help
import app.ouilearn.ui.res.phrase_exercises_title
import app.ouilearn.ui.res.phrase_gaps_choose
import app.ouilearn.ui.res.phrase_gaps_choose_help
import app.ouilearn.ui.res.phrase_gaps_title
import app.ouilearn.ui.res.phrase_gaps_type
import app.ouilearn.ui.res.phrase_gaps_type_help
import app.ouilearn.ui.res.phrase_levels_for
import app.ouilearn.ui.res.phrase_levels_help
import app.ouilearn.ui.res.phrase_levels_help_mixed
import app.ouilearn.ui.res.phrase_levels_title
import app.ouilearn.ui.res.phrase_loading
import app.ouilearn.ui.res.phrase_not_enough
import app.ouilearn.ui.res.phrase_one_kind
import app.ouilearn.ui.res.phrase_round_size
import app.ouilearn.ui.res.phrase_round_title
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private fun exerciseLabel(exercise: PhraseExercise): Pair<StringResource, StringResource> = when (exercise) {
    PhraseExercise.Meaning -> Res.string.phrase_ex_meaning to Res.string.phrase_ex_meaning_help
    PhraseExercise.InFrench -> Res.string.phrase_ex_in_french to Res.string.phrase_ex_in_french_help
    PhraseExercise.Gap -> Res.string.phrase_ex_gap to Res.string.phrase_ex_gap_help
    PhraseExercise.Function -> Res.string.phrase_ex_function to Res.string.phrase_ex_function_help
}

/** The first page: what a round will ask, one kind of question to start at once, and a phrase of the learner's level. */
@Composable
internal fun PhraseStart(vm: PhraseViewModel, kind: PhraseKind, padding: PaddingValues, settings: Settings, onChange: () -> Unit, onOpen: (PhraseItem) -> Unit) {
    val items by vm.items.collectAsStateWithLifecycle()
    val choiceMap by vm.choices.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    val saved = choiceMap[kind] ?: PhraseChoices.defaults(kind)
    val choices = saved.forLevel(kind, level)
    val family by vm.family.collectAsStateWithLifecycle()
    val mixes by vm.mixes.collectAsStateWithLifecycle()
    val levels = remember(items, choices, level, family, mixes) { vm.levels(items.orEmpty(), choices) }
    val pool = remember(items, choices, level, family, mixes) { vm.pool(items.orEmpty(), choices) }
    val asks = remember(items, choices, level, family, mixes) { vm.questionCount(items.orEmpty(), choices) }
    val ready = asks > 0
    val askable = remember(items, choices, level, family, mixes) { if (items == null) PhraseChoices.exercisesFor(kind).sortedBy { it.ordinal } else vm.askable() }
    val result = settings.trainerResults[Trainer.of(kind)].takeIf { family == null }
    val questionCount = if (ready) asks else choices.roundSize
    val totals by appContainer().activityProgress.totals.collectAsStateWithLifecycle()
    val today = studyToday()
    val phrases = remember(items, level, today) { items?.let { phrasesOfTheDay(it, level, today) } ?: List(MOST_PHRASES) { null } }
    val every = choices.exercises.size == PhraseChoices.exercisesFor(kind).size
    val questions: @Composable (Dp) -> Unit = { top ->
        if (askable.isNotEmpty()) {
            TrainerHeading(stringResource(Res.string.phrase_one_kind), top = top)
            TrainerChoices(
                askable.map { exercise ->
                    val (name, help) = exerciseLabel(exercise)
                    TrainerChoice(stringResource(name), stringResource(if (exercise == PhraseExercise.Function) Res.string.phrase_ex_function_row else help)) { vm.start(exercise) }
                },
            )
        }
    }
    TrainerPage(
        padding,
        card = {
            TrainerCard(
                title = pluralStringResource(
                    kind.counted,
                    questionCount, questionCount,
                ),
                lines = listOf(detailLine(
                    family?.let { familyLabel(it) },
                    levelSpan(if (items == null) levels else pool.levels).ifEmpty { null },
                    if (every) {
                        stringResource(Res.string.phrase_card_every)
                    } else {
                        choices.exercises.sortedBy { it.ordinal }.map { stringResource(exerciseLabel(it).first).replaceFirstChar(Char::lowercase) }.joinToString(", ")
                    },
                    if (choices.typeGaps && PhraseExercise.Gap in choices.exercises) stringResource(Res.string.phrase_card_typed) else null,
                )),
                onStart = { vm.start() },
                onChange = onChange,
                result = result,
                ready = ready,
                loading = items == null,
                problem = if (items != null && !ready) stringResource(Res.string.phrase_not_enough) else null,
            )
        },
        choices = { layout ->
            if (layout == TrainerLayout.Large) {
                // Two columns of phrases, each as long as its own phrases make it.
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                    repeat(2) { column ->
                        Column(Modifier.weight(1f).readWhole()) {
                            phrases.filterIndexed { i, _ -> i % 2 == column }.forEachIndexed { i, item ->
                                PhraseOfTheDay(item, kind, another = column + i > 0, settings, onOpen, top = if (i == 0) 0.dp else Spacing.m)
                            }
                        }
                    }
                }
                return@TrainerPage
            }
            val columns = layout == TrainerLayout.Two
            questions(if (columns) 0.dp else Spacing.m)
            // The questions are shorter than the card with two phrases under it, so the third evens the columns out.
            if (columns) phrases.drop(2).take(1).forEach { PhraseOfTheDay(it, kind, another = true, settings, onOpen) }
        },
        worth = { layout ->
            if (layout == TrainerLayout.Large) questions(Spacing.m)
            else phrases.take(if (layout == TrainerLayout.Two) 2 else 1).forEachIndexed { i, item -> PhraseOfTheDay(item, kind, another = i > 0, settings, onOpen) }
        },
    )
}

/** « A2–B1 » for levels next to each other, and « A1, C2 » for others. */
internal fun levelSpan(levels: Set<Level>): String {
    val sorted = levels.sorted()
    val together = sorted.size > 1 && sorted.last().ordinal - sorted.first().ordinal == sorted.size - 1
    return if (together) "${sorted.first()}–${sorted.last()}" else sorted.joinToString(", ")
}

/**
 * Phrases with an example at the learner's [level], or the nearest one that has any, others each [day].
 * The first is the only one on a phone. Those after it are far from it in the list, so that tomorrow
 * doesn't bring one of them again.
 */
internal fun phrasesOfTheDay(items: List<PhraseItem>, level: Level, day: Long): List<PhraseItem> {
    val shown = items.filter { item -> item.card && item.examples.any { it.hasGap } }
    val near = shown.map { it.level }.toSet().minByOrNull { kotlin.math.abs(it.ordinal - level.ordinal) } ?: return emptyList()
    // In an order of its own, since the deck lists its phrases by subject.
    val order = shown.filter { it.level == near }.sortedBy { it.id }.shuffled(Random(DAY_SEED))
    val count = minOf(PHRASES_A_DAY, order.size)
    val step = order.size / count
    // The first three are the same on any page, and those only a large window shows come from between them.
    val places = List(count) { it * step } + List(count) { it * step + step / 2 } + List(count) { it * step + step / 4 }
    return places.map { order[(day + it).mod(order.size)] }.distinct().take(MOST_PHRASES)
}

/** How many phrases a page in two columns shows, and how many a large window does. */
private const val PHRASES_A_DAY = 3
private const val MOST_PHRASES = 8

private const val DAY_SEED = 1

/** About how high the panel of a phrase is. */
private val PHRASE_HEIGHT = 150.dp

/** One of the day's phrases under its heading, with the way to its card, or its place until it is read. */
@Composable
private fun PhraseOfTheDay(item: PhraseItem?, kind: PhraseKind, another: Boolean, settings: Settings, onOpen: (PhraseItem) -> Unit, top: Dp = Spacing.m) {
    val heading = when (kind) {
        PhraseKind.Expressions -> if (another) Res.string.phrase_day_another_expression else Res.string.phrase_day_expression
        PhraseKind.Constructions -> if (another) Res.string.phrase_day_another_construction else Res.string.phrase_day_construction
        PhraseKind.LinkingWords -> if (another) Res.string.phrase_day_another_linking else Res.string.phrase_day_linking
    }
    if (item == null) {
        TrainerHeading(stringResource(heading), stringResource(Res.string.phrase_day_open), top, waiting = true)
        NotePanelToCome(PHRASE_HEIGHT)
        return
    }
    TrainerHeading(stringResource(heading), stringResource(Res.string.phrase_day_open), top) { onOpen(item) }
    PhrasePanel(item, settings)
}

/** A phrase with its meaning and one example, on yellow. The speaker reads the phrase, then the example. */
@Composable
private fun PhrasePanel(item: PhraseItem, settings: Settings) {
    val container = appContainer()
    val example = item.examples.first { it.hasGap }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    NotePanel(
        french = { FrenchHeading(fr(item.term)) },
        onListen = { container.speaker.speak("${item.term}. ${example.fr}", settings) },
        pin = { PinButton(item.term, listOf(en(item.meaning), fr(example.fr), en(example.en)).joinToString("\n"), NotePage(NoteLinkKind.Entry, item.id)) },
    ) {
        Text(en(item.meaning), color = quiet)
        FrenchText(highlighted(example), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true, modifier = Modifier.padding(top = Spacing.s))
        Text(en(example.en), color = quiet)
    }
}

@Composable
internal fun PhraseSetup(vm: PhraseViewModel, kind: PhraseKind, onFamily: (PhraseFamily?) -> Unit) {
    val all by vm.items.collectAsStateWithLifecycle()
    val choiceMap by vm.choices.collectAsStateWithLifecycle()
    val level by vm.level.collectAsStateWithLifecycle()
    val choices = (choiceMap[kind] ?: PhraseChoices.defaults(kind)).forLevel(kind, level)
    val items = all
    val byLevel = items.orEmpty().groupingBy { it.level }.eachCount()
    val family by vm.family.collectAsStateWithLifecycle()
    val mixes by vm.mixes.collectAsStateWithLifecycle()
    val levels = remember(items, choices, level, family, mixes) { vm.levels(items.orEmpty(), choices) }
    val ready = remember(items, choices, level, family, mixes) { items != null && vm.questionCount(items, choices) > 0 }
    val families = PhraseFamily.entries.filter { it.group.type in kind.types }
    SetupPage(ready, onStart = { vm.start() }, problem = if (items != null && !ready) stringResource(Res.string.phrase_not_enough) else null) {
        if (families.isNotEmpty()) {
            SetupTitle(stringResource(Res.string.family_setup_title))
            Text(stringResource(Res.string.family_setup_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val counts = remember(items) { items?.flatMap { it.families }?.groupingBy { FamilyChoice(it) }?.eachCount() }
            FamilyChip(family?.let(::FamilyChoice), families, counts, stringResource(Res.string.family_help_trainer)) { onFamily(it?.family) }
            val joined = remember(items, choices, level, family, mixes) { vm.pool(items.orEmpty(), choices).levels - levels }
            if (family != null && joined.isNotEmpty()) {
                Text(stringResource(Res.string.family_near_levels, levelSpan(joined)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SetupTitle(stringResource(Res.string.phrase_exercises_title))
        PhraseChoices.exercisesFor(kind).sortedBy { it.ordinal }.forEach { exercise ->
            val checked = exercise in choices.exercises
            val (title, help) = exerciseLabel(exercise)
            // The last kind of question can't be unticked: a round needs one.
            val enabled = !checked || choices.exercises.size > 1
            CheckRow(stringResource(title), stringResource(help), checked, enabled) { on ->
                vm.update { it.copy(exercises = if (on) choices.exercises + exercise else choices.exercises - exercise, exercisesPicked = true) }
            }
        }
        if (PhraseExercise.Gap in choices.exercises) {
            SetupTitle(stringResource(Res.string.phrase_gaps_title))
            OptionRow(stringResource(Res.string.phrase_gaps_choose), stringResource(Res.string.phrase_gaps_choose_help), !choices.typeGaps) {
                vm.update { it.copy(typeGaps = false, typeGapsPicked = true) }
            }
            OptionRow(stringResource(Res.string.phrase_gaps_type), stringResource(Res.string.phrase_gaps_type_help), choices.typeGaps) {
                vm.update { it.copy(typeGaps = true, typeGapsPicked = true) }
            }
        }
        SetupTitle(stringResource(Res.string.phrase_levels_title))
        Text(stringResource(if (mixes && family == null) Res.string.phrase_levels_help_mixed else Res.string.phrase_levels_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (items == null) {
            Text(stringResource(Res.string.phrase_loading), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Level.entries.filter { it in byLevel }.forEach { l ->
            val checked = l in levels
            val count = byLevel[l] ?: 0
            CheckRow(l.name, pluralStringResource(kind.counted, count, grouped(count)), checked, enabled = !checked || levels.size > 1) { on ->
                vm.update { it.copy(levels = if (on) levels + l else levels - l, levelsPicked = true) }
            }
        }
        if (choices.levelsPicked && (mixes || levels != PhraseDrill.defaultLevels(level, byLevel.keys))) {
            TextButton(onClick = { vm.update { it.copy(levelsPicked = false) } }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.phrase_levels_for, level.name))
            }
        }
        SetupTitle(stringResource(Res.string.phrase_round_title))
        PhraseDrill.ROUND_SIZES.forEach { size ->
            OptionRow(pluralStringResource(Res.plurals.phrase_round_size, size, size), null, choices.roundSize == size) {
                vm.update { it.copy(roundSize = size) }
            }
        }
    }
}
