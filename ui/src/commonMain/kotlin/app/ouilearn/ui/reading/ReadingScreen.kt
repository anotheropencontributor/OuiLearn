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

package app.ouilearn.ui.reading

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.answer.Choices
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.reading.ReadingLicence
import app.ouilearn.core.reading.ReadingPage
import app.ouilearn.core.reading.ReadingQuestion
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.text.MarkWord
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.NotePage
import app.ouilearn.data.OwnTexts
import app.ouilearn.data.ReadingPosition
import app.ouilearn.data.ReadingPositions
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.isOwnText
import app.ouilearn.ui.components.AnswerChoice
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.AppShortcuts
import app.ouilearn.ui.components.ArrowsScroll
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.ChangingContent
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.HalfPanel
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.collectOnceInPlace
import app.ouilearn.ui.components.lowWindow
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalFold
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.MarkedText
import app.ouilearn.ui.components.MenuItem
import app.ouilearn.ui.components.MoreButton
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.OverviewBox
import app.ouilearn.ui.components.OverviewButton
import app.ouilearn.ui.components.OverviewFrame
import app.ouilearn.ui.components.OverviewGroup
import app.ouilearn.ui.components.OverviewPanel
import app.ouilearn.ui.components.OverviewPlace
import app.ouilearn.ui.components.OverviewProgress
import app.ouilearn.ui.components.OverviewSection
import app.ouilearn.ui.components.PageMove
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.SelectableText
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.TabBarScroll
import app.ouilearn.ui.components.TabScrollRoom
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.VerdictTitle
import app.ouilearn.ui.components.WordAndMeaning
import app.ouilearn.ui.components.WordMarks
import app.ouilearn.ui.components.WordPanel
import app.ouilearn.ui.components.WordSheetHost
import app.ouilearn.ui.components.coversWords
import app.ouilearn.ui.components.WordTools
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.belowFold
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.components.overviewRoom
import app.ouilearn.ui.components.overviewShown
import app.ouilearn.ui.components.pageMove
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pastEnd
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.rememberArrival
import app.ouilearn.ui.components.rememberFoldLine
import app.ouilearn.ui.components.roomToEnd
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.sideStep
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.components.verdictContainer
import app.ouilearn.ui.components.verdictInk
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.grammar.title
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.NotesOnPage
import app.ouilearn.ui.notes.WriteNoteButton
import app.ouilearn.ui.notes.writeNoteItem
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.hasHardwareKeyboard
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.platform.rememberIsRecreated
import app.ouilearn.ui.platform.screenReaderOn
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.culture_title
import app.ouilearn.ui.res.lesson_next
import app.ouilearn.ui.res.links_go_further
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.own_change
import app.ouilearn.ui.res.own_delete
import app.ouilearn.ui.res.own_deleted
import app.ouilearn.ui.res.own_share
import app.ouilearn.ui.res.own_source
import app.ouilearn.ui.res.reading_about
import app.ouilearn.ui.res.reading_byline_original
import app.ouilearn.ui.res.reading_byline_retold
import app.ouilearn.ui.res.reading_byline_written
import app.ouilearn.ui.res.reading_contents
import app.ouilearn.ui.res.reading_dash_hint
import app.ouilearn.ui.res.reading_edition
import app.ouilearn.ui.res.reading_glossary
import app.ouilearn.ui.res.reading_long_meta
import app.ouilearn.ui.res.reading_mark_read
import app.ouilearn.ui.res.reading_mark_unread
import app.ouilearn.ui.res.reading_page_numbered
import app.ouilearn.ui.res.reading_page_of
import app.ouilearn.ui.res.reading_progress
import app.ouilearn.ui.res.reading_questions
import app.ouilearn.ui.res.reading_questions_help
import app.ouilearn.ui.res.reading_read
import app.ouilearn.ui.res.reading_show_english
import app.ouilearn.ui.res.reading_source_law
import app.ouilearn.ui.res.reading_source_open
import app.ouilearn.ui.res.reading_source_original
import app.ouilearn.ui.res.reading_source_retold
import app.ouilearn.ui.res.reading_source_written
import app.ouilearn.ui.res.reading_tap_hint
import app.ouilearn.ui.res.report_title_text
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.theme.screenSpring
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** A comprehension question: pick an answer, then see which was right and the line that says so. */
@Composable
private fun QuestionCard(q: ReadingQuestion, key: String, english: Boolean, keys: Boolean, onAnswered: () -> Unit) {
    var picked by rememberSaveable(key) { mutableStateOf<String?>(null) }
    val choices = remember(key) { Choices.order(q.choices, key) }
    val colors = MaterialTheme.colorScheme
    fun pick(choice: String) {
        if (picked != null) return
        picked = choice
        onAnswered()
    }
    val active = keys && picked == null
    AnswerKeys(count = choices.size, choosing = true, onChoose = { pick(choices[it]) }, onNext = null, enabled = active)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(saidInFrench(fr(q.question)), style = MaterialTheme.typography.bodyLarge.copy(fontFamily = LocalCardFont.current))
        if (english) Text(en(q.questionEn), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        choices.forEachIndexed { index, choice ->
            AnswerChoice(
                fr(choice), index,
                answered = picked != null,
                right = picked != null && choice == q.answer,
                wrong = picked != null && choice != q.answer && choice == picked,
                keys = active,
            ) { pick(choice) }
        }
        picked?.let { answer ->
            val good = answer == q.answer
            Surface(
                color = verdictContainer(good),
                contentColor = verdictInk(good),
                shape = MaterialTheme.shapes.medium,
                border = panelOutline(),
                modifier = Modifier.fillMaxWidth().entrance(rememberArrival(), rise = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    VerdictTitle(good, stringResource(if (good) Res.string.mistakes_correct else Res.string.mistakes_incorrect))
                    Text(fr(q.why), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

data class ReadingUi(
    val text: ReadingText? = null,
    val lessons: List<Lesson> = emptyList(),
    /** Points of grammar the text shows at work, the closest to its level first. */
    val points: List<GrammarPoint> = emptyList(),
    val topics: List<Topic> = emptyList(),
    /** The texts at this one's level, in the library's order, to offer the next one at the end. */
    val levelTexts: List<ReadingText> = emptyList(),
    /** A text of the learner's own was deleted while it was open. */
    val gone: Boolean = false,
)

/** How many points of grammar the end of a text leads to. */
private const val MOST_POINTS = 3

class ReadingViewModel(
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val settingsRepo: SettingsRepository,
    speaker: Speaker,
    private val study: StudyRepository,
    private val ownTexts: OwnTexts,
    id: String,
) : ViewModel() {
    private val _state = MutableStateFlow(ReadingUi())
    val state: StateFlow<ReadingUi> = _state.asStateFlow()
    val words = WordTools(deck, deckReady, settingsRepo, speaker, study, viewModelScope)
    val listening = Listening(speaker, settingsRepo, viewModelScope)

    init {
        if (isOwnText(id)) viewModelScope.launch {
            // It can be changed, or deleted, while its page waits behind another.
            ownTexts.observe().map { texts -> texts.firstOrNull { it.id == id } }.distinctUntilChanged().collect { text ->
                if (text != null) {
                    val french = text.paragraphs.map { it.fr }
                    // The voice would go on with the old words.
                    val before = _state.value.text
                    if (before != null && before.paragraphs.map { it.fr } != french) listening.close()
                    words.setText(emptyList(), french)
                }
                _state.update { it.copy(text = text ?: it.text, gone = text == null) }
            }
        } else viewModelScope.launch {
            val text = content.reading().texts.firstOrNull { it.id == id } ?: return@launch
            words.setText(text.glossary, text.paragraphs.flatMap { listOfNotNull(it.fr, it.footnote) })
            val lessons = content.lessons().lessons.filter { it.id in text.lessons }
            val levelTexts = content.reading().texts.filter { it.level == text.level }
            _state.update { it.copy(text = text, lessons = lessons, levelTexts = levelTexts) }
            // Only the end of the text shows them, so the text doesn't wait.
            val points = content.grammarPoints().points.filter { point -> point.texts.any { it.id == id } }
                .sortedBy { abs(it.level.ordinal - text.level.ordinal) }.take(MOST_POINTS)
            _state.update { it.copy(points = points) }
            deckReady.first { it }
            val topics = content.topics().filter { it.id in text.topics }
            _state.update { it.copy(topics = topics) }
        }
    }

    // A text being listened to stops with viewModelScope. The next text may be playing by now, as this
    // page goes only once the other has slid in.
    override fun onCleared() = words.hush()
}

@Composable
fun ReadingScreen(
    id: String,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onMakeOwn: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onOpenReading: (String) -> Unit = {},
    paragraph: Int? = null,
    listen: Boolean = false,
    onOpenNote: (Any) -> Unit = {},
    onChange: () -> Unit = {},
    onShare: () -> Unit = {},
) {
    OverviewFrame(textWidth = READER_WIDTH) { beside ->
        ReadingPage(id, paragraph, listen, beside, onBack, onOpenEntry, onMakeOwn, onOpenLink, onOpenReading, onOpenNote, onChange, onShare)
    }
}

/** The text, with its overview [beside] it on a page wide enough, where the text column leaves out what the overview shows. */
@Composable
private fun ReadingPage(
    id: String,
    paragraph: Int?,
    listen: Boolean,
    roomBeside: Boolean,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onMakeOwn: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onOpenReading: (String) -> Unit,
    onOpenNote: (Any) -> Unit,
    onChange: () -> Unit,
    onShare: () -> Unit,
) {
    val container = app.ouilearn.ui.components.appContainer()
    val totals by container.activityProgress.totals.collectAsStateWithLifecycle()
    val read = id in totals.readingsDone
    val positions = container.readingPositions
    // Once marked not read here, reaching the end again doesn't mark it back.
    var unmarkedHere by rememberSaveable(id) { mutableStateOf(false) }
    fun markRead(done: Boolean) {
        if (!done) unmarkedHere = true
        if (done) positions.forget(id)
        container.activityProgress.markReading(id, done)
    }
    val vm = appViewModel(key = "reading-$id") { ReadingViewModel(it.content, it.deck, it.deckReady, it.settings, it.speaker, it.study, it.texts, id) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val marks by vm.words.marks.collectOnceInPlace()
    val sheet by vm.words.sheet.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val heard by vm.listening.state.collectAsStateWithLifecycle()
    app.ouilearn.ui.platform.KeepScreenOn(settings?.keepScreenOn == true || heard?.playing == true)
    val textSpeed = settings?.textSpeed ?: 1f
    // It can also change on this page's (i), which stays within reach on a wide window.
    LaunchedEffect(textSpeed) { vm.listening.followSpeed() }
    // Opened to be listened to, it starts to play once the text is there.
    var toPlay by rememberSaveable(id) { mutableStateOf(listen) }
    // Neither the end in view nor the first paragraph on screen counts while the voice is what is followed.
    // It no longer is once the learner scrolls on while it is paused, with the words there to tap.
    var readsAlone by remember(id) { mutableStateOf(false) }
    val following = heard?.quiet == false && !readsAlone || toPlay
    // The page's own title has scrolled away.
    var titleGone by remember(id) { mutableStateOf(false) }
    var english by rememberSaveable { mutableStateOf(false) }
    // New on each visit, so the answers to Did you understand? aren't in the same places every time.
    val visit by rememberSaveable(id) { mutableStateOf(Random.nextInt()) }
    var answeredQuestions by rememberSaveable(id, visit) { mutableStateOf("") }
    val french = frenchUi()
    val points = ui.points.map { AppLink(LinkKind.Grammar, it.id, it.title(french)) }
    val culture = if (ui.text?.culture == null) emptyList() else listOf(AppLink(LinkKind.Culture, "", stringResource(Res.string.culture_title), asWritten = true))
    // Opened at a sentence, a text is only looked at: it keeps the place the learner was reading at
    // and isn't marked read, until they turn a page, or read on from its start with no place kept.
    var reading by rememberSaveable(id) { mutableStateOf(paragraph == null) }
    // Where the learner stopped last time, read once as the text opens.
    val saved = remember(id) { positions.of(id) }
    var page by rememberSaveable(id) { mutableStateOf(saved?.page ?: 0) }
    var restore by remember(id) { mutableStateOf(saved) }
    // The page Page Up turns back to, to open at its end.
    var openAtEnd by remember(id) { mutableStateOf<Int?>(null) }

    // Read to its end on this visit, a text is finished, also when the learner looks back up its last
    // page. Turning to another page or listening again reads on.
    var finished by rememberSaveable(id) { mutableStateOf(false) }
    // A text read before keeps a place again once the learner turns a page or listens, not for a look at it.
    var readAgain by rememberSaveable(id) { mutableStateOf(false) }
    // The place this page kept last. The same text can be open in Learn and from Today, so the page may
    // come back into view after the learner has read on in the other.
    var kept by rememberSaveable(id) { mutableStateOf("") }
    fun keepPlace(at: ReadingPosition) {
        if (!reading || finished || !readAgain && id in container.activityProgress.totals.value.readingsDone) return
        val here = "${at.page}:${at.paragraph}"
        if (here == kept && positions.readOnSince(id, at)) return
        kept = here
        positions.save(id, at, beside = paragraph != null)
    }
    // The place on the open page to go on from, after the learner has read on in the other.
    var readOn by remember(id) { mutableStateOf<ReadingPosition?>(null) }

    // How many of the text's paragraphs have come into view, for the overview's bar.
    var reached by remember(id) { mutableStateOf(0) }

    var toQuestions by remember(id) { mutableStateOf(false) }
    LaunchedEffect(vm) {
        vm.listening.finished.collect {
            finished = true
            positions.forget(id)
            if (container.settings.current().autoMarkReadings && !unmarkedHere) container.activityProgress.markReading(id, true)
            container.activityProgress.countReading(id, culture = vm.state.value.text?.culture != null)
            toQuestions = true
        }
    }
    val turning = rememberIsRecreated()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (!turning()) vm.listening.pause() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        val left = ReadingPositions.parse(kept)
        val now = positions.of(id)
        if (left != null && now != null && positions.readOnSince(id, left) && heard == null) {
            readOn = now
            restore = now.takeIf { it.page != page }
            page = now.page
        }
    }
    BackHandler(enabled = heard != null) { vm.listening.close() }
    // A text deleted from another window, or by a backup that was restored, closes its page.
    LaunchedEffect(ui.gone) { if (ui.gone) onBack() }

    // On a device that stands half open, a word and the voice's controls have the half that isn't read: under
    // the text, or on the right page of a book in place of the overview.
    val fold = LocalFold.current?.takeIf { it.across || roomBeside }
    val under = fold?.across == true
    val book = fold != null && !under
    // There the English stands on the right page, each paragraph facing its French, and the overview gives way to it.
    val facing = book && english && ui.text?.own?.hasEnglish != false
    val beside = roomBeside && !facing
    // One of the two at a time, and the word over the voice. It keeps what it said while it goes.
    var lastHeard by remember { mutableStateOf(heard) }
    var lastWord by remember { mutableStateOf(sheet) }
    heard?.let { lastHeard = it }
    if (sheet != null || heard != null) lastWord = sheet
    val openGrammar: (String) -> Unit = { onOpenLink(AppLink(LinkKind.GrammarWord, it, it)) }
    BackHandler(enabled = fold != null && sheet != null) { vm.words.close() }
    WordSheetHost(vm.words, sheet, onOpenEntry = onOpenEntry, onMakeOwn = onMakeOwn, onOpenGrammar = openGrammar, inPanel = fold != null)
    ComeInWith(ready = ui.text != null)
    ArrowsScroll()
    PageScaffold(
        topBar = {
            BackBar(if (heard?.quiet == false && !beside && titleGone) ui.text?.let { fr(it.title) }.orEmpty() else "", onBack) {
                val own = ui.text?.own
                // The ID says whose it is before the text is read, so its bar has the right buttons from the start.
                val mine = isOwnText(id)
                // Beside the title of a text being read aloud there is no room for it.
                if ((!mine && heard?.quiet != false) || beside) WriteNoteButton(NotePage(NoteLinkKind.Reading, id))
                OverviewButton()
                val englishLabel = stringResource(Res.string.reading_show_english)
                // A text of the learner's own often has no English to show.
                if (!mine || own?.hasEnglish == true) BarButton(englishLabel, "translate", onClick = { english = !english }, on = english) {
                    Tip(englishLabel) {
                        IconToggleButton(checked = english, onCheckedChange = { english = it }) {
                            Icon(Icons.Outlined.Translate, contentDescription = englishLabel)
                        }
                    }
                }
                // Beside the title there is room for one button, the one that helps to follow the voice.
                if (mine && (heard?.quiet != false || beside)) OwnButtons(id, read, beside, ::markRead, onChange, onShare)
                else if (heard?.quiet != false || beside) {
                    val readLabel = stringResource(Res.string.reading_read)
                    BarButton(readLabel, if (read) "checkmark.circle.fill" else "checkmark.circle", onClick = { markRead(!read) }, on = read) {
                        Tip(readLabel) {
                            IconToggleButton(checked = read, onCheckedChange = { markRead(it) }) {
                                Icon(
                                    if (read) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                    contentDescription = readLabel,
                                    tint = if (read) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                                )
                            }
                        }
                    }
                    ReportButton("Reading", ui.text?.title, id, Res.string.report_title_text)
                    InfoButton(FeatureInfo.Reading)
                }
            }
        },
    ) { padding ->
        val text = ui.text ?: return@PageScaffold if (ui.gone) Unit else StillReading(padding)
        val pages = text.pages
        var placed by rememberSaveable(id) { mutableStateOf(paragraph == null) }
        if (!placed && paragraph != null) {
            placed = true
            page = pages.indexOfLast { it.firstParagraph <= paragraph }.coerceAtLeast(0)
            restore = ReadingPosition(page, (paragraph - pages[page].firstParagraph).coerceAtLeast(0))
        }
        val shownPage = page.coerceIn(0, pages.lastIndex)
        val paged = pages.size > 1
        fun turnTo(to: Int, atEnd: Boolean = false) {
            if (to !in pages.indices || to == shownPage) return
            // The voice goes along to the page the learner turns to, and brings it up itself.
            if (heard != null) return vm.listening.moveTo(pages[to].firstParagraph)
            restore = null
            openAtEnd = if (atEnd) to else null
            page = to
            reading = true
            readAgain = true
            finished = false
            kept = ""
            keepPlace(ReadingPosition(to))
        }
        // The list of the page in view, for Page Down and Page Up.
        val pageLists = remember(id) { mutableMapOf<Int, LazyListState>() }
        fun play(from: Int, single: Boolean = false) = vm.listening.start(text.paragraphs.map { it.fr }, from, single)
        // A single paragraph is only a look at the text. Listening on from it is reading, and so is going on after a pause.
        val readsOn = heard?.let { it.playing && !it.single } == true
        LaunchedEffect(readsOn) {
            if (!readsOn) return@LaunchedEffect
            reading = true
            readAgain = true
            finished = false
            kept = ""
        }
        LaunchedEffect(id) {
            if (toPlay) play(saved?.let { pages.getOrNull(it.page)?.firstParagraph?.plus(it.paragraph) } ?: 0)
            toPlay = false
        }
        // Where the voice is, is the place kept, and the page it is on is the one shown.
        LaunchedEffect(heard?.at, readsOn) {
            val at = heard?.takeIf { !it.quiet }?.at ?: return@LaunchedEffect
            val on = pages.indexOfLast { it.firstParagraph <= at }
            val here = ReadingPosition(on, at - pages[on].firstParagraph)
            if (on != page) {
                restore = here
                openAtEnd = null
                page = on
            }
            keepPlace(here)
        }
        val pageKeys = LocalPageKeys.current
        KeyHandler(enabled = paged) { event ->
            when (AppShortcuts.match(event, PAGE_KEYS)) {
                ShortcutAction.NextPage -> (shownPage < pages.lastIndex).also { if (it) turnTo(shownPage + 1) }
                ShortcutAction.PreviousPage -> (shownPage > 0).also { if (it) turnTo(shownPage - 1) }
                // Page Down and Page Up read on through a page taller than the window first, and
                // turn the page from its end or its top. The next page opens at its top and the one
                // before at its end, so the text reads on without a jump.
                // Once the overview is clicked, the keys scroll that instead.
                else -> when (pageMove(event).takeUnless { pageKeys?.pickedOther(pageLists[shownPage]) == true }) {
                    PageMove.Down -> (pageLists[shownPage]?.canScrollForward == false && shownPage < pages.lastIndex).also { if (it) turnTo(shownPage + 1) }
                    PageMove.Up -> (pageLists[shownPage]?.canScrollBackward == false && shownPage > 0).also { if (it) turnTo(shownPage - 1, atEnd = true) }
                    else -> false
                }
            }
        }
        // With the overview set aside, the page controls and the glossary are back where a narrow page has them.
        val panel = overviewShown(beside)
        // A phone on its side keeps the text more than the controls.
        val lowWindow = lowWindow()
        val hideControls = paged && !panel && (settings?.hideTabsOnScroll ?: true) && !screenReaderOn() && !hasHardwareKeyboard()
        val density = androidx.compose.ui.platform.LocalDensity.current
        // As the phone's tabs do: a page with little left keeps its controls, and they come back as
        // the page's end, the room it keeps for them, comes into view.
        val controlsRoom = remember { TabScrollRoom() }
        val controlsScroll = remember(density) {
            with(density) {
                TabBarScroll(
                    hideAfter = 48.dp.toPx(),
                    showAfter = 16.dp.toPx(),
                    hideRoom = 240.dp.toPx(),
                    endRoom = (32.dp + PAGE_BAR_ROOM).toPx(),
                    room = controlsRoom,
                )
            }
        }
        androidx.compose.runtime.LaunchedEffect(shownPage, hideControls) { controlsScroll.show() }
        val animate = LocalAnimations.current
        val speed = LocalAnimationSpeed.current
        /** Listens from the first paragraph whose start is on screen, or from the page's own first. */
        fun listenHere() {
            val list = pageLists[shownPage]
            val shown = list?.layoutInfo?.visibleItemsInfo.orEmpty().filter { (it.key as? String)?.startsWith("p-") == true }
            val first = (shown.firstOrNull { it.offset >= 0 } ?: shown.firstOrNull())?.takeIf { list?.canScrollBackward == true }
            play(first?.let { (it.key as String).removePrefix("p-").toInt() } ?: pages[shownPage].firstParagraph)
        }
        KeyHandler { event ->
            (AppShortcuts.match(event, LISTEN_KEY) != null).also { pressed ->
                val now = heard
                if (pressed) when {
                    now == null -> listenHere()
                    now.playing -> vm.listening.pause()
                    else -> vm.listening.play()
                }
            }
        }
        val line = fold?.let { rememberFoldLine(it) }
        val otherHalf: @Composable () -> Unit = {
            val word = lastWord
            if (word != null) WordPanel(vm.words, word, onOpenEntry, onMakeOwn, openGrammar) else lastHeard?.let { ListeningHalf(it, text.paragraphs.size, textSpeed, vm.listening) }
        }
        val halfTaken = fold != null && (sheet != null || heard != null)
        // How far down the text it was touched last. A word below the fold comes up from under its own panel.
        val touched = remember { floatArrayOf(0f) }
        LaunchedEffect(under && sheet != null) {
            val list = pageLists[shownPage]
            if (!under || line == null || sheet == null || list == null) return@LaunchedEffect
            val end = with(density) { line.pixels - line.fold.margin.toPx() }
            val by = touched[0] - end * WORD_STANDS_AT
            touched[0] = 0f
            if (by <= end * (1f - WORD_STANDS_AT) / 2) return@LaunchedEffect
            val moved = if (animate) list.animateScrollBy(by) else list.scrollBy(by)
            // Near its end the text can go up only once the panel has taken its room.
            snapshotFlow { list.layoutInfo.viewportSize.height }.first { it <= end + 1 }
            if (moved < by - 1f) { if (animate) list.animateScrollBy(by - moved) else list.scrollBy(by - moved) }
        }
        OverviewBox(Modifier.padding(padding)) {
            Column(Modifier.fillMaxSize().then(line?.modifier ?: Modifier).overviewRoom(beside)) {
                ChangingContent(
                    shownPage,
                    label = "reading page",
                    change = { sideStep(targetState > initialState, speed) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .pointerInput(Unit) { awaitEachGesture { touched[0] = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position.y } }
                        // Pages turn with a swipe; on the first page a swipe back still leaves the text.
                        .sideSwipe(accepts = { if (it == Swipe.Next) shownPage < pages.lastIndex else shownPage > 0 }) {
                            turnTo(if (it == Swipe.Next) shownPage + 1 else shownPage - 1)
                        }
                        .then(if (hideControls) Modifier.nestedScroll(controlsScroll) else Modifier),
                ) { at ->
                    val onPage = pages[at]
                    val last = at == pages.lastIndex
                    val startAt = restore?.takeIf { it.page == at }?.paragraph ?: 0
                    // The items above the paragraphs; beside the overview, only what it doesn't show.
                    val head = when {
                        at == 0 -> if (beside) 1 else 2 + (if (text.note != null && !facing) 1 else 0)
                        beside && panel -> if (onPage.title != null) 1 else 0
                        else -> 1
                    }
                    val cueList = rememberSaveable(saver = placeInText(head)) {
                        LazyListState(if (startAt > 0) head + startAt.coerceAtMost(onPage.paragraphs.lastIndex) else 0)
                    }
                    // In a window that changes its width the list finds the paragraph again by itself. At the
                    // top it would go to where the hint or the title has moved.
                    val before = remember(cueList) { intArrayOf(head) }
                    SideEffect {
                        if (before[0] != head && cueList.firstVisibleItemIndex < before[0]) cueList.requestScrollToItem(0)
                        before[0] = head
                    }
                    androidx.compose.runtime.DisposableEffect(cueList, at) {
                        pageLists[at] = cueList
                        onDispose { if (pageLists[at] === cueList) pageLists.remove(at) }
                    }
                    if (at == shownPage) {
                        val title = with(LocalDensity.current) { TITLE_ROOM.toPx() }
                        LaunchedEffect(cueList, title) {
                            snapshotFlow { cueList.firstVisibleItemIndex > 0 || cueList.firstVisibleItemScrollOffset > title }.collect { titleGone = it }
                        }
                    }
                    LaunchedEffect(cueList, readOn) {
                        val place = readOn?.takeIf { it.page == at } ?: return@LaunchedEffect
                        cueList.scrollToItem(head + place.paragraph)
                        readOn = null
                    }
                    androidx.compose.runtime.LaunchedEffect(cueList) {
                        if (openAtEnd != at) return@LaunchedEffect
                        openAtEnd = null
                        val last = snapshotFlow { cueList.layoutInfo.totalItemsCount }.first { it > 0 } - 1
                        cueList.scrollToItem(last)
                        cueList.roomToEnd()?.takeIf { it > 0f && it.isFinite() }?.let { cueList.scrollBy(it) }
                    }
                    androidx.compose.runtime.DisposableEffect(cueList) {
                        val remove = controlsRoom.add { cueList.roomToEnd() }
                        onDispose { remove() }
                    }
                    // The first paragraph in view, kept so the text opens there next time and Today can offer to go on with it.
                    // The list counts one as visible while only the gap under it is, and the text would open a paragraph earlier each time.
                    // Once the voice has been followed, the place is where it stopped until the learner scrolls. Closing
                    // its panel makes the page taller, which can move another paragraph to the top.
                    var voiceLed by remember(cueList) { mutableStateOf(false) }
                    // Nor is the end in view a sign of having read that far, until then.
                    var atVoice by remember(cueList) { mutableStateOf(false) }
                    androidx.compose.runtime.LaunchedEffect(cueList, following) {
                        if (following) atVoice = true
                        else if (atVoice) {
                            // The last scroll towards the voice has stopped by then.
                            repeat(2) { withFrameNanos { } }
                            snapshotFlow { cueList.isScrollInProgress }.first { it }
                            atVoice = false
                        }
                    }
                    androidx.compose.runtime.LaunchedEffect(cueList, at, following) {
                        if (following) {
                            voiceLed = true
                            return@LaunchedEffect
                        }
                        if (voiceLed) repeat(2) { withFrameNanos { } }
                        snapshotFlow {
                            cueList.layoutInfo.visibleItemsInfo
                                .firstOrNull { (it.key as? String)?.startsWith("p-") == true && it.offset + it.size > 0 }
                                ?.let { (it.key as String).removePrefix("p-").toInt() - onPage.firstParagraph }
                        }
                            .filterNotNull()
                            .distinctUntilChanged()
                            .drop(if (voiceLed) 1 else 0)
                            .collect { keepPlace(ReadingPosition(at, it)) }
                    }
                    androidx.compose.runtime.LaunchedEffect(cueList, at) {
                        snapshotFlow {
                            val shown = cueList.layoutInfo.visibleItemsInfo.lastOrNull { (it.key as? String)?.startsWith("p-") == true }
                            when {
                                shown != null -> (shown.key as String).removePrefix("p-").toInt() + 1
                                // Past the paragraphs, at the questions or the end of the page.
                                cueList.firstVisibleItemIndex > 0 -> onPage.firstParagraph + onPage.paragraphs.size
                                else -> onPage.firstParagraph
                            }
                        }.collect { reached = it }
                    }
                    val atEnd by remember(cueList) {
                        // Scrolled to the bottom: a text that fits without scrolling isn't marked just for opening it.
                        derivedStateOf { cueList.layoutInfo.totalItemsCount > 0 && !cueList.canScrollForward && (cueList.canScrollBackward || at > 0) }
                    }
                    if (!reading && saved == null) {
                        androidx.compose.runtime.LaunchedEffect(cueList, at) {
                            snapshotFlow { at == 0 && cueList.isScrollInProgress && cueList.firstVisibleItemIndex == 0 }.first { it }
                            reading = true
                        }
                    }
                    androidx.compose.runtime.LaunchedEffect(atEnd, last, reading, following || atVoice, settings?.autoMarkReadings) {
                        if (!last || !atEnd || !reading || following || atVoice) return@LaunchedEffect
                        finished = true
                        positions.forget(id)
                        if (settings?.autoMarkReadings == true && !unmarkedHere) container.activityProgress.markReading(id, true)
                    }
                    // The routine counts a text once its end is in view, scrolled to or short enough to fit.
                    val endShown by remember(cueList) {
                        derivedStateOf { cueList.layoutInfo.totalItemsCount > 0 && !cueList.canScrollForward }
                    }
                    androidx.compose.runtime.LaunchedEffect(endShown, last, reading, following || atVoice) {
                        if (last && endShown && reading && !following && (!atVoice || !cueList.canScrollBackward)) container.activityProgress.countReading(id, culture = ui.text?.culture != null)
                    }
                    // The paragraph being read stays in view, below the top so the one before it shows too.
                    val above = with(density) { 72.dp.roundToPx() }
                    var led by remember(cueList) { mutableStateOf(false) }
                    LaunchedEffect(cueList, heard?.at, heard?.quiet) {
                        val n = heard?.takeIf { !it.quiet }?.let { it.at - onPage.firstParagraph } ?: return@LaunchedEffect
                        if (n !in onPage.paragraphs.indices) return@LaunchedEffect
                        // The controls have come up by the next frame, and taken their room.
                        withFrameNanos {}
                        // Below a fold they are still on their way.
                        val end = minOf(cueList.layoutInfo.viewportEndOffset, if (under && line != null) line.pixels - with(density) { line.fold.margin.roundToPx() } else Int.MAX_VALUE)
                        val item = cueList.layoutInfo.visibleItemsInfo.firstOrNull { it.index == head + n }
                        val whole = item != null && item.offset >= 0 && item.offset + item.size <= end - above / 2
                        if (whole) return@LaunchedEffect
                        led = true
                        try {
                            if (animate) cueList.animateScrollToItem(head + n, -above) else cueList.scrollToItem(head + n, -above)
                        } finally {
                            led = false
                        }
                    }
                    if (at == shownPage) {
                        LaunchedEffect(cueList, heard?.at, heard?.playing) {
                            readsAlone = false
                            if (heard?.playing != false) return@LaunchedEffect
                            snapshotFlow { cueList.isScrollInProgress && !led }.first { it }
                            readsAlone = true
                        }
                    }
                    if (last && toQuestions) {
                        LaunchedEffect(cueList) {
                            val after = head + onPage.paragraphs.size + if (text.glossary.isNotEmpty() && !panel) 1 else 0
                            if (animate) cueList.animateScrollToItem(after) else cueList.scrollToItem(after)
                            toQuestions = false
                        }
                    }
                    // The right page of a book, and how much of it the English gets.
                    val rightPage = if (facing && line != null) with(density) { (line.length - line.pixels).toDp() } else 0.dp
                    val foldMargin = line?.fold?.margin ?: 0.dp
                    val englishWidth = rightPage - foldMargin - 20.dp
                    ReaderColumn(full = facing) {
                        LazyScrollCueBox(
                            state = cueList,
                            fadeColor = MaterialTheme.colorScheme.background,
                            modifier = Modifier.fillMaxSize(),
                            // The page number's bar has its place, and says as much.
                            showArrow = heard == null && (!paged || panel) && !facing && !pointsWithMouse(),
                        ) {
                            LazyColumn(
                                Modifier.fillMaxSize(), state = cueList,
                                contentPadding = PaddingValues(start = 20.dp, end = if (facing) rightPage + foldMargin else 20.dp, top = if (beside) 8.dp else 4.dp, bottom = if (paged && !panel && heard == null) 32.dp + PAGE_BAR_ROOM else 32.dp),
                                verticalArrangement = Arrangement.spacedBy(PARAGRAPHS_APART),
                            ) {
                                // The overview has the way to listen at its foot; without it the page has it at its top.
                                val listenTop: @Composable ColumnScope.() -> Unit = {
                                    Unfold(!panel && heard == null) { ListenButton(::listenHere, Modifier.padding(top = 12.dp)) }
                                }
                                val hint: @Composable ColumnScope.() -> Unit = {
                                    Unfold(heard?.quiet != false) { WordHint(dashes = settings?.markHardWords == true) }
                                }
                                if (at == 0 && beside) {
                                    item(key = "hint") {
                                        Column {
                                            hint()
                                            listenTop()
                                        }
                                    }
                                } else if (at == 0) {
                                    item(key = "head") {
                                        val note: (@Composable () -> Unit)? = text.note?.takeIf { facing }?.let { { AboutText(it, Modifier.width(englishWidth).hiddenIf(halfTaken)) } }
                                        TwoPages(note, foldMargin * 2) {
                                            Column {
                                                TextHead(text)
                                                listenTop()
                                            }
                                        }
                                    }
                                    if (!facing) text.note?.let { note -> item(key = "note") { AboutText(note) } }
                                    item(key = "hint") { Column(content = hint) }
                                } else if (beside && panel) {
                                    onPage.title?.let { title -> item(key = "page-head") { PartTitle(title) } }
                                } else {
                                    item(key = "page-head") {
                                        Column {
                                            PageHead(text, onPage, pages.size)
                                            listenTop()
                                        }
                                    }
                                }
                                itemsIndexed(onPage.paragraphs, key = { i, _ -> "p-${onPage.firstParagraph + i}" }) { i, p ->
                                    Column {
                                        // A part's title opens its page, so the first page's title shows here.
                                        if (at == 0 && paged && i == 0) onPage.title?.let { PartTitle(it) }
                                        val n = onPage.firstParagraph + i
                                        val voice = heard?.takeIf { !it.quiet }
                                        ParagraphRow(
                                            p.fr, p.en, p.footnote, english, marks,
                                            onWord = vm.words::open,
                                            onSpeak = { play(n, single = true) },
                                            current = voice?.at == n,
                                            onHear = if (voice?.playing == true) ({ vm.listening.play(n) }) else null,
                                            facing = englishWidth.takeIf { facing },
                                            gap = foldMargin * 2,
                                            covered = halfTaken,
                                        )
                                    }
                                }
                                if (last && text.glossary.isNotEmpty() && !panel) {
                                    item(key = "glossary") { Glossary(text) }
                                }
                                if (onPage.questions.isNotEmpty()) {
                                    item(key = "questions-title") {
                                        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(stringResource(Res.string.reading_questions), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                                            Text(
                                                stringResource(Res.string.reading_questions_help),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    val offset = pages.take(at).sumOf { it.questions.size }
                                    itemsIndexed(onPage.questions, key = { i, _ -> "question-${offset + i}" }) { i, q ->
                                        val n = offset + i
                                        val done = answeredQuestions.split(',').mapNotNull { it.toIntOrNull() }
                                        // The number keys answer the first question still open on this page.
                                        val first = onPage.questions.indices.map { offset + it }.firstOrNull { it !in done }
                                        QuestionCard(q, key = "${text.id}-$visit-$n", english = english, keys = n == first) {
                                            answeredQuestions = (done + n).joinToString(",")
                                        }
                                    }
                                }
                                if (!last) {
                                    item(key = "next-page") {
                                        NextPageButton(pages[at + 1], onClick = { turnTo(at + 1) })
                                    }
                                } else {
                                    endOfText(
                                        text = text,
                                        read = read,
                                        next = if (text.own != null) null else nextUnread(ui.levelTexts, id, totals.readingsDone),
                                        links = ui.lessons.map { AppLink(LinkKind.Lesson, it.id, it.title(french)) } +
                                            points +
                                            ui.topics.map { AppLink(LinkKind.Topic, it.id, it.title(french)) } +
                                            culture,
                                        onMarkRead = ::markRead,
                                        onOpenReading = onOpenReading,
                                        onOpenLink = onOpenLink,
                                    )
                                    item(key = "notes") { NotesOnPage(NotePage(NoteLinkKind.Reading, text.id), onOpenNote, Modifier.padding(top = 8.dp)) }
                                }
                            }
                        }
                    }
                    // Brought here once, so the saved spot is used for this one page only.
                    androidx.compose.runtime.LaunchedEffect(Unit) { if (restore?.page == at) restore = null }
                }
                Unfold(if (under) halfTaken else heard != null && !book) {
                    if (under && line != null) {
                        Box(Modifier.belowFold(line)) { HalfPanel(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                                // As wide as the text above it.
                                Box(contentAlignment = Alignment.TopCenter) { Box(Modifier.widthIn(max = READER_WIDTH * readingScale()).fillMaxSize()) { otherHalf() } }
                            }
                        }
                        return@Unfold
                    }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        lastHeard?.let {
                            ListeningPanel(
                                it, text.paragraphs.size, short = lowWindow, textSpeed, vm.listening,
                                Modifier.widthIn(max = READER_WIDTH * readingScale()).padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
                            )
                        }
                    }
                }
            }
            // The bar counts the paragraphs that have come into view and the questions answered, so a
            // text short enough to show whole isn't finished the moment it opens.
            val steps = text.paragraphs.size + pages.sumOf { it.questions.size }
            val taken = reached + answeredQuestions.split(',').count { it.isNotEmpty() }
            if (book && halfTaken) OverviewPanel(true, readFirst = false) { Box(Modifier.fillMaxSize()) { otherHalf() } }
            else Overview(beside, foot = if (heard == null) { { ListenButton(::listenHere, Modifier.fillMaxWidth()) } } else null) {
                TextOverview(text, pages, shownPage, progress = if (read) 1f else taken.toFloat() / steps.coerceAtLeast(1), read = read, onPage = { turnTo(it) })
            }
            if (paged && !panel && heard == null && !(under && sheet != null)) {
                val away by androidx.compose.animation.core.animateFloatAsState(
                    if (hideControls && controlsScroll.hidden) 1f else 0f,
                    if (animate) screenSpring(speed) else androidx.compose.animation.core.snap(),
                    label = "page bar away",
                )
                PageBar(
                    pages = pages,
                    page = shownPage,
                    onPage = { turnTo(it) },
                    modifier = Modifier
                        .align(if (facing) Alignment.BottomStart else Alignment.BottomCenter)
                        .then(if (facing && line != null) Modifier.width(with(density) { line.pixels.toDp() }).wrapContentWidth() else Modifier)
                        .padding(bottom = PILL_GAP_BELOW)
                        .coversWords()
                        .graphicsLayer {
                            translationY = away * (size.height + PILL_GAP_BELOW.toPx())
                            alpha = 1f - away
                        },
                )
            }
        }
    }
}

/** What can be done with a text of the learner's own. It has nothing to report to the people who make the app. */
@Composable
private fun OwnButtons(id: String, read: Boolean, beside: Boolean, onMarkRead: (Boolean) -> Unit, onChange: () -> Unit, onShare: () -> Unit) {
    val container = app.ouilearn.ui.components.appContainer()
    val open = LocalOpenNotes.current
    val share = stringResource(Res.string.own_share)
    BarButton(share, "square.and.arrow.up", onClick = onShare) {
        Tip(share) { IconButton(onClick = onShare) { Icon(Icons.Outlined.Share, contentDescription = share) } }
    }
    // A wide bar has the button itself.
    val writeNote = if (beside) null else writeNoteItem(NotePage(NoteLinkKind.Reading, id))
    MoreButton(
        listOfNotNull(
            writeNote,
            MenuItem(stringResource(if (read) Res.string.reading_mark_unread else Res.string.reading_mark_read), if (read) "checkmark.circle.fill" else "checkmark.circle") { onMarkRead(!read) },
            MenuItem(stringResource(Res.string.own_change), "pencil", onChange),
            MenuItem(stringResource(Res.string.own_delete), "trash") {
                container.scope.launch {
                    val undo = container.texts.delete(id)
                    open?.say(Res.string.own_deleted, undo)
                }
            },
        ),
    )
}

private val PAGE_KEYS = listOf(ShortcutAction.NextPage, ShortcutAction.PreviousPage)
private val LISTEN_KEY = listOf(ShortcutAction.Listen)

/** The next text at this level that isn't read yet, going round from this one. */
private fun nextUnread(levelTexts: List<ReadingText>, id: String, done: Set<String>): ReadingText? {
    val at = levelTexts.indexOfFirst { it.id == id }
    if (at < 0) return null
    return (1 until levelTexts.size).map { levelTexts[(at + it) % levelTexts.size] }.firstOrNull { it.id !in done }
}

/** Keeps the text to a comfortable line length on a wide screen, centred in the space, unless it has two pages and is [full]. */
@Composable
private fun ReaderColumn(full: Boolean, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = if (full) Dp.Unspecified else READER_WIDTH * readingScale()).fillMaxSize()) { content() }
    }
}

/** Lines of text read best at around 70 characters; the cards and buttons keep to the same width. */
private val READER_WIDTH = 680.dp

/** How far down the half above a fold a word stands whose panel has come up under it. */
private const val WORD_STANDS_AT = 0.6f

/** Down to the foot of the title at the head of a text or a page of one. */
private val TITLE_ROOM = 56.dp

/**
 * The overview beside a text on a wide page: what the text is, how far the reader is, a long read's
 * pages, the note on the text and its words to know, which then stay in view while reading.
 */
@Composable
private fun TextOverview(text: ReadingText, pages: List<ReadingPage>, page: Int, progress: Float, read: Boolean, onPage: (Int) -> Unit) {
    val paged = pages.size > 1
    OverviewGroup {
        TextHead(text)
        OverviewProgress(
            progress,
            label = if (paged) stringResource(Res.string.reading_page_of, page + 1, pages.size) else null,
            described = stringResource(Res.string.reading_progress),
            announced = true,
        ) {
            if (read) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(stringResource(Res.string.reading_read), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    if (paged) {
        OverviewSection(stringResource(Res.string.reading_contents)) {
            val view = remember { BringIntoViewRequester() }
            var height by remember { mutableIntStateOf(0) }
            // The open page comes into view with the pages on either side of it.
            androidx.compose.runtime.LaunchedEffect(page, height > 0) {
                if (height > 0) view.bringIntoView(Rect(0f, -height.toFloat(), 1f, 2f * height))
            }
            Column(Modifier.selectableGroup()) {
                pages.forEach { p ->
                    val label = p.title?.let { "${p.index + 1}. ${fr(it)}" } ?: stringResource(Res.string.reading_page_numbered, p.index + 1)
                    val open = p.index == page
                    OverviewPlace(
                        label,
                        open = open,
                        modifier = if (open) Modifier.bringIntoViewRequester(view).onSizeChanged { height = it.height } else Modifier,
                        onClick = { onPage(p.index) },
                    )
                }
            }
        }
    }
    text.note?.let { note ->
        OverviewSection(stringResource(Res.string.reading_about)) {
            SelectableText { Text(fr(note), style = MaterialTheme.typography.bodyMedium) }
        }
    }
    if (text.glossary.isNotEmpty()) {
        OverviewSection(stringResource(Res.string.reading_glossary)) {
            // One under the other: side by side, a panel this narrow breaks most terms over two lines.
            text.glossary.forEach { g ->
                Column {
                    Text(saidInFrench(fr(g.term)), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalCardFont.current))
                    Text(en(g.en), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun WordHint(dashes: Boolean) {
    Text(
        listOfNotNull(
            stringResource(pointerWording(Res.string.reading_tap_hint)),
            if (dashes) stringResource(Res.string.reading_dash_hint) else null,
        ).joinToString(" "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TextHead(text: ReadingText) {
    if (text.own != null) return SelectableText { OwnTextHead(text) }
    SelectableText {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                listOfNotNull(text.level.name, levelTitle(text.level), text.place?.let { stringResource(it) }).joinToString(" · "),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                saidInFrench(fr(text.title)),
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current),
                modifier = Modifier.semantics { heading() },
            )
            Text(en(text.titleEn), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                when (text.kind) {
                    ReadingKind.Retold -> stringResource(Res.string.reading_byline_retold, fr(text.author), text.year)
                    ReadingKind.Written -> stringResource(Res.string.reading_byline_written)
                    ReadingKind.Original -> stringResource(Res.string.reading_byline_original, fr(text.author), fr(text.work), text.year)
                },
                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (text.pages.size > 1) {
                Text(
                    stringResource(Res.string.reading_long_meta, text.pages.size, text.minutes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The top of a later page: which text and page it is, and the part's title when it has one. */
@Composable
private fun PageHead(text: ReadingText, page: ReadingPage, count: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
        Text(
            fr(text.title) + " · " + stringResource(Res.string.reading_page_of, page.index + 1, count),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        page.title?.let { PartTitle(it) }
    }
}

@Composable
private fun PartTitle(title: String) {
    Text(
        saidInFrench(fr(title)),
        style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current),
        modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
    )
}

@Composable
internal fun readerStyle(): TextStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = LocalCardFont.current, lineHeight = 28.sp)

@Composable
internal fun footnoteStyle(): TextStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalCardFont.current, fontStyle = FontStyle.Italic)

/**
 * A paragraph with its speaker. A tap on a word opens its meaning, except while the voice reads: the text
 * moves by itself then, and with [onHear] a tap anywhere on the paragraph takes the voice there.
 */
@Composable
private fun ParagraphRow(
    french: String,
    english: String,
    footnote: String?,
    showEnglish: Boolean,
    marks: WordMarks?,
    onWord: (MarkWord) -> Unit,
    onSpeak: () -> Unit,
    current: Boolean,
    onHear: (() -> Unit)?,
    facing: Dp?,
    gap: Dp,
    covered: Boolean,
) {
    val style = readerStyle()
    val colors = MaterialTheme.colorScheme
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val plain = if (current) colors.onSecondaryContainer else colors.onSurface
    val fading by animateColorAsState(plain, spec, label = "paragraph ink")
    val small = if (current) colors.onSecondaryContainer else colors.onSurfaceVariant
    val reading = onHear != null
    // Each new colour makes all the words anew while they are buttons, so there it changes at once.
    val ink = if (reading) fading else plain
    // The words and the paragraph take turns at being buttons. The keyboard's place in one goes to the speaker, which stays.
    val speaker = remember { FocusRequester() }
    // Whether the row has the focus, and whether its speaker has it already.
    val focused = remember { booleanArrayOf(false, false) }
    val goes = remember(reading) { focused[0] && !focused[1] }
    LaunchedEffect(reading) { if (goes) speaker.requestFocus() }
    FirstLineRow(
        modifier = Modifier.onFocusChanged { focused[0] = it.hasFocus }.heardGround(current, onHear),
        line = style.lineHeight,
        text = {
            val lines: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (reading) Text(saidInFrench(fr(french)), style = style, color = ink)
                    else MarkedText(fr(french), marks, style, onWord = onWord, color = ink)
                    // French under a line that isn't French, so it shows with the English hidden too.
                    footnote?.let {
                        if (reading) Text(saidInFrench(fr(it)), style = footnoteStyle(), color = small)
                        else MarkedText(fr(it), marks, footnoteStyle(), onWord = onWord, color = small)
                    }
                    if (showEnglish && facing == null && english.isNotEmpty()) {
                        Text(en(english), style = MaterialTheme.typography.bodyMedium, color = small)
                    }
                }
            }
            // A click on a word still opens its meaning; a drag from beside the words selects them to copy.
            if (reading) lines() else SelectableText(copy = fr(french)) { lines() }
        },
        button = {
            IconButton(
                onClick = onSpeak,
                modifier = Modifier.pastEnd(Spacing.m).focusRequester(speaker).onFocusChanged { focused[1] = it.hasFocus }.semantics { if (current) selected = true },
            ) {
                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(Res.string.action_listen), tint = if (current) ink else LocalContentColor.current)
            }
        },
        gap = gap,
        // Under a panel it keeps its height, so that the French stays where it is.
        facing = facing?.let { width ->
            {
                Text(
                    en(english),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp).width(width).hiddenIf(covered),
                )
            }
        },
    )
}

/** Out of sight under a panel, at its usual height. */
internal fun Modifier.hiddenIf(covered: Boolean): Modifier = if (covered) alpha(0f).clearAndSetSemantics {} else this

/** [left] on the left page of a book, with [right] level with it on the other side of the fold, a [gap] beyond its own width. */
@Composable
private fun TwoPages(right: (@Composable () -> Unit)?, gap: Dp, left: @Composable () -> Unit) {
    Layout(content = {
        Box { left() }
        right?.let { Box { it() } }
    }) { measurables, constraints ->
        val own = measurables[0].measure(constraints)
        val across = measurables.getOrNull(1)?.measure(Constraints())
        layout(own.width, maxOf(own.height, across?.height ?: 0)) {
            own.placeRelative(0, 0)
            across?.placeRelative(constraints.maxWidth + gap.roundToPx(), 0)
        }
    }
}

/** The note on a text, before it. */
@Composable
private fun AboutText(note: String, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large, border = panelOutline(), modifier = modifier) {
        SelectableText {
            Text(fr(note), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(16.dp))
        }
    }
}

/**
 * Text with a button at its end, the button level with the text's first line however many lines
 * follow. The button reaches into the space between two paragraphs, so that a paragraph of one line
 * stands no further from the next than a longer one does. What is [facing] it starts level with it on
 * the other side of the fold, a [gap] beyond the row's own width.
 */
@Composable
private fun FirstLineRow(line: TextUnit, text: @Composable () -> Unit, button: @Composable () -> Unit, gap: Dp, modifier: Modifier = Modifier, facing: (@Composable () -> Unit)? = null) {
    Layout(modifier = modifier, content = {
        Box { text() }
        Box { button() }
        facing?.let { Box { it() } }
    }) { measurables, constraints ->
        val side = measurables[1].measure(Constraints())
        val body = measurables[0].measure(Constraints(maxWidth = (constraints.maxWidth - side.width).coerceAtLeast(0)))
        val across = measurables.getOrNull(2)?.measure(Constraints())
        val own = maxOf(body.height, side.height - PARAGRAPHS_APART.roundToPx())
        val top = (own - body.height) / 2
        val height = maxOf(own, top + (across?.height ?: 0))
        val buttonTop = top + (line.roundToPx() - side.height) / 2
        layout(constraints.maxWidth, height) {
            body.placeRelative(0, top)
            side.placeRelative(constraints.maxWidth - side.width, buttonTop)
            across?.placeRelative(constraints.maxWidth + gap.roundToPx(), top)
        }
    }
}

private val PARAGRAPHS_APART = HEARD_ABOVE * 2

@Composable
private fun Glossary(text: ReadingText) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.reading_glossary), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        text.glossary.forEach { g ->
            WordAndMeaning(
                word = { Text(saidInFrench(fr(g.term)), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalCardFont.current)) },
                meaning = { Text(en(g.en), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                gap = 12.dp,
                share = 0.4f,
                byFirstLine = true,
            )
        }
    }
}

/** The end of the last page: mark it read, the next text, where to go further and where the text comes from. */
private fun androidx.compose.foundation.lazy.LazyListScope.endOfText(
    text: ReadingText,
    read: Boolean,
    next: ReadingText?,
    links: List<AppLink>,
    onMarkRead: (Boolean) -> Unit,
    onOpenReading: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
) {
    item(key = "mark-read") {
        if (read) {
            OutlinedButton(onClick = { onMarkRead(false) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.reading_mark_unread))
            }
        } else {
            FilledTonalButton(onClick = { onMarkRead(true) }, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.reading_mark_read))
            }
        }
    }
    if (next != null) {
        item(key = "next-text") {
            OutlinedButton(onClick = { onOpenReading(next.id) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.lesson_next, fr(next.title)), maxLines = 2)
            }
        }
    }
    if (links.isNotEmpty()) {
        item(key = "links") { RelatedLinks(stringResource(Res.string.links_go_further), links, onOpenLink, Modifier.padding(top = 8.dp)) }
    }
    item(key = "source") { SourceNote(text) }
}

/** Where the text comes from and under which terms the app may carry it. */
@Composable
private fun SourceNote(text: ReadingText) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider()
        val work = fr(text.work)
        val line = when {
            text.own != null -> stringResource(Res.string.own_source)
            text.kind == ReadingKind.Written -> stringResource(Res.string.reading_source_written)
            text.kind == ReadingKind.Retold -> stringResource(Res.string.reading_source_retold, fr(text.author), work, text.year)
            text.law -> stringResource(Res.string.reading_source_law, fr(text.author), work, text.year)
            text.licence == ReadingLicence.LicenceOuverte ->
                stringResource(Res.string.reading_source_open, fr(text.author), work, text.year, text.source.orEmpty())
            else -> stringResource(Res.string.reading_source_original, fr(text.author), work, text.year)
        }
        Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        text.edition?.let { edition ->
            Text(stringResource(Res.string.reading_edition, fr(edition)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Keeps the paragraph at the top of the page while the device is turned or folded. A page has fewer
 * items above its paragraphs with the overview beside it, so the item's own number would lead to
 * another paragraph. [head] is how many there are now.
 */
private fun placeInText(head: Int): Saver<LazyListState, Any> = listSaver(
    save = { listOf(it.firstVisibleItemIndex - head, it.firstVisibleItemScrollOffset) },
    restore = { (paragraph, offset) -> if (paragraph < 0) LazyListState() else LazyListState(head + paragraph, offset) },
)
