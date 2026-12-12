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

package app.ouilearn.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.srs.CardState
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.feedback.Feedback
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.EntryDetails
import app.ouilearn.ui.components.Headword
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.WordStatus
import app.ouilearn.ui.components.WordTools
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.frenchUi
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EntryLink(val kind: LinkKind, val id: String, val title: String, val titleFr: String?)

data class EntryUi(val entry: Entry?, val cards: List<CardEntity>, val settings: Settings, val note: String?)

class EntryViewModel(private val container: AppContainer, private val id: String) : ViewModel() {
    val state: StateFlow<EntryUi?> = combine(
        container.deck.observe(id),
        container.study.observeCards(id),
        container.settings.settings,
        container.deck.observeNote(id),
    ) { entry, cards, settings, note -> EntryUi(entry, cards, settings, note) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val custom = id.startsWith(DeckRepository.CUSTOM_PREFIX)

    /** Lessons, situations and texts where this word appears, for the links at the bottom. */
    private val _links = MutableStateFlow<List<EntryLink>>(emptyList())
    val links: StateFlow<List<EntryLink>> = _links.asStateFlow()

    /** Verb entries whose conjugated form matches this non-verb headword (e.g. est -> être). */
    private val _verbHomographs = MutableStateFlow<List<app.ouilearn.core.text.MarkWord>>(emptyList())
    val verbHomographs: StateFlow<List<app.ouilearn.core.text.MarkWord>> = _verbHomographs.asStateFlow()

    private var deleted = false

    init {
        viewModelScope.launch {
            container.deckReady.first { it }
            val entry = container.deck.get(id) ?: return@launch
            val lessons = container.deck.lessons().lessons.filter { id in it.words }
            val situations = container.deck.situations().filter { it.id in entry.uses }
            val marker = container.deck.wordMarker()
            val reading = container.deck.reading().texts
            val isVerb = entry.pos.orEmpty().lowercase().startsWith("verb")
            val homographs = if (!isVerb && ' ' !in entry.term.trim()) {
                withContext(Dispatchers.Default) {
                    marker.lookup(entry.term).entries
                        .filter { it.id != id && it.pos.orEmpty().lowercase().startsWith("verb") }
                        .distinctBy { it.id }
                        .take(3)
                }
            } else {
                emptyList()
            }
            _verbHomographs.value = homographs
            val texts = withContext(Dispatchers.Default) {
                reading.filter { t -> t.paragraphs.any { p -> marker.marks(p.fr).any { it.word.id == id } } }
            }
            _links.value = lessons.map { EntryLink(LinkKind.Lesson, it.id, it.title, it.titleFr) } +
                situations.map { EntryLink(LinkKind.Situation, it.id, it.title, it.titleFr) } +
                texts.map { EntryLink(LinkKind.Reading, it.id, it.title, it.title) }
        }
    }

    /** Puts the word at the front of the new cards. */
    fun learn() = viewModelScope.launch { container.study.prioritise(id) }

    fun flag(flag: Flag) = viewModelScope.launch {
        container.study.setFlag(id, flag, container.settings.current())
    }

    fun reset() = viewModelScope.launch { container.study.reset(id) }

    /** Saved in the app's scope, so a note typed just before leaving the screen isn't lost. */
    fun saveNote(text: String) {
        if (deleted) return
        container.scope.launch { container.deck.saveNote(id, text) }
    }

    fun delete(then: () -> Unit) = viewModelScope.launch {
        deleted = true
        container.deck.deleteCustom(id)
        then()
    }

    fun speak(text: String) = viewModelScope.launch {
        container.speaker.speak(text, container.settings.current())
    }

    override fun onCleared() {
        container.speaker.stop()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryScreen(
    id: String,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit = {},
    onNoteFocusChanged: (Boolean) -> Unit = {},
) {
    val vm = appViewModel(key = id) { EntryViewModel(it, id) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val links by vm.links.collectAsStateWithLifecycle()
    val verbHomographs by vm.verbHomographs.collectAsStateWithLifecycle()
    val french = frenchUi()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var reportOpen by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (!vm.custom) {
                        IconButton(onClick = { reportOpen = true }) {
                            Icon(Icons.Outlined.Flag, contentDescription = stringResource(R.string.report_title))
                        }
                    }
                    if (vm.custom) {
                        IconButton(onClick = { onEdit(id) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                },
            )
        },
    ) { padding ->
        val state = ui ?: return@Scaffold
        val entry = state.entry ?: return@Scaffold
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Headword(entry, state.settings, { vm.speak(it) }, Modifier.fillMaxWidth())
            if (verbHomographs.isNotEmpty()) {
                val summary = verbHomographs.joinToString(", ") { w ->
                    if (w.gloss.isNotBlank()) "${w.term} (${w.gloss})" else w.term
                }
                androidx.compose.material3.Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(R.string.entry_also_verb_form, summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
            EntryDetails(entry, state.settings, { vm.speak(it) })
            val headTerm = entry.termFor(state.settings.region)
            val conjugation = remember(headTerm, entry.pos) {
                app.ouilearn.core.text.FrenchConjugator.conjugate(headTerm, entry.pos)
            }
            if (conjugation != null) {
                app.ouilearn.ui.components.ConjugationSection(
                    conjugation = conjugation,
                    settings = state.settings,
                    onSpeak = { vm.speak(it) },
                    englishGloss = entry.en.firstOrNull(),
                )
            }

            HorizontalDivider()
            Text(stringResource(R.string.section_my_note), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            var draft by rememberSaveable(state.note) { mutableStateOf(state.note.orEmpty()) }
            val noteChanged = draft.trim() != state.note.orEmpty()
            // Leaving with Back doesn't always take the focus away first, so unsaved text is saved here too.
            val unsaved by rememberUpdatedState(draft.takeIf { noteChanged })
            DisposableEffect(Unit) {
                onDispose { unsaved?.let(vm::saveNote) }
            }
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth().onFocusChanged {
                    onNoteFocusChanged(it.isFocused)
                    if (!it.isFocused && noteChanged) vm.saveNote(draft)
                },
                placeholder = { Text(stringResource(R.string.note_hint)) },
                minLines = 2,
            )
            if (noteChanged) {
                TextButton(onClick = {
                    draft = draft.trim()
                    vm.saveNote(draft)
                }) { Text(stringResource(R.string.action_save)) }
            }

            HorizontalDivider()
            Text(stringResource(R.string.entry_your_progress), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            val flag = state.cards.firstOrNull()?.flag ?: Flag.None
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FlagChip(stringResource(R.string.status_shaky), flag == Flag.Shaky) { vm.flag(if (flag == Flag.Shaky) Flag.None else Flag.Shaky) }
                FlagChip(stringResource(R.string.status_mastered), flag == Flag.Mastered) { vm.flag(if (flag == Flag.Mastered) Flag.None else Flag.Mastered) }
                FlagChip(stringResource(R.string.status_ignored), flag == Flag.Ignored) { vm.flag(if (flag == Flag.Ignored) Flag.None else Flag.Ignored) }
            }
            Text(
                stringResource(R.string.entry_flags_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (WordTools.statusOf(state.cards) == WordStatus.New) {
                Button(onClick = vm::learn, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.word_add)) }
            } else if (WordTools.statusOf(state.cards) == WordStatus.Queued) {
                Text(stringResource(R.string.word_status_queued), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            if (entry.unlisted && state.cards.none { it.priority > 0 }) {
                val started = state.cards.any { it.state != CardState.New }
                Text(
                    stringResource(if (started) R.string.entry_unlisted_paused else R.string.entry_unlisted),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (started) {
                    OutlinedButton(onClick = vm::learn, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.entry_unlisted_keep))
                    }
                }
            }
            state.cards.sortedBy { it.direction }.forEach { CardSummary(it) }
            if (state.cards.any { it.state != CardState.New || it.flag != Flag.None || it.priority > 0 }) {
                OutlinedButton(onClick = { confirmReset = true }) { Text(stringResource(R.string.entry_reset)) }
            }
            if (links.isNotEmpty()) {
                HorizontalDivider()
                RelatedLinks(
                    stringResource(R.string.links_where_used),
                    links.map { AppLink(it.kind, it.id, if (french) it.titleFr ?: it.title else it.title) },
                    onOpenLink,
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.entry_delete_title)) },
            text = { Text(stringResource(R.string.entry_delete_body)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(onBack) }) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (reportOpen) {
        ui?.entry?.let { entry ->
            ReportDialog(
                onDismiss = { reportOpen = false },
                onSend = { problem, comment ->
                    reportOpen = false
                    Feedback.reportCard(context, entry, problem, comment)
                },
            )
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.entry_reset_title)) },
            text = { Text(stringResource(R.string.entry_reset_body)) },
            confirmButton = { TextButton(onClick = { confirmReset = false; vm.reset() }) { Text(stringResource(R.string.entry_reset)) } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun FlagChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
private fun CardSummary(card: CardEntity) {
    val direction = stringResource(if (card.direction == Direction.Recognition) R.string.direction_fr_en else R.string.direction_en_fr)
    val detail = when (card.state) {
        CardState.New -> stringResource(R.string.card_not_started)
        else -> stringResource(
            R.string.card_summary,
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(card.due)),
            card.reps,
            card.lapses,
        )
    }
    Column {
        Text(direction, style = MaterialTheme.typography.titleSmall)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
