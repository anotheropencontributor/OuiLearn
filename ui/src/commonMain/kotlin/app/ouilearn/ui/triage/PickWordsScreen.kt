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

package app.ouilearn.ui.triage

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.answer.AnswerChecker
import app.ouilearn.core.deck.Level
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.KnownLevel
import app.ouilearn.data.Offer
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.Sort
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.TriageHistory
import app.ouilearn.data.db.EasyWord
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.ComingBar
import app.ouilearn.ui.components.EqualButtons
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FootOfPage
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.MessageHost
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.keyAtTop
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readWhole
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.rowKey
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.showNow
import app.ouilearn.ui.components.within
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.platform.screenReaderOn
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_open_entry
import app.ouilearn.ui.res.action_undo
import app.ouilearn.ui.res.pick_all_levels
import app.ouilearn.ui.res.pick_clear
import app.ouilearn.ui.res.pick_done_hide
import app.ouilearn.ui.res.pick_done_known
import app.ouilearn.ui.res.pick_done_learn
import app.ouilearn.ui.res.pick_empty
import app.ouilearn.ui.res.pick_hide
import app.ouilearn.ui.res.pick_intro
import app.ouilearn.ui.res.pick_intro_known
import app.ouilearn.ui.res.pick_known
import app.ouilearn.ui.res.pick_learn
import app.ouilearn.ui.res.pick_none_found
import app.ouilearn.ui.res.pick_search
import app.ouilearn.ui.res.pick_select_all
import app.ouilearn.ui.res.pick_selected
import app.ouilearn.ui.res.pick_title
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

data class PickUi(
    val loading: Boolean = true,
    val words: List<EasyWord> = emptyList(),
    val selected: Set<String> = emptySet(),
)

/**
 * What was done to the last batch of words, so it can be undone from the snackbar. With [answered], it
 * was the batch that answered the offer the list was opened from.
 */
data class PickBatch(val ids: List<String>, val sort: Sort, val answered: Boolean = false)

class PickWordsViewModel(
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val settingsRepo: SettingsRepository,
    private val study: StudyRepository,
    private val triageHistory: TriageHistory,
    private val known: String? = null,
    /** The words that were ticked when the system closed the app over the page. */
    ticked: List<String>? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(PickUi())
    val state: StateFlow<PickUi> = _state.asStateFlow()

    private val offerKey = known?.let { Offer.KnownWords(KnownLevel(Level.valueOf(it), left = 0)).key }

    init {
        viewModelScope.launch {
            load()
            if (ticked != null) select(ticked.intersect(_state.value.words.mapTo(HashSet()) { it.id }).toList())
            else if (known != null) select(_state.value.words.filter { it.level == known }.map { it.id })
        }
    }

    /** Loads the list again, for when a word's page was opened and the word started or sorted there. */
    fun refresh() {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        deckReady.first { it }
        val settings = settingsRepo.current()
        // Shown as the card shows them, « ami / amie » with its feminine.
        val terms = deck.shownTerms()
        val words = deck.inOwnMeanings(study.untriagedWords(settings)).map { w -> terms[w.id]?.let { w.copy(term = it) } ?: w }
        val wordIds = words.mapTo(HashSet(words.size)) { it.id }
        _state.update { it.copy(loading = false, words = words, selected = it.selected.filterTo(HashSet()) { id -> id in wordIds }) }
    }

    /** The ticked words for a page that is made again. Null until they are read, and where they are too many for a saved state. */
    fun kept(): String? = _state.value.takeIf { !it.loading }?.selected?.joinToString(",")?.takeIf { it.length <= MOST_KEPT }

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
        val settings: Settings = settingsRepo.current()
        // One transaction for the whole batch, so the lists behind this screen update once.
        when (sort) {
            Sort.Learn -> study.prioritiseAll(ids)
            Sort.Familiar -> study.setFlagAll(ids, Flag.Mastered, settings)
            Sort.Ignore -> study.setFlagAll(ids, Flag.Ignored, settings)
            Sort.Unsure -> study.setFlagAll(ids, Flag.Shaky, settings)
        }
        triageHistory.pushAll(ids, sort)
        val done = ids.toSet()
        val answered = sort == Sort.Familiar && offerKey != null && offerKey !in settings.declinedOffers &&
            _state.value.words.any { it.level == known && it.id in done }
        if (answered) offerAnswered(true)
        _state.update { s -> s.copy(words = s.words.filter { it.id !in done }, selected = s.selected - done) }
        return PickBatch(ids, sort, answered)
    }

    /** The words left unticked are the ones to learn, so the offer that opened this list isn't made again for them. */
    private suspend fun offerAnswered(answered: Boolean) {
        val key = offerKey ?: return
        settingsRepo.update { it.copy(declinedOffers = if (answered) it.declinedOffers + key else it.declinedOffers - key) }
    }

    /** Puts a batch back to new, skipping any word studied since. */
    fun undo(batch: PickBatch) {
        if (applying) return
        applying = true
        viewModelScope.launch {
            try {
                withContext(NonCancellable) {
                    val undoneIds = study.undoSort(batch.ids, batch.sort)
                    if (undoneIds.isNotEmpty()) {
                        triageHistory.remove(undoneIds, batch.sort)
                        if (batch.answered) offerAnswered(false)
                    }
                }
                load()
            } finally {
                applying = false
            }
        }
    }
}

/** The ticks the page was left with, and those it has now. */
private class Ticked(val before: String?) {
    var now: () -> String? = { before }
}

/** The length of the ticked words' IDs in a saved state, which the system limits for all pages together. */
private const val MOST_KEPT = 50_000

/**
 * Every easier word in one list, to tick the ones to learn, mark as known or hide. With [known], it
 * opens on that level with all its words ticked, for a learner who seems to know them.
 */
@Composable
fun PickWordsScreen(onBack: () -> Unit, onOpenEntry: (String) -> Unit = {}, known: String? = null) {
    val ticked = rememberSaveable(saver = Saver<Ticked, String>(save = { it.now() }, restore = { Ticked(it) })) { Ticked(null) }
    val vm = appViewModel { PickWordsViewModel(it.deck, it.deckReady, it.settings, it.study, it.triageHistory, known, ticked.before?.split(",")) }
    SideEffect { ticked.now = vm::kept }
    val ui by vm.state.collectAsStateWithLifecycle()
    // Back from a word's page, the list drops words that were added or sorted there.
    var opened by rememberSaveable { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        if (opened) {
            opened = false
            vm.refresh()
        }
        onPauseOrDispose { }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var level by rememberSaveable { mutableStateOf(known.orEmpty()) }
    val snackbar = remember { SnackbarHostState() }
    // A screen reader needs longer than a few seconds to reach Undo.
    val undoFor = if (screenReaderOn()) SnackbarDuration.Indefinite else SnackbarDuration.Long
    val scope = rememberCoroutineScope()

    val levels = remember(ui.words) { ui.words.map { it.level }.distinct().sorted() }
    // Once the last word of the chosen level is sorted, its chip goes, so the list goes back to every level.
    androidx.compose.runtime.LaunchedEffect(levels, ui.loading) {
        if (!ui.loading && level.isNotEmpty() && level !in levels) level = ""
    }
    val indexed = remember(ui.words) {
        ui.words.map { w -> Triple(w, AnswerChecker.normalize(w.term, accents = false), AnswerChecker.normalize(w.gloss, accents = false)) }
    }
    val needle = remember(query) { AnswerChecker.normalize(query, accents = false) }
    val shown = remember(indexed, needle, level) {
        indexed.mapNotNull { (w, term, gloss) ->
            w.takeIf { (level.isEmpty() || w.level == level) && (needle.isEmpty() || needle in term || needle in gloss) }
        }
    }

    val french = frenchUi()
    fun act(sort: Sort) = scope.launch {
        val batch = vm.apply(sort) ?: return@launch
        val n = batch.ids.size
        val message = when (sort) {
            Sort.Learn -> getPluralString(Res.plurals.pick_done_learn, n, grouped(n, french))
            Sort.Familiar -> getPluralString(Res.plurals.pick_done_known, n, grouped(n, french))
            else -> getPluralString(Res.plurals.pick_done_hide, n, grouped(n, french))
        }
        val result = snackbar.showNow(message, getString(Res.string.action_undo), undoFor)
        if (result == SnackbarResult.ActionPerformed) vm.undo(batch)
    }

    ComeInWith(ready = !ui.loading)
    PageScaffold(
        topBar = { BackBar(stringResource(Res.string.pick_title), onBack) { InfoButton(FeatureInfo.EasierWords) } },
        snackbarHost = { MessageHost(snackbar) },
        bottomBar = if (ui.selected.isEmpty()) null else { {
            // A strip across the foot of a phone. On a wide page it is a panel of its own at the foot of the column.
            val afloat = LocalWideLayout.current
            Surface(
                tonalElevation = 3.dp,
                shape = if (afloat) MaterialTheme.shapes.large else RectangleShape,
                modifier = if (afloat) Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 16.dp) else Modifier,
            ) {
                FootOfPage()
                // The count and the button beside it have room of their own over and under them.
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = Spacing.l, end = Spacing.l, top = 2.dp, bottom = Spacing.l)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val n = ui.selected.size
                        Text(
                            pluralStringResource(Res.plurals.pick_selected, n, grouped(n)),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f).padding(vertical = Spacing.m),
                        )
                        TextButton(onClick = vm::clear, modifier = Modifier.offset(x = Spacing.s), contentPadding = PaddingValues(horizontal = Spacing.s)) { Text(stringResource(Res.string.pick_clear)) }
                    }
                    EqualButtons(Modifier.fillMaxWidth()) {
                        // Opened with a level's words ticked as known, that is the answer expected.
                        SortButton(stringResource(Res.string.pick_learn), filled = known == null) { act(Sort.Learn) }
                        SortButton(stringResource(Res.string.pick_known), filled = known != null) { act(Sort.Familiar) }
                        SortButton(stringResource(Res.string.pick_hide), filled = false) { act(Sort.Ignore) }
                    }
                }
            }
        } },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (ui.loading) {
                ComingBar()
                return@Column
            }
            val cueList = androidx.compose.foundation.lazy.rememberLazyListState()
            LazyScrollCueBox(state = cueList, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                BoxWithConstraints {
                    val columns = if (LocalWideLayout.current && maxWidth > ReadableWidth) (maxWidth / (WORD_WIDTH * readingScale())).toInt().coerceIn(1, MOST_COLUMNS) else 1
                    val atTop = cueList.keyAtTop(columns)
                    LazyColumn(Modifier.fillMaxSize(), state = cueList, contentPadding = PaddingValues(bottom = 24.dp)) {
                        item {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                val intro = if (known != null && level == known) stringResource(Res.string.pick_intro_known, known) else stringResource(Res.string.pick_intro)
                                if (ui.words.isNotEmpty()) {
                                    Text(intro, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    OutlinedTextField(
                                        value = query,
                                        onValueChange = { query = it.within(query) },
                                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                                        label = { Text(stringResource(Res.string.pick_search)) },
                                        singleLine = true,
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                // With one level left, both chips would show the same ones.
                                if (levels.size > 1) {
                                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ChoiceChip(selected = level.isEmpty(), onClick = { level = "" }, label = { Text(stringResource(Res.string.pick_all_levels)) })
                                        levels.forEach { l -> ChoiceChip(selected = level == l, onClick = { level = l }, label = { Text(l) }) }
                                    }
                                }
                                if (shown.isNotEmpty()) {
                                    TextButton(
                                        onClick = { vm.select(shown.map { it.id }) },
                                        // Its words, and not its edge, stand under what is over it.
                                        modifier = Modifier.offset(x = -Spacing.s),
                                        contentPadding = PaddingValues(horizontal = Spacing.s),
                                    ) { Text(stringResource(Res.string.pick_select_all)) }
                                }
                            }
                        }
                        if (shown.isEmpty()) {
                            item {
                                Text(
                                    stringResource(if (ui.words.isEmpty()) Res.string.pick_empty else Res.string.pick_none_found),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                        items(shown.chunked(columns), key = { row -> row.rowKey(atTop) { it.id } }) { row ->
                            Row(if (columns > 1) Modifier.height(IntrinsicSize.Min) else Modifier) {
                                row.forEach { w ->
                                    Column(Modifier.weight(1f).then(if (columns > 1) Modifier.fillMaxHeight().readWhole() else Modifier)) {
                                        WordRow(w, w.id in ui.selected, onToggle = { vm.toggle(w.id) }, onOpen = { opened = true; onOpenEntry(w.id) })
                                        if (columns > 1) Spacer(Modifier.weight(1f))
                                        HorizontalDivider(Modifier.padding(start = 58.dp, end = 16.dp))
                                    }
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The narrowest a word gets beside another on a wide layout. */
private val WORD_WIDTH = 340.dp
private const val MOST_COLUMNS = 5

@Composable
private fun WordRow(word: EasyWord, selected: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    // The box ticks the word; the rest of the row opens its page, as in Browse.
    val meaning = en(EnglishChoice.gloss(word.id, word.gloss))
    val term = fr(word.term)
    Row(
        // Two short of the page's margin, as the box has room of its own around it.
        Modifier.fillMaxWidth().padding(start = 2.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = selected,
            onCheckedChange = { onToggle() },
            modifier = Modifier.padding(vertical = 4.dp).semantics { contentDescription = "$term, $meaning, ${word.level}" },
        )
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).clickable(onClickLabel = stringResource(Res.string.action_open_entry), role = Role.Button, onClick = onOpen),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(saidInFrench(term), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
            Text(meaning, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text(word.level, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp))
        }
    }
}

@Composable
private fun SortButton(text: String, filled: Boolean, onClick: () -> Unit) {
    val pad = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    val size = Modifier.heightIn(min = 48.dp)
    val label = @Composable { Text(text, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
    if (filled) {
        Button(onClick, shapes = pressShapes(), modifier = size, contentPadding = pad) { label() }
    } else {
        OutlinedButton(onClick, shapes = pressShapes(), modifier = size, contentPadding = pad) { label() }
    }
}
