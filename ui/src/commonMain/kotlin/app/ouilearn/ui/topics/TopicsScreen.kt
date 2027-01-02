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

package app.ouilearn.ui.topics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Topic
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.db.TopicCount
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.ListBesidePage
import app.ouilearn.ui.components.OpenRowStaysInView
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.StartedBar
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TILE_GAP
import app.ouilearn.ui.components.TabPageList
import app.ouilearn.ui.components.Tile
import app.ouilearn.ui.components.TileGrid
import app.ouilearn.ui.components.TileGridRow
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.pressInList
import app.ouilearn.ui.components.readAs
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.components.tileFit
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.topics_focused
import app.ouilearn.ui.res.topics_intro
import app.ouilearn.ui.res.topics_started_of
import app.ouilearn.ui.res.topics_title
import app.ouilearn.ui.res.topics_word_count
import app.ouilearn.ui.res.topics_words_started
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Every topic, how many of its words are started, and which ones the learner has in focus. */
data class TopicsUi(val topics: List<Topic>, val counts: Map<String, TopicCount>, val inFocus: Set<String>)

@OptIn(ExperimentalCoroutinesApi::class)
class TopicsViewModel(content: ContentRepository, deck: DeckRepository, settingsRepo: SettingsRepository) : ViewModel() {
    val state: StateFlow<TopicsUi?> = combine(
        flow { emit(content.topics()) },
        settingsRepo.settings.distinctUntilChangedBy { it.regionsToStudy }.flatMapLatest { deck.observeTopicCounts(it) },
        settingsRepo.settings.map { it.topics }.distinctUntilChanged(),
    ) { topics, counts, inFocus -> TopicsUi(topics, counts, inFocus.toSet()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** The topics, with the one open beside them on a wide window ([pane]). */
@Composable
fun TopicsScreen(onBack: () -> Unit, onOpen: (String) -> Unit, pane: @Composable (String) -> Unit) {
    val vm = appViewModel { TopicsViewModel(it.content, it.deck, it.settings) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    // The topics in focus come first, as they were when the page opened: none moves away while it is being changed.
    var first by rememberSaveable { mutableStateOf<List<String>?>(null) }
    ComeInWith(ready = ui != null)
    PageScaffold(topBar = { BackBar(stringResource(Res.string.topics_title), onBack) { InfoButton(FeatureInfo.Topics) } }) { padding ->
        val data = ui ?: return@PageScaffold StillReading(padding)
        val inFront = first ?: data.inFocus.toList().also { first = it }
        val topics = remember(data.topics, inFront) { data.topics.sortedBy { it.id !in inFront } }
        val open = shown ?: topics.first().id
        // The topic at the top, where the tiles and the rows both begin when the width changes.
        val at = rememberSaveable { mutableIntStateOf(0) }
        Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
            ListBesidePage(open, pane) { beside ->
                if (beside) TopicRows(topics, data, open, at) { shown = it } else TopicTiles(topics, data, at, onOpen)
            }
        }
    }
}

/** Only the rows on the screen are built, so that the page comes back as fast as it left. */
@Composable
private fun TopicTiles(topics: List<Topic>, ui: TopicsUi, at: MutableIntState, onOpen: (String) -> Unit) {
    val names = topics.map { fr(it.title(frenchUi())) }
    val chosen = if (topics.any { it.id in ui.inFocus }) listOf(stringResource(Res.string.topics_focused)) else emptyList()
    val bars = ui.anyStarted
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fit = tileFit(names, chosen, maxWidth - Spacing.l * 2, columns = (maxWidth / TILE_WIDTH).toInt().coerceIn(2, 4), TOPIC_LINES)
        val columns = fit?.columns ?: 1
        // The intro is the first item. In another number of columns, the same place is another row.
        val list = key(columns) { rememberLazyListState(if (at.intValue == 0) 0 else 1 + at.intValue / columns) }
        LaunchedEffect(list) {
            snapshotFlow { (list.firstVisibleItemIndex - 1).coerceAtLeast(0) }.collect { row ->
                // The topic it came with stays while its row is at the top, or each change of columns would go back to the start of a row.
                if (at.intValue / columns != row) at.intValue = row * columns
            }
        }
        ScrollToTopOnReselect(list)
        TabPageList(list, PaddingValues(start = Spacing.l, end = Spacing.l, bottom = tabPageBottom(Spacing.xl)), Arrangement.spacedBy(TILE_GAP)) {
            item { Text(stringResource(Res.string.topics_intro), Modifier.padding(bottom = Spacing.l - TILE_GAP), style = MaterialTheme.typography.bodyMedium) }
            items(topics.chunked(columns), key = { it.first().id }) { row -> TileGridRow(row.map { topicTile(it, ui, onOpen) }, fit, bars) }
        }
    }
}

/** [topics] as tiles, [columns] to a row. */
@Composable
internal fun TopicGrid(topics: List<Topic>, ui: TopicsUi, columns: Int, onOpen: (String) -> Unit) {
    TileGrid(
        topics.map { topicTile(it, ui, onOpen) },
        columns = columns,
        nameLines = TOPIC_LINES,
        // As many as a tall screen shows. The others would hold the page up.
        rows = 7,
    )
}

@Composable
private fun topicTile(topic: Topic, ui: TopicsUi, onOpen: (String) -> Unit): Tile {
    val count = ui.counts[topic.id]
    return Tile(
        icon = topicIcon(topic.id),
        name = fr(topic.title(frenchUi())),
        line = count?.let { startedShort(it) },
        spoken = count?.let { startedInWords(it) },
        progress = count?.progress,
        chosen = if (topic.id in ui.inFocus) stringResource(Res.string.topics_focused) else null,
    ) { onOpen(topic.id) }
}

/** How many lines a topic's name may take in its tile. */
private const val TOPIC_LINES = 2

/** The room a tile gets where there is space for more than two beside each other. */
private val TILE_WIDTH = 190.dp

@Composable
private fun TopicRows(topics: List<Topic>, ui: TopicsUi, open: String, at: MutableIntState, onOpen: (String) -> Unit) {
    val list = rememberLazyListState(at.intValue)
    LaunchedEffect(list) { snapshotFlow { list.firstVisibleItemIndex }.collect { at.intValue = it } }
    ScrollToTopOnReselect(list)
    OpenRowStaysInView(list, open)
    val bars = ui.anyStarted
    TabPageList(
        state = list,
        contentPadding = PaddingValues(start = Spacing.l - PLACE_INSET, end = Spacing.l - PLACE_INSET, bottom = tabPageBottom(Spacing.xl)),
    ) {
        items(topics, key = { it.id }) { topic ->
            TopicRow(topic, ui.counts[topic.id], bars, inFocus = topic.id in ui.inFocus, open = topic.id == open) { onOpen(topic.id) }
        }
    }
}

@Composable
private fun TopicRow(topic: Topic, count: TopicCount?, bars: Boolean, inFocus: Boolean, open: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (open) Modifier.background(colors.secondaryContainer) else Modifier)
            .clickable(role = Role.Button, onClick = pressInList(open, onClick))
            .semantics { if (open) selected = true }
            .padding(horizontal = PLACE_INSET, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
            Text(fr(topic.title(frenchUi())), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (inFocus) Text(stringResource(Res.string.topics_focused), style = MaterialTheme.typography.labelMedium, color = colors.primary)
            if (count != null) {
                val spoken = startedInWords(count)
                Text(
                    startedShort(count),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (open) colors.onSecondaryContainer else colors.onSurfaceVariant,
                    modifier = Modifier.readAs(spoken),
                )
            }
        }
        if (bars) StartedBar(count?.progress ?: 0f, chosen = open)
    }
}

/** Once one topic has a bar, the others have an empty one, so that the rows are even. */
private val TopicsUi.anyStarted: Boolean
    get() = counts.values.any { it.progress != null }

/** How far the learner is, or null before the first word: while none has one, an empty bar under every topic would say nothing. */
internal val TopicCount.progress: Float?
    get() = if (started == 0 || total == 0) null else started.toFloat() / total

@Composable
private fun startedShort(count: TopicCount): String =
    if (count.started == 0) pluralStringResource(Res.plurals.topics_word_count, count.total, grouped(count.total))
    else pluralStringResource(Res.plurals.topics_started_of, count.started, grouped(count.started), grouped(count.total))

@Composable
internal fun startedInWords(count: TopicCount): String =
    if (count.started == 0) pluralStringResource(Res.plurals.topics_word_count, count.total, grouped(count.total))
    else pluralStringResource(Res.plurals.topics_words_started, count.started, grouped(count.started), grouped(count.total))
