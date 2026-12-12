/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui.browse

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.LookupMatches
import app.ouilearn.core.text.MarkWord
import app.ouilearn.core.text.WordMarker
import app.ouilearn.data.db.EntryRow
import app.ouilearn.ui.components.GenderTag
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.WordSheetHost
import app.ouilearn.ui.components.WordTools
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.regionLabel
import app.ouilearn.ui.components.typeLabel
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animSpring
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

enum class Status { New, Learning, Known, Shaky, Mastered, Ignored }

fun EntryRow.status(): Status = when (flagRank) {
    3 -> Status.Ignored
    2 -> Status.Mastered
    1 -> Status.Shaky
    else -> when {
        learningCards > 0 -> Status.Learning
        newCards == totalCards -> Status.New
        else -> Status.Known
    }
}

enum class BrowseSort { Alphabetical, Level, Status }

data class BrowseFilter(
    val query: String = "",
    val status: Status? = null,
    val level: Level? = null,
    val type: EntryType? = null,
    val region: Region? = null,
    val customOnly: Boolean = false,
    val includeGrammar: Boolean = true,
    val includeVerbForms: Boolean = false,
    val sort: BrowseSort = BrowseSort.Alphabetical,
) {
    val hidesReferenceWords: Boolean
        get() = status != null || type != null || region != null || customOnly

    val activeCount: Int
        get() = listOf(status != null, level != null, type != null, region != null, customOnly, !includeGrammar, includeVerbForms).count { it }

    val canReset: Boolean
        get() = activeCount > 0 || sort != BrowseSort.Alphabetical
}

typealias BrowseSearch = app.ouilearn.core.text.BrowseSearch

data class BrowseRow(
    val row: EntryRow,
    /** The conjugated or inflected form that matched this entry, when different from its headword. */
    val matchedForm: String? = null,
)

sealed interface BrowseItem {
    val key: String
    val sortKey: String
    val displayTerm: String
    val levelOrdinal: Int

    data class Entry(val browseRow: BrowseRow) : BrowseItem {
        override val key: String get() = browseRow.row.id
        override val sortKey: String get() = AnswerChecker.normalize(browseRow.row.term, accents = false)
        override val displayTerm: String get() = browseRow.row.term
        override val levelOrdinal: Int get() = Level.entries.indexOfFirst { it.name == browseRow.row.level }.let { if (it < 0) Int.MAX_VALUE else it }
    }

    data class Grammar(val word: MarkWord) : BrowseItem {
        override val key: String get() = word.id
        override val sortKey: String get() = AnswerChecker.normalize(word.term, accents = false)
        override val displayTerm: String get() = word.term
        override val levelOrdinal: Int get() = word.level.ordinal
    }

    data class VerbForm(
        val form: String,
        val row: EntryRow,
    ) : BrowseItem {
        val infinitive: String get() = row.term
        val gloss: String get() = row.gloss
        val entryId: String get() = row.id
        val level: String get() = row.level
        override val key: String get() = "vf:$form:${row.id}"
        override val sortKey: String get() = AnswerChecker.normalize(form, accents = false)
        override val displayTerm: String get() = form
        override val levelOrdinal: Int get() = Level.entries.indexOfFirst { it.name == row.level }.let { if (it < 0) Int.MAX_VALUE else it }
    }
}

data class BrowseResults(
    val items: List<BrowseItem>,
    val count: Int,
)

class BrowseViewModel(container: AppContainer, initialQuery: String = "") : ViewModel() {
    val filter = MutableStateFlow(BrowseFilter(query = initialQuery))

    private val allRows = container.database.entries().observeRows()

    val hasCustom: StateFlow<Boolean> = allRows
        .map { rows -> rows.any { it.custom } }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    // Shown as the card shows them: a learner in Québec sees « gaz », not « essence ».
    private val regionalTerms = container.settings.settings
        .map { it.region }
        .distinctUntilChanged()
        .map { region ->
            container.deckReady.first { it }
            container.deck.regionalTerms(region)
        }

    private val wordMarker = flow {
        container.deckReady.first { it }
        emit(container.deck.wordMarker())
    }

    /** Conjugated verb forms across all levels and simple tenses, built off the main thread when needed. */
    private val allVerbForms: StateFlow<List<BrowseItem.VerbForm>> = allRows
        .map { rows ->
            val simpleTenses = listOf(
                app.ouilearn.core.text.VerbTense.Present,
                app.ouilearn.core.text.VerbTense.Imparfait,
                app.ouilearn.core.text.VerbTense.FuturSimple,
                app.ouilearn.core.text.VerbTense.PasseSimple,
                app.ouilearn.core.text.VerbTense.Conditionnel,
                app.ouilearn.core.text.VerbTense.Subjonctif,
                app.ouilearn.core.text.VerbTense.Imperatif,
            )
            val seen = HashSet<String>()
            val out = ArrayList<BrowseItem.VerbForm>()
            for (row in rows) {
                if (row.type != EntryType.Word.name || row.gender != null) continue
                val conj = app.ouilearn.core.text.FrenchConjugator.conjugate(row.term, "verbe") ?: continue
                fun addForm(raw: String) {
                    val f = raw.trim()
                    if (f.isEmpty() || ' ' in f || f.equals(row.term, ignoreCase = true)) return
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
            out
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val results: StateFlow<BrowseResults?> = combine(allRows, filter, regionalTerms, wordMarker, allVerbForms) { rows, f, terms, marker, verbForms ->
        val search = BrowseSearch(f.query)
        val lookup = if (!search.isEmpty) marker.lookup(f.query) else LookupMatches()
        val formRank = HashMap<String, Pair<Int, String?>>(lookup.entries.size)
        lookup.entries.forEachIndexed { idx, w -> formRank[w.id] = idx to w.surface }

        fun matchesFilters(row: EntryRow): Boolean =
            (!f.customOnly || row.custom) &&
                (f.status == null || row.status() == f.status) &&
                (f.level == null || row.level == f.level.name) &&
                (f.type == null || row.type == f.type.name) &&
                (f.region == null || row.region == f.region.name)

        // Profanity and the like are listed only for someone searching for them, or once started.
        fun listed(row: EntryRow) = !row.unlisted || !search.isEmpty || row.newCards < row.totalCards || row.flagRank > 0

        val found = rows.filter { row ->
            (search.matches(row.searchText) || row.id in formRank) && matchesFilters(row) && listed(row)
        }.map { row -> terms[row.id]?.let { row.copy(term = it) } ?: row }

        // Best search matches first (conjugated/inflected form matches by frequency, then exact text matches);
        // when not searching, apply the learner's chosen sort order.
        val sorted = when {
            !search.isEmpty -> found.sortedWith(
                compareBy<EntryRow>(
                    { row ->
                        val formIdx = formRank[row.id]?.first
                        val textRank = if (search.matches(row.searchText)) search.rank(row.searchText) else Int.MAX_VALUE
                        when {
                            formIdx != null -> 0
                            textRank == 0 -> 1
                            textRank == 1 -> 2
                            else -> 3 + textRank
                        }
                    },
                    { row -> formRank[row.id]?.first ?: Int.MAX_VALUE },
                    { row -> if (search.matches(row.searchText)) search.rank(row.searchText) else Int.MAX_VALUE },
                ),
            )
            f.sort == BrowseSort.Alphabetical -> found.sortedBy { AnswerChecker.normalize(it.term, accents = false) }
            f.sort == BrowseSort.Status -> found.sortedBy { it.status().ordinal }
            else -> found
        }

        val entryItems = sorted.map { row ->
            val surface = formRank[row.id]?.second
            val showForm = surface != null &&
                AnswerChecker.normalize(surface, accents = false) != AnswerChecker.normalize(row.term, accents = false)
            BrowseItem.Entry(BrowseRow(row, if (showForm) surface else null))
        }

        val deckTerms = rememberDeckTerms(rows)
        val grammarItems = when {
            f.hidesReferenceWords -> emptyList()
            !search.isEmpty -> {
                if (lookup.grammar.isNotEmpty() && (entryItems.isEmpty() || lookup.singleWord || f.includeGrammar)) {
                    lookup.grammar
                } else if (f.includeGrammar) {
                    marker.allGrammarWords().filter { g ->
                        search.matches("${g.term} ${g.gloss} ${g.note.orEmpty()}")
                    }
                } else {
                    emptyList()
                }
            }
            f.includeGrammar -> marker.allGrammarWords()
            else -> emptyList()
        }.filter { g ->
            (f.level == null || g.level == f.level) &&
                g.term.lowercase().replace('’', '\'') !in deckTerms
        }.map { BrowseItem.Grammar(it) }

        val verbFormItems = if (f.includeVerbForms) {
            verbForms.filter { vf ->
                matchesFilters(vf.row) && listed(vf.row) && (search.isEmpty || search.matches("${vf.form} ${vf.infinitive} ${vf.gloss}"))
            }
        } else {
            emptyList()
        }

        val combined: List<BrowseItem> = when {
            !search.isEmpty -> {
                if (lookup.singleWord && lookup.grammar.isNotEmpty()) {
                    grammarItems + entryItems + verbFormItems
                } else {
                    entryItems + grammarItems + verbFormItems
                }
            }
            f.sort == BrowseSort.Alphabetical -> (entryItems + grammarItems + verbFormItems).sortedWith(
                compareBy<BrowseItem>({ it.sortKey }, { it.displayTerm.lowercase() }),
            )
            f.sort == BrowseSort.Level -> (entryItems + grammarItems + verbFormItems).sortedWith(
                compareBy<BrowseItem>({ it.levelOrdinal }, { it.sortKey }, { it.displayTerm.lowercase() }),
            )
            else -> entryItems + verbFormItems + grammarItems
        }

        BrowseResults(combined, combined.size)
    }
        // Thousands of rows are filtered on every keystroke: keep that off the main thread.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Terms of the hand-written and own cards. A grammar word with one of these spellings is the same
     * word as the card (« puisque », « afin de »), so it isn't listed twice. A frequency or topic card
     * that shares a spelling is another word (« car », a coach, is not « car », because), and the
     * grammar word stays.
     */
    private fun rememberDeckTerms(rows: List<EntryRow>): Set<String> =
        rows.filter { !it.id.startsWith(FREQUENCY_PREFIX) && !it.id.startsWith(TOPIC_PREFIX) }
            .mapTo(HashSet()) {
                it.term.lowercase().replace('’', '\'').substringBefore(" +").substringBefore(" (").trim()
            }

    /** The sheet a grammar word opens when tapped, the same as in a lesson or a story. */
    val words = WordTools(container, viewModelScope)

    private companion object {
        const val FREQUENCY_PREFIX = "lx-"
        const val TOPIC_PREFIX = "tp-"
    }

    fun query(q: String) = filter.update { it.copy(query = q) }
    fun status(s: Status?) = filter.update { it.copy(status = if (it.status == s) null else s) }
    fun level(l: Level?) = filter.update { it.copy(level = if (it.level == l) null else l) }
    fun type(t: EntryType?) = filter.update { it.copy(type = if (it.type == t) null else t) }
    fun region(r: Region?) = filter.update { it.copy(region = if (it.region == r) null else r) }
    fun toggleCustom() = filter.update { it.copy(customOnly = !it.customOnly) }
    fun toggleGrammar() = filter.update { it.copy(includeGrammar = !it.includeGrammar) }
    fun toggleVerbForms() = filter.update { it.copy(includeVerbForms = !it.includeVerbForms) }
    fun sort(s: BrowseSort) = filter.update { it.copy(sort = s) }
    fun clearFilters() = filter.update {
        it.copy(
            status = null,
            level = null,
            type = null,
            region = null,
            customOnly = false,
            includeGrammar = true,
            includeVerbForms = false,
            sort = BrowseSort.Alphabetical,
        )
    }
}

/**
 * The Browse tab, or with [lookUp] set, the same list opened on its own to look up a word selected
 * or shared in another app (or from the launcher shortcut, with an empty [lookUp]). Back then
 * returns to where the learner came from.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowseScreen(
    onOpen: (String) -> Unit,
    onAdd: (String?) -> Unit,
    lookUp: String? = null,
    onBack: () -> Unit = {},
) {
    val vm = appViewModel { BrowseViewModel(it, lookUp.orEmpty()) }
    val results by vm.results.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    val hasCustom by vm.hasCustom.collectAsStateWithLifecycle()
    val wordSheet by vm.words.sheet.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val animate = LocalAnimations.current
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showSort by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (lookUp == null) R.string.nav_browse else R.string.lookup_title)) },
                navigationIcon = {
                    if (lookUp != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onAdd(null) }) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.action_add_card))
            }
        },
    ) { padding ->
        // The keyboard is up while searching (straight away from the Look up shortcut): keep the
        // end of the list above it, less the space the bars below already take.
        Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
            OutlinedTextField(
                value = filter.query,
                onValueChange = vm::query,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp).focusRequester(focus),
                singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.query.isNotEmpty()) {
                        IconButton(onClick = { vm.query("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.settings_search_clear))
                        }
                    }
                },
                placeholder = { Text(stringResource(R.string.browse_search)) },
            )
            // Opened from the launcher shortcut: the keyboard comes up ready to type once.
            if (lookUp == "") {
                var requestedFocus by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    if (!requestedFocus) {
                        requestedFocus = true
                        try {
                            focus.requestFocus()
                        } catch (_: IllegalStateException) {
                            // Not laid out yet: the learner can tap the field.
                        }
                    }
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Box {
                        FilterChip(
                            selected = false,
                            onClick = { showSort = true },
                            label = { Text(sortLabel(filter.sort)) },
                            leadingIcon = {
                                Icon(
                                    Icons.AutoMirrored.Outlined.Sort,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                        DropdownMenu(expanded = showSort, onDismissRequest = { showSort = false }) {
                            BrowseSort.entries.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(sortLabel(s)) },
                                    onClick = {
                                        vm.sort(s)
                                        showSort = false
                                    },
                                )
                            }
                        }
                    }
                }
                item {
                    val count = filter.activeCount
                    FilterChip(
                        selected = count > 0,
                        onClick = { showFilters = true },
                        label = {
                            Text(
                                if (count > 0) stringResource(R.string.browse_filters_count, count)
                                else stringResource(R.string.browse_filters),
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.FilterList,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
                if (filter.canReset) {
                    item {
                        TextButton(onClick = vm::clearFilters) {
                            Text(stringResource(R.string.browse_clear_filters))
                        }
                    }
                }
                if (filter.includeVerbForms) {
                    item {
                        FilterChip(
                            selected = true,
                            onClick = vm::toggleVerbForms,
                            label = { Text(stringResource(R.string.browse_include_verb_forms_chip)) },
                            trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
                if (filter.customOnly) {
                    item {
                        FilterChip(
                            selected = true,
                            onClick = vm::toggleCustom,
                            label = { Text(stringResource(R.string.browse_my_cards)) },
                            trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
                filter.status?.let { s ->
                    item {
                        FilterChip(
                            selected = true,
                            onClick = { vm.status(null) },
                            label = { Text(statusLabel(s)) },
                            trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
                filter.level?.let { l ->
                    item {
                        FilterChip(
                            selected = true,
                            onClick = { vm.level(null) },
                            label = { Text(l.name) },
                            trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
                filter.type?.let { t ->
                    item {
                        FilterChip(
                            selected = true,
                            onClick = { vm.type(null) },
                            label = { Text(typeLabel(t)) },
                            trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
                filter.region?.let { r ->
                    item {
                        FilterChip(
                            selected = true,
                            onClick = { vm.region(null) },
                            label = { Text(regionLabel(r)) },
                            trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
            }
            val items = results?.items
            if (items != null && items.isNotEmpty()) {
                Text(
                    pluralStringResource(R.plurals.browse_result_count, items.size, items.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            if (items != null && items.isEmpty()) {
                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.browse_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val query = filter.query.trim()
                    if (filter.activeCount > 0) {
                        OutlinedButton(onClick = vm::clearFilters) {
                            Text(stringResource(R.string.browse_clear_filters))
                        }
                    } else if (query.isNotEmpty()) {
                        // Nothing in the decks: offer to make it a card of the learner's own, already filled in.
                        OutlinedButton(onClick = { onAdd(query) }) {
                            Text(stringResource(R.string.browse_add_own, query), textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            // Rows slide into place as the search narrows, at the learner's animation speed.
            val fade = animSpring<Float>(stiffness = Spring.StiffnessMediumLow)
            val move = animSpring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            app.ouilearn.ui.components.LazyScrollCueBox(
                state = listState,
                fadeColor = MaterialTheme.colorScheme.background,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(items.orEmpty(), key = { it.key }) { item ->
                        when (item) {
                            is BrowseItem.Grammar -> {
                                val g = item.word
                                Column(if (animate) Modifier.animateItem(fadeInSpec = fade, placementSpec = move, fadeOutSpec = fade) else Modifier) {
                                    ListItem(
                                        headlineContent = {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(fr(g.term), modifier = Modifier.weight(1f, fill = false))
                                                Tag(
                                                    stringResource(R.string.browse_grammar_word),
                                                    MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        },
                                        supportingContent = {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(g.gloss, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                g.note?.let {
                                                    Text(
                                                        it,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        },
                                        trailingContent = {
                                            Text(g.level.name, style = MaterialTheme.typography.labelMedium)
                                        },
                                        modifier = Modifier.clickable { vm.words.open(g) },
                                    )
                                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                }
                            }
                            is BrowseItem.VerbForm -> {
                                Column(if (animate) Modifier.animateItem(fadeInSpec = fade, placementSpec = move, fadeOutSpec = fade) else Modifier) {
                                    ListItem(
                                        headlineContent = {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(fr(item.form), modifier = Modifier.weight(1f, fill = false))
                                                Tag(
                                                    stringResource(R.string.browse_verb_form),
                                                    MaterialTheme.colorScheme.surfaceContainerHighest,
                                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        },
                                        supportingContent = {
                                            Text(
                                                stringResource(R.string.browse_verb_form_of, fr(item.infinitive), item.gloss),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        },
                                        trailingContent = {
                                            Text(item.level, style = MaterialTheme.typography.labelMedium)
                                        },
                                        modifier = Modifier.clickable { onOpen(item.entryId) },
                                    )
                                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                }
                            }
                            is BrowseItem.Entry -> {
                                val browseRow = item.browseRow
                                val row = browseRow.row
                                Column(if (animate) Modifier.animateItem(fadeInSpec = fade, placementSpec = move, fadeOutSpec = fade) else Modifier) {
                                    ListItem(
                                        headlineContent = {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(fr(row.term), modifier = Modifier.weight(1f, fill = false))
                                                row.gender?.let { g -> Gender.entries.firstOrNull { it.name == g }?.let { GenderTag(it) } }
                                            }
                                        },
                                        supportingContent = {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(row.gloss, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                browseRow.matchedForm?.let { form ->
                                                    Text(
                                                        stringResource(R.string.browse_matched_form, form),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            }
                                        },
                                        trailingContent = {
                                            Column(
                                                horizontalAlignment = Alignment.End,
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(row.level, style = MaterialTheme.typography.labelMedium)
                                                val s = row.status()
                                                if (s != Status.New) {
                                                    Tag(
                                                        statusLabel(s),
                                                        MaterialTheme.colorScheme.surfaceContainerHighest,
                                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier.clickable { onOpen(row.id) },
                                    )
                                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    WordSheetHost(vm.words, wordSheet, onOpenEntry = onOpen, onMakeOwn = { term -> onAdd(term) })

    if (showFilters) {
        BrowseFilterSheet(
            filter = filter,
            hasCustom = hasCustom,
            onStatus = vm::status,
            onLevel = vm::level,
            onType = vm::type,
            onRegion = vm::region,
            onToggleCustom = vm::toggleCustom,
            onToggleGrammar = vm::toggleGrammar,
            onToggleVerbForms = vm::toggleVerbForms,
            onClear = vm::clearFilters,
            onDismiss = { showFilters = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BrowseFilterSheet(
    filter: BrowseFilter,
    hasCustom: Boolean,
    onStatus: (Status?) -> Unit,
    onLevel: (Level?) -> Unit,
    onType: (EntryType?) -> Unit,
    onRegion: (Region?) -> Unit,
    onToggleCustom: () -> Unit,
    onToggleGrammar: () -> Unit,
    onToggleVerbForms: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.browse_filters), style = MaterialTheme.typography.titleLarge)
                if (filter.activeCount > 0) {
                    TextButton(onClick = onClear) {
                        Text(stringResource(R.string.browse_clear_filters))
                    }
                }
            }

            FilterSection(stringResource(R.string.browse_filter_status)) {
                Status.entries.forEach { s ->
                    FilterChip(
                        selected = filter.status == s,
                        onClick = { onStatus(s) },
                        label = { Text(statusLabel(s)) },
                    )
                }
                if (hasCustom || filter.customOnly) {
                    FilterChip(
                        selected = filter.customOnly,
                        onClick = onToggleCustom,
                        label = { Text(stringResource(R.string.browse_my_cards)) },
                    )
                }
            }

            FilterSection(stringResource(R.string.browse_filter_level)) {
                Level.entries.forEach { l ->
                    FilterChip(
                        selected = filter.level == l,
                        onClick = { onLevel(l) },
                        label = { Text(l.name) },
                    )
                }
            }

            FilterSection(stringResource(R.string.browse_filter_type)) {
                EntryType.entries.forEach { t ->
                    FilterChip(
                        selected = filter.type == t,
                        onClick = { onType(t) },
                        label = { Text(typeLabel(t)) },
                    )
                }
            }

            FilterSection(stringResource(R.string.browse_filter_region)) {
                listOf(Region.France, Region.Quebec).forEach { r ->
                    FilterChip(
                        selected = filter.region == r,
                        onClick = { onRegion(r) },
                        label = { Text(regionLabel(r)) },
                    )
                }
            }

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.browse_also_include),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.browse_also_include_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IncludeToggleRow(
                    title = stringResource(R.string.browse_include_grammar),
                    summary = stringResource(R.string.browse_include_grammar_help),
                    checked = filter.includeGrammar,
                    onToggle = onToggleGrammar,
                )
                IncludeToggleRow(
                    title = stringResource(R.string.browse_include_verb_forms),
                    summary = stringResource(R.string.browse_include_verb_forms_help),
                    checked = filter.includeVerbForms,
                    onToggle = onToggleVerbForms,
                )
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun IncludeToggleRow(title: String, summary: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() })
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun sortLabel(sort: BrowseSort) = stringResource(
    when (sort) {
        BrowseSort.Level -> R.string.browse_sort_level
        BrowseSort.Alphabetical -> R.string.browse_sort_az
        BrowseSort.Status -> R.string.browse_sort_status
    },
)

@Composable
fun statusLabel(status: Status) = stringResource(
    when (status) {
        Status.New -> R.string.status_new
        Status.Learning -> R.string.status_learning
        Status.Known -> R.string.status_known
        Status.Shaky -> R.string.status_shaky
        Status.Mastered -> R.string.status_mastered
        Status.Ignored -> R.string.status_ignored
    },
)
