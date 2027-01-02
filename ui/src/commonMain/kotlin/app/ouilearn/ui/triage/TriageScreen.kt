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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Level
import app.ouilearn.data.Autoplay
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.Sort
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.TriageHistory
import app.ouilearn.data.db.Flag
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.ComingBar
import app.ouilearn.ui.components.EqualButtons
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FoldHalves
import app.ouilearn.ui.components.HalfColumn
import app.ouilearn.ui.components.Headword
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LocalFold
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.headwordFor
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.lowWindow
import app.ouilearn.ui.components.pageFoot
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.ChoiceKeyHint
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.CentredLine
import app.ouilearn.ui.components.ExplicitPart
import app.ouilearn.ui.components.NewUnderFinger
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.centredPage
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.windowHeight
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.windowWidthDp
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_close
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.action_undo
import app.ouilearn.ui.res.today_easier_pick
import app.ouilearn.ui.res.triage_done_body
import app.ouilearn.ui.res.triage_done_title
import app.ouilearn.ui.res.triage_familiar
import app.ouilearn.ui.res.triage_familiar_help
import app.ouilearn.ui.res.triage_ignore
import app.ouilearn.ui.res.triage_ignore_help
import app.ouilearn.ui.res.triage_learn
import app.ouilearn.ui.res.triage_learn_help
import app.ouilearn.ui.res.triage_mix
import app.ouilearn.ui.res.triage_none_body
import app.ouilearn.ui.res.triage_none_title
import app.ouilearn.ui.res.triage_progress
import app.ouilearn.ui.res.triage_reassure
import app.ouilearn.ui.res.triage_title
import app.ouilearn.ui.res.triage_unsure
import app.ouilearn.ui.res.triage_unsure_help
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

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
class TriageViewModel(
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val settingsRepo: SettingsRepository,
    private val speaker: Speaker,
    private val study: StudyRepository,
    private val triageHistory: TriageHistory,
) : ViewModel() {
    private val _state = MutableStateFlow(TriageUi())
    val state: StateFlow<TriageUi> = _state.asStateFlow()

    private val queue = ArrayDeque<Entry>()
    private val history = triageHistory
    private var saving = false

    init {
        viewModelScope.launch {
            deckReady.first { it }
            _state.update { it.copy(settings = settingsRepo.current(), canUndo = history.all().isNotEmpty()) }
            refill()
            show()
        }
        viewModelScope.launch {
            settingsRepo.settings.collect { s -> _state.update { it.copy(settings = s) } }
        }
        viewModelScope.launch {
            deckReady.first { it }
            settingsRepo.settings
                .distinctUntilChangedBy { listOf(it.startLevel, it.decksToStudy, it.topics, it.regionsToStudy) }
                .flatMapLatest { study.observeUntriaged(it) }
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
                // Undo must find the word also when the page closes while its mark is being saved.
                withContext(NonCancellable) {
                    when (choice) {
                        Sort.Familiar -> study.setFlag(entry.id, Flag.Mastered, settings)
                        Sort.Unsure -> study.setFlag(entry.id, Flag.Shaky, settings)
                        Sort.Ignore -> study.setFlag(entry.id, Flag.Ignored, settings)
                        Sort.Learn -> study.prioritise(entry.id)
                    }
                    history.push(entry.id, choice)
                }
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
                // A word that has left the history is put back also when the page closes meanwhile.
                val undone = withContext(NonCancellable) { undoLast() }
                if (undone == null) {
                    // Nothing left that could be undone: keep the current word on screen rather than
                    // skipping past it, and grey out Undo.
                    _state.update { it.copy(canUndo = false) }
                    return@launch
                }
                val (entry, choice) = undone
                _state.value.entry?.let { queue.addFirst(it) }
                queue.removeAll { it.id == entry.id }
                queue.addFirst(entry)
                _state.update {
                    val count = it.counts[choice] ?: 0
                    if (count > 0) it.copy(sorted = it.sorted - 1, counts = it.counts + (choice to count - 1)) else it
                }
                show()
            } finally {
                saving = false
            }
        }
    }

    /** Puts the last word sorted back to new, and returns it. Null when there is none. */
    private suspend fun undoLast(): Pair<Entry, Sort>? {
        while (true) {
            val (id, choice) = history.pop() ?: return null
            val entry = deck.getAll(listOf(id))[id] ?: continue
            // Studied or changed elsewhere since: undoing would lose that, so skip it.
            if (study.undoSort(listOf(id), choice).isNotEmpty()) return entry to choice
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
                    val touched = study.touchedAmong(ids)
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
        viewModelScope.launch { settingsRepo.update { it.copy(mixEasierWords = on) } }
    }

    private suspend fun refill() {
        val ids = study.untriaged(_state.value.settings)
        val entries = deck.getAll(ids)
        val queued = queue.map { it.id }.toSet()
        ids.filter { it !in queued }.mapNotNull { entries[it] }.forEach { queue.addLast(it) }
    }

    private fun show() {
        val entry = queue.removeFirstOrNull()
        _state.update { it.copy(loading = false, entry = entry, canUndo = history.all().isNotEmpty()) }
        val settings = _state.value.settings
        if (entry != null && settings.autoplay != Autoplay.Never) speak(entry.headwordFor(settings))
    }

    fun speak(text: String) = speaker.speak(text, _state.value.settings)

    override fun onCleared() {
        speaker.stop()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TriageScreen(onClose: () -> Unit, onPickWords: () -> Unit) {
    val vm = appViewModel { TriageViewModel(it.deck, it.deckReady, it.settings, it.speaker, it.study, it.triageHistory) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val haptics = rememberHaptics(ui.settings.haptics)
    // A light tick for each word sorted, the same as changing tabs.
    fun sort(choice: Sort) {
        haptics.tick()
        vm.sort(choice)
    }
    // Back from the list, the words just sorted there shouldn't come up again here.
    LaunchedEffect(Unit) { vm.dropSorted() }
    ComeInWith(ready = !ui.loading)

    PageScaffold(
        topBar = {
            ScreenBar(
                stringResource(Res.string.triage_title),
                actions = {
                    InfoButton(FeatureInfo.EasierWords)
                    BarButton(stringResource(Res.string.today_easier_pick), "checklist", onClick = onPickWords) {
                        Tip(stringResource(Res.string.today_easier_pick)) {
                            IconButton(onClick = onPickWords) {
                                Icon(Icons.Outlined.Checklist, contentDescription = stringResource(Res.string.today_easier_pick))
                            }
                        }
                    }
                    BarButton(stringResource(Res.string.action_undo), "arrow.uturn.backward", onClick = vm::undo, enabled = ui.canUndo) {
                        Tip(stringResource(Res.string.action_undo)) {
                            IconButton(onClick = vm::undo, enabled = ui.canUndo) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = stringResource(Res.string.action_undo))
                            }
                        }
                    }
                },
                onBack = onClose,
            ) { barActions ->
                TopAppBar(
                    title = { BarTitle(stringResource(Res.string.triage_title)) },
                    navigationIcon = {
                        Tip(stringResource(Res.string.action_close)) {
                            IconButton(onClick = onClose) {
                                Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.action_close))
                            }
                        }
                    },
                    actions = barActions,
                )
            }
        },
    ) { padding ->
        // The Scaffold's padding already clears the navigation bar, which the buttons' own padding then leaves alone.
        Column(Modifier.padding(padding).consumeWindowInsets(padding).centredPage(halves = true)) {
            if (ui.loading) {
                ComingBar()
                return@Column
            }
            val entry = ui.entry
            // The choices stay where they are from word to word.
            NewUnderFinger(entry?.id)
            val fold = LocalFold.current
            // 1 to 4 sort the word, in the order the buttons read.
            val order = listOf(Sort.Learn, Sort.Unsure, Sort.Familiar, Sort.Ignore)
            AnswerKeys(count = order.size, choosing = true, onChoose = { sort(order[it]) }, onNext = null, enabled = entry != null)
            if (entry == null) {
                // Someone at the first level has never had anything to sort.
                val none = ui.settings.startLevel == Level.A1
                val said = @Composable {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(if (none) Res.string.triage_none_title else Res.string.triage_done_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                        Spacer(Modifier.heightIn(min = 8.dp))
                        Text(
                            stringResource(if (none) Res.string.triage_none_body else Res.string.triage_done_body),
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val done = @Composable { Button(onClick = onClose, shapes = pressShapes()) { Text(stringResource(Res.string.action_done)) } }
                if (fold != null) {
                    FoldHalves(fold, first = { HalfColumn(rememberScrollState()) { said() } }) { HalfColumn(rememberScrollState()) { done() } }
                    return@Column
                }
                HalfColumn(rememberScrollState()) {
                    Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        said()
                        done()
                    }
                }
                return@Column
            }

            val about: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        pluralStringResource(Res.plurals.triage_reassure, ui.left, grouped(ui.left)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        Modifier.fillMaxWidth().bleed(Spacing.s).heightIn(min = 48.dp).toggleable(value = ui.settings.mixEasierWords, role = Role.Switch, onValueChange = vm::setMix).padding(horizontal = Spacing.s),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(Res.string.triage_mix), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(checked = ui.settings.mixEasierWords, onCheckedChange = null)
                    }
                }
            }
            val progress: @Composable (Modifier) -> Unit = { modifier ->
                Text(
                    pluralStringResource(Res.plurals.triage_progress, ui.sorted, grouped(ui.sorted), grouped(ui.counts[Sort.Familiar] ?: 0), grouped(ui.counts[Sort.Learn] ?: 0)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = modifier,
                )
            }
            // With large text, or on a phone on its side, the word and its meaning need the room, so this comes after them.
            val large = largeText()
            val low = lowWindow()
            // On a small phone, the buttons' reminders and the count left it no room at all.
            val textSize = LocalDensity.current.fontScale
            val twoByTwo = windowWidthDp().dp - 32.dp >= maxOf(TWO_LARGE, TWO_WITH_REMINDERS * textSize)
            val tight = large && windowHeight() < (if (twoByTwo) ROOM_FOR_TWO_ROWS else ROOM_FOR_FOUR_ROWS) * textSize
            val word = @Composable {
                Headword(entry, ui.settings, vm::speak)
                Spacer(Modifier.heightIn(min = 16.dp))
                CentredLine(entry.en.joinToString("; ") { en(it) }, MaterialTheme.typography.titleMedium)
                ExplicitPart(entry, ui.settings, TextAlign.Center)
            }
            val reminders = !low && (!tight || fold != null)
            val choices = @Composable { modifier: Modifier ->
                BoxWithConstraints(modifier.fillMaxWidth()) {
                    val each = if (low && maxWidth >= FOUR_ACROSS * LocalDensity.current.fontScale) 4 else if (large && maxWidth < TWO_LARGE) 1 else 2
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf<@Composable () -> Unit>(
                            { SortButton(Res.string.triage_learn, Res.string.triage_learn_help.takeIf { reminders }, 0, filled = true) { sort(Sort.Learn) } },
                            { SortButton(Res.string.triage_unsure, Res.string.triage_unsure_help.takeIf { reminders }, 1) { sort(Sort.Unsure) } },
                            { SortButton(Res.string.triage_familiar, Res.string.triage_familiar_help.takeIf { reminders }, 2) { sort(Sort.Familiar) } },
                            { SortButton(Res.string.triage_ignore, Res.string.triage_ignore_help.takeIf { reminders }, 3) { sort(Sort.Ignore) } },
                        ).chunked(each).forEach { row -> EqualButtons(Modifier.fillMaxWidth()) { row.forEach { it() } } }
                    }
                }
            }
            if (fold != null) {
                FoldHalves(fold, first = { HalfColumn(rememberScrollState()) { Column(horizontalAlignment = Alignment.CenterHorizontally) { word() } } }) {
                    HalfColumn(rememberScrollState()) {
                        // A half has no foot to keep the choices in sight, so with large text they come first.
                        if (!large) about(Modifier)
                        if (!large) progress(Modifier.fillMaxWidth())
                        choices(Modifier)
                        if (large) progress(Modifier.fillMaxWidth())
                        if (large) about(Modifier)
                    }
                }
                return@Column
            }
            val aboutUnder = large || low
            if (!aboutUnder) about(Modifier.padding(horizontal = 16.dp))
            val cueScroll = rememberScrollState()
            ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(cueScroll).padding(horizontal = if (aboutUnder) 16.dp else 20.dp, vertical = if (low) 8.dp else 20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    word()
                    if (aboutUnder) about(Modifier.padding(top = 16.dp))
                    if (tight) progress(Modifier.fillMaxWidth())
                }
            }
            if (!tight) progress(Modifier.pageFoot().padding(horizontal = 16.dp))
            choices(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = if (low) 8.dp else 12.dp))
        }
    }
}

/** Two buttons side by side need this much to keep their lines whole with large text. */
private val TWO_LARGE = 520.dp

/** All four need this much at the usual text size to stand in one row, by their names alone. */
private val FOUR_ACROSS = 600.dp

/** A window with large text needs this much height, for each time the usual size, to show the word over the count and the buttons with their reminders, one under the other. */
private val ROOM_FOR_FOUR_ROWS = 520.dp

/** The same where the buttons stand two by two, each wide enough for its reminder. */
private val ROOM_FOR_TWO_ROWS = 340.dp

/** Two buttons need this much width, for each time the usual size, to keep their names on a line or two over their reminders. */
private val TWO_WITH_REMINDERS = 240.dp

/** A sorting choice with a one-line reminder of what it does, so no choice is a guess. A low window has no room for the reminder. */
@Composable
private fun SortButton(label: StringResource, help: StringResource?, index: Int, filled: Boolean = false, onClick: () -> Unit) {
    val pad = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    val least = if (help == null) 48.dp else 64.dp
    // Round at the usual height. With large text the button grows, and fully round ends would cut into its lines.
    val shapes = pressShapes(RoundedCornerShape(32.dp))
    val content: @Composable RowScope.() -> Unit = {
        ChoiceKeyHint(index, Modifier.padding(end = 10.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(label), textAlign = TextAlign.Center)
            if (help != null) Text(stringResource(help), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
    }
    if (filled) {
        FilledTonalButton(onClick = onClick, shapes = shapes, border = panelOutline(), contentPadding = pad, modifier = Modifier.heightIn(min = least), content = content)
    } else {
        OutlinedButton(onClick = onClick, shapes = shapes, contentPadding = pad, modifier = Modifier.heightIn(min = least), content = content)
    }
}
