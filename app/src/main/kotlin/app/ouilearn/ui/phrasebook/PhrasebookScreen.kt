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

package app.ouilearn.ui.phrasebook

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Situation
import app.ouilearn.core.deck.SituationGroup
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.sideStep
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.lessons.LessonsList
import app.ouilearn.ui.reading.ReadingList
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class Phrasebook(val situations: List<Situation>, val groups: List<SituationGroup>, val counts: Map<String, Int>)

class PhrasebookViewModel(container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<Phrasebook?>(null)
    val state: StateFlow<Phrasebook?> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            container.deckReady.first { it }
            val entries = container.deck.situationEntries()
            val list = container.deck.situationList()
            container.settings.settings.map { it.region to it.showOtherRegion }.distinctUntilChanged().collect { (region, showOther) ->
                val visible = entries.filter { showOther || it.region == Region.All || it.region == region }
                _state.value = Phrasebook(
                    list.situations,
                    list.groups,
                    visible.flatMap { it.uses }.groupingBy { it }.eachCount(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhrasebookScreen(
    onOpen: (String) -> Unit,
    onPractise: () -> Unit,
    onMistakes: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenReading: (String) -> Unit = {},
    tab: Int = 0,
    onTab: (Int) -> Unit = {},
) {
    val vm = appViewModel { PhrasebookViewModel(it) }
    val book by vm.state.collectAsStateWithLifecycle()
    // Open folders, kept as one string so it survives rotation and process death.
    var openIds by rememberSaveable { mutableStateOf("") }
    val open = openIds.split(',').filter { it.isNotEmpty() }.toSet()

    Scaffold(
        modifier = Modifier
            // Swipes move between these three first (including on the header/tab bar); past either end they change the main tab.
            .sideSwipe(accepts = { (if (it == Swipe.Next) tab + 1 else tab - 1) in 0..2 }) {
                onTab(tab + if (it == Swipe.Next) 1 else -1)
            },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(stringResource(R.string.nav_phrasebook)) },
                    actions = {
                        app.ouilearn.ui.components.RewardsButton()
                        InfoButton(
                            when (tab) {
                                0 -> FeatureInfo.Lessons
                                1 -> FeatureInfo.Reading
                                else -> FeatureInfo.Situations
                            },
                        )
                    },
                )
                PrimaryTabRow(selectedTabIndex = tab) {
                    listOf(R.string.sayit_tab_lessons, R.string.sayit_tab_reading, R.string.sayit_tab_situations).forEachIndexed { i, label ->
                        Tab(selected = tab == i, onClick = { onTab(i) }, text = { Text(stringResource(label)) })
                    }
                }
            }
        },
    ) { padding ->
        val animate = LocalAnimations.current
        val ms = animMs(300)
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                if (animate) sideStep(targetState > initialState, ms) else EnterTransition.None togetherWith ExitTransition.None
            },
            label = "learn tab",
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) { shown ->
            when (shown) {
                0 -> LessonsList(onOpen = onOpenLesson, contentPadding = PaddingValues(16.dp), modifier = Modifier.fillMaxSize())
                1 -> ReadingList(onOpen = onOpenReading, contentPadding = PaddingValues(16.dp), modifier = Modifier.fillMaxSize())
                else -> book?.let { b ->
                    Situations(
                        b,
                        open = open,
                        onToggle = { id -> openIds = (if (id in open) open - id else open + id).joinToString(",") },
                        onOpen = onOpen,
                        onPractise = onPractise,
                        onMistakes = onMistakes,
                    )
                }
            }
        }
    }
}

@Composable
private fun Situations(
    b: Phrasebook,
    open: Set<String>,
    onToggle: (String) -> Unit,
    onOpen: (String) -> Unit,
    onPractise: () -> Unit,
    onMistakes: () -> Unit,
) {
    val french = frenchUi()
    val otherTitle = stringResource(R.string.phrasebook_other)
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    app.ouilearn.ui.components.LazyScrollCueBox(
        state = listState,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Shortcut(
                        icon = Icons.Outlined.ErrorOutline,
                        title = stringResource(R.string.mistakes_title),
                        body = stringResource(R.string.mistakes_short),
                        onClick = onMistakes,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Shortcut(
                        icon = Icons.Outlined.Quiz,
                        title = stringResource(R.string.phrasebook_practise),
                        body = stringResource(R.string.phrasebook_practise_short),
                        onClick = onPractise,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item {
                Text(
                    stringResource(R.string.phrasebook_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            // Situations are grouped into folders; any without a known folder go in a last one.
            val known = b.groups.map { it.id }.toSet()
            val folders = b.groups.map { g -> g.id to g.title(french) } +
                listOfNotNull(if (b.situations.any { it.group !in known }) OTHER to otherTitle else null)
            folders.forEach { (id, title) ->
                val inFolder = b.situations.filter { if (id == OTHER) it.group !in known else it.group == id }
                val isOpen = id in open
                item(key = "folder-$id") {
                    FolderHeader(title, inFolder.size, isOpen) { onToggle(id) }
                }
                if (isOpen) {
                    items(inFolder, key = { it.id }) { s ->
                        OutlinedCard(onClick = { onOpen(s.id) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Row {
                                    Text(s.title(french), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    Spacer(Modifier.width(12.dp))
                                    val count = b.counts[s.id] ?: 0
                                    val spoken = pluralStringResource(R.plurals.phrasebook_expression_count, count, count)
                                    Text(
                                        "$count",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.semantics { contentDescription = spoken },
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(s.prompt(french), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val OTHER = "other"

@Composable
private fun FolderHeader(title: String, count: Int, open: Boolean, onToggle: () -> Unit) {
    val state = stringResource(if (open) R.string.folder_expanded else R.string.folder_collapsed)
    Surface(
        onClick = onToggle,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().semantics { stateDescription = state },
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (open) Icons.Outlined.FolderOpen else Icons.Outlined.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text(
                pluralStringResource(R.plurals.phrasebook_folder_count, count, count),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Icon(
                if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun Shortcut(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(onClick = onClick, modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
