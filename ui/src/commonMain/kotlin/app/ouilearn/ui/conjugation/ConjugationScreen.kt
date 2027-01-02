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

package app.ouilearn.ui.conjugation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.conjugation.ConjugationDrill
import app.ouilearn.core.conjugation.ConjugationMode
import app.ouilearn.core.conjugation.ConjugationQuestion
import app.ouilearn.core.conjugation.ConjugationResult
import app.ouilearn.core.conjugation.ConjugationSlip
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.text.OtherAuxiliary
import app.ouilearn.core.text.VerbAuxiliary
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.Autoplay
import app.ouilearn.data.ConjugationChoices
import app.ouilearn.data.Settings
import app.ouilearn.data.Trainer
import app.ouilearn.ui.components.AddButton
import app.ouilearn.ui.components.AnswerChoice
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.AnswerLink
import app.ouilearn.ui.components.AnswerPanel
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.Ask
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.CentredLine
import app.ouilearn.ui.components.ChoiceKeyHint
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndRound
import app.ouilearn.ui.components.EndSound
import app.ouilearn.ui.components.EqualButtons
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.KeepRound
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.KeyHint
import app.ouilearn.ui.components.LocalAside
import app.ouilearn.ui.components.NewUnderFinger
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.QuestionPage
import app.ouilearn.ui.components.QuietAfterwards
import app.ouilearn.ui.components.ReviewItem
import app.ouilearn.ui.components.ReviewList
import app.ouilearn.ui.components.RoundBar
import app.ouilearn.ui.components.RoundOverview
import app.ouilearn.ui.components.RoundPlace
import app.ouilearn.ui.components.RuleLink
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.TrainerColumn
import app.ouilearn.ui.components.TrainerSteps
import app.ouilearn.ui.components.TypedAnswer
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.asTallAsLetters
import app.ouilearn.ui.components.choiceNumber
import app.ouilearn.ui.components.collectOnceInPlace
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.infoItem
import app.ouilearn.ui.components.isNextKey
import app.ouilearn.ui.components.keepResult
import app.ouilearn.ui.components.missedHeading
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.rewardsItem
import app.ouilearn.ui.components.roundScore
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.setupItem
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.components.tenseLabelWithHint
import app.ouilearn.ui.entry.reportItem
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.conj_add_form
import app.ouilearn.ui.res.conj_again_badge
import app.ouilearn.ui.res.conj_also_right
import app.ouilearn.ui.res.conj_change_setup
import app.ouilearn.ui.res.conj_comes_back
import app.ouilearn.ui.res.conj_count_right
import app.ouilearn.ui.res.conj_form_added
import app.ouilearn.ui.res.conj_knew_it
import app.ouilearn.ui.res.conj_none_left
import app.ouilearn.ui.res.conj_not_yet
import app.ouilearn.ui.res.conj_show_answer
import app.ouilearn.ui.res.conj_slip_avoir
import app.ouilearn.ui.res.conj_slip_avoir_movement
import app.ouilearn.ui.res.conj_slip_etre
import app.ouilearn.ui.res.conj_slip_etre_object
import app.ouilearn.ui.res.conj_slip_subject
import app.ouilearn.ui.res.conj_slip_tense
import app.ouilearn.ui.res.conj_tense_lesson
import app.ouilearn.ui.res.conj_title
import app.ouilearn.ui.res.conj_type_english
import app.ouilearn.ui.res.conj_type_french
import app.ouilearn.ui.res.conj_type_instead
import app.ouilearn.ui.res.gender_in_fsrs
import app.ouilearn.ui.res.key_space
import app.ouilearn.ui.res.mistakes_accent
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.mistakes_you_answered
import app.ouilearn.ui.res.report_title_question
import app.ouilearn.ui.res.round_question_of
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource

/**
 * Conjugation: its first page ([ConjugationStart]), every choice behind **Change**, and then the
 * questions. With [preset] tenses, from a lesson or a routine, it starts with them at once.
 */
@Composable
fun ConjugationScreen(onBack: () -> Unit, onOpenEntry: (String) -> Unit = {}, onOpenLesson: (String) -> Unit = {}, onOpenLink: (AppLink) -> Unit = {}, preset: Set<VerbTense> = emptySet(), verb: String? = null) {
    val container = appContainer()
    val vm = appViewModel {
        ConjugationViewModel(
            it.activityProgress, it.conjugationSetup, it.deck, it.deckReady, it.scope, it.study,
            finished = { it.lastActivity.finished(ActivityKind.Conjugation) },
            beginsVerbs = { ConjugationChoices.beginsVerbs(it.content.lessons().lessons, it.lessonProgress.finished().keys, it.activityProgress.totals.value.conjugationRight) },
        ) { right, asked ->
            it.keepResult(Trainer.Conjugation, right, asked)
        }
    }
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val started by vm.started.collectAsStateWithLifecycle()
    val asked by vm.asked.collectAsStateWithLifecycle()
    val end by vm.end.collectAsStateWithLifecycle()
    var changing by rememberSaveable { mutableStateOf(false) }
    QuietAfterwards()
    KeepRound(vm::saved, vm::restore)
    LaunchedEffect(settings?.levels, settings?.region, settings?.startLevel, settings?.mixLevels, settings?.finishedLevels) { settings?.let { vm.loadVerbs(it) } }
    // Opened from a "Practise it" link or from the search: start at once with its tenses or its verb, the first time only.
    var presetUsed by rememberSaveable { mutableStateOf(false) }
    // The page stays empty until then: its first page would only flash by.
    var starting by remember { mutableStateOf(!presetUsed && (preset.isNotEmpty() || verb != null)) }
    // Right after a start the verbs can take longer than a press should. The page then comes in without them, and
    // has them once it is in place. One that starts at once would be empty, so it waits as long as any page may.
    val late = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(if (starting) PRESET_WAIT_MS else VERBS_WAIT_MS)
        late.value = true
    }
    val verbs by vm.verbs.collectOnceInPlace { late.value }
    val beginning by vm.beginning.collectOnceInPlace { late.value }
    LaunchedEffect(verbs, preset, verb) {
        val read = verbs ?: return@LaunchedEffect
        if (!presetUsed && (preset.isNotEmpty() || verb != null)) vm.ready.first { it }
        if (!presetUsed && (preset.isNotEmpty() || verb != null) && read.isNotEmpty()) {
            presetUsed = true
            vm.start(preset.ifEmpty { null }, verb)
            if (vm.started.value) snapshotFlow { started }.first { it }
        }
        starting = false
    }
    val leave = {
        when {
            started -> {
                changing = false
                vm.stop()
            }
            changing -> changing = false
            else -> onBack()
        }
    }
    val title = stringResource(Res.string.conj_title)

    ComeInWith(ready = verbs != null && !starting || late.value)
    TrainerColumn(starts = !started && !changing && !starting, still = !started && !starting) {
        PageScaffold(
            topBar = {
                if (started) {
                    val score by vm.score.collectAsStateWithLifecycle()
                    val place by vm.place.collectAsStateWithLifecycle()
                    val report = asked?.question?.let { q ->
                        reportItem(
                            "Conjugation",
                            "${q.infinitive}, ${q.tense.name}, ${q.subject} → ${q.french} (${q.english})",
                            q.key,
                            Res.string.report_title_question,
                            CardProblem.forQuestions,
                        )
                    }
                    val setup = setupItem {
                        vm.stop()
                        changing = true
                    }
                    RoundBar(
                        title,
                        onClose = leave,
                        place = if (end != null) null else place?.let { RoundPlace.Question(it.first, it.second) } ?: RoundPlace.Score(score.first, score.second),
                        menu = listOfNotNull(setup, report, rewardsItem(), infoItem(FeatureInfo.Conjugation)),
                    )
                } else {
                    BackBar(title, onBack = leave) { InfoButton(FeatureInfo.Conjugation) }
                }
            },
        ) { padding ->
            val s = settings ?: return@PageScaffold
            if (starting) return@PageScaffold StillReading(padding)
            if (!started) {
                TrainerSteps(changing) { isChanging ->
                    if (!isChanging) ConjugationStart(vm, verbs, beginning, padding, s, onChange = { vm.stop(); changing = true }, onOpenEntry, onOpenLink)
                    else CentredColumn(padding, Modifier.imePadding(), halves = false) { ConjugationSetupPage(vm) }
                }
                return@PageScaffold
            }
            CentredColumn(padding, Modifier.imePadding(), overview = if (end == null) { { DrillStatus(vm, onSetup = { vm.stop(); changing = true }) } } else null, halves = true) {
                val done = end
                when {
                    done != null -> Finished(vm, done, s, onOpenEntry, onDone = leave)
                    else -> Drill(vm, s, onOpenEntry, onOpenLesson)
                }
            }
        }
    }
    app.ouilearn.ui.platform.BackHandler(enabled = started || changing) { leave() }
}

private const val VERBS_WAIT_MS = 150L
private const val PRESET_WAIT_MS = 300L

/** The forms missed in a round, each with the way to its verb. */
@Composable
private fun Finished(vm: ConjugationViewModel, end: ConjugationEnd, settings: Settings, onOpenEntry: (String) -> Unit, onDone: () -> Unit) {
    val container = appContainer()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    EndSound(settings)
    EndRound(end.right, end.asked, allRight = end.missed.isEmpty(), onMissed = { vm.practiseMissed() }, onAgain = { vm.again() }, onDone) {
        ReviewList(
            missedHeading(end.missed.size),
            end.missed.map { q ->
                ReviewItem(
                    AnnotatedString(fr(q.french)),
                    "${q.infinitive} · ${tenseLabel(q.tense).replaceFirstChar(Char::lowercase)} · ${en(q.english)}",
                    onOpen = { onOpenEntry(q.verbId) },
                    end = { AddButton(q.verbId in inQueue) { vm.studyVerb(q.verbId) } },
                )
            },
        )
    }
}

/** The score in the corner panel of a wide page, with the way back to the setup. */
@Composable
private fun DrillStatus(vm: ConjugationViewModel, onSetup: () -> Unit) {
    val score by vm.score.collectAsStateWithLifecycle()
    val place by vm.place.collectAsStateWithLifecycle()
    val at = place
    RoundOverview(
        if (at == null) roundScore(score.first, score.second) else stringResource(Res.string.round_question_of, at.first, at.second),
        progress = at?.let { (it.first - 1f) / it.second },
    ) {
        OutlinedButton(onClick = onSetup, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.conj_change_setup), textAlign = TextAlign.Center)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Drill(vm: ConjugationViewModel, settings: Settings, onOpenEntry: (String) -> Unit, onOpenLesson: (String) -> Unit) {
    val container = appContainer()
    val choices by vm.choices.collectAsStateWithLifecycle()
    val asked by vm.asked.collectAsStateWithLifecycle()
    val answer by vm.answer.collectAsStateWithLifecycle()
    val ranOut by vm.ranOut.collectAsStateWithLifecycle()
    val made by vm.made.collectAsStateWithLifecycle()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    val feedback = rememberHaptics(settings.haptics)

    val lessons by produceState(emptyList<Lesson>()) { value = container.content.lessons().lessons }

    // Once per answer, and again only when "Count it as right" changes it: not each time the
    // question comes back on screen, after the verb's page or a rotation.
    var cued by rememberSaveable(asked?.number) { mutableStateOf<Boolean?>(null) }
    var revealed by rememberSaveable(asked?.number) { mutableStateOf(false) }
    val speak: (String) -> Unit = { container.speaker.speak(it, settings) }
    // Only once the answer is seen, which it can give away.
    val autoplay = { if (settings.autoplay != Autoplay.Never) asked?.let { speak(it.question.french) } }
    val reveal = {
        revealed = true
        autoplay()
    }
    LaunchedEffect(answer) {
        val a = answer ?: return@LaunchedEffect
        if (cued == a.right) return@LaunchedEffect
        val first = cued == null
        cued = a.right
        feedback.answer(a.right)
        if (a.right) container.sounds.play(Sound.Correct, settings)
        if (first && !revealed) autoplay()
    }

    if (ranOut) {
        Text(stringResource(Res.string.conj_none_left), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(20.dp))
        return
    }
    val current = asked ?: return
    val q = current.question
    val key = current.number
    val options = current.options
    val lesson = remember(lessons, q.tense) { Lessons.teaching(q.tense, lessons) }

    // With forms to choose from, their numbers pick one. Otherwise it is as on a study card: Space or Enter
    // shows the answer, 1 is Not yet and 2 is I knew it, then Space or Enter goes on.
    if (options != null) {
        AnswerKeys(options.size, choosing = answer == null, onChoose = { vm.submit(options[it], settings.strictAccents) }, onNext = vm::next)
    } else KeyHandler { event ->
        when {
            answer != null -> event.isNextKey().also { if (it) vm.next() }
            choices.typing -> false
            !revealed -> event.isNextKey().also { if (it) reveal() }
            else -> when (event.choiceNumber(2)) {
                0 -> { vm.selfGrade(knew = false); true }
                1 -> { vm.selfGrade(knew = true); true }
                else -> false
            }
        }
    }

    NewUnderFinger(revealed)
    CompositionLocalProvider(LocalAside provides current.aside) { QuestionPage(
        key = key,
        answered = answer != null,
        onNext = vm::next,
        feedback = {
            answer?.let { a ->
                val queued = q.verbId in inQueue
                val cardMade = q.french in made
                val note = "${q.infinitive} · ${tenseLabel(q.tense)}"
                Feedback(
                    q, a,
                    firstTry = current.firstTry,
                    chosen = options != null,
                    onListen = if (q.answerInEnglish) null else { { speak(q.french) } },
                    links = listOfNotNull(
                        AnswerLink(stringResource(if (queued) Res.string.gender_in_fsrs else Res.string.word_add), done = queued) { vm.studyVerb(q.verbId) },
                        if (!a.right && !a.typed.isNullOrBlank() && options == null) AnswerLink(stringResource(Res.string.conj_count_right), onClick = vm::overrule) else null,
                        // The verb's own page; the drill keeps its place.
                        AnswerLink(stringResource(Res.string.action_open_entry)) { onOpenEntry(q.verbId) },
                        AnswerLink(if (cardMade) stringResource(Res.string.conj_form_added) else stringResource(Res.string.conj_add_form, fr(q.french)), done = cardMade) { vm.makeCard(q, note) },
                    ),
                    rule = lesson?.let { found ->
                        RuleLink(stringResource(Res.string.conj_tense_lesson)) { onOpenLesson(found.id) }
                    },
                    onNext = vm::next,
                )
            }
        },
        typed = options == null && choices.typing,
        ask = {
            Prompt(current, choices.mode, answered = answer != null || (revealed && !choices.typing), onSpeak = speak)
        },
    ) {
        if (options != null) {
            options.forEachIndexed { index, form ->
                val right = answer != null && ConjugationDrill.check(q, form) != ConjugationResult.Wrong
                AnswerChoice(fr(form), index, answered = answer != null, right = right, wrong = !right && form == answer?.typed) { vm.submit(form, settings.strictAccents) }
            }
            if (answer == null) {
                TextButton(onClick = vm::typeInstead, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.conj_type_instead), textAlign = TextAlign.Center)
                }
            }
        } else if (choices.typing) {
            TypedAnswer(
                key,
                label = stringResource(if (q.answerInEnglish) Res.string.conj_type_english else Res.string.conj_type_french),
                open = answer == null,
                onShow = { vm.selfGrade(knew = false) },
                english = q.answerInEnglish,
            ) { vm.submit(it, settings.strictAccents) }
        } else if (answer == null) {
            if (!revealed) {
                Button(onClick = { reveal() }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(Res.string.conj_show_answer), textAlign = TextAlign.Center)
                    KeyHint(stringResource(Res.string.key_space), Modifier.padding(start = 10.dp))
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { ExpectedAnswer(q) }
                    if (!q.answerInEnglish) ListenButton { speak(q.french) }
                }
                EqualButtons(Modifier.fillMaxWidth(), spacing = 12.dp) {
                    OutlinedButton(onClick = { vm.selfGrade(knew = false) }, shapes = pressShapes(), modifier = Modifier.heightIn(min = 52.dp)) {
                        ChoiceKeyHint(0, Modifier.padding(end = 10.dp))
                        Text(stringResource(Res.string.conj_not_yet), textAlign = TextAlign.Center)
                    }
                    Button(onClick = { vm.selfGrade(knew = true) }, shapes = pressShapes(), modifier = Modifier.heightIn(min = 52.dp)) {
                        ChoiceKeyHint(1, Modifier.padding(end = 10.dp))
                        Text(stringResource(Res.string.conj_knew_it), textAlign = TextAlign.Center)
                    }
                }
            }
        }
    } }
}

@Composable
private fun Prompt(asked: AskedQuestion, mode: ConjugationMode, answered: Boolean, onSpeak: (String) -> Unit) {
    val q = asked.question
    val conjugate = mode == ConjugationMode.Conjugate
    val shown = if (q.answerInEnglish) fr(q.french) else if (conjugate) fr(q.infinitive) else en(q.english)
    Ask(
        line = null,
        asked = shown,
        onListen = if (q.answerInEnglish) { { onSpeak(q.french) } } else if (conjugate) { { onSpeak(q.infinitive) } } else null,
        tags = {
            Tag(tenseLabelWithHint(q.tense), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            if (!asked.firstTry) {
                Tag(stringResource(Res.string.conj_again_badge), MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
            }
        },
        under = if (q.answerInEnglish) null else {
            {
                if (conjugate) CentredLine(en(q.gloss), MaterialTheme.typography.bodyMedium)
                val subject = "${q.subject} …"
                val style = ExampleStyle.copy(fontFamily = LocalCardFont.current)
                Text(saidInFrench(subject), style = style, textAlign = TextAlign.Center, modifier = Modifier.asTallAsLetters(subject, style))
            }
        },
    ) { style ->
        if (q.answerInEnglish || conjugate) FrenchText(shown, style, answered) else Text(shown, style = style)
    }
}

@Composable
private fun ListenButton(onClick: () -> Unit) {
    Tip(stringResource(Res.string.action_listen)) {
        IconButton(onClick = onClick) {
            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(Res.string.action_listen))
        }
    }
}

@Composable
private fun ExpectedAnswer(q: ConjugationQuestion) {
    val style = ExampleStyle.copy(fontFamily = LocalCardFont.current)
    if (q.answerInEnglish) Text(en(q.english), style = style) else FrenchText(fr(q.french), style, answered = true)
}

/** What a wrong answer got wrong, in a sentence, or null when the drill couldn't tell. */
@Composable
private fun slipText(slip: ConjugationSlip?): String? = when (slip) {
    null -> null
    is ConjugationSlip.Auxiliary -> stringResource(
        when {
            slip.otherwise == OtherAuxiliary.Movement -> Res.string.conj_slip_avoir_movement
            slip.otherwise == OtherAuxiliary.WithObject -> Res.string.conj_slip_etre_object
            slip.needed == VerbAuxiliary.Avoir -> Res.string.conj_slip_avoir
            else -> Res.string.conj_slip_etre
        },
    )
    is ConjugationSlip.OtherSubject -> stringResource(Res.string.conj_slip_subject, slip.subjects.joinToString(", "))
    is ConjugationSlip.OtherTense -> stringResource(Res.string.conj_slip_tense, tenseLabelWithHint(slip.tense))
}

@Composable
private fun Feedback(
    q: ConjugationQuestion,
    answer: Answer,
    firstTry: Boolean,
    chosen: Boolean,
    onListen: (() -> Unit)?,
    links: List<AnswerLink>,
    rule: RuleLink?,
    onNext: () -> Unit,
) {
    val good = answer.right
    val typed = answer.typed
    // Both conjugate the verb many times, so they run once per answer, not on every recomposition.
    val slip = remember(q, typed, good) { if (!good && !typed.isNullOrBlank()) ConjugationDrill.diagnose(q, typed) else null }
    val otherForm = remember(q, typed, answer.result) {
        answer.result != ConjugationResult.Wrong && !typed.isNullOrBlank() && ConjugationDrill.isOtherForm(q, typed)
    }
    AnswerPanel(
        good = good,
        onNext = onNext,
        title = stringResource(
            when {
                answer.result == ConjugationResult.AccentSlip -> Res.string.mistakes_accent
                good -> Res.string.mistakes_correct
                else -> Res.string.mistakes_incorrect
            },
        ),
        onListen = onListen,
        links = links,
        rule = rule.takeIf { !good },
        asked = !good && typed.isNullOrBlank(),
    ) {
        // « je paye » was right and the form below is « je paie »: say so, or it reads as a correction.
        if (otherForm) Text(stringResource(Res.string.conj_also_right), style = MaterialTheme.typography.bodySmall)
        ExpectedAnswer(q)
        slipText(slip)?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        // A form that was chosen stands above with its cross.
        if (!good && !typed.isNullOrBlank() && !chosen) {
            Text(stringResource(Res.string.mistakes_you_answered, typed), style = MaterialTheme.typography.bodySmall)
        }
        if (!good && firstTry) Text(stringResource(Res.string.conj_comes_back), style = MaterialTheme.typography.bodySmall)
    }
}
