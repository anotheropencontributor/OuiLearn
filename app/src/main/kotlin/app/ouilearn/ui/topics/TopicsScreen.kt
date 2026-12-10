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

package app.ouilearn.ui.topics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.deck.Topic
import app.ouilearn.data.Settings
import app.ouilearn.data.db.TopicCount
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.frenchUi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TopicsUi(val topics: List<Topic>, val counts: Map<String, TopicCount>, val settings: Settings)

@OptIn(ExperimentalCoroutinesApi::class)
class TopicsViewModel(private val container: AppContainer) : ViewModel() {
    val state: StateFlow<TopicsUi?> = combine(
        flow { emit(container.deck.topics()) },
        container.settings.settings.distinctUntilChangedBy { it.regionsToStudy }.flatMapLatest { container.deck.observeTopicCounts(it) },
        container.settings.settings,
    ) { topics, counts, settings -> TopicsUi(topics, counts, settings) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Focuses a topic, with its words either before every other new card or mixed in with them. */
    fun focus(id: String, first: Boolean) = viewModelScope.launch {
        container.settings.update { s -> s.copy(topics = s.topics + id, firstTopics = if (first) s.firstTopics + id else s.firstTopics - id) }
    }

    fun unfocus(id: String) = viewModelScope.launch {
        container.settings.update { s -> s.copy(topics = s.topics - id, firstTopics = s.firstTopics - id) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopicsScreen(onBack: () -> Unit, onStudy: (String) -> Unit) {
    val vm = appViewModel { TopicsViewModel(it) }
    val ui by vm.state.collectAsStateWithLifecycle()
    // The topic whose focus is being chosen, if any.
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.topics_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = { InfoButton(FeatureInfo.Topics) },
            )
        },
    ) { padding ->
        val data = ui ?: return@Scaffold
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
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.topics_intro),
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
                    onStudy = { onStudy(topic.id) },
                )
            }
        }
    }
}

@Composable
private fun TopicCard(topic: Topic, count: TopicCount?, focused: Boolean, first: Boolean, onFocus: () -> Unit, onStudy: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(topic.title(frenchUi()), style = MaterialTheme.typography.titleMedium)
            Text(topic.summary(frenchUi()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (count != null && count.total > 0) {
                LinearProgressIndicator(
                    progress = { count.started.toFloat() / count.total },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    drawStopIndicator = {},
                )
                Text(
                    stringResource(R.string.topics_progress, count.started, count.total),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (focused) {
                Text(
                    stringResource(if (first) R.string.topics_mode_first else R.string.topics_mode_mixed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = focused,
                    onClick = onFocus,
                    label = { Text(stringResource(if (focused) R.string.topics_focused else R.string.topics_focus)) },
                )
                Spacer(Modifier.weight(1f))
                FilledTonalButton(onClick = onStudy) { Text(stringResource(R.string.topics_study), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            }
        }
    }
}

/** Asks whether a topic's words should come before every other new card or be mixed in with them. */
@Composable
private fun FocusDialog(topic: Topic, focused: Boolean, first: Boolean, onFocus: (Boolean) -> Unit, onUnfocus: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(topic.title(frenchUi())) },
        text = {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.topics_how), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                FocusOption(
                    title = stringResource(R.string.topics_first),
                    summary = stringResource(R.string.topics_first_help),
                    selected = focused && first,
                    onClick = { onFocus(true) },
                )
                FocusOption(
                    title = stringResource(R.string.topics_mixed),
                    summary = stringResource(R.string.topics_mixed_help),
                    selected = focused && !first,
                    onClick = { onFocus(false) },
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        dismissButton = if (focused) {
            { TextButton(onClick = onUnfocus) { Text(stringResource(R.string.topics_stop)) } }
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
