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

package app.ouilearn.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.data.NotePage
import app.ouilearn.data.RailSide
import app.ouilearn.ui.EntryRoute
import app.ouilearn.ui.Navigator
import app.ouilearn.ui.NoteRoute
import app.ouilearn.ui.NotesRoute
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.LocalFold
import app.ouilearn.ui.components.MenuItem
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.OverviewPageWidth
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.openness
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.tabletScreen
import app.ouilearn.ui.platform.rememberFullDay
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.note_all
import app.ouilearn.ui.res.note_expand
import app.ouilearn.ui.res.note_label
import app.ouilearn.ui.res.notes_new
import app.ouilearn.ui.theme.LocalAccents
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Where a note opens from a page. */
enum class NotePlace {
    /** In a panel beside the page, away from the tabs. */
    Beside,

    /** Over the lower half of a tablet held upright, with the page above it. */
    Below,

    /** On a page of its own, with the way back to the line the learner was at. */
    OwnPage,
}

/**
 * Where a note opens from a page in a window [width] by [height]. The page needs [least] beside the note,
 * and both grow with the letters ([scale]), so with large text a note can have a page of its own even in
 * a wide window.
 */
internal fun notePlace(width: Dp, height: Dp, wide: Boolean, tablet: Boolean, scale: Float, least: Dp): NotePlace = when {
    !wide -> NotePlace.OwnPage
    width >= OverviewPageWidth && width - (NOTE_WIDTH + NOTE_GAP) * scale >= least * scale -> NotePlace.Beside
    tablet && height > width && height >= TALL * scale -> NotePlace.Below
    else -> NotePlace.OwnPage
}

/** What the button for a note in a page's bar works with. */
@Stable
class NoteFrameState internal constructor(val place: NotePlace, internal val nav: Navigator) {
    /** The page the learner has in front of them: a page of its own, or the one beside a list. */
    internal var page by mutableStateOf<NotePage?>(null)
}

private val LocalNoteFrame = compositionLocalOf<NoteFrameState?> { null }

/**
 * A page that can have a note beside it, in the room its overview has at other times: whether the note is
 * [open], and how wide the page is without it ([whole]).
 */
class NoteBeside(val open: Boolean, val whole: Dp)

/** Null where a note has no place beside the page. */
val LocalNoteBeside = compositionLocalOf<NoteBeside?> { null }

/** The least room a page to read keeps beside a note, at the usual text size. */
val READING_LEAST = 540.dp
private val NOTE_WIDTH = 368.dp
private val NOTE_GAP = 20.dp
private val TALL = 760.dp

/** A note over the lower half keeps at least this much, however little the keyboard leaves. */
private val NOTE_LEAST = 240.dp

/**
 * [content], a page that can have a note, with the note that is open beside it or over its lower half,
 * where there is room. Its [WriteNoteButton] opens and closes the note, which stays open on the next
 * such page. [least] is the room the page needs beside a note.
 */
@Composable
fun NoteFrame(nav: Navigator, least: Dp = READING_LEAST, content: @Composable () -> Unit) {
    val open = LocalOpenNotes.current
    if (open == null) {
        content()
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val scale = readingScale()
        val place = notePlace(maxWidth, maxHeight, LocalWideLayout.current, tabletScreen(), scale, least)
        val state = remember(place, nav) { NoteFrameState(place, nav) }
        val editor = open.beside
        // Only the page in front: on iOS the pages under it stay as they are.
        LifecycleResumeEffect(editor, state.page) {
            state.page?.let { editor?.page = it }
            onPauseOrDispose {}
        }
        LaunchedEffect(editor?.note?.isDeleted) { if (editor?.note?.isDeleted == true) open.closeBeside() }
        val shown = editor != null && place != NotePlace.OwnPage
        // The panel keeps what it held while it slides away.
        var held by remember { mutableStateOf(editor) }
        if (editor != null) held = editor
        val way = openness(shown, "note open")
        val onRight = appContainer().settingsState.collectAsStateWithLifecycle().value?.railSide != RailSide.Right
        val width = NOTE_WIDTH * scale
        // A device folded while the note is being written has no room for it here, and it goes on as a page.
        var writing by remember { mutableStateOf(false) }
        val wasWriting = remember(place) { writing }
        LaunchedEffect(place) {
            val note = open.beside?.takeIf { wasWriting } ?: return@LaunchedEffect
            // Beside the page and under it, the note has a field of its own, so the cursor goes along.
            if (place == NotePlace.OwnPage) goOnAsPage(note, open, nav, write = true) else note.wantsFocus = true
        }
        var part by remember { mutableFloatStateOf(HALF) }
        // The page and the note share what the keyboard leaves, so that both can still be read.
        val keyboard = if (shown && place == NotePlace.Below) WindowInsets.ime.asPaddingValues().calculateBottomPadding() else 0.dp
        val free = (maxHeight - keyboard).coerceAtLeast(0.dp)
        val height = (free * part).coerceAtLeast(minOf(NOTE_LEAST, free))
        // Read while the page is laid out, so that nothing else is worked out again as the note slides.
        val leaves = Modifier.layout { measurable, constraints ->
            val full = if (place == NotePlace.OwnPage) 0.dp else if (place == NotePlace.Below) height else width + NOTE_GAP
            val taken = (full * way.value.coerceIn(0f, 1f) + keyboard).roundToPx()
            val page = measurable.measure(if (place == NotePlace.Below) constraints.offset(vertical = -taken) else constraints.offset(horizontal = -taken))
            layout(constraints.maxWidth, constraints.maxHeight) { page.place(if (place == NotePlace.Beside && !onRight) taken else 0, 0) }
        }
        val room = if (shown && place == NotePlace.Below) leaves.consumeWindowInsets(WindowInsets.ime) else leaves
        val whole = maxWidth
        val beside = remember(shown, place, whole) { NoteBeside(shown, whole).takeIf { place == NotePlace.Beside } }
        // Beside a note the page has less than the window, and the fold is no longer in the middle of it.
        val fold = LocalFold.current.takeUnless { shown }
        CompositionLocalProvider(LocalNoteFrame provides state, LocalNoteBeside provides beside, LocalFold provides fold) {
            Box(Modifier.fillMaxSize().then(room)) { content() }
        }
        val note = held ?: return@BoxWithConstraints
        if (place == NotePlace.OwnPage || (!shown && way.value == 0f)) return@BoxWithConstraints
        val away = with(LocalDensity.current) { (if (place == NotePlace.Below) height else width + NOTE_GAP).toPx() }
        val slides = Modifier.graphicsLayer {
            val by = away * (1f - way.value)
            if (place == NotePlace.Below) translationY = by else translationX = if (onRight) by else -by
        }.semantics {
            isTraversalGroup = true
            traversalIndex = 1f
        }.onFocusChanged { writing = it.hasFocus }
        if (place == NotePlace.Beside) {
            Surface(
                color = LocalAccents.current.note,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = MaterialTheme.shapes.large,
                border = panelOutline(),
                modifier = Modifier
                    .align(if (onRight) AbsoluteAlignment.TopRight else AbsoluteAlignment.TopLeft)
                    .then(slides)
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .imePadding()
                    .padding(start = if (onRight) 0.dp else NOTE_GAP, end = if (onRight) NOTE_GAP else 0.dp, top = Spacing.s, bottom = NOTE_GAP)
                    .width(width)
                    .fillMaxHeight(),
            ) { OpenNote(note, open, nav) }
        } else {
            Surface(
                color = LocalAccents.current.note,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = CornerSize(0.dp), bottomEnd = CornerSize(0.dp)),
                border = panelOutline(),
                modifier = Modifier.align(Alignment.BottomCenter).then(slides).fillMaxWidth().imePadding().height(height),
            ) {
                Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                    Handle(free, part, onPart = { part = it }) {
                        part = when {
                            part > MIDDLE_TO_TOP -> MOST
                            part < CLOSES -> HALF.also { open.closeBeside() }
                            else -> HALF
                        }
                    }
                    OpenNote(note, open, nav)
                }
            }
        }
    }
}

private const val HALF = 0.5f
private const val MOST = 0.85f
private const val MIDDLE_TO_TOP = 0.66f
private const val CLOSES = 0.33f

/** The grip that makes the note over a tablet's lower half taller, or closes it. Its cross does the same for a screen reader. */
@Composable
private fun Handle(tall: Dp, part: Float, onPart: (Float) -> Unit, onLetGo: () -> Unit) {
    val whole = with(LocalDensity.current) { tall.toPx() }
    val now by rememberUpdatedState(part)
    val drag = rememberDraggableState { by -> onPart((now - by / whole).coerceIn(0.2f, MOST)) }
    Box(
        Modifier.fillMaxWidth().height(24.dp).draggable(drag, Orientation.Vertical, onDragStopped = { onLetGo() }).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(width = 36.dp, height = 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), CircleShape))
    }
}

/** Opens the note [editor] has beside a page on a page of its own instead, with the cursor in its text to [write] on. */
private fun goOnAsPage(editor: NoteEditor, open: OpenNotes, nav: Navigator, write: Boolean = false) {
    open.closeBeside(elsewhere = true)
    nav.open(NoteRoute(editor.id, editor.note.title.takeIf { editor.note.createdAt == null }, editor.page?.kind?.name, editor.page?.id, write))
}

/** The note beside a page or over its lower half. */
@Composable
private fun OpenNote(editor: NoteEditor, open: OpenNotes, nav: Navigator) {
    val scope = rememberCoroutineScope()
    val name = rememberFullDay()
    NoteContents(
        editor,
        onOpenWord = { nav.open(EntryRoute(it)) },
        page = rememberPageName(editor.page),
        buttons = {
            val expand = stringResource(Res.string.note_expand)
            Tip(expand) {
                IconButton(onClick = { goOnAsPage(editor, open, nav) }) { Icon(Icons.Outlined.OpenInFull, contentDescription = expand) }
            }
            val close = stringResource(Res.string.action_close)
            Tip(close) { IconButton(onClick = { open.closeBeside() }) { Icon(Icons.Outlined.Close, contentDescription = close) } }
        },
        links = {
            Row(Modifier.fillMaxWidth()) {
                NoteAction(stringResource(Res.string.note_all), { nav.open(NotesRoute) })
                Box(Modifier.weight(1f))
                NoteAction(stringResource(Res.string.notes_new), { scope.launch { open.openBeside(open.new(name), editor.page) } }, end = true)
            }
        },
    )
}

/** Opens a note that a page lists where its own notes open: beside the page if there is room, or else with [onOpen]. */
@Composable
internal fun rememberNoteOpener(onOpen: (Any) -> Unit): (String) -> Unit {
    val frame = LocalNoteFrame.current
    val open = LocalOpenNotes.current
    val latest by rememberUpdatedState(onOpen)
    return remember(frame, open) {
        { id -> if (frame == null || open == null || frame.place == NotePlace.OwnPage) latest(NoteRoute(id)) else open.openBeside(NoteStart(id), frame.page, write = false) }
    }
}

/**
 * The button in the bar of [page] that opens the note the learner wrote today, or a new one, and closes
 * it again. What they write goes with the page.
 */
@Composable
fun WriteNoteButton(page: NotePage) {
    val beside = LocalNoteFrame.current?.let { it.place != NotePlace.OwnPage } ?: return
    val (shown, press) = rememberWriteNote(page) ?: return
    val label = stringResource(Res.string.note_label)
    BarButton(label, "note.text", onClick = press, on = shown) {
        Tip(label) {
            if (beside) {
                IconToggleButton(checked = shown, onCheckedChange = { press() }) { Icon(Icons.AutoMirrored.Outlined.StickyNote2, contentDescription = label) }
            } else {
                IconButton(onClick = press) { Icon(Icons.AutoMirrored.Outlined.StickyNote2, contentDescription = label) }
            }
        }
    }
}

/** The same in the ⋮ menu of a page whose bar has no room for the button. */
@Composable
fun writeNoteItem(page: NotePage): MenuItem? = rememberWriteNote(page)?.let { (_, press) -> MenuItem(stringResource(Res.string.note_label), "note.text", press) }

/**
 * Opens the note the learner wrote today, or a new one, on the page it is given: a part of a page that has notes
 * of its own, such as a tense. It opens where the page's own note does. [onOpen] opens a page. Null where there are no notes.
 */
@Composable
fun rememberNoteWriter(onOpen: (Any) -> Unit): ((NotePage) -> Unit)? {
    val frame = LocalNoteFrame.current ?: return null
    val open = LocalOpenNotes.current ?: return null
    // The button can be in a sheet that closes as the note opens.
    val scope = appContainer().scope
    val name = rememberFullDay()
    val latest by rememberUpdatedState(onOpen)
    return { page ->
        scope.launch {
            val start = open.today(name)
            if (frame.place == NotePlace.OwnPage) {
                latest(NoteRoute(start.id, start.title, page.kind.name, page.id, write = true))
            } else {
                frame.page = page
                open.openBeside(start, page)
            }
        }
    }
}

/** Whether the note is open beside [page], and what opens and closes it. */
@Composable
private fun rememberWriteNote(page: NotePage): Pair<Boolean, () -> Unit>? {
    val frame = LocalNoteFrame.current ?: return null
    val open = LocalOpenNotes.current ?: return null
    DisposableEffect(frame, page) {
        frame.page = page
        onDispose { if (frame.page == page) frame.page = null }
    }
    val scope = rememberCoroutineScope()
    val name = rememberFullDay()
    val beside = frame.place != NotePlace.OwnPage
    val shown = beside && open.beside != null
    var opening by remember { mutableStateOf(false) }
    val press: () -> Unit = {
        if (shown) {
            open.closeBeside()
        } else if (!opening) {
            opening = true
            scope.launch {
                try {
                    val start = open.today(name)
                    if (beside) frame.page = page
                    if (beside) open.openBeside(start, page) else frame.nav.open(NoteRoute(start.id, start.title, page.kind.name, page.id, write = true))
                } finally {
                    opening = false
                }
            }
        }
    }
    return shown to press
}
