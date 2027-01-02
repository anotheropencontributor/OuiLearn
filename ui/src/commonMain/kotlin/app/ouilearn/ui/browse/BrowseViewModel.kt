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

package app.ouilearn.ui.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.text.MarkWord
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.EnglishAnswers
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.EntryRow
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.components.FamilyChoice
import app.ouilearn.ui.components.WordTools
import app.ouilearn.ui.platform.Speaker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Status { New, Learning, Known, Shaky, Mastered, Ignored }

fun EntryRow.status(): Status = when (flagRank) {
    3 -> Status.Ignored
    2 -> Status.Mastered
    1 -> Status.Shaky
    else -> when {
        // Known by one of its cards, even while another is new or in its first steps.
        known -> Status.Known
        newCards == totalCards -> Status.New
        else -> Status.Learning
    }
}

/** [BestMatch] is only offered while searching: without a search every row matches as well as any other. */
enum class BrowseSort { BestMatch, Common, Alphabetical, Level, Status }

/**
 * What a list shows of its cards. An expression is any card that isn't a word: set phrases, constructions,
 * linking words, and a lesson's sentences, so every card is in one of the two parts.
 */
enum class ListPart { All, Words, Expressions }

data class BrowseFilter(
    val query: String = "",
    val part: ListPart = ListPart.All,
    /** Among the [ListPart.Expressions], the only kind listed: one of [expressionKinds]. */
    val kind: EntryType? = null,
    /** Among the [kind] listed, the only family. */
    val family: FamilyChoice? = null,
    // Each group can have several choices (A2 and B1); none chosen means all.
    val statuses: Set<Status> = emptySet(),
    val levels: Set<Level> = emptySet(),
    val regions: Set<Region> = emptySet(),
    val customOnly: Boolean = false,
    val includeVerbForms: Boolean = false,
    /** The order the learner picked; none means best match while searching, and [listSort] otherwise. */
    val sort: BrowseSort? = null,
    val listSort: BrowseSort = BrowseSort.Alphabetical,
    /** The page has a row of levels to change between, so one level is where the learner is and not a filter. */
    val byLevel: Boolean = false,
) {
    /** Whether something is typed that a row can match: a query of only spaces lists everything. */
    val searching: Boolean
        get() = AnswerChecker.normalize(query, accents = false).isNotEmpty()

    /** The order the list is in now. */
    val shownSort: BrowseSort
        get() = when {
            sort == null || sort == BrowseSort.BestMatch && !searching -> autoSort
            else -> sort
        }

    private val autoSort: BrowseSort
        get() = if (searching) BrowseSort.BestMatch else listSort

    /**
     * The filter with [picked] as its order. Picking the order the list has anyway keeps no choice:
     * A to Z picked with nothing typed leaves the next search on best match.
     */
    fun sortedBy(picked: BrowseSort): BrowseFilter = copy(sort = picked.takeIf { it != autoSort })

    /**
     * Grammar words (de, que) are listed like any other word unless they have a card, but they are not cards:
     * they have no progress, aren't the learner's own, and belong to every region.
     */
    val hidesGrammarWords: Boolean
        get() = statuses.isNotEmpty() || customOnly || regions.isNotEmpty()

    /** How many choices the sheet of filters has on; the part, the kind, and the family have a place of their own on the page. */
    val activeCount: Int
        get() = statuses.size + (if (byLevel && levels.size == 1) 0 else levels.size) + regions.size + listOf(customOnly, includeVerbForms).count { it }

    /** Whether a choice other than the part leaves cards out. */
    val narrowed: Boolean
        get() = activeCount > 0 || kind != null || family != null

    /** Whether cards are left out at all, by the level of the page too. Conjugated verb forms only add to the list. */
    val leavesOut: Boolean
        get() = (if (includeVerbForms) copy(includeVerbForms = false) else this).narrowed || levels.isNotEmpty()

    /** The families the cards listed can be told apart by. */
    val families: List<PhraseFamily>
        get() = if (part == ListPart.Expressions) PhraseFamily.listed(kind) else emptyList()

    val canReset: Boolean
        get() = narrowed || sort != null

    companion object {
        /** The kinds of expressions that can be listed alone: every type a learner picks but words. */
        val expressionKinds: List<EntryType> = EntryType.categories - EntryType.Word
    }
}

typealias BrowseSearch = app.ouilearn.core.text.BrowseSearch

data class BrowseRow(
    val row: EntryRow,
    /** The conjugated or inflected form that matched this entry, when different from its headword. */
    val matchedForm: String? = null,
    /** The explicit meaning the search found this entry by, when nothing else on it matched. */
    val matchedMeaning: String? = null,
    /** The whole sentence that was typed in English, in French, when this entry's page has it. */
    val said: String? = null,
) {
    /** What the row says the word means. */
    val gloss: String get() = listOfNotNull(row.gloss, matchedMeaning).joinToString("; ") { EnglishChoice.gloss(row.id, it) }
}

sealed interface BrowseItem {
    val key: String
    val sortKey: String
    val displayTerm: String
    val levelOrdinal: Int

    /** Where the row goes in the Progress order; grammar words aren't cards and come last. */
    val statusOrdinal: Int

    data class Entry(
        val browseRow: BrowseRow,
        override val sortKey: String = BrowseSearch.sortKey(browseRow.row.term),
    ) : BrowseItem {
        override val key: String get() = browseRow.row.id
        override val displayTerm: String get() = browseRow.row.term
        override val levelOrdinal: Int get() = Level.entries.indexOfFirst { it.name == browseRow.row.level }.let { if (it < 0) Int.MAX_VALUE else it }
        override val statusOrdinal: Int get() = browseRow.row.status().ordinal
    }

    data class Grammar(val word: MarkWord) : BrowseItem {
        override val key: String get() = word.id
        override val sortKey: String get() = BrowseSearch.sortKey(word.term)
        override val displayTerm: String get() = word.term
        override val levelOrdinal: Int get() = word.level.ordinal
        override val statusOrdinal: Int get() = Int.MAX_VALUE
    }

    data class VerbForm(
        val form: String,
        val row: EntryRow,
        // Worked out once when the forms are made, since there can be tens of thousands of them.
        override val sortKey: String = BrowseSearch.sortKey(form),
        val normalizedForm: String = AnswerChecker.normalize(form, accents = false),
        val searchText: String = AnswerChecker.normalize("$form | ${row.term} | ${row.gloss}", accents = false),
    ) : BrowseItem {
        /** [searchText] with its accents, for Strict accents in search: worked out only when that is on. */
        val accentedSearchText: String by lazy { BrowseSearch.normalize("$form | ${row.term} | ${row.gloss}", strictAccents = true) }
        val infinitive: String get() = row.term
        val gloss: String get() = EnglishChoice.gloss(row.id, row.gloss)
        val entryId: String get() = row.id
        val level: String get() = row.level
        override val key: String get() = "vf:$form:${row.id}"
        override val displayTerm: String get() = form
        override val levelOrdinal: Int get() = Level.entries.indexOfFirst { it.name == row.level }.let { if (it < 0) Int.MAX_VALUE else it }
        override val statusOrdinal: Int get() = row.status().ordinal
    }
}

/** How many cards a search and its filters leave in each part, whichever of them is listed. */
data class PartCounts(val words: Int = 0, val expressions: Int = 0) {
    fun of(part: ListPart): Int = when (part) {
        ListPart.All -> words + expressions
        ListPart.Words -> words
        ListPart.Expressions -> expressions
    }
}

data class BrowseResults(
    val items: List<BrowseItem>,
    val counts: PartCounts,
    /** The filter the list was made for, which can lag behind the one on screen while typing. */
    val filter: BrowseFilter,
    /** Whether the list was made with **Strict accents in search** on. */
    val strictAccents: Boolean = false,
    /** How many cards each family would list with the same search and filters. Empty where the list has no families. */
    val families: Map<FamilyChoice, Int> = emptyMap(),
    /** A number typed in figures that has no card, in words. */
    val number: String? = null,
    /** The words spelled nearly like what was typed, when nothing was found. */
    val near: List<BrowseItem> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseViewModel(
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val settingsRepo: SettingsRepository,
    private val speaker: Speaker,
    private val study: StudyRepository,
    private val start: BrowseFilter = BrowseFilter(),
) : ViewModel() {
    val filter = MutableStateFlow(start)

    // One query for the list, the verb forms and the My cards filter: each reads every word with its cards.
    private val allRows = deck.observeBrowseRows()
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    /** The newest rows read from the database, and the rows the list on screen was made from. */
    private val latestIndex = MutableStateFlow<RowsIndex?>(null)
    private val shownIndex = MutableStateFlow<RowsIndex?>(null)

    private val index: Flow<RowsIndex> = allRows
        .map { RowsIndex(it) }
        .flowOn(Dispatchers.Default)
        .onEach { latestIndex.value = it }

    val hasCustom: StateFlow<Boolean> = allRows
        .map { rows -> rows.any { it.custom } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** For the Excluded tag on words from the region the learner doesn't study. */
    val settings: StateFlow<Settings?> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The lessons that teach the family listed. */
    val lessons: StateFlow<List<Lesson>> = filter.map { it.family?.family }.distinctUntilChanged()
        .mapLatest { family -> if (family == null) emptyList() else Lessons.teaching(family, deck.content.lessons().lessons) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Read again when a card is made or edited: a new one has forms to be found by, and may have a feminine.
    private val extras = combine(settingsRepo.settings.map { it.showExplicit to it.region }.distinctUntilChanged(), deck.cardChanges) { shown, _ -> shown }.mapLatest { (explicit, region) ->
        deckReady.first { it }
        ListExtras(deck.shownTerms(), if (explicit) deck.search.explicit() else emptyMap(), deck.families(), region)
    }

    // Its meanings are in the order of the learner's region. One for the region before would stay in memory beside the new one.
    private val wordMarker = combine(settingsRepo.settings.map { it.region }.distinctUntilChanged(), deck.cardChanges) { _, _ -> }.mapLatest {
        deckReady.first { it }
        deck.finder.wordMarker()
    }

    init {
        // The finder's search indexes take a moment to build; build them while the learner starts
        // typing, rather than at the first letter.
        viewModelScope.launch(Dispatchers.Default) {
            deckReady.first { it }
            deck.finder.wordMarker().prepareLookup()
            latestIndex.filterNotNull().first().phrases(deck.search)
            // The next thing opened here is often a word's page.
            delay(USES_AFTER_MS)
            deck.finder.prepareUses()
        }
    }

    /**
     * Conjugated verb forms across all levels and simple tenses. Built off the main thread, only while
     * the verb forms filter is on, and again only when the verbs themselves change, not every time a
     * card is reviewed or flagged.
     */
    private val allVerbForms: StateFlow<List<BrowseItem.VerbForm>> = filter
        .map { it.includeVerbForms }
        .distinctUntilChanged()
        .flatMapLatest { on ->
            if (!on) {
                flowOf(emptyList())
            } else {
                allRows
                    .map { rows -> rows.filter { it.type == EntryType.Word.name && it.gender == null } }
                    .distinctUntilChanged { a, b -> a.size == b.size && a.indices.all { a[it].id == b[it].id && a[it].term == b[it].term } }
                    .map { candidates ->
                        // Only verbs: « premier » conjugated as if it were one would list « premions ».
                        val verbIds = deck.trainers.verbIds()
                        buildVerbForms(candidates.filter { it.id in verbIds })
                    }
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun buildVerbForms(verbs: List<EntryRow>): List<BrowseItem.VerbForm> {
        val simpleTenses = listOf(
            app.ouilearn.core.text.VerbTense.Present,
            app.ouilearn.core.text.VerbTense.Imparfait,
            app.ouilearn.core.text.VerbTense.FuturSimple,
            app.ouilearn.core.text.VerbTense.PasseSimple,
            app.ouilearn.core.text.VerbTense.Conditionnel,
            app.ouilearn.core.text.VerbTense.Subjonctif,
            app.ouilearn.core.text.VerbTense.Imperatif,
            app.ouilearn.core.text.VerbTense.SubjonctifImparfait,
        )
        val seen = HashSet<String>()
        val out = ArrayList<BrowseItem.VerbForm>()
        for (row in verbs) {
            // « réfugie » for « se réfugier », not « me réfugie ».
            val verb = row.term.removePrefix("se ").removePrefix("s'")
            val conj = app.ouilearn.core.text.FrenchConjugator.conjugate(verb, "verbe") ?: continue
            fun addForm(raw: String) {
                val f = raw.trim()
                if (f.isEmpty() || ' ' in f || f.equals(verb, ignoreCase = true)) return
                if (seen.add("${f.lowercase()}|${row.id}")) {
                    out += BrowseItem.VerbForm(form = f, row = row)
                }
            }
            addForm(conj.pastParticiple)
            for (tense in simpleTenses) {
                for (line in conj.tenses[tense].orEmpty()) {
                    addForm(line.form)
                }
            }
        }
        return out
    }

    /** The filter the list on screen was made for; while it differs from [filter], the list is catching up. */
    private val shownFor = MutableStateFlow<BrowseFilter?>(null)

    // Typing waits a moment so each letter doesn't start a search through every word.
    @OptIn(FlowPreview::class)
    private val settledFilter = filter.debounce { if (it.query.isEmpty()) 0L else 120L }

    /**
     * The accented texts are read when the setting goes on and again when the cards change: the
     * repository keeps them until then, and lets them go when the setting goes off. Until they are
     * read, Browse still lists everything; only a search waits for them.
     */
    private val accentedTexts: Flow<ListAccents> = combine(
        settingsRepo.settings.map { it.strictAccentsSearch }.distinctUntilChanged(),
        allRows,
    ) { strict, _ -> strict }
        .transformLatest { strict ->
            if (!strict) {
                deck.search.dropAccented()
                emit(ListAccents(false, null))
            } else {
                deck.search.accentedIfRead()?.let { emit(ListAccents(true, it)) } ?: run {
                    emit(ListAccents(true, null))
                    emit(ListAccents(true, deck.search.accented()))
                }
            }
        }
        .distinctUntilChanged { a, b -> a.strict == b.strict && a.texts === b.texts }

    /** The other English the cards take. A search doesn't wait for them, and is made again once they are read. */
    private val answers: Flow<EnglishAnswers?> = deck.cardChanges.transformLatest {
        val read = deck.search.answersIfRead()
        emit(read)
        if (read == null) {
            deckReady.first { it }
            deck.finder.wordMarker()
            // The first results come sooner when what they wait for has the processor to itself.
            latestIndex.filterNotNull().first().phrases(deck.search)
            emit(deck.search.answers())
        }
    }

    private val searchIndex = combine(index, accentedTexts, answers, ::Triple)

    val results: StateFlow<BrowseResults?> = combine(searchIndex, settledFilter, extras, wordMarker, allVerbForms) { (idx, accented, answers), f, extras, marker, verbForms ->
        SearchInputs(idx, f, extras, marker, verbForms, accented, answers)
    }
        // A search with strict accents waits for the accented texts; the bar shows meanwhile.
        .filter { !(it.accents.strict && it.accents.texts == null && it.filter.searching) }
        // A newer filter or a change of cards drops the search under way rather than waiting for it.
        .transformLatest { input ->
            val found = searchWords(input, deck.search)
            // « Sèche-cheveux » is found for "blow dryer" only by the other English, so nothing is said to be missing before that is read.
            if (found.items.isEmpty() && input.answers == null && input.filter.searching) return@transformLatest
            shownFor.value = input.filter
            shownIndex.value = input.index
            emit(found)
        }
        // Thousands of rows are filtered on every keystroke: keep that off the main thread.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * True while the list is being made or remade, for the progress bar: a new search, or a card
     * changed elsewhere (un-ignored on its page, say) and the list is catching up.
     */
    val busy: StateFlow<Boolean> = combine(filter, shownFor, latestIndex, shownIndex, results) { f, shown, latest, shownRows, r ->
        r == null || shown != f || (latest != null && latest !== shownRows)
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** The sheet a grammar word opens when tapped, the same as in a lesson or a story. */
    val words = WordTools(deck, deckReady, settingsRepo, speaker, study, viewModelScope)

    private companion object {
        /** Once the list is on screen and the first letters are typed. */
        const val USES_AFTER_MS = 2_000L
    }

    fun query(q: String) = filter.update { it.copy(query = q) }
    fun status(s: Status) = filter.update { it.copy(statuses = it.statuses.toggle(s)) }
    fun level(l: Level) = filter.update { it.copy(levels = it.levels.toggle(l)) }
    fun onlyLevel(l: Level) = filter.update { it.copy(levels = setOf(l)) }
    fun part(p: ListPart) = filter.update { if (it.part == p) it else it.copy(part = p, kind = null, family = null) }
    fun kind(k: EntryType?) = filter.update { it.copy(kind = k).let { now -> if (now.family in FamilyChoice.among(now.families)) now else now.copy(family = null) } }
    fun family(f: FamilyChoice?) = filter.update { it.copy(family = f) }
    fun region(r: Region) = filter.update { it.copy(regions = it.regions.toggle(r)) }
    private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item
    fun toggleCustom() = filter.update { it.copy(customOnly = !it.customOnly) }
    fun toggleVerbForms() = filter.update { it.copy(includeVerbForms = !it.includeVerbForms) }

    /** A setting rather than a filter: it stays on through Clear all and the next visit. */
    fun setStrictAccents(on: Boolean) {
        viewModelScope.launch { settingsRepo.update { it.copy(strictAccentsSearch = on) } }
    }
    fun sort(s: BrowseSort) = filter.update { it.sortedBy(s) }
    /** Leaves a page of one level on it, unless [everyLevel] is asked for. */
    fun clearFilters(everyLevel: Boolean = false) = filter.update {
        it.copy(
            statuses = emptySet(),
            levels = if (it.byLevel && !everyLevel) it.levels.takeIf { picked -> picked.size == 1 } ?: start.levels else emptySet(),
            kind = null,
            family = null,
            regions = emptySet(),
            customOnly = false,
            includeVerbForms = false,
            sort = null,
        )
    }
}

internal val EntryRow.isWord: Boolean get() = type == EntryType.Word.name

internal val BrowseItem.isExpression: Boolean get() = this is BrowseItem.Entry && !browseRow.row.isWord

