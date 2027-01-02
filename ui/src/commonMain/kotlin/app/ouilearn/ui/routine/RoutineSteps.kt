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

package app.ouilearn.ui.routine

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.ouilearn.core.deck.Level
import app.ouilearn.core.reading.OwnText
import app.ouilearn.core.routine.ItemStatus
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.RoutineItem
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.routine.RoutineStep
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.text.Punctuation
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.whichtense.TenseGroup
import app.ouilearn.data.DataServices
import app.ouilearn.data.isOwnText
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.label
import app.ouilearn.ui.components.readAs
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.routine_amount_answers
import app.ouilearn.ui.res.routine_amount_lessons
import app.ouilearn.ui.res.routine_amount_new
import app.ouilearn.ui.res.routine_amount_phrases
import app.ouilearn.ui.res.routine_amount_reviews
import app.ouilearn.ui.res.routine_amount_rounds
import app.ouilearn.ui.res.routine_amount_texts
import app.ouilearn.ui.res.routine_amount_words
import app.ouilearn.ui.res.routine_detail_goal
import app.ouilearn.ui.res.routine_detail_own_goal
import app.ouilearn.ui.res.routine_detail_own_new
import app.ouilearn.ui.res.routine_done_lesson
import app.ouilearn.ui.res.routine_done_text
import app.ouilearn.ui.res.routine_lesson_finished
import app.ouilearn.ui.res.routine_line_lesson
import app.ouilearn.ui.res.routine_line_text
import app.ouilearn.ui.res.routine_reminder_item
import app.ouilearn.ui.res.routine_reminder_left
import app.ouilearn.ui.res.routine_reminder_more
import app.ouilearn.ui.res.routine_step_cards
import app.ouilearn.ui.res.routine_text_read
import app.ouilearn.ui.res.routine_topic
import app.ouilearn.ui.res.routine_until_finished
import app.ouilearn.ui.res.routine_until_read
import app.ouilearn.ui.res.today_lesson
import app.ouilearn.ui.res.today_text
import app.ouilearn.ui.smallwords.title
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.whichtense.title
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What a step is called: its [title], and in smaller type what narrows it or what it is. */
@Immutable
data class StepName(val title: String, val detail: String? = null, val french: Boolean = false) {
    /** The title as it is shown. A text's is French, and a screen reader hears it as such. */
    @Composable
    fun shown(): AnnotatedString = if (french) saidInFrench(title) else AnnotatedString(title)
}

/** What the app knows of a topic, a lesson, or a text that a step names. */
@Immutable
data class Named(val title: String, val level: Level? = null, val own: OwnText? = null)

/** The topics, lessons, and texts that [routine] names, without those no longer in the app. Null until they are read. */
@Composable
fun rememberNamed(routine: Routine): Map<RoutineStep, Named>? {
    val data = appContainer()
    val french = frenchUi()
    val steps = remember(routine.items) { routine.items.map { it.step }.filter { it.kind.needsOf } }
    val named by produceState<Map<RoutineStep, Named>?>(if (steps.isEmpty()) emptyMap() else null, steps, french) {
        if (steps.none { it.isOwnText }) value = data.named(steps, french)
        // A text of the learner's own can be given another title meanwhile.
        else data.texts.observe().collect { value = data.named(steps, french) }
    }
    return named?.mapValues { (_, it) -> it.copy(title = fr(it.title)) }
}

/** Whether this asks for a text that the learner added, or someone who sent the routine. */
internal val RoutineStep.isOwnText: Boolean get() = kind == RoutineKind.NamedText && isOwnText(of.orEmpty())

private suspend fun DataServices.named(steps: List<RoutineStep>, french: Boolean): Map<RoutineStep, Named> = buildMap {
    for (step in steps) named(step, french)?.let { put(step, it) }
}

private suspend fun DataServices.named(step: RoutineStep, french: Boolean): Named? = when (step.kind) {
    RoutineKind.Topic -> content.topics().firstOrNull { it.id == step.of }?.let { Named(it.title(french)) }
    RoutineKind.NamedLesson -> content.lessons().lessons.firstOrNull { it.id == step.of }?.let { Named(it.title(french), it.level) }
    RoutineKind.NamedText ->
        if (step.isOwnText) texts.get(step.of.orEmpty())?.let { Named(it.title, it.own?.level, it.own) }
        else content.reading().texts.firstOrNull { it.id == step.of }?.let { Named(it.title, it.level) }
    else -> null
}

/** What narrows [step], for a reminder to name it by: its tense, group, topic, lesson, or text. Null for any other step. */
suspend fun DataServices.nameOf(step: RoutineStep, french: Boolean): String? =
    when (step.kind) {
        RoutineKind.Conjugation -> VerbTense.entries.firstOrNull { it.name == step.of }?.let { getString(it.label) }
        RoutineKind.SmallWords -> WordGroup.of(step.of)?.let { getString(it.title) }
        RoutineKind.WhichTense -> TenseGroup.of(step.of)?.let { getString(it.title) }
        else -> named(step, french)?.title?.let(Punctuation::typographic)
    }

/** How many steps a reminder names. It says how many more there are. */
const val REMINDER_STEPS = 3

/** What a reminder says while the steps [left] are still to do. */
suspend fun DataServices.reminderText(left: List<ItemStatus>, french: Boolean): String {
    val items = left.take(REMINDER_STEPS).map { reminderItem(it, french) }
    val more = left.size - items.size
    return if (more == 0) getString(Res.string.routine_reminder_left, items.joinToString(", "))
    else getPluralString(Res.plurals.routine_reminder_more, more, *items.toTypedArray(), more)
}

/** A step in a reminder, with how much of it is left. */
suspend fun DataServices.reminderItem(left: ItemStatus, french: Boolean): String {
    val step = left.item.step
    val name = nameOf(step, french)
    return when {
        name != null && step.kind == RoutineKind.NamedLesson -> getString(Res.string.routine_line_lesson, name)
        name != null && step.kind == RoutineKind.NamedText -> getString(Res.string.routine_line_text, name)
        else -> getString(Res.string.routine_reminder_item, name ?: getString(step.kind.activity.counted), left.left)
    }
}

/** The titles of the topics, lessons, and texts [routine] names, without those no longer in the app. Null until they are read. */
@Composable
fun rememberStepTitles(routine: Routine): Map<RoutineStep, String>? = rememberNamed(routine)?.mapValues { it.value.title }

/** The name of [step] on a card, with the [titles] from [rememberStepTitles]. */
@Composable
fun stepName(step: RoutineStep, titles: Map<RoutineStep, String>): StepName {
    val title = titles[step]
    return when (step.kind) {
        RoutineKind.Reviews -> StepName(stringResource(Res.string.routine_step_cards))
        RoutineKind.Conjugation -> StepName(stringResource(step.kind.activity.title), VerbTense.entries.firstOrNull { it.name == step.of }?.let { tenseLabel(it) })
        RoutineKind.SmallWords -> StepName(stringResource(step.kind.activity.title), WordGroup.of(step.of)?.let { stringResource(it.title) })
        RoutineKind.WhichTense -> StepName(stringResource(step.kind.activity.title), TenseGroup.of(step.of)?.let { stringResource(it.title) })
        RoutineKind.Topic -> StepName(title ?: kindLabel(step.kind))
        RoutineKind.NamedLesson -> if (title == null) StepName(kindLabel(step.kind)) else StepName(title, stringResource(Res.string.today_lesson))
        RoutineKind.NamedText -> if (title == null) StepName(kindLabel(step.kind)) else StepName(title, stringResource(Res.string.today_text), french = true)
        else -> StepName(stringResource(step.kind.activity.title))
    }
}

/**
 * The square before a step, with a tick once it is [done], which a screen reader hears as a word of its row.
 * The days of the week are circles, so that the two don't look alike where they stand together.
 */
@Composable
fun StepMark(done: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val said = stringResource(Res.string.action_done)
    Box(
        modifier.size(26.dp).then(if (done) Modifier.background(scheme.primary, STEP_SHAPE) else Modifier.border(2.dp, scheme.outlineVariant, STEP_SHAPE)),
        contentAlignment = Alignment.Center,
    ) {
        if (done) Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(16.dp).readAs(said))
    }
}

private val STEP_SHAPE = RoundedCornerShape(7.dp)

/** The icon of a step on the pages of the routine. */
val RoutineKind.stepIcon: ImageVector
    get() = activity.icon ?: Icons.Outlined.Style

/** How much a step asks for, with its unit: "10 right answers". Nothing for one lesson or text, which is done once. */
@Composable
fun amountText(kind: RoutineKind, amount: Int): String? {
    val unit = when (kind) {
        RoutineKind.Reviews -> Res.plurals.routine_amount_reviews
        RoutineKind.NewWords -> Res.plurals.routine_amount_new
        RoutineKind.LeOuLa, RoutineKind.SmallWords, RoutineKind.WhichTense, RoutineKind.Conjugation, RoutineKind.Expressions, RoutineKind.Constructions, RoutineKind.LinkingWords -> Res.plurals.routine_amount_answers
        RoutineKind.Topic -> Res.plurals.routine_amount_words
        RoutineKind.Lessons -> Res.plurals.routine_amount_lessons
        RoutineKind.Readings, RoutineKind.Culture -> Res.plurals.routine_amount_texts
        RoutineKind.Mistakes -> Res.plurals.routine_amount_rounds
        RoutineKind.Situations -> Res.plurals.routine_amount_phrases
        RoutineKind.NamedLesson, RoutineKind.NamedText -> return null
    }
    return pluralStringResource(unit, amount, amount)
}

/**
 * What stands under a step's name. [mine] is the learner's own routine, where the daily goal and the
 * new cards a day are numbers; in a routine from someone else they are whatever the learner has.
 * [done] is a lesson or text done already.
 */
@Composable
fun stepDetail(item: RoutineItem, named: Map<RoutineStep, Named>, mine: Boolean, done: Boolean): String {
    val lesson = item.kind == RoutineKind.NamedLesson
    val level = named[item.step]?.level?.name
    val parts = when (item.kind) {
        RoutineKind.Reviews -> listOf(if (mine) stringResource(Res.string.routine_detail_goal, amountText(item.kind, item.target).orEmpty()) else stringResource(Res.string.routine_detail_own_goal))
        RoutineKind.NewWords -> listOf(if (mine) amountText(item.kind, item.target) else stringResource(Res.string.routine_detail_own_new))
        RoutineKind.Conjugation -> listOf(VerbTense.entries.firstOrNull { it.name == item.of }?.let { tenseLabel(it) }, amountText(item.kind, item.target))
        RoutineKind.SmallWords -> listOf(WordGroup.of(item.of)?.let { stringResource(it.title) }, amountText(item.kind, item.target))
        RoutineKind.WhichTense -> listOf(TenseGroup.of(item.of)?.let { stringResource(it.title) }, amountText(item.kind, item.target))
        RoutineKind.Topic -> listOf(stringResource(Res.string.routine_topic), amountText(item.kind, item.target))
        RoutineKind.NamedLesson, RoutineKind.NamedText -> listOf(
            stringResource(if (lesson) Res.string.today_lesson else Res.string.today_text),
            level,
            stringResource(
                when {
                    !done -> if (lesson) Res.string.routine_until_finished else Res.string.routine_until_read
                    mine -> if (lesson) Res.string.routine_lesson_finished else Res.string.routine_text_read
                    else -> if (lesson) Res.string.routine_done_lesson else Res.string.routine_done_text
                },
            ),
        )
        else -> listOf(amountText(item.kind, item.target))
    }
    return parts.filterNotNull().joinToString(" · ")
}

/** A step on the routine's page or in a routine someone sent: its icon, name, what it asks for, and its [days]. */
@Composable
fun StepLine(icon: ImageVector, title: AnnotatedString, detail: String, modifier: Modifier = Modifier, days: String? = null, end: @Composable () -> Unit = {}) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = PLACE_INSET, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            if (days != null) Text(days, style = MaterialTheme.typography.bodyMedium, color = scheme.primary)
        }
        end()
    }
}
