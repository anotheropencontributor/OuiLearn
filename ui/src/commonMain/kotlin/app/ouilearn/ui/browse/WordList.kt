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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.deck.Region
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.data.Settings
import app.ouilearn.data.db.EntryRow
import app.ouilearn.ui.WordPane
import app.ouilearn.ui.components.AddCardButton
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.CardTags
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.ChoiceMenu
import app.ouilearn.ui.components.ConnectedChoice
import app.ouilearn.ui.components.ConnectedChoices
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.FamilyChip
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.LevelChips
import app.ouilearn.ui.components.LevelFilter
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.FocusSpot
import app.ouilearn.ui.components.ListPane
import app.ouilearn.ui.components.SheetTitle
import app.ouilearn.ui.components.focusSpot
import app.ouilearn.ui.components.LocalPageKeys
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.NothingOpen
import app.ouilearn.ui.components.PagePane
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SearchField
import app.ouilearn.ui.components.SearchInBar
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.WordMenu
import app.ouilearn.ui.components.WordMenuState
import app.ouilearn.ui.components.WordSheetHost
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.listWidth
import app.ouilearn.ui.components.menuState
import app.ouilearn.ui.components.moving
import app.ouilearn.ui.components.pressInList
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.regionLabel
import app.ouilearn.ui.components.regional
import app.ouilearn.ui.components.rememberListFold
import app.ouilearn.ui.components.rememberRowMotion
import app.ouilearn.ui.components.rememberPanes
import app.ouilearn.ui.components.rowColors
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.saysInstead
import app.ouilearn.ui.components.sheetEnd
import app.ouilearn.ui.components.slidIn
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.grammarInPane
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.browse_add_own
import app.ouilearn.ui.res.browse_all_words
import app.ouilearn.ui.res.browse_also_include
import app.ouilearn.ui.res.browse_also_include_help
import app.ouilearn.ui.res.browse_clear_filters
import app.ouilearn.ui.res.browse_empty
import app.ouilearn.ui.res.browse_filter_level
import app.ouilearn.ui.res.browse_filter_region
import app.ouilearn.ui.res.browse_filter_search
import app.ouilearn.ui.res.browse_filter_status
import app.ouilearn.ui.res.browse_filter_status_help
import app.ouilearn.ui.res.browse_filters
import app.ouilearn.ui.res.browse_filters_count
import app.ouilearn.ui.res.browse_include_verb_forms
import app.ouilearn.ui.res.browse_include_verb_forms_chip
import app.ouilearn.ui.res.browse_include_verb_forms_help
import app.ouilearn.ui.res.browse_kind_all
import app.ouilearn.ui.res.browse_kind_constructions_help
import app.ouilearn.ui.res.browse_kind_expressions_help
import app.ouilearn.ui.res.browse_kind_linking_help
import app.ouilearn.ui.res.browse_kind_shown
import app.ouilearn.ui.res.browse_loading
import app.ouilearn.ui.res.browse_matched_form
import app.ouilearn.ui.res.browse_my_cards
import app.ouilearn.ui.res.browse_pick_word
import app.ouilearn.ui.res.browse_remove_filter
import app.ouilearn.ui.res.browse_result_count
import app.ouilearn.ui.res.browse_search
import app.ouilearn.ui.res.browse_sort_az
import app.ouilearn.ui.res.browse_sort_best
import app.ouilearn.ui.res.browse_sort_best_help
import app.ouilearn.ui.res.browse_sort_common
import app.ouilearn.ui.res.browse_sort_level
import app.ouilearn.ui.res.browse_sort_order
import app.ouilearn.ui.res.browse_sort_status
import app.ouilearn.ui.res.browse_sort_status_help
import app.ouilearn.ui.res.browse_strict_accents_chip
import app.ouilearn.ui.res.browse_strict_accents_off
import app.ouilearn.ui.res.browse_verb_form
import app.ouilearn.ui.res.browse_verb_form_of
import app.ouilearn.ui.res.family_help_browse
import app.ouilearn.ui.res.links_lessons
import app.ouilearn.ui.res.lookup_title
import app.ouilearn.ui.res.phrase_constructions_title
import app.ouilearn.ui.res.phrase_expressions_title
import app.ouilearn.ui.res.phrase_linking_title
import app.ouilearn.ui.res.search_expressions
import app.ouilearn.ui.res.search_words
import app.ouilearn.ui.res.settings_strict_accents_search
import app.ouilearn.ui.res.settings_strict_accents_search_help
import app.ouilearn.ui.res.status_excluded
import app.ouilearn.ui.res.status_ignored
import app.ouilearn.ui.res.status_known
import app.ouilearn.ui.res.status_learning
import app.ouilearn.ui.res.status_marked
import app.ouilearn.ui.res.status_mastered
import app.ouilearn.ui.res.status_new
import app.ouilearn.ui.res.status_shaky
import app.ouilearn.ui.res.study_mode_all
import app.ouilearn.ui.res.today_practise
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.wordInPane
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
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
                            Column {
                                if (byLevel) {
                                    LevelChips(
                                        filter.levels.singleOrNull(),
                                        onPick = vm::onlyLevel,
                                        Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                                    )
                                }
                                if (!nothing) {
                                    ConnectedChoices(
                                        ListPart.entries.map { part -> ConnectedChoice(stringResource(part.label), part.icon, made?.counts?.of(part)) },
                                        selected = filter.part.ordinal,
                                        onSelect = { vm.part(ListPart.entries[it]) },
                                        padding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp),
                                        widestCount = WIDEST_COUNT,
                                    )
                                }
                                // They wrap, since what is off the edge of a row that scrolls sideways is missed, and a mouse wheel doesn't move it.
                                FlowRow(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    itemVerticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (chosen.part == ListPart.Expressions) {
                                        Box {
                                            var showKinds by rememberSaveable { mutableStateOf(false) }
                                            val name = kindsLabel(chosen.kind)
                                            val description = stringResource(Res.string.browse_kind_shown, name)
                                            ChoiceChip(
                                                selected = chosen.kind != null,
                                                onClick = { showKinds = true },
                                                label = { Text(name) },
                                                trailingIcon = { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                                modifier = Modifier.saysInstead {
                                                    role = Role.DropdownList
                                                    contentDescription = description
                                                    onClick { showKinds = true; true }
                                                },
                                            )
                                            ChoiceMenu(
                                                expanded = showKinds,
                                                onDismissRequest = { showKinds = false },
                                                options = listOf(null) + BrowseFilter.expressionKinds,
                                                selected = chosen.kind,
                                                label = { kindsLabel(it) },
                                                onSelect = vm::kind,
                                                help = { kind -> kindHelp(kind) },
                                            )
                                        }
                                    }
                                    if (chosen.families.isNotEmpty()) {
                                        FamilyChip(chosen.family, chosen.families, results?.takeIf { it.filter.part == chosen.part && it.filter.kind == chosen.kind }?.families, stringResource(Res.string.family_help_browse), vm::family)
                                    }
                                    if (!nothing) {
                                        Box {
                                            val shown = filter.shownSort
                                            val sortDescription = stringResource(Res.string.browse_sort_order, sortLabel(shown))
                                            // Marked while the learner's own pick is in use rather than the usual order.
                                            ChoiceChip(
                                                selected = filter.sort != null,
                                                onClick = { showSort = true },
                                                label = { Text(sortLabel(shown)) },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.AutoMirrored.Outlined.Sort,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                },
                                                modifier = Modifier.saysInstead {
                                                    role = Role.DropdownList
                                                    contentDescription = sortDescription
                                                    onClick { showSort = true; true }
                                                },
                                            )
                                            ChoiceMenu(
                                                expanded = showSort,
                                                onDismissRequest = { showSort = false },
                                                // Best match needs something typed to match against.
                                                options = BrowseSort.entries.filter { it != BrowseSort.BestMatch || filter.searching },
                                                selected = shown,
                                                label = { sortLabel(it) },
                                                onSelect = vm::sort,
                                                help = { s ->
                                                    when (s) {
                                                        BrowseSort.BestMatch -> stringResource(Res.string.browse_sort_best_help)
                                                        BrowseSort.Status -> stringResource(Res.string.browse_sort_status_help)
                                                        else -> null
                                                    }
                                                },
                                            )
                                        }
                                    }
                                    val count = filter.activeCount
                                    val filters = if (count > 0) stringResource(Res.string.browse_filters_count, count) else stringResource(Res.string.browse_filters)
                                    ChoiceChip(
                                        selected = count > 0,
                                        onClick = { showFilters = true },
                                        label = { Text(filters) },
                                        // It opens a sheet, and isn't ticked or cleared itself.
                                        modifier = Modifier.saysInstead {
                                            role = Role.Button
                                            contentDescription = filters
                                            onClick { showFilters = true; true }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Outlined.FilterList,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        },
                                    )
                                    if (settings?.strictAccentsSearch == true) {
                                        ChoiceChip(
                                            selected = true,
                                            onClick = { vm.setStrictAccents(false) },
                                            label = { Text(stringResource(Res.string.browse_strict_accents_chip)) },
                                            // A setting, not a filter: the cross turns it off.
                                            trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_strict_accents_off), modifier = Modifier.size(16.dp)) },
                                        )
                                    }
                                    if (filter.includeVerbForms) {
                                        ChoiceChip(
                                            selected = true,
                                            onClick = vm::toggleVerbForms,
                                            label = { Text(stringResource(Res.string.browse_include_verb_forms_chip)) },
                                            trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_remove_filter), modifier = Modifier.size(16.dp)) },
                                        )
                                    }
                                    if (filter.customOnly) {
                                        ChoiceChip(
                                            selected = true,
                                            onClick = vm::toggleCustom,
                                            label = { Text(stringResource(Res.string.browse_my_cards)) },
                                            trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_remove_filter), modifier = Modifier.size(16.dp)) },
                                        )
                                    }
                                    filter.statuses.sortedBy { it.ordinal }.forEach { s ->
                                        key("status:${s.name}") {
                                            ChoiceChip(
                                                selected = true,
                                                onClick = { vm.status(s) },
                                                label = { Text(statusLabel(s)) },
                                                trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_remove_filter), modifier = Modifier.size(16.dp)) },
                                            )
                                        }
                                    }
                                    filter.levels.sortedBy { it.ordinal }.filterNot { byLevel && filter.levels.size == 1 }.forEach { l ->
                                        key("level:${l.name}") {
                                            ChoiceChip(
                                                selected = true,
                                                onClick = { vm.level(l) },
                                                label = { Text(l.name) },
                                                trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_remove_filter), modifier = Modifier.size(16.dp)) },
                                            )
                                        }
                                    }
                                    filter.regions.sortedBy { it.ordinal }.forEach { r ->
                                        key("region:${r.name}") {
                                            ChoiceChip(
                                                selected = true,
                                                onClick = { vm.region(r) },
                                                label = { Text(regionLabel(r)) },
                                                trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_remove_filter), modifier = Modifier.size(16.dp)) },
                                            )
                                        }
                                    }
                                    if (chosen.canReset) {
                                        TextButton(onClick = vm::clearFilters) {
                                            Text(stringResource(Res.string.browse_clear_filters))
                                        }
                                    }
                                }
                            }
                        }
                        if (!short) choices()
                        // Rows slide into place as a filter or the order changes. While something is typed the list
                        // changes with each letter, and rows still on their way from the last one couldn't be read.
                        val rowMotion = rememberRowMotion().takeIf { animate && filter.query.isEmpty() && results?.filter?.query.isNullOrEmpty() }
                        app.ouilearn.ui.components.ScrollToTopOnReselect(listState)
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
                            // Text only a little larger keeps the rows one height, as at the usual size.
                            val meaningLines = if (readingScale() >= 1.5f) 3 else 1
                            // French words in the card font, as on their pages.
                            val frenchRowStyle = ExampleStyle.copy(fontFamily = LocalCardFont.current)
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
                                                    if (filter.leavesOut) {
                                                        OutlinedButton(onClick = { vm.clearFilters(everyLevel = true) }, shapes = pressShapes()) {
                                                            Text(stringResource(Res.string.browse_clear_filters))
                                                        }
                                                    } else if (query.isNotEmpty() && list.counts.of(ListPart.All) == 0) {
                                                        // Nothing in the decks: offer to make it a card of the learner's own, already filled in.
                                                        OutlinedButton(onClick = { onAdd(query) }, shapes = pressShapes()) {
                                                            Text(stringResource(Res.string.browse_add_own, query), textAlign = TextAlign.Center)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        items(turn.rows, key = { it.key }) { item ->
                                            when (item) {
                                                is BrowseItem.Grammar -> {
                                                    val g = item.word
                                                    Column(moving(motion)) {
                                                        // Laid out like a card's row, and opens a page of its own like a card does.
                                                        ListItem(
                                                            content = { Text(saidInFrench(fr(g.term)), style = frenchRowStyle) },
                                                            supportingContent = { Text(en(g.gloss), maxLines = meaningLines, overflow = TextOverflow.Ellipsis) },
                                                            trailingContent = {
                                                                Text(g.level.name, style = MaterialTheme.typography.labelMedium)
                                                            },
                                                            colors = rowColors(twoPane && item.key == selectedRow),
                                                            verticalAlignment = Alignment.Top,
                                                            modifier = Modifier.wordRow(item.key, twoPane && item.key == selectedRow, focused, panes.openRow) { openGrammar(item) },
                                                        )
                                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                                    }
                                                }
                                                is BrowseItem.VerbForm -> {
                                                    Column(moving(motion)) {
                                                        WordMenu(
                                                            word = { WordMenuState(item.entryId, item.form, canAdd = false, flag = null) },
                                                            onOpen = { openEntry(item, item.entryId) },
                                                        ) {
                                                            ListItem(
                                                                content = {
                                                                    TermAndTags(fr(item.form), frenchRowStyle) {
                                                                        Tag(
                                                                            stringResource(Res.string.browse_verb_form),
                                                                            MaterialTheme.colorScheme.surfaceContainerHighest,
                                                                            MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        )
                                                                    }
                                                                },
                                                                supportingContent = {
                                                                    Text(
                                                                        stringResource(Res.string.browse_verb_form_of, fr(item.infinitive), en(item.gloss)),
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                    )
                                                                },
                                                                // The verb's level and tags: a form of an excluded verb is excluded too.
                                                                trailingContent = { RowTags(item.row, settings) },
                                                                colors = rowColors(twoPane && item.key == selectedRow),
                                                                verticalAlignment = Alignment.Top,
                                                                modifier = Modifier.wordRow(item.key, twoPane && item.key == selectedRow, focused, panes.openRow) { openEntry(item, item.entryId) },
                                                            )
                                                        }
                                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                                    }
                                                }
                                                is BrowseItem.Entry -> {
                                                    val browseRow = item.browseRow
                                                    val row = browseRow.row
                                                    Column(moving(motion)) {
                                                        WordMenu(word = { row.menuState() }, onOpen = { openEntry(item, row.id) }) {
                                                            ListItem(
                                                                content = {
                                                                    TermAndTags(fr(row.term), frenchRowStyle) {
                                                                        // « fin de semaine » and « week-end » have the same meaning beside them.
                                                                        CardTags(region = row.regional() ?: Region.All, gender = Gender.entries.firstOrNull { it.name == row.gender })
                                                                    }
                                                                },
                                                                supportingContent = {
                                                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                        Text(en(browseRow.gloss), maxLines = meaningLines, overflow = TextOverflow.Ellipsis)
                                                                        browseRow.matchedForm?.let { form ->
                                                                            Text(
                                                                                stringResource(Res.string.browse_matched_form, fr(form)),
                                                                                style = MaterialTheme.typography.labelSmall,
                                                                                color = MaterialTheme.colorScheme.primary,
                                                                            )
                                                                        }
                                                                    }
                                                                },
                                                                trailingContent = { RowTags(row, settings) },
                                                                colors = rowColors(twoPane && item.key == selectedRow),
                                                                verticalAlignment = Alignment.Top,
                                                                modifier = Modifier.wordRow(item.key, twoPane && item.key == selectedRow, focused, panes.openRow) { openEntry(item, row.id) },
                                                            )
                                                        }
                                                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                                    }
                                                }
                                            }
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

/** A press on a row of the list. [focused] is the row with the keyboard focus, and [stepTo] moves it to the one [open] beside the list. */
@Composable
private fun Modifier.wordRow(key: String, open: Boolean, focused: MutableState<String?>, stepTo: FocusSpot, onClick: () -> Unit): Modifier =
    then(if (open) Modifier.semantics { selected = true }.focusSpot(stepTo) else Modifier)
        .onFocusChanged { if (it.isFocused) focused.value = key else if (focused.value == key) focused.value = null }
        .clickable(role = Role.Button, onClick = pressInList(open, onClick))

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BrowseFilterSheet(
    filter: BrowseFilter,
    hasCustom: Boolean,
    onStatus: (Status) -> Unit,
    onLevel: (Level) -> Unit,
    onRegion: (Region) -> Unit,
    onToggleCustom: () -> Unit,
    onToggleVerbForms: () -> Unit,
    strictAccents: Boolean,
    onStrictAccents: (Boolean) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.browse_filters),
        heading = {
            // One height with Clear all or without it, so the sheet doesn't jump at the first filter.
            EndOrUnder(
                end = { if (filter.activeCount > 0) TextButton(onClick = onClear) { Text(stringResource(Res.string.browse_clear_filters)) } },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(Res.string.browse_filters), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            }
        },
        margin = 20.dp,
    ) {
        val cueScroll = rememberScrollState()
        ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(cueScroll).padding(start = 20.dp, end = 20.dp, bottom = sheetEnd(20.dp)),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SheetTitle()

                FilterSection(stringResource(Res.string.browse_filter_status), help = stringResource(Res.string.browse_filter_status_help)) {
                    Status.entries.forEach { s ->
                        ChoiceChip(
                            selected = s in filter.statuses,
                            onClick = { onStatus(s) },
                            label = { Text(statusLabel(s)) },
                            leadingIcon = markedIcon(s, FilterChipDefaults.IconSize),
                        )
                    }
                    if (hasCustom || filter.customOnly) {
                        ChoiceChip(
                            selected = filter.customOnly,
                            onClick = onToggleCustom,
                            label = { Text(stringResource(Res.string.browse_my_cards)) },
                        )
                    }
                }

                FilterSection(stringResource(Res.string.browse_filter_level)) { LevelFilter(filter.levels, onLevel) }

                FilterSection(stringResource(Res.string.browse_filter_region)) {
                    listOf(Region.France, Region.Quebec).forEach { r ->
                        ChoiceChip(
                            selected = r in filter.regions,
                            onClick = { onRegion(r) },
                            label = { Text(regionLabel(r)) },
                        )
                    }
                }

                HorizontalDivider()

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterHeading(stringResource(Res.string.browse_also_include))
                    Text(
                        stringResource(Res.string.browse_also_include_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IncludeToggleRow(
                        title = stringResource(Res.string.browse_include_verb_forms),
                        summary = stringResource(Res.string.browse_include_verb_forms_help),
                        checked = filter.includeVerbForms,
                        onToggle = onToggleVerbForms,
                    )
                }

                // A setting, kept through Clear all, so it stands apart from the filters above.
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterHeading(stringResource(Res.string.browse_filter_search))
                    IncludeToggleRow(
                        title = stringResource(Res.string.settings_strict_accents_search),
                        summary = stringResource(Res.string.settings_strict_accents_search_help),
                        checked = strictAccents,
                        onToggle = { onStrictAccents(!strictAccents) },
                    )
                }
            }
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

/** The name of a group of filters, as Reading's filters have it. */
@Composable
private fun FilterHeading(title: String) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSection(title: String, help: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterHeading(title)
        help?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            content()
        }
    }
}

/** A word and its tags on one line. With large text the tags go under a word they would leave too little room. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TermAndTags(term: String, style: TextStyle, tags: @Composable () -> Unit) {
    if (largeText()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(saidInFrench(term), style = style)
            tags()
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(saidInFrench(term), style = style, modifier = Modifier.weight(1f, fill = false))
            tags()
        }
    }
}

/** A card's level, its progress once started, and Excluded for a word of the region the learner doesn't study. */
@Composable
private fun RowTags(row: EntryRow, settings: Settings?) {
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
                icon = markedIcon(s, with(LocalDensity.current) { 14.sp.toDp() }),
            )
        }
        // The other region's words stay listed; the tag says they're left out of study.
        // Including one on its page clears the tag.
        if (settings?.excludes(row.region, row.priority) == true) {
            Tag(
                stringResource(Res.string.status_excluded),
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** As wide as a count of cards gets: tens of thousands, in a wide digit. With the verb forms listed too it can be longer, and then takes the room it needs. */
private const val WIDEST_COUNT = 88_888

internal val ListPart.label: StringResource
    get() = when (this) {
        ListPart.All -> Res.string.study_mode_all
        ListPart.Words -> Res.string.search_words
        ListPart.Expressions -> Res.string.search_expressions
    }

internal val ListPart.icon: ImageVector
    get() = when (this) {
        ListPart.All -> Icons.AutoMirrored.Outlined.FormatListBulleted
        ListPart.Words -> Icons.Outlined.Style
        ListPart.Expressions -> Icons.Outlined.FormatQuote
    }

@Composable
private fun kindsLabel(kind: EntryType?) = stringResource(
    when (kind) {
        EntryType.Construction -> Res.string.phrase_constructions_title
        EntryType.Connector -> Res.string.phrase_linking_title
        null -> Res.string.browse_kind_all
        else -> Res.string.phrase_expressions_title
    },
)

@Composable
private fun kindHelp(kind: EntryType?): String? = when (kind) {
    EntryType.Construction -> stringResource(Res.string.browse_kind_constructions_help)
    EntryType.Connector -> stringResource(Res.string.browse_kind_linking_help)
    null -> null
    else -> stringResource(Res.string.browse_kind_expressions_help)
}

@Composable
private fun sortLabel(sort: BrowseSort) = stringResource(
    when (sort) {
        BrowseSort.BestMatch -> Res.string.browse_sort_best
        BrowseSort.Common -> Res.string.browse_sort_common
        BrowseSort.Level -> Res.string.browse_sort_level
        BrowseSort.Alphabetical -> Res.string.browse_sort_az
        BrowseSort.Status -> Res.string.browse_sort_status
    },
)

/** The figure before a status that the learner gave a word themselves, so that « I know it » isn't taken for what the reviews say. */
private fun markedIcon(status: Status, size: Dp): (@Composable () -> Unit)? = when (status) {
    Status.New, Status.Learning, Status.Known -> null
    Status.Shaky, Status.Mastered, Status.Ignored -> { { Icon(Icons.Outlined.Person, stringResource(Res.string.status_marked), Modifier.size(size)) } }
}

@Composable
fun statusLabel(status: Status) = stringResource(
    when (status) {
        Status.New -> Res.string.status_new
        Status.Learning -> Res.string.status_learning
        Status.Known -> Res.string.status_known
        Status.Shaky -> Res.string.status_shaky
        Status.Mastered -> Res.string.status_mastered
        Status.Ignored -> Res.string.status_ignored
    },
)
