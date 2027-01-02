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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.data.NotePage
import app.ouilearn.data.StudyDay
import app.ouilearn.data.currentZone
import app.ouilearn.ui.EntryRoute
import app.ouilearn.ui.NoteRoute
import app.ouilearn.ui.StudyRoute
import app.ouilearn.ui.components.BesideListWidth
import app.ouilearn.ui.components.ChipRows
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.MenuItem
import app.ouilearn.ui.components.MoreButton
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.PlaceRow
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.chipHeight
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.keptWithPage
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.platform.timeOfDay
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.note_beside_lesson
import app.ouilearn.ui.res.note_beside_page
import app.ouilearn.ui.res.note_beside_text
import app.ouilearn.ui.res.note_changed
import app.ouilearn.ui.res.note_changed_today
import app.ouilearn.ui.res.note_delete
import app.ouilearn.ui.res.note_pasted
import app.ouilearn.ui.res.note_pasted_today
import app.ouilearn.ui.res.note_words
import app.ouilearn.ui.res.note_written_with
import app.ouilearn.ui.res.study_practise_slipped
import app.ouilearn.ui.theme.LocalAccents
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import kotlin.time.Instant
import kotlinx.coroutines.flow.map
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Holds a note's editor for as long as its page is there. */
class NoteViewModel(private val open: OpenNotes, start: NoteStart, page: NotePage?, write: Boolean) : ViewModel() {
    val editor = open.editor(start, viewModelScope).also {
        it.page = page
        it.wantsFocus = write
    }

    override fun onCleared() = open.leave(editor)
}

/** The page that [route] was opened from, which what is written there belongs to. */
val NoteRoute.page: NotePage?
    get() {
        val kind = NoteLinkKind.entries.firstOrNull { it.name == pageKind } ?: return null
        return pageId?.let { NotePage(kind, it) }
    }

/** A note on a page of its own. */
@Composable
fun NoteScreen(route: NoteRoute, onBack: () -> Unit, onOpen: (Any) -> Unit, onFocus: (Boolean) -> Unit) {
    val open = LocalOpenNotes.current ?: return
    val vm = appViewModel(key = route.id) { NoteViewModel(open, NoteStart(route.id, route.title), route.page, route.write) }
    val editor = vm.editor
    LaunchedEffect(editor.note.isDeleted) { if (editor.note.isDeleted) onBack() }
    PageScaffold(topBar = { BackBar("", onBack) { NoteMenu(editor, open) } }) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize().padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.l)) {
            NotePanelOf(editor, onOpen, page = rememberPageName(route.page), onFocus = onFocus)
        }
    }
}

/** A note beside the list of notes, which has another open once this one is [onDeleted]. */
@Composable
internal fun NotePane(start: NoteStart, write: Boolean, onOpen: (Any) -> Unit, onDeleted: () -> Unit) {
    val open = LocalOpenNotes.current ?: return
    val vm = appViewModel(key = start.id) { NoteViewModel(open, start, null, write) }
    LaunchedEffect(vm.editor.note.isDeleted) { if (vm.editor.note.isDeleted) onDeleted() }
    Box(Modifier.fillMaxSize().imePadding().padding(Spacing.l).wrapContentWidth().widthIn(max = BesideListWidth)) {
        NotePanelOf(vm.editor, onOpen, buttons = { NoteMenu(vm.editor, open) })
    }
}

@Composable
private fun NoteMenu(editor: NoteEditor, open: OpenNotes) {
    val note = editor.note
    if (note.createdAt == null || note.isDeleted) return
    MoreButton(listOf(MenuItem(stringResource(Res.string.note_delete), "trash") { open.delete(editor) }))
}

@Composable
private fun NotePanelOf(
    editor: NoteEditor,
    onOpen: (Any) -> Unit,
    page: PageName? = null,
    buttons: @Composable RowScope.() -> Unit = {},
    onFocus: (Boolean) -> Unit = {},
) {
    // The page it was opened from is named under its title.
    val about = rememberAboutNote(editor.id, except = editor.page)
    Surface(
        color = LocalAccents.current.note,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
        border = panelOutline(),
        modifier = Modifier.fillMaxSize(),
    ) {
        NoteContents(
            editor,
            onOpenWord = { onOpen(EntryRoute(it)) },
            page = page,
            buttons = buttons,
            onFocus = onFocus,
            below = if (about.pages.isEmpty() && about.words.isEmpty()) null else ({ AboutNote(editor, about, onOpen) }),
        )
    }
}

/** The pages a note was written with, and the words added to the cards from it. */
private class About(val pages: List<PageName>, val words: List<Pair<String, String>>)

@Composable
private fun rememberAboutNote(id: String, except: NotePage?): About {
    val french = frenchUi()
    val pages = keptWithPage("note-pages:$id:$french", emptyList()) { data ->
        data.deck.notes.observePages(id).map { pages -> pages.mapNotNull { nameOf(it, data, french) } }
    }
    val words = keptWithPage("note-words:$id", emptyList()) { data ->
        data.deck.notes.observeWords(id).map { ids ->
            val entries = data.deck.getAll(ids)
            // A card of the learner's own can have been deleted since.
            ids.mapNotNull { word -> entries[word]?.let { word to (Articles.withArticle(it) ?: it.shownTerm()) } }
        }
    }
    val names = pages.filter { it.page != except }
    return remember(names, words) { About(names, words) }
}

@Composable
private fun ColumnScope.AboutNote(editor: NoteEditor, about: About, onOpen: (Any) -> Unit) {
    Column(Modifier.padding(top = Spacing.m, bottom = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
        if (about.pages.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                GroupHeading(stringResource(Res.string.note_written_with))
                Column(Modifier.background(MaterialTheme.colorScheme.background, MaterialTheme.shapes.medium)) {
                    about.pages.forEachIndexed { i, page ->
                        if (i > 0) PlaceDivider()
                        PlaceRow(page.icon, page.text(), page.about(), { onOpen(page.route) })
                    }
                }
            }
        }
        if (about.words.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                GroupHeading(stringResource(Res.string.note_words))
                ChipRows {
                    about.words.forEach { (id, term) ->
                        AssistChip(
                            onClick = { onOpen(EntryRoute(id)) },
                            modifier = Modifier.chipHeight(MaterialTheme.typography.bodyLarge.lineHeight, over = 6.dp),
                            label = { Text(saidInFrench(fr(term)), style = MaterialTheme.typography.bodyLarge.copy(fontFamily = LocalCardFont.current), modifier = Modifier.padding(vertical = 6.dp)) },
                        )
                    }
                    // At the end of the last line that has room for it.
                    Spacer(Modifier.weight(1f))
                    FilledTonalButton(
                        onClick = { onOpen(StudyRoute(words = about.words.joinToString(",") { it.first })) },
                        shapes = pressShapes(),
                        border = panelOutline(),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(pluralStringResource(Res.plurals.study_practise_slipped, about.words.size, about.words.size), textAlign = TextAlign.Center) }
                }
            }
        }
        val open = LocalOpenNotes.current
        val last = about.pages.lastOrNull { it.page.kind != NoteLinkKind.Tense && it.page.kind != NoteLinkKind.Ending }
        if (open != null && last != null && LocalWideLayout.current) {
            val label = when (last.page.kind) {
                NoteLinkKind.Lesson -> Res.string.note_beside_lesson
                NoteLinkKind.Reading -> Res.string.note_beside_text
                else -> Res.string.note_beside_page
            }
            NoteAction(stringResource(label), {
                open.openBeside(NoteStart(editor.id), last.page)
                onOpen(last.route)
            })
        }
    }
}

@Composable
internal fun lastChanged(changed: Long, pasted: Boolean): String {
    val hour = appContainer().settingsState.value?.dayStartHour ?: return ""
    val day = StudyDay(hour)
    val today = day.date(changed) == day.date(nowMillis())
    if (pasted) return if (today) stringResource(Res.string.note_pasted_today) else stringResource(Res.string.note_pasted, noteDay(changed, alone = false))
    if (!today) return stringResource(Res.string.note_changed, noteDay(changed, alone = false))
    val time = Instant.fromEpochMilliseconds(changed).toLocalDateTime(currentZone())
    return stringResource(Res.string.note_changed_today, timeOfDay(time.hour * 60 + time.minute))
}
