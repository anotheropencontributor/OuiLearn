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

package app.ouilearn.ui.whichtense

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Level
import app.ouilearn.core.mistakes.DrillResult
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.practice.Mixed
import app.ouilearn.core.practice.Round
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.whichtense.StoryTense
import app.ouilearn.core.whichtense.TenseChoice
import app.ouilearn.core.whichtense.TenseGroup
import app.ouilearn.core.whichtense.TenseQuestion
import app.ouilearn.core.whichtense.TypedTense
import app.ouilearn.core.whichtense.WhichTense
import app.ouilearn.core.whichtense.hintIn
import app.ouilearn.core.whichtense.result
import app.ouilearn.data.Autoplay
import app.ouilearn.data.NotePage
import app.ouilearn.data.Settings
import app.ouilearn.data.Trainer
import app.ouilearn.data.WhichTensePractice
import app.ouilearn.ui.components.AnswerButton
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.AnswerLink
import app.ouilearn.ui.components.AnswerPanel
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.Ask
import app.ouilearn.ui.components.AsideTag
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.ChoiceKeyHint
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndChoices
import app.ouilearn.ui.components.EndPage
import app.ouilearn.ui.components.EndScore
import app.ouilearn.ui.components.EndSound
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.LocalAside
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.MissedSentence
import app.ouilearn.ui.components.MissedSentences
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.QuestionPage
import app.ouilearn.ui.components.RoundBar
import app.ouilearn.ui.components.RoundPlace
import app.ouilearn.ui.components.RuleLink
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TypedAnswer
import app.ouilearn.ui.components.answerStyle
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.arrowsStartHere
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.infoItem
import app.ouilearn.ui.components.keepResult
import app.ouilearn.ui.components.labelsFit
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.rememberRound
import app.ouilearn.ui.components.rememberRounds
import app.ouilearn.ui.components.rewardsItem
import app.ouilearn.ui.components.rightAnswer
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.entry.reportItem
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.GIVEN
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.conj_type_instead
import app.ouilearn.ui.res.mistake_rule
import app.ouilearn.ui.res.mistakes_accent
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.mistakes_type_here
import app.ouilearn.ui.res.phrase_results_all_right
import app.ouilearn.ui.res.report_title_question
import app.ouilearn.ui.res.round_first_try
import app.ouilearn.ui.res.which_tense_among
import app.ouilearn.ui.res.which_tense_meaning
import app.ouilearn.ui.res.which_tense_not_among
import app.ouilearn.ui.res.which_tense_question
import app.ouilearn.ui.res.which_tense_title
import app.ouilearn.ui.res.which_tense_usual
import app.ouilearn.ui.res.which_tense_wrong_form
import app.ouilearn.ui.res.words_choose_instead
import app.ouilearn.ui.res.words_not_counted
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import kotlin.random.Random
import org.jetbrains.compose.resources.stringResource

private const val ROUND_SIZE = 10

/** How many stories back a new round looks, so that they don't come again soon. */
private const val REMEMBERED = 200

@Composable
internal fun whichTense(): WhichTense? {
    val container = appContainer()
    val tenses by produceState<WhichTense?>(null) { value = container.content.whichTense() }
    return tenses
}

/**
 * A round, or an [endless] stream, of short stories whose verbs the learner puts in the tense that fits, one after another.
 * [groups] are the contrasts to ask about, as [TenseGroup.write] writes them. Without them, those are the learner's own choice.
 */
@Composable
fun WhichTenseDrillScreen(groups: String?, endless: Boolean, onBack: () -> Unit, onOpenLink: (AppLink) -> Unit, onOpenNote: (Any) -> Unit) {
    val container = appContainer()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val trainer = whichTense()
    val setup = container.whichTenseSetup
    val practice = remember { setup.practice.value ?: WhichTensePractice() }
    val level = settings?.startLevel
    val given = remember(groups) { TenseGroup.parse(groups) }
    val keep: (Int, Int, Boolean) -> Unit = { right, asked, whole ->
        // Only what the first page's card starts leaves its result there, and not a round of what was missed.
        if (whole && given.isEmpty()) container.keepResult(Trainer.WhichTense, right, asked)
    }

    val rounds = rememberRounds()
    // Two contrasts or more, or none picked: a round about a single one stays as it was asked for.
    val mixesAt = settings?.mixesAt
    val mixed = mixesAt != null && given.isEmpty() && practice.groups.size != 1
    // The stories of the rounds so far, latest at the end.
    var asked by rememberSaveable { mutableStateOf("") }
    val first = if (trainer == null || level == null) null else {
        val choices = remember(given) { given.ifEmpty { practice.groupsFor(level).toList() } }
        // Picked once and kept by key, so that a rotation or another level doesn't change the round.
        val keys = rememberSaveable(rounds.number) {
            if (rounds.ofMissed) return@rememberSaveable rounds.only.joinToString("\n")
            val before = if (mixesAt != null) container.askedQuestions.of(Trainer.WhichTense) else asked.split("\n")
            val done = settings?.levelDone == true || trainer.hasAskedAll(choices, level, before)
            val round = trainer.round(choices, level, ROUND_SIZE, Random.Default, before, setup.misses(), mix = mixed, done = done)
            Mixed.write(round.map { it.with(it.question.key) })
        }
        remember(keys, trainer) {
            val round = Mixed.read(keys)
            val asides = round.associate { it.question to it.aside }
            trainer.questions(round.map { it.question }).map { Mixed(it, asides[it.key]) }
        }
    }
    // What was answered at first to each question missed, or null where the learner asked for the answer.
    var wrong by rememberSaveable(rounds.number, stateSaver = GIVEN) { mutableStateOf(emptyMap<Int, String?>()) }
    val held = first?.let { rememberRound(rounds.number, it.size) }
    fun keepAsked() {
        val now = first.orEmpty().map { it.question.story.id }.distinct()
        asked = ((asked.split("\n") - now.toSet()) + now).takeLast(REMEMBERED).joinToString("\n")
    }
    fun again() {
        keepAsked()
        rounds.again()
    }
    // Chosen on the question itself, for the rest of the round.
    var typingNow by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var answered by rememberSaveable { mutableIntStateOf(0) }
    var correct by rememberSaveable { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        onDispose {
            container.speaker.stop()
            if (endless) keep(correct, answered, true)
        }
    }
    // The question whose rule is open over the page.
    var explained by rememberSaveable(rounds.number) { mutableStateOf<Int?>(null) }
    val end = held?.value?.done == true
    val shown = first?.let { questions -> held?.value?.current?.let(questions::getOrNull)?.question }

    ComeInWith(ready = settings != null && first != null)
    PageScaffold(
        topBar = {
            val report = shown?.let { q -> reportItem("Which tense question", q.told, q.key, Res.string.report_title_question, CardProblem.forSmallWords) }
            RoundBar(
                stringResource(Res.string.which_tense_title),
                onClose = onBack,
                place = held?.value?.takeIf { !end }?.let { if (endless) RoundPlace.Score(correct, answered) else RoundPlace.Question(it.index + 1, it.length) },
                menu = listOfNotNull(report, rewardsItem(), infoItem(FeatureInfo.WhichTense)),
            )
        },
    ) { padding ->
        val s = settings ?: return@PageScaffold
        val asking = trainer ?: return@PageScaffold StillReading(padding)
        val questions = first ?: return@PageScaffold StillReading(padding)
        var turns by held ?: return@PageScaffold
        CentredColumn(padding, halves = true, pairs = true) {
            val current = turns.current
            if (current == null) {
                EndSound(s)
                Finished(
                    turns,
                    turns.missed.map { at ->
                        val q = questions[at].question
                        MissedSentence(
                            french = inItsSentence(q),
                            spoken = q.spoken,
                            reason = whyOf(asking, q),
                            answered = wrong[at]?.let { fr(it) },
                            page = NotePage(NoteLinkKind.Tense, q.group.id),
                            onRule = { explained = at },
                        )
                    },
                    onListen = { container.speaker.speak(it, s) },
                    onMissed = {
                        keepAsked()
                        rounds.practise(turns.missed.map { at -> Mixed.write(listOf(questions[at].let { it.with(it.question.key) })) })
                    },
                    onAgain = ::again,
                    onDone = onBack,
                )
            } else key(turns.size) {
                val index = turns.index
                val (question, aside) = questions[current]
                val key = "${rounds.number}-$index"
                val rule = RuleLink(stringResource(Res.string.mistake_rule)) { explained = current }
                val onAnswered = { right: Boolean, said: String? ->
                    if (mixesAt != null) container.askedQuestions.add(Trainer.WhichTense, listOf(question.story.id))
                    if (!right) wrong = wrong + (current to said)
                    answered++
                    setup.answered(question.group, right)
                    if (right) {
                        correct++
                        container.activityProgress.recordWhichTenseRight(question.group)
                        container.sounds.play(Sound.Correct, s)
                    }
                    turns = turns.answer(right)
                }
                val onNext = {
                    if (turns.index == index) {
                        // A story is told in its own order, so nothing goes before its next verb.
                        turns = turns.next()
                        if (turns.done) {
                            if (endless) again() else keep(turns.right, turns.size, !rounds.ofMissed)
                        }
                    }
                }
                CompositionLocalProvider(LocalAside provides aside) {
                    when (question) {
                        is TenseQuestion.InStory -> InStory(
                            asking, question, key, s,
                            // A harder one is chosen, unless the learner said that they want to type.
                            typing = typingNow ?: ((aside?.harder != true || practice.answering != null) && practice.types(question.group, s.startLevel, remember(key) { setup.rightIn(question.group) })),
                            whole = rounds.ofMissed,
                            last = rounds.ofMissed || question.at == question.story.gaps.lastIndex,
                            rule, onTyping = { typingNow = it }, onOpenLink, onAnswered, onNext,
                        )
                        is TenseQuestion.WhichOne -> WhichOne(question, key, s, rule, onAnswered, onNext)
                    }
                }
            }
        }
        explained?.let(questions::getOrNull)?.question?.let { question ->
            GroupSheet(question.group, asking, onDismiss = { explained = null }, onOpenLink = { explained = null; onOpenLink(it) }, onOpenNote = { explained = null; onOpenNote(it) })
        }
    }
}

/** The whole question in French, for a report. */
private val TenseQuestion.told: String
    get() = when (this) {
        is TenseQuestion.InStory -> with(answer.form)
        is TenseQuestion.WhichOne -> answer.fr
    }

/** The sentence that the answer is in. */
private val TenseQuestion.spoken: String
    get() = when (this) {
        is TenseQuestion.InStory -> sentence(answer.form)
        is TenseQuestion.WhichOne -> answer.fr
    }

/** The same, with the answer standing out. */
@Composable
internal fun inItsSentence(question: TenseQuestion): AnnotatedString = when (question) {
    is TenseQuestion.InStory -> marked(question, question.answer.form)
    is TenseQuestion.WhichOne -> AnnotatedString(fr(question.answer.fr))
}

/** The sentence of [question] with [form] in colour and its hint word underlined. */
@Composable
private fun marked(question: TenseQuestion.InStory, form: String): AnnotatedString {
    val sentence = fr(question.sentence(form))
    val said = fr(form)
    val style = answerStyle()
    return remember(sentence, said, style) {
        // The same form can stand in the sentence twice, so it is looked for from where its gap is.
        val before = question.pieces.take(question.at + 1).joinToString("").takeLast(NEAR)
        val start = generateSequence(sentence.indexOf(said)) { at -> sentence.indexOf(said, at + 1).takeIf { it >= 0 } }.filter { it >= 0 }
            .maxByOrNull { at -> sentence.take(at).commonSuffixWith(before).length } ?: -1
        buildAnnotatedString {
            append(sentence)
            if (start >= 0) addStyle(style, start, start + said.length)
            question.gap.hint?.let { hintIn(sentence, it, near = start) }?.let { addStyle(HINT, it.first, it.last + 1) }
        }
    }
}

private const val NEAR = 40

/** How many verbs a story has before it is a long one. */
private const val LONG = 3

/** A word that points to the tense. It is never shown before the answer. */
private val HINT = SpanStyle(textDecoration = TextDecoration.Underline)

/** Why the answer of [question] is right, in the language of the app. */
@Composable
internal fun whyOf(tenses: WhichTense, question: TenseQuestion): String = when (question) {
    is TenseQuestion.InStory -> tenses.reason(question.gap)?.let { said(it) }.orEmpty()
    is TenseQuestion.WhichOne -> if (frenchUi()) fr(question.answer.means) else en(question.answer.en)
}

/** A gap of a story: the verb is there in the infinitif, and the learner picks or types the form that fits. */
@Composable
private fun InStory(
    tenses: WhichTense,
    question: TenseQuestion.InStory,
    key: String,
    settings: Settings,
    typing: Boolean,
    whole: Boolean,
    last: Boolean,
    rule: RuleLink,
    onTyping: (Boolean) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onAnswered: (right: Boolean, said: String?) -> Unit,
    onNext: () -> Unit,
) {
    val container = appContainer()
    val haptics = rememberHaptics(settings.haptics)
    val choices = question.choices
    // The tense that was picked, or what was typed. Both are null where the learner asked for the answer.
    var done by rememberSaveable(key) { mutableStateOf(false) }
    var picked by rememberSaveable(key) { mutableStateOf<StoryTense?>(null) }
    var typed by rememberSaveable(key) { mutableStateOf<String?>(null) }
    // Typed, and good French perhaps, but in a tense that isn't asked about.
    var stray by rememberSaveable(key) { mutableStateOf<String?>(null) }
    val worth: TypedTense? = remember(done, picked, typed) {
        val tense = picked
        val text = typed
        when {
            tense != null -> choices.first { it.tense == tense }.let { if (question.accepts(it)) TypedTense.Right(it, slip = false) else TypedTense.OtherTense(it) }
            text != null -> question.check(text, settings.strictAccents)
            else -> null
        }
    }
    val right = worth as? TypedTense.Right
    // The learner's own form when it is right, which it can be beside the usual one.
    val shown = right?.choice ?: question.answer

    fun answer(result: DrillResult, said: String?, form: String) {
        done = true
        val good = result != DrillResult.Wrong
        onAnswered(good, said)
        haptics.answer(good)
        // Spoken only after answering, because it gives the answer away.
        if (settings.autoplay != Autoplay.Never) container.speaker.speak(question.sentence(form), settings)
    }
    fun pick(choice: TenseChoice) {
        if (done) return
        picked = choice.tense
        val good = question.accepts(choice)
        answer(if (good) DrillResult.Correct else DrillResult.Wrong, choice.form, if (good) choice.form else question.answer.form)
    }
    fun check(text: String) {
        if (done) return
        val found = question.check(text, settings.strictAccents)
        stray = text.takeIf { found is TypedTense.NotAmong }
        if (found is TypedTense.NotAmong) return
        typed = text.trim()
        answer(found.result, text.trim(), (found as? TypedTense.Right)?.choice?.form ?: question.answer.form)
    }

    AnswerKeys(count = if (typing) 0 else choices.size, choosing = !done, onChoose = { pick(choices[it]) }, onNext = onNext)
    QuestionPage(
        key = key,
        answered = done,
        onNext = onNext,
        typed = typing,
        apart = true,
        feedback = {
            val forms = (worth as? TypedTense.WrongForm)?.let { formsLink(it.choice.tense) }
            AnswerPanel(
                good = right != null,
                onNext = onNext,
                title = stringResource(
                    when {
                        right?.slip == true -> Res.string.mistakes_accent
                        right != null -> Res.string.mistakes_correct
                        worth is TypedTense.WrongForm -> Res.string.which_tense_wrong_form
                        else -> Res.string.mistakes_incorrect
                    },
                ),
                onListen = { container.speaker.speak(question.sentence(shown.form), settings) },
                links = listOfNotNull(forms?.let { link -> AnswerLink(link.label) { onOpenLink(link) } }),
                rule = rule.takeIf { right == null },
                asked = worth == null,
            ) {
                FrenchText(marked(question, shown.form), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true)
                Explained(tenses, question, worth, shown)
            }
        },
        ask = { StoryAsked(question, done, shown.form, whole, english = if (done && last) question.story.en else null) },
    ) {
        if (typing) {
            val reply: (@Composable () -> Unit)? = stray?.takeIf { !done }?.let { text ->
                { (question.check(text) as? TypedTense.NotAmong)?.let { NotCounted(text, it.tense, choices) } }
            }
            TypedAnswer(key, stringResource(Res.string.mistakes_type_here), open = !done, onShow = { if (!done) answer(DrillResult.Wrong, null, question.answer.form) }, letters = tenses.accents, reply = reply, onCheck = ::check)
        } else {
            Forms(
                choices.map { choice ->
                    // « Je » starts the sentence in the story, and not here.
                    val form = if (question.gap.subject == "Je") choice.form.replaceFirstChar(Char::lowercase) else choice.form
                    fr(form) to if (settings.startLevel <= Level.A2) tenseNameWithHint(choice.tense) else tenseName(choice.tense)
                },
                answered = done,
                right = choices.indexOf(shown),
                wrong = if (right == null) choices.indexOfFirst { it.tense == picked } else -1,
            ) { pick(choices[it]) }
        }
        if (!done) {
            TextButton(onClick = { onTyping(!typing) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(if (typing) Res.string.words_choose_instead else Res.string.conj_type_instead), textAlign = TextAlign.Center)
            }
        }
    }
}

/** What the panel says under the sentence: why the answer is right, the word that points to it, what another tense would say, and what is right as well. */
@Composable
private fun Explained(tenses: WhichTense, question: TenseQuestion.InStory, worth: TypedTense?, shown: TenseChoice) {
    val body = MaterialTheme.typography.bodyMedium
    val why = whyOf(tenses, question)
    val usual = shown == question.answer
    if (usual) {
        Text(why, style = body)
    } else {
        tenses.note(shown)?.let { Text(said(it), style = body) }
        Text(stringResource(Res.string.which_tense_usual, fr(question.answer.form.replaceFirstChar(Char::lowercase)), why), style = body)
    }
    // A reason that is about the word itself has said it all.
    tenses.hint(question.gap)?.takeUnless { fr(question.gap.hint.orEmpty()).let { hint -> why.contains(hint, ignoreCase = true) } }?.let { Text(said(it), style = body) }
    val other = (worth as? TypedTense.OtherTense)?.choice
    if (other != null) tenses.note(other)?.let { Text(said(it), style = body) }
    question.also.filter { it != shown }.forEach { also -> tenses.note(also)?.let { Text(said(it), style = body) } }
}

/** The story as it stands: the verbs before this one are in, the one to answer is in a frame of colour, and those that follow wait in brackets. */
@Composable
private fun StoryAsked(question: TenseQuestion.InStory, answered: Boolean, form: String, whole: Boolean, english: String?) {
    val colors = MaterialTheme.colorScheme
    // A long story in smaller letters leaves the answers in sight on a phone.
    val long = !LocalWideLayout.current && question.story.gaps.size > LONG
    val style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current, fontSize = if (long) 19.sp else 22.sp, lineHeight = if (long) 27.sp else 32.sp, fontWeight = FontWeight.Normal)
    val told = storyText(question, answered, form, whole)
    Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.which_tense_question), Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            LocalAside.current?.let { AsideTag(it) }
        }
        if (answered) {
            FrenchText(told, style, answered = true)
        } else {
            val spoken = saidInFrench(told)
            Text(spoken, style = style)
        }
        if (english != null) Text(en(english), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun storyText(question: TenseQuestion.InStory, answered: Boolean, form: String, whole: Boolean): AnnotatedString {
    val colors = MaterialTheme.colorScheme
    val filled = SpanStyle(color = colors.primary)
    val now = SpanStyle(color = colors.onPrimaryContainer, background = colors.primaryContainer)
    val later = SpanStyle(color = colors.onSurfaceVariant)
    val answer = answerStyle()
    val pieces = question.pieces.map { fr(it) }
    val gaps = question.story.gaps
    val usual = gaps.map { fr(it.choices.first().form) }
    val shown = fr(form)
    val verbs = gaps.map { fr(it.verb) }
    return remember(question, answered, shown, pieces, filled, now, later, answer, whole) {
        var start = -1
        buildAnnotatedString {
            fun styled(style: SpanStyle, text: String) {
                val from = length
                append(text)
                addStyle(style, from, length)
            }
            pieces.forEachIndexed { i, piece ->
                append(piece)
                val gap = gaps.getOrNull(i) ?: return@forEachIndexed
                when {
                    i == question.at && answered -> { start = length; styled(answer, shown) }
                    i == question.at -> { start = length; subject(gap.subject); styled(now, "\u00A0${verbs[i]}\u00A0") }
                    whole || i < question.at -> styled(filled, usual[i])
                    else -> { subject(gap.subject); styled(later, "(${verbs[i]})") }
                }
            }
            if (answered) question.gap.hint?.let { hintIn(toAnnotatedString().text, it, near = start) }?.let { addStyle(HINT, it.first, it.last + 1) }
        }
    }
}

/** « Je » stands before its verb, and becomes « j’ » only with the form. */
private fun AnnotatedString.Builder.subject(subject: String) {
    if (subject.isNotEmpty()) append("$subject ")
}

/** Sentences that are all right: the learner finds the one that has the meaning asked for. */
@Composable
private fun WhichOne(question: TenseQuestion.WhichOne, key: String, settings: Settings, rule: RuleLink, onAnswered: (right: Boolean, said: String?) -> Unit, onNext: () -> Unit) {
    val container = appContainer()
    val haptics = rememberHaptics(settings.haptics)
    val french = frenchUi()
    val choices = remember(question) { question.story.which.sortedBy { it.tense } }
    var picked by rememberSaveable(key) { mutableStateOf<Int?>(null) }
    val good = picked?.let { choices[it] == question.answer }
    fun pick(at: Int) {
        if (picked != null) return
        picked = at
        val right = choices[at] == question.answer
        onAnswered(right, choices[at].fr)
        haptics.answer(right)
        if (settings.autoplay != Autoplay.Never) container.speaker.speak(question.answer.fr, settings)
    }
    fun meaning(at: Int) = choices[at].let { if (french) it.means else it.en }

    AnswerKeys(count = choices.size, choosing = picked == null, onChoose = ::pick, onNext = onNext)
    QuestionPage(
        key = key,
        answered = picked != null,
        onNext = onNext,
        apart = true,
        feedback = {
            if (good != null) {
                AnswerPanel(good = good, onNext = onNext, onListen = { container.speaker.speak(question.answer.fr, settings) }, rule = rule.takeIf { !good }) {
                    // What each of them says, the one that was asked for first.
                    choices.indices.sortedBy { choices[it] != question.answer }.forEach { at ->
                        Column {
                            FrenchText(fr(choices[at].fr), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true)
                            Text(fr(meaning(at)), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        ask = {
            val asked = if (french) fr(question.answer.means) else en(question.answer.en)
            Ask(stringResource(Res.string.which_tense_meaning), asked, glance = false) { style -> Text(asked, style = style) }
        },
    ) {
        Forms(
            choices.map { fr(it.fr) to tenseName(it.tense) },
            answered = picked != null,
            right = choices.indexOf(question.answer),
            wrong = picked?.takeIf { good == false } ?: -1,
            onPick = ::pick,
        )
    }
}

/** [forms] to choose from, each with the name of its tense under it: one under the other, or side by side where all of them have room. */
@Composable
private fun Forms(forms: List<Pair<String, String>>, answered: Boolean, right: Int, wrong: Int, onPick: (Int) -> Unit) {
    val style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current, fontSize = 20.sp, lineHeight = 26.sp)
    val under = MaterialTheme.typography.bodySmall
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val room = (maxWidth - CHOICE_GAP * (forms.size - 1)) / forms.size - CHOICE_PADDING * 2
        val beside = maxWidth >= BESIDE_WIDTH && labelsFit(forms.map { it.first }, room, style, min = style.fontSize) && labelsFit(forms.map { it.second }, room, under, min = under.fontSize)
        val form = @Composable { at: Int, modifier: Modifier ->
            val (text, tense) = forms[at]
            AnswerButton(
                onClick = { onPick(at) },
                answered = answered,
                right = answered && at == right,
                wrong = at == wrong,
                contentPadding = PaddingValues(horizontal = CHOICE_PADDING, vertical = 8.dp),
                shape = MaterialTheme.shapes.medium,
                modifier = modifier.heightIn(min = 60.dp).then(if (at == 0 && !answered) Modifier.arrowsStartHere() else Modifier).rightAnswer(answered && at == right),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                    // The tick or the cross takes the key's place, which does nothing once answered.
                    if (answered && at == right || at == wrong) Mark(at == right) else if (!answered) ChoiceKeyHint(at)
                    Column(Modifier.weight(1f, fill = false), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(saidInFrench(text), style = style, textAlign = TextAlign.Center)
                        Text(tense, style = under, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        if (beside) {
            Row(horizontalArrangement = Arrangement.spacedBy(CHOICE_GAP)) { forms.indices.forEach { form(it, Modifier.weight(1f)) } }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(CHOICE_GAP)) { forms.indices.forEach { form(it, Modifier.fillMaxWidth()) } }
        }
    }
}

private val CHOICE_GAP = 8.dp
private val CHOICE_PADDING = 12.dp

/** The narrowest column that has its forms side by side. On a phone they are always one under the other. */
private val BESIDE_WIDTH = 440.dp

@Composable
private fun Mark(right: Boolean) = Icon(
    if (right) Icons.Outlined.Check else Icons.Outlined.Close,
    contentDescription = stringResource(if (right) Res.string.mistakes_correct else Res.string.mistakes_incorrect),
    tint = if (right) LocalContentColor.current else MaterialTheme.colorScheme.error,
    modifier = Modifier.size(20.dp),
)

/** The reply to [typed], which is in a [tense] that isn't among the [choices]: that it doesn't count, and which tenses there are. */
@Composable
private fun NotCounted(typed: String, tense: VerbTense, choices: List<TenseChoice>) {
    val view = remember { BringIntoViewRequester() }
    LaunchedEffect(typed) {
        // The page is as long as the reply makes it from the next frame on.
        withFrameNanos {}
        view.bringIntoView()
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = panelOutline(),
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(view).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.words_not_counted, fr(typed.trim())), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(Res.string.which_tense_not_among, tenseLabel(tense).replaceFirstChar(Char::lowercase)), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(Res.string.which_tense_among, choices.map { tenseName(it.tense) }.joinToString(", ")), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Finished(round: Round, missed: List<MissedSentence>, onListen: (String) -> Unit, onMissed: () -> Unit, onAgain: () -> Unit, onDone: () -> Unit) {
    EndPage(foot = { EndChoices(onMissed.takeIf { missed.isNotEmpty() }, onAgain, onDone) }) {
        EndScore(round.right, round.size, stringResource(if (missed.isEmpty()) Res.string.phrase_results_all_right else Res.string.round_first_try))
        MissedSentences(missed, onListen)
    }
}
