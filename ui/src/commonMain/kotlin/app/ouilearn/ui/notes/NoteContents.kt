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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.data.StudyDay
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.LocalPanes
import app.ouilearn.ui.components.NOTE_LETTERS
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.detailLine
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.insertAccent
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.pageFoot
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.tabLeavesField
import app.ouilearn.ui.platform.rememberFullDay
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.explicit_meaning
import app.ouilearn.ui.res.note_label
import app.ouilearn.ui.res.note_put_back
import app.ouilearn.ui.res.note_saved
import app.ouilearn.ui.res.note_text_hint
import app.ouilearn.ui.res.note_title_hint
import app.ouilearn.ui.res.note_title_too_long
import app.ouilearn.ui.res.note_too_long
import app.ouilearn.ui.res.note_unsaved
import app.ouilearn.ui.res.note_with
import app.ouilearn.ui.res.note_word_hint
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.res.word_in_cards
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalAccents
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/**
 * A note to read and write: its name, its text, and at its foot the word at the cursor and the keys for
 * the letters an English keyboard lacks. What is above the foot scrolls as one, with [below] after the
 * text. [buttons] stand beside the name, and [links] under the keys. Nothing here opens over the text.
 */
@Composable
fun NoteContents(
    editor: NoteEditor,
    onOpenWord: (String) -> Unit,
    modifier: Modifier = Modifier,
    page: PageName? = null,
    buttons: @Composable RowScope.() -> Unit = {},
    links: (@Composable () -> Unit)? = null,
    onFocus: (Boolean) -> Unit = {},
    below: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val note = editor.note
    val name = rememberFullDay()
    val hour = appContainer().settingsState.collectAsStateWithLifecycle().value?.dayStartHour
    SideEffect { editor.nameOfItsDay = if (hour == null) null else note.createdAt?.let { name(StudyDay(hour).date(it)) } }

    val textFocus = remember(editor) { FocusRequester() }
    val titleFocus = remember(editor) { FocusRequester() }
    var inTitle by remember(editor) { mutableStateOf(false) }
    var focused by remember(editor) { mutableStateOf(false) }
    // The letters show from when the cursor goes into the note until the focus leaves it: a click on one takes the cursor out.
    var writing by remember(editor) { mutableStateOf(false) }
    var lastInTitle by remember(editor) { mutableStateOf(false) }
    LaunchedEffect(editor, editor.wantsFocus, note.isRead) {
        if (!editor.wantsFocus || !note.isRead) return@LaunchedEffect
        editor.wantsFocus = false
        val _ = runCatching { textFocus.requestFocus() }
    }

    val ground = LocalAccents.current.note
    val scroll = rememberScrollState()
    val focusManager = LocalFocusManager.current
    val panes = LocalPanes.current
    BoxWithConstraints(modifier) {
        val foot = if (writing) footFor(maxHeight, maxWidth - Spacing.l * 2, links != null) else NoteFoot.Whole
        Column(
            // One group, or the focus would seem to leave the note on its way from the text to a key.
            // Esc gives the keys back to the page beside the note instead of leaving it. In My notes the
            // list is beside it, and Esc goes there as from every page beside a list.
            Modifier.fillMaxSize().onFocusChanged { if (!it.hasFocus) writing = false }.focusGroup().onPreviewKeyEvent { event ->
                (panes == null && (focused || inTitle) && event.key == Key.Escape && event.isPlainPress()).also { if (it) focusManager.clearFocus() }
            },
        ) {
            BoxWithConstraints(Modifier.weight(1f)) {
                val height = maxHeight
                var head by remember { mutableIntStateOf(0) }
                val density = LocalDensity.current
                ScrollCueBox(scroll, ground, Modifier.fillMaxSize(), showArrow = false) {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = Spacing.l)) {
                        Row(Modifier.onSizeChanged { head = it.height }, verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f).padding(top = Spacing.s)) {
                                TitleField(editor, Modifier.focusRequester(titleFocus).onFocusChanged {
                                    inTitle = it.isFocused
                                    if (inTitle) {
                                        writing = true
                                        lastInTitle = true
                                    }
                                    onFocus(inTitle || focused)
                                }) {
                                    val _ = runCatching { textFocus.requestFocus() }
                                }
                                StatusLine(editor, page)
                            }
                            // Their icons end where the text does.
                            Row(Modifier.offset(x = Spacing.m)) { buttons() }
                        }
                        TextField(
                            editor, height,
                            // The rest of the note, so that a tap anywhere in it writes. A little less, or rounding would make it scroll.
                            minHeight = if (below == null) (height - with(density) { head.toDp() } - Spacing.s - 1.dp).coerceAtLeast(LEAST_TEXT) else LEAST_TEXT * 2,
                            Modifier.focusRequester(textFocus).onFocusChanged {
                                focused = it.isFocused
                                if (focused) {
                                    editor.isWritten = true
                                    writing = true
                                    lastInTitle = false
                                }
                                onFocus(inTitle || focused)
                            },
                        )
                        below?.invoke(this)
                    }
                }
            }
            Column(Modifier.padding(start = Spacing.l, end = Spacing.l, bottom = if (links == null) Spacing.l else Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                if (note.beforeEmptied != null) {
                    NoteAction(stringResource(Res.string.note_put_back), editor::putBack)
                }
                editor.tooLong?.let { what ->
                    Text(
                        stringResource(if (what == TooLong.Text) Res.string.note_too_long else Res.string.note_title_too_long, grouped(what.limit)),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (foot <= NoteFoot.KeysInOneRow) Box(Modifier.pageFoot()) { WordLine(editor, onOpenWord) }
                if (writing && foot != NoteFoot.None) {
                    LetterKeys(oneRow = foot != NoteFoot.Whole) { letter ->
                        if (lastInTitle) editor.typeTitle(insertAccent(editor.title, letter)) else editor.type(insertAccent(editor.text, letter))
                        val _ = runCatching { (if (lastInTitle) titleFocus else textFocus).requestFocus() }
                    }
                }
                links?.invoke()
            }
        }
    }
}

private val LEAST_TEXT = 96.dp

/** What the foot of a note keeps while a phone's keyboard leaves little of the page: less from each one to the next. */
private enum class NoteFoot { Whole, KeysInOneRow, OnlyKeys, None }

/** The most of the foot that leaves three lines to write in, on a note this [high] and with keys this [wide]. */
@Composable
private fun footFor(high: Dp, wide: Dp, links: Boolean): NoteFoot = with(LocalDensity.current) {
    val room = high - (TEXT_LINE * 3).toDp() - if (links) 52.dp else Spacing.l
    val keys = KEY_HEIGHT * keyScale() + Spacing.s
    // Its two lines, and the button under them when the text is large.
    val word = if (largeText()) 68.sp.toDp() + 72.dp else WORD_LINE + Spacing.s
    val rows = (NOTE_LETTERS.size + keysInRow(wide) - 1) / keysInRow(wide)
    when {
        room >= word + keys * rows -> NoteFoot.Whole
        room >= word + keys -> NoteFoot.KeysInOneRow
        room >= keys -> NoteFoot.OnlyKeys
        else -> NoteFoot.None
    }
}

/** A line to press in a note, whose letters start or, at the [end] of a row, stop where the note's text does. */
@Composable
internal fun NoteAction(text: String, onClick: () -> Unit, end: Boolean = false) =
    TextButton(
        onClick = onClick,
        shapes = pressShapes(),
        contentPadding = PaddingValues(horizontal = Spacing.m),
        modifier = Modifier.offset(x = if (end) Spacing.m else -Spacing.m).heightIn(min = 48.dp),
    ) { Text(text) }

@Composable
private fun TitleField(editor: NoteEditor, modifier: Modifier, onDone: () -> Unit) {
    val hint = stringResource(Res.string.note_title_hint)
    val style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    BasicTextField(
        value = editor.title,
        onValueChange = editor::typeTitle,
        // It has several lines for a long name, so without these Tab and Enter would write into it.
        modifier = modifier.tabLeavesField().onPreviewKeyEvent { event ->
            (event.isPlainPress() && (event.key == Key.Enter || event.key == Key.NumPadEnter)).also { if (it) onDone() }
        }.fillMaxWidth(),
        readOnly = !editor.note.isRead || editor.note.isDeleted,
        textStyle = style,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = false, imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = { onDone() }),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { field -> Hinted(editor.title.text.isEmpty(), hint, name = hint, style) { field() } },
    )
}

@Composable
private fun Hinted(empty: Boolean, hint: String, name: String, style: androidx.compose.ui.text.TextStyle, field: @Composable () -> Unit) {
    // Once something is written the hint is gone, and with it the field's name for a screen reader.
    Box(if (empty) Modifier else Modifier.semantics { contentDescription = name }) {
        if (empty) Text(hint, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
        field()
    }
}

/** Where the note is being written, and whether it is saved. */
@Composable
private fun StatusLine(editor: NoteEditor, page: PageName?) {
    val unsaved by appContainer().unsaved.collectAsStateWithLifecycle()
    val note = editor.note
    val saved = when {
        note.createdAt == null && note.isSaved -> null
        !note.isSaved && unsaved -> stringResource(Res.string.note_unsaved)
        note.createdAt == null -> null
        else -> stringResource(Res.string.note_saved)
    }
    val pasted = note.kind == NoteKind.Pasted
    val changed = if (pasted) note.createdAt else note.changedAt
    val line = when {
        page != null -> detailLine(stringResource(Res.string.note_with, page.text()), saved)
        // On its own page a saved note says when, which says that it is saved.
        changed != null && note.isSaved -> lastChanged(changed, pasted)
        else -> detailLine(null, saved)
    }
    // Kept while it is empty, so the text doesn't move once the first letter is saved.
    Text(line.ifEmpty { " " }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun TextField(editor: NoteEditor, viewport: Dp, minHeight: Dp, modifier: Modifier) {
    val style = ExampleStyle.copy(fontFamily = LocalCardFont.current, lineHeight = TEXT_LINE, color = MaterialTheme.colorScheme.onSurface)
    val marked = LocalAccents.current.noteKey
    val word = editor.word?.takeIf { it.text == editor.text.text }?.found
    val transformation = remember(word?.start, word?.end, marked) {
        VisualTransformation { text ->
            val spans = if (word == null || word.end > text.length) emptyList() else listOf(AnnotatedString.Range(SpanStyle(background = marked), word.start, word.end))
            TransformedText(AnnotatedString(text.text, text.spanStyles + spans, text.paragraphStyles), OffsetMapping.Identity)
        }
    }
    val inView = remember { BringIntoViewRequester() }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var focused by remember { mutableStateOf(false) }
    // The keyboard takes room from the note after the tap that brought it up, and mustn't cover the line tapped.
    LaunchedEffect(viewport) {
        val shown = layout ?: return@LaunchedEffect
        if (focused) inView.bringIntoView(shown.getCursorRect(editor.text.selection.end.coerceAtMost(shown.layoutInput.text.length)))
    }
    BasicTextField(
        value = editor.text,
        onValueChange = editor::type,
        modifier = modifier.tabLeavesField().onFocusChanged { focused = it.isFocused }.fillMaxWidth().padding(top = Spacing.s).heightIn(min = minHeight).bringIntoViewRequester(inView),
        readOnly = !editor.note.isRead || editor.note.isDeleted,
        textStyle = style,
        // Half of what is written here is French, which an English keyboard would correct into English.
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = false),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        visualTransformation = transformation,
        onTextLayout = { layout = it },
        decorationBox = { field -> Hinted(editor.text.text.isEmpty() && editor.note.isRead, stringResource(Res.string.note_text_hint), stringResource(Res.string.note_label), style) { field() } },
    )
}

/**
 * The word at the cursor, its meaning, and the way into the learner's cards. The line keeps its place
 * while there is no word. A screen reader finds it here but isn't told of each word the cursor meets.
 */
@Composable
private fun WordLine(editor: NoteEditor, onOpenWord: (String) -> Unit) {
    val word = editor.word
    Surface(color = MaterialTheme.colorScheme.background, shape = MaterialTheme.shapes.medium, border = panelOutline(), modifier = Modifier.fillMaxWidth()) {
        if (word == null) {
            Box(Modifier.heightIn(min = WORD_LINE).padding(horizontal = Spacing.m, vertical = Spacing.s), contentAlignment = Alignment.CenterStart) {
                Text(stringResource(pointerWording(Res.string.note_word_hint)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Surface
        }
        val about: @Composable (Modifier) -> Unit = { modifier ->
            val opens = if (word.found.word.grammar) Modifier else Modifier.clickable(role = Role.Button) { onOpenWord(word.found.word.id) }
            Column(modifier.clip(MaterialTheme.shapes.small).then(opens).heightIn(min = 48.dp).padding(horizontal = Spacing.s, vertical = Spacing.xs), verticalArrangement = Arrangement.Center) {
                Text(
                    saidInFrench(fr(if (word.found.guessed) "${word.term} ?" else word.term)),
                    style = ExampleStyle.copy(fontFamily = LocalCardFont.current),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val explicit = word.explicit.takeIf { it.isNotEmpty() }?.joinToString("; ") { en(it) }
                val meanings = listOfNotNull(en(word.meaning), explicit?.let { stringResource(Res.string.explicit_meaning, it) })
                meanings.forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3 - meanings.size, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val cards: @Composable () -> Unit = {
            when {
                word.canAdd -> FilledTonalButton(onClick = { editor.add(word) }, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.word_add), textAlign = TextAlign.Center)
                }
                word.inCards -> Text(
                    stringResource(Res.string.word_in_cards),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = if (largeText()) Modifier else Modifier.padding(horizontal = Spacing.s),
                )
            }
        }
        if (largeText()) {
            Column(Modifier.padding(Spacing.xs)) {
                about(Modifier.fillMaxWidth())
                Box(Modifier.padding(start = Spacing.s, end = Spacing.s, bottom = Spacing.s)) { cards() }
            }
        } else {
            // On a small phone a long word needs the whole line, and the button then goes under it.
            EndOrUnder(
                end = { if (word.canAdd || word.inCards) Box(Modifier.padding(start = Spacing.s)) { cards() } },
                modifier = Modifier.fillMaxWidth().heightIn(min = WORD_LINE).padding(start = Spacing.xs, end = Spacing.s, top = Spacing.xs, bottom = Spacing.xs),
                gap = 0.dp,
            ) { about(Modifier.fillMaxWidth()) }
        }
    }
}

private val WORD_LINE = 60.dp
private val TEXT_LINE = 27.sp

/**
 * The letters with accents and the quotation marks, in as many equal rows as they need: one where there
 * is room. [oneRow] keeps them in one that moves sideways, where the keyboard leaves no height for more.
 */
@Composable
private fun LetterKeys(oneRow: Boolean, onKey: (String) -> Unit) {
    BoxWithConstraints {
        val scale = keyScale()
        val inRow = keysInRow(maxWidth)
        if (oneRow && inRow < NOTE_LETTERS.size) {
            // Half a key at the edge shows that there are more.
            val width = (maxWidth + KEY_GAP) / (((maxWidth + KEY_GAP) / (KEY_WIDTH * scale * 1.2f + KEY_GAP)).toInt() + 0.5f) - KEY_GAP
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
                NOTE_LETTERS.forEach { LetterKey(it, Modifier.width(width), onKey) }
            }
            return@BoxWithConstraints
        }
        Column(verticalArrangement = Arrangement.spacedBy(KEY_GAP)) {
            NOTE_LETTERS.chunked(inRow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) {
                    row.forEach { LetterKey(it, Modifier.weight(1f), onKey) }
                    repeat(inRow - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun LetterKey(letter: String, modifier: Modifier, onKey: (String) -> Unit) {
    Surface(
        onClick = { onKey(letter) },
        color = LocalAccents.current.noteKey,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.small,
        border = panelOutline(),
        modifier = modifier.semantics { role = Role.Button },
    ) {
        Box(Modifier.height(KEY_HEIGHT * keyScale()), contentAlignment = Alignment.Center) { Text(letter, style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun keyScale(): Float = if (largeText()) 1.4f else 1f

@Composable
private fun keysInRow(width: Dp): Int {
    val scale = keyScale()
    return listOf(NOTE_LETTERS.size, NOTE_LETTERS.size / 2).firstOrNull { (width + KEY_GAP) / it - KEY_GAP >= KEY_WIDTH * scale } ?: (NOTE_LETTERS.size / 3 + 1)
}

private val KEY_GAP = 6.dp
private val KEY_WIDTH = 32.dp
private val KEY_HEIGHT = 42.dp
