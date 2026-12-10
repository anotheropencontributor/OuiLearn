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

package app.ouilearn.ui.triage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.deck.Entry
import app.ouilearn.data.Autoplay
import app.ouilearn.data.Settings
import app.ouilearn.data.Sort
import app.ouilearn.data.TriageHistory
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.Headword
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.rememberHaptics
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TriageUi(
    val loading: Boolean = true,
    val settings: Settings = Settings(),
    val entry: Entry? = null,
    val sorted: Int = 0,
    val counts: Map<Sort, Int> = emptyMap(),
    val canUndo: Boolean = false,
    val left: Int = 0,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TriageViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(TriageUi())
    val state: StateFlow<TriageUi> = _state.asStateFlow()

    private val queue = ArrayDeque<Entry>()
    private val history = container.triageHistory
    private var saving = false

    init {
        viewModelScope.launch {
            container.deckReady.first { it }
            _state.update { it.copy(settings = container.settings.current(), canUndo = history.all().isNotEmpty()) }
            refill()
            show()
        }
        viewModelScope.launch {
            container.settings.settings.collect { s -> _state.update { it.copy(settings = s) } }
        }
        viewModelScope.launch {
            container.deckReady.first { it }
            container.settings.settings
                .distinctUntilChangedBy { listOf(it.startLevel, it.decksToStudy, it.topics, it.regionsToStudy) }
                .flatMapLatest { container.study.observeUntriaged(it) }
                .collect { n -> _state.update { it.copy(left = n) } }
        }
    }

    fun sort(choice: Sort) {
        val entry = _state.value.entry ?: return
        if (saving) return
        saving = true
        viewModelScope.launch {
            try {
                val settings = _state.value.settings
                when (choice) {
                    Sort.Familiar -> container.study.setFlag(entry.id, Flag.Mastered, settings)
                    Sort.Unsure -> container.study.setFlag(entry.id, Flag.Shaky, settings)
                    Sort.Ignore -> container.study.setFlag(entry.id, Flag.Ignored, settings)
                    Sort.Learn -> container.study.prioritise(entry.id)
                }
                history.push(entry.id, choice)
                _state.update {
                    it.copy(sorted = it.sorted + 1, counts = it.counts + (choice to (it.counts[choice] ?: 0) + 1))
                }
                if (queue.isEmpty()) refill()
                show()
            } finally {
                saving = false
            }
        }
    }

    /** Puts the last sorted word back, even one sorted before the screen was last closed. */
    fun undo() {
        if (saving) return
        saving = true
        viewModelScope.launch {
            try {
                var undone = false
                while (true) {
                    val (id, choice) = history.pop() ?: break
                    val cards = container.database.cards().forEntry(id)
                    // Studied or changed elsewhere since: undoing would lose that, so skip it.
                    if (!TriageHistory.canUndo(cards, choice)) continue
                    val entry = container.deck.getAll(listOf(id))[id] ?: continue
                    container.database.cards().upsertAll(cards.map { CardEntity(entryId = it.entryId, direction = it.direction) })
                    _state.value.entry?.let { queue.addFirst(it) }
                    queue.removeAll { it.id == id }
                    queue.addFirst(entry)
                    _state.update {
                        val count = it.counts[choice] ?: 0
                        if (count > 0) it.copy(sorted = it.sorted - 1, counts = it.counts + (choice to count - 1)) else it
                    }
                    undone = true
                    break
                }
                // Nothing left that could be undone: keep the current word on screen rather than
                // skipping past it, and grey out Undo.
                if (undone) show() else _state.update { it.copy(canUndo = false) }
            } finally {
                saving = false
            }
        }
    }

    /** Takes out words sorted somewhere else since they were queued, such as in Pick from a list. */
    fun dropSorted() {
        if (saving) return
        val current = _state.value.entry
        saving = true
        viewModelScope.launch {
            try {
                val ids = queue.map { it.id } + listOfNotNull(current?.id)
                if (ids.isNotEmpty()) {
                    val touched = container.database.cards().touchedAmong(ids).toSet()
                    if (touched.isNotEmpty()) {
                        queue.removeAll { it.id in touched }
                        if (current != null && current.id in touched && _state.value.entry == current) {
                            if (queue.isEmpty()) refill()
                            show()
                        }
                    }
                }
                _state.update { it.copy(canUndo = history.all().isNotEmpty()) }
            } finally {
                saving = false
            }
        }
    }

    fun setMix(on: Boolean) {
        viewModelScope.launch { container.settings.update { it.copy(mixEasierWords = on) } }
    }

    private suspend fun refill() {
        val ids = container.study.untriaged(_state.value.settings)
        val entries = container.deck.getAll(ids)
        val queued = queue.map { it.id }.toSet()
        ids.filter { it !in queued }.mapNotNull { entries[it] }.forEach { queue.addLast(it) }
    }

    private fun show() {
        val entry = queue.removeFirstOrNull()
        _state.update { it.copy(loading = false, entry = entry, canUndo = history.all().isNotEmpty()) }
        val settings = _state.value.settings
        if (entry != null && settings.autoplay != Autoplay.Never) speak(entry.termFor(settings.region))
    }

    fun speak(text: String) = container.speaker.speak(text, _state.value.settings)

    override fun onCleared() {
        container.speaker.stop()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TriageScreen(onClose: () -> Unit, onPickWords: () -> Unit) {
    val vm = appViewModel { TriageViewModel(it) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val haptics = rememberHaptics(ui.settings.haptics)
    // A light tick for each word sorted, the same as changing tabs.
    fun sort(choice: Sort) {
        haptics.tick()
        vm.sort(choice)
    }
    // Back from the list, the words just sorted there shouldn't come up again here.
    LaunchedEffect(Unit) { vm.dropSorted() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.triage_title)) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_close))
                    }
                },
                actions = {
                    InfoButton(FeatureInfo.EasierWords)
                    IconButton(onClick = onPickWords) {
                        Icon(Icons.Outlined.Checklist, contentDescription = stringResource(R.string.today_easier_pick))
                    }
                    IconButton(onClick = vm::undo, enabled = ui.canUndo) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = stringResource(R.string.action_undo))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (ui.loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                return@Column
            }
            val entry = ui.entry
            if (entry == null) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(R.string.triage_done_title), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.heightIn(min = 8.dp))
                    Text(
                        stringResource(R.string.triage_done_body),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.heightIn(min = 24.dp))
                    Button(onClick = onClose) { Text(stringResource(R.string.action_done)) }
                }
                return@Column
            }

            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    pluralStringResource(R.plurals.triage_reassure, ui.left, ui.left),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    Modifier.fillMaxWidth().toggleable(value = ui.settings.mixEasierWords, role = Role.Switch, onValueChange = vm::setMix),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.triage_mix), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(checked = ui.settings.mixEasierWords, onCheckedChange = null)
                }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Headword(entry, ui.settings, vm::speak)
                Spacer(Modifier.heightIn(min = 16.dp))
                Text(
                    entry.en.joinToString("; "),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                pluralStringResource(R.plurals.triage_progress, ui.sorted, ui.sorted, ui.counts[Sort.Familiar] ?: 0, ui.counts[Sort.Learn] ?: 0),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SortButton(R.string.triage_learn, R.string.triage_learn_help, Modifier.weight(1f).fillMaxHeight(), filled = true) { sort(Sort.Learn) }
                    SortButton(R.string.triage_unsure, R.string.triage_unsure_help, Modifier.weight(1f).fillMaxHeight()) { sort(Sort.Unsure) }
                }
                Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SortButton(R.string.triage_familiar, R.string.triage_familiar_help, Modifier.weight(1f).fillMaxHeight()) { sort(Sort.Familiar) }
                    SortButton(R.string.triage_ignore, R.string.triage_ignore_help, Modifier.weight(1f).fillMaxHeight()) { sort(Sort.Ignore) }
                }
            }
        }
    }
}

/** A sorting choice with a one-line reminder of what it does, so no choice is a guess. */
@Composable
private fun SortButton(label: Int, help: Int, modifier: Modifier = Modifier, filled: Boolean = false, onClick: () -> Unit) {
    val pad = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    val content: @Composable RowScope.() -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(label), textAlign = TextAlign.Center)
            Text(stringResource(help), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
    }
    if (filled) {
        FilledTonalButton(onClick = onClick, contentPadding = pad, modifier = modifier.heightIn(min = 64.dp), content = content)
    } else {
        OutlinedButton(onClick = onClick, contentPadding = pad, modifier = modifier.heightIn(min = 64.dp), content = content)
    }
}
