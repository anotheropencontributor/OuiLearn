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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.text.MarkWord
import app.ouilearn.data.ConjugationChoices
import app.ouilearn.data.NotePage
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.ArrowsScroll
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.CentredOverviewFrame
import app.ouilearn.ui.components.ChipRows
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.ComingBar
import app.ouilearn.ui.components.Confetti
import app.ouilearn.ui.components.EndButton
import app.ouilearn.ui.components.EndHeading
import app.ouilearn.ui.components.EndLine
import app.ouilearn.ui.components.EndLinks
import app.ouilearn.ui.components.EndPage
import app.ouilearn.ui.components.EndScore
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FocusComesBack
import app.ouilearn.ui.components.FocusWidth
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.KeepRound
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalPairedColumns
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.MarkedText
import app.ouilearn.ui.components.MenuItem
import app.ouilearn.ui.components.MissedSentence
import app.ouilearn.ui.components.MissedSentences
import app.ouilearn.ui.components.MoreButton
import app.ouilearn.ui.components.NextForYou
import app.ouilearn.ui.components.NotePanel
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.OverviewBox
import app.ouilearn.ui.components.OverviewButton
import app.ouilearn.ui.components.OverviewFrame
import app.ouilearn.ui.components.OverviewGroup
import app.ouilearn.ui.components.OverviewPlace
import app.ouilearn.ui.components.OverviewProgress
import app.ouilearn.ui.components.OverviewSection
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PairedGap
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.RoundBar
import app.ouilearn.ui.components.RoundPlace
import app.ouilearn.ui.components.SelectableText
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.TapWords
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.StaysAtTop
import app.ouilearn.ui.components.WordMarks
import app.ouilearn.ui.components.WordSheetHost
import app.ouilearn.ui.components.answerStyle
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.chipHeight
import app.ouilearn.ui.components.collectOnceInPlace
import app.ouilearn.ui.components.detailLine
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.familyLinks
import app.ouilearn.ui.components.filledIn
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.infoItem
import app.ouilearn.ui.components.keepsFocus
import app.ouilearn.ui.components.keepsScrollArrowOff
import app.ouilearn.ui.components.keyAtTop
import app.ouilearn.ui.components.leavesFocus
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.components.overviewRoom
import app.ouilearn.ui.components.overviewShown
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pastEnd
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.practiceLinks
import app.ouilearn.ui.components.practiceStep
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.quotesInFrench
import app.ouilearn.ui.components.readAs
import app.ouilearn.ui.components.readWhole
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.rememberKeptFocus
import app.ouilearn.ui.components.rowKey
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.shownAtFirst
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.entry.reportItem
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.grammar.title
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.NotesOnPage
import app.ouilearn.ui.notes.PinButton
import app.ouilearn.ui.notes.WriteNoteButton
import app.ouilearn.ui.platform.rememberIsRecreated
import app.ouilearn.ui.platform.rememberSystemSettings
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.conj_start
import app.ouilearn.ui.res.grammar_builds_on
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.lesson_dialogue
import app.ouilearn.ui.res.lesson_done_before
import app.ouilearn.ui.res.lesson_end_words
import app.ouilearn.ui.res.lesson_end_words_add
import app.ouilearn.ui.res.lesson_end_words_all
import app.ouilearn.ui.res.lesson_end_words_in
import app.ouilearn.ui.res.lesson_end_words_none
import app.ouilearn.ui.res.lesson_finished
import app.ouilearn.ui.res.lesson_finished_perfect
import app.ouilearn.ui.res.lesson_joined
import app.ouilearn.ui.res.lesson_joined_all
import app.ouilearn.ui.res.lesson_joined_line
import app.ouilearn.ui.res.lesson_kind
import app.ouilearn.ui.res.lesson_more
import app.ouilearn.ui.res.lesson_new_best
import app.ouilearn.ui.res.lesson_next_short
import app.ouilearn.ui.res.lesson_not_done_whole
import app.ouilearn.ui.res.lesson_not_done_yet
import app.ouilearn.ui.res.lesson_outline
import app.ouilearn.ui.res.lesson_phrases
import app.ouilearn.ui.res.lesson_play_conversation
import app.ouilearn.ui.res.lesson_review
import app.ouilearn.ui.res.lesson_show_english
import app.ouilearn.ui.res.lesson_resume
import app.ouilearn.ui.res.lesson_start
import app.ouilearn.ui.res.lesson_start_next
import app.ouilearn.ui.res.lesson_step_more
import app.ouilearn.ui.res.lesson_step_verbs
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
import app.ouilearn.ui.res.phrase_another_round
import app.ouilearn.ui.res.phrase_practise_missed
import app.ouilearn.ui.res.phrase_results_all_right
import app.ouilearn.ui.res.phrase_round_size
import app.ouilearn.ui.res.report_title_lesson
import app.ouilearn.ui.res.round_first_try
import app.ouilearn.ui.routine.activity
import app.ouilearn.ui.sayUnread
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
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
    onOpenNote: (Any) -> Unit = {},
    onStarted: () -> Unit = {},
) {
    val vm = appViewModel(key = "lesson-$id") { LessonViewModel(it.activityProgress, it.content, it.deck, it.deckReady, it.lessonProgress, it.scope, it.settings, it.sounds, it.speaker, it.study, id) }
    val state = vm.state.collectOnceInPlace { it.lesson != null }
    val stage by remember(state) { derivedStateOf { state.value.stage } }
    KeepRound(vm::saved, vm::restore)
    // The lesson is read with its overview beside it. Its questions come one at a time in the middle
    // of the page, as a trainer's do, with the round in the corner.
    // A panel set aside stays aside for the visit, the questions included.
    val read = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    if (stage == LessonStage.Practise) {
        CentredOverviewFrame(FocusWidth) { _, _ -> LessonPage(id, vm, state, false, onBack, onOpenLesson, onOpenLink, onOpenEntry, onMakeOwn, onOpenNote, onStarted) }
    } else {
        read.SaveableStateProvider("read") {
            OverviewFrame(overview = stage == LessonStage.Learn, paired = true) { beside ->
                LessonPage(id, vm, state, beside, onBack, onOpenLesson, onOpenLink, onOpenEntry, onMakeOwn, onOpenNote, onStarted)
            }
        }
    }
}

@Composable
private fun LessonPage(
    id: String,
    vm: LessonViewModel,
    state: State<LessonUi>,
    beside: Boolean,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onOpenEntry: (String) -> Unit,
    onMakeOwn: (String) -> Unit,
    onOpenNote: (Any) -> Unit,
    onStarted: () -> Unit,
) {
    val ui by state
    val marks by vm.words.marks.collectOnceInPlace()
    val sheet by vm.words.sheet.collectAsStateWithLifecycle()
    val lesson = ui.lesson
    val french = frenchUi()
    val kept = rememberKeptFocus()
    val leave = leavesFocus(kept)
    val start = { more: Boolean ->
        leave {
            onStarted()
            vm.start(more)
        }
    }
    val resume = {
        leave {
            onStarted()
            vm.resume()
        }
    }
    // From the end page the lesson opens at its top, and not at the button that started the questions.
    var rereads by rememberSaveable { mutableIntStateOf(0) }
    val reread = {
        rereads++
        kept.forget()
        vm.review()
    }

    androidx.lifecycle.compose.LifecycleResumeEffect(vm) {
        vm.refreshWords()
        onPauseOrDispose {}
    }
    app.ouilearn.ui.platform.KeepScreenOn(ui.playingLine != null)
    // The conversation isn't read over another page, but a turned phone goes on with it.
    val turning = rememberIsRecreated()
    androidx.lifecycle.compose.LifecycleStartEffect(vm) {
        onStopOrDispose { if (!turning()) vm.stopConversation() }
    }
    val open = LocalOpenNotes.current
    val system = rememberSystemSettings()
    LaunchedEffect(vm, open) { for (end in vm.conversationEnds) open?.sayUnread(end, system) }
    WordSheetHost(vm.words, sheet, onOpenEntry = onOpenEntry, onMakeOwn = onMakeOwn, onOpenGrammar = { onOpenLink(AppLink(LinkKind.GrammarWord, it, it)) })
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
    ComeInWith(ready = lesson != null)
    PageScaffold(
        modifier = swipes,
        topBar = {
            val title = lesson?.let { fr(it.title(french)) }.orEmpty()
            if (ui.stage == LessonStage.Learn) {
                BackBar(title, handleBack) {
                    // Every button has its place from the start, so that none moves under a finger once the lesson is read.
                    WriteNoteButton(NotePage(NoteLinkKind.Lesson, id))
                    OverviewButton()
                    val label = stringResource(if (ui.done) Res.string.lessons_mark_not_done else Res.string.lessons_mark_done)
                    BarButton(label, if (ui.done) "checkmark.circle.fill" else "checkmark.circle", onClick = { vm.mark(!ui.done) }, enabled = lesson != null, on = ui.done) {
                        Tip(label) {
                            IconToggleButton(checked = ui.done, onCheckedChange = { vm.mark(it) }, enabled = lesson != null) {
                                Icon(
                                    if (ui.done) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                    contentDescription = label,
                                    tint = if (ui.done) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                                )
                            }
                        }
                    }
                    if (LocalWideLayout.current) {
                        ReportButton("Lesson", lesson?.title(false), id, Res.string.report_title_lesson)
                        InfoButton(FeatureInfo.Lessons)
                    } else {
                        // On a phone the lesson's name needs the room.
                        MoreButton(listOfNotNull(lesson?.let { reportItem("Lesson", it.title(false), it.id, Res.string.report_title_lesson) }, infoItem(FeatureInfo.Lessons)))
                    }
                }
            } else {
                val mark = MenuItem(stringResource(if (ui.done) Res.string.lessons_mark_not_done else Res.string.lessons_mark_done), if (ui.done) "checkmark.circle.fill" else "checkmark.circle") { vm.mark(!ui.done) }
                val report = lesson?.let { reportItem("Lesson", it.title(false), it.id, Res.string.report_title_lesson) }
                val info = infoItem(FeatureInfo.Lessons)
                val finished = ui.stage == LessonStage.Finished
                val offered = finished && offersLesson(ui)
                val again = if (finished && !offered && !offersThirdStar(ui)) MenuItem(stringResource(Res.string.phrase_another_round), "arrow.clockwise") { start(true) } else null
                val read = if (finished && !offered) MenuItem(stringResource(Res.string.lesson_review), "book", onClick = reread) else null
                RoundBar(
                    title,
                    onClose = handleBack,
                    place = if (finished) null else RoundPlace.Question(ui.round.index + 1, ui.round.length),
                    menu = listOfNotNull(again, read, mark, report, info),
                )
            }
        },
    ) { padding ->
        if (lesson == null) return@PageScaffold StillReading(padding)
        // The Scaffold's padding already clears the navigation bar, which the questions' keyboard padding then leaves alone.
        val reading = ui.stage == LessonStage.Learn
        if (reading) FocusComesBack(kept)
        OverviewBox(Modifier.padding(padding).consumeWindowInsets(padding).then(if (reading) Modifier.keepsFocus(kept) else Modifier)) {
            when (ui.stage) {
                LessonStage.Learn -> key(rereads) {
                    LearnPage(
                        lesson, ui, french, beside, vm::speak, onStart = start, onResume = resume, onLearnWords = vm::learnWords,
                        marks = marks, onWord = vm.words::open, onWordChip = vm.words::openEntry, onOpenLink = onOpenLink,
                        onPlayConversation = vm::playConversation, onOpenNote = onOpenNote,
                    )
                }
                LessonStage.Practise -> TapWords(vm.words) {
                    PractisePage(ui, onAnswered = vm::answered, onOverruled = vm::overruled, onNext = { vm.next(ui.round.index) }, onSpeak = vm::speak)
                }
                LessonStage.Finished -> FinishedPage(
                    ui,
                    french,
                    onNext = { ui.next?.let { onOpenLesson(it.id) } },
                    onAgain = { start(true) },
                    onMissed = { leave { vm.practiseMissed() } },
                    onReview = reread,
                    onLearnWords = vm::learnWords,
                    onOpenLink = onOpenLink,
                    onSpeak = vm::speak,
                    onDone = onBack,
                )
            }
        }
    }
}

@Composable
private fun LearnPage(
    lesson: Lesson,
    ui: LessonUi,
    french: Boolean,
    beside: Boolean,
    onSpeak: (String) -> Unit,
    onStart: (Boolean) -> Unit,
    onResume: () -> Unit,
    onLearnWords: () -> Unit,
    marks: WordMarks?,
    onWord: (MarkWord) -> Unit,
    onWordChip: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onPlayConversation: () -> Unit,
    onOpenNote: (Any) -> Unit,
) {
    val cueList = androidx.compose.foundation.lazy.rememberLazyListState()
    val panel = overviewShown(beside)
    ArrowsScroll()
    Box {
        val columns = LocalPairedColumns.current
        val atTop = cueList.keyAtTop(columns)
        cueList.StaysAtTop(beside)
        val parts = lessonParts(lesson, ui, french, beside, columns)
        LazyScrollCueBox(state = cueList, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().overviewRoom(beside)) {
            val readable = Modifier.widthIn(max = ReadableWidth * readingScale())
            fun LazyListScope.examples(part: String, lines: List<LessonLine>) = lines.withIndex().chunked(columns).forEach { row ->
                item(key = row.rowKey(atTop) { "$part ${it.index}" }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(PairedGap)) {
                        row.forEach { (_, line) -> Box(Modifier.weight(1f).readWhole()) { Example(line, onSpeak, marks, onWord, ui.settings.lessonTranslations) } }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(), state = cueList,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Beside the overview, the goal and the way into the questions are there.
                if (!beside) item(key = "head") { LessonHead(lesson, ui, french) }
                item(key = "tip") {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large, border = panelOutline()) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(Res.string.lesson_tip), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
                            SelectableText { Text(quotesInFrench(fr(lesson.tip)), style = MaterialTheme.typography.bodyLarge, modifier = readable) }
                        }
                    }
                }
                item(key = "phrases") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SectionTitle(stringResource(Res.string.lesson_phrases))
                        Text(
                            stringResource(pointerWording(Res.string.lesson_tap_hint)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                examples("phrase", lesson.phrases)
                lesson.sections.forEachIndexed { i, section ->
                    item(key = "section $i") {
                        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionTitle(fr(section.title(french)))
                            SelectableText { Text(quotesInFrench(fr(section.text)), style = MaterialTheme.typography.bodyMedium, modifier = readable) }
                        }
                    }
                    examples("example $i", section.examples)
                }
                if (lesson.dialogue.isNotEmpty()) {
                    item(key = "dialogue") {
                        // The button sits under the title: side by side, a long label squeezes the title at large font sizes.
                        Column(Modifier.padding(top = 8.dp)) {
                            SectionTitle(stringResource(Res.string.lesson_dialogue))
                            val playing = ui.playingLine != null
                            // Its icon, and not its edge, stands under the title.
                            TextButton(onClick = onPlayConversation, modifier = Modifier.heightIn(min = 48.dp).offset(x = -8.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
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
                    item(key = "lines") {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, border = panelOutline()) {
                            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                lesson.dialogue.forEachIndexed { i, line ->
                                    val current = ui.playingLine == i
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            fr(line.speaker),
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
                // The words come later than the lesson. What is under them waits, so that no button moves under a finger.
                if (!ui.wordsRead) {
                    item(key = "reading") { ComingBar(Modifier.padding(vertical = Spacing.l)) }
                    return@LazyColumn
                }
                if (ui.words.isNotEmpty()) {
                    item(key = "words") {
                        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle(stringResource(Res.string.lesson_words))
                            val known = ui.words.count { it.known }
                            // The overview has it beside its bar. With every word known, the last line says so.
                            if (known in 1..<ui.words.size && !panel) {
                                Text(
                                    pluralStringResource(Res.plurals.lessons_known_words, known, known, ui.words.size),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            val studied = stringResource(Res.string.lesson_word_studied)
                            ChipRows {
                                ui.words.forEach { w ->
                                    AssistChip(
                                        onClick = { onWordChip(w.id) },
                                        modifier = Modifier.chipHeight(over = 6.dp),
                                        label = { Text(saidInFrench(fr(w.term)), modifier = Modifier.padding(vertical = 6.dp)) },
                                        leadingIcon = if (w.started) {
                                            {
                                                // The tick alone says nothing to a screen reader.
                                                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize).readAs(studied))
                                            }
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }
                            if (ui.words.any { it.started } && ui.words.any { !it.started }) Text(stringResource(Res.string.lesson_words_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            WordsButton(ui, onLearnWords)
                        }
                    }
                }
                if (lesson.exercises.isNotEmpty()) {
                    item(key = "start") {
                        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            val count = lesson.exercises.size
                            val anew = pluralStringResource(Res.plurals.lesson_start, count, count)
                            Button(
                                onClick = { if (ui.waits) onResume() else onStart(false) },
                                shapes = pressShapes(),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).keepsScrollArrowOff(),
                            ) {
                                Text(if (ui.waits) stringResource(Res.string.lesson_resume, ui.round.index + 1) else anew, textAlign = TextAlign.Center)
                            }
                            if (ui.record != null || ui.waits) {
                                OutlinedButton(
                                    onClick = { onStart(ui.record != null) },
                                    shapes = pressShapes(),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).keepsScrollArrowOff(),
                                ) {
                                    Text(if (ui.record != null) stringResource(Res.string.lesson_more) else anew, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
                if (ui.point != null || ui.before.isNotEmpty() || (ui.done && hasLinks(ui))) {
                    item(key = "links") {
                        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            RelatedLinks(stringResource(Res.string.grammar_title), listOfNotNull(ui.point?.let { AppLink(LinkKind.Grammar, it.id, it.title(french)) }), onOpenLink)
                            RelatedLinks(stringResource(Res.string.grammar_builds_on), ui.before.map { AppLink(LinkKind.Lesson, it.id, it.title(french)) }, onOpenLink)
                            if (ui.done) LessonLinks(ui, french, onOpenLink)
                        }
                    }
                }
                item(key = "notes") { NotesOnPage(NotePage(NoteLinkKind.Lesson, lesson.id), onOpenNote, Modifier.padding(top = 8.dp)) }
            }
        }
        Overview(beside) { LessonOverview(lesson, ui, french, parts, cueList, onStart, onResume, onLearnWords) }
    }
}

private const val FEW_LINKS = 2

private fun hasLinks(ui: LessonUi): Boolean =
    ui.situations.isNotEmpty() || ui.mistakes.isNotEmpty() || ui.readings.isNotEmpty() || (ui.lesson != null && (ui.lesson.practice != Practice() || ui.lesson.families.isNotEmpty()))

/**
 * Where else the lesson leads: what goes with it to read, and the trainers for its grammar and words, but
 * [without] the one its own button opens. Someone at their first lessons gets a [few], or the page is all choices.
 */
@Composable
private fun LessonLinks(ui: LessonUi, french: Boolean, onOpenLink: (AppLink) -> Unit, modifier: Modifier = Modifier, without: AppLink? = null, few: Boolean = false) {
    val all = ui.situations.map { AppLink(LinkKind.Situation, it.id, it.title(french)) } +
        ui.mistakes.map { AppLink(LinkKind.Mistake, it.id, it.title, asWritten = it.verbatim) } +
        ui.readings.map { AppLink(LinkKind.Reading, it.id, it.title) } +
        familyLinks(ui.lesson?.families.orEmpty()) +
        ui.topics.map { AppLink(LinkKind.Topic, it.id, it.title(french)) }
    val further = if (few) all.take(FEW_LINKS) else all
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        RelatedLinks(stringResource(Res.string.links_go_further), further, onOpenLink)
        ui.lesson?.practice?.takeIf { it != Practice() && (!few || further.isEmpty()) }?.let {
            val links = practiceLinks(it).filterNot { link -> link.kind == without?.kind && link.id == without.id }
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
        ui.point?.beside(lesson.id, french)?.let { GrammarTag(it, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer) }
        if (ui.record != null && ui.settings.lessonRewards) Stars(ui.record.stars)
    }
}

/** A titled part of the lesson's page and the place of its title in the page's list. */
private class LessonPart(val title: String, val item: Int)

/** The parts of [LearnPage] in order; it must count the items the way the page lays them out. */
@Composable
private fun lessonParts(lesson: Lesson, ui: LessonUi, french: Boolean, beside: Boolean, columns: Int): List<LessonPart> {
    fun rows(lines: List<LessonLine>) = (lines.size + columns - 1) / columns
    val parts = mutableListOf<LessonPart>()
    var item = if (beside) 0 else 1
    parts += LessonPart(stringResource(Res.string.lesson_tip), item)
    item += 1
    parts += LessonPart(stringResource(Res.string.lesson_phrases), item)
    item += 1 + rows(lesson.phrases)
    lesson.sections.forEach { section ->
        parts += LessonPart(fr(section.title(french)), item)
        item += 1 + rows(section.examples)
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
    onResume: () -> Unit,
    onLearnWords: () -> Unit,
) {
    OverviewGroup {
        LessonHead(lesson, ui, french)
        if (lesson.exercises.isNotEmpty()) {
            val count = lesson.exercises.size
            Button(onClick = { if (ui.waits) onResume() else onStart(false) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (ui.waits) stringResource(Res.string.lesson_resume, ui.round.index + 1) else pluralStringResource(Res.plurals.lesson_start, count, count), textAlign = TextAlign.Center)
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
            SelectableText(copy = fr(line.fr)) { MarkedText(fr(line.fr), marks, ExampleStyle.copy(fontFamily = LocalCardFont.current), onWord) }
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
                Text(quotesInFrench(fr(it)), style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Tip(stringResource(Res.string.action_listen)) {
            IconButton(onClick = { onSpeak(line.fr) }, modifier = Modifier.pastEnd(Spacing.m)) {
                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(Res.string.action_listen))
            }
        }
    }
}

/** Whether the end page has buttons for the lesson itself, another round and its page. Its menu has them otherwise. */
private fun offersLesson(ui: LessonUi): Boolean =
    ui.result.stars < Lessons.DONE_STARS || ui.next == null && ui.lesson?.practice?.hasTrainer != true

/** Whether nothing is left to go over in a lesson done without its third star, which another round can still earn. */
private fun offersThirdStar(ui: LessonUi): Boolean = ui.round.missed.isEmpty() && ui.result.stars < 3

/**
 * How the round went, the sentences missed with the reason for each, what joined the learner's cards,
 * where else the lesson leads, and what to do next. While the lesson isn't done, that is what was missed
 * and then another round. Once it is, it is practice of the same point, or the lesson to do next.
 */
@Composable
private fun FinishedPage(
    ui: LessonUi,
    french: Boolean,
    onNext: () -> Unit,
    onAgain: () -> Unit,
    onMissed: () -> Unit,
    onReview: () -> Unit,
    onLearnWords: () -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onSpeak: (String) -> Unit,
    onDone: () -> Unit,
) {
    val score = ui.score
    // Stars and points are for the lesson's own rounds.
    val rewards = ui.settings.lessonRewards && ui.whole == null
    val passed = ui.result.stars >= Lessons.DONE_STARS
    val perfect = score.correct >= score.total
    val next = ui.next
    val step = ui.lesson?.practice?.takeIf { passed }?.let { practiceStep(it) }
    val points = "+" + pluralStringResource(Res.plurals.lessons_points, ui.earned, grouped(ui.earned))
    val said = listOfNotNull(
        stringResource(
            when {
                ui.whole != null -> if (perfect) Res.string.phrase_results_all_right else Res.string.round_first_try
                perfect -> Res.string.lesson_finished_perfect
                passed -> Res.string.lesson_finished
                ui.done -> Res.string.lesson_done_before
                else -> Res.string.lesson_not_done_yet
            },
        ),
        if (ui.whole != null && !passed && !ui.done) stringResource(Res.string.lesson_not_done_whole) else null,
        if (rewards) listOfNotNull(points.takeIf { ui.earned > 0 }, if (ui.newBest) stringResource(Res.string.lesson_new_best) else null).joinToString(" · ").ifEmpty { null } else null,
    )
    Box(Modifier.fillMaxSize()) {
        EndPage(
            foot = {
                val missed = stringResource(Res.string.phrase_practise_missed)
                val done = stringResource(Res.string.action_done) to onDone
                val again = stringResource(Res.string.phrase_another_round) to onAgain
                val nextLesson = stringResource(Res.string.lesson_next_short) to onNext
                val read = stringResource(Res.string.lesson_review) to onReview
                val over = if (!perfect) missed to onMissed else if (offersThirdStar(ui)) again else null
                when {
                    !passed || (step == null && next == null) -> if (perfect) {
                        EndButton(stringResource(Res.string.lesson_more), onAgain)
                        EndLinks(read, done)
                    } else {
                        EndButton(missed, onMissed)
                        EndLinks(again, read)
                    }
                    step != null -> {
                        EndButton(stringResource(Res.string.conj_start)) { onOpenLink(step) }
                        // Three are too many for a phone, and the cross closes the page too.
                        EndLinks(*listOfNotNull(over, nextLesson.takeIf { next != null }, done).take(2).toTypedArray())
                    }
                    else -> {
                        EndButton(stringResource(Res.string.lesson_start_next), onNext)
                        EndLinks(*listOfNotNull(over, done).toTypedArray())
                    }
                }
            },
        ) {
            EndScore(score.correct, score.total, said.joinToString("\n")) {
                if (rewards) {
                    val animate = LocalAnimations.current
                    var popped by rememberSaveable(ui.roundId) { mutableStateOf(false) }
                    val pop = remember(ui.roundId) { Animatable(if (animate && !popped) 0.4f else 1f) }
                    val bounce = animSpring<Float>(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)
                    LaunchedEffect(ui.roundId) {
                        popped = true
                        if (pop.value != 1f) pop.animateTo(1f, bounce)
                    }
                    Stars(
                        score.stars,
                        size = 32.dp,
                        modifier = Modifier.graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        },
                    )
                }
            }
            val page = ui.lesson?.let { NotePage(NoteLinkKind.Lesson, it.id) }
            MissedSentences(ui.round.missed.map { missedSentence(ui.exercises[it], ui.given[it], putRight = it in ui.round.putRight, page) }, onSpeak)
            if (ui.joined.isNotEmpty() && perfect) Joined(ui.joined, page, onSpeak)
            if (ui.words.isNotEmpty()) LessonWords(ui, onLearnWords)
            if (ui.joined.isNotEmpty() && !perfect) {
                EndLine(pluralStringResource(Res.plurals.lesson_joined, ui.joined.size, ui.joined.size), pluralStringResource(Res.plurals.lesson_joined_line, ui.joined.size))
            }
            if (step != null) {
                NextForYou(stepLine(step), step.label, stringResource(if (step.kind == LinkKind.Conjugation) Res.string.lesson_step_verbs else Res.string.lesson_step_more))
            } else if (passed && next != null) {
                val point = ui.nextPoint?.name(french)?.replaceFirstChar(Char::lowercase)
                NextForYou(detailLine(stringResource(Res.string.lesson_kind), next.level.name, point?.let { fr(it) }), fr(next.title(french)), fr(next.goal(french)))
            }
            if (hasLinks(ui)) LessonLinks(ui, french, onOpenLink, Modifier.padding(top = Spacing.m), step, few = ui.beginning)
        }
        if (rewards && ui.settings.celebrations) Confetti(trigger = ui.roundId, modifier = Modifier.fillMaxSize())
    }
}

/** « Conjugation · 10 questions »: the trainer a lesson leads to, and how much it asks. */
@Composable
private fun stepLine(step: AppLink): String {
    val container = appContainer()
    val name = step.kind.routine?.activity?.title?.let { stringResource(it) } ?: return ""
    if (step.kind != LinkKind.Conjugation) return name
    val choices by container.conjugationSetup.choices.collectAsStateWithLifecycle()
    val totals by container.activityProgress.totals.collectAsStateWithLifecycle()
    val length = choices.lengthFor(container.conjugationSetup.isTouched || totals.conjugationRight > 0)
    return detailLine(name, if (length == ConjugationChoices.KEEP_GOING) null else pluralStringResource(Res.plurals.phrase_round_size, length, length))
}

/** How many of the sentences that joined the cards show until the learner asks for the rest. */
private const val JOINED_SHOWN = 2

/** The [sentences] that just joined the learner's cards, on one yellow panel. */
@Composable
private fun Joined(sentences: List<LessonLine>, page: NotePage?, onSpeak: (String) -> Unit) {
    EndHeading(pluralStringResource(Res.plurals.lesson_joined, sentences.size, sentences.size), pluralStringResource(Res.plurals.lesson_joined_line, sentences.size))
    var all by rememberSaveable { mutableStateOf(false) }
    val shown = if (all) sentences else sentences.take(shownAtFirst(sentences.size, JOINED_SHOWN))
    val listen = stringResource(Res.string.action_listen)
    NotePanel(french = {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            shown.forEach { line ->
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        FrenchText(fr(line.fr), LocalTextStyle.current, answered = true)
                        Text(en(line.en), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Tip(listen) {
                        // In line with the speakers of the other panels.
                        IconButton(onClick = { onSpeak(line.fr) }, modifier = Modifier.offset(x = Spacing.m)) {
                            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = listen, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (page != null) Box(Modifier.offset(x = Spacing.m)) { PinButton(line.fr, en(line.en), page) }
                }
            }
        }
    })
    if (shown.size < sentences.size) {
        TextButton(onClick = { all = true }, contentPadding = PaddingValues(horizontal = Spacing.xs), modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.lesson_joined_all, sentences.size))
        }
    }
}

/** How many of the lesson's words are in the learner's cards, with a button for the others. */
@Composable
private fun LessonWords(ui: LessonUi, onLearnWords: () -> Unit) {
    val fresh = ui.newWords.size
    val total = ui.words.size
    EndLine(
        pluralStringResource(Res.plurals.lesson_end_words, total, total),
        when {
            ui.wordsAdded -> stringResource(Res.string.lesson_words_added)
            fresh == 0 -> stringResource(Res.string.lesson_end_words_all)
            fresh == total -> stringResource(Res.string.lesson_end_words_none)
            else -> pluralStringResource(Res.plurals.lesson_end_words_in, total - fresh, total - fresh)
        },
    ) {
        if (fresh > 0) {
            FilledTonalButton(onClick = onLearnWords, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.lesson_end_words_add, fresh), textAlign = TextAlign.Center)
            }
        }
    }
}

/** A missed exercise's finished sentence, with the reason for the answer or, without one, its meaning. */
@Composable
internal fun missedSentence(exercise: Exercise, given: String?, putRight: Boolean, page: NotePage?, onRule: (() -> Unit)? = null): MissedSentence = MissedSentence(
    french = if (exercise.type == ExerciseType.Gap) filledIn(exercise.fr.orEmpty(), Lessons.GAP, exercise.answer) else AnnotatedString(fr(exercise.sentence), answerStyle()),
    spoken = exercise.sentence,
    reason = exercise.why?.let { fr(it) } ?: en(exercise.en),
    answered = given?.let { fr(it) },
    putRight = putRight,
    page = page,
    onRule = onRule,
    replyTo = exercise.line?.let { fr(it) },
)
