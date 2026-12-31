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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.datastore.core.IOException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.notes.NoteKind
import app.ouilearn.core.today.TodayTile
import app.ouilearn.core.today.TodayTiles
import app.ouilearn.data.DataServices
import app.ouilearn.data.NoteChange
import app.ouilearn.data.NoteDrafts
import app.ouilearn.data.NotePage
import app.ouilearn.data.StudyDay
import app.ouilearn.ui.Launch
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_undo
import app.ouilearn.ui.res.note_deleted
import app.ouilearn.ui.res.note_emptied
import app.ouilearn.ui.res.note_kept
import app.ouilearn.ui.res.notes_add_tile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource

/** A note to open: one that is there, or a new one with its [title]. */
data class NoteStart(val id: String, val title: String? = null)

/**
 * A line at the foot of the page in front, with at most one thing to do about it. [about] is the ID of the draft it
 * speaks of, and [of] the name that stands in [text]. It goes once what it does no longer [fits].
 */
class NoteMessage(
    val text: StringResource,
    val action: StringResource? = null,
    val about: String? = null,
    val of: StringResource? = null,
    val fits: Flow<Boolean>? = null,
    val act: suspend () -> Unit = {},
) {
    /** The page it came up on, and the one that closed or opened with the change. */
    internal val pages = mutableListOf<String>()

    /** Whether it was there long enough to be read, so that it doesn't come up again on the next page. */
    internal var wasSeen = false
}

/**
 * The note open beside the pages, which stays open from page to page, and what is said after a note was
 * kept or deleted. There is one for the whole app.
 */
@Stable
class OpenNotes(private val data: DataServices) : ViewModel() {
    var beside by mutableStateOf<NoteEditor?>(null)
        private set

    /** A text shared from another app, until the learner says whether to make a note of it. */
    var shared by mutableStateOf<String?>(null)

    /** A file shared from another app that gave nothing to open, until the learner has read so. */
    var notRead by mutableStateOf<Launch.NotRead?>(null)

    private var received: String? = null

    /** Hands a [message] with a text or a routine to the page that shows it. It can be longer than what the address of a page may hold. */
    fun receive(message: String) { received = message }

    /** The message handed over last, once. */
    fun takeReceived(): String? = received.also { received = null }

    private val _message = MutableStateFlow<NoteMessage?>(null)
    val message: StateFlow<NoteMessage?> = _message.asStateFlow()

    /** An editor for [start], in the scope of whoever shows it, to hand back to [leave]. */
    fun editor(start: NoteStart, scope: CoroutineScope): NoteEditor =
        NoteEditor(if (start.title == null) data.drafts.open(start.id) else data.drafts.new(start.title, id = start.id), data, scope)

    /** Opens [start] beside the pages, in place of the note there. */
    fun openBeside(start: NoteStart, page: NotePage?, write: Boolean = true) {
        val before = beside
        if (before?.id != start.id) {
            beside = editor(start, viewModelScope)
            before?.let(::leave)
        }
        beside?.page = page
        if (write) beside?.wantsFocus = true
    }

    /** Closes the note beside the pages. [elsewhere] says that it goes on being written on its own page. */
    fun closeBeside(elsewhere: Boolean = false) {
        val editor = beside ?: return
        beside = null
        if (elsewhere) {
            editor.stop()
            data.drafts.close(editor.draft)
        } else {
            leave(editor)
        }
    }

    /** Closes the note beside the pages and drops what was said or asked about one, once everything has been erased. */
    fun forget() {
        closeBeside(elsewhere = true)
        shared = null
        _message.value = null
    }

    /**
     * Lets go of an [editor]. A note left empty goes, unless the learner gave it a name of its own, and
     * the first note offers its tile to someone whose tiles are their own.
     */
    fun leave(editor: NoteEditor) {
        val note = editor.note
        val unnamed = note.title.isBlank() || editor.nameOfItsDay?.let { isNameOfDay(note.title, it) } == true
        val empty = note.isRead && !note.isDeleted && note.createdAt != null && note.text.isBlank() && unnamed
        val offers = editor.wasMadeHere && !empty
        editor.stop()
        data.drafts.close(editor.draft)
        data.scope.launch {
            if (empty) {
                val last = editor.draft.state.first { it.isSaved || it.isDeleted }
                // It may have been opened again meanwhile, and written in.
                if (last.isDeleted || last.text.isNotBlank()) return@launch
                val change = data.deck.notes.delete(setOf(editor.id))
                say(Res.string.note_emptied) {
                    data.deck.notes.undo(change)
                    note.beforeEmptied?.let { data.deck.notes.edit(editor.id, note.title, it) }
                }
            } else if (offers) {
                offerTile()
            }
        }
    }

    /** Deletes the note [editor] shows. Undo brings it back. */
    fun delete(editor: NoteEditor) {
        data.scope.launch {
            // What was typed last goes with it, so that Undo has it too.
            editor.draft.state.first { it.isSaved || it.isDeleted }
            sayDeleted(data.deck.notes.delete(setOf(editor.id)))
        }
    }

    fun sayDeleted(change: NoteChange, text: StringResource = Res.string.note_deleted) = say(text) { data.deck.notes.undo(change) }

    /** Shows [text] with **Undo**, which does [undo]. */
    fun say(text: StringResource, undo: suspend () -> Unit) {
        _message.value = NoteMessage(text, Res.string.action_undo, act = undo)
    }

    /** The same for an [undo] that is right only while it [fits]. [of] is the name in [text]. */
    fun say(text: StringResource, fits: Flow<Boolean>?, of: StringResource? = null, undo: suspend () -> Unit) {
        _message.value = NoteMessage(text, Res.string.action_undo, of = of, fits = fits, act = undo)
    }

    fun say(message: NoteMessage) {
        _message.value = message
    }

    /** Drops what was said last. After a restore, its **Undo** would put back something of the progress from before. */
    fun unsay() { _message.value = null }

    /**
     * Whether [message] is for the [page] now in front. It stays with the page it came up on, and is over once
     * the learner goes to another. A change can close its page, as deleting a note does, or open one, as adding a week
     * does. The message then belongs on both.
     */
    internal fun belongsOn(page: String, message: NoteMessage): Boolean {
        if (page in message.pages) return true
        if (message.pages.isNotEmpty() && (message.wasSeen || message.pages.size > 1)) {
            said(message)
            return false
        }
        message.pages += page
        return true
    }

    fun said(message: NoteMessage) = _message.update { if (it === message) null else it }

    /** Does what [message] offers, whatever page is open by then. */
    fun act(message: NoteMessage) {
        data.scope.launch { message.act() }
    }

    /** Someone whose tiles on Today are their own is offered one for My notes, once, after the first note. */
    suspend fun offerTile() {
        val settings = data.settings.current()
        if (settings.notesTileOffered || TodayTiles.own(settings.todayTiles).isEmpty() || TodayTile.Notes.name in settings.todayTiles) return
        try {
            data.settings.record { it.copy(notesTileOffered = true) }
        } catch (_: IOException) {
            // No room to note it, so the offer comes after a later note.
            return
        }
        _message.value = NoteMessage(Res.string.note_kept, Res.string.notes_add_tile) {
            data.settings.update {
                it.copy(todayTiles = TodayTiles.saved(TodayTiles.shown(it.todayTiles, it.startLevel, 0) + TodayTile.Notes, it.todayTiles))
            }
        }
    }

    /** The note the learner wrote today, or else a new one. [name] writes a date in full. */
    suspend fun today(name: (LocalDate) -> String): NoteStart {
        val now = nowMillis()
        val day = StudyDay(data.settings.current().dayStartHour)
        return data.deck.notes.writtenBetween(day.start(now), day.end(now))?.let { NoteStart(it.id) }
            ?: data.drafts.begun()?.let { NoteStart(it.id, it.state.value.title) }
            ?: new(name)
    }

    /** A new note, named with the date, and with a number once there is one of that name. */
    suspend fun new(name: (LocalDate) -> String): NoteStart {
        val date = StudyDay(data.settings.current().dayStartHour).date(nowMillis())
        val taken = data.deck.notes.observeFree().first().mapTo(HashSet()) { it.title }
        val base = name(date)
        val title = generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base ($it)" }.first { it !in taken }
        return NoteStart(NoteDrafts.newId(), title)
    }

    /**
     * Makes a note of a pasted [text] and calls [then] with its ID. A short first line, as of an email
     * or a page, names it. Without one it has the date for its name.
     */
    fun keepText(text: String, name: (LocalDate) -> String, then: (String) -> Unit) {
        viewModelScope.launch {
            val first = text.substringBefore('\n').trim()
            val rest = text.substringAfter('\n', "").trim()
            val titled = first.isNotEmpty() && first.length <= Launch.MAX_LOOKUP && rest.isNotEmpty()
            val dated = new(name)
            val draft = data.drafts.new(dated.title.orEmpty(), NoteKind.Pasted, dated.id)
            if (titled) draft.write(first, rest) else draft.write(dated.title.orEmpty(), text)
            then(draft.id)
            data.drafts.close(draft)
            draft.state.first { it.createdAt != null || it.isDeleted }
            offerTile()
        }
    }

    override fun onCleared() = closeBeside()
}

/** Whether [title] is what a new note made on [day] is called, with its number if there were others, and nothing the learner added. */
internal fun isNameOfDay(title: String, day: String): Boolean = title.startsWith(day) && NUMBER.matches(title.substring(day.length))

private val NUMBER = Regex("""( \(\d+\))?""")

/** Set by the navigation around the pages; null where a page stands alone, as in a test. */
val LocalOpenNotes = staticCompositionLocalOf<OpenNotes?> { null }

/** The app's [OpenNotes], with the note beside the pages open again after the system closed the app. */
@Composable
fun rememberOpenNotes(): OpenNotes {
    val notes = appViewModel { OpenNotes(it) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(notes) {
        open?.let { if (notes.beside == null) notes.openBeside(NoteStart(it), page = null, write = false) }
        // A new note isn't there to open again until something is written in it.
        snapshotFlow { notes.beside?.takeIf { it.note.createdAt != null || !it.note.isRead }?.id }.collect { open = it }
    }
    return notes
}
