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

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.reading.ReadingFilter
import app.ouilearn.core.reading.ReadingForm
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.reading.ReadingLength
import app.ouilearn.core.reading.ReadingLibrary
import app.ouilearn.core.reading.ReadingSort
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.reading.ReadingTheme
import app.ouilearn.core.reading.from
import app.ouilearn.core.reading.length
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.ReadingPosition
import app.ouilearn.data.SettingsRepository
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.ChoiceMenu
import app.ouilearn.ui.components.LazyGridScrollCueBox
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.SearchHint
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.lessons_your_level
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
import app.ouilearn.ui.res.reading_intro
import app.ouilearn.ui.res.reading_kind_original
import app.ouilearn.ui.res.reading_kind_retold
import app.ouilearn.ui.res.reading_kind_written
import app.ouilearn.ui.res.reading_length_long
import app.ouilearn.ui.res.reading_length_short
import app.ouilearn.ui.res.reading_level_progress
import app.ouilearn.ui.res.reading_mark_read_named
import app.ouilearn.ui.res.reading_mark_unread_named
import app.ouilearn.ui.res.reading_matches
import app.ouilearn.ui.res.reading_next_up
import app.ouilearn.ui.res.reading_no_match
import app.ouilearn.ui.res.reading_page_of
import app.ouilearn.ui.res.reading_pages
import app.ouilearn.ui.res.reading_read
import app.ouilearn.ui.res.reading_search
import app.ouilearn.ui.res.reading_search_every_level
import app.ouilearn.ui.res.reading_sort
import app.ouilearn.ui.res.reading_sort_author
import app.ouilearn.ui.res.reading_sort_shortest
import app.ouilearn.ui.res.reading_sort_suggested
import app.ouilearn.ui.res.reading_sort_year
import app.ouilearn.ui.res.reading_tag_quebec
import app.ouilearn.ui.res.reading_theme_everyday
import app.ouilearn.ui.res.reading_theme_ideas
import app.ouilearn.ui.res.reading_theme_literature
import app.ouilearn.ui.res.reading_theme_rights
import app.ouilearn.ui.res.reading_unread_only
import app.ouilearn.ui.res.settings_search_clear
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.animSpring
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

data class ReadingListUi(val texts: List<ReadingText> = emptyList(), val level: Level = Level.A1, val region: Region = Region.France)

class ReadingListViewModel(
    private val content: ContentRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(ReadingListUi())
    val state: StateFlow<ReadingListUi> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val texts = content.reading().texts
            settingsRepo.settings.map { it.startLevel to it.region }.distinctUntilChanged().collect { (level, region) ->
                _state.value = ReadingListUi(texts, level, region)
            }
        }
    }
}

/**
 * The Reading tab: the long texts in progress and the next one to read at the learner's level,
 * then one level at a time, narrowed by search and filters. On a wide screen the texts sit side by
 * side, and from desktop widths the filters stay open in a column of their own.
 */
@Composable
fun ReadingList(onOpen: (String) -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val vm = appViewModel { ReadingListViewModel(it.content, it.settings) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val container = appContainer()
    val activity = container.activityProgress
    val totals by activity.totals.collectAsStateWithLifecycle()
    val positions by container.readingPositions.current.collectAsStateWithLifecycle()
    val read = totals.readingsDone

    var shownLevel by rememberSaveable(ui.level) { mutableStateOf(ui.level.name) }
    var query by rememberSaveable { mutableStateOf("") }
    // Each choice is kept as one string so it survives rotation and process death.
    var choices by rememberSaveable { mutableStateOf("") }
    // A search looks through every level, so a title is found wherever it sits.
    val searching = query.isNotBlank()
    val filter = decodeFilter(choices).copy(level = if (searching) null else Level.valueOf(shownLevel), query = query)
    fun change(next: ReadingFilter) { choices = encodeFilter(next) }

    val shown = remember(ui.texts, filter, read) { ReadingLibrary.apply(ui.texts, filter, read) }
    val atLevel = remember(ui.texts, shownLevel) { ui.texts.filter { it.level.name == shownLevel } }
    val inProgress = ui.texts.filter { it.id in positions && it.id !in read }
    val next = ReadingLibrary.next(ui.texts.filter { it.id !in positions }, ui.level, read, ui.region)
    val browsing = query.isBlank() && filter.count == 0
    var filtersOpen by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = LocalWideLayout.current
        // From desktop widths the filters stay open beside the list.
        val side = wide && maxWidth >= SIDE_FILTERS_FROM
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
            ScrollToTopOnReselect(listState)
            // A filter, a level, or a search moves the texts that stay and fades the rest, as in Browse,
            // rather than swapping the whole list in one frame.
            val animate = LocalAnimations.current
            val fade = animSpring<Float>(stiffness = Spring.StiffnessMediumLow)
            val move = animSpring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)
            @Composable
            fun LazyGridItemScope.motion(): Modifier =
                if (animate) Modifier.animateItem(fadeInSpec = fade, placementSpec = move, fadeOutSpec = fade) else Modifier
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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(span = FullLine) {
                        Text(
                            stringResource(pointerWording(Res.string.reading_intro)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (browsing && inProgress.isNotEmpty()) {
                        item(span = FullLine) { SectionTitle(stringResource(Res.string.reading_continue)) }
                        items(inProgress, key = { "continue-${it.id}" }) { text ->
                            Box(motion()) {
                                ReadingCard(text, read = false, position = positions[text.id], onMarkRead = { activity.markReading(text.id, it) }) { onOpen(text.id) }
                            }
                        }
                    }
                    if (browsing && next != null) {
                        item(span = FullLine) { SectionTitle(stringResource(Res.string.reading_next_up)) }
                        item(key = "next-${next.id}") {
                            Box(motion()) {
                                ReadingCard(next, read = false, position = null, onMarkRead = { activity.markReading(next.id, it) }) { onOpen(next.id) }
                            }
                        }
                    }
                    // Keyed, so the field keeps the keyboard when typing hides the rows above it.
                    item(key = SEARCH_ROW, span = FullLine) {
                        SearchField(query, onQuery = { query = it }, modifier = motion().padding(top = 8.dp))
                    }
                    item(key = LEVELS_ROW, span = FullLine) {
                        Row(motion().fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Level.entries.forEach { l ->
                                FilterChip(
                                    selected = !searching && l.name == shownLevel,
                                    onClick = {
                                        query = ""
                                        shownLevel = l.name
                                    },
                                    label = { Text(l.name) },
                                )
                            }
                        }
                    }
                    item(key = FILTERS_ROW, span = FullLine) {
                        Row(
                            motion().fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!side) {
                                FilterChip(
                                    selected = filter.count > 0,
                                    onClick = { filtersOpen = true },
                                    label = {
                                        val label = stringResource(Res.string.reading_filters)
                                        Text(if (filter.count > 0) "$label (${filter.count})" else label)
                                    },
                                )
                                FilterChip(
                                    selected = filter.unreadOnly,
                                    onClick = { change(filter.copy(unreadOnly = !filter.unreadOnly)) },
                                    label = { Text(stringResource(Res.string.reading_unread_only)) },
                                )
                            }
                            SortChip(filter.sort) { change(filter.copy(sort = it)) }
                        }
                    }
                    item(span = FullLine) {
                        if (searching) {
                            SearchHeader(shown.size)
                        } else {
                            LevelHeader(Level.valueOf(shownLevel), ui.level, atLevel, read, matches = if (browsing) null else shown.size)
                        }
                    }
                    items(shown, key = { it.id }) { text ->
                        Box(motion()) {
                            ReadingCard(
                                text,
                                read = text.id in read,
                                position = positions[text.id],
                                showLevel = searching,
                                onMarkRead = { activity.markReading(text.id, it) },
                            ) { onOpen(text.id) }
                        }
                    }
                    if (shown.isEmpty()) {
                        item(span = FullLine) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(stringResource(Res.string.reading_no_match), style = MaterialTheme.typography.bodyMedium)
                                if (filter.count > 0) {
                                    TextButton(onClick = { change(filter.cleared()) }) { Text(stringResource(Res.string.reading_filters_clear)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (filtersOpen) FilterSheet(filter, ui.texts, ::change, onDismiss = { filtersOpen = false })
}

/** The narrowest a text's card gets in the grid on a wide layout. */
private val CARD_MIN_WIDTH = 300.dp

/** From this width the filters stay open in a column beside the texts. */
private val SIDE_FILTERS_FROM = 960.dp
private val SIDE_FILTERS_WIDTH = 280.dp

private val FullLine: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

// Keys of the library's fixed rows; texts are keyed by their ids, which have no colon.
private const val SEARCH_ROW = "row:search"
private const val LEVELS_ROW = "row:levels"
private const val FILTERS_ROW = "row:filters"

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                val clear = stringResource(Res.string.settings_search_clear)
                Tip(clear) {
                    IconButton(onClick = { onQuery("") }) { Icon(Icons.Outlined.Close, contentDescription = clear) }
                }
            }
        },
        placeholder = { SearchHint(stringResource(Res.string.reading_search)) },
    )
}

@Composable
private fun SortChip(sort: ReadingSort, onSort: (ReadingSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = sort != ReadingSort.Suggested,
            onClick = { open = true },
            label = { Text(stringResource(Res.string.reading_sort, stringResource(sort.label))) },
        )
        ChoiceMenu(
            expanded = open,
            onDismissRequest = { open = false },
            options = ReadingSort.entries,
            selected = sort,
            label = { stringResource(it.label) },
            onSelect = onSort,
        )
    }
}

/** Over search results, which come from every level. */
@Composable
private fun SearchHeader(matches: Int) {
    Text(
        stringResource(Res.string.reading_search_every_level) + " · " + pluralStringResource(Res.plurals.reading_matches, matches, matches),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 4.dp).semantics { heading() },
    )
}

@Composable
private fun LevelHeader(level: Level, yours: Level, texts: List<ReadingText>, read: Set<String>, matches: Int?) {
    val done = texts.count { it.id in read }
    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${level.name} · ${levelTitle(level)}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (level == yours) {
                val colors = MaterialTheme.colorScheme
                Tag(stringResource(Res.string.lessons_your_level), colors.primaryContainer, colors.onPrimaryContainer)
            }
        }
        Text(
            pluralStringResource(Res.plurals.reading_level_progress, done, done, texts.size) +
                (matches?.let { " · " + pluralStringResource(Res.plurals.reading_matches, it, it) } ?: ""),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        LinearProgressIndicator(
            progress = { if (texts.isEmpty()) 0f else done.toFloat() / texts.size },
            modifier = Modifier.fillMaxWidth(),
            drawStopIndicator = {},
        )
    }
}

@Composable
private fun FilterSheet(filter: ReadingFilter, texts: List<ReadingText>, onChange: (ReadingFilter) -> Unit, onDismiss: () -> Unit) {
    AppSheet(onDismissRequest = onDismiss, fullHeight = true) {
        val scroll = rememberScrollState()
        ScrollCueBox(scroll, MaterialTheme.colorScheme.surfaceContainerLow, Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(start = 24.dp, end = 24.dp, bottom = 32.dp)) {
                FiltersHeader(filter, MaterialTheme.typography.titleLarge, onChange)
                FilterGroups(filter, texts, onChange, Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** The filter groups: only the forms some text has are offered, and every group lets several be picked. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroups(filter: ReadingFilter, texts: List<ReadingText>, onChange: (ReadingFilter) -> Unit, modifier: Modifier = Modifier) {
    val forms = ReadingForm.entries.filter { f -> texts.any { it.form == f } }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FilterChip(
            selected = filter.unreadOnly,
            onClick = { onChange(filter.copy(unreadOnly = !filter.unreadOnly)) },
            label = { Text(stringResource(Res.string.reading_unread_only)) },
        )
        Group(Res.string.reading_group_kind, ReadingKind.entries, filter.kinds, { it.label }) { onChange(filter.copy(kinds = it)) }
        Group(Res.string.reading_group_form, forms, filter.forms, { it.label }) { onChange(filter.copy(forms = it)) }
        Group(Res.string.reading_group_theme, ReadingTheme.entries, filter.themes, { it.label }) { onChange(filter.copy(themes = it)) }
        Group(Res.string.reading_group_from, listOf(Region.France, Region.Quebec), filter.regions, { it.fromLabel }) { onChange(filter.copy(regions = it)) }
        Group(Res.string.reading_group_length, ReadingLength.entries, filter.lengths, { it.label }) { onChange(filter.copy(lengths = it)) }
    }
}

/**
 * The filters' title, with Clear all beside it once a filter is on. The row keeps one height either
 * way: a sheet as tall as its content would otherwise jump when the first filter is picked.
 */
@Composable
private fun FiltersHeader(filter: ReadingFilter, style: TextStyle, onChange: (ReadingFilter) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(Res.string.reading_filters), style = style, modifier = Modifier.weight(1f, fill = false).semantics { heading() })
        if (filter.count > 0) {
            TextButton(onClick = { onChange(filter.cleared()) }) { Text(stringResource(Res.string.reading_filters_clear)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Group(title: StringResource, options: List<T>, chosen: Set<T>, label: (T) -> StringResource, onChange: (Set<T>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { o ->
                val on = o in chosen
                FilterChip(selected = on, onClick = { onChange(if (on) chosen - o else chosen + o) }, label = { Text(stringResource(label(o))) })
            }
        }
    }
}

/**
 * A text in the library: its title in French and English, then one line with tags for its form,
 * Québec and its pages, whose it is and how long, and the read check. A long text in progress
 * shows how far in it is.
 */
@Composable
internal fun ReadingCard(
    text: ReadingText,
    read: Boolean,
    position: ReadingPosition?,
    showLevel: Boolean = false,
    onMarkRead: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Panel(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(fr(text.title), style = MaterialTheme.typography.titleMedium.copy(fontFamily = LocalCardFont.current))
                Text(en(text.titleEn), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showLevel) Tag(text.level.name, colors.primaryContainer, colors.onPrimaryContainer)
                    Tag(stringResource(text.form.label), colors.secondaryContainer, colors.onSecondaryContainer)
                    if (text.region == Region.Quebec) Tag(stringResource(Res.string.reading_tag_quebec), colors.tertiaryContainer, colors.onTertiaryContainer)
                    if (text.paged) {
                        val pages = text.pages.size
                        Tag(pluralStringResource(Res.plurals.reading_pages, pages, pages), colors.surfaceContainerHighest, colors.onSurfaceVariant)
                    }
                    Text(cardMeta(text), style = MaterialTheme.typography.labelMedium, color = colors.primary)
                }
            }
            if (position != null && text.paged) {
                val pages = text.pages.size
                val page = (position.page + 1).coerceAtMost(pages)
                val where = stringResource(Res.string.reading_page_of, page, pages)
                CircularProgressIndicator(
                    progress = { page.toFloat() / pages },
                    modifier = Modifier.size(28.dp).semantics { contentDescription = where },
                    strokeWidth = 3.dp,
                )
            }
            val title = fr(text.title)
            val markLabel = stringResource(if (read) Res.string.reading_mark_unread_named else Res.string.reading_mark_read_named, title)
            Tip(stringResource(Res.string.reading_read)) {
                IconToggleButton(
                    checked = read,
                    onCheckedChange = onMarkRead,
                    modifier = Modifier.padding(end = 4.dp).semantics { contentDescription = markLabel },
                ) {
                    Icon(
                        if (read) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = if (read) colors.primary else colors.outline,
                    )
                }
            }
        }
    }
}

/** « Verlaine, 1866 · 2 min », « After La Fontaine, 1668 · 3 min » for a retelling, or the minutes alone. */
@Composable
internal fun cardMeta(text: ReadingText): String = when (text.kind) {
    ReadingKind.Retold -> stringResource(Res.string.reading_card_retold, text.author, text.year, text.minutes)
    ReadingKind.Original -> stringResource(Res.string.reading_card_original, text.author, text.year, text.minutes)
    ReadingKind.Written -> stringResource(Res.string.reading_card_written, text.minutes)
}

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
