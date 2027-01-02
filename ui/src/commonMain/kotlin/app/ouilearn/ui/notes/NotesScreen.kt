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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.notes.NoteSearch
import app.ouilearn.core.notes.noteFirstLine
import app.ouilearn.core.notes.noteStart
import app.ouilearn.data.DataServices
import app.ouilearn.data.StudyDay
import app.ouilearn.ui.EntryRoute
import app.ouilearn.ui.NoteRoute
import app.ouilearn.ui.WordPane
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.ListBesidePage
import app.ouilearn.ui.components.MenuItem
import app.ouilearn.ui.components.MoreButton
import app.ouilearn.ui.components.OpenRowStaysInView
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SearchField
import app.ouilearn.ui.components.SearchInBar
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TabPageList
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.moving
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressInList
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberRowMotion
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.platform.rememberFullDay
import app.ouilearn.ui.platform.weekStart
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.notes_earlier
import app.ouilearn.ui.res.notes_empty
import app.ouilearn.ui.res.notes_last_week
import app.ouilearn.ui.res.notes_new
import app.ouilearn.ui.res.notes_search
import app.ouilearn.ui.res.notes_take
import app.ouilearn.ui.res.notes_title
import app.ouilearn.ui.res.progress_week
import app.ouilearn.ui.res.search_none
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalAccents
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.wordInPane
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** A line of My notes: a free note, or with [entryId] the note on that word, whose name is the word. */
data class NoteLine(val id: String, val title: String, val text: String, val changed: Long, val entryId: String? = null, val french: Boolean = false, val created: Long? = null)

/** The notes of all kinds, the last changed first. It reads the card of every word with a note, so it stays off the main thread. */
fun DataServices.noteLines() = combine(deck.notes.observeFree(), deck.notes.observeOnWords()) { free, onWords ->
    deckReady.first { it }
    val entries = deck.getAll(onWords.map { it.entryId })
    val lines = free.filter { it.title.isNotBlank() || it.text.isNotBlank() }.map { NoteLine(it.id, it.title, it.text, it.updatedAt, french = it.kind == NoteKind.Kept.name, created = it.createdAt) } +
        onWords.mapNotNull { note ->
            entries[note.entryId]?.let { NoteLine(it.id, Articles.withArticle(it) ?: it.shownTerm(), note.text, note.updatedAt, entryId = it.id, french = true) }
        }
    lines.sortedByDescending { it.changed }
}.flowOn(Dispatchers.Default)

/** What to call a note in few words: its name, or its first line while its name is only the day it was made. */
@Composable
fun NoteLine.shortName(): String {
    val name = rememberFullDay()
    val hour = appContainer().settingsState.collectAsStateWithLifecycle().value?.dayStartHour ?: 0
    val unnamed = title.isBlank() || created?.let { isNameOfDay(title, name(StudyDay(hour).date(it))) } == true
    return if (unnamed) noteFirstLine(text).ifEmpty { title } else if (french) fr(title) else title
}

/** Fewer notes than this are all in sight, or nearly, without a search. */
private const val SEARCH_FROM = 6

/** The [lines] that [query] leaves of [total] notes. */
data class NotesUi(val query: String, val lines: List<NoteLine>, val total: Int)

class NotesViewModel(data: DataServices) : ViewModel() {
    private val typed = MutableStateFlow("")
    val query: StateFlow<String> = typed.asStateFlow()

    /** What [found] was searched for, and the notes that search has found. */
    private var searched = ""
    private val found = HashSet<String>()

    val state: StateFlow<NotesUi?> = combine(data.noteLines(), typed) { lines, query ->
        val search = NoteSearch(query)
        if (query != searched) {
            searched = query
            found.clear()
        }
        // A note stays in the results while it is written in, also once the words looked for have gone from it.
        lines.filterTo(ArrayList()) { it.id in found || search.matches(it.title, it.text) }.let { results ->
            if (!search.isEmpty) results.mapTo(found) { it.id }
            NotesUi(query, if (search.isEmpty) lines else results, lines.size)
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun search(query: String) {
        typed.value = query
    }
}

/** My notes: all of them in one column, with the open one beside it on a wide window. [wordPane] is the page of a word there. */
@Composable
fun NotesScreen(onBack: () -> Unit, onOpen: (Any) -> Unit, wordPane: WordPane?) {
    val vm = appViewModel { NotesViewModel(it) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val open = LocalOpenNotes.current
    val scope = rememberCoroutineScope()
    val name = rememberFullDay()
    val taking = rememberTakeNotes()
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    // A note just begun has no line in the list until something is written in it.
    var newTitle by rememberSaveable { mutableStateOf<String?>(null) }
    val lines = ui?.lines.orEmpty()
    // Once it is there, the search stays while the page is open: it doesn't go from under the cursor when a note is deleted.
    var searchable by rememberSaveable { mutableStateOf(false) }
    if (query.isNotEmpty() || (ui?.total ?: 0) >= SEARCH_FROM) SideEffect { searchable = true }
    val shown = chosen?.takeIf { id -> newTitle != null || lines.any { it.id == id } } ?: lines.firstOrNull()?.id

    ListBesidePage(
        open = shown,
        page = { id ->
            val line = lines.firstOrNull { it.id == id }
            if (line?.entryId != null && wordPane != null) {
                wordPane(wordInPane(line.entryId)) {}
            } else {
                NotePane(NoteStart(id, newTitle.takeIf { id == chosen }), write = newTitle != null && id == chosen, onOpen) {
                    newTitle = null
                    chosen = null
                }
            }
        },
        empty = ui?.total == 0,
    ) { beside ->
        val add: () -> Unit = {
            scope.launch {
                val start = open?.new(name) ?: return@launch
                if (beside) {
                    newTitle = start.title
                    chosen = start.id
                } else {
                    onOpen(NoteRoute(start.id, start.title, write = true))
                }
            }
        }
        ComeInWith(ready = ui != null)
        PageScaffold(
            topBar = {
                BackBar(stringResource(Res.string.notes_title), onBack) {
                    val label = stringResource(Res.string.notes_new)
                    BarButton(label, "plus", onClick = add) {
                        Tip(label) { IconButton(onClick = add) { Icon(Icons.Outlined.Add, contentDescription = label) } }
                    }
                    MoreButton(listOf(MenuItem(stringResource(Res.string.notes_take), "tray.and.arrow.down", taking::pick)))
                }
            },
        ) { padding ->
            // iOS keeps the field in its bar for as long as the page is open, so it needs its name before the first note too.
            val hint = stringResource(Res.string.notes_search)
            val inBar = SearchInBar(query, hint, vm::search)
            val now = ui ?: return@PageScaffold StillReading(padding)
            Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
                TakenNotice(taking, Modifier.padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.s))
                if (now.total == 0) {
                    NoNotes(add, wide = beside)
                    return@Column
                }
                if (!inBar && (searchable || now.total >= SEARCH_FROM)) {
                    SearchField(query, vm::search, hint, Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.xs))
                }
                if (now.lines.isEmpty()) {
                    Text(stringResource(Res.string.search_none, now.query.trim()), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Spacing.l))
                    return@Column
                }
                NoteList(now.lines, now.query, grouped = beside, open = shown.takeIf { beside }) { line ->
                    if (beside) {
                        line.entryId?.let { wordPane?.lookUp(wordInPane(it)) }
                        newTitle = null
                        chosen = line.id
                    } else {
                        onOpen(line.entryId?.let(::EntryRoute) ?: NoteRoute(line.id))
                    }
                }
            }
        }
    }
    TakeNotesDialogs(taking)
}

@Composable
private fun NoteList(lines: List<NoteLine>, query: String, grouped: Boolean, open: String?, onOpen: (NoteLine) -> Unit) {
    val list = rememberLazyListState()
    OpenRowStaysInView(list, open)
    val search = remember(query) { NoteSearch(query).takeUnless { it.isEmpty } }
    // The list keeps still while a search is typed, and as it is cleared.
    val last = remember { arrayOf(query) }
    val motion = rememberRowMotion().takeIf { query.isEmpty() && last[0].isEmpty() }
    SideEffect { last[0] = query }
    val day = StudyDay(appContainer().settingsState.collectAsStateWithLifecycle().value?.dayStartHour ?: 0)
    val firstDay = weekStart()
    val groups = if (grouped) lines.groupBy { weekOf(it.changed, day, firstDay) } else emptyMap()
    TabPageList(
        state = list,
        contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = tabPageBottom(Spacing.xl)),
        verticalArrangement = Arrangement.spacedBy(if (grouped) Spacing.xs else Spacing.s),
    ) {
        if (!grouped) {
            items(lines, key = { it.id }) { NoteCard(it, search, moving(motion), yellow = true) { onOpen(it) } }
            return@TabPageList
        }
        for ((week, notes) in groups) {
            item(key = "week-$week") { GroupHeading(stringResource(week.label), moving(motion).padding(top = Spacing.s, bottom = Spacing.xs)) }
            items(notes, key = { it.id }) { NoteCard(it, search, moving(motion), yellow = it.id == open, chosen = it.id == open) { onOpen(it) } }
        }
    }
}

private enum class Week(val label: StringResource) {
    This(Res.string.progress_week),
    Last(Res.string.notes_last_week),
    Earlier(Res.string.notes_earlier),
}

/** The calendar week [time] falls in, for a week that starts on [firstDay]. */
private fun weekOf(time: Long, day: StudyDay, firstDay: DayOfWeek): Week {
    val today = day.date(nowMillis())
    val start = today.minus((today.dayOfWeek.isoDayNumber - firstDay.isoDayNumber + 7) % 7, DateTimeUnit.DAY)
    val date = day.date(time)
    return if (date >= start) Week.This else if (date >= start.minus(7, DateTimeUnit.DAY)) Week.Last else Week.Earlier
}

/** One note in the list, with the line that [search] found in it. Beside the open note, only its own line is [yellow]. */
@Composable
private fun NoteCard(line: NoteLine, search: NoteSearch?, modifier: Modifier, yellow: Boolean, chosen: Boolean? = null, onClick: () -> Unit) {
    Surface(
        onClick = pressInList(chosen == true, onClick),
        color = if (yellow) LocalAccents.current.note else Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
        border = panelOutline().takeIf { yellow },
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp).semantics {
            role = Role.Button
            if (chosen != null) selected = chosen
        },
    ) {
        NoteCardText(line, search, small = chosen != null)
    }
}

@Composable
private fun NoteCardText(line: NoteLine, search: NoteSearch?, small: Boolean) {
    // A title has more room over its letters than the text under it has below.
    val lift = if (line.title.isBlank()) 0.dp else 2.dp
    Column(Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.m - lift, bottom = Spacing.m + lift), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        val start = search?.line(line.text) ?: noteStart(line.text, between = "\n")
        val title = line.title.ifBlank { start }
        EndOrUnder(
            end = { Text(noteDay(line.changed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp)) },
            under = 0.dp,
            alignment = Alignment.Top,
        ) {
            Text(
                if (line.french) fr(title) else title,
                style = if (small) MaterialTheme.typography.titleMedium else ExampleStyle.copy(fontFamily = LocalCardFont.current, fontWeight = FontWeight.SemiBold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (line.title.isNotBlank() && start.isNotEmpty()) {
            Text(start, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun NoNotes(onAdd: () -> Unit, wide: Boolean) {
    val scroll = rememberScrollState()
    ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.fillMaxSize()) {
        Column(
            Modifier.align(if (wide) Alignment.Center else Alignment.TopCenter).verticalScroll(scroll).padding(Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            if (wide) Icon(Icons.AutoMirrored.Outlined.StickyNote2, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
            Text(stringResource(Res.string.notes_empty), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 560.dp))
            Button(onClick = onAdd, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.notes_new)) }
        }
    }
}
