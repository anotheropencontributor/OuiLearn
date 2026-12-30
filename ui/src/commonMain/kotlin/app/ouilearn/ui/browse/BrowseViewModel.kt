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
import app.ouilearn.core.deck.AlsoListedAs
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.text.Figures
import app.ouilearn.core.text.LookupMatches
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordMarker
import app.ouilearn.data.AccentedSearchTexts
import app.ouilearn.data.CardPhrases
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.EnglishAnswers
import app.ouilearn.data.ExplicitMeanings
import app.ouilearn.data.SearchTexts
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.EntryRow
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.components.FamilyChoice
import app.ouilearn.ui.components.WordTools
import app.ouilearn.ui.platform.Speaker
import kotlin.concurrent.Volatile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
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

    /** Whether cards are left out at all, by the level of the page too. */
    val leavesOut: Boolean
        get() = narrowed || levels.isNotEmpty()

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

    /**
     * What a change of rows costs once (sort keys, the unlisted words, the hand-written terms), so a
     * keystroke in a list of 20,000 words doesn't redo it.
     */
    private class RowsIndex(val rows: List<EntryRow>) {
        val byId: Map<String, EntryRow> = rows.associateByTo(HashMap(rows.size * 2)) { it.id }
        val sortKeys: Map<String, String> = rows.associateTo(HashMap(rows.size * 2)) { it.id to BrowseSearch.sortKey(it.term) }

        @Volatile
        private var phrases: CardPhrases? = null

        /** The phrases of [rows], asked for once and not at every letter. */
        suspend fun phrases(texts: SearchTexts): CardPhrases = phrases ?: texts.phrases(rows).also { phrases = it }

        val unlistedIds: Set<String> = rows.filterTo(ArrayList()) { it.unlisted }.mapTo(HashSet()) { it.id }

        /**
         * Terms of the hand-written and own cards. A grammar word with one of these spellings is the same
         * word as the card (« puisque », « afin de »), so it isn't listed twice. A frequency or topic card
         * that shares a spelling is another word (« car », a coach, is not « car », because), and the
         * grammar word stays. So does « en », since « en + participe présent » teaches the pattern and not the word.
         */
        val deckTerms: Set<String> = rows.filter { !it.id.startsWith(FREQUENCY_PREFIX) && !it.id.startsWith(TOPIC_PREFIX) }
            .filterNot { it.type == EntryType.Construction.name && ' ' !in it.term.substringBefore(" +") }
            .mapTo(HashSet()) { sameWord(it.term.substringBefore(" +").substringBefore(" (")) }

        /** The expressions, whose card stands for a lesson's sentence that says no more: « santé ! ». */
        val expressions: Set<String> = rows.filter { !it.isWord && it.type != EntryType.Sentence.name }.mapTo(HashSet()) { sameWord(it.term) }

        /** [term] as the grammar words and the cards both write it: « ne… guère » is « ne... guère ». */
        fun sameWord(term: String): String =
            term.lowercase().replace('’', '\'').replace("…", "...").trimEnd(' ', '.', '?', '!')
    }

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

    /** What the lists add to the rows: [terms] with their feminine, as on their cards, the [explicit] meanings while they are shown, and the [families]. */
    private class Extras(val terms: Map<String, String>, val explicit: Map<String, ExplicitMeanings>, val families: Map<String, Set<PhraseFamily>>, val region: Region)

    // Read again when a card is made or edited: a new one has forms to be found by, and may have a feminine.
    private val extras = combine(settingsRepo.settings.map { it.showExplicit to it.region }.distinctUntilChanged(), deck.cardChanges) { shown, _ -> shown }.mapLatest { (explicit, region) ->
        deckReady.first { it }
        Extras(deck.shownTerms(), if (explicit) deck.search.explicit() else emptyMap(), deck.families(), region)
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

    /** Whether **Strict accents in search** is on, and every word's search text with its accents once read. */
    private class Accents(val strict: Boolean, val texts: AccentedSearchTexts?)

    /**
     * The accented texts are read when the setting goes on and again when the cards change: the
     * repository keeps them until then, and lets them go when the setting goes off. Until they are
     * read, Browse still lists everything; only a search waits for them.
     */
    private val accentedTexts: Flow<Accents> = combine(
        settingsRepo.settings.map { it.strictAccentsSearch }.distinctUntilChanged(),
        allRows,
    ) { strict, _ -> strict }
        .transformLatest { strict ->
            if (!strict) {
                deck.search.dropAccented()
                emit(Accents(false, null))
            } else {
                deck.search.accentedIfRead()?.let { emit(Accents(true, it)) } ?: run {
                    emit(Accents(true, null))
                    emit(Accents(true, deck.search.accented()))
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

    private class Inputs(
        val index: RowsIndex,
        val filter: BrowseFilter,
        val extras: Extras,
        val marker: app.ouilearn.core.text.WordMarker,
        val verbForms: List<BrowseItem.VerbForm>,
        val accents: Accents,
        val answers: EnglishAnswers?,
    )

    private val searchIndex = combine(index, accentedTexts, answers, ::Triple)

    val results: StateFlow<BrowseResults?> = combine(searchIndex, settledFilter, extras, wordMarker, allVerbForms) { (idx, accented, answers), f, extras, marker, verbForms ->
        Inputs(idx, f, extras, marker, verbForms, accented, answers)
    }
        // A search with strict accents waits for the accented texts; the bar shows meanwhile.
        .filter { !(it.accents.strict && it.accents.texts == null && it.filter.searching) }
        // A newer filter or a change of cards drops the search under way rather than waiting for it.
        .transformLatest { input ->
            val found = search(input)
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

    /**
     * The cards [search] names in full, each with its place in Best match. With [byLetters], one typed
     * without its apostrophe or its hyphens is found too: « aujourdhui », « petitdejeuner ».
     */
    private fun CardPhrases.named(search: BrowseSearch, strict: Boolean, byLetters: Boolean): Map<String, Int> {
        val out = HashMap<String, Int>()
        for (typed in search.phrases) {
            for (phrase in of(BrowseSearch.normalize(typed, strictAccents = false))) {
                if (!strict || phrase.accented == typed) out[phrase.id] = minOf(out[phrase.id] ?: phrase.place, phrase.place)
            }
        }
        // "Took care" is "to take care (of)".
        for ((typed, sentence) in search.otherPhrases) {
            // "To be (a certain age)" isn't what "am" is short for.
            if (search.isShort && !sentence) continue
            for (phrase in of(typed)) {
                if (phrase.kind == CardPhrases.Kind.Name || strict && phrase.accented == null) continue
                val place = if (sentence) phrase.place else if (phrase.place == PLACE_FIRST_MEANING) PLACE_OTHER_FORM else PLACE_LATER_FORM
                out[phrase.id] = minOf(out[phrase.id] ?: place, place)
            }
        }
        if (out.isNotEmpty() || !byLetters) return out
        for (typed in search.phraseLetters) {
            for (phrase in named(BrowseSearch.normalize(typed, strictAccents = false))) {
                if (!strict || phrase.accented?.let(BrowseSearch::letters) == typed) out[phrase.id] = PLACE_WORD
            }
        }
        return out
    }

    private val CardPhrases.Phrase.place: Int
        get() = when (kind) {
            CardPhrases.Kind.Name -> PLACE_WORD
            CardPhrases.Kind.FirstMeaning -> PLACE_FIRST_MEANING
            // "To make do" is less likely to be "to make (someone) do".
            CardPhrases.Kind.ShortenedFirstMeaning, CardPhrases.Kind.OtherMeaning -> PLACE_OTHER_MEANING
        }

    /**
     * What was typed, with the apostrophes left out of it: « jaime » is « j'aime ». It stays as typed where a card has it so,
     * and so does a last word that starts one of a card, since it may be on its way: « mélan » and « le mélan » aren't « m'élan ».
     */
    private fun asMeant(typed: String, marker: WordMarker, rows: List<EntryRow>): String {
        val read = marker.withApostrophes(typed) ?: return typed
        val asTyped = BrowseSearch(typed)
        if (rows.any { asTyped.matches(it.searchText) && asTyped.rank(it.searchText) < BrowseSearch.OTHER_FORM }) return typed
        val text = typed.trim()
        // « Je ne sai » is on its way to « je ne sais pas ».
        if (' ' in text && rows.any { asTyped.startsAWordOf(it.searchText) }) return typed
        val last = text.substringAfterLast(' ')
        if (last.lowercase() in WITHOUT_ITS_APOSTROPHE || read.trimEnd().endsWith(last.lowercase())) return read
        val unfinished = BrowseSearch(last)
        if (rows.none { unfinished.startsAWordOf(it.searchText) }) return read
        if (last == text) return typed
        val before = text.dropLast(last.length)
        val previous = before.trim().substringAfterLast(' ').lowercase()
        // « Dans lair » is « dans l'air » and « il maime » « il m'aime », though "lair" and "maimed" start with the same letters.
        val elided = if (last.first().lowercaseChar() in "ld") previous !in BEFORE_NO_ARTICLE else previous in BEFORE_A_PRONOUN
        val whole = BrowseSearch(read)
        if (elided || rows.any { whole.startsAWordOf(it.searchText) }) return read
        return (marker.withApostrophes(before) ?: before) + last
    }

    private suspend fun search(input: Inputs): BrowseResults {
        val context = currentCoroutineContext()
        val idx = input.index
        val rows = idx.rows
        val f = input.filter
        val terms = input.extras.terms
        val explicit = input.extras.explicit
        val marker = input.marker
        val accented = input.accents.texts
        val strict = input.accents.strict
        // A number in figures finds its cards and what has the same figures, not every text with a 4 in it.
        val figures = Figures.typed(f.query)
        val ownNumber = figures?.cards.orEmpty().filter { it in idx.byId }
        val numbers = when {
            figures == null -> emptyList()
            ownNumber.isEmpty() -> figures.parts
            else -> ownNumber + figures.otherWay
        }
        // "Copter" is an answer that « hélico » takes, not « c'opter ».
        val query = if (figures == null && input.answers?.of(f.query).isNullOrEmpty()) asMeant(f.query, marker, rows) else f.query
        val search = BrowseSearch(query, strictAccents = strict)
        val lookup = if (!search.isEmpty && figures == null) marker.lookup(query, strictAccents = strict) else LookupMatches()

        // A card saved since the accented texts were read has its term and first meaning until they are
        // read again. So has a card of the learner's edited since: its old text no longer matches the
        // stored one. Only those are edited in the app, and a deck update reads every text again. With
        // nothing typed the text isn't searched, and the accented texts may not be read yet.
        fun ownText(row: EntryRow): String {
            if (!strict || search.isEmpty) return row.searchText
            return accented?.of(row.id, row.searchText) ?: BrowseSearch.normalize("${row.term} | ${row.gloss}", strictAccents = true)
        }
        fun textOf(row: EntryRow): String = ownText(row) + explicit[row.id]?.text(strict).orEmpty()
        // « Poser un lapin » is « poser un lapin (à qqn) », and goes before « poser » and « lapin ».
        val byLetters = !search.isEmpty && (!lookup.singleWord || lookup.whole.isEmpty() && lookup.grammar.isEmpty())
        val named = if (search.isEmpty) emptyMap() else idx.phrases(deck.search).named(search, strict, byLetters)
        val hasAccents = BrowseSearch.normalize(query, strictAccents = true) != BrowseSearch.normalize(query, strictAccents = false)
        // "Blow dryer" is an answer that « sèche-cheveux » takes, though its page says "hairdryer".
        val answered = if (search.isEmpty || figures != null || hasAccents && lookup.singleWord) emptySet() else {
            // "To pa" is the start of "to pay", and no search for « papa », which takes "pa". "To no avail" is a whole answer.
            val asVerb = query.trim().let { it.startsWith("to ", ignoreCase = true) && ' ' !in it.substring(3).trim() }
            val withTo = if (asVerb) input.answers?.withTo(query).orEmpty() else emptySet()
            input.answers?.of(query).orEmpty().let { ids -> if (asVerb) ids.filterTo(HashSet()) { it in withTo || "to " in idx.byId[it]?.gloss.orEmpty() } else ids }
        }
        // "Flashcards" is of "flashcard". The cards with the word itself in their meanings go first, as "teachers" has « professeur » before « maître ».
        val answeredByPlural = if (search.isEmpty || figures != null || hasAccents || answered.isNotEmpty()) emptySet() else input.answers?.ofPlural(query).orEmpty()
        val formRank = HashMap<String, Pair<Int, String?>>(lookup.entries.size)
        lookup.entries.forEachIndexed { i, w -> formRank[w.id] = i to w.surface }
        // The cards of the grammar words typed, which take the place those have.
        val small = lookup.grammar.mapNotNullTo(HashSet()) { it.card }

        // A Le or la ending rule made into a card (« -ence ») isn't a word: it shows only under My cards.
        fun matchesFilters(row: EntryRow): Boolean =
            (!f.customOnly || row.custom) &&
                (f.customOnly || !DeckRepository.isEndingRule(row.custom, row.term)) &&
                (f.statuses.isEmpty() || row.status() in f.statuses) &&
                (f.levels.isEmpty() || f.levels.any { it.name == row.level }) &&
                (f.regions.isEmpty() || f.regions.any { it.name == row.region })

        // A learner's own expressions have no family.
        fun inFamily(row: EntryRow, choice: FamilyChoice): Boolean = input.extras.families[row.id].let { families ->
            if (choice.family == null) row.custom && families == null else families != null && choice.family in families
        }

        // « à pied » is one of the "body idioms", and goes after every card that says "body" itself.
        fun onlyByFamily(row: EntryRow, text: String): Boolean {
            val tags = input.extras.families[row.id]?.filter { it.searched }?.map { it.tag }
            return !tags.isNullOrEmpty() && !search.matches(text.split(" | ").filter { it !in tags }.joinToString(" | "))
        }

        fun inPart(row: EntryRow): Boolean = when (f.part) {
            ListPart.All -> true
            ListPart.Words -> row.isWord
            ListPart.Expressions -> if (f.kind == null) !row.isWord else row.kind == f.kind || alsoListedAs(row) == f.kind
        }

        // Profanity and the like are listed only for someone searching for that word, or once started:
        // a child typing « p » shouldn't see them among the results.
        fun started(row: EntryRow) = row.newCards < row.totalCards || row.flagRank > 0
        // An ordinary word that is left out for its other meaning (« baiser ») is found like any word once that is shown.
        fun leftOut(row: EntryRow) = row.unlisted && !started(row) && (search.isEmpty || row.id !in explicit)
        // A form match counts only when the query is a whole form of the word (« chiait »), not the
        // first letters of one: « put » must not list « putain », nor « mer » « merdique ». A form that
        // is also a form of an ordinary word (« fous », crazy) is a search for that word, not for « foutre ».
        val ordinaryForm = lookup.entries.any { it.id !in lookup.partial && it.id !in idx.unlistedIds }
        // Accents are left out of a search, but « monte », goes up, is no search for the crude « monté », nor
        // « troublé » for a crude word that means "trouble". The ordinary words of a phrase don't count: « faire ses
        // delices de » is a search for the expression.
        val ordinaryAsTyped by lazy(LazyThreadSafetyMode.NONE) {
            val asTyped = marker.lookup(query, suggestions = false, strictAccents = true)
            asTyped.singleWord && asTyped.entries.any { it.id !in idx.unlistedIds }
        }
        fun onlyWithoutAccents(row: EntryRow) = !search.isExactly(row.term) &&
            (hasAccents || search.isWhole(BrowseSearch.normalize(row.term, strictAccents = false))) && ordinaryAsTyped
        fun listed(row: EntryRow) = when {
            // A lesson's or mistake's sentence isn't a word: it is found by searching for it, once started.
            row.type == EntryType.Sentence.name -> !search.isEmpty &&
                (started(row) || idx.sameWord(row.term) !in idx.expressions && textOf(row).let { search.isWhole(it) || search.isSaying(it) })
            else -> !leftOut(row) || (search.isWhole(textOf(row)) && !onlyWithoutAccents(row)) ||
                (row.id in formRank && row.id !in lookup.partial && !ordinaryForm)
        }

        /**
         * A row that is shown, with what its place in the list depends on, worked out once: for Best
         * match, its [place] (see [bestMatchPlace]) and then [tieBreak], lower first.
         */
        class Hit(val row: EntryRow, val sortKey: String, val place: Int, val tieBreak: Int)

        val order = f.shownSort
        // "Hair" is English as it stands, and « haïr » only without its accent, so it goes after what means "hair".
        val english = if (hasAccents || search.isEmpty || figures != null) null else BrowseSearch(query, strictAccents = true)
        var isEnglish = false
        val found = ArrayList<Hit>()
        var words = 0
        var expressions = 0
        val families = HashMap<FamilyChoice, Int>()
        val choices = FamilyChoice.among(f.families)
        rows.forEachIndexed { i, row ->
            if (i % 1024 == 0) context.ensureActive()
            val text = textOf(row)
            val textMatch = if (figures == null) search.matches(text) else figures.isIn(text)
            val form = formRank[row.id]?.first
            val byName = named[row.id]
            val said = search.said?.takeIf { it.card == row.id }
            val number = numbers.indexOf(row.id)
            if ((textMatch || form != null || byName != null || said != null || number >= 0 || row.id in answered || row.id in answeredByPlural) && matchesFilters(row) && listed(row)) {
                if (row.isWord) words++ else expressions++
                if (!inPart(row)) return@forEachIndexed
                if (choices.isNotEmpty()) {
                    choices.forEach { if (inFamily(row, it)) families[it] = (families[it] ?: 0) + 1 }
                    if (f.family != null && !inFamily(row, f.family)) return@forEachIndexed
                }
                val term = terms[row.id]
                val shown = if (term != null) row.copy(term = term) else row
                val key = if (term != null) BrowseSearch.sortKey(term) else idx.sortKeys[row.id] ?: BrowseSearch.sortKey(row.term)
                found += if (order != BrowseSort.BestMatch) {
                    Hit(shown, key, 0, 0)
                } else {
                    val byText = when {
                        !textMatch -> Int.MAX_VALUE
                        onlyByFamily(row, text) -> PLACE_FAMILY
                        else -> bestMatchPlace(text, search, row.gloss)
                    }.let {
                        when (row.id) {
                            in answered -> minOf(it, PLACE_ANSWER)
                            in answeredByPlural -> minOf(it, PLACE_LATER_FORM)
                            else -> it
                        }
                    }
                    val byForm = when {
                        form == null -> Int.MAX_VALUE
                        row.id in small -> if (lookup.singleWord) PLACE_GRAMMAR_WORD else PLACE_GRAMMAR_IN_PHRASE
                        row.id in lookup.partial -> PLACE_FORM_START
                        lookup.singleWord -> PLACE_FORM
                        else -> PLACE_WORD_IN_PHRASE
                    }
                    when {
                        number >= 0 -> Hit(shown, key, PLACE_NUMBER, number)
                        // Before a card that has only a word of it.
                        said != null -> Hit(shown, key, PLACE_FIRST_MEANING, 0)
                        // After a card written as typed.
                        byName != null && byName < minOf(byText, byForm) -> Hit(shown, key, byName, if (byName == PLACE_WORD) OTHER_LETTERS else 1)
                        // The page has all of what was typed, and the others only a word of it. « À b » is « à bientôt » before « au revoir ».
                        byText in PLACE_WORD_START..<PLACE_FAMILY && byForm >= PLACE_WORD_IN_PHRASE && search.isPhraseIn(text) ->
                            Hit(shown, key, PLACE_WORD_IN_PHRASE, if (byText == PLACE_WORD_START) -2 else -1)
                        // « Menotte » is « menottes » before « menotter »: the card has the plural as its title.
                        form != null && row.id !in lookup.partial && search.isSingularOf(row.term, strictAccents = hasAccents) ->
                            Hit(shown, key, PLACE_WORD, if (search.isSingularOf(row.term, strictAccents = true)) 1 else OTHER_ACCENTS)
                        // The words the query is a form of go by how common that reading is.
                        form != null && byForm < byText -> Hit(shown, key, byForm, form)
                        // « pâté » before « pâte » for someone who typed the accent, and a word before
                        // a lesson's sentence that says the same (« Je vous en prie. »).
                        byText == PLACE_WORD -> {
                            val sentence = if (row.type == EntryType.Sentence.name) 1 else 0
                            when {
                                search.isExactly(row.term) -> Hit(shown, key, byText, sentence)
                                // « Ferme » after « fermer » for « fermé », a form with the accent that was typed.
                                hasAccents -> Hit(shown, key, PLACE_FORM, Int.MAX_VALUE)
                                // « Café » is "café" too.
                                english?.meaningMatch(row.gloss) == 0 || search.meaningMatch(row.gloss) != 0 && search.isAMeaning(text) -> Hit(shown, key, byText, 2 + sentence)
                                else -> Hit(shown, key, byText, OTHER_ACCENTS + sentence)
                            }
                        }
                        byText == PLACE_FIRST_MEANING -> {
                            if (english?.meaningMatch(row.gloss) == 0) isEnglish = true
                            Hit(shown, key, byText, 0)
                        }
                        byText == PLACE_OTHER_FORM -> Hit(shown, key, byText, search.formMatch(row.gloss))
                        // « La côte » is « côte » before « côté ».
                        byText == PLACE_OTHER_MEANING && search.isExactly(row.term) -> Hit(shown, key, byText, -1)
                        else -> Hit(shown, key, byText, 0)
                    }
                }
            }
        }
        context.ensureActive()
        if (isEnglish) {
            val asTyped = marker.lookup(query, suggestions = false, strictAccents = true).entries.mapTo(HashSet()) { it.id }
            for ((i, hit) in found.withIndex()) {
                if (hit.place == PLACE_WORD && hit.tieBreak in OTHER_ACCENTS until OTHER_LETTERS ||
                    hit.place == PLACE_FORM && hit.row.id !in asTyped && english?.meaningMatch(hit.row.gloss) != 0 && !search.isAMeaning(textOf(hit.row))
                ) {
                    found[i] = Hit(hit.row, hit.sortKey, PLACE_FIRST_MEANING_LEAD, 1 + hit.place)
                }
            }
        }

        // "China" is the country before « il china », and "USA" before « il usa ».
        fun isPlaceMeant(hit: Hit) = Articles.isName(hit.row.term) && hit.place in PLACE_FIRST_MEANING..PLACE_ANSWER &&
            (hit.row.id in answered || search.isWhole(textOf(hit.row)))
        if (order == BrowseSort.BestMatch && lookup.singleWord && found.any(::isPlaceMeant)) {
            for ((i, hit) in found.withIndex()) {
                if (hit.place == PLACE_FORM && !search.isAMeaning(textOf(hit.row))) found[i] = Hit(hit.row, hit.sortKey, PLACE_ANSWER, 1)
            }
        }

        // "Breakfast" is « déjeuner » before « petit-déjeuner » for someone who learns the French of Québec.
        fun isOfTheOtherRegion(hit: Hit) = hit.row.region != Region.All.name && hit.row.region != input.extras.region.name

        // Best match goes by place (see bestMatchPlace). Rows that match equally stay in the database's
        // order, by level and then frequency. The other orders are applied to the whole list below.
        if (order == BrowseSort.BestMatch) found.sortWith(compareBy({ it.place }, { it.tieBreak }, ::isOfTheOtherRegion))
        context.ensureActive()

        val entryItems = found.map { hit ->
            val said = search.said?.takeIf { it.card == hit.row.id }?.french
            val surface = said ?: formRank[hit.row.id]?.second
            // « coloria » only starts with "color", which « colorier » has among its meanings.
            val showForm = surface != null && !shows(hit.row.term, surface) && !(hit.row.id in lookup.partial && search.matches(ownText(hit.row)))
            val meaning = explicit[hit.row.id]?.takeIf { !search.isEmpty && surface == null && !search.matches(ownText(hit.row)) }?.matching(search)
            BrowseItem.Entry(BrowseRow(hit.row, if (showForm) surface else null, meaning, said), hit.sortKey)
        }

        val listed = found.mapTo(HashSet(found.size)) { it.row.id }
        val grammarWords = when {
            f.hidesGrammarWords -> emptyList()
            figures != null -> emptyList()
            // « on » is a grammar word, and "on" the meaning of another, « sur ».
            !search.isEmpty -> (lookup.grammar + (if (byLetters) marker.grammarWordsLike(search) else emptyList()) + marker.allGrammarWords().filter { g -> search.matchesText("${g.term} ${g.gloss} ${g.note.orEmpty()}") })
                .distinctBy { it.id }
            else -> marker.allGrammarWords()
        }.filter { g ->
            (f.levels.isEmpty() || g.level in f.levels) &&
                // The card of « où » has only "where", so a search for "when" finds the word itself, whose page leads to the card.
                if (g.card != null) !search.isEmpty && g.card !in listed else idx.sameWord(g.term) !in idx.deckTerms
        }
        words += grammarWords.size
        // Linking words and Constructions also list the grammar words of that kind (« et », « ne… que »), which have no family.
        val grammarItems = grammarWords
            .filter { f.family == null }
            .filter { f.part != ListPart.Expressions || f.kind != null && AlsoListedAs.typeOf(it.term) == f.kind }
            .map { BrowseItem.Grammar(it) }

        val verbForms = if (f.includeVerbForms) {
            val out = ArrayList<BrowseItem.VerbForm>()
            input.verbForms.forEachIndexed { i, vf ->
                if (i % 1024 == 0) context.ensureActive()
                // The forms are made once; the card behind each one is read as it is now.
                val row = idx.byId[vf.row.id] ?: return@forEachIndexed
                if (matchesFilters(row) &&
                    (!leftOut(row) || (!ordinaryForm && search.isWhole(if (strict) BrowseSearch.normalize(vf.form, strictAccents = true) else vf.normalizedForm))) &&
                    search.matches(if (strict) vf.accentedSearchText else vf.searchText)
                ) {
                    out += if (row === vf.row) vf else vf.copy(row = row)
                }
            }
            // Closest first, as for the words: the typed form, then the forms of a verb typed whole, then
            // forms that start with what is typed, each group A to Z.
            if (order == BrowseSort.BestMatch) out.sortedWith(compareBy({ search.rank(if (strict) it.accentedSearchText else it.searchText) }, { it.sortKey })) else out
        } else {
            emptyList()
        }
        context.ensureActive()
        words += verbForms.size
        val verbFormItems = if (f.part == ListPart.Expressions) emptyList() else verbForms

        val all = entryItems + grammarItems + verbFormItems
        val combined: List<BrowseItem> = when (order) {
            BrowseSort.BestMatch -> {
                val typed = lookup.grammar.mapTo(HashSet()) { it.id }
                fun placed(word: MarkWord): Pair<Int, Int> {
                    // A single word that is a grammar word or a form of one comes before every card.
                    if (lookup.singleWord && word.id in typed) return PLACE_GRAMMAR_WORD to 0
                    val text = listOf(word.term, word.gloss).joinToString(" | ") { BrowseSearch.normalize(it, strict) }
                    val place = bestMatchPlace(text, search, firstSense(word))
                    return when {
                        place == PLACE_WORD -> place to if (search.isExactly(word.term)) 0 else 2
                        // "On" in "come on" is « on » too: after the cards that hold the phrase.
                        word.id in typed -> minOf(place, PLACE_GRAMMAR_IN_PHRASE) to 0
                        else -> place to 0
                    }
                }
                // « mais », "but", before « sauf », "except, but", and « parce que », "because", before « car », "because, for".
                val grammarRows = grammarItems
                    .sortedWith(compareBy({ search.meaningMatch(firstSense(it.word).substringBefore(',')) }, { firstSense(it.word).count { c -> c == ',' } }))
                    .map { it to placed(it.word) }
                    .sortedWith(compareBy({ it.second.first }, { it.second.second }))
                val merged = ArrayList<BrowseItem>(grammarRows.size + entryItems.size + verbFormItems.size)
                var next = 0
                // Among equal matches the cards go by level. A grammar word goes after those of its own level, so
                // "well" is « bien » before « bah », and before the rest, so "so" is « donc » before « tellement ».
                fun comesBefore(word: BrowseItem.Grammar, place: Pair<Int, Int>, i: Int): Boolean {
                    val hit = found[i]
                    return when {
                        place.first != hit.place -> place.first < hit.place
                        place.second != hit.tieBreak -> place.second < hit.tieBreak
                        else -> word.levelOrdinal < entryItems[i].levelOrdinal || isOfTheOtherRegion(hit)
                    }
                }
                for (i in entryItems.indices) {
                    while (next < grammarRows.size && comesBefore(grammarRows[next].first, grammarRows[next].second, i)) merged += grammarRows[next++].first
                    merged += entryItems[i]
                }
                while (next < grammarRows.size) merged += grammarRows[next++].first
                merged += verbFormItems
                merged
            }
            // The database's order within each level, after the grammar words, which are the commonest of all.
            BrowseSort.Common -> (grammarItems + entryItems + verbFormItems).sortedBy { it.levelOrdinal }
            BrowseSort.Alphabetical -> all.sortedWith(compareBy({ it.sortKey }, { it.displayTerm.lowercase() }))
            BrowseSort.Level -> all.sortedWith(compareBy({ it.levelOrdinal }, { it.sortKey }, { it.displayTerm.lowercase() }))
            BrowseSort.Status -> all.sortedWith(
                compareBy({ it.statusOrdinal }, { it.levelOrdinal }, { it.sortKey }, { it.displayTerm.lowercase() }),
            )
        }

        return BrowseResults(combined, PartCounts(words, expressions), f, strict, families, figures?.written.takeIf { ownNumber.isEmpty() })
    }

    /** The sheet a grammar word opens when tapped, the same as in a lesson or a story. */
    val words = WordTools(deck, deckReady, settingsRepo, speaker, study, viewModelScope)

    private companion object {
        /** Once the list is on screen and the first letters are typed. */
        const val USES_AFTER_MS = 2_000L

        const val FREQUENCY_PREFIX = "lx-"
        const val TOPIC_PREFIX = "tp-"

        /** The places in Best match, first to last. */
        const val PLACE_NUMBER = -2
        const val PLACE_GRAMMAR_WORD = -1
        const val PLACE_WORD = 0
        const val PLACE_FORM = 1
        const val PLACE_FIRST_MEANING = 2
        const val PLACE_FIRST_MEANING_LEAD = 3
        const val PLACE_OTHER_MEANING = 4
        const val PLACE_ANSWER = 5
        const val PLACE_OTHER_FORM = 6
        const val PLACE_LATER_FORM = 7
        const val PLACE_WORD_IN_PHRASE = 8
        const val PLACE_WORD_START = 9
        const val PLACE_FORM_START = 10
        const val PLACE_GRAMMAR_IN_PHRASE = 13
        const val PLACE_FAMILY = 14

        /** Among the words typed whole: one with other accents, then one with other apostrophes, hyphens, or brackets. */
        const val OTHER_ACCENTS = 4
        const val OTHER_LETTERS = 6

        /** Typed without their apostrophe more often than as the start of « jaillir », « silence », or « quille ». */
        val WITHOUT_ITS_APOSTROPHE = setOf("jai", "cest", "sil", "quil")

        /** No « l' » or « d' » comes after these, apart from « de l'eau » and the like, which cards have. */
        val BEFORE_NO_ARTICLE = setOf(
            "le", "la", "les", "un", "une", "des", "du", "de", "au", "aux", "mon", "ma", "mes", "ton", "ta", "tes", "son", "sa", "ses",
            "notre", "nos", "votre", "vos", "leur", "leurs", "ce", "cet", "cette", "ces",
        )

        /** What a pronoun without its « e » comes after: « il maime », « pour sasseoir », « ne ». */
        val BEFORE_A_PRONOUN = setOf(
            "je", "tu", "il", "elle", "on", "nous", "vous", "ils", "elles", "ne", "qui", "que", "et", "si", "mais", "quand", "pour",
        )

        /**
         * Where a row goes in Best match from its search [text] ([BrowseSearch.rank]), first to last: the word itself;
         * a word the query is a form of; a word whose first meaning is the query ("cough", « toux »),
         * then the same once "to" or "a" is left out ("to cough", « tousser »); another meaning, a
         * variant or a tag; a word whose first meaning is the query in another form ("bought", « acheter »), then one
         * with a later meaning that is (« prendre »); a word of a phrase typed (« aller » in « elle est allée »); the start of
         * the word; the start of a form (« firent » for "fire"); the start of another field; the
         * start of a word inside one; anywhere else; only the name of its family. The form places come from the word finder,
         * and the cards of a number typed in figures come before them all.
         */
        fun bestMatchPlace(text: String, search: BrowseSearch, gloss: String): Int = when (val rank = search.rank(text)) {
            1 -> when (search.meaningMatch(gloss)) {
                0 -> PLACE_FIRST_MEANING
                1 -> PLACE_FIRST_MEANING_LEAD
                // Another field may be French, where "a" was « à »: « à sec » is no meaning "sec".
                else -> search.rank(text, leadA = false).let { if (it == 1) PLACE_OTHER_MEANING else place(it) }
            }
            BrowseSearch.OTHER_FORM -> when {
                search.formMatch(gloss) < 2 -> PLACE_OTHER_FORM
                // "Am" is more often the start of « ami » than a search for every word that can be "to be".
                search.isShort -> PLACE_FORM_START
                else -> PLACE_LATER_FORM
            }
            else -> place(rank)
        }

        /**
         * The first meaning of a grammar word, which is what its gloss has before a semicolon, without the notes in
         * brackets: « tout » is "all" first, so "very" lists it after « très ».
         */
        private fun firstSense(word: MarkWord): String = word.gloss.replace(NOTES, "").substringBefore(';')

        private val NOTES = Regex("""\s*\([^)]*\)""")

        /** Whether a row with [term] already shows [form]: « amie » in « ami / amie », « casser la tête » in « se casser la tête ». */
        private fun shows(term: String, form: String): Boolean {
            fun letters(text: String) = BrowseSearch.letters(AnswerChecker.normalize(text, accents = false))
            val shown = term.split(SHOWN_PARTS) + term.substringBefore(" +") + BrowseSearch.names(term)
            return letters(form).let { typed -> shown.any { letters(it) == typed } }
        }

        private fun place(rank: Int): Int = when (rank) {
            0 -> PLACE_WORD
            1 -> PLACE_OTHER_MEANING
            BrowseSearch.OTHER_FORM -> PLACE_LATER_FORM
            3 -> PLACE_WORD_START
            else -> PLACE_FORM_START + rank - 3
        }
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

private val EntryRow.kind: EntryType? get() = EntryType.entries.firstOrNull { it.name == type }?.category

/** The words of a row's term with its feminine: « auteur / autrice (auteure) ». */
private val SHOWN_PARTS = Regex("\\s*[/()]\\s*")

/**
 * The other type a row is listed under in Browse. Only words without a gender: « car » the coach is
 * a noun, and only the conjunction is a linking word.
 */
private fun alsoListedAs(row: EntryRow): EntryType? = AlsoListedAs.typeOf(row.term).takeIf { row.gender == null }
