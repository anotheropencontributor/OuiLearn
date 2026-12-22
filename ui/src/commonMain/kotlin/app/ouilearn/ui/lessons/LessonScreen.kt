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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import app.ouilearn.core.deck.Situation
import app.ouilearn.core.lessons.Exercise
import app.ouilearn.core.lessons.ExerciseType
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.LessonLine
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.text.MarkWord
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.CentredOverviewFrame
import app.ouilearn.ui.components.Confetti
import app.ouilearn.ui.components.EndPage
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FocusWidth
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.MarkedText
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.OverviewBox
import app.ouilearn.ui.components.OverviewButton
import app.ouilearn.ui.components.OverviewFrame
import app.ouilearn.ui.components.OverviewGroup
import app.ouilearn.ui.components.OverviewPlace
import app.ouilearn.ui.components.OverviewProgress
import app.ouilearn.ui.components.OverviewSection
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.ReviewItem
import app.ouilearn.ui.components.ReviewList
import app.ouilearn.ui.components.SelectableText
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.TapWords
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.WordMarks
import app.ouilearn.ui.components.WordSheetHost
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.filledIn
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.keepsScrollArrowOff
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.components.overviewRoom
import app.ouilearn.ui.components.overviewShown
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.practiceLinks
import app.ouilearn.ui.components.practiceStep
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.gender_to_review
import app.ouilearn.ui.res.grammar_builds_on
import app.ouilearn.ui.res.lesson_back_to_list
import app.ouilearn.ui.res.lesson_dialogue
import app.ouilearn.ui.res.lesson_more
import app.ouilearn.ui.res.lesson_new_best
import app.ouilearn.ui.res.lesson_next
import app.ouilearn.ui.res.lesson_not_done_yet
import app.ouilearn.ui.res.lesson_outline
import app.ouilearn.ui.res.lesson_phrases
import app.ouilearn.ui.res.lesson_play_conversation
import app.ouilearn.ui.res.lesson_review
import app.ouilearn.ui.res.lesson_sentences_added
import app.ouilearn.ui.res.lesson_show_english
import app.ouilearn.ui.res.lesson_start
import app.ouilearn.ui.res.lesson_stop_conversation
import app.ouilearn.ui.res.lesson_tap_hint
import app.ouilearn.ui.res.lesson_tip
import app.ouilearn.ui.res.lesson_word_studied
import app.ouilearn.ui.res.lesson_words
import app.ouilearn.ui.res.lesson_words_add
import app.ouilearn.ui.res.lesson_words_added
import app.ouilearn.ui.res.lesson_words_all_known
import app.ouilearn.ui.res.lesson_words_help
import app.ouilearn.ui.res.lessons_known_words
import app.ouilearn.ui.res.lessons_mark_done
import app.ouilearn.ui.res.lessons_mark_not_done
import app.ouilearn.ui.res.lessons_points
import app.ouilearn.ui.res.links_go_further
import app.ouilearn.ui.res.links_practise
import app.ouilearn.ui.res.mistakes_score
import app.ouilearn.ui.res.mistakes_score_perfect
import app.ouilearn.ui.res.report_title_lesson
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.animSpring
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun LessonScreen(
    id: String,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit = {},
    onOpenEntry: (String) -> Unit = {},
    onMakeOwn: (String) -> Unit = {},
) {
    val vm = appViewModel(key = "lesson-$id") { LessonViewModel(it.activityProgress, it.content, it.deck, it.deckReady, it.lessonProgress, it.scope, it.settings, it.sounds, it.speaker, it.study, id) }
    val stage = vm.state.collectAsStateWithLifecycle().value.stage
    // The lesson is read with its overview beside it. Its questions come one at a time in the middle
    // of the page, as a trainer's do, with the round in the corner.
    // A panel set aside stays aside for the visit, the questions included.
    val read = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    if (stage == LessonStage.Practise) {
        CentredOverviewFrame(FocusWidth) { _, _ -> LessonPage(vm, false, onBack, onOpenLesson, onOpenLink, onOpenEntry, onMakeOwn) }
    } else {
        read.SaveableStateProvider("read") {
            OverviewFrame(overview = stage == LessonStage.Learn) { beside ->
                LessonPage(vm, beside, onBack, onOpenLesson, onOpenLink, onOpenEntry, onMakeOwn)
            }
        }
    }
}

@Composable
private fun LessonPage(
    vm: LessonViewModel,
    beside: Boolean,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onOpenEntry: (String) -> Unit,
    onMakeOwn: (String) -> Unit,
) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val marks by vm.words.marks.collectAsStateWithLifecycle()
    val sheet by vm.words.sheet.collectAsStateWithLifecycle()
    val lesson = ui.lesson
    val french = frenchUi()

    androidx.lifecycle.compose.LifecycleResumeEffect(vm) {
        vm.refreshWords()
        onPauseOrDispose {}
    }
    WordSheetHost(vm.words, sheet, onOpenEntry = onOpenEntry, onMakeOwn = onMakeOwn)
    // Swiping right leaves the lesson while reading it or once it is finished, and swiping left on
    // the last page opens the next lesson. During the exercises only "next question" is a swipe,
    // so a stray swipe never throws away a round.
    val swipes = Modifier.sideSwipe(
        accepts = { way ->
            when (ui.stage) {
                LessonStage.Learn -> way == Swipe.Previous
                LessonStage.Practise -> false
                LessonStage.Finished -> way == Swipe.Previous || ui.next != null
            }
        },
    ) { way ->
        if (way == Swipe.Previous) onBack() else ui.next?.let { onOpenLesson(it.id) }
    }
    val handleBack: () -> Unit = {
        if (ui.stage == LessonStage.Practise) vm.review() else onBack()
    }
    val lifecycleState by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
    app.ouilearn.ui.platform.BackHandler(enabled = resumed && ui.stage == LessonStage.Practise) { vm.review() }
    PageScaffold(
        modifier = swipes,
        topBar = {
            BackBar(lesson?.let { fr(it.title(french)) }.orEmpty(), handleBack) {
                OverviewButton()
                if (lesson != null) {
                    val label = stringResource(if (ui.done) Res.string.lessons_mark_not_done else Res.string.lessons_mark_done)
                    BarButton(label, if (ui.done) "checkmark.circle.fill" else "checkmark.circle", onClick = { vm.mark(!ui.done) }, on = ui.done) {
                        Tip(label) {
                            IconToggleButton(checked = ui.done, onCheckedChange = { vm.mark(it) }) {
                                Icon(
                                    if (ui.done) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                    contentDescription = label,
                                    tint = if (ui.done) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                                )
                            }
                        }
                    }
                }
                lesson?.let { ReportButton("Lesson", it.title(false), it.id, Res.string.report_title_lesson) }
                InfoButton(FeatureInfo.Lessons)
            }
        },
    ) { padding ->
        if (lesson == null) return@PageScaffold
        // The Scaffold's padding already clears the navigation bar, which the questions' keyboard padding then leaves alone.
        OverviewBox(Modifier.padding(padding).consumeWindowInsets(padding)) {
            when (ui.stage) {
                LessonStage.Learn -> LearnPage(
                    lesson, ui, french, beside, vm::speak, onStart = vm::start, onLearnWords = vm::learnWords,
                    marks = marks, onWord = vm.words::open, onWordChip = vm.words::openEntry, onOpenLink = onOpenLink,
                    onPlayConversation = vm::playConversation,
                )
                LessonStage.Practise -> TapWords(vm.words) {
                    PractisePage(ui, onAnswered = vm::answered, onOverruled = vm::overruled, onNext = { vm.next(ui.round.index) }, onSpeak = vm::speak)
                }
                LessonStage.Finished -> FinishedPage(
                    ui,
                    french,
                    onNext = { ui.next?.let { onOpenLesson(it.id) } },
                    onAgain = { vm.start(more = true) },
                    onReview = vm::review,
                    onLearnWords = vm::learnWords,
                    onOpenLink = onOpenLink,
                    onDone = onBack,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LearnPage(
    lesson: Lesson,
    ui: LessonUi,
    french: Boolean,
    beside: Boolean,
    onSpeak: (String) -> Unit,
    onStart: (Boolean) -> Unit,
    onLearnWords: () -> Unit,
    marks: WordMarks?,
    onWord: (MarkWord) -> Unit,
    onWordChip: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onPlayConversation: () -> Unit,
) {
    val cueList = androidx.compose.foundation.lazy.rememberLazyListState()
    val parts = lessonParts(lesson, ui, french, beside)
    val panel = overviewShown(beside)
    LazyScrollCueBox(state = cueList, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().overviewRoom(beside)) {
        LazyColumn(
            Modifier.fillMaxSize(), state = cueList,
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Beside the overview, the goal and the way into the questions are there.
            if (!beside) item { LessonHead(lesson, ui, french) }
            // Someone back for more questions doesn't scroll past the lesson again.
            if (startsAtTop(ui) && !beside) {
                item {
                    Button(
                        onClick = { onStart(false) },
                        shapes = pressShapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).keepsScrollArrowOff(),
                    ) {
                        Text(pluralStringResource(Res.plurals.lesson_start, lesson.exercises.size, lesson.exercises.size))
                    }
                }
            }
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large, border = panelOutline()) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(Res.string.lesson_tip), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        SelectableText { Text(fr(lesson.tip), style = MaterialTheme.typography.bodyLarge) }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SectionTitle(stringResource(Res.string.lesson_phrases))
                    Text(
                        stringResource(pointerWording(Res.string.lesson_tap_hint)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            lesson.phrases.forEach { line -> item { Example(line, onSpeak, marks, onWord, ui.settings.lessonTranslations) } }
            lesson.sections.forEach { section ->
                item {
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionTitle(fr(section.title(french)))
                        SelectableText { Text(fr(section.text), style = MaterialTheme.typography.bodyMedium) }
                    }
                }
                section.examples.forEach { line -> item { Example(line, onSpeak, marks, onWord, ui.settings.lessonTranslations) } }
            }
            if (lesson.dialogue.isNotEmpty()) {
                item {
                    // The button sits under the title: side by side, a long label squeezes the title at large font sizes.
                    Column(Modifier.padding(top = 8.dp)) {
                        SectionTitle(stringResource(Res.string.lesson_dialogue))
                        val playing = ui.playingLine != null
                        TextButton(onClick = onPlayConversation, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(
                                if (playing) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(if (playing) Res.string.lesson_stop_conversation else Res.string.lesson_play_conversation))
                        }
                    }
                }
                item {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, border = panelOutline()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            lesson.dialogue.forEachIndexed { i, line ->
                                val current = ui.playingLine == i
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        line.speaker,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (current) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                        fontWeight = if (current) FontWeight.Bold else null,
                                    )
                                    Example(LessonLine(line.fr, line.en), onSpeak, marks, onWord, ui.settings.lessonTranslations)
                                }
                            }
                        }
                    }
                }
            }
            if (ui.words.isNotEmpty()) {
                item {
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle(stringResource(Res.string.lesson_words))
                        val known = ui.words.count { it.known }
                        // The overview has it beside its bar.
                        if (known > 0 && !panel) {
                            Text(
                                pluralStringResource(Res.plurals.lessons_known_words, known, known, ui.words.size),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        val studied = stringResource(Res.string.lesson_word_studied)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ui.words.forEach { w ->
                                AssistChip(
                                    onClick = { onWordChip(w.id) },
                                    label = { Text(fr(w.term), modifier = Modifier.padding(vertical = 6.dp)) },
                                    // The tick alone says nothing to TalkBack.
                                    modifier = if (w.started) Modifier.semantics { stateDescription = studied } else Modifier,
                                    leadingIcon = if (w.started) {
                                        { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) }
                                    } else {
                                        null
                                    },
                                )
                            }
                        }
                        Text(stringResource(Res.string.lesson_words_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        WordsButton(ui, onLearnWords)
                    }
                }
            }
            if (lesson.exercises.isNotEmpty()) {
                item {
                    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val count = lesson.exercises.size
                        Button(
                            onClick = { onStart(false) },
                            shapes = pressShapes(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).keepsScrollArrowOff(),
                        ) {
                            Text(pluralStringResource(Res.plurals.lesson_start, count, count))
                        }
                        if (ui.record != null) {
                            OutlinedButton(
                                onClick = { onStart(true) },
                                shapes = pressShapes(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).keepsScrollArrowOff(),
                            ) {
                                Text(stringResource(Res.string.lesson_more))
                            }
                        }
                    }
                }
            }
            if (ui.before.isNotEmpty() || hasLinks(ui)) {
                item {
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        RelatedLinks(stringResource(Res.string.grammar_builds_on), ui.before.map { AppLink(LinkKind.Lesson, it.id, it.title(french)) }, onOpenLink)
                        LessonLinks(ui, french, onOpenLink)
                    }
                }
            }
        }
    }
    Overview(beside) { LessonOverview(lesson, ui, french, parts, cueList, onStart, onLearnWords) }
}

private fun hasLinks(ui: LessonUi): Boolean =
    ui.situations.isNotEmpty() || ui.mistakes.isNotEmpty() || ui.readings.isNotEmpty() || (ui.lesson != null && ui.lesson.practice != Practice())

/** Where else the lesson leads: what goes with it to read, and the trainers for its grammar and words, but [without] the one its own button opens. */
@Composable
private fun LessonLinks(ui: LessonUi, french: Boolean, onOpenLink: (AppLink) -> Unit, modifier: Modifier = Modifier, without: AppLink? = null) {
    val further = ui.situations.map { AppLink(LinkKind.Situation, it.id, it.title(french)) } +
        ui.mistakes.map { AppLink(LinkKind.Mistake, it.id, it.title, asWritten = it.verbatim) } +
        ui.readings.map { AppLink(LinkKind.Reading, it.id, it.title) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        RelatedLinks(stringResource(Res.string.links_go_further), further, onOpenLink)
        ui.lesson?.practice?.takeIf { it != Practice() }?.let {
            val links = practiceLinks(it, ui.topics, french).filterNot { link -> link.kind == without?.kind }
            RelatedLinks(stringResource(Res.string.links_practise), links, onOpenLink)
        }
    }
}

@Composable
private fun LessonHead(lesson: Lesson, ui: LessonUi, french: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "${lesson.level.name} · ${levelTitle(lesson.level)}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(fr(lesson.goal(french)), style = MaterialTheme.typography.titleMedium)
        if (ui.record != null && ui.settings.lessonRewards) Stars(ui.record.stars)
    }
}

/** Whether the lesson's page has the way into its questions at the top too: once they have been practised. */
private fun startsAtTop(ui: LessonUi): Boolean = ui.record != null && !ui.lesson?.exercises.isNullOrEmpty()

/** A titled part of the lesson's page and the place of its title in the page's list. */
private class LessonPart(val title: String, val item: Int)

/** The parts of [LearnPage] in order; it must count the items the way the page lays them out. */
@Composable
private fun lessonParts(lesson: Lesson, ui: LessonUi, french: Boolean, beside: Boolean): List<LessonPart> {
    val parts = mutableListOf<LessonPart>()
    var item = if (beside) 0 else if (startsAtTop(ui)) 2 else 1
    parts += LessonPart(stringResource(Res.string.lesson_tip), item)
    item += 1
    parts += LessonPart(stringResource(Res.string.lesson_phrases), item)
    item += 1 + lesson.phrases.size
    lesson.sections.forEach { section ->
        parts += LessonPart(fr(section.title(french)), item)
        item += 1 + section.examples.size
    }
    if (lesson.dialogue.isNotEmpty()) {
        parts += LessonPart(stringResource(Res.string.lesson_dialogue), item)
        item += 2
    }
    if (ui.words.isNotEmpty()) parts += LessonPart(stringResource(Res.string.lesson_words), item)
    return parts
}

/**
 * The overview beside a lesson on a wide page: what the lesson is for, the way into its questions,
 * its parts to jump to, and how many of its words the learner has studied.
 */
@Composable
private fun LessonOverview(
    lesson: Lesson,
    ui: LessonUi,
    french: Boolean,
    parts: List<LessonPart>,
    list: androidx.compose.foundation.lazy.LazyListState,
    onStart: (Boolean) -> Unit,
    onLearnWords: () -> Unit,
) {
    OverviewGroup {
        LessonHead(lesson, ui, french)
        if (lesson.exercises.isNotEmpty()) {
            val count = lesson.exercises.size
            Button(onClick = { onStart(false) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(pluralStringResource(Res.plurals.lesson_start, count, count), textAlign = TextAlign.Center)
            }
        }
    }
    OverviewSection(stringResource(Res.string.lesson_outline)) {
        val scope = rememberCoroutineScope()
        val animate = LocalAnimations.current
        // The part whose title has reached the top of the page, or the last one at the page's end.
        val open by remember(parts, list) {
            derivedStateOf {
                if (!list.canScrollForward && list.canScrollBackward) parts.lastIndex
                else parts.indexOfLast { it.item <= list.firstVisibleItemIndex }.coerceAtLeast(0)
            }
        }
        Column(Modifier.selectableGroup()) {
            parts.forEachIndexed { i, part ->
                OverviewPlace(part.title, open = i == open) {
                    scope.launch { if (animate) list.animateScrollToItem(part.item) else list.scrollToItem(part.item) }
                }
            }
        }
    }
    if (ui.words.isNotEmpty()) {
        OverviewSection(stringResource(Res.string.lesson_words)) {
            val known = ui.words.count { it.known }
            OverviewGroup {
                OverviewProgress(known.toFloat() / ui.words.size, pluralStringResource(Res.plurals.lessons_known_words, known, known, ui.words.size))
                WordsButton(ui, onLearnWords)
            }
        }
    }
}

@Composable
private fun WordsButton(ui: LessonUi, onLearnWords: () -> Unit) {
    val fresh = ui.newWords.size
    when {
        ui.wordsAdded -> Text(stringResource(Res.string.lesson_words_added), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        fresh > 0 -> OutlinedButton(onClick = onLearnWords, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(pluralStringResource(Res.plurals.lesson_words_add, fresh, fresh), textAlign = TextAlign.Center)
        }
        ui.words.all { it.known } -> Text(stringResource(Res.string.lesson_words_all_known), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}

@Composable
private fun Example(line: LessonLine, onSpeak: (String) -> Unit, marks: WordMarks?, onWord: (MarkWord) -> Unit, showEnglish: Boolean) {
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SelectableText { MarkedText(fr(line.fr), marks, ExampleStyle.copy(fontFamily = LocalCardFont.current), onWord) }
            var revealed by rememberSaveable(line.fr) { mutableStateOf(false) }
            if (showEnglish || revealed) {
                SelectableText { Text(en(line.en), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                TextButton(
                    onClick = { revealed = true },
                    contentPadding = PaddingValues(horizontal = 0.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(Res.string.lesson_show_english)) }
            }
            line.note?.let {
                Text(fr(it), style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Tip(stringResource(Res.string.action_listen)) {
            IconButton(onClick = { onSpeak(line.fr) }) {
                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(Res.string.action_listen))
            }
        }
    }
}

/**
 * How the round went, the sentences missed with the reason for each, and what to do next. That is
 * another round while the lesson isn't done. Once it is, it is practice of the same point and the
 * lesson to do next, with where else this one leads.
 */
@Composable
private fun FinishedPage(
    ui: LessonUi,
    french: Boolean,
    onNext: () -> Unit,
    onAgain: () -> Unit,
    onReview: () -> Unit,
    onLearnWords: () -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onDone: () -> Unit,
) {
    val score = ui.score
    val rewards = ui.settings.lessonRewards
    val passed = score.stars >= Lessons.DONE_STARS
    val big = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    val step = ui.lesson?.practice?.takeIf { passed }?.let { practiceStep(it) }
    Box(Modifier.fillMaxSize()) {
        EndPage(
            foot = {
                val next = ui.next
                if (passed && (step != null || next != null)) {
                    val text = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    if (step != null) {
                        Button(onClick = { onOpenLink(step) }, shapes = pressShapes(), modifier = big) { Text(step.label, textAlign = TextAlign.Center) }
                    }
                    if (next != null) {
                        val label = stringResource(Res.string.lesson_next, fr(next.title(french)))
                        if (step == null) {
                            Button(onClick = onNext, shapes = pressShapes(), modifier = big) { Text(label, textAlign = TextAlign.Center) }
                        } else {
                            OutlinedButton(onClick = onNext, shapes = pressShapes(), modifier = big) { Text(label, textAlign = TextAlign.Center) }
                        }
                    }
                    TextButton(onClick = onAgain, modifier = text) { Text(stringResource(Res.string.lesson_more), textAlign = TextAlign.Center) }
                    // With practice to do as well, the page would run past a phone's screen.
                    if (step == null) TextButton(onClick = onReview, modifier = text) { Text(stringResource(Res.string.lesson_review)) }
                } else {
                    Button(onClick = onAgain, shapes = pressShapes(), modifier = big) { Text(stringResource(Res.string.lesson_more), textAlign = TextAlign.Center) }
                    OutlinedButton(onClick = onReview, shapes = pressShapes(), modifier = big) { Text(stringResource(Res.string.lesson_review)) }
                }
                TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(Res.string.lesson_back_to_list)) }
            },
        ) {
            if (rewards) {
                val animate = LocalAnimations.current
                val pop = remember { Animatable(if (animate) 0.4f else 1f) }
                val bounce = animSpring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)
                LaunchedEffect(ui.roundId) { if (animate) pop.animateTo(1f, bounce) }
                Stars(
                    score.stars,
                    size = 44.dp,
                    modifier = Modifier.graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    },
                )
            }
            Text(stringResource(Res.string.mistakes_score, score.correct, score.total), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            if (rewards) {
                val points = "+" + pluralStringResource(Res.plurals.lessons_points, score.points, grouped(score.points))
                Text(
                    if (ui.newBest) points + " · " + stringResource(Res.string.lesson_new_best) else points,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            // What the round changed, in one paragraph.
            val said = listOfNotNull(
                if (score.correct >= score.total) stringResource(Res.string.mistakes_score_perfect) else null,
                if (!passed && !ui.done) stringResource(Res.string.lesson_not_done_yet) else null,
                if (ui.sentencesAdded > 0) pluralStringResource(Res.plurals.lesson_sentences_added, ui.sentencesAdded, ui.sentencesAdded) else null,
            )
            if (said.isNotEmpty()) {
                Text(said.joinToString(" "), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            ReviewList(stringResource(Res.string.gender_to_review), ui.missed.map { missedItem(it) }, Modifier.padding(top = 8.dp))
            if (ui.words.isNotEmpty()) WordsButton(ui, onLearnWords)
            if (passed && hasLinks(ui)) LessonLinks(ui, french, onOpenLink, Modifier.padding(top = 8.dp), step)
        }
        if (rewards && ui.settings.celebrations) Confetti(trigger = ui.roundId, modifier = Modifier.fillMaxSize())
    }
}

/** A missed exercise's finished sentence, with the reason for the answer or, without one, its meaning. */
@Composable
private fun missedItem(exercise: Exercise): ReviewItem {
    val sentence = if (exercise.type == ExerciseType.Gap) filledIn(exercise.fr.orEmpty(), Lessons.GAP, exercise.answer) else AnnotatedString(fr(exercise.sentence))
    return ReviewItem(sentence, exercise.why?.let { fr(it) } ?: en(exercise.en))
}
