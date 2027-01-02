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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.notes.noteFirstLine
import app.ouilearn.core.notes.noteStart
import app.ouilearn.core.text.VerbTense
import app.ouilearn.core.whichtense.TenseGroup
import app.ouilearn.data.DataServices
import app.ouilearn.data.NotePage
import app.ouilearn.data.StudyDay
import app.ouilearn.data.db.FreeNoteEntity
import app.ouilearn.data.isOwnText
import app.ouilearn.ui.CompareTensesRoute
import app.ouilearn.ui.ConjugationRoute
import app.ouilearn.ui.EntryRoute
import app.ouilearn.ui.GenderRoute
import app.ouilearn.ui.GrammarWordRoute
import app.ouilearn.ui.LessonRoute
import app.ouilearn.ui.MistakeRoute
import app.ouilearn.ui.ReadingRoute
import app.ouilearn.ui.SituationRoute
import app.ouilearn.ui.WhichTenseRoute
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.PlaceRow
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.detailLine
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.keptWithPage
import app.ouilearn.ui.components.shownAtFirst
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.platform.DateStyle
import app.ouilearn.ui.platform.DayNameStyle
import app.ouilearn.ui.platform.dayName
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.platform.rememberDateFormatter
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.compare_tenses_title
import app.ouilearn.ui.res.conj_title
import app.ouilearn.ui.res.gender_title
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.grammar_word_tag
import app.ouilearn.ui.res.lesson_kind
import app.ouilearn.ui.res.nav_today
import app.ouilearn.ui.res.note_kind_mistake
import app.ouilearn.ui.res.note_kind_situation
import app.ouilearn.ui.res.note_kind_text
import app.ouilearn.ui.res.note_kind_word
import app.ouilearn.ui.res.notes_on_page
import app.ouilearn.ui.res.search_show_all
import app.ouilearn.ui.res.which_tense_title
import app.ouilearn.ui.whichtense.COMPARE_NOTES
import app.ouilearn.ui.whichtense.title
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What a page that a note belongs to is called, and how to get there. */
class PageName(
    val page: NotePage,
    private val title: String,
    private val asWritten: Boolean,
    val icon: ImageVector,
    private val kind: StringResource,
    val route: Any,
    private val level: Level? = null,
    private val point: String? = null,
) {
    /** What kind of page it is, with its level and grammar point if it has them: "Lesson · A2 · object pronouns". */
    @Composable
    fun about(): String = detailLine(stringResource(kind), level?.name, point?.let { fr(it) })

    @Composable
    fun text(): String {
        val tense = tense(page)
        val group = if (page.kind == NoteLinkKind.Tense) TenseGroup.of(page.id) else null
        return if (tense != null) tenseLabel(tense) else if (group != null) stringResource(group.title) else if (page.kind == NoteLinkKind.Tense) stringResource(Res.string.compare_tenses_title) else if (asWritten) title else fr(title)
    }
}

private fun tense(page: NotePage): VerbTense? = if (page.kind == NoteLinkKind.Tense) VerbTense.entries.firstOrNull { it.name == page.id } else null

/** The names of [pages], without those that the app no longer has. Null until they are read. */
@Composable
fun rememberPageNames(pages: List<NotePage>): List<PageName>? {
    val data = appContainer()
    val french = frenchUi()
    val names by produceState<List<PageName>?>(null, pages, french) { value = pages.mapNotNull { nameOf(it, data, french) } }
    return names
}

@Composable
fun rememberPageName(page: NotePage?): PageName? = rememberPageNames(listOfNotNull(page))?.firstOrNull { it.page == page }

internal suspend fun nameOf(page: NotePage, data: DataServices, french: Boolean): PageName? = when (page.kind) {
    NoteLinkKind.Lesson -> data.content.lessons().lessons.firstOrNull { it.id == page.id }?.let {
        PageName(page, it.title(french), false, Icons.Outlined.School, Res.string.lesson_kind, LessonRoute(it.id, lookedAt = true), it.level, data.content.grammarPoints().of(it.id)?.name(french)?.replaceFirstChar(Char::lowercase))
    }
    NoteLinkKind.Reading -> (if (isOwnText(page.id)) data.texts.get(page.id) else data.content.reading().texts.firstOrNull { it.id == page.id })?.let {
        PageName(page, it.title, false, Icons.Outlined.AutoStories, Res.string.note_kind_text, ReadingRoute(it.id), if (it.own == null) it.level else it.own?.level)
    }
    NoteLinkKind.Situation -> data.content.situations().firstOrNull { it.id == page.id }?.let {
        PageName(page, it.title(french), false, Icons.Outlined.QuestionAnswer, Res.string.note_kind_situation, SituationRoute(it.id))
    }
    NoteLinkKind.Mistake -> data.content.mistakes().mistakes.firstOrNull { it.id == page.id }?.let {
        PageName(page, it.title, it.verbatim, Icons.Outlined.ErrorOutline, Res.string.note_kind_mistake, MistakeRoute(it.id))
    }
    NoteLinkKind.Entry -> data.deck.get(page.id)?.let {
        PageName(page, it.shownTerm(), false, Icons.Outlined.Style, Res.string.note_kind_word, EntryRoute(it.id))
    }
    NoteLinkKind.Tense -> tense(page)?.let {
        PageName(page, "", false, Icons.Outlined.Translate, Res.string.conj_title, ConjugationRoute(tenses = Practice.tenseKey(listOf(it))))
    } ?: TenseGroup.of(page.id)?.let {
        PageName(page, "", false, Icons.Outlined.HourglassEmpty, Res.string.which_tense_title, WhichTenseRoute(it.id), it.level)
    } ?: if (page.id == COMPARE_NOTES) PageName(page, "", false, Icons.Outlined.Timeline, Res.string.grammar_title, CompareTensesRoute) else null
    NoteLinkKind.GrammarWord -> data.deck.finder.wordMarker().allGrammarWords().firstOrNull { it.term == page.id }?.let {
        PageName(page, it.term, false, Icons.Outlined.Style, Res.string.grammar_word_tag, GrammarWordRoute(it.term))
    }
    NoteLinkKind.Ending -> PageName(page, "-${page.id}", true, Icons.Outlined.SwapHoriz, Res.string.gender_title, GenderRoute)
}

/** Writes the day of a note's last change as short as it can be: "Today", "Monday", or "17 Dec". [alone] starts a weekday with a capital. */
@Composable
fun noteDay(changed: Long, alone: Boolean = true): String {
    val hour = appContainer().settingsState.collectAsStateWithLifecycle().value?.dayStartHour ?: return ""
    val day = StudyDay(hour)
    val date = day.date(changed)
    val today = day.date(nowMillis())
    val thisYear = rememberDateFormatter(DateStyle.DayMonth)
    val before = rememberDateFormatter(DateStyle.Medium)
    return when (date.daysUntil(today)) {
        in Int.MIN_VALUE..0 -> stringResource(Res.string.nav_today)
        in 1..6 -> dayName(date.dayOfWeek, DayNameStyle.Full).let { if (alone) it.replaceFirstChar(Char::uppercaseChar) else it }
        else -> if (date.year == today.year) thisYear(date) else before(date)
    }
}

/** What a note is called in a list: a kept sentence is French to learn. */
@Composable
fun FreeNoteEntity.shownTitle(): String = if (kind == NoteKind.Kept.name) fr(title) else title.ifBlank { noteStart(text, TITLE_LENGTH) }

private const val TITLE_LENGTH = 60

/** The notes that belong to [page], the last changed first, at the end of what it shows; nothing without any. */
@Composable
fun NotesOnPage(page: NotePage, onOpen: (Any) -> Unit, modifier: Modifier = Modifier) {
    val notes = keptWithPage("notes:${page.kind}:${page.id}", emptyList()) { it.deck.notes.observeOn(page) }
    if (notes.isEmpty()) return
    Column(modifier) {
        GroupHeading(stringResource(Res.string.notes_on_page))
        NoteRows(notes, { note -> noteFirstLine(note.text).ifEmpty { null } }, onOpen)
    }
}

/** A row for each of [notes], with a [line] under its name. */
@Composable
internal fun NoteRows(notes: List<FreeNoteEntity>, line: @Composable (FreeNoteEntity) -> String?, onOpen: (Any) -> Unit) {
    val open = rememberNoteOpener(onOpen)
    var all by rememberSaveable { mutableStateOf(false) }
    val shown = if (all) notes else notes.take(shownAtFirst(notes.size, NEWEST))
    Column(Modifier.bleed(PLACE_INSET)) {
        shown.forEachIndexed { i, note ->
            if (i > 0) PlaceDivider()
            PlaceRow(null, note.shownTitle(), line(note), { open(note.id) }, french = note.kind == NoteKind.Kept.name, lines = 1)
        }
        if (shown.size < notes.size) {
            TextButton(onClick = { all = true }, contentPadding = PaddingValues(horizontal = PLACE_INSET), modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.search_show_all, notes.size))
            }
        }
    }
}

/** How many of its newest notes a page shows until it is asked for the rest. */
private const val NEWEST = 6
