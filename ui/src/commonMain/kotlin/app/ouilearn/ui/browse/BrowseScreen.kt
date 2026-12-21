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

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.data.Settings
import app.ouilearn.data.db.EntryRow
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.LocalNativeBar
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.SearchHint
import app.ouilearn.ui.components.SearchInBar
import app.ouilearn.ui.components.WordMenu
import app.ouilearn.ui.components.WordMenuState
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.menuState
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.GenderTag
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.followsTabs
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.WordSheetHost
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.isPlainPress
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.regionLabel
import app.ouilearn.ui.components.typeLabel
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_add_card
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.browse_add_own
import app.ouilearn.ui.res.browse_also_include
import app.ouilearn.ui.res.browse_also_include_help
import app.ouilearn.ui.res.browse_clear_filters
import app.ouilearn.ui.res.browse_empty
import app.ouilearn.ui.res.browse_filter_level
import app.ouilearn.ui.res.browse_filter_region
import app.ouilearn.ui.res.browse_filter_status
import app.ouilearn.ui.res.browse_filter_status_help
import app.ouilearn.ui.res.browse_filter_type
import app.ouilearn.ui.res.browse_filter_type_help
import app.ouilearn.ui.res.browse_filters
import app.ouilearn.ui.res.browse_filters_count
import app.ouilearn.ui.res.browse_include_verb_forms
import app.ouilearn.ui.res.browse_include_verb_forms_chip
import app.ouilearn.ui.res.browse_strict_accents_chip
import app.ouilearn.ui.res.browse_strict_accents_off
import app.ouilearn.ui.res.browse_include_verb_forms_help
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
import app.ouilearn.ui.res.browse_sort_level
import app.ouilearn.ui.res.browse_sort_order
import app.ouilearn.ui.res.browse_sort_status
import app.ouilearn.ui.res.browse_sort_status_help
import app.ouilearn.ui.res.browse_verb_form
import app.ouilearn.ui.res.browse_verb_form_of
import app.ouilearn.ui.res.lookup_title
import app.ouilearn.ui.res.nav_browse
import app.ouilearn.ui.res.settings_search_clear
import app.ouilearn.ui.res.settings_strict_accents_search
import app.ouilearn.ui.res.settings_strict_accents_search_help
import app.ouilearn.ui.res.status_excluded
import app.ouilearn.ui.res.status_ignored
import app.ouilearn.ui.res.status_known
import app.ouilearn.ui.res.status_learning
import app.ouilearn.ui.res.status_mastered
import app.ouilearn.ui.res.status_new
import app.ouilearn.ui.res.status_shaky
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.animSpring
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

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
    onOpenGrammar: ((String) -> Unit)? = null,
    lookUp: String? = null,
    onBack: () -> Unit = {},
    searchRequested: Boolean = false,
    onSearchShown: () -> Unit = {},
    wordPane: (@Composable (id: String, onClose: () -> Unit) -> Unit)? = null,
) {
    val vm = appViewModel { BrowseViewModel(it.deck, it.deckReady, it.settings, it.speaker, it.study, lookUp.orEmpty()) }
    val results by vm.results.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    // Shown only when the list takes a moment, so a quick search doesn't flash a bar.
    var showBusy by remember { mutableStateOf(false) }
    LaunchedEffect(busy) {
        if (busy) {
            kotlinx.coroutines.delay(250)
            showBusy = true
        } else {
            showBusy = false
        }
    }
    val filter by vm.filter.collectAsStateWithLifecycle()
    val hasCustom by vm.hasCustom.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val wordSheet by vm.words.sheet.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    // Search asked for from the sidebar or with Ctrl K: the cursor goes into the field.
    LaunchedEffect(searchRequested) {
        if (searchRequested) {
            androidx.compose.runtime.withFrameNanos {}
            val _ = runCatching { focus.requestFocus() }
            onSearchShown()
        }
    }
    val loadingLabel = stringResource(Res.string.browse_loading)
    // Moving thousands of rows at once costs more than it shows: long lists change without the slide.
    val animate = LocalAnimations.current && (results?.items?.size ?: 0) <= 400
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showSort by rememberSaveable { mutableStateOf(false) }

    // With room beside the list, a word opens there and the list stays in view.
    // The word shown beside the list, and the row it was opened from: a verb form and its verb are
    // two rows for the same word.
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedRow by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val twoPane = wordPane != null && maxWidth >= TWO_PANE_WIDTH
        val openEntry: (BrowseItem, String) -> Unit = if (twoPane) {
            { item, id -> selected = id; selectedRow = item.key }
        } else {
            { _, id -> onOpen(id) }
        }
        // Up and down move through the words, and the word beside the list follows.
        fun step(by: Int): Boolean {
            val rows = results?.items.orEmpty().withIndex().mapNotNull { (i, item) ->
                when (item) {
                    is BrowseItem.Entry -> IndexedValue(i, item to item.browseRow.row.id)
                    is BrowseItem.VerbForm -> IndexedValue(i, item to item.entryId)
                    is BrowseItem.Grammar -> null
                }
            }
            if (rows.isEmpty()) return false
            val at = rows.indexOfFirst { it.value.first.key == selectedRow }
            val next = if (at < 0) 0 else (at + by).coerceIn(0, rows.lastIndex)
            val (index, pick) = rows[next]
            selected = pick.second
            selectedRow = pick.first.key
            val visible = listState.layoutInfo.visibleItemsInfo
            if (visible.none { it.index == index && it.offset >= 0 && it.offset + it.size <= listState.layoutInfo.viewportEndOffset }) {
                scope.launch { listState.animateScrollToItem((index - 2).coerceAtLeast(0)) }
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
        val nativeBar = LocalNativeBar.current != null
        Row(Modifier.fillMaxSize()) {
            Box(
                if (twoPane) Modifier.width(LIST_PANE_WIDTH).fillMaxHeight().onPreviewKeyEvent(arrowKey)
                else Modifier.fillMaxSize(),
            ) {
                PageScaffold(
                    topBar = {
                        val title = stringResource(if (lookUp == null) Res.string.nav_browse else Res.string.lookup_title)
                        val addLabel = stringResource(Res.string.action_add_card)
                        ScreenBar(
                            title,
                            actions = { if (nativeBar) BarButton(addLabel, "plus", { onAdd(null) }) {} },
                            onBack = if (lookUp != null) onBack else null,
                        ) {
                            TopAppBar(
                                title = { BarTitle(title) },
                                navigationIcon = {
                                    if (lookUp != null) {
                                        Tip(stringResource(Res.string.action_back)) {
                                            IconButton(onClick = onBack) {
                                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    },
                    floatingActionButton = {
                        // iOS has the add button in its navigation bar instead.
                        if (!nativeBar) {
                            // It sits above the floating tabs, and follows them down when they slide away.
                            FloatingActionButton(
                                onClick = { onAdd(null) },
                                modifier = Modifier.padding(bottom = LocalTabBarClearance.current).followsTabs(),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = stringResource(Res.string.action_add_card))
                            }
                        }
                    },
                ) { padding ->
                    // The keyboard is up while searching (straight away from the Look up shortcut): keep the
                    // end of the list above it, less the space the bars below already take.
                    Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
                        // iOS puts the search field in its navigation bar.
                        if (!SearchInBar(filter.query, stringResource(Res.string.browse_search), vm::query)) {
                            OutlinedTextField(
                                value = filter.query,
                                onValueChange = vm::query,
                                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp).focusRequester(focus),
                                singleLine = true,
                                // French words typed on an English keyboard mustn't be corrected into English ones.
                                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (filter.query.isNotEmpty()) {
                                        Tip(stringResource(Res.string.settings_search_clear)) {
                                            IconButton(onClick = { vm.query("") }) {
                                                Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.settings_search_clear))
                                            }
                                        }
                                    }
                                },
                                placeholder = { SearchHint(stringResource(Res.string.browse_search)) },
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
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                Box {
                                    val shown = filter.shownSort
                                    val sortDescription = stringResource(Res.string.browse_sort_order, sortLabel(shown))
                                    // Marked while the learner's own pick is in use rather than the usual order.
                                    FilterChip(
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
                                        modifier = Modifier.semantics { contentDescription = sortDescription },
                                    )
                                    DropdownMenu(expanded = showSort, onDismissRequest = { showSort = false }) {
                                        // Best match needs something typed to match against.
                                        BrowseSort.entries.filter { it != BrowseSort.BestMatch || filter.searching }.forEach { s ->
                                            val help = when (s) {
                                                BrowseSort.BestMatch -> stringResource(Res.string.browse_sort_best_help)
                                                BrowseSort.Status -> stringResource(Res.string.browse_sort_status_help)
                                                else -> null
                                            }
                                            DropdownMenuItem(
                                                text = {
                                                    Column(Modifier.widthIn(max = 280.dp)) {
                                                        Text(sortLabel(s))
                                                        help?.let {
                                                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                    }
                                                },
                                                trailingIcon = {
                                                    if (s == shown) Icon(Icons.Outlined.Check, contentDescription = null)
                                                },
                                                onClick = {
                                                    vm.sort(s)
                                                    showSort = false
                                                },
                                                // this.: a bare selected is the word shown beside the list.
                                                modifier = Modifier.semantics { this.selected = s == shown },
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
                                            if (count > 0) stringResource(Res.string.browse_filters_count, count)
                                            else stringResource(Res.string.browse_filters),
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
                                        Text(stringResource(Res.string.browse_clear_filters))
                                    }
                                }
                            }
                            if (settings?.strictAccentsSearch == true) {
                                item {
                                    FilterChip(
                                        selected = true,
                                        onClick = { vm.setStrictAccents(false) },
                                        label = { Text(stringResource(Res.string.browse_strict_accents_chip)) },
                                        // A setting, not a filter: the cross turns it off.
                                        trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_strict_accents_off), modifier = Modifier.size(16.dp)) },
                                    )
                                }
                            }
                            if (filter.includeVerbForms) {
                                item {
                                    FilterChip(
                                        selected = true,
                                        onClick = vm::toggleVerbForms,
                                        label = { Text(stringResource(Res.string.browse_include_verb_forms_chip)) },
                                        trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_remove_filter), modifier = Modifier.size(16.dp)) },
                                    )
                                }
                            }
                            if (filter.customOnly) {
                                item {
                                    FilterChip(
                                        selected = true,
                                        onClick = vm::toggleCustom,
                                        label = { Text(stringResource(Res.string.browse_my_cards)) },
                                        trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_remove_filter), modifier = Modifier.size(16.dp)) },
                                    )
                                }
                            }
                            filter.statuses.sortedBy { it.ordinal }.forEach { s ->
                                item(key = "status:${s.name}") {
                                    FilterChip(
                                        selected = true,
                                        onClick = { vm.status(s) },
                                        label = { Text(statusLabel(s)) },
                                        trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_remove_filter), modifier = Modifier.size(16.dp)) },
                                    )
                                }
                            }
                            filter.levels.sortedBy { it.ordinal }.forEach { l ->
                                item(key = "level:${l.name}") {
                                    FilterChip(
                                        selected = true,
                                        onClick = { vm.level(l) },
                                        label = { Text(l.name) },
                                        trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_remove_filter), modifier = Modifier.size(16.dp)) },
                                    )
                                }
                            }
                            filter.types.sortedBy { it.ordinal }.forEach { t ->
                                item(key = "type:${t.name}") {
                                    FilterChip(
                                        selected = true,
                                        onClick = { vm.type(t) },
                                        label = { Text(typeLabel(t)) },
                                        trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_remove_filter), modifier = Modifier.size(16.dp)) },
                                    )
                                }
                            }
                            filter.regions.sortedBy { it.ordinal }.forEach { r ->
                                item(key = "region:${r.name}") {
                                    FilterChip(
                                        selected = true,
                                        onClick = { vm.region(r) },
                                        label = { Text(regionLabel(r)) },
                                        trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.browse_remove_filter), modifier = Modifier.size(16.dp)) },
                                    )
                                }
                            }
                        }
                        val items = results?.items
                        // The first list gets the spinner below; a list being remade keeps its rows under a thin bar.
                        if (showBusy && items != null) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .semantics { contentDescription = loadingLabel },
                            )
                        }
                        if (items == null && showBusy) {
                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.semantics { contentDescription = loadingLabel })
                            }
                        }
                        if (items != null && items.isNotEmpty()) {
                            Text(
                                pluralStringResource(Res.plurals.browse_result_count, items.size, items.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        }
                        if (items != null && items.isEmpty()) {
                            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(stringResource(Res.string.browse_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val query = filter.query.trim()
                                if (filter.activeCount > 0) {
                                    OutlinedButton(onClick = vm::clearFilters, shapes = pressShapes()) {
                                        Text(stringResource(Res.string.browse_clear_filters))
                                    }
                                } else if (query.isNotEmpty()) {
                                    // Nothing in the decks: offer to make it a card of the learner's own, already filled in.
                                    OutlinedButton(onClick = { onAdd(query) }, shapes = pressShapes()) {
                                        Text(stringResource(Res.string.browse_add_own, query), textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                        // Rows slide into place as the search narrows, at the learner's animation speed.
                        val fade = animSpring<Float>(stiffness = Spring.StiffnessMediumLow)
                        val move = animSpring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)
                        app.ouilearn.ui.components.ScrollToTopOnReselect(listState)
                        // A new search, filter or order starts at the top of its list, once that list is shown.
                        var scrolledFor by remember { mutableStateOf(filter) }
                        LaunchedEffect(results) {
                            val madeFor = results?.filter ?: return@LaunchedEffect
                            if (madeFor != scrolledFor) {
                                scrolledFor = madeFor
                                listState.scrollToItem(0)
                            }
                        }
                        app.ouilearn.ui.components.LazyScrollCueBox(
                            state = listState,
                            fadeColor = MaterialTheme.colorScheme.background,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            bottomInset = LocalTabBarClearance.current,
                        ) {
                            // French words in the card font, as on their pages.
                            val frenchRowStyle = ExampleStyle.copy(fontFamily = LocalCardFont.current)
                            LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp + LocalTabBarClearance.current)) {
                                items(items.orEmpty(), key = { it.key }) { item ->
                                    when (item) {
                                        is BrowseItem.Grammar -> {
                                            val g = item.word
                                            Column(if (animate) Modifier.animateItem(fadeInSpec = fade, placementSpec = move, fadeOutSpec = fade) else Modifier) {
                                                // Laid out like a card's row, and opens a page of its own like a card does.
                                                ListItem(
                                                    content = { Text(fr(g.term), style = frenchRowStyle) },
                                                    supportingContent = { Text(en(g.gloss), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                    trailingContent = {
                                                        Text(g.level.name, style = MaterialTheme.typography.labelMedium)
                                                    },
                                                    modifier = Modifier.clickable { if (onOpenGrammar != null) onOpenGrammar(g.term) else vm.words.open(g.copy(surface = null)) },
                                                )
                                                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                            }
                                        }
                                        is BrowseItem.VerbForm -> {
                                            Column(if (animate) Modifier.animateItem(fadeInSpec = fade, placementSpec = move, fadeOutSpec = fade) else Modifier) {
                                                WordMenu(
                                                    word = { WordMenuState(item.entryId, item.form, canAdd = false, flag = null) },
                                                    onOpen = { openEntry(item, item.entryId) },
                                                ) {
                                                    ListItem(
                                                        content = {
                                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                                Text(fr(item.form), style = frenchRowStyle, modifier = Modifier.weight(1f, fill = false))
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
                                                        modifier = Modifier.clickable { openEntry(item, item.entryId) },
                                                    )
                                                }
                                                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                                            }
                                        }
                                        is BrowseItem.Entry -> {
                                            val browseRow = item.browseRow
                                            val row = browseRow.row
                                            Column(if (animate) Modifier.animateItem(fadeInSpec = fade, placementSpec = move, fadeOutSpec = fade) else Modifier) {
                                                WordMenu(word = { row.menuState() }, onOpen = { openEntry(item, row.id) }) {
                                                    ListItem(
                                                        content = {
                                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                                Text(fr(row.term), style = frenchRowStyle, modifier = Modifier.weight(1f, fill = false))
                                                                row.gender?.let { g -> Gender.entries.firstOrNull { it.name == g }?.let { GenderTag(it) } }
                                                            }
                                                        },
                                                        supportingContent = {
                                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                Text(en(EnglishChoice.gloss(row.id, row.gloss)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                browseRow.matchedForm?.let { form ->
                                                                    Text(
                                                                        stringResource(Res.string.browse_matched_form, form),
                                                                        style = MaterialTheme.typography.labelSmall,
                                                                        color = MaterialTheme.colorScheme.primary,
                                                                    )
                                                                }
                                                            }
                                                        },
                                                        trailingContent = { RowTags(row, settings) },
                                                        colors = rowColors(twoPane && item.key == selectedRow),
                                                        modifier = Modifier.clickable { openEntry(item, row.id) },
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
                }
            }
            if (twoPane) {
                VerticalDivider()
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    val id = selected
                    if (id == null) {
                        Text(
                            stringResource(Res.string.browse_pick_word),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.align(Alignment.Center).padding(32.dp),
                        )
                    } else {
                        // Each word gets its own view models, let go when the next word replaces it, so
                        // stepping through hundreds of words doesn't keep hundreds of them.
                        key(id) {
                            // The word beside the list keeps its buttons in its own pane; the platform bar stays Browse's.
                            CompositionLocalProvider(LocalNativeBar provides null) {
                                OwnViewModels { wordPane(id) { selected = null; selectedRow = null } }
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
            onToggleVerbForms = vm::toggleVerbForms,
            strictAccents = settings?.strictAccentsSearch == true,
            onStrictAccents = vm::setStrictAccents,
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
    onStatus: (Status) -> Unit,
    onLevel: (Level) -> Unit,
    onType: (EntryType) -> Unit,
    onRegion: (Region) -> Unit,
    onToggleCustom: () -> Unit,
    onToggleVerbForms: () -> Unit,
    strictAccents: Boolean,
    onStrictAccents: (Boolean) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppSheet(onDismissRequest = onDismiss) {
        val cueScroll = rememberScrollState()
        ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(cueScroll).padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(Res.string.browse_filters), style = MaterialTheme.typography.titleLarge)
                    if (filter.activeCount > 0) {
                        TextButton(onClick = onClear) {
                            Text(stringResource(Res.string.browse_clear_filters))
                        }
                    }
                }

                // A setting, kept through Clear all, so it stands apart from the filters below.
                IncludeToggleRow(
                    title = stringResource(Res.string.settings_strict_accents_search),
                    summary = stringResource(Res.string.settings_strict_accents_search_help),
                    checked = strictAccents,
                    onToggle = { onStrictAccents(!strictAccents) },
                )

                HorizontalDivider()

                FilterSection(stringResource(Res.string.browse_filter_status), help = stringResource(Res.string.browse_filter_status_help)) {
                    Status.entries.forEach { s ->
                        FilterChip(
                            selected = s in filter.statuses,
                            onClick = { onStatus(s) },
                            label = { Text(statusLabel(s)) },
                        )
                    }
                    if (hasCustom || filter.customOnly) {
                        FilterChip(
                            selected = filter.customOnly,
                            onClick = onToggleCustom,
                            label = { Text(stringResource(Res.string.browse_my_cards)) },
                        )
                    }
                }

                FilterSection(stringResource(Res.string.browse_filter_level)) {
                    Level.entries.forEach { l ->
                        FilterChip(
                            selected = l in filter.levels,
                            onClick = { onLevel(l) },
                            label = { Text(l.name) },
                        )
                    }
                }

                FilterSection(stringResource(Res.string.browse_filter_type), help = stringResource(Res.string.browse_filter_type_help)) {
                    EntryType.categories.forEach { t ->
                        FilterChip(
                            selected = t in filter.types,
                            onClick = { onType(t) },
                            label = { Text(typeLabel(t)) },
                        )
                    }
                }

                FilterSection(stringResource(Res.string.browse_filter_region)) {
                    listOf(Region.France, Region.Quebec).forEach { r ->
                        FilterChip(
                            selected = r in filter.regions,
                            onClick = { onRegion(r) },
                            label = { Text(regionLabel(r)) },
                        )
                    }
                }

                HorizontalDivider()

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        stringResource(Res.string.browse_also_include),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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

                Spacer(Modifier.height(4.dp))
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSection(title: String, help: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        help?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            content()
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

@Composable
private fun sortLabel(sort: BrowseSort) = stringResource(
    when (sort) {
        BrowseSort.BestMatch -> Res.string.browse_sort_best
        BrowseSort.Level -> Res.string.browse_sort_level
        BrowseSort.Alphabetical -> Res.string.browse_sort_az
        BrowseSort.Status -> Res.string.browse_sort_status
    },
)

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

/** Width from which Browse shows the word beside the list: Material's expanded window size. */
private val TWO_PANE_WIDTH = 840.dp

/** The list's width beside a word, enough for a word, its meaning and its level. */
private val LIST_PANE_WIDTH = 400.dp

/** A list row, tinted while its word is the one shown beside the list. */
@Composable
private fun rowColors(selected: Boolean) =
    if (selected) ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else ListItemDefaults.colors()

@Composable
private fun OwnViewModels(content: @Composable () -> Unit) {
    val owner = remember {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner, content = content)
}
