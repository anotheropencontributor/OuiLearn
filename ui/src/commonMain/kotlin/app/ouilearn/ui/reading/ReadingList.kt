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

package app.ouilearn.ui.reading

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.reading.Culture
import app.ouilearn.core.reading.Joke
import app.ouilearn.core.reading.KnownWords
import app.ouilearn.core.reading.ReadingFilter
import app.ouilearn.core.reading.ReadingForm
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.reading.ReadingLength
import app.ouilearn.core.reading.ReadingLibrary
import app.ouilearn.core.reading.ReadingSort
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.reading.ReadingTheme
import app.ouilearn.core.reading.from
import app.ouilearn.data.DataServices
import app.ouilearn.data.ReadingPosition
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.CHOSEN_OUTLINE
import app.ouilearn.ui.components.ChipRows
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.ChoiceMenu
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LazyGridScrollCueBox
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PanelButtons
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.PlaceRow
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.SearchDoor
import app.ouilearn.ui.components.SheetTitle
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.TitledMargins
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.keyAtTop
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.components.moving
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberRowMotion
import app.ouilearn.ui.components.rowKey
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.sheetEnd
import app.ouilearn.ui.components.shownAtFirst
import app.ouilearn.ui.components.studyToday
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_continue
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.browse_filters_count
import app.ouilearn.ui.res.culture_title
import app.ouilearn.ui.res.lessons_your_level
import app.ouilearn.ui.res.listen_unfinished
import app.ouilearn.ui.res.own_add
import app.ouilearn.ui.res.own_none
import app.ouilearn.ui.res.own_texts
import app.ouilearn.ui.res.reading_card_original
import app.ouilearn.ui.res.reading_card_retold
import app.ouilearn.ui.res.reading_card_written
import app.ouilearn.ui.res.reading_continue
import app.ouilearn.ui.res.reading_filters
import app.ouilearn.ui.res.reading_filters_clear
import app.ouilearn.ui.res.reading_form_essay
import app.ouilearn.ui.res.reading_form_everyday
import app.ouilearn.ui.res.reading_form_fable
import app.ouilearn.ui.res.reading_form_law
import app.ouilearn.ui.res.reading_form_letter
import app.ouilearn.ui.res.reading_form_novel
import app.ouilearn.ui.res.reading_form_play
import app.ouilearn.ui.res.reading_form_poem
import app.ouilearn.ui.res.reading_form_press
import app.ouilearn.ui.res.reading_form_song
import app.ouilearn.ui.res.reading_form_speech
import app.ouilearn.ui.res.reading_form_story
import app.ouilearn.ui.res.reading_form_tale
import app.ouilearn.ui.res.reading_from_france
import app.ouilearn.ui.res.reading_from_quebec
import app.ouilearn.ui.res.reading_group_form
import app.ouilearn.ui.res.reading_group_from
import app.ouilearn.ui.res.reading_group_kind
import app.ouilearn.ui.res.reading_group_length
import app.ouilearn.ui.res.reading_group_theme
import app.ouilearn.ui.res.reading_kind_original
import app.ouilearn.ui.res.reading_kind_retold
import app.ouilearn.ui.res.reading_kind_written
import app.ouilearn.ui.res.reading_length_long
import app.ouilearn.ui.res.reading_length_short
import app.ouilearn.ui.res.reading_level_progress
import app.ouilearn.ui.res.reading_level_shown
import app.ouilearn.ui.res.reading_matches
import app.ouilearn.ui.res.reading_more_unfinished
import app.ouilearn.ui.res.reading_next_up
import app.ouilearn.ui.res.reading_no_match
import app.ouilearn.ui.res.reading_order
import app.ouilearn.ui.res.reading_page_of
import app.ouilearn.ui.res.reading_pages
import app.ouilearn.ui.res.reading_paragraph_of
import app.ouilearn.ui.res.reading_read
import app.ouilearn.ui.res.reading_read_it
import app.ouilearn.ui.res.reading_sort_author
import app.ouilearn.ui.res.reading_sort_shortest
import app.ouilearn.ui.res.reading_sort_suggested
import app.ouilearn.ui.res.reading_sort_year
import app.ouilearn.ui.res.reading_tag_quebec
import app.ouilearn.ui.res.reading_theme_culture
import app.ouilearn.ui.res.reading_theme_everyday
import app.ouilearn.ui.res.reading_theme_ideas
import app.ouilearn.ui.res.reading_theme_literature
import app.ouilearn.ui.res.reading_theme_rights
import app.ouilearn.ui.res.reading_unread_only
import app.ouilearn.ui.res.sidebar_search
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.today.knownWhy
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

data class ReadingListUi(
    val texts: List<ReadingText>,
    val level: Level,
    val region: Region,
    /** The texts the learner added, the last one first. */
    val own: List<ReadingText>,
    /** How many words of each text at a beginner's level they know, by its ID. */
    val known: Map<String, KnownWords>,
    val jokes: List<Joke>,
    val cultureOpen: Boolean,
)

class ReadingListViewModel(private val data: DataServices) : ViewModel() {
    private val _state = MutableStateFlow<ReadingListUi?>(null)

    /** Null until the texts and the learner's level are read, so that the list never starts at another level. */
    val state: StateFlow<ReadingListUi?> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val texts = data.content.reading().texts
            val jokes = data.content.jokes().jokes
            combine(
                data.settings.settings.map { Triple(it.startLevel, it.region, it.cultureOpen) }.distinctUntilChanged(),
                data.texts.observe(),
                data.lastActivity.knownInTexts,
            ) { (level, region, cultureOpen), own, known ->
                ReadingListUi(texts, level, region, own, known, jokes, cultureOpen)
            }.collect { _state.value = it }
        }
    }

    fun openCulture(open: Boolean) {
        viewModelScope.launch { data.settings.update { it.copy(cultureOpen = open) } }
    }

    /** Words studied since the last visit change which text fits a beginner best. */
    fun refresh() {
        viewModelScope.launch { data.countKnownInTexts() }
    }
}

/**
 * The texts to read, one level at a time, narrowed by filters, with the one to go on with first: one
 * left halfway, or the next at the learner's level. On a wide screen the texts sit side by side, and
 * from desktop widths the filters stay open in a column of their own. With [listen] the page is about
 * hearing them, and says so on its button. The learner's own texts stand above the app's, and
 * [onAdd] adds one. [onCulture] opens the page about culture, whose next text and joke then wait in a bar here.
 */
@Composable
fun ReadingList(onSearch: () -> Unit, onOpen: (String) -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier, listen: Boolean = false, onAdd: (() -> Unit)? = null, onCulture: (() -> Unit)? = null) {
    val vm = appViewModel { ReadingListViewModel(it) }
    LaunchedEffect(Unit) { vm.refresh() }
    val loaded by vm.state.collectAsStateWithLifecycle()
    // Listening opens as a page of its own, which slides in once there is something on it.
    if (listen) ComeInWith(ready = loaded != null)
    val ui = loaded ?: return Box(modifier) { StillReading(contentPadding) }
    val container = appContainer()
    val totals by container.activityProgress.totals.collectAsStateWithLifecycle()
    val positions by container.readingPositions.current.collectAsStateWithLifecycle()
    val read = totals.readingsDone

    // Under a key, since what was saved comes back whatever its inputs are, as after a new level chosen in Settings.
    var shownLevel by key(ui.level.name) { rememberSaveable { mutableStateOf(ui.level.name) } }
    // Each choice is kept as one string so it survives rotation and process death.
    var choices by rememberSaveable { mutableStateOf("") }
    val filter = decodeFilter(choices).copy(level = Level.valueOf(shownLevel))
    fun change(next: ReadingFilter) { choices = encodeFilter(next) }

    val atLevel = remember(ui.texts, shownLevel) { ui.texts.filter { it.level.name == shownLevel } }
    val browsing = filter.count == 0
    val unfinished = remember(ui.texts, ui.own, positions, read) {
        ReadingLibrary.unfinished(ui.own + ui.texts, container.readingPositions.unfinished(read), positions.keys, read)
    }
    val mostKnown = remember(ui, read) { ReadingLibrary.mostKnown(ui.texts, ui.level, read, ui.region, ui.known).firstOrNull() }
    val next = (mostKnown ?: ReadingLibrary.next(ui.texts, ui.level, read, ui.region))?.takeIf { it.level.name == shownLevel }
    val first = if (browsing) unfinished.firstOrNull() ?: next else null
    var allUnfinished by rememberSaveable { mutableStateOf(false) }
    val others = if (browsing) unfinished.drop(1).let { if (allUnfinished) it else it.take(shownAtFirst(it.size, UNFINISHED_ROWS)) } else emptyList()
    // What stands above isn't in the list a second time.
    val culture = if (browsing && onCulture != null) remember(ui.texts, ui.level, ui.region, read, first, others) {
        val taken = (others + listOfNotNull(first)).mapTo(HashSet()) { it.id }
        Culture.next(ui.texts, ui.level, read + taken, ui.region)
    } else null
    val today = studyToday()
    val jokes = remember(ui.jokes, ui.level, today) { Culture.jokes(ui.jokes, ui.level, today) }
    val above = remember(first, others, culture) { (others + listOfNotNull(first, culture)).mapTo(HashSet()) { it.id } }
    val shown = remember(ui.texts, filter, read, above) { ReadingLibrary.apply(ui.texts, filter, read).filter { it.id !in above } }
    // The filters are about the app's texts, of which much more is known.
    val own = if (browsing) ui.own.filter { it.id !in above } else emptyList()
    var filtersOpen by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = LocalWideLayout.current
        // From desktop widths the filters stay open beside the list.
        val side = wide && maxWidth >= SIDE_FILTERS_FROM
        val direction = LocalLayoutDirection.current
        val listWidth = maxWidth - (if (side) SIDE_FILTERS_WIDTH else 0.dp) - contentPadding.calculateStartPadding(direction) - contentPadding.calculateEndPadding(direction)
        // As many as GridCells.Adaptive fits.
        val columns = if (wide) ((listWidth + CARD_GAP) / (CARD_MIN_WIDTH + CARD_GAP)).toInt().coerceAtLeast(1) else 1
        Row(Modifier.fillMaxSize()) {
            if (side) {
                val sideScroll = rememberScrollState()
                ScrollCueBox(sideScroll, MaterialTheme.colorScheme.background, Modifier.width(SIDE_FILTERS_WIDTH).fillMaxHeight()) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(sideScroll)
                            .padding(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 16.dp),
                    ) {
                        FiltersHeader(filter, MaterialTheme.typography.titleMedium, ::change)
                        FilterGroups(filter, ui.texts, ::change, Modifier.padding(top = 4.dp))
                    }
                }
            }
            val listState = rememberLazyGridState()
            val atTop = listState.keyAtTop(columns)
            ScrollToTopOnReselect(listState)
            // A filter or a level moves the texts that stay and fades the rest, as in Browse, rather
            // than swapping the whole list in one frame.
            var barHeight by remember { mutableIntStateOf(0) }
            var barMoves by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                snapshotFlow { barHeight }.collectLatest {
                    delay(BAR_SETTLES_MS)
                    barMoves = false
                }
            }
            val motion = rememberRowMotion()?.let { if (barMoves) it.riding else it }
            LazyGridScrollCueBox(
                state = listState,
                fadeColor = MaterialTheme.colorScheme.background,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                bottomInset = LocalTabBarClearance.current,
            ) {
                LazyVerticalGrid(
                    columns = if (wide) GridCells.Adaptive(CARD_MIN_WIDTH) else GridCells.Fixed(1),
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    verticalArrangement = Arrangement.spacedBy(CARD_GAP),
                    horizontalArrangement = Arrangement.spacedBy(CARD_GAP),
                ) {
                    // Some say more than others, so a row of them is given one height.
                    fun cards(texts: List<ReadingText>) = items(texts.chunked(columns), key = { row -> row.rowKey(atTop) { it.id } }, span = { FullLine() }) { row ->
                        Row(moving(motion).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(CARD_GAP)) {
                            for (text in row) ReadingCard(text, read = text.id in read, position = positions[text.id], Modifier.weight(1f).fillMaxHeight()) { onOpen(text.id) }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    item(key = TOP_ROW, span = FullLine) {
                        Row(moving(motion), horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                            SearchDoor(stringResource(Res.string.sidebar_search), onSearch, Modifier.weight(1f), oneLine = true)
                            LevelButton(Level.valueOf(shownLevel), ui.level) { shownLevel = it.name }
                            if (!side) FiltersButton(filter.count) { filtersOpen = true }
                        }
                    }
                    if (first != null) {
                        item(key = "first-${first.id}", span = FullLine) {
                            FirstText(first, positions[first.id].takeIf { first in unfinished }, ui.known[first.id].takeIf { first == mostKnown }, listen, moving(motion)) { onOpen(first.id) }
                        }
                    }
                    if (others.isNotEmpty()) {
                        item(key = "unfinished", span = FullLine) {
                            Column(moving(motion).bleed(PLACE_INSET)) {
                                others.forEachIndexed { i, text ->
                                    if (i > 0) PlaceDivider()
                                    PlaceRow(null, fr(text.title), positions[text.id]?.let { placeIn(text, it) }, { onOpen(text.id) }, french = true)
                                }
                                val rest = unfinished.size - 1 - others.size
                                if (rest > 0) {
                                    TextButton(onClick = { allUnfinished = true }, contentPadding = PaddingValues(horizontal = PLACE_INSET), modifier = Modifier.heightIn(min = 48.dp)) {
                                        Text(pluralStringResource(Res.plurals.reading_more_unfinished, rest, rest))
                                    }
                                }
                            }
                        }
                    }
                    if (browsing && onCulture != null) {
                        item(key = CULTURE_ROW, span = FullLine) { CulturePart(culture, jokes, ui.cultureOpen, vm::openCulture, onOpen, onCulture, moving(motion).onSizeChanged {
                            if (barHeight != 0) barMoves = true
                            barHeight = it.height
                        }) }
                    }
                    if (browsing && (own.isNotEmpty() || onAdd != null)) {
                        item(key = OWN_ROW, span = FullLine) { OwnHeader(ui.own.isEmpty(), onAdd, moving(motion)) }
                        cards(own)
                    }
                    item(key = LEVEL_ROW, span = FullLine) {
                        LevelHeader(Level.valueOf(shownLevel), atLevel, read, matches = if (browsing) null else shown.size, moving(motion))
                    }
                    cards(shown)
                    if (shown.isEmpty() && !browsing) {
                        item(span = FullLine) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stringResource(Res.string.reading_no_match), style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = { change(filter.cleared()) }) { Text(stringResource(Res.string.reading_filters_clear)) }
                            }
                        }
                    }
                }
            }
        }
    }
    if (filtersOpen) FilterSheet(filter, ui.texts, ::change, onDismiss = { filtersOpen = false })
}

/** How many texts left halfway show under the first one, so that the list still starts on a phone's first screen. */
private const val UNFINISHED_ROWS = 2

/** The narrowest a text's card gets in the grid on a wide layout. */
private val CARD_MIN_WIDTH = 300.dp
private val CARD_GAP = 12.dp

/** Once the bar about culture has kept its height this long, it is done opening or closing. */
private const val BAR_SETTLES_MS = 100L

/** From this width the filters stay open in a column beside the texts. */
private val SIDE_FILTERS_FROM = 960.dp
private val SIDE_FILTERS_WIDTH = 280.dp

private val FullLine: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

// Keys of the library's fixed rows; texts are keyed by their ids, which have no colon.
private const val TOP_ROW = "row:top"
private const val CULTURE_ROW = "row:culture"
private const val OWN_ROW = "row:own"
private const val LEVEL_ROW = "row:level"

/** The level the list shows, which opens a menu of all six. */
@Composable
private fun LevelButton(level: Level, yours: Level, onPick: (Level) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val named = stringResource(Res.string.reading_level_shown, level.name)
    Box {
        FilledTonalButton(
            onClick = { open = true },
            shape = MaterialTheme.shapes.medium,
            border = panelOutline(),
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.m),
            modifier = Modifier.heightIn(min = TOP_ROW_HEIGHT).semantics { contentDescription = named },
        ) {
            Text(level.name, softWrap = false)
            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.padding(start = 4.dp).size(18.dp))
        }
        val yourLevel = stringResource(Res.string.lessons_your_level)
        ChoiceMenu(
            expanded = open,
            onDismissRequest = { open = false },
            options = Level.entries,
            selected = level,
            label = { it.name },
            onSelect = onPick,
            help = { if (it == yours) "${levelTitle(it)} · $yourLevel" else levelTitle(it) },
        )
    }
}

/** Opens the filters. With [count] on it has the colour of a choice, and says how many. */
@Composable
private fun FiltersButton(count: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = if (count > 0) stringResource(Res.string.browse_filters_count, count) else stringResource(Res.string.reading_filters)
    Tip(label) {
        OutlinedButton(
            onClick = onClick,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (count > 0) colors.secondaryContainer else Color.Transparent,
                contentColor = if (count > 0) colors.onSecondaryContainer else colors.onSurfaceVariant,
            ),
            border = if (count > 0) BorderStroke(CHOSEN_OUTLINE, colors.primary) else BorderStroke(1.dp, colors.outlineVariant),
            contentPadding = PaddingValues(horizontal = Spacing.m),
            modifier = Modifier.heightIn(min = TOP_ROW_HEIGHT).widthIn(min = TOP_ROW_HEIGHT).semantics { contentDescription = label },
        ) {
            Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(24.dp))
            if (count > 0) Text(count.toString(), Modifier.padding(start = 4.dp))
        }
    }
}

/** As tall as the search beside them. */
private val TOP_ROW_HEIGHT = 56.dp

/** The text to go on with: one left halfway, at its [position], or the next at the learner's level. */
@Composable
private fun FirstText(text: ReadingText, position: ReadingPosition?, known: KnownWords?, listen: Boolean, modifier: Modifier, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.primaryContainer, contentColor = colors.onPrimaryContainer, shape = MaterialTheme.shapes.large, border = panelOutline(), modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(TitledMargins), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(
                    when {
                        position == null -> Res.string.reading_next_up
                        listen -> Res.string.listen_unfinished
                        else -> Res.string.reading_continue
                    },
                ),
                style = MaterialTheme.typography.labelLarge,
            )
            Column {
                Text(
                    saidInFrench(fr(text.title)),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current),
                    modifier = Modifier.semantics { heading() },
                )
                if (text.titleEn.isNotEmpty() && text.titleEn != text.title) Text(en(text.titleEn), style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                if (position != null) placeIn(text, position) else "${stringResource(text.sort)} · ${cardMeta(text)}",
                style = MaterialTheme.typography.bodySmall,
            )
            if (position == null && known != null) Text(knownWhy(known), style = MaterialTheme.typography.bodyMedium)
            PanelButtons(Modifier.padding(top = Spacing.s)) {
                Button(onClick = onOpen, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(
                        stringResource(
                            when {
                                listen -> Res.string.action_listen
                                position != null -> Res.string.action_continue
                                else -> Res.string.reading_read_it
                            },
                        ),
                    )
                }
            }
        }
    }
}

/** Where a text was left: « Page 2 of 5 », or the paragraph in one without pages. */
@Composable
private fun placeIn(text: ReadingText, position: ReadingPosition): String {
    val (at, of) = steps(text, position)
    return stringResource(if (text.paged) Res.string.reading_page_of else Res.string.reading_paragraph_of, at, of)
}

private fun steps(text: ReadingText, position: ReadingPosition): Pair<Int, Int> {
    val of = if (text.paged) text.pages.size else text.paragraphs.size
    return ((if (text.paged) position.page else position.paragraph) + 1).coerceIn(1, of) to of
}

/** The heading over the learner's own texts, with the button to add one, and what it is for while there is [none]. */
@Composable
private fun OwnHeader(none: Boolean, onAdd: (() -> Unit)?, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(top = Spacing.s)) {
        // The button is taller than the heading. What that adds under the row is taken off, so the texts stand as close as in the other groups.
        val extra = with(LocalDensity.current) { if (onAdd == null) 0.dp else ((48.dp - MaterialTheme.typography.titleMedium.lineHeight.toDp()) / 2).coerceAtLeast(0.dp) }
        EndOrUnder(
            end = {
                if (onAdd != null) {
                    TextButton(onClick = onAdd, shape = MaterialTheme.shapes.extraSmall, contentPadding = PaddingValues(horizontal = Spacing.s), modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.padding(end = Spacing.s).size(20.dp))
                        Text(stringResource(Res.string.own_add))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().layout { measurable, constraints ->
                val row = measurable.measure(constraints)
                layout(row.width, (row.height - extra.roundToPx()).coerceAtLeast(0)) { row.place(0, 0) }
            },
            under = 0.dp,
            reach = Spacing.s,
        ) { GroupHeading(stringResource(Res.string.own_texts)) }
        if (none) Text(stringResource(Res.string.own_none), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** What the level stands for, and how many of its texts are read, or how many the filters let through. */
@Composable
private fun LevelHeader(level: Level, texts: List<ReadingText>, read: Set<String>, matches: Int?, modifier: Modifier) {
    val done = texts.count { it.id in read }
    Column(modifier.fillMaxWidth().padding(top = Spacing.s), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EndOrUnder(
            end = {
                Text(
                    if (matches != null) pluralStringResource(Res.plurals.reading_matches, matches, matches)
                    else pluralStringResource(Res.plurals.reading_level_progress, done, done, texts.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        ) { GroupHeading(levelTitle(level)) }
        if (matches == null) {
            LinearProgressIndicator(
                progress = { done.toFloat() / texts.size.coerceAtLeast(1) },
                // The numbers beside the title say it already.
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun FilterSheet(filter: ReadingFilter, texts: List<ReadingText>, onChange: (ReadingFilter) -> Unit, onDismiss: () -> Unit) {
    AppSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.reading_filters),
        heading = { FiltersHeader(filter, MaterialTheme.typography.titleLarge, onChange) },
        fullHeight = true,
    ) {
        val scroll = rememberScrollState()
        ScrollCueBox(scroll, MaterialTheme.colorScheme.surfaceContainerLow, Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(start = 24.dp, end = 24.dp, bottom = sheetEnd())) {
                SheetTitle()
                FilterGroups(filter, texts, onChange, Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** The filter groups, where several can be picked, and the list's order. Only the forms some text has are offered. */
@Composable
private fun FilterGroups(filter: ReadingFilter, texts: List<ReadingText>, onChange: (ReadingFilter) -> Unit, modifier: Modifier = Modifier) {
    val forms = ReadingForm.entries.filter { f -> texts.any { it.form == f } }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ChoiceChip(
            selected = filter.unreadOnly,
            onClick = { onChange(filter.copy(unreadOnly = !filter.unreadOnly)) },
            label = { Text(stringResource(Res.string.reading_unread_only)) },
        )
        Group(Res.string.reading_group_kind, ReadingKind.entries, filter.kinds, { it.label }) { onChange(filter.copy(kinds = it)) }
        Group(Res.string.reading_group_form, forms, filter.forms, { it.label }) { onChange(filter.copy(forms = it)) }
        Group(Res.string.reading_group_theme, ReadingTheme.entries, filter.themes, { it.label }) { onChange(filter.copy(themes = it)) }
        Group(Res.string.reading_group_from, listOf(Region.France, Region.Quebec), filter.regions, { it.fromLabel }) { onChange(filter.copy(regions = it)) }
        Group(Res.string.reading_group_length, ReadingLength.entries, filter.lengths, { it.label }) { onChange(filter.copy(lengths = it)) }
        Group(Res.string.reading_order, ReadingSort.entries, setOf(filter.sort), { it.label }) { picked -> onChange(filter.copy(sort = (picked - filter.sort).firstOrNull() ?: filter.sort)) }
    }
}

/**
 * The filters' title, with Clear all beside it once a filter is on. The row keeps one height either
 * way: a sheet as tall as its content would otherwise jump when the first filter is picked.
 */
@Composable
private fun FiltersHeader(filter: ReadingFilter, style: TextStyle, onChange: (ReadingFilter) -> Unit) {
    EndOrUnder(
        end = {
            if (filter.count > 0) {
                TextButton(onClick = { onChange(filter.cleared()) }) { Text(stringResource(Res.string.reading_filters_clear)) }
            }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(stringResource(Res.string.reading_filters), style = style, modifier = Modifier.semantics { heading() })
    }
}

@Composable
private fun <T> Group(title: StringResource, options: List<T>, chosen: Set<T>, label: (T) -> StringResource, onChange: (Set<T>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
        ChipRows {
            options.forEach { o ->
                val on = o in chosen
                ChoiceChip(selected = on, onClick = { onChange(if (on) chosen - o else chosen + o) }, label = { Text(stringResource(label(o))) })
            }
        }
    }
}

/**
 * A text in the library: its title in French and English, then one line with tags for its form,
 * Québec and its pages, whose it is and how long. A text read has a tick, one left halfway a ring
 * that shows how far in, and one not started nothing.
 */
@Composable
private fun ReadingCard(text: ReadingText, read: Boolean, position: ReadingPosition?, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Panel(onClick = onClick, modifier = modifier) {
        Row(Modifier.padding(TitledMargins).fillMaxHeight(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            // The tags of cards side by side stand level, at the foot of each.
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(saidInFrench(fr(text.title)), style = MaterialTheme.typography.titleMedium.copy(fontFamily = LocalCardFont.current))
                    if (text.titleEn.isNotEmpty() && text.titleEn != text.title) Text(en(text.titleEn), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                if (text.own != null) Text(ownMeta(text), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                else TagsAndMeta(Modifier.padding(top = 8.dp)) {
                    Tag(stringResource(text.sort), colors.secondaryContainer, colors.onSecondaryContainer)
                    if (text.region == Region.Quebec) Tag(stringResource(Res.string.reading_tag_quebec), colors.surfaceContainerHighest, colors.onSurfaceVariant)
                    if (text.paged) {
                        val pages = text.pages.size
                        Tag(pluralStringResource(Res.plurals.reading_pages, pages, pages), colors.surfaceContainerHighest, colors.onSurfaceVariant)
                    }
                    Text(cardMeta(text), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
            }
            if (read) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = stringResource(Res.string.reading_read), tint = colors.primary)
            } else if (position != null) {
                val where = placeIn(text, position)
                val (at, of) = steps(text, position)
                CircularProgressIndicator(
                    progress = { at.toFloat() / of },
                    modifier = Modifier.size(28.dp).semantics { contentDescription = where },
                    strokeWidth = 3.dp,
                )
            }
        }
    }
}

/** The tags of a card and the words after them, on as many lines as they need. A FlowRow can tell a row of cards one line too few. */
@Composable
internal fun TagsAndMeta(modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, room ->
        val gap = 8.dp.roundToPx()
        val lines = mutableListOf(mutableListOf<Placeable>())
        var used = 0
        measurables.forEach {
            val width = minOf(it.maxIntrinsicWidth(Constraints.Infinity), room.maxWidth)
            if (used > 0 && used + width > room.maxWidth) {
                lines += mutableListOf<Placeable>()
                used = 0
            }
            lines.last() += it.measure(Constraints(maxWidth = width))
            used += width + gap
        }
        val heights = lines.map { line -> line.maxOfOrNull { it.height } ?: 0 }
        val between = 4.dp.roundToPx()
        val widest = lines.maxOf { line -> line.sumOf { it.width + gap } } - gap
        layout(room.constrainWidth(widest), heights.sum() + between * (lines.size - 1)) {
            var y = 0
            lines.forEachIndexed { i, line ->
                var x = 0
                line.forEach {
                    it.placeRelative(x, y + (heights[i] - it.height) / 2)
                    x += it.width + gap
                }
                y += heights[i] + between
            }
        }
    }
}

/** « Verlaine, 1866 · 2 min », « After La Fontaine, 1668 · 3 min » for a retelling, or the minutes alone. */
@Composable
internal fun cardMeta(text: ReadingText): String = when (text.kind) {
    ReadingKind.Retold -> stringResource(Res.string.reading_card_retold, fr(text.author), text.year, text.minutes)
    ReadingKind.Original -> stringResource(Res.string.reading_card_original, fr(text.author), text.year, text.minutes)
    ReadingKind.Written -> stringResource(Res.string.reading_card_written, text.minutes)
}

/** What sort of text it is, on its card. One about culture says so, since that is why it is picked. */
private val ReadingText.sort: StringResource
    get() = if (culture != null) Res.string.culture_title else form.label

internal val ReadingForm.label: StringResource
    get() = when (this) {
        ReadingForm.Fable -> Res.string.reading_form_fable
        ReadingForm.Tale -> Res.string.reading_form_tale
        ReadingForm.Story -> Res.string.reading_form_story
        ReadingForm.Novel -> Res.string.reading_form_novel
        ReadingForm.Poem -> Res.string.reading_form_poem
        ReadingForm.Song -> Res.string.reading_form_song
        ReadingForm.Play -> Res.string.reading_form_play
        ReadingForm.Letter -> Res.string.reading_form_letter
        ReadingForm.Speech -> Res.string.reading_form_speech
        ReadingForm.Essay -> Res.string.reading_form_essay
        ReadingForm.Law -> Res.string.reading_form_law
        ReadingForm.Press -> Res.string.reading_form_press
        ReadingForm.Everyday -> Res.string.reading_form_everyday
    }

private val ReadingKind.label: StringResource
    get() = when (this) {
        ReadingKind.Retold -> Res.string.reading_kind_retold
        ReadingKind.Original -> Res.string.reading_kind_original
        ReadingKind.Written -> Res.string.reading_kind_written
    }

private val ReadingTheme.label: StringResource
    get() = when (this) {
        ReadingTheme.Literature -> Res.string.reading_theme_literature
        ReadingTheme.Ideas -> Res.string.reading_theme_ideas
        ReadingTheme.Rights -> Res.string.reading_theme_rights
        ReadingTheme.Everyday -> Res.string.reading_theme_everyday
        ReadingTheme.Culture -> Res.string.reading_theme_culture
    }

private val Region.fromLabel: StringResource
    get() = if (this == Region.Quebec) Res.string.reading_from_quebec else Res.string.reading_from_france

private val ReadingLength.label: StringResource
    get() = when (this) {
        ReadingLength.Short -> Res.string.reading_length_short
        ReadingLength.Long -> Res.string.reading_length_long
    }

private val ReadingSort.label: StringResource
    get() = when (this) {
        ReadingSort.Suggested -> Res.string.reading_sort_suggested
        ReadingSort.Shortest -> Res.string.reading_sort_shortest
        ReadingSort.Author -> Res.string.reading_sort_author
        ReadingSort.Year -> Res.string.reading_sort_year
    }

/** The filter's choices as one line, « kinds|forms|themes|regions|lengths|unread|sort », for saved state. */
internal fun encodeFilter(f: ReadingFilter): String = listOf(
    f.kinds.joinToString(",") { it.name },
    f.forms.joinToString(",") { it.name },
    f.themes.joinToString(",") { it.name },
    f.regions.joinToString(",") { it.name },
    f.lengths.joinToString(",") { it.name },
    if (f.unreadOnly) "1" else "",
    f.sort.name,
).joinToString("|")

internal fun decodeFilter(s: String): ReadingFilter {
    val parts = s.split('|')
    fun <T> set(i: Int, of: (String) -> T?): Set<T> = parts.getOrNull(i).orEmpty().split(',').mapNotNull { if (it.isEmpty()) null else of(it) }.toSet()
    return ReadingFilter(
        kinds = set(0) { n -> ReadingKind.entries.firstOrNull { it.name == n } },
        forms = set(1) { n -> ReadingForm.entries.firstOrNull { it.name == n } },
        themes = set(2) { n -> ReadingTheme.entries.firstOrNull { it.name == n } },
        regions = set(3) { n -> Region.entries.firstOrNull { it.name == n } },
        lengths = set(4) { n -> ReadingLength.entries.firstOrNull { it.name == n } },
        unreadOnly = parts.getOrNull(5) == "1",
        sort = ReadingSort.entries.firstOrNull { it.name == parts.getOrNull(6) } ?: ReadingSort.Suggested,
    )
}
