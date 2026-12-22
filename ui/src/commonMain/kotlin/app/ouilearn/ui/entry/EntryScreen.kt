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

package app.ouilearn.ui.entry

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Region
import app.ouilearn.core.srs.CardState
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.ParticipleWords
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyDay
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Direction
import app.ouilearn.data.db.Flag
import app.ouilearn.data.mark
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ChoiceChip
import app.ouilearn.ui.components.ConfirmDialog
import app.ouilearn.ui.components.EntryDetails
import app.ouilearn.ui.components.Headword
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.OverviewBox
import app.ouilearn.ui.components.OverviewButton
import app.ouilearn.ui.components.OverviewFrame
import app.ouilearn.ui.components.OverviewGroup
import app.ouilearn.ui.components.OverviewSection
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SelectableText
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.WordStatus
import app.ouilearn.ui.components.WordTools
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.overviewRoom
import app.ouilearn.ui.components.overviewShown
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.regionLabel
import app.ouilearn.ui.feedback.rememberFeedback
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.platform.DateStyle
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.platform.rememberDateFormatter
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_delete
import app.ouilearn.ui.res.action_edit
import app.ouilearn.ui.res.action_save
import app.ouilearn.ui.res.card_not_started
import app.ouilearn.ui.res.card_summary
import app.ouilearn.ui.res.direction_en_fr
import app.ouilearn.ui.res.direction_fr_en
import app.ouilearn.ui.res.direction_listening
import app.ouilearn.ui.res.entry_also_verb_form
import app.ouilearn.ui.res.entry_delete_body
import app.ouilearn.ui.res.entry_delete_title
import app.ouilearn.ui.res.entry_exclude_again
import app.ouilearn.ui.res.entry_excluded
import app.ouilearn.ui.res.entry_excluded_included
import app.ouilearn.ui.res.entry_excluded_paused
import app.ouilearn.ui.res.entry_flags_help
import app.ouilearn.ui.res.entry_include_word
import app.ouilearn.ui.res.entry_participle_adjective
import app.ouilearn.ui.res.entry_participle_adjective_noun
import app.ouilearn.ui.res.entry_participle_from_verb
import app.ouilearn.ui.res.entry_participle_noun
import app.ouilearn.ui.res.entry_reset
import app.ouilearn.ui.res.entry_reset_body
import app.ouilearn.ui.res.entry_reset_title
import app.ouilearn.ui.res.entry_unlisted
import app.ouilearn.ui.res.entry_unlisted_keep
import app.ouilearn.ui.res.entry_unlisted_paused
import app.ouilearn.ui.res.entry_your_progress
import app.ouilearn.ui.res.links_where_used
import app.ouilearn.ui.res.note_hint
import app.ouilearn.ui.res.report_title
import app.ouilearn.ui.res.section_my_note
import app.ouilearn.ui.res.status_ignored
import app.ouilearn.ui.res.status_mastered
import app.ouilearn.ui.res.status_shaky
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.res.word_status_queued
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.CoroutineScope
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
import org.jetbrains.compose.resources.stringResource

data class EntryLink(val kind: LinkKind, val id: String, val title: String, val titleFr: String?)

data class EntryUi(val entry: Entry?, val cards: List<CardEntity>, val settings: Settings, val note: String?)

/**
 * A card made from a verb's present participle but spelled differently from it, or the verb it is
 * made from: on « fatiguer », the adjective « fatigant »; on « fatigant », the verb « fatiguer ».
 * [linkId] is the card the row opens, [term] the word it shows, [participle] the verb's present participle.
 */
data class ParticipleLink(val linkId: String, val term: String, val adjective: Boolean, val noun: Boolean, val participle: String, val toVerb: Boolean)

class EntryViewModel(
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val appScope: CoroutineScope,
    private val settingsRepo: SettingsRepository,
    private val speaker: Speaker,
    private val study: StudyRepository,
    private val id: String,
) : ViewModel() {
    val state: StateFlow<EntryUi?> = combine(
        deck.observe(id),
        study.observeCards(id),
        settingsRepo.settings,
        deck.observeNote(id),
    ) { entry, cards, settings, note -> EntryUi(entry, cards, settings, note) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val custom = id.startsWith(DeckRepository.CUSTOM_PREFIX)

    /** Lessons, situations and texts where this word appears, for the links at the bottom. */
    private val _links = MutableStateFlow<List<EntryLink>>(emptyList())
    val links: StateFlow<List<EntryLink>> = _links.asStateFlow()

    /** Verb entries whose conjugated form matches this non-verb headword (e.g. est -> être). */
    private val _verbHomographs = MutableStateFlow<List<app.ouilearn.core.text.MarkWord>>(emptyList())
    val verbHomographs: StateFlow<List<app.ouilearn.core.text.MarkWord>> = _verbHomographs.asStateFlow()

    private val _participleLink = MutableStateFlow<ParticipleLink?>(null)
    val participleLink: StateFlow<ParticipleLink?> = _participleLink.asStateFlow()

    private var deleted = false

    init {
        viewModelScope.launch {
            deckReady.first { it }
            val entry = deck.get(id) ?: return@launch
            val lessons = content.lessons().lessons.filter { id in it.words }
            val situations = content.situations().filter { it.id in entry.uses }
            val marker = deck.finder.wordMarker()
            val reading = content.reading().texts
            val isVerb = entry.pos.orEmpty().lowercase().startsWith("verb")
            val homographs = if (!isVerb && ' ' !in entry.term.trim()) {
                withContext(Dispatchers.Default) {
                    marker.lookup(entry.term).whole
                        .filter { it.id != id && it.pos.orEmpty().lowercase().startsWith("verb") }
                        .distinctBy { it.id }
                        .take(3)
                }
            } else {
                emptyList()
            }
            _verbHomographs.value = homographs
            _participleLink.value = participleLink(entry)
            val used = deck.finder.textUses().of(id).toSet()
            val texts = reading.filter { it.id in used }
            _links.value = lessons.map { EntryLink(LinkKind.Lesson, it.id, it.title, it.titleFr) } +
                situations.map { EntryLink(LinkKind.Situation, it.id, it.title, it.titleFr) } +
                texts.map { EntryLink(LinkKind.Reading, it.id, it.title, it.title) }
        }
    }

    private suspend fun participleLink(entry: Entry): ParticipleLink? {
        val words = ParticipleWords.wordsOf(entry.id).mapNotNull { deck.get(it) }
        if (words.isNotEmpty()) {
            val participle = FrenchConjugator.conjugate(entry.term, entry.pos)?.presentParticiple ?: return null
            return ParticipleLink(
                linkId = words.first().id,
                term = words.first().term,
                adjective = words.any { it.pos == "adjectif" },
                noun = words.any { it.pos == "nom" },
                participle = participle,
                toVerb = false,
            )
        }
        val verb = ParticipleWords.verbOf(entry.id)?.let { deck.get(it) } ?: return null
        val participle = FrenchConjugator.conjugate(verb.term, verb.pos)?.presentParticiple ?: return null
        return ParticipleLink(verb.id, verb.term, adjective = false, noun = false, participle = participle, toVerb = true)
    }

    /** Puts the word at the front of the new cards. */
    fun learn() = viewModelScope.launch { study.prioritise(id) }

    fun exclude() = viewModelScope.launch { study.unprioritise(id) }

    fun flag(flag: Flag) = viewModelScope.launch {
        study.setFlag(id, flag, settingsRepo.current())
    }

    fun reset() = viewModelScope.launch { study.reset(id) }

    /** Saved in the app's scope, so a note typed just before leaving the screen isn't lost. */
    fun saveNote(text: String) {
        if (deleted) return
        appScope.launch { deck.saveNote(id, text) }
    }

    fun delete(then: () -> Unit) = viewModelScope.launch {
        deleted = true
        deck.own.delete(id)
        then()
    }

    fun speak(text: String) = viewModelScope.launch {
        speaker.speak(text, settingsRepo.current())
    }

    override fun onCleared() {
        speaker.stop()
    }
}

@Composable
fun EntryScreen(
    id: String,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit = {},
    onNoteFocusChanged: (Boolean) -> Unit = {},
    inPane: Boolean = false,
) {
    if (inPane) {
        // Beside the Browse list the word has the pane to itself, in one column.
        EntryPage(id, beside = false, onBack, onEdit, onOpenLink, onNoteFocusChanged, inPane = true)
    } else {
        OverviewFrame { beside -> EntryPage(id, beside, onBack, onEdit, onOpenLink, onNoteFocusChanged, inPane = false) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryPage(
    id: String,
    beside: Boolean,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onNoteFocusChanged: (Boolean) -> Unit,
    inPane: Boolean,
) {
    val vm = appViewModel(key = id) { EntryViewModel(it.content, it.deck, it.deckReady, it.scope, it.settings, it.speaker, it.study, id) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val links by vm.links.collectAsStateWithLifecycle()
    val verbHomographs by vm.verbHomographs.collectAsStateWithLifecycle()
    val participleLink by vm.participleLink.collectAsStateWithLifecycle()
    val french = frenchUi()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var reportOpen by rememberSaveable { mutableStateOf(false) }
    val feedback = rememberFeedback()

    PageScaffold(
        topBar = {
            ScreenBar(
                "",
                actions = {
                    OverviewButton()
                    if (!vm.custom) {
                        if (reportButtonsOn()) {
                            BarButton(stringResource(Res.string.report_title), "flag", onClick = { reportOpen = true }) {
                                Tip(stringResource(Res.string.report_title)) {
                                    IconButton(onClick = { reportOpen = true }) {
                                        Icon(Icons.Outlined.Flag, contentDescription = stringResource(Res.string.report_title))
                                    }
                                }
                            }
                        }
                    }
                    if (vm.custom) {
                        BarButton(stringResource(Res.string.action_edit), "pencil", onClick = { onEdit(id) }) {
                            Tip(stringResource(Res.string.action_edit)) {
                                IconButton(onClick = { onEdit(id) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = stringResource(Res.string.action_edit))
                                }
                            }
                        }
                        BarButton(stringResource(Res.string.action_delete), "trash", onClick = { confirmDelete = true }) {
                            Tip(stringResource(Res.string.action_delete)) {
                                IconButton(onClick = { confirmDelete = true }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = stringResource(Res.string.action_delete))
                                }
                            }
                        }
                    }
                },
                onBack = if (inPane) null else onBack,
            ) { barActions ->
                TopAppBar(
                    title = {},
                    // Beside the Browse list there is nothing to go back to: the list stays in view.
                    navigationIcon = {
                        if (!inPane) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Tip(stringResource(Res.string.action_back)) {
                                    IconButton(onClick = onBack) {
                                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                                    }
                                }
                                OverviewButton(leading = true)
                            }
                        }
                    },
                    actions = barActions,
                )
            }
        },
    ) { padding ->
        val state = ui ?: return@PageScaffold
        val entry = state.entry ?: return@PageScaffold
        val meets = links.map { AppLink(it.kind, it.id, if (french) it.titleFr ?: it.title else it.title) }
        val cueScroll = rememberScrollState()
        OverviewBox(Modifier.padding(padding).consumeWindowInsets(padding)) {
            ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().imePadding().overviewRoom(beside)) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(cueScroll).padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // With a mouse, everything above the note can be selected and copied.
                    SelectableText {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Headword(entry, state.settings, { vm.speak(it) }, Modifier.fillMaxWidth())
                            if (verbHomographs.isNotEmpty()) {
                                val summary = verbHomographs.map { w ->
                                    if (w.gloss.isNotBlank()) "${fr(w.term)} (${en(w.gloss)})" else fr(w.term)
                                }.joinToString(", ")
                                androidx.compose.material3.Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = MaterialTheme.shapes.medium,
                                    border = panelOutline(),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        stringResource(Res.string.entry_also_verb_form, summary),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    )
                                }
                            }
                            EntryDetails(entry, state.settings, { vm.speak(it) })
                            participleLink?.let { link -> ParticipleRow(link) { onOpenLink(AppLink(LinkKind.Word, link.linkId, link.term)) } }
                            val headTerm = entry.termFor(state.settings.region)
                            val conjugation = remember(headTerm, entry.pos) {
                                app.ouilearn.core.text.FrenchConjugator.conjugate(headTerm, entry.pos)
                            }
                            if (conjugation != null) {
                                app.ouilearn.ui.components.ConjugationSection(
                                    conjugation = conjugation,
                                    settings = state.settings,
                                    onSpeak = { vm.speak(it) },
                                    // A word only the other region uses still gets its English.
                                    englishGloss = ConjugationVerb.glossFor(entry.en, headTerm, state.settings.region)
                                        ?: ConjugationVerb.glossFor(entry.en, headTerm),
                                )
                            }
                        }
                    }

                    if (!overviewShown(beside)) EntryYours(state, entry, meets, vm, onNoteFocusChanged, onReset = { confirmReset = true }, onOpenLink)
                }
            }
            Overview(beside, Modifier.imePadding(), readFirst = false) {
                EntryOverview(state, entry, meets, vm, onNoteFocusChanged, onReset = { confirmReset = true }, onOpenLink)
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(Res.string.entry_delete_title),
            text = stringResource(Res.string.entry_delete_body),
            confirm = stringResource(Res.string.action_delete),
            cancel = stringResource(Res.string.action_cancel),
            onConfirm = { confirmDelete = false; vm.delete(onBack) },
            onCancel = { confirmDelete = false },
            destructive = true,
        )
    }
    if (reportOpen) {
        ui?.entry?.let { entry ->
            ReportDialog(
                onDismiss = { reportOpen = false },
                onSend = { problem, comment ->
                    reportOpen = false
                    feedback.reportCard(entry, problem, comment)
                },
            )
        }
    }
    if (confirmReset) {
        ConfirmDialog(
            title = stringResource(Res.string.entry_reset_title),
            text = stringResource(Res.string.entry_reset_body),
            confirm = stringResource(Res.string.entry_reset),
            cancel = stringResource(Res.string.action_cancel),
            onConfirm = { confirmReset = false; vm.reset() },
            onCancel = { confirmReset = false },
            destructive = true,
        )
    }
}

/**
 * What is the learner's own on the word page: the note, the word's place in their study and where
 * they'll meet it. Down a narrow page it follows the word's details; on a wide one the same parts
 * make up the overview beside them (see [EntryOverview]).
 */
@Composable
private fun EntryYours(
    state: EntryUi,
    entry: Entry,
    links: List<AppLink>,
    vm: EntryViewModel,
    onNoteFocusChanged: (Boolean) -> Unit,
    onReset: () -> Unit,
    onOpenLink: (AppLink) -> Unit,
) {
    SectionTitle(stringResource(Res.string.section_my_note))
    EntryNote(state, vm, onNoteFocusChanged)
    SectionTitle(stringResource(Res.string.entry_your_progress))
    EntryFlags(state, vm)
    EntryStudy(state, entry, vm)
    EntryCards(state, onReset)
    RelatedLinks(stringResource(Res.string.links_where_used), links, onOpenLink)
}

@Composable
private fun EntryOverview(
    state: EntryUi,
    entry: Entry,
    links: List<AppLink>,
    vm: EntryViewModel,
    onNoteFocusChanged: (Boolean) -> Unit,
    onReset: () -> Unit,
    onOpenLink: (AppLink) -> Unit,
) {
    OverviewSection(stringResource(Res.string.section_my_note)) { EntryNote(state, vm, onNoteFocusChanged) }
    OverviewSection(stringResource(Res.string.entry_your_progress)) {
        OverviewGroup {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { EntryFlags(state, vm) }
            EntryStudy(state, entry, vm)
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) { EntryCards(state, onReset) }
        }
    }
    RelatedLinks(stringResource(Res.string.links_where_used), links, onOpenLink)
}

@Composable
private fun EntryNote(state: EntryUi, vm: EntryViewModel, onNoteFocusChanged: (Boolean) -> Unit) {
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
        placeholder = { Text(stringResource(Res.string.note_hint)) },
        minLines = 2,
    )
    if (noteChanged) {
        TextButton(onClick = {
            draft = draft.trim()
            vm.saveNote(draft)
        }) { Text(stringResource(Res.string.action_save)) }
    }
}

/** The marks a learner can put on a word, with what each one does. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryFlags(state: EntryUi, vm: EntryViewModel) {
    val flag = state.cards.mark()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FlagChip(stringResource(Res.string.status_mastered), flag == Flag.Mastered) { vm.flag(if (flag == Flag.Mastered) Flag.None else Flag.Mastered) }
        FlagChip(stringResource(Res.string.status_shaky), flag == Flag.Shaky) { vm.flag(if (flag == Flag.Shaky) Flag.None else Flag.Shaky) }
        FlagChip(stringResource(Res.string.status_ignored), flag == Flag.Ignored) { vm.flag(if (flag == Flag.Ignored) Flag.None else Flag.Ignored) }
    }
    Text(
        stringResource(Res.string.entry_flags_help),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Whether the word is in the learner's cards, and the button that changes it. */
@Composable
private fun EntryStudy(state: EntryUi, entry: Entry, vm: EntryViewModel) {
    if (WordTools.statusOf(state.cards) == WordStatus.New) {
        Button(onClick = vm::learn, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(Res.string.word_add), textAlign = TextAlign.Center) }
    } else if (WordTools.statusOf(state.cards) == WordStatus.Queued) {
        Text(stringResource(Res.string.word_status_queued), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
    if (entry.unlisted && state.cards.none { it.priority > 0 }) {
        val started = state.cards.any { it.state != CardState.New }
        Text(
            stringResource(if (started) Res.string.entry_unlisted_paused else Res.string.entry_unlisted),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (started) {
            OutlinedButton(onClick = vm::learn, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.entry_unlisted_keep), textAlign = TextAlign.Center)
            }
        }
    }
    // A word from the region the learner doesn't study stays out of new cards and reviews unless
    // they include it here, which gives it a priority like Add to my cards does.
    if (entry.region != Region.All && state.settings.regionsToStudy.none { it == entry.region }) {
        val included = state.cards.any { it.priority > 0 }
        val started = state.cards.any { it.state != CardState.New }
        Text(
            stringResource(
                when {
                    included -> Res.string.entry_excluded_included
                    started -> Res.string.entry_excluded_paused
                    else -> Res.string.entry_excluded
                },
                regionLabel(entry.region),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (included) {
            OutlinedButton(onClick = vm::exclude, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.entry_exclude_again), textAlign = TextAlign.Center)
            }
        } else if (started) {
            OutlinedButton(onClick = vm::learn, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.entry_include_word), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun EntryCards(state: EntryUi, onReset: () -> Unit) {
    // A listening card shows only while listening cards are on, or once it has been studied.
    state.cards
        .filter { it.direction != Direction.Listening || state.settings.listeningCards || it.state != CardState.New }
        .sortedBy { it.direction }
        .forEach { CardSummary(it, state.settings.dayStartHour) }
    if (state.cards.any { it.state != CardState.New || it.flag != Flag.None || it.priority > 0 }) {
        OutlinedButton(onClick = onReset, shapes = pressShapes()) { Text(stringResource(Res.string.entry_reset)) }
    }
}

@Composable
private fun FlagChip(label: String, selected: Boolean, onClick: () -> Unit) {
    ChoiceChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
private fun CardSummary(card: CardEntity, dayStartHour: Int) {
    val direction = stringResource(
        when (card.direction) {
            Direction.Recognition -> Res.string.direction_fr_en
            Direction.Production -> Res.string.direction_en_fr
            Direction.Listening -> Res.string.direction_listening
        },
    )
    val detail = when (card.state) {
        CardState.New -> stringResource(Res.string.card_not_started)
        else -> stringResource(
            Res.string.card_summary,
            // The study day the card comes up on: one due at 2 a.m. belongs to the evening before.
            rememberDateFormatter(DateStyle.Medium)(StudyDay(dayStartHour).date(card.due)),
            card.reps,
            card.lapses,
        )
    }
    Column {
        Text(direction, style = MaterialTheme.typography.titleSmall)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A heading on the word page, set like the headings of the word's details above it. */
@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
}

/**
 * « Adjective: fatigant. The present participle is fatiguant. » on a verb's page, or the verb on its
 * adjective's page. The whole row opens the other card.
 */
@Composable
private fun ParticipleRow(link: ParticipleLink, onOpen: () -> Unit) {
    val text = when {
        link.toVerb -> stringResource(Res.string.entry_participle_from_verb, link.term, link.participle)
        link.adjective && link.noun -> stringResource(Res.string.entry_participle_adjective_noun, link.term, link.participle)
        link.noun -> stringResource(Res.string.entry_participle_noun, link.term, link.participle)
        else -> stringResource(Res.string.entry_participle_adjective, link.term, link.participle)
    }
    val presses = remember { MutableInteractionSource() }
    androidx.compose.material3.Surface(
        onClick = onOpen,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        border = panelOutline(),
        interactionSource = presses,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { role = Role.Button },
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Chevron(Modifier.padding(start = 8.dp), presses = presses)
        }
    }
}
