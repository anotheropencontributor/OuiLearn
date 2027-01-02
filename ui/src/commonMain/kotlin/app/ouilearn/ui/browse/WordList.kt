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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.ui.WordPane
import app.ouilearn.ui.components.AddCardButton
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.ListPane
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.NothingOpen
import app.ouilearn.ui.components.OpenRowStaysInView
import app.ouilearn.ui.components.PagePane
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.SearchField
import app.ouilearn.ui.components.SearchInBar
import app.ouilearn.ui.components.WordSheetHost
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.listWidth
import app.ouilearn.ui.components.moving
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.rememberListFold
import app.ouilearn.ui.components.rememberRowMotion
import app.ouilearn.ui.components.rememberPanes
import app.ouilearn.ui.components.slidIn
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.grammarInPane
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.browse_add_own
import app.ouilearn.ui.res.browse_all_words
import app.ouilearn.ui.res.browse_clear_filters
import app.ouilearn.ui.res.browse_empty
import app.ouilearn.ui.res.browse_loading
import app.ouilearn.ui.res.browse_pick_word
import app.ouilearn.ui.res.browse_result_count
import app.ouilearn.ui.res.browse_search
import app.ouilearn.ui.res.links_lessons
import app.ouilearn.ui.res.lookup_title
import app.ouilearn.ui.res.search_near
import app.ouilearn.ui.res.today_practise
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.wordInPane
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** A window lower than this, at the usual text size, has no room for the search, the choices, and a few words at once. */
private val SHORT_LIST = 480.dp

/** With more filters than these in use, their chips take several lines, and they scroll away with the words. */
private const val MOST_FIXED = 3

/**
 * The word list, opened from Browse with [start] as its search and filters, and with [byLevel] a row
 * of levels to change between. With [lookUp] set, it looks up a word selected or shared in another
 * app (or from the launcher shortcut, with an empty [lookUp]). Back returns to where the learner came from.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WordListScreen(
    onOpen: (String) -> Unit,
    onAdd: (String?) -> Unit,
    onOpenGrammar: ((String) -> Unit)? = null,
    onPractise: (PhraseKind, PhraseFamily?) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    start: BrowseFilter = BrowseFilter(),
    byLevel: Boolean = false,
    lookUp: String? = null,
    onBack: () -> Unit,
    wordPane: WordPane? = null,
) {
    val vm = appViewModel { BrowseViewModel(it.deck, it.deckReady, it.settings, it.speaker, it.study, if (lookUp != null) BrowseFilter(query = lookUp) else start) }
    val loaded = vm.results.collectAsStateWithLifecycle()
    // Reading every word takes longer than the page takes to slide in, and the first rows would stop it on the way.
    // Nothing here may read [loaded] or [busy] until then either, or the page is composed again as the words come.
    val slidIn = slidIn()
    val made = if (slidIn) loaded.value else null
    val busy = vm.busy.collectAsStateWithLifecycle()
    // Shown only when the list takes a moment, so a quick search doesn't flash a bar.
    var showBusy by remember { mutableStateOf(false) }
    val filter by vm.filter.collectAsStateWithLifecycle()
    val lessons by vm.lessons.collectAsStateWithLifecycle()
    val hasCustom by vm.hasCustom.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val wordSheet by vm.words.sheet.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val loadingLabel = stringResource(Res.string.browse_loading)
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showSort by rememberSaveable { mutableStateOf(false) }

    // With room beside the list, a word opens there and the list stays in view.
    // The word shown beside the list, by its name there, and the row it was opened from: a verb form and its verb are
    // two rows for the same word.
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedRow by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val fold = rememberListFold()
    BoxWithConstraints(Modifier.fillMaxSize().then(fold?.modifier ?: Modifier)) {
        val listWidth = listWidth(maxWidth, fold)
        val twoPane = wordPane != null && listWidth != null
        val short = maxHeight / LocalDensity.current.fontScale < SHORT_LIST || filter.activeCount > MOST_FIXED
        val lists = rememberTurns(made, atOnce = short)
        val results = lists.shown
        val listState = lists.state
        // Once shown, it stays until the list is on the page: gone while the first rows are built, it would leave the page empty.
        val listed by rememberUpdatedState(results)
        val arriving = remember { derivedStateOf { loaded.value.let { it != null && it !== listed } } }
        LaunchedEffect(Unit) {
            snapshotFlow { busy.value to arriving.value }.collectLatest { (busy, arriving) ->
                if (busy) {
                    kotlinx.coroutines.delay(250)
                    showBusy = true
                } else if (!arriving) {
                    showBusy = false
                }
            }
        }
        // Moving thousands of rows at once costs more than it shows: long lists change without the slide.
        val animate = LocalAnimations.current && results.slides
        // What only the expressions have above them comes and goes with them. A moment sooner, it would move the rows that are about to go.
        val chosen = if (results == null || results.filter.part == filter.part) filter else results.filter
        val pick: (BrowseItem, String) -> Unit = { item, name ->
            wordPane?.lookUp(name)
            selected = name
            selectedRow = item.key
        }
        val openEntry: (BrowseItem, String) -> Unit = { item, id -> if (twoPane) pick(item, wordInPane(id)) else onOpen(id) }
        val openGrammar: (BrowseItem.Grammar) -> Unit = { item ->
            val word = item.word
            when {
                twoPane -> pick(item, grammarInPane(word.term))
                onOpenGrammar != null -> onOpenGrammar(word.term)
                else -> vm.words.open(word.copy(surface = null))
            }
        }
        val panes = rememberPanes(twoPane)
        val keys = LocalPageKeys.current
        // The row with the keyboard focus, if one has it.
        val focused = remember { mutableStateOf<String?>(null) }
        var stepping by remember { mutableStateOf<Job?>(null) }
        // Up and down move through the words. The word beside the list follows, and so does the focus,
        // unless it is in the search field or in the word's page.
        fun step(by: Int): Boolean {
            // On a filter above the words, or among the tabs, the arrows go from there.
            if (focused.value == null && keys != null && !keys.idle && keys.writing == 0 && !panes.inPage) return false
            val rows = results?.items.orEmpty().withIndex().map { (i, item) ->
                when (item) {
                    is BrowseItem.Entry -> IndexedValue(i, item to wordInPane(item.browseRow.row.id))
                    is BrowseItem.VerbForm -> IndexedValue(i, item to wordInPane(item.entryId))
                    is BrowseItem.Grammar -> IndexedValue(i, item to grammarInPane(item.word.term))
                }
            }
            if (rows.isEmpty()) return false
            val from = focused.value?.takeIf { stepping?.isActive != true } ?: selectedRow
            val at = rows.indexOfFirst { it.value.first.key == from }
            if (focused.value != null && at + by < 0) return false
            val follow = focused.value != null || keys?.idle == true
            val next = if (at < 0) 0 else (at + by).coerceIn(0, rows.lastIndex)
            val (row, picked) = rows[next]
            // From the word's page, the way back is now to this row.
            if (panes.lastInPage) panes.row.forget()
            // Passing a word on the way isn't looking it up.
            wordPane?.restart()
            selected = picked.second
            selectedRow = picked.first.key
            // What stands above the words in their list has places of its own.
            val index = row + (listState.layoutInfo.totalItemsCount - rows.size).coerceAtLeast(0)
            val visible = listState.layoutInfo.visibleItemsInfo
            val inView = visible.any { it.index == index && it.offset >= 0 && it.offset + it.size <= listState.layoutInfo.viewportEndOffset }
            stepping?.cancel()
            stepping = scope.launch {
                val to = (index - 2).coerceAtLeast(0)
                if (!inView) { if (animate) listState.animateScrollToItem(to) else listState.scrollToItem(to) }
                if (!follow) return@launch
                withFrameNanos {}
                val _ = panes.openRow.takeFocus()
            }
            return true
        }
        val arrowKey: (KeyEvent) -> Boolean = { event ->
            twoPane && event.isPlainPress() && when (event.key) {
                Key.DirectionDown -> step(1)
                Key.DirectionUp -> step(-1)
                else -> false
            }
        }
        KeyHandler(enabled = twoPane, onKey = arrowKey)
        Row(Modifier.fillMaxSize()) {
            ListPane(
                panes,
                twoPane,
                if (twoPane) Modifier.width(listWidth).fillMaxHeight().onPreviewKeyEvent(arrowKey) else Modifier.fillMaxSize(),
            ) {
                PageScaffold(
                    topBar = {
                        val title = stringResource(if (lookUp == null) Res.string.browse_all_words else Res.string.lookup_title)
                        BackBar(title, onBack) { AddCardButton { onAdd(null) } }
                    },
                ) { padding ->
                    // The keyboard is up while searching (straight away from the Look up shortcut): keep the
                    // end of the list above it, less the space the bars below already take.
                    Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
                        // iOS puts the search field in its navigation bar.
                        if (!SearchInBar(filter.query, stringResource(Res.string.browse_search), vm::query)) {
                            SearchField(
                                filter.query,
                                vm::query,
                                stringResource(Res.string.browse_search),
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp).focusRequester(focus),
                            )
                        }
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
                        // When all of the cards were searched and none matches, there are no parts to choose between and nothing to sort.
                        // The filters stay, since they can add verb forms: « -erions » is in no card and in thousands of forms.
                        val nothing = chosen.searching && chosen.part == ListPart.All && !chosen.leavesOut && settings?.strictAccentsSearch != true && results?.items?.isEmpty() == true
                        // On a phone held sideways, with very large text, or with many filters, the choices scroll away with the words, which would have no room left.
                        val choices: @Composable () -> Unit = {
                            ListChoices(
                                filter, chosen, vm,
                                byLevel = byLevel,
                                counts = made?.counts,
                                families = results?.takeIf { it.filter.part == chosen.part && it.filter.kind == chosen.kind }?.families,
                                strictAccents = settings?.strictAccentsSearch == true,
                                nothing = nothing,
                                sorting = showSort,
                                onSorting = { showSort = it },
                                onFilters = { showFilters = true },
                            )
                        }
                        if (!short) choices()
                        // Rows slide into place as a filter or the order changes. While something is typed the list
                        // changes with each letter, and rows still on their way from the last one couldn't be read.
                        val rowMotion = rememberRowMotion().takeIf { animate && filter.query.isEmpty() && results?.filter?.query.isNullOrEmpty() }
                        app.ouilearn.ui.components.ScrollToTopOnReselect(listState)
                        OpenRowStaysInView(listState, selectedRow.takeIf { twoPane })
                        // A new search, filter or order starts at the top of its list, once that list is shown.
                        val scrolledFor = remember { arrayOf(filter) }
                        // Asked for before the list is laid out: it would keep to the row it was at first, and build the rows there for nothing.
                        remember(results) {
                            val madeFor = results?.filter
                            if (madeFor != null && madeFor != scrolledFor[0]) {
                                scrolledFor[0] = madeFor
                                listState.requestScrollToItem(0)
                            }
                        }
                        app.ouilearn.ui.components.LazyScrollCueBox(
                            state = listState,
                            fadeColor = MaterialTheme.colorScheme.background,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            bottomInset = LocalTabBarClearance.current,
                        ) {
                            val look = RowLook(
                                // French words in the card font, as on their pages.
                                french = ExampleStyle.copy(fontFamily = LocalCardFont.current),
                                // Text only a little larger keeps the rows one height, as at the usual size.
                                meaningLines = if (readingScale() >= 1.5f) 3 else 1,
                                focused = focused,
                                openRow = panes.openRow,
                            )
                            for (turn in lists.turns) {
                                key(turn.place) {
                                    val list = turn.list
                                    val items = list?.items
                                    val motion = rowMotion.takeIf { turn.shown }
                                    // Those of the family listed before stay with it until its words go.
                                    val ownLessons = remember { arrayOf(emptyList<Lesson>()) }
                                    if (list == null || list.filter.family == filter.family) ownLessons[0] = lessons
                                    // Read here, or lessons that arrive after their list wouldn't be put into it.
                                    val taughtIn = ownLessons[0]
                                    // scroll-cue: the box around both lists shows the cue of the one in sight.
                                    LazyColumn(state = turn.state, modifier = Modifier.fillMaxSize().placedIf(turn.shown), contentPadding = PaddingValues(bottom = tabPageBottom(16.dp))) {
                                        if (short) item(key = "list:choices") { choices() }
                                        if (items == null && showBusy) {
                                            item(key = "list:loading") {
                                                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                                    CircularProgressIndicator(Modifier.semantics { contentDescription = loadingLabel })
                                                }
                                            }
                                        }
                                        // The buttons above count every card; what is left of one part is counted here, beside its trainer.
                                        if (!items.isNullOrEmpty() && list.filter.part == ListPart.Expressions) {
                                            item(key = "list:count") {
                                                Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        pluralStringResource(Res.plurals.browse_result_count, items.size, grouped(items.size)),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    TextButton(
                                                        onClick = {
                                                            val family = list.filter.family?.family
                                                            val type = list.filter.kind ?: family?.group?.type
                                                            onPractise(PhraseKind.entries.firstOrNull { type in it.types } ?: PhraseKind.Expressions, family)
                                                        },
                                                        modifier = Modifier.heightIn(min = 48.dp),
                                                    ) {
                                                        Text(stringResource(Res.string.today_practise))
                                                    }
                                                }
                                            }
                                        }
                                        // Read before the cards, they would stand at the top alone, and the count would then come in out of sight above them.
                                        if (items != null && taughtIn.isNotEmpty()) {
                                            item(key = "list:lessons") {
                                                val french = frenchUi()
                                                RelatedLinks(
                                                    stringResource(Res.string.links_lessons),
                                                    taughtIn.map { AppLink(LinkKind.Lesson, it.id, it.title(french)) },
                                                    onOpenLink,
                                                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                                )
                                            }
                                        }
                                        if (items != null && items.isEmpty()) {
                                            item(key = "list:empty") {
                                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                    Text(stringResource(Res.string.browse_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    val query = filter.query.trim()
                                                    if (list.near.isNotEmpty()) Text(stringResource(Res.string.search_near), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                                                    if (filter.leavesOut) {
                                                        OutlinedButton(onClick = { vm.clearFilters(everyLevel = true) }, shapes = pressShapes()) {
                                                            Text(stringResource(Res.string.browse_clear_filters))
                                                        }
                                                    } else if (query.isNotEmpty() && list.counts.of(ListPart.All) == 0 && list.near.isEmpty()) {
                                                        // Nothing in the decks: offer to make it a card of the learner's own, already filled in.
                                                        OutlinedButton(onClick = { onAdd(query) }, shapes = pressShapes()) {
                                                            Text(stringResource(Res.string.browse_add_own, query), textAlign = TextAlign.Center)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (items != null && items.isEmpty() && list.near.isNotEmpty()) {
                                            items(list.near, key = { "near:${it.key}" }) { item ->
                                                ListedRow(item, look, settings, open = twoPane && item.key == selectedRow, modifier = Modifier, onOpenGrammar = openGrammar, onOpen = openEntry)
                                            }
                                            item(key = "list:add") {
                                                val query = filter.query.trim()
                                                OutlinedButton(onClick = { onAdd(query) }, shapes = pressShapes(), modifier = Modifier.padding(16.dp)) {
                                                    Text(stringResource(Res.string.browse_add_own, query), textAlign = TextAlign.Center)
                                                }
                                            }
                                        }
                                        items(turn.rows, key = { it.key }) { item ->
                                            ListedRow(
                                                item, look, settings,
                                                open = twoPane && item.key == selectedRow,
                                                modifier = moving(motion),
                                                onOpenGrammar = openGrammar,
                                                onOpen = openEntry,
                                            )
                                        }
                                    }
                                }
                            }
                            // The first list gets the spinner above; a list being remade keeps its rows, and they stay where they are under a thin bar.
                            if (showBusy && results != null && (busy.value || arriving.value)) {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                        .semantics { contentDescription = loadingLabel },
                                )
                            }
                        }
                    }
                }
            }
            if (twoPane) {
                VerticalDivider()
                PagePane(panes, Modifier.weight(1f).fillMaxHeight()) {
                    val name = selected
                    if (name == null) {
                        NothingOpen(stringResource(Res.string.browse_pick_word))
                    } else {
                        wordPane(name) { selected = null; selectedRow = null }
                    }
                }
            }
        }
    }

    WordSheetHost(vm.words, wordSheet, onOpenEntry = onOpen, onMakeOwn = { term -> onAdd(term) }, onOpenGrammar = onOpenGrammar)

    if (showFilters) {
        BrowseFilterSheet(
            filter = filter,
            hasCustom = hasCustom,
            onStatus = vm::status,
            onLevel = vm::level,
            onRegion = vm::region,
            onToggleCustom = vm::toggleCustom,
            onToggleVerbForms = vm::toggleVerbForms,
            strictAccents = settings?.strictAccentsSearch == true,
            onStrictAccents = vm::setStrictAccents,
            onClear = { vm.clearFilters() },
            onDismiss = { showFilters = false },
        )
    }
}

/** A list of words at one of the two [place]s of the page: the one [shown], or the next one, of which a few more [rows] are built on each frame. */
private class ListTurn(val place: Int, val state: LazyListState, val list: BrowseResults?, val rows: List<BrowseItem>, val shown: Boolean)

private class ListTurns(val turns: List<ListTurn>) {
    private val now = turns.first { it.shown }
    val shown: BrowseResults? get() = now.list
    val state: LazyListState get() = now.state
}

/**
 * Has the list on the page give way to the one just [made] in a single frame. A screenful of rows is more than
 * one frame has time for, so another list is built out of sight first, a few rows on each, while the one before
 * stays as it is. The page takes a list at once, in the same place, while something is typed, where short lists
 * slide their rows, and if the first one doesn't open at its top: with only its first rows it would lose its
 * place. So it does with [atOnce], for a list that holds the buttons, which have to stay under the finger.
 */
@Composable
private fun rememberTurns(made: BrowseResults?, atOnce: Boolean): ListTurns {
    val states = listOf(rememberLazyListState(), rememberLazyListState())
    var place by rememberSaveable { mutableIntStateOf(0) }
    val shown = remember { arrayOf(made) }
    val before = shown[0]
    val waits = when {
        made == null || atOnce -> false
        before == null -> Snapshot.withoutReadObservation { states[place].firstVisibleItemIndex == 0 && states[place].firstVisibleItemScrollOffset == 0 }
        made.filter == before.filter || made.filter.query != before.filter.query -> false
        else -> made.filter.part != before.filter.part || !(LocalAnimations.current && made.slides && before.slides)
    }
    if (made != null && !waits) shown[0] = made
    val next = made.takeIf { waits }
    val newest by rememberUpdatedState(next)
    val other = 1 - place
    var built by remember(next?.filter) {
        if (next != null) states[other].requestScrollToItem(0)
        mutableIntStateOf(ROWS_AT_ONCE)
    }
    LaunchedEffect(next?.filter) {
        while (true) {
            val rows = newest?.items?.size ?: return@LaunchedEffect
            withFrameNanos {}
            if (built >= rows || built > states[other].layoutInfo.visibleItemsInfo.size) break
            built += ROWS_AT_ONCE
        }
        shown[0] = newest ?: return@LaunchedEffect
        place = other
    }
    return ListTurns(
        listOfNotNull(
            ListTurn(place, states[place], shown[0], shown[0]?.items.orEmpty(), shown = true),
            next?.let { ListTurn(other, states[other], it, it.items.take(built), shown = false) },
        ),
    )
}

private const val ROWS_AT_ONCE = 2

/** Whether a list is short enough for its rows to slide as it changes. */
private val BrowseResults?.slides: Boolean get() = (this?.items?.size ?: 0) <= 400

/** Has what isn't [shown] yet built and measured, but neither drawn nor pressed nor read out. */
private fun Modifier.placedIf(shown: Boolean): Modifier = (if (shown) this else clearAndSetSemantics {}).layout { measurable, constraints ->
    val whole = measurable.measure(constraints)
    layout(whole.width, whole.height) { if (shown) whole.place(0, 0) }
}
