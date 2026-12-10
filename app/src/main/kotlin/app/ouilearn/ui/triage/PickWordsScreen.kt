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

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.data.Settings
import app.ouilearn.data.Sort
import app.ouilearn.data.TriageHistory
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.EasyWord
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.theme.LocalCardFont
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PickUi(
    val loading: Boolean = true,
    val words: List<EasyWord> = emptyList(),
    val selected: Set<String> = emptySet(),
)

/** What was done to the last batch of words, so it can be undone from the snackbar. */
data class PickBatch(val ids: List<String>, val sort: Sort)

class PickWordsViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(PickUi())
    val state: StateFlow<PickUi> = _state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        container.deckReady.first { it }
        val settings = container.settings.current()
        // Shown as the card shows them: a learner in Québec sees « gaz », not « essence ».
        val terms = container.deck.regionalTerms(settings.region)
        val words = container.study.untriagedWords(settings).map { w -> terms[w.id]?.let { w.copy(term = it) } ?: w }
        val wordIds = words.mapTo(HashSet(words.size)) { it.id }
        _state.update { it.copy(loading = false, words = words, selected = it.selected.filterTo(HashSet()) { id -> id in wordIds }) }
    }

    fun toggle(id: String) = _state.update { s -> s.copy(selected = if (id in s.selected) s.selected - id else s.selected + id) }

    fun select(ids: List<String>) = _state.update { s -> s.copy(selected = s.selected + ids) }

    fun clear() = _state.update { it.copy(selected = emptySet()) }

    private var applying = false

    /**
     * Learn puts the words first in the new cards; known marks them mastered; hide ignores them.
     * Null while a batch is still being saved, so a second tap can't apply the same words twice.
     */
    suspend fun apply(sort: Sort): PickBatch? {
        val ids = _state.value.selected.toList()
        if (applying || ids.isEmpty()) return null
        applying = true
        // Runs in viewModelScope with NonCancellable so rotating or leaving doesn't stop a batch halfway.
        return viewModelScope.async {
            try {
                withContext(NonCancellable) { save(ids, sort) }
            } finally {
                applying = false
            }
        }.await()
    }

    private suspend fun save(ids: List<String>, sort: Sort): PickBatch {
        val settings: Settings = container.settings.current()
        ids.forEach { id ->
            when (sort) {
                Sort.Learn -> container.study.prioritise(id)
                Sort.Familiar -> container.study.setFlag(id, Flag.Mastered, settings)
                Sort.Ignore -> container.study.setFlag(id, Flag.Ignored, settings)
                Sort.Unsure -> container.study.setFlag(id, Flag.Shaky, settings)
            }
        }
        container.triageHistory.pushAll(ids, sort)
        val done = ids.toSet()
        _state.update { s -> s.copy(words = s.words.filter { it.id !in done }, selected = s.selected - done) }
        return PickBatch(ids, sort)
    }

    /** Puts a batch back to new, skipping any word studied since. */
    fun undo(batch: PickBatch) {
        if (applying) return
        applying = true
        viewModelScope.launch {
            try {
                withContext(NonCancellable) {
                    val cardsByEntry = batch.ids.chunked(500).flatMap { container.database.cards().forEntries(it) }.groupBy { it.entryId }
                    val undoneIds = mutableListOf<String>()
                    val reset = batch.ids.flatMap { id ->
                        val cards = cardsByEntry[id].orEmpty()
                        if (TriageHistory.canUndo(cards, batch.sort)) {
                            undoneIds += id
                            cards.map { CardEntity(entryId = it.entryId, direction = it.direction) }
                        } else {
                            emptyList()
                        }
                    }
                    if (reset.isNotEmpty()) container.database.cards().upsertAll(reset)
                    if (undoneIds.isNotEmpty()) container.triageHistory.remove(undoneIds, batch.sort)
                }
                load()
            } finally {
                applying = false
            }
        }
    }
}

/** Every easier word in one list, to tick the ones to learn, mark as known or hide. */
@Composable
fun PickWordsScreen(onBack: () -> Unit) {
    val vm = appViewModel { PickWordsViewModel(it) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableStateOf("") }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current

    val levels = remember(ui.words) { ui.words.map { it.level }.distinct().sorted() }
    val indexed = remember(ui.words) {
        ui.words.map { w -> Triple(w, AnswerChecker.normalize(w.term, accents = false), AnswerChecker.normalize(w.gloss, accents = false)) }
    }
    val needle = remember(query) { AnswerChecker.normalize(query, accents = false) }
    val shown = remember(indexed, needle, level) {
        indexed.mapNotNull { (w, term, gloss) ->
            w.takeIf { (level.isEmpty() || w.level == level) && (needle.isEmpty() || needle in term || needle in gloss) }
        }
    }

    fun act(sort: Sort) = scope.launch {
        val batch = vm.apply(sort) ?: return@launch
        val n = batch.ids.size
        val message = when (sort) {
            Sort.Learn -> resources.getQuantityString(R.plurals.pick_done_learn, n, n)
            Sort.Familiar -> resources.getQuantityString(R.plurals.pick_done_known, n, n)
            else -> resources.getQuantityString(R.plurals.pick_done_hide, n, n)
        }
        // A new batch replaces the last one's message instead of waiting behind it.
        snackbar.currentSnackbarData?.dismiss()
        val result = snackbar.showSnackbar(message, actionLabel = resources.getString(R.string.action_undo), duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) vm.undo(batch)
    }

    Scaffold(
        topBar = { BackBar(stringResource(R.string.pick_title), onBack) { InfoButton(FeatureInfo.EasierWords) } },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (ui.selected.isNotEmpty()) {
                Surface(tonalElevation = 3.dp) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val n = ui.selected.size
                            Text(
                                pluralStringResource(R.plurals.pick_selected, n, n),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = vm::clear) { Text(stringResource(R.string.pick_clear)) }
                        }
                        Row(
                            Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val pad = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            Button(
                                onClick = { act(Sort.Learn) },
                                contentPadding = pad,
                                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.pick_learn), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                            OutlinedButton(
                                onClick = { act(Sort.Familiar) },
                                contentPadding = pad,
                                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.pick_known), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                            OutlinedButton(
                                onClick = { act(Sort.Ignore) },
                                contentPadding = pad,
                                modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
                            ) {
                                Text(stringResource(R.string.pick_hide), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (ui.loading) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                return@Column
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.pick_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            label = { Text(stringResource(R.string.pick_search)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = level.isEmpty(), onClick = { level = "" }, label = { Text(stringResource(R.string.pick_all_levels)) })
                            levels.forEach { l -> FilterChip(selected = level == l, onClick = { level = l }, label = { Text(l) }) }
                        }
                        if (shown.isNotEmpty()) {
                            TextButton(onClick = { vm.select(shown.map { it.id }) }) { Text(stringResource(R.string.pick_select_all)) }
                        }
                    }
                }
                if (shown.isEmpty()) {
                    item {
                        Text(
                            stringResource(if (ui.words.isEmpty()) R.string.pick_empty else R.string.pick_none_found),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                }
                items(shown, key = { it.id }) { w ->
                    WordRow(w, w.id in ui.selected) { vm.toggle(w.id) }
                    HorizontalDivider(Modifier.padding(start = 64.dp))
                }
            }
        }
    }
}

@Composable
private fun WordRow(word: EasyWord, selected: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() }).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = selected, onCheckedChange = null, modifier = Modifier.padding(12.dp))
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f)) {
            Text(fr(word.term), style = MaterialTheme.typography.titleMedium.copy(fontFamily = LocalCardFont.current))
            Text(word.gloss, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
        Spacer(Modifier.width(8.dp))
        Text(word.level, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp))
    }
}
