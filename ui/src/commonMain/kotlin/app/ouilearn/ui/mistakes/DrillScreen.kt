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

import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.answer.Choices
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.mistakes.Drill
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.mistakes.Mistakes
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.practice.Mixed
import app.ouilearn.core.practice.Round
import app.ouilearn.data.Autoplay
import app.ouilearn.data.NotePage
import app.ouilearn.data.Trainer
import app.ouilearn.ui.components.AlsoRight
import app.ouilearn.ui.components.AnswerChoice
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.AnswerLink
import app.ouilearn.ui.components.AnswerPanel
import app.ouilearn.ui.components.Ask
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.CentredLine
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndRound
import app.ouilearn.ui.components.EndSound
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.GapText
import app.ouilearn.ui.components.LocalAside
import app.ouilearn.ui.components.MissedSentence
import app.ouilearn.ui.components.MissedSentences
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.QuestionPage
import app.ouilearn.ui.components.QuietAfterwards
import app.ouilearn.ui.components.RoundBar
import app.ouilearn.ui.components.RoundOverview
import app.ouilearn.ui.components.RoundPlace
import app.ouilearn.ui.components.RuleLink
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.TypedAnswer
import app.ouilearn.ui.components.answerStyle
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.filledIn
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.harder
import app.ouilearn.ui.components.infoItem
import app.ouilearn.ui.components.keepResult
import app.ouilearn.ui.components.quotesInFrench
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.rememberRound
import app.ouilearn.ui.components.rememberRounds
import app.ouilearn.ui.components.rewardsItem
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.shownTitle
import app.ouilearn.ui.entry.reportItem
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.conj_again_badge
import app.ouilearn.ui.res.conj_count_right
import app.ouilearn.ui.res.lesson_gap_prompt
import app.ouilearn.ui.res.lesson_translate_prompt
import app.ouilearn.ui.res.mistake_rule
import app.ouilearn.ui.res.mistake_rule_lesson
import app.ouilearn.ui.res.mistakes_accent
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.mistakes_mix_title
import app.ouilearn.ui.res.mistakes_type_here
import app.ouilearn.ui.res.mistakes_you_answered
import app.ouilearn.ui.res.phrase_comes_back
import app.ouilearn.ui.res.report_title_question
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlin.random.Random
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

internal const val MIX_SIZE = 12

/** Drills for one mistake, or a shuffled mix of those near the learner's level when [mistakeId] is null. */
@Composable
fun DrillScreen(mistakeId: String?, onBack: () -> Unit, onOpenMistake: (String) -> Unit) {
    val file = mistakeFile()
    val container = appContainer()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    QuietAfterwards()
    val rounds = rememberRounds()
    val seed by rememberSaveable(rounds.number) { mutableIntStateOf(Random.nextInt()) }
    val level = settings?.startLevel
    // The questions of the rounds before, so that another mix starts with those it hasn't asked.
    var asked by rememberSaveable { mutableStateOf("") }
    val drills = if (file == null || level == null) emptyList() else {
        // Picked once and kept by key: the level can change in Settings while a round waits behind it.
        val keys = rememberSaveable(rounds.number) {
            val mixesAt = settings?.mixesAt
            val picked = when {
                rounds.ofMissed -> return@rememberSaveable rounds.only.joinToString("\n")
                mistakeId != null -> Mistakes.drills(file.mistakes.filter { it.id == mistakeId }).shuffled(Random(seed)).map { Mixed(it) }
                mixesAt != null -> Mistakes.mixed(file.mistakes, mixesAt, container.askedQuestions.of(Trainer.Mistakes), MIX_SIZE, settings?.levelDone == true, Random(seed))
                else -> Mistakes.mix(file.mistakes, level, asked.split("\n"), MIX_SIZE, Random(seed)).map { Mixed(it) }
            }
            Mixed.write(picked.map { it.with(it.question.key) })
        }
        remember(file, keys) {
            val byKey = Mistakes.drills(file.mistakes).associateBy { it.key }
            Mixed.read(keys).mapNotNull { one -> byKey[one.question]?.let(one::with) }
        }
    }
    val harder = remember(drills) { drills.map { it.aside }.harder }
    val held = if (drills.isEmpty()) null else rememberRound(rounds.number, drills.size, Round.AT_THE_END)
    // What was answered at first to each question missed, or null where the learner asked for the answer.
    var given by rememberSaveable(rounds.number, stateSaver = GIVEN) { mutableStateOf(emptyMap<Int, String?>()) }
    val taught by produceState<Set<String>?>(null) { value = container.content.lessons().lessons.flatMapTo(HashSet()) { it.mistakes } }
    val title = if (mistakeId == null) stringResource(Res.string.mistakes_mix_title) else file?.mistakes?.firstOrNull { it.id == mistakeId }?.shownTitle().orEmpty()

    ComeInWith(ready = file != null && settings != null)
    PageScaffold(
        topBar = {
            val report = held?.value?.current?.let(drills::getOrNull)?.question?.let { (mistake, drill) ->
                reportItem("Common mistake question", drill.prompt, mistake.id, Res.string.report_title_question, CardProblem.forQuestions)
            }
            RoundBar(
                title,
                onClose = onBack,
                place = held?.value?.takeIf { !it.done }?.let { RoundPlace.Question(it.index + 1, it.length) },
                menu = listOfNotNull(report, rewardsItem(), infoItem(FeatureInfo.Mistakes)),
            )
        },
    ) { padding ->
        var turns by held ?: return@PageScaffold StillReading(padding)
        CentredColumn(
            padding,
            Modifier.imePadding(),
            overview = if (turns.done) null else { { RoundOverview(turns.index, turns.length) } },
            halves = true,
            pairs = turns.done,
        ) {
            val question = turns.current
            if (question == null) {
                settings?.let { EndSound(it) }
                val missed = turns.missed.map { at ->
                    val (mistake, drill) = drills[at].question
                    missedSentence(mistake, drill, given[at], putRight = at in turns.putRight, onRule = if (mistakeId == null) ({ onOpenMistake(mistake.id) }) else null)
                }
                EndRound(
                    turns.right, turns.size, allRight = missed.isEmpty(),
                    onMissed = {
                        asked += drills.joinToString("") { it.question.key + "\n" }
                        rounds.practise(turns.missed.map { at -> Mixed.write(listOf(drills[at].let { it.with(it.question.key) })) })
                    },
                    onAgain = {
                        asked += drills.joinToString("") { it.question.key + "\n" }
                        rounds.again()
                    },
                    onDone = onBack,
                ) { MissedSentences(missed) { text -> settings?.let { container.speaker.speak(text, it) } } }
            } else {
                val (now, aside) = drills[question]
                val (mistake, drill) = now
                val index = turns.index
                CompositionLocalProvider(LocalAside provides aside) { DrillCard(
                    mistake = mistake,
                    drill = drill,
                    key = "$seed-${rounds.number}-$index",
                    haptics = settings?.haptics == true,
                    strictAccents = settings?.strictAccents == true,
                    repeat = turns.isRepeat,
                    rule = RuleLink(
                        stringResource(if (taught?.contains(mistake.id) == false) Res.string.mistake_rule else Res.string.mistake_rule_lesson),
                    ) { onOpenMistake(mistake.id) },
                    onAnswered = { correct, answered ->
                        if (settings?.mixesAt != null && !turns.isRepeat) container.askedQuestions.add(Trainer.Mistakes, listOf(now.key))
                        if (!correct && !turns.isRepeat) given = given + (question to answered)
                        turns = turns.answer(correct)
                        if (correct) settings?.let { container.sounds.play(Sound.Correct, it) }
                    },
                    onOverruled = { turns = turns.overrule() },
                    onSpeak = { text -> settings?.let { container.speaker.speak(text, it) } },
                    autoplay = settings?.autoplay.let { it != null && it != Autoplay.Never },
                    onNext = {
                        if (turns.index != index) return@DrillCard
                        // A mistake the learner makes brings its right sentences into the new cards, unless it is from the level above.
                        if (question in turns.missed && !turns.isRepeat && aside?.harder != true && settings?.lessonCards == true) {
                            container.scope.launch { container.study.addMistakeSentences(listOf(mistake.id)) }
                        }
                        turns = turns.next(harder)
                        // What was missed belongs to the round it was missed in, which has counted already.
                        if (turns.done && !rounds.ofMissed) {
                            container.activityProgress.recordMistakeDrill()
                            // One mistake's own questions aren't what the first page's card starts.
                            if (mistakeId == null) container.keepResult(Trainer.Mistakes, turns.right, turns.size)
                        }
                    },
                ) }
            }
        }
    }
}

@Composable
internal fun DrillCard(
    mistake: Mistake,
    drill: Drill,
    key: String,
    haptics: Boolean,
    strictAccents: Boolean,
    repeat: Boolean,
    rule: RuleLink,
    onAnswered: (correct: Boolean, given: String?) -> Unit,
    onOverruled: () -> Unit,
    onSpeak: (String) -> Unit,
    autoplay: Boolean,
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
        onAnswered(r != DrillResult.Wrong, given.ifBlank { null })
        feedback.answer(r != DrillResult.Wrong)
        // Spoken only after answering, because it gives the answer away.
        if (autoplay) spokenAnswer(drill)?.let(onSpeak)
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
                Feedback(r, drill, mistake, picked, show, comesBack = !repeat, rule, onListen = spokenAnswer(drill)?.let { { onSpeak(it) } }, onNext) {
                    result = DrillResult.Correct
                    onOverruled()
                }
            }
        },
        typed = !drill.isChoice,
        ask = {
            val prompt = show(drill.prompt)
            val gap = Lessons.GAP in drill.prompt
            Ask(
                line = when {
                    gap -> stringResource(Res.string.lesson_gap_prompt)
                    !drill.isChoice || drill.saysInFrench -> stringResource(Res.string.lesson_translate_prompt)
                    else -> null
                },
                asked = prompt,
                filled = if (gap) show(Lessons.fill(drill.prompt, drill.answer)) else prompt,
                // Not for a question such as "Which is correct?".
                glance = gap || !drill.isChoice,
                tags = if (!repeat) null else {
                    { Tag(stringResource(Res.string.conj_again_badge), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer) }
                },
                under = drill.en?.let { text ->
                    { CentredLine(en(text), MaterialTheme.typography.bodyMedium) }
                },
            ) { style ->
                when {
                    !gap -> Text(prompt, style = style)
                    result == null -> GapText(prompt, Lessons.GAP, style, french = prompt.substringAfter(ARROW))
                    // English words before the arrow have no page to open.
                    ARROW in drill.prompt -> {
                        val filled = filledIn(drill.prompt, Lessons.GAP, drill.answer, show)
                        Text(saidInFrench(filled, filled.text.substringAfter(ARROW)), style = style)
                    }
                    else -> FrenchText(filledIn(drill.prompt, Lessons.GAP, drill.answer, show), style, answered = true)
                }
            }
        },
    ) {
        if (drill.isChoice) {
            choices.forEachIndexed { index, choice ->
                AnswerChoice(
                    show(choice), index,
                    answered = result != null,
                    right = result != null && choice == drill.answer,
                    wrong = result != null && choice != drill.answer && choice == picked,
                    french = !drill.answerInEnglish,
                ) { answer(choice) }
            }
        } else {
            TypedAnswer(key, stringResource(Res.string.mistakes_type_here), open = result == null, onShow = { answer("") }, sentence = true) { answer(it) }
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
    comesBack: Boolean,
    rule: RuleLink,
    onListen: (() -> Unit)?,
    onNext: () -> Unit,
    onCountRight: () -> Unit,
) {
    // A typed answer can be right in a way the drill didn't list.
    val overrule = if (result == DrillResult.Wrong && !drill.isChoice && !picked.isNullOrBlank()) AnswerLink(stringResource(Res.string.conj_count_right), onClick = onCountRight) else null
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
        onListen = onListen,
        links = listOfNotNull(overrule),
        rule = rule.takeIf { result == DrillResult.Wrong },
        asked = result == DrillResult.Wrong && picked.isNullOrBlank(),
    ) {
        // The whole sentence right above the reason, and its words can be tapped there.
        val style = ExampleStyle.copy(fontFamily = LocalCardFont.current)
        if (drill.answerInEnglish) Text(en(drill.answer), style = style) else FrenchText(wholeAnswer(drill, show), style, answered = true)
        // Every bundled drill explains itself; the mistake's summary covers any that doesn't.
        Text(quotesInFrench(show(drill.why ?: mistake.summary)), style = MaterialTheme.typography.bodyMedium)
        if (!drill.isChoice) AlsoRight(drill.accept.map { show(it) })
        if (result == DrillResult.Wrong && !drill.isChoice && !picked.isNullOrBlank()) {
            Text(stringResource(Res.string.mistakes_you_answered, show(picked)), style = MaterialTheme.typography.bodySmall)
        }
        if (result == DrillResult.Wrong && comesBack) Text(stringResource(Res.string.phrase_comes_back), style = MaterialTheme.typography.bodySmall)
    }
}

/** The French half of "My brother is 30. → Mon frère ___ 30 ans." with its gap filled in, or the whole answer. */
@Composable
private fun wholeAnswer(drill: Drill, show: @Composable (String) -> String): AnnotatedString {
    val french = drill.prompt.substringAfter(ARROW)
    return if (Lessons.GAP in french) filledIn(french, Lessons.GAP, drill.answer, show) else AnnotatedString(show(drill.answer))
}

/** What is read aloud once [drill] is answered: French, and more than a punctuation mark. */
private fun spokenAnswer(drill: Drill): String? {
    val french = drill.prompt.substringAfter(ARROW)
    return when {
        drill.answerInEnglish -> null
        Lessons.GAP in french -> Lessons.fill(french, drill.answer)
        else -> drill.answer.takeIf { it.any(Char::isLetter) }
    }
}

/** A missed drill for the end page. One that asks what a French sentence means shows that sentence, not the English that was right. */
@Composable
internal fun missedSentence(mistake: Mistake, drill: Drill, given: String?, putRight: Boolean, onRule: (() -> Unit)? = null): MissedSentence {
    val show: @Composable (String) -> String = { if (mistake.verbatim) it else fr(it) }
    val why = show(drill.why ?: mistake.summary)
    val asked = if (drill.answerInEnglish) QUOTED.find(drill.prompt)?.groupValues?.get(1) else null
    return MissedSentence(
        french = when {
            drill.answerInEnglish -> AnnotatedString(show(asked ?: drill.prompt))
            Lessons.GAP in drill.prompt -> wholeAnswer(drill, show)
            else -> AnnotatedString(show(drill.answer), answerStyle())
        },
        spoken = if (drill.answerInEnglish) asked else spokenAnswer(drill),
        reason = if (drill.answerInEnglish) en(drill.answer) + "\n" + why else why,
        answered = given?.let { show(it) },
        putRight = putRight,
        page = NotePage(NoteLinkKind.Mistake, mistake.id),
        onRule = onRule,
    )
}

/** Between the English of a prompt and the French that says the same. */
private const val ARROW = "→ "

private val QUOTED = Regex("«\\s*(.+?)\\s*»")

/** Keeps the answers given with the round, one line each: "3=ai" for an answer and "3" for one asked for. */
internal val GIVEN = listSaver<Map<Int, String?>, String>(
    save = { map -> map.entries.map { (at, text) -> if (text == null) "$at" else "$at=$text" } },
    restore = { lines -> lines.associate { line -> line.substringBefore('=').toInt() to if ('=' in line) line.substringAfter('=') else null } },
)

