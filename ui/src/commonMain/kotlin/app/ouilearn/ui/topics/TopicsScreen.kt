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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Topic
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.EntryRow
import app.ouilearn.data.db.TopicCount
import app.ouilearn.data.shownAs
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.browse.Status
import app.ouilearn.ui.browse.status
import app.ouilearn.ui.browse.statusLabel
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.GenderTag
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LazyGridScrollCueBox
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.WordMenu
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.menuState
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.entry_include
import app.ouilearn.ui.res.entry_include_word_named
import app.ouilearn.ui.res.gender_add_to_fsrs
import app.ouilearn.ui.res.gender_in_fsrs
import app.ouilearn.ui.res.report_title_topic
import app.ouilearn.ui.res.status_excluded
import app.ouilearn.ui.res.topics_add_next
import app.ouilearn.ui.res.topics_first
import app.ouilearn.ui.res.topics_first_help
import app.ouilearn.ui.res.topics_focus
import app.ouilearn.ui.res.topics_focused
import app.ouilearn.ui.res.topics_free_note
import app.ouilearn.ui.res.topics_how
import app.ouilearn.ui.res.topics_intro
import app.ouilearn.ui.res.topics_mixed
import app.ouilearn.ui.res.topics_mixed_help
import app.ouilearn.ui.res.topics_mode_first
import app.ouilearn.ui.res.topics_mode_mixed
import app.ouilearn.ui.res.topics_practice_counts
import app.ouilearn.ui.res.topics_practice_counts_off
import app.ouilearn.ui.res.topics_practice_counts_on
import app.ouilearn.ui.res.topics_practise_free
import app.ouilearn.ui.res.topics_preview
import app.ouilearn.ui.res.topics_progress
import app.ouilearn.ui.res.topics_stop
import app.ouilearn.ui.res.topics_study
import app.ouilearn.ui.res.topics_title
import app.ouilearn.ui.res.topics_word_count
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

data class TopicsUi(
    val topics: List<Topic>,
    val counts: Map<String, TopicCount>,
    val settings: Settings,
    val inQueue: Set<String>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TopicsViewModel(
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val appScope: CoroutineScope,
    private val settingsRepo: SettingsRepository,
    private val study: StudyRepository,
) : ViewModel() {
    private val previewTopicId = MutableStateFlow<String?>(null)

    val state: StateFlow<TopicsUi?> = combine(
        flow { emit(content.topics()) },
        settingsRepo.settings.distinctUntilChangedBy { it.regionsToStudy }.flatMapLatest { deck.observeTopicCounts(it) },
        settingsRepo.settings,
        study.observeInQueue(),
    ) { topics, counts, settings, inQueue -> TopicsUi(topics, counts, settings, inQueue) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Shown as the card shows them: « gaz » in Québec rather than « essence », « boulanger/boulangère » with its feminine. */
    private val shownTerms = settingsRepo.settings
        .map { it.region }
        .distinctUntilChanged()
        .map { region ->
            deckReady.first { it }
            deck.regionalTerms(region)
        }

    val previewEntries: StateFlow<List<EntryRow>> = previewTopicId
        .flatMapLatest { topicId ->
            if (topicId == null) {
                flowOf(emptyList())
            } else {
                combine(deck.observeTopicEntries(topicId), shownTerms) { rows, terms ->
                    rows.map { row -> row.shownAs(terms[row.id]) }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setPreview(id: String?) {
        previewTopicId.value = id
    }

    /** Focuses a topic, with its words either before every other new card or mixed in with them. */
    fun focus(id: String, first: Boolean) = viewModelScope.launch {
        settingsRepo.update { s -> s.copy(topics = s.topics + id, firstTopics = if (first) s.firstTopics + id else s.firstTopics - id) }
    }

    fun unfocus(id: String) = viewModelScope.launch {
        settingsRepo.update { s -> s.copy(topics = s.topics - id, firstTopics = s.firstTopics - id) }
    }

    /** Whether practising a topic grades its cards as usual, or is a free run that changes nothing. */
    fun setPracticeCounts(on: Boolean) = viewModelScope.launch {
        settingsRepo.update { it.copy(topicPracticeCounts = on) }
    }

    fun addToFsrs(entryId: String) = viewModelScope.launch {
        study.prioritise(entryId)
    }

    /** In the app's scope, so closing the sheet straight away still adds every one. */
    fun addManyToFsrs(entryIds: List<String>) = appScope.launch {
        study.prioritiseAll(entryIds)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopicsScreen(
    onBack: () -> Unit,
    onStudy: (String) -> Unit,
    onOpenEntry: (String) -> Unit = {},
) {
    val vm = appViewModel { TopicsViewModel(it.content, it.deck, it.deckReady, it.scope, it.settings, it.study) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val previewEntries by vm.previewEntries.collectAsStateWithLifecycle()
    // The topic whose focus is being chosen, if any.
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }
    var previewing by rememberSaveable { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(previewing) { vm.setPreview(previewing) }

    PageScaffold(
        topBar = {
            ScreenBar(
                stringResource(Res.string.topics_title),
                actions = {
                    app.ouilearn.ui.components.RewardsButton()
                    InfoButton(FeatureInfo.Topics)
                },
                onBack = onBack,
            ) { barActions ->
                TopAppBar(
                    title = { BarTitle(stringResource(Res.string.topics_title)) },
                    navigationIcon = {
                        Tip(stringResource(Res.string.action_back)) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                            }
                        }
                    },
                    actions = barActions,
                )
            }
        },
    ) { padding ->
        val data = ui ?: return@PageScaffold
        choosing?.let { id ->
            data.topics.firstOrNull { it.id == id }?.let { topic ->
                FocusDialog(
                    topic = topic,
                    focused = id in data.settings.topics,
                    first = id in data.settings.firstTopics,
                    onFocus = { first -> vm.focus(id, first); choosing = null },
                    onUnfocus = { vm.unfocus(id); choosing = null },
                    onDismiss = { choosing = null },
                )
            }
        }
        // On a wide layout the topics sit side by side in a grid rather than one long column.
        val gridState = rememberLazyGridState()
        LazyGridScrollCueBox(
            state = gridState,
            fadeColor = MaterialTheme.colorScheme.background,
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            LazyVerticalGrid(
                columns = if (LocalWideLayout.current) GridCells.Adaptive(TOPIC_MIN_WIDTH) else GridCells.Fixed(1),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(Res.string.topics_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(data.topics, key = { it.id }) { topic ->
                    TopicCard(
                        topic = topic,
                        count = data.counts[topic.id],
                        focused = topic.id in data.settings.topics,
                        first = topic.id in data.settings.firstTopics,
                        onFocus = { choosing = topic.id },
                        onPreview = {
                            previewing = topic.id
                            vm.setPreview(topic.id)
                        },
                        freePractice = !data.settings.topicPracticeCounts,
                        onStudy = { onStudy(topic.id) },
                    )
                }
            }
        }

        val previewTopic = previewing?.let { id -> data.topics.firstOrNull { it.id == id } }
        if (previewTopic != null) {
            AppSheet(
                onDismissRequest = {
                    previewing = null
                    vm.setPreview(null)
                },
            ) {
                TopicBrowseSheet(
                    topic = previewTopic,
                    entries = previewEntries,
                    inQueue = data.inQueue,
                    settings = data.settings,
                    onAdd = vm::addToFsrs,
                    onAddBatch = { ids -> vm.addManyToFsrs(ids) },
                    onPracticeCounts = vm::setPracticeCounts,
                    onStudy = {
                        previewing = null
                        vm.setPreview(null)
                        onStudy(previewTopic.id)
                    },
                    onOpenEntry = { id ->
                        previewing = null
                        vm.setPreview(null)
                        onOpenEntry(id)
                    },
                )
            }
        }
    }
}

/** The narrowest a topic's card gets in the grid on a wide layout. */
private val TOPIC_MIN_WIDTH = 300.dp

@Composable
private fun TopicCard(
    topic: Topic,
    count: TopicCount?,
    focused: Boolean,
    first: Boolean,
    onFocus: () -> Unit,
    onPreview: () -> Unit,
    freePractice: Boolean,
    onStudy: () -> Unit,
) {
    Panel(onClick = onPreview, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(fr(topic.title(frenchUi())), style = MaterialTheme.typography.titleMedium)
            Text(fr(topic.summary(frenchUi())), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (count != null && count.total > 0) {
                LinearProgressIndicator(
                    progress = { count.started.toFloat() / count.total },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    drawStopIndicator = {},
                )
                Text(
                    pluralStringResource(Res.plurals.topics_progress, count.started, grouped(count.started), grouped(count.total)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (freePractice) {
                Text(
                    stringResource(Res.string.topics_free_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (focused) {
                Text(
                    stringResource(if (first) Res.string.topics_mode_first else Res.string.topics_mode_mixed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ChoiceChip(
                    selected = focused,
                    onClick = onFocus,
                    label = { Text(stringResource(if (focused) Res.string.topics_focused else Res.string.topics_focus)) },
                )
                OutlinedButton(
                    onClick = onPreview,
                    shapes = pressShapes(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(Res.string.topics_preview))
                }
                FilledTonalButton(onClick = onStudy, shapes = pressShapes(), border = panelOutline()) {
                    Text(
                        stringResource(if (freePractice) Res.string.topics_practise_free else Res.string.topics_study),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopicBrowseSheet(
    topic: Topic,
    entries: List<EntryRow>,
    inQueue: Set<String>,
    settings: Settings,
    onAdd: (String) -> Unit,
    onAddBatch: (List<String>) -> Unit,
    onPracticeCounts: (Boolean) -> Unit,
    onStudy: () -> Unit,
    onOpenEntry: (String) -> Unit,
) {
    // The other region's words (when the learner doesn't study it) and ignored words stay in the list with a
    // tag, so the topic shows everything it has. They are left out of « Add 5 to my cards ».
    fun excluded(row: EntryRow) = settings.excludes(row.region, row.priority)
    fun ignored(row: EntryRow) = row.status() == Status.Ignored
    val unqueued = entries.filter { it.id !in inQueue && !excluded(it) && !ignored(it) }
    val cueList = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyScrollCueBox(state = cueList, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
        LazyColumn(
            Modifier.fillMaxWidth().heightIn(max = 560.dp), state = cueList,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(fr(topic.title(frenchUi())), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                        ReportButton("Topic", topic.title(false), topic.id, Res.string.report_title_topic, CardProblem.forTopics)
                    }
                    Text(
                        fr(topic.summary(frenchUi())),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        pluralStringResource(Res.plurals.topics_word_count, entries.size, grouped(entries.size)),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        FilledTonalButton(onClick = onStudy, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Text(stringResource(if (settings.topicPracticeCounts) Res.string.topics_study else Res.string.topics_practise_free))
                        }
                        // The same switch as in Settings, where the choice is made: free practice changes nothing.
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .toggleable(value = settings.topicPracticeCounts, role = Role.Switch, onValueChange = onPracticeCounts),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(Res.string.topics_practice_counts), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(if (settings.topicPracticeCounts) Res.string.topics_practice_counts_on else Res.string.topics_practice_counts_off),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            androidx.compose.material3.Switch(checked = settings.topicPracticeCounts, onCheckedChange = null)
                        }
                        if (unqueued.isNotEmpty()) {
                            val batch = unqueued.take(5).map { it.id }
                            OutlinedButton(onClick = { onAddBatch(batch) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(pluralStringResource(Res.plurals.topics_add_next, batch.size, batch.size))
                            }
                        }
                    }
                }
            }
            items(entries, key = { it.id }) { row ->
                val queued = row.id in inQueue
                WordMenu(word = { row.menuState(queued) }, onOpen = { onOpenEntry(row.id) }) {
                    ListItem(
                        content = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(fr(row.term), modifier = Modifier.weight(1f, fill = false))
                                row.gender?.let { g -> Gender.entries.firstOrNull { it.name == g }?.let { GenderTag(it) } }
                            }
                        },
                        supportingContent = {
                            Text(en(EnglishChoice.gloss(row.id, row.gloss)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        trailingContent = {
                            if (ignored(row)) {
                                // Un-ignoring is done on the word's page, where the other flags are.
                                Tag(
                                    statusLabel(Status.Ignored),
                                    MaterialTheme.colorScheme.surfaceContainerHighest,
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else if (excluded(row)) {
                                val includeLabel = stringResource(Res.string.entry_include_word_named, row.term)
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Tag(
                                        stringResource(Res.string.status_excluded),
                                        MaterialTheme.colorScheme.surfaceContainerHighest,
                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(
                                        onClick = { onAdd(row.id) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.semantics {
                                            contentDescription = includeLabel
                                        },
                                    ) {
                                        Text(stringResource(Res.string.entry_include), style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            } else if (queued) {
                                Tag(
                                    stringResource(Res.string.gender_in_fsrs),
                                    MaterialTheme.colorScheme.secondaryContainer,
                                    MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            } else {
                                FilledTonalButton(
                                    onClick = { onAdd(row.id) },
                                    shapes = pressShapes(),
                                    border = panelOutline(),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(Res.string.gender_add_to_fsrs), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { onOpenEntry(row.id) },
                    )
                }
                HorizontalDivider()
            }
        }
    }
}

/** Asks whether a topic's words should come before every other new card or be mixed in with them. */
@Composable
private fun FocusDialog(topic: Topic, focused: Boolean, first: Boolean, onFocus: (Boolean) -> Unit, onUnfocus: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(fr(topic.title(frenchUi()))) },
        text = {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(Res.string.topics_how), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                FocusOption(
                    title = stringResource(Res.string.topics_first),
                    summary = stringResource(Res.string.topics_first_help),
                    selected = focused && first,
                    onClick = { onFocus(true) },
                )
                FocusOption(
                    title = stringResource(Res.string.topics_mixed),
                    summary = stringResource(Res.string.topics_mixed_help),
                    selected = focused && !first,
                    onClick = { onFocus(false) },
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
        dismissButton = if (focused) {
            { TextButton(onClick = onUnfocus) { Text(stringResource(Res.string.topics_stop)) } }
        } else {
            null
        },
    )
}

@Composable
private fun FocusOption(title: String, summary: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
