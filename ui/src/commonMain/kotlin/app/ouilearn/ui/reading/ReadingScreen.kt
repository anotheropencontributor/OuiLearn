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

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.reading.ReadingPage
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.data.NotePage
import app.ouilearn.data.ReadingPosition
import app.ouilearn.data.isOwnText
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
import app.ouilearn.ui.components.headlineMargins
import app.ouilearn.ui.components.lowWindow
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalFold
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.MenuItem
import app.ouilearn.ui.components.MoreButton
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.OverviewBox
import app.ouilearn.ui.components.OverviewButton
import app.ouilearn.ui.components.OverviewFrame
import app.ouilearn.ui.components.OverviewPanel
import app.ouilearn.ui.components.PageMove
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ShortcutAction
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.TabBarScroll
import app.ouilearn.ui.components.TabScrollRoom
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.WordPanel
import app.ouilearn.ui.components.WordSheetHost
import app.ouilearn.ui.components.coversWords
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.belowFold
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.overviewRoom
import app.ouilearn.ui.components.overviewShown
import app.ouilearn.ui.components.pageMove
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.rememberFoldLine
import app.ouilearn.ui.components.roomToEnd
import app.ouilearn.ui.components.sideStep
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.grammar.title
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.NotesOnPage
import app.ouilearn.ui.notes.WriteNoteButton
import app.ouilearn.ui.notes.writeNoteItem
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.platform.hasHardwareKeyboard
import app.ouilearn.ui.platform.pointsWithMouse
import app.ouilearn.ui.platform.rememberIsRecreated
import app.ouilearn.ui.platform.screenReaderOn
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.culture_title
import app.ouilearn.ui.res.own_change
import app.ouilearn.ui.res.own_delete
import app.ouilearn.ui.res.own_deleted
import app.ouilearn.ui.res.own_share
import app.ouilearn.ui.res.reading_mark_read
import app.ouilearn.ui.res.reading_mark_unread
import app.ouilearn.ui.res.reading_questions
import app.ouilearn.ui.res.reading_questions_help
import app.ouilearn.ui.res.reading_read
import app.ouilearn.ui.res.reading_show_english
import app.ouilearn.ui.res.report_title_text
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.screenSpring
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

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
    val place = rememberReadingPlace(id, besideReading = paragraph != null, positions) { id in container.activityProgress.totals.value.readingsDone }
    fun markRead(done: Boolean) {
        if (!done) place.unmarkedHere = true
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
    // Kept here, as a page that is turned forgets what it held.
    var answers by rememberSaveable(id, visit, stateSaver = ANSWERS) { mutableStateOf(emptyMap<Int, String>()) }
    val french = frenchUi()
    val points = ui.points.map { AppLink(LinkKind.Grammar, it.id, it.title(french)) }
    val culture = if (ui.text?.culture == null) emptyList() else listOf(AppLink(LinkKind.Culture, "", stringResource(Res.string.culture_title), asWritten = true))
    // How many of the text's paragraphs have come into view, for the overview's bar.
    var reached by remember(id) { mutableStateOf(0) }

    var toQuestions by remember(id) { mutableStateOf(false) }
    LaunchedEffect(vm) {
        vm.listening.finished.collect {
            place.finish()
            if (container.settings.current().autoMarkReadings && !place.unmarkedHere) container.activityProgress.markReading(id, true)
            container.activityProgress.countReading(id, culture = vm.state.value.text?.culture != null)
            toQuestions = true
        }
    }
    val turning = rememberIsRecreated()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (!turning()) vm.listening.pause() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (heard == null) place.goOnFromElsewhere()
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
                ReadingBar(
                    id, ui.text, read, beside,
                    aloud = heard?.quiet == false,
                    english = english,
                    onEnglish = { english = it },
                    onMarkRead = { markRead(it) },
                    onChange = onChange,
                    onShare = onShare,
                )
            }
        },
    ) { padding ->
        val text = ui.text ?: return@PageScaffold if (ui.gone) Unit else StillReading(padding)
        val pages = text.pages
        if (paragraph != null) place.openAt(paragraph, pages)
        val shownPage = place.page.coerceIn(0, pages.lastIndex)
        val paged = pages.size > 1
        fun turnTo(to: Int, atEnd: Boolean = false) {
            if (to !in pages.indices || to == shownPage) return
            // The voice goes along to the page the learner turns to, and brings it up itself.
            // Without a voice there is nothing to take along, and the page is turned to read on by eye.
            if (heard?.quiet == true) vm.listening.close() else if (heard != null) return vm.listening.moveTo(pages[to].firstParagraph)
            place.turnTo(to, atEnd)
        }
        // The list of the page in view, for Page Down and Page Up.
        val pageLists = remember(id) { mutableMapOf<Int, LazyListState>() }
        fun play(from: Int, single: Boolean = false) = vm.listening.start(text.paragraphs.map { it.fr }, from, single)
        // A single paragraph is only a look at the text. Listening on from it is reading, and so is going on after a pause.
        val readsOn = heard?.let { it.playing && !it.single } == true
        LaunchedEffect(readsOn) {
            if (readsOn) place.readOn()
        }
        LaunchedEffect(id) {
            if (toPlay) play(place.saved?.let { pages.getOrNull(it.page)?.firstParagraph?.plus(it.paragraph) } ?: 0)
            toPlay = false
        }
        // Where the voice is, is the place kept, and the page it is on is the one shown.
        LaunchedEffect(heard?.at, readsOn) {
            val at = heard?.takeIf { !it.quiet }?.at ?: return@LaunchedEffect
            val on = pages.indexOfLast { it.firstParagraph <= at }
            val here = ReadingPosition(on, at - pages[on].firstParagraph)
            if (on != place.page) place.goTo(here)
            place.keep(here)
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
        LaunchedEffect(shownPage, hideControls) { controlsScroll.show() }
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
                    val startAt = place.restore?.takeIf { it.page == at }?.paragraph ?: 0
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
                    LaunchedEffect(cueList, place.further) {
                        val further = place.further?.takeIf { it.page == at } ?: return@LaunchedEffect
                        cueList.scrollToItem(head + further.paragraph)
                        place.further = null
                    }
                    LaunchedEffect(cueList) {
                        if (place.openAtEnd != at) return@LaunchedEffect
                        place.openAtEnd = null
                        val last = snapshotFlow { cueList.layoutInfo.totalItemsCount }.first { it > 0 } - 1
                        cueList.scrollToItem(last)
                        cueList.roomToEnd()?.takeIf { it > 0f && it.isFinite() }?.let { cueList.scrollBy(it) }
                    }
                    androidx.compose.runtime.DisposableEffect(cueList) {
                        val remove = controlsRoom.add { cueList.roomToEnd() }
                        onDispose { remove() }
                    }
                    ReadingFollowed(
                        place, cueList, at, onPage, last, following,
                        autoMark = settings?.autoMarkReadings == true,
                        onReached = { reached = it },
                        onRead = { container.activityProgress.markReading(id, true) },
                        onEndShown = { container.activityProgress.countReading(id, culture = ui.text?.culture != null) },
                    )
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
                    // Down a paragraph taller than the page, the line the voice is at stays in view too. Once the
                    // learner scrolls, the page is theirs until the voice is taken elsewhere or comes to the next paragraph.
                    val linesOf = remember(cueList) { mutableMapOf<Int, TextLayoutResult>() }
                    LaunchedEffect(cueList, heard?.place, heard?.playing) {
                        val now = heard?.takeIf { it.playing } ?: return@LaunchedEffect
                        val index = head + now.at - onPage.firstParagraph
                        var left: Pair<Int, Int>? = null
                        while (true) {
                            delay(LOOK_AGAIN_MS)
                            if (led) {
                                left = null
                                continue
                            }
                            val stands = cueList.firstVisibleItemIndex to cueList.firstVisibleItemScrollOffset
                            if (left != null && stands != left) break
                            left = stands
                            val item = cueList.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index } ?: continue
                            val end = minOf(cueList.layoutInfo.viewportEndOffset, if (under && line != null) line.pixels - with(density) { line.fold.margin.roundToPx() } else Int.MAX_VALUE)
                            if (item.size <= end - above) continue
                            val lines = linesOf[now.at] ?: continue
                            val along = vm.listening.along()
                            val at = lines.getLineForOffset((along * lines.layoutInput.text.length).toInt())
                            val top = item.offset + lines.getLineTop(at)
                            val by = top - end * LINE_STANDS_AT
                            if (top >= 0 && item.offset + lines.getLineBottom(at) <= end - above / 2) continue
                            if (if (by > 0) !cueList.canScrollForward else !cueList.canScrollBackward) continue
                            led = true
                            try {
                                if (animate) cueList.animateScrollBy(by) else cueList.scrollBy(by)
                            } finally {
                                led = false
                            }
                            left = null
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
                    val foot = if (paged && !panel && heard == null) 32.dp + PAGE_BAR_ROOM else 32.dp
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
                                contentPadding = PaddingValues(start = 20.dp, end = if (facing) rightPage + foldMargin else 20.dp, top = if (beside) 8.dp else 4.dp, bottom = foot),
                                verticalArrangement = Arrangement.spacedBy(PARAGRAPHS_APART),
                            ) {
                                // The overview has the way to listen at its foot; without it the page has it at its top.
                                val listenTop: @Composable ColumnScope.() -> Unit = {
                                    Unfold(!panel && heard == null) { ListenButton({ listenHere() }, Modifier.padding(top = 12.dp)) }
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
                                            onLines = { linesOf[n] = it },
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
                                        // The number keys answer the first question still open on this page.
                                        val first = onPage.questions.indices.map { offset + it }.firstOrNull { it !in answers }
                                        QuestionCard(q, key = "${text.id}-$visit-$n", picked = answers[n], english = english, keys = n == first, foot = foot, room = { cueList.layoutInfo.viewportSize.height }) {
                                            answers = answers + (n to it)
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
                                        onMarkRead = { markRead(it) },
                                        onOpenReading = onOpenReading,
                                        onOpenLink = onOpenLink,
                                    )
                                    item(key = "notes") { NotesOnPage(NotePage(NoteLinkKind.Reading, text.id), onOpenNote, Modifier.padding(top = 8.dp)) }
                                }
                            }
                        }
                    }
                    // Brought here once, so the saved spot is used for this one page only.
                    LaunchedEffect(Unit) { if (place.restore?.page == at) place.restore = null }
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
            val taken = reached + answers.size
            if (book && halfTaken) OverviewPanel(true, readFirst = false) { Box(Modifier.fillMaxSize()) { otherHalf() } }
            else Overview(
                beside,
                foot = if (heard == null) { { ListenButton({ listenHere() }, Modifier.fillMaxWidth()) } } else null,
                // A text of the learner's own starts with its title, the others with their level.
                above = if (text.own != null) headlineMargins(20.dp).calculateTopPadding() else 20.dp,
            ) {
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

/** The buttons at the top of a text. While it is read [aloud], its title takes the room of most of them. */
@Composable
private fun RowScope.ReadingBar(
    id: String,
    text: ReadingText?,
    read: Boolean,
    beside: Boolean,
    aloud: Boolean,
    english: Boolean,
    onEnglish: (Boolean) -> Unit,
    onMarkRead: (Boolean) -> Unit,
    onChange: () -> Unit,
    onShare: () -> Unit,
) {
    val own = text?.own
    // The ID says whose it is before the text is read, so its bar has the right buttons from the start.
    val mine = isOwnText(id)
    // Beside the title of a text being read aloud there is no room for it.
    if ((!mine && !aloud) || beside) WriteNoteButton(NotePage(NoteLinkKind.Reading, id))
    OverviewButton()
    val englishLabel = stringResource(Res.string.reading_show_english)
    // A text of the learner's own often has no English to show.
    if (!mine || own?.hasEnglish == true) BarButton(englishLabel, "translate", onClick = { onEnglish(!english) }, on = english) {
        Tip(englishLabel) {
            IconToggleButton(checked = english, onCheckedChange = onEnglish) {
                Icon(Icons.Outlined.Translate, contentDescription = englishLabel)
            }
        }
    }
    // Beside the title there is room for one button, the one that helps to follow the voice.
    if (mine && (!aloud || beside)) OwnButtons(id, read, beside, onMarkRead, onChange, onShare)
    else if (!aloud || beside) {
        val readLabel = stringResource(Res.string.reading_read)
        BarButton(readLabel, if (read) "checkmark.circle.fill" else "checkmark.circle", onClick = { onMarkRead(!read) }, on = read) {
            Tip(readLabel) {
                IconToggleButton(checked = read, onCheckedChange = onMarkRead) {
                    Icon(
                        if (read) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                        contentDescription = readLabel,
                        tint = if (read) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                    )
                }
            }
        }
        ReportButton("Reading", text?.title, id, Res.string.report_title_text)
        InfoButton(FeatureInfo.Reading)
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

/** The answer picked for each question of the text, by the question's number. */
private val ANSWERS = listSaver<Map<Int, String>, String>(
    save = { picked -> picked.map { (question, answer) -> "$question=$answer" } },
    restore = { saved -> saved.associate { it.substringBefore('=').toInt() to it.substringAfter('=') } },
)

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

/** How far down the page the line being read is brought when it has left it. */
private const val LINE_STANDS_AT = 0.25f

/** Down to the foot of the title at the head of a text or a page of one. */
private val TITLE_ROOM = 56.dp

/**
 * Keeps the paragraph at the top of the page while the device is turned or folded. A page has fewer
 * items above its paragraphs with the overview beside it, so the item's own number would lead to
 * another paragraph. [head] is how many there are now.
 */
private fun placeInText(head: Int): Saver<LazyListState, Any> = listSaver(
    save = { listOf(it.firstVisibleItemIndex - head, it.firstVisibleItemScrollOffset) },
    restore = { (paragraph, offset) -> if (paragraph < 0) LazyListState() else LazyListState(head + paragraph, offset) },
)
