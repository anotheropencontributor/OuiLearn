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

package app.ouilearn.ui.wordlist

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.notes.NoteLimits
import app.ouilearn.core.notes.noteFirstLine
import app.ouilearn.core.text.WordMarker
import app.ouilearn.core.text.cut
import app.ouilearn.core.text.plainLine
import app.ouilearn.core.wordlist.ListFile
import app.ouilearn.core.wordlist.ListItem
import app.ouilearn.core.wordlist.ListMatch
import app.ouilearn.core.wordlist.ListMatcher
import app.ouilearn.core.wordlist.WordList
import app.ouilearn.data.AddedList
import app.ouilearn.data.DataServices
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.FormDraft
import app.ouilearn.data.FormKind
import app.ouilearn.data.Settings
import app.ouilearn.data.WordPlace
import app.ouilearn.ui.FormKeeper
import app.ouilearn.ui.Written
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.list_file_empty
import app.ouilearn.ui.res.list_file_failed
import app.ouilearn.ui.res.list_file_kind
import app.ouilearn.ui.res.list_file_large
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.StringResource

/** A list compared with the cards: the [items] of [list], and where the cards they found are for the learner. */
class ListCheck(val text: String, val list: WordList, val englishFirst: Boolean, val items: List<ListItem>, private val places: Map<String, WordPlace>) {
    fun placeOf(entry: Entry): WordPlace = places[entry.id] ?: WordPlace.New
}

/** What the learner answered about one word: the card they [pick], the [english] and [gender] of one of their own, and whether it is [ticked]. */
data class ListAnswer(val pick: String? = null, val english: String = "", val gender: Gender? = null, val ticked: Boolean? = null)

/** What the page for a list holds. It outlives a window that is turned or resized. */
class WordListViewModel(private val data: DataServices, received: String?, draft: String? = null) : ViewModel() {
    val keeper = FormKeeper(data.forms, FormKind.List, given = received, id = draft)
    var typed by mutableStateOf("")
        private set
    var name by mutableStateOf("")

    /** The name of the file that was opened last, without its ending. */
    private var fileName = ""

    /** Whether the page shows what the list gives, where it is too narrow for both. */
    var shown by mutableStateOf(received != null)

    /** Whether the learner said that the two sides are the other way round than they look. */
    private var turned by mutableStateOf(false)

    /** What is wrong with the file that was picked last. */
    var fileProblem by mutableStateOf<StringResource?>(null)
        private set
    private var columns by mutableStateOf(0)

    var check by mutableStateOf<ListCheck?>(null)
        private set
    private val answers = mutableStateMapOf<String, ListAnswer>()
    private var settings by mutableStateOf<Settings?>(null)

    /** Whether new words wait until there are fewer reviews, those of the list too. */
    var paused by mutableStateOf(false)
        private set
    private var saving = false
    private var matcher: Pair<WordMarker, ListMatcher>? = null

    val list: WordList by derivedStateOf { WordList.read(typed) }

    val tooManyLines: Boolean get() = list.size > WordList.LINES
    val tooLong: Boolean get() = typed.length > WordList.LENGTH
    val canCheck: Boolean get() = !tooManyLines && !tooLong && (list.lines.isNotEmpty() || list.errors.isNotEmpty())

    /** Columns besides the French and the English, which the page says it left out. */
    val leftOut: Int get() = maxOf(columns, list.leftOut)

    /** [check], unless the list has changed since. */
    val current: ListCheck? get() = check?.takeIf { it.text == typed }

    val changed: Boolean get() = typed.isNotBlank()

    /** The list with the answers, for a draft; null while there is no list. */
    val unsaved: Written? get() = if (!changed) null else Written(plainLine(name).ifEmpty { noteFirstLine(typed) }, mapOf(LIST to typed, NAME to name, TURNED to turned.toString(), COLUMNS to columns.toString(), ANSWERS to Json.encodeToString(answered())))

    private fun answered(): List<String> =
        answers.flatMap { (key, a) -> listOf(key, a.pick.orEmpty(), a.english, a.gender?.name.orEmpty(), a.ticked?.toString().orEmpty()) }

    private fun answerAgain(answered: List<String>) = answered.chunked(5).filter { it.size == 5 }.forEach { (key, pick, english, gender, ticked) ->
        answers[key] = ListAnswer(pick.ifEmpty { null }, english, Gender.entries.firstOrNull { it.name == gender }, ticked.toBooleanStrictOrNull())
    }

    /** Puts the fields of a draft on the page, or empties it. */
    fun fillIn(fields: Map<String, String>) {
        putBack(listOf(fields[LIST].orEmpty(), fields[NAME].orEmpty(), "false", fields[TURNED].orEmpty(), fields[COLUMNS].orEmpty()))
        answers.clear()
        fields[ANSWERS]?.let { saved -> runCatching { Json.decodeFromString<List<String>>(saved) }.getOrNull()?.let(::answerAgain) }
    }

    init {
        received?.let { write(it) }
        keeper.begin()?.let(::fillIn)
        viewModelScope.launch {
            data.deckReady.first { it }
            snapshotFlow { typed to turned }.collectLatest { (text, turned) ->
                // While it is being written, each letter would have the whole list looked up again.
                if (check != null) delay(PAUSE)
                check = if (canCheck) check(text, turned) else null
            }
        }
        viewModelScope.launch { data.settings.settings.collect { settings = it } }
        viewModelScope.launch { data.settings.settings.distinctUntilChanged().collectLatest { now -> data.study.observeBehind(now).collect { paused = it } } }
    }

    private suspend fun check(text: String, turned: Boolean): ListCheck {
        val marker = data.deck.finder.wordMarker()
        val list = list
        return withContext(Dispatchers.Default) {
            val matcher = matcher?.takeIf { it.first === marker }?.second ?: ListMatcher(marker).also { matcher = marker to it }
            val englishFirst = matcher.englishFirst(list) != turned
            val entries = data.deck.getAll(matcher.wanted(list, englishFirst))
            ListCheck(text, list, englishFirst, matcher.items(list, englishFirst, entries), data.deck.lists.places(entries.keys))
        }
    }

    fun write(text: String) {
        val pasted = if (ListFile.isTable(text)) ListFile.table(text) as? ListFile.Read else null
        // Another list than the one that was there, and not a letter more or less. Its sides may be the other way round.
        if (pasted != null || (text.commonPrefixWith(typed).isEmpty() && text.commonSuffixWith(typed).isEmpty())) {
            columns = pasted?.leftOut ?: 0
            turned = false
        }
        typed = (pasted?.text ?: text).cut(LONGEST)
        fileProblem = null
    }

    /**
     * Puts the list of the picked [file] in the field, under the file's name if the list has none. Where
     * another list was there, [onReplaced] gets what brings it back, and whether the page still is as the file left it.
     */
    fun open(file: String, onReplaced: (fits: Flow<Boolean>, undo: () -> Unit) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            var called = ""
            val read = try {
                withContext(Dispatchers.IO) {
                    called = data.files.nameOf(file)
                    ListFile.read(data.files.readStart(file, ListFile.BYTES + 1), called)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            fileProblem = when (read) {
                is ListFile.Read -> {
                    val before = listOf(typed, name, shown.toString(), turned.toString(), columns.toString())
                    val fileBefore = fileName
                    write(read.text)
                    columns = read.leftOut
                    // The name of the file opened before goes with it, and one the learner wrote stays.
                    if (name.isBlank() || name == fileName) name = called.substringBeforeLast('.').cut(NoteLimits.TITLE)
                    fileName = called.substringBeforeLast('.').cut(NoteLimits.TITLE)
                    if (before[0].isNotBlank() && before[0] != typed) {
                        val opened = Triple(typed, name, turned)
                        onReplaced(snapshotFlow { Triple(typed, name, turned) == opened }) {
                            putBack(before)
                            fileName = fileBefore
                        }
                    }
                    null
                }
                null -> Res.string.list_file_failed
                ListFile.OtherKind -> Res.string.list_file_kind
                ListFile.Empty -> Res.string.list_file_empty
                is ListFile.TooLarge -> Res.string.list_file_large
            }
        }
    }

    /** The device has nothing to pick a file with. */
    fun noPicker() { fileProblem = Res.string.list_file_failed }

    fun swap() { turned = !turned }

    /**
     * Whether the page offers to [swap] the two sides: they were swapped, or most of the list found no
     * card, which is what a list read the wrong way round looks like.
     */
    fun offersSwap(check: ListCheck): Boolean {
        val pairs = check.items.count { it.english.isNotEmpty() }
        return turned || (pairs > 0 && check.items.count { it.english.isNotEmpty() && it.match != ListMatch.None } * 2 < pairs)
    }

    fun answer(item: ListItem): ListAnswer = answers[item.key] ?: NONE

    fun answer(item: ListItem, answer: ListAnswer) { answers[item.key] = answer }

    /** The card that [item] gives as it is answered now, or null for none. One of the learner's own has no id yet. */
    fun cardOf(check: ListCheck, item: ListItem): Entry? {
        val answer = answer(item)
        val match = item.match
        if (match is ListMatch.One && !match.differs) return match.entry.takeIf { answer.ticked ?: (check.placeOf(it) != WordPlace.Ignored) }
        if (match == ListMatch.None && item.english.isNotEmpty() && answer.ticked == false) return null
        val entries = when (match) {
            is ListMatch.One -> listOf(match.entry)
            is ListMatch.Several -> match.entries
            is ListMatch.Near -> match.entries
            ListMatch.None -> emptyList()
        }
        val usual = (match as? ListMatch.One)?.entry?.takeIf { check.placeOf(it) != WordPlace.Ignored }?.id
        val pick = answer.pick ?: usual
        if (pick == OUT) return null
        entries.firstOrNull { it.id == pick }?.let { return it }
        if (entries.isNotEmpty() && pick != MINE) return null
        return ownCard(item)
    }

    /** The card of the learner's own that [item] gives, once it has an English. */
    fun ownCard(item: ListItem): Entry? {
        val answer = answer(item)
        val english = item.english.joinToString("; ").ifEmpty { plainLine(answer.english) }
        return item.card(english, item.french.gender ?: answer.gender, settings?.startLevel ?: Level.A1).takeIf { it.en.isNotEmpty() }
    }

    /** The cards that [check] gives, each once, and how many of them are new to the learner. */
    class Cards(val all: List<Entry>, val new: Int, val waiting: Int)

    fun cards(check: ListCheck): Cards {
        val all = check.items.mapNotNull { cardOf(check, it) }.distinctBy { if (it.id.isEmpty()) it else it.id }
        return Cards(all, all.count { it.id.isEmpty() || check.placeOf(it) != WordPlace.Among }, check.items.count { it.asks && answer(it).pick != OUT && cardOf(check, it) == null })
    }

    /** About how many days it takes to meet [words] new words, or null when the learner has new words turned off. */
    fun days(words: Int): Int? = settings?.let { daysFor(words, it) }

    /** Adds what [check] gives and calls [then] once it is saved, also with the draft to bring back if it is undone. A second press does nothing. */
    fun add(check: ListCheck, title: String, then: (AddedList, FormDraft?) -> Unit) {
        if (saving) return
        saving = true
        keeper.keep(unsaved)
        val draft = keeper.draft
        viewModelScope.launch {
            try {
                // It is saved whole also when the page closes meanwhile.
                val called = plainLine(name).ifEmpty { title }
                val cards = cards(check).all
                then(keeper.saving { data.deck.lists.add(called, check.text.trim(), cards) }, draft)
            } catch (e: Throwable) {
                saving = false
                throw e
            }
        }
    }

    /** What the system may close the app with. Android refuses to keep much, so the answers go before the list does. */
    internal fun kept(): List<String> {
        if (tooLong) return emptyList()
        val list = listOf(typed, name, shown.toString(), turned.toString(), columns.toString())
        val answered = answered()
        return if ((list + answered).sumOf { it.length } > SAVED) list else list + answered
    }

    internal fun restore(kept: List<String>) {
        if (kept.size < 5) return
        // The draft has the list and the answers, and not which of the two pages showed.
        if (keeper.again) shown = kept[2].toBoolean()
        // The window was only turned, and all of it is still here.
        if (typed.isNotEmpty()) return
        putBack(kept)
        answerAgain(kept.drop(5))
    }

    override fun onCleared() = keeper.close()

    private fun putBack(kept: List<String>) {
        typed = kept[0]
        name = kept[1]
        shown = kept[2].toBoolean()
        turned = kept[3].toBoolean()
        columns = kept[4].toIntOrNull() ?: 0
        fileProblem = null
    }

    companion object {
        /** The [ListAnswer.pick] of a card of the learner's own. */
        const val MINE = "mine"

        /** The [ListAnswer.pick] of a word that is to give no card. */
        const val OUT = "out"
        private val NONE = ListAnswer()

        // The names of the fields in a draft. They are stored.
        private const val LIST = "list"
        private const val NAME = "name"
        private const val TURNED = "turned"
        private const val COLUMNS = "columns"
        private const val ANSWERS = "answers"
        private const val PAUSE = 300L
        private const val SAVED = 50_000

        /** More than a list may have. Longer ones would only be slow to say so. */
        private const val LONGEST = 300_000

        /**
         * About how many days [words] take: the first day all of the new cards are new words, and after
         * that the other directions of the words from before take their share.
         */
        internal fun daysFor(words: Int, settings: Settings): Int? {
            val perDay = settings.newPerDay
            if (perDay <= 0) return null
            val later = words - perDay
            return if (later <= 0) 1 else 1 + (later * settings.studyDirections.size + perDay - 1) / perDay
        }
    }
}

/** Whether the learner has something to decide about a word before it gives a card, or could choose another. */
val ListItem.asks: Boolean
    get() = when (val match = match) {
        is ListMatch.One -> match.differs
        is ListMatch.Several, is ListMatch.Near -> true
        ListMatch.None -> english.isEmpty()
    }

/** Whether a card is one the learner made. */
internal val Entry.isOwn: Boolean get() = id.startsWith(DeckRepository.CUSTOM_PREFIX)
