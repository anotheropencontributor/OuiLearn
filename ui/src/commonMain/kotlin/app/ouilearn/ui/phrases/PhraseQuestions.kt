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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.phrases.LinkFunction
import app.ouilearn.core.phrases.PhraseExample
import app.ouilearn.core.phrases.PhraseExercise
import app.ouilearn.core.phrases.PhraseItem
import app.ouilearn.core.phrases.PhraseQuestion
import app.ouilearn.core.phrases.PhraseResult
import app.ouilearn.data.Autoplay
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.AnswerChoice
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.AnswerLink
import app.ouilearn.ui.components.AnswerPanel
import app.ouilearn.ui.components.Ask
import app.ouilearn.ui.components.CentredLine
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.LocalAside
import app.ouilearn.ui.components.QuestionPage
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.TypedAnswer
import app.ouilearn.ui.components.answerStyle
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.asTallAsLetters
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.quotesInFrench
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_next
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.conj_again_badge
import app.ouilearn.ui.res.conj_count_right
import app.ouilearn.ui.res.gender_in_fsrs
import app.ouilearn.ui.res.link_addition
import app.ouilearn.ui.res.link_cause
import app.ouilearn.ui.res.link_choice
import app.ouilearn.ui.res.link_conclusion
import app.ouilearn.ui.res.link_condition
import app.ouilearn.ui.res.link_consequence
import app.ouilearn.ui.res.link_contrast
import app.ouilearn.ui.res.link_purpose
import app.ouilearn.ui.res.link_rephrasing
import app.ouilearn.ui.res.link_time
import app.ouilearn.ui.res.link_topic
import app.ouilearn.ui.res.mistakes_accent
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.mistakes_you_answered
import app.ouilearn.ui.res.phrase_also_right
import app.ouilearn.ui.res.phrase_blank
import app.ouilearn.ui.res.phrase_choice_gloss
import app.ouilearn.ui.res.phrase_choice_yours
import app.ouilearn.ui.res.phrase_comes_back
import app.ouilearn.ui.res.phrase_other_choices
import app.ouilearn.ui.res.phrase_q_function
import app.ouilearn.ui.res.phrase_q_gap
import app.ouilearn.ui.res.phrase_q_gap_type
import app.ouilearn.ui.res.phrase_q_in_french
import app.ouilearn.ui.res.phrase_q_meaning
import app.ouilearn.ui.res.phrase_see_results
import app.ouilearn.ui.res.phrase_sentence_used
import app.ouilearn.ui.res.phrase_type_missing
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PhraseQuestionPage(vm: PhraseViewModel, settings: Settings, onOpen: (PhraseItem) -> Unit) {
    val container = appContainer()
    val asked by vm.asked.collectAsStateWithLifecycle()
    val aside by vm.aside.collectAsStateWithLifecycle()
    val answer by vm.answer.collectAsStateWithLifecycle()
    val number by vm.number.collectAsStateWithLifecycle()
    val round by vm.round.collectAsStateWithLifecycle()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    val own by vm.own.collectAsStateWithLifecycle()
    val feedback = rememberHaptics(settings.haptics)
    val q = asked ?: return
    val speak: (String) -> Unit = { container.speaker.speak(it, settings) }

    // Once per answer, and again only when "Count it as right" changes it: not each time the
    // question comes back on screen, after the word's page or a rotation.
    var cued by rememberSaveable(number) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(answer) {
        val a = answer ?: return@LaunchedEffect
        if (cued == a.right) return@LaunchedEffect
        val first = cued == null
        cued = a.right
        feedback.answer(a.right)
        if (a.right) container.sounds.play(Sound.Correct, settings)
        // Only after the answer, which it can give away.
        if (first && settings.autoplay != Autoplay.Never) speak(q.item.term)
    }

    fun submit(given: String) = vm.answer(given, settings.strictAccents)

    AnswerKeys(
        count = if (q.typed) 0 else q.choices.size,
        choosing = answer == null,
        onChoose = { submit(q.choices[it]) },
        onNext = vm::next,
    )
    CompositionLocalProvider(LocalAside provides aside) { QuestionPage(
        key = number,
        answered = answer != null,
        onNext = vm::next,
        feedback = {
            answer?.let { a ->
                val item = q.item
                val added = item.id in inQueue || item.id in own
                Feedback(
                    q, a,
                    firstTry = !round.isRepeat,
                    onListen = { speak(item.term) },
                    countRight = if (!a.right && q.typed && a.given.isNotBlank()) AnswerLink(stringResource(Res.string.conj_count_right), onClick = vm::overrule) else null,
                    add = AnswerLink(stringResource(if (added) Res.string.gender_in_fsrs else Res.string.word_add), done = added) { vm.add(listOf(item)) },
                    open = AnswerLink(stringResource(Res.string.action_open_entry)) { onOpen(item) },
                    next = stringResource(if (round.isLast) Res.string.phrase_see_results else Res.string.action_next),
                    onNext = vm::next,
                )
            }
        },
        typed = q.typed,
        ask = {
            Prompt(q, repeat = round.isRepeat, answered = answer != null, onSpeak = speak)
        },
    ) {
        if (q.typed) {
            TypedAnswer(number, stringResource(Res.string.phrase_type_missing), open = answer == null, onShow = { submit(" ") }, onCheck = { submit(it) })
        } else {
            q.choices.forEachIndexed { index, choice ->
                val right = answer != null && choice in q.right
                AnswerChoice(choiceText(q, choice), index, answered = answer != null, right = right, wrong = answer != null && !right && choice == answer?.given, french = q.answersInFrench) { submit(choice) }
            }
        }
    } }
}

private val PhraseQuestion.answersInFrench get() = exercise == PhraseExercise.InFrench || exercise == PhraseExercise.Gap

@Composable
private fun choiceText(q: PhraseQuestion, choice: String): String = when (q.exercise) {
    PhraseExercise.Meaning -> en(choice)
    PhraseExercise.Function -> functionLabel(choice)
    PhraseExercise.InFrench, PhraseExercise.Gap -> fr(choice)
}

@Composable
private fun Prompt(q: PhraseQuestion, repeat: Boolean, answered: Boolean, onSpeak: (String) -> Unit) {
    val example = q.example
    val gap = q.exercise == PhraseExercise.Gap
    if (gap && example == null) return
    val shown = when {
        gap -> withBlank(example!!, stringResource(Res.string.phrase_blank))
        q.exercise == PhraseExercise.InFrench -> en(q.item.meaning)
        else -> fr(q.item.term)
    }
    // A word with one job is shown at work; with several, the example might show another job than the
    // one offered among the choices.
    val atWork = example?.takeIf { q.exercise == PhraseExercise.Function && q.item.functions.size == 1 && it.hasGap }
    Ask(
        line = stringResource(
            when (q.exercise) {
                PhraseExercise.Meaning -> Res.string.phrase_q_meaning
                PhraseExercise.InFrench -> Res.string.phrase_q_in_french
                PhraseExercise.Gap -> if (q.typed) Res.string.phrase_q_gap_type else Res.string.phrase_q_gap
                PhraseExercise.Function -> Res.string.phrase_q_function
            },
        ),
        asked = shown,
        onListen = if (gap || q.exercise == PhraseExercise.InFrench) null else { { onSpeak(q.item.term) } },
        tags = {
            if (LocalAside.current == null) Tag(q.item.level.name, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            if (repeat) {
                Tag(stringResource(Res.string.conj_again_badge), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
            }
        },
        under = when {
            gap -> {
                { CentredLine(en(example!!.en), MaterialTheme.typography.bodyMedium) }
            }
            atWork != null -> {
                {
                    val sentence = highlighted(atWork)
                    val style = ExampleStyle.copy(fontFamily = LocalCardFont.current, textAlign = TextAlign.Center)
                    FrenchText(sentence, style, answered = answered, modifier = Modifier.asTallAsLetters(sentence.text, style, balanced = true))
                }
            }
            else -> null
        },
    ) { style ->
        when {
            gap && answered -> FrenchText(highlighted(example!!, answerStyle()), style, answered = true)
            gap -> {
                // Read aloud with a pause for the gap rather than the underscores.
                val spoken = saidInFrench(withBlank(example!!, " … "))
                Text(shown, style = style, modifier = Modifier.clearAndSetSemantics { text = spoken })
            }
            q.exercise == PhraseExercise.InFrench -> Text(shown, style = style)
            else -> FrenchText(shown, style, answered)
        }
    }
}

/**
 * The example with its gap shown as a blank. Each side is spaced for the learner's region on its own.
 * A gap that took an elided word's apostrophe is followed by a space, so the blank doesn't run into
 * the next word: « _____ il fasse beau ».
 */
@Composable
private fun withBlank(example: PhraseExample, blank: String): String =
    fr(example.fr.substring(0, example.gapStart)) + blank + (if (example.elided && !blank.endsWith(' ')) " " else "") +
        fr(example.fr.substring(example.gapEnd))

/** The example with the phrase in bold, or in the [mark] of a question that is bold itself. As it is when the phrase wasn't found in it. */
@Composable
internal fun highlighted(example: PhraseExample, mark: SpanStyle = SpanStyle(fontWeight = FontWeight.SemiBold)): AnnotatedString {
    if (!example.hasGap) return AnnotatedString(fr(example.fr))
    val before = fr(example.fr.substring(0, example.gapStart))
    val missing = fr(example.missing)
    val after = fr(example.fr.substring(example.gapEnd))
    return buildAnnotatedString {
        append(before)
        withStyle(mark) { append(missing) }
        append(after)
    }
}

/**
 * The verdict, then the phrase, what it means and, for a linking word, what it does: the point of
 * the question. After a wrong pick, it also says what that choice is. What the others are waits
 * behind a link, for a learner who guessed and wants to see why they didn't fit.
 */
@Composable
private fun Feedback(
    q: PhraseQuestion,
    answer: PhraseAnswer,
    firstTry: Boolean,
    onListen: () -> Unit,
    countRight: AnswerLink?,
    add: AnswerLink,
    open: AnswerLink,
    next: String,
    onNext: () -> Unit,
) {
    val good = answer.right
    val exampleStyle = ExampleStyle.copy(fontFamily = LocalCardFont.current)
    val others = q.choices.filter { it !in q.right && it in q.glosses }
    val (picked, rest) = others.partition { it == answer.given }
    var othersShown by rememberSaveable { mutableStateOf(false) }
    val showOthers = if (rest.isNotEmpty() && !othersShown) AnswerLink(stringResource(Res.string.phrase_other_choices)) { othersShown = true } else null
    AnswerPanel(
        good = good,
        onNext = onNext,
        title = stringResource(
            when {
                answer.result == PhraseResult.AccentSlip -> Res.string.mistakes_accent
                answer.result == PhraseResult.AlsoRight -> Res.string.phrase_also_right
                good -> Res.string.mistakes_correct
                else -> Res.string.mistakes_incorrect
            },
        ),
        next = next,
        onListen = onListen,
        links = listOfNotNull(add, countRight, showOthers, open),
        asked = !good && answer.given.isBlank(),
    ) {
        if (q.typed && answer.result == PhraseResult.AlsoRight) {
            Text(stringResource(Res.string.phrase_sentence_used, fr(q.example?.missing.orEmpty())), style = MaterialTheme.typography.bodySmall)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FrenchText(fr(q.item.term), MaterialTheme.typography.titleMedium.copy(fontFamily = LocalCardFont.current), answered = true)
            Text(en(q.item.meaning), style = MaterialTheme.typography.bodyMedium)
            if (q.item.functions.isNotEmpty()) {
                Text(q.item.functions.sortedBy { it.ordinal }.map { functionLabel(it.name) }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
            }
        }
        picked.forEach { YourChoice(q, it) }
        q.item.note?.let { Text(quotesInFrench(fr(it)), style = MaterialTheme.typography.bodySmall) }
        // A gap's sentence is whole again in the question above.
        q.example?.takeIf { q.exercise != PhraseExercise.Gap }?.let { ex ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FrenchText(highlighted(ex), exampleStyle, answered = true)
                Text(en(ex.en), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (!good && q.typed && answer.given.isNotBlank()) {
            Text(stringResource(Res.string.mistakes_you_answered, fr(answer.given)), style = MaterialTheme.typography.bodySmall)
        }
        if (othersShown) {
            Text(stringResource(Res.string.phrase_other_choices), style = MaterialTheme.typography.labelLarge)
            rest.forEach { ChoiceGloss(q, it) }
        }
        if (!good && firstTry) Text(stringResource(Res.string.phrase_comes_back), style = MaterialTheme.typography.bodySmall)
    }
}

/** The wrong [choice] the learner made, with what it is, so it doesn't read as one more meaning of the right phrase. */
@Composable
private fun YourChoice(q: PhraseQuestion, choice: String) {
    val gloss = q.glosses.getValue(choice)
    val line = when (q.exercise) {
        PhraseExercise.Meaning -> stringResource(Res.string.phrase_choice_yours, en(choice), fr(gloss))
        PhraseExercise.Function -> stringResource(Res.string.phrase_choice_yours, functionLabel(choice), fr(gloss))
        else -> stringResource(Res.string.phrase_choice_yours, fr(choice), en(gloss))
    }
    Text(line, style = MaterialTheme.typography.bodySmall)
}

/** What a wrong [choice] is: the phrase it means, or what it means itself. */
@Composable
private fun ChoiceGloss(q: PhraseQuestion, choice: String) {
    val gloss = q.glosses.getValue(choice)
    val line = when (q.exercise) {
        PhraseExercise.Meaning -> stringResource(Res.string.phrase_choice_gloss, fr(gloss), en(choice))
        PhraseExercise.Function -> stringResource(Res.string.phrase_choice_gloss, functionLabel(choice), fr(gloss))
        else -> stringResource(Res.string.phrase_choice_gloss, fr(choice), en(gloss))
    }
    Text(line, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun functionLabel(name: String): String {
    val function = LinkFunction.entries.firstOrNull { it.name == name } ?: return name
    return stringResource(
        when (function) {
            LinkFunction.Addition -> Res.string.link_addition
            LinkFunction.Contrast -> Res.string.link_contrast
            LinkFunction.Cause -> Res.string.link_cause
            LinkFunction.Consequence -> Res.string.link_consequence
            LinkFunction.Condition -> Res.string.link_condition
            LinkFunction.Purpose -> Res.string.link_purpose
            LinkFunction.Time -> Res.string.link_time
            LinkFunction.Conclusion -> Res.string.link_conclusion
            LinkFunction.Rephrasing -> Res.string.link_rephrasing
            LinkFunction.Topic -> Res.string.link_topic
            LinkFunction.Choice -> Res.string.link_choice
        },
    )
}
