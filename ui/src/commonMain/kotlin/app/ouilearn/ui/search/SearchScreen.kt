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

package app.ouilearn.ui.search

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.JoinInner
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.notes.NoteSearch
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.search.ContentHits
import app.ouilearn.core.search.ContentSearch
import app.ouilearn.core.search.PracticeHit
import app.ouilearn.core.search.SearchPlace
import app.ouilearn.core.text.BrowseSearch
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.VerbTense
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.db.EntryRow
import app.ouilearn.ui.LookedUpRoute
import app.ouilearn.ui.WordPane
import app.ouilearn.ui.browse.BrowseFilter
import app.ouilearn.ui.browse.BrowseItem
import app.ouilearn.ui.browse.BrowseResults
import app.ouilearn.ui.browse.BrowseViewModel
import app.ouilearn.ui.browse.ListPart
import app.ouilearn.ui.browse.PartCounts
import app.ouilearn.ui.browse.icon
import app.ouilearn.ui.browse.isExpression
import app.ouilearn.ui.browse.label
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.ListBesidePage
import app.ouilearn.ui.components.LocalNativeBar
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.OpenRowStaysInView
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PlaceRow
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SearchField
import app.ouilearn.ui.components.SearchInBar
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.WordMenu
import app.ouilearn.ui.components.WordMenuState
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.genderLabel
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.menuState
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.regionLabel
import app.ouilearn.ui.components.regional
import app.ouilearn.ui.components.shownAtFirst
import app.ouilearn.ui.components.shownTitle
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.components.tenseHelp
import app.ouilearn.ui.components.tenseLabel
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.grammar.line
import app.ouilearn.ui.grammar.title
import app.ouilearn.ui.grammarInPane
import app.ouilearn.ui.lookedup.LatestLookUps
import app.ouilearn.ui.lookedup.LookedUpSheet
import app.ouilearn.ui.lookedup.LookedUpViewModel
import app.ouilearn.ui.notes.NoteLine
import app.ouilearn.ui.notes.noteLines
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.browse_home_search
import app.ouilearn.ui.res.browse_loading
import app.ouilearn.ui.res.browse_pick_word
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.links_conjugation_tenses
import app.ouilearn.ui.res.notes_title
import app.ouilearn.ui.res.own_yours
import app.ouilearn.ui.res.sayit_tab_lessons
import app.ouilearn.ui.res.sayit_tab_practice
import app.ouilearn.ui.res.sayit_tab_reading
import app.ouilearn.ui.res.sayit_tab_situations
import app.ouilearn.ui.res.search_add_own
import app.ouilearn.ui.res.search_all_expressions
import app.ouilearn.ui.res.search_all_words
import app.ouilearn.ui.res.search_hint
import app.ouilearn.ui.res.search_mistake_line
import app.ouilearn.ui.res.search_near
import app.ouilearn.ui.res.search_none
import app.ouilearn.ui.res.search_none_help
import app.ouilearn.ui.res.search_number
import app.ouilearn.ui.res.search_pages
import app.ouilearn.ui.res.search_pick
import app.ouilearn.ui.res.search_show_all
import app.ouilearn.ui.res.sidebar_search
import app.ouilearn.ui.res.topics_title
import app.ouilearn.ui.res.which_tense_link
import app.ouilearn.ui.res.words_link
import app.ouilearn.ui.smallwords.help
import app.ouilearn.ui.smallwords.title
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.topics.topicIcon
import app.ouilearn.ui.whichtense.title
import app.ouilearn.ui.wordInPane
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** A word the search found: one of the deck's or the learner's own, or a grammar word, which has a page but no card. */
data class WordHit(
    val id: String?,
    val term: String,
    val gender: Gender?,
    val meaning: String,
    val region: Region? = null,
    /** The word whose page has [term], when that is a sentence. */
    val of: String? = null,
    /** How it stands among the cards, for its right-click menu. */
    val row: EntryRow? = null,
) {
    /** Its page's name beside the results. */
    val inPane: String get() = if (id == null) grammarInPane(term) else wordInPane(id)
}

/** A verb typed whole, which Conjugation can ask about, with its first forms in the present. */
data class VerbHit(val infinitive: String, val forms: String)

data class SearchUi(
    val query: String,
    val words: List<WordHit>,
    val expressions: List<WordHit>,
    /** How many match in all: [words] and [expressions] are the closest. */
    val counts: PartCounts,
    /** An expression is a closer match than any word. */
    val expressionsFirst: Boolean,
    /** The search is the name of a point of grammar, which comes before the constructions that need it. */
    val pointsFirst: Boolean,
    val verb: VerbHit?,
    val content: ContentHits,
    val points: GrammarPoints,
    val notes: List<NoteLine> = emptyList(),
    /** What was typed, in words, when it is a number without a card: « quarante-sept » for 47. */
    val number: String? = null,
    /** The words spelled nearly like what was typed, when no word was found. */
    val near: List<WordHit> = emptyList(),
) {
    /** How many rows a group shows before the rest are asked for: more when no other group follows it. A part of Settings takes no room from the words. */
    val few: Int
        get() = if (groups > 1) FEW else FEW_ALONE

    private val groups: Int
        get() = listOf(
            words, expressions, content.points, notes, content.lessons, content.practice + listOfNotNull(verb), content.topics,
            content.situations, content.texts, content.places.filterNot { it.inSettings },
        ).count { it.isNotEmpty() }

    /** The key of the row that [open] was opened from. */
    fun rowOf(open: String): String? = when (open.substringBefore(':')) {
        POINT -> "p:" + open.substringAfter(':')
        SITUATION -> "s:" + open.substringAfter(':')
        else -> (words + expressions).firstOrNull { it.inPane == open }?.let { "w:${it.id ?: it.term}" }
    }

    val isEmpty: Boolean get() = words.isEmpty() && expressions.isEmpty() && verb == null && content.isEmpty && notes.isEmpty()

    companion object {
        private const val FEW = 5
        const val FEW_ALONE = 10
    }
}

/**
 * The one search. Words come from [found], the word list's own search, and the rest is looked up for
 * the same query, so a page never shows words for one query and lessons for another.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel(
    found: Flow<BrowseResults?>,
    private val content: ContentRepository,
    private val deck: DeckRepository,
    settings: SettingsRepository,
    notes: Flow<List<NoteLine>>,
    ownTexts: Flow<List<ReadingText>>,
) : ViewModel() {
    private class Library(val search: ContentSearch, val points: GrammarPoints)

    private val library = ownTexts.map { own ->
        val points = content.grammarPoints()
        Library(
            ContentSearch(
                points, content.lessons().lessons, content.mistakes().mistakes, content.situations(), own + content.reading().texts, content.topics(),
            ),
            points,
        )
    }

    val state: StateFlow<SearchUi?> = combine(found.filterNotNull(), library, settings.settings, ::Triple)
        .mapLatest { (results, library, settings) -> search(results, library, settings) }
        .combine(notes) { found, notes ->
            val search = NoteSearch(found.query)
            if (search.isEmpty) found else found.copy(notes = notes.filter { search.matches(it.title, it.text) })
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private suspend fun search(results: BrowseResults, library: Library, settings: Settings): SearchUi {
        val query = results.filter.query
        if (!results.filter.searching) return SearchUi(query, emptyList(), emptyList(), PartCounts(), expressionsFirst = false, pointsFirst = false, null, ContentHits(), library.points)
        val closest = results.items.filterNot { it.isExpression }.take(WORDS)
        val expressions = results.items.filter { it.isExpression }.take(WORDS)
        val entries = deck.getAll((closest + expressions + results.near).filterIsInstance<BrowseItem.Entry>().map { it.browseRow.row.id })
        fun hit(item: BrowseItem): WordHit =
            when (item) {
                is BrowseItem.Entry -> {
                    val row = item.browseRow.row
                    val written = entries[row.id]?.let { Articles.withArticle(it) }
                    // « j'ai soif » for "I'm thirsty", with the word whose page it is on beside its meaning.
                    item.browseRow.said?.let { return WordHit(row.id, it, null, item.browseRow.gloss, row.regional(), of = row.term, row = row) }
                    WordHit(row.id, written ?: row.term, Gender.entries.firstOrNull { it.name == row.gender }, item.browseRow.gloss, row.regional(), row = row)
                }
                is BrowseItem.Grammar -> WordHit(null, item.word.term, null, item.word.gloss)
                is BrowseItem.VerbForm -> WordHit(item.entryId, item.form, null, item.gloss)
            }
        val nearest = results.items.firstOrNull()?.takeIf { it.isExpression }
        val content = library.search.search(query)
        // « subjonctif » is part of the name of fifty constructions, « il faut que + subjonctif ».
        // So is it of the hint of a few small words: « sans que », "without (followed by the subjonctif, the subjunctive)".
        val typed = BrowseSearch(query)
        val onlyMentioned = nearest != null && !typed.isExactly(nearest.displayTerm) ||
            (results.items.firstOrNull() as? BrowseItem.Grammar)?.word?.let { !typed.matchesText("${it.term} ${it.gloss.replace(HINT, " ")}") } == true
        // The card for the word itself only says what the subjunctive is called.
        val isTerm = (results.items.firstOrNull() as? BrowseItem.Entry)?.let { entries[it.browseRow.row.id] }?.tags?.contains(GRAMMAR_TERM) == true
        // « Plus-que-parfait » and "if clauses" are nothing but grammar, though the letters are in « plaire » and « if ».
        // « Connaitre » is « connaître », with or without its accent.
        fun plain(text: String) = BrowseSearch.normalize(text, strictAccents = false)
        val unaccented = BrowseSearch(plain(query))
        val isWord = results.items.take(WORDS).any { unaccented.isExactly(plain(it.displayTerm)) || typed.meaningMatch(it.meaning) < 2 }
        // "Feelings" and "colours" are words too, which a point is only looked up by. "Questions" is the title of one.
        val isPlural = ' ' !in query.trim() && results.items.take(WORDS).any { typed.isExactly("${it.displayTerm}s") || typed.formMatch(it.meaning) < 2 }
        val pointsFirst = (onlyMentioned || isTerm) && content.points.any { it.isNamed(query) } ||
            !isWord && content.points.firstOrNull()?.isCalled(query, byTitle = isPlural) == true
        return SearchUi(query, closest.map(::hit), expressions.map(::hit), results.counts, nearest != null, pointsFirst, verb(query, settings), content, library.points, number = results.number, near = results.near.map(::hit))
    }

    private suspend fun verb(query: String, settings: Settings): VerbHit? {
        val typed = BrowseSearch.normalize(query, strictAccents = false).trim()
        if (INFINITIVE_ENDINGS.none(typed::endsWith)) return null
        val verb = ConjugationVerb.typed(deck.trainers.conjugationVerbs(settings, allLevels = true), query) ?: return null
        val forms = FrenchConjugator.conjugate(verb.infinitive, "verbe")?.tenses?.get(VerbTense.Present).orEmpty()
        return VerbHit(verb.infinitive, forms.map { it.spoken }.filter { it.isNotBlank() }.take(3).joinToString(", "))
    }

    private val BrowseItem.meaning: String
        get() = when (this) {
            is BrowseItem.Entry -> browseRow.gloss
            is BrowseItem.Grammar -> word.gloss
            is BrowseItem.VerbForm -> gloss
        }

    companion object {
        /** The most words, and the most expressions, that the page shows itself. */
        private const val WORDS = SearchUi.FEW_ALONE + 2

        private val INFINITIVE_ENDINGS = listOf("er", "ir", "re")

        /** The tag of the cards for words about grammar, « subjonctif » and « infinitif ». */
        private const val GRAMMAR_TERM = "grammar"

        /** What a meaning says in brackets about using the word. */
        private val HINT = Regex("\\([^)]*\\)")

        /** Whether its name, in either language, starts with all of [query]: « subjonctif » and « subjonctif présent ». */
        private fun GrammarPoint.isNamed(query: String): Boolean {
            val typed = BrowseSearch.normalize(query, strictAccents = false).trim()
            return names.any { "${BrowseSearch.normalize(it, strictAccents = false)} ".startsWith("$typed ") }
        }

        /** Whether [query] is one of its names, whole. With [byTitle], only one its page has as its title counts. */
        private fun GrammarPoint.isCalled(query: String, byTitle: Boolean): Boolean {
            fun plain(text: String) = BrowseSearch.normalize(text, strictAccents = false).replace('-', ' ').trim()
            return plain(query).let { typed -> (if (byTitle) listOfNotNull(name, nameEn) else names).any { plain(it) == typed } }
        }
    }
}

/**
 * Where a search starts: with [inBar] set, from what is typed in a bar the platform draws, under
 * another page's title. [focusTicks] goes up each time the search is asked for again while it is open.
 */
class SearchStart(val inBar: String? = null, val focusTicks: Int = 0)

/** The one search over the whole app, with what is open beside it on a wide window. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    start: SearchStart,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onOpenGrammarWord: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onOpenPoint: (String) -> Unit,
    onOpenVerb: (String) -> Unit,
    onOpenPlace: (SearchPlace) -> Unit,
    onAllWords: (String, ListPart) -> Unit,
    onAdd: (String) -> Unit,
    wordPane: WordPane?,
    pointPane: @Composable (String) -> Unit,
    situationPane: @Composable (String) -> Unit,
    onOpenNote: (NoteLine) -> Unit,
    onOpenLookedUp: (Any) -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf("") }
    val query = start.inBar ?: typed
    val words = appViewModel(key = "search-words") { BrowseViewModel(it.deck, it.deckReady, it.settings, it.speaker, it.study, BrowseFilter(query = query)) }
    val vm = appViewModel(key = "search") { SearchViewModel(words.results, it.content, it.deck, it.settings, it.noteLines(), it.texts.observe()) }
    LaunchedEffect(query) { words.query(query) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val lookedUp = appViewModel(key = "search-looked-up") { LookedUpViewModel(it) }
    val latest = lookedUp.rows.collectAsStateWithLifecycle().value.orEmpty()
    // What shows beside the results, as the kind and id of a link.
    var open by rememberSaveable { mutableStateOf<String?>(null) }

    // Enter opens the first result: of what is typed, so it can wait a moment for the search.
    var enter by remember { mutableStateOf<String?>(null) }
    val firstResult = remember { FocusRequester() }

    val results: @Composable (Boolean) -> Unit = { beside ->
        fun show(kind: String, id: String, otherwise: (String) -> Unit) = if (beside) open = "$kind:$id" else otherwise(id)
        fun showWord(hit: WordHit) {
            if (beside && wordPane != null) {
                wordPane.lookUp(hit.inPane)
                open = hit.inPane
            } else {
                hit.id?.let(onOpenEntry) ?: onOpenGrammarWord(hit.term)
            }
        }
        fun showPoint(id: String) = show(POINT, id, onOpenPoint)
        fun showSituation(id: String) = show(SITUATION, id) { onOpenLink(AppLink(LinkKind.Situation, it, "")) }
        val french = frenchUi()
        LaunchedEffect(ui, enter) {
            val found = ui?.takeIf { it.query == enter } ?: return@LaunchedEffect
            enter = null
            val hits = found.content
            val words = if (found.expressionsFirst) found.expressions + found.words else found.words + found.expressions
            when {
                found.pointsFirst && hits.points.isNotEmpty() -> showPoint(hits.points.first().id)
                words.isNotEmpty() -> showWord(words.first())
                found.notes.isNotEmpty() -> onOpenNote(found.notes.first())
                hits.points.isNotEmpty() -> showPoint(hits.points.first().id)
                hits.lessons.isNotEmpty() -> hits.lessons.first().let { onOpenLink(AppLink(LinkKind.Lesson, it.id, it.title(french))) }
                found.verb != null -> onOpenVerb(found.verb.infinitive)
                hits.practice.isNotEmpty() -> hits.practice.first().open(onOpenLink, onOpenPlace)
                hits.topics.isNotEmpty() -> hits.topics.first().let { onOpenLink(AppLink(LinkKind.Topic, it.id, it.title(french))) }
                hits.situations.isNotEmpty() -> showSituation(hits.situations.first().id)
                hits.texts.isNotEmpty() -> hits.texts.first().let { onOpenLink(AppLink(LinkKind.Reading, it.id, it.title)) }
                hits.places.isNotEmpty() -> onOpenPlace(hits.places.first())
            }
        }
        Results(
            ui,
            typed = query,
            open = open.takeIf { beside },
            onWord = { showWord(it) },
            onPoint = { showPoint(it) },
            onSituation = { showSituation(it) },
            onOpenNote = onOpenNote,
            onOpenLink = onOpenLink,
            onOpenVerb = onOpenVerb,
            onOpenPlace = onOpenPlace,
            onAllWords = onAllWords,
            onAdd = onAdd,
            modifier = Modifier.focusRequester(firstResult).focusGroup(),
        ) {
            // Anyone who opens the search sees these, so an unlisted word waits on the list's own page.
            val inSight = latest.filterNot { it.outOfSight }
            if (inSight.isNotEmpty()) {
                LatestLookUps(
                    lookedUp,
                    inSight,
                    open.takeIf { beside },
                    onWord = { row ->
                        val name = row.inPane
                        if (beside && wordPane != null && name != null) {
                            wordPane.restart()
                            open = name
                        } else {
                            row.page?.let(onOpenLookedUp) ?: lookedUp.openSheet(row)
                        }
                    },
                    onAll = { onOpenLookedUp(LookedUpRoute) },
                )
            }
        }
    }
    val beside: @Composable (String) -> Unit = { key ->
        val id = key.substringAfter(':')
        when (key.substringBefore(':')) {
            POINT -> pointPane(id)
            SITUATION -> situationPane(id)
            else -> wordPane?.invoke(key) { open = null }
        }
    }
    // Nothing stands beside a search that has nothing to pick from. Before one, a word looked up lately can be open.
    val found = if (query.isBlank()) open != null && latest.any { it.inPane == open } else ui?.isEmpty == false
    val page: @Composable () -> Unit = {
        val nothing = when {
            found -> stringResource(Res.string.search_pick)
            query.isBlank() && latest.any { !it.outOfSight } -> stringResource(Res.string.browse_pick_word)
            else -> ""
        }
        ListBesidePage(open.takeIf { found }, beside, nothing) { results(it) }
        LookedUpSheet(lookedUp, onOpenLookedUp, onAdd)
    }
    if (start.inBar != null) {
        page()
        return
    }

    val focus = remember { FocusRequester() }
    val native = LocalNativeBar.current
    // The cursor goes into the field as the page opens, not again on coming back from a result, and
    // when the search is asked for once more.
    var focusedFor by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(start.focusTicks) {
        if (focusedFor == start.focusTicks) return@LaunchedEffect
        focusedFor = start.focusTicks
        if (native != null) {
            native.focusSearch()
            return@LaunchedEffect
        }
        withFrameNanos {}
        val _ = runCatching { focus.requestFocus() }
    }
    val hint = stringResource(Res.string.browse_home_search)
    PageScaffold(
        topBar = {
            val title = stringResource(Res.string.sidebar_search)
            ScreenBar(title, onBack = onBack) {
                TopAppBar(
                    title = {
                        SearchField(
                            query,
                            {
                                typed = it
                                enter = null
                            },
                            hint,
                            Modifier
                                .padding(end = Spacing.m)
                                .widthIn(max = ReadableWidth)
                                .fillMaxWidth()
                                .focusRequester(focus)
                                // A soft keyboard's search key only closes it, and is no key press.
                                .onPreviewKeyEvent { event ->
                                    event.isPlainPress() && when (event.key) {
                                        Key.DirectionDown -> firstResult.requestFocus()
                                        Key.Enter, Key.NumPadEnter -> query.isNotBlank().also { if (it) enter = query }
                                        else -> false
                                    }
                                },
                            name = title,
                        )
                    },
                    navigationIcon = {
                        Tip(stringResource(Res.string.action_back)) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        SearchInBar(query, hint) { typed = it }
        Box(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
            page()
        }
    }
}

private const val POINT = "point"
private const val SITUATION = "situation"

@Composable
private fun Results(
    ui: SearchUi?,
    typed: String,
    open: String?,
    onWord: (WordHit) -> Unit,
    onPoint: (String) -> Unit,
    onSituation: (String) -> Unit,
    onOpenNote: (NoteLine) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onOpenVerb: (String) -> Unit,
    onOpenPlace: (SearchPlace) -> Unit,
    onAllWords: (String, ListPart) -> Unit,
    onAdd: (String) -> Unit,
    modifier: Modifier,
    /** What shows before anything is typed. */
    before: @Composable () -> Unit,
) {
    val french = frenchUi()
    val list = rememberLazyListState()
    // A group shows its first few until the rest are asked for.
    var whole by rememberSaveable(typed) { mutableStateOf("") }
    // A new search starts at the top of its results. Coming back from one of them keeps the place.
    var scrolledFor by rememberSaveable { mutableStateOf(typed) }
    LaunchedEffect(ui?.query) {
        val shown = ui?.query ?: return@LaunchedEffect
        if (shown != typed || shown == scrolledFor) return@LaunchedEffect
        scrolledFor = shown
        list.scrollToItem(0)
    }
    // A bar only once the search takes a moment, so a quick one doesn't flash it.
    val behind = typed.isNotBlank() && ui?.query != typed
    var showBusy by remember { mutableStateOf(false) }
    LaunchedEffect(behind) {
        showBusy = false
        if (behind) {
            delay(400)
            showBusy = true
        }
    }
    Column(modifier.fillMaxSize()) {
        if (showBusy) {
            val loading = stringResource(Res.string.browse_loading)
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = Spacing.l).semantics { contentDescription = loading })
        }
        if (typed.isBlank()) {
            val scroll = rememberScrollState()
            ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.fillMaxSize(), bottomInset = LocalTabBarClearance.current) {
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = tabPageBottom(Spacing.xl))) {
                    Text(
                        stringResource(Res.string.search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.l),
                    )
                    before()
                }
            }
            return@Column
        }
        // What was found for the letters before stays until the new results are in.
        val found = ui?.takeIf { it.query.isNotBlank() } ?: return@Column
        if (found.isEmpty) {
            if (found.query == typed) NothingFound(typed.trim(), found.near, open, onWord, onAdd)
            return@Column
        }
        OpenRowStaysInView(list, open?.let(found::rowOf))
        LazyScrollCueBox(
            state = list,
            fadeColor = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
            bottomInset = LocalTabBarClearance.current,
        ) {
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Spacing.l - PLACE_INSET, end = Spacing.l - PLACE_INSET, top = Spacing.xs, bottom = tabPageBottom(Spacing.xl)),
            ) {
                found.number?.let { number ->
                    item(key = "number") {
                        Text(
                            stringResource(Res.string.search_number, found.query.trim(), fr(number)),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = PLACE_INSET, end = PLACE_INSET, top = Spacing.s, bottom = Spacing.s),
                        )
                    }
                }
                fun part(part: ListPart, closest: List<WordHit>, all: PluralStringResource, first: Boolean) {
                    if (closest.isEmpty()) return
                    val count = found.counts.of(part)
                    val hits = closest.take(shownAtFirst(count, found.few))
                    group(part.label, first)
                    items(hits, key = { "w:${it.id ?: it.term}" }) { word ->
                        WordRow(word, part, open == word.inPane, onWord)
                    }
                    if (count > hits.size) {
                        item(key = "all-${part.name}") {
                            SeeAll(pluralStringResource(all, count, grouped(count))) { onAllWords(found.query.trim(), part) }
                        }
                    }
                }
                fun words() = part(ListPart.Words, found.words, Res.plurals.search_all_words, first = !found.expressionsFirst && !found.pointsFirst)
                fun expressions() = part(ListPart.Expressions, found.expressions, Res.plurals.search_all_expressions, first = found.expressionsFirst && !found.pointsFirst)
                val hits = found.content
                fun <T> some(all: List<T>, name: String): List<T> = if (name in whole) all else all.take(shownAtFirst(all.size, found.few))
                fun rest(size: Int, name: String) {
                    if (size > shownAtFirst(size, found.few) && name !in whole) {
                        item(key = "all-$name") { SeeAll(stringResource(Res.string.search_show_all, size)) { whole += name } }
                    }
                }
                fun points() {
                    if (hits.points.isEmpty()) return
                    group(Res.string.grammar_title, first = found.pointsFirst)
                    items(some(hits.points, "points"), key = { "p:${it.id}" }) { point ->
                        PlaceRow(Icons.Outlined.Spellcheck, point.title(french), point.line(french), { onPoint(point.id) }, open = open == "$POINT:${point.id}")
                    }
                    rest(hits.points.size, "points")
                }
                if (found.pointsFirst) points()
                if (found.expressionsFirst) {
                    expressions()
                    words()
                } else {
                    words()
                    expressions()
                }
                if (found.notes.isNotEmpty()) {
                    group(Res.string.notes_title)
                    items(some(found.notes, "notes"), key = { "n:${it.id}" }) { note ->
                        val start = remember(note.text, found.query) { NoteSearch(found.query).line(note.text) }
                        val title = note.title.ifBlank { start }
                        PlaceRow(
                            Icons.AutoMirrored.Outlined.StickyNote2,
                            if (note.french) fr(title) else title,
                            start.takeIf { it.isNotEmpty() && note.title.isNotBlank() },
                            { onOpenNote(note) },
                            french = note.french,
                            lines = 1,
                        )
                    }
                    rest(found.notes.size, "notes")
                }
                if (!found.pointsFirst) points()
                if (hits.lessons.isNotEmpty()) {
                    group(Res.string.sayit_tab_lessons)
                    items(some(hits.lessons, "lessons"), key = { "l:${it.id}" }) { lesson ->
                        val title = lesson.title(french)
                        PlaceRow(
                            Icons.Outlined.School,
                            fr(title),
                            listOfNotNull(lesson.level.name, found.points.of(lesson.id)?.let { fr(it.name(french)) }).joinToString(" · "),
                            { onOpenLink(AppLink(LinkKind.Lesson, lesson.id, title)) },
                        )
                    }
                    rest(hits.lessons.size, "lessons")
                }
                if (hits.practice.isNotEmpty() || found.verb != null) {
                    group(Res.string.sayit_tab_practice)
                    found.verb?.let { verb ->
                        item(key = "verb") {
                            PlaceRow(Icons.Outlined.Translate, stringResource(Res.string.links_conjugation_tenses, fr(verb.infinitive)), fr(verb.forms), { onOpenVerb(verb.infinitive) })
                        }
                    }
                    items(some(hits.practice, "practice"), key = { "d:${it.key}" }) { hit ->
                        when (hit) {
                            is PracticeHit.Trainer -> Place(hit.place, onOpenPlace)
                            is PracticeHit.Tense -> PlaceRow(
                                Icons.Outlined.Translate,
                                stringResource(Res.string.links_conjugation_tenses, tenseLabel(hit.tense)),
                                tenseHelp(hit.tense),
                                { hit.open(onOpenLink, onOpenPlace) },
                                lines = 4,
                            )
                            is PracticeHit.Words -> PlaceRow(
                                Icons.Outlined.JoinInner,
                                stringResource(Res.string.words_link, stringResource(hit.group.title)),
                                stringResource(hit.group.help),
                                { hit.open(onOpenLink, onOpenPlace) },
                            )
                            is PracticeHit.Contrast -> PlaceRow(
                                Icons.Outlined.HourglassEmpty,
                                stringResource(Res.string.which_tense_link, stringResource(hit.group.title)),
                                fr(hit.group.example.first),
                                { hit.open(onOpenLink, onOpenPlace) },
                            )
                            is PracticeHit.Slip -> PlaceRow(
                                Icons.Outlined.ErrorOutline,
                                hit.mistake.shownTitle(),
                                stringResource(Res.string.search_mistake_line, hit.mistake.level.name),
                                { hit.open(onOpenLink, onOpenPlace) },
                            )
                        }
                    }
                    rest(hits.practice.size, "practice")
                }
                if (hits.topics.isNotEmpty()) {
                    group(Res.string.topics_title)
                    items(some(hits.topics, "topics"), key = { "o:${it.id}" }) { topic ->
                        PlaceRow(
                            topicIcon(topic.id), fr(topic.title(french)), fr(topic.summary(french)),
                            { onOpenLink(AppLink(LinkKind.Topic, topic.id, topic.title(french))) },
                        )
                    }
                    rest(hits.topics.size, "topics")
                }
                if (hits.situations.isNotEmpty()) {
                    group(Res.string.sayit_tab_situations)
                    items(some(hits.situations, "situations"), key = { "s:${it.id}" }) { s ->
                        PlaceRow(Icons.Outlined.QuestionAnswer, fr(s.title(french)), fr(s.prompt(french)), { onSituation(s.id) }, open = open == "$SITUATION:${s.id}")
                    }
                    rest(hits.situations.size, "situations")
                }
                if (hits.texts.isNotEmpty()) {
                    group(Res.string.sayit_tab_reading)
                    items(some(hits.texts, "texts"), key = { "t:${it.id}" }) { text ->
                        PlaceRow(
                            Icons.Outlined.AutoStories,
                            fr(text.title),
                            (text.own?.let { listOf(stringResource(Res.string.own_yours), it.level?.name.orEmpty()) } ?: listOf(text.level.name, fr(text.author)))
                                .filter { it.isNotBlank() }.joinToString(" · "),
                            { onOpenLink(AppLink(LinkKind.Reading, text.id, text.title)) },
                        )
                    }
                    rest(hits.texts.size, "texts")
                }
                if (hits.places.isNotEmpty()) {
                    group(Res.string.search_pages)
                    items(hits.places, key = { "g:$it" }) { Place(it, onOpenPlace) }
                }
            }
        }
    }
}

private val PracticeHit.key: String
    get() = when (this) {
        is PracticeHit.Trainer -> place.name
        is PracticeHit.Tense -> tense.name
        is PracticeHit.Words -> group.id
        is PracticeHit.Contrast -> "tense ${group.id}"
        is PracticeHit.Slip -> mistake.id
    }

private fun PracticeHit.open(onOpenLink: (AppLink) -> Unit, onOpenPlace: (SearchPlace) -> Unit) = when (this) {
    is PracticeHit.Trainer -> onOpenPlace(place)
    is PracticeHit.Tense -> onOpenLink(AppLink(LinkKind.Conjugation, Practice.tenseKey(listOf(tense)), ""))
    is PracticeHit.Words -> onOpenLink(AppLink(LinkKind.SmallWords, group.id, ""))
    is PracticeHit.Contrast -> onOpenLink(AppLink(LinkKind.WhichTense, group.id, ""))
    is PracticeHit.Slip -> onOpenLink(AppLink(LinkKind.Mistake, mistake.id, mistake.title))
}

private fun LazyListScope.group(title: StringResource, first: Boolean = false) {
    item(key = "h:${title.key}") {
        GroupHeading(stringResource(title), Modifier.padding(start = PLACE_INSET, end = PLACE_INSET, top = if (first) Spacing.s else Spacing.l, bottom = Spacing.xs))
    }
}

@Composable
private fun Place(place: SearchPlace, onOpen: (SearchPlace) -> Unit) {
    val look = place.look
    PlaceRow(look.icon, stringResource(look.title), look.line?.let { stringResource(it) }, { onOpen(place) })
}

@Composable
private fun WordRow(word: WordHit, part: ListPart, open: Boolean, onWord: (WordHit) -> Unit) {
    val menu = {
        word.id?.let { id ->
            val card = word.row?.menuState()
            WordMenuState(id, word.term, canAdd = card?.canAdd == true, flag = card?.flag)
        }
    }
    WordMenu(menu, onOpen = { onWord(word) }) {
        PlaceRow(
            part.icon,
            fr(word.term),
            listOfNotNull(word.of?.let { fr(it) }, word.gender?.let { genderLabel(it) }, word.region?.let { regionLabel(it) }, en(word.meaning)).joinToString(" · "),
            { onWord(word) },
            french = true,
            open = open,
            lines = 1,
        )
    }
}

@Composable
private fun SeeAll(text: String, onClick: () -> Unit) {
    TextButton(onClick, contentPadding = PaddingValues(horizontal = PLACE_INSET), modifier = Modifier.heightIn(min = 48.dp)) { Text(text) }
}

@Composable
private fun NothingFound(query: String, near: List<WordHit>, open: String?, onWord: (WordHit) -> Unit, onAdd: (String) -> Unit) {
    val scroll = rememberScrollState()
    ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.fillMaxSize(), bottomInset = LocalTabBarClearance.current) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = tabPageBottom(0.dp)).padding(horizontal = Spacing.l, vertical = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Text(
                stringResource(Res.string.search_none, query),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
            )
            if (near.isEmpty()) {
                Text(stringResource(Res.string.search_none_help), style = MaterialTheme.typography.bodyLarge)
            } else {
                Column(Modifier.bleed(PLACE_INSET)) {
                    GroupHeading(stringResource(Res.string.search_near), Modifier.padding(start = PLACE_INSET, end = PLACE_INSET, bottom = Spacing.xs))
                    near.forEach { WordRow(it, ListPart.Words, open == it.inPane, onWord) }
                }
            }
            FilledTonalButton(onClick = { onAdd(query) }, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Spacing.s))
                Text(stringResource(Res.string.search_add_own), textAlign = TextAlign.Center)
            }
        }
    }
}
