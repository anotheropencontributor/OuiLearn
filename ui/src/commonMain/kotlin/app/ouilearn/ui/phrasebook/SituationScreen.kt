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

package app.ouilearn.ui.phrasebook

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.data.NotePage
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.LocalPairedColumns
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.MoreButton
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.OverviewBox
import app.ouilearn.ui.components.OverviewButton
import app.ouilearn.ui.components.OverviewFrame
import app.ouilearn.ui.components.OverviewGroup
import app.ouilearn.ui.components.OverviewProgress
import app.ouilearn.ui.components.StaysAtTop
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.WordMarks
import app.ouilearn.ui.components.infoItem
import app.ouilearn.ui.components.keyAtTop
import app.ouilearn.ui.components.overviewRoom
import app.ouilearn.ui.components.overviewShown
import app.ouilearn.ui.components.readWhole
import app.ouilearn.ui.components.rowKey
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.entry.reportItem
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.NotesOnPage
import app.ouilearn.ui.notes.WriteNoteButton
import app.ouilearn.ui.res.practice_situations
import app.ouilearn.ui.res.situation_progress
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.AlternativeTarget
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.deck.Situation
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.CardTags
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.MarkedText
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.TextPart
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.WordSheetHost
import app.ouilearn.ui.components.WordTools
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.links_lessons
import app.ouilearn.ui.res.report_title_situation
import app.ouilearn.ui.res.situation_add_all
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.res.word_status_queued
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Formal first, vulgar last, so the list reads like a register ladder. */
val REGISTER_ORDER = listOf(
    Register.Literary, Register.Formal, Register.Neutral, Register.Technical,
    Register.Informal, Register.Slang, Register.Vulgar,
)

fun Entry.registerRank() = REGISTER_ORDER.indexOf(register)

data class SituationUi(
    val situation: Situation,
    val entries: List<Entry>,
    val settings: Settings,
    val lessons: List<Lesson> = emptyList(),
    val queued: Set<String> = emptySet(),
    val untouched: Set<String> = emptySet(),
    /** For each expression, the cards of the other ways to say it, by what they are. */
    val beside: Map<String, Map<String, AlternativeTarget>> = emptyMap(),
) {
    /** Whether What would you say? asks it. */
    val asked: Boolean get() = entries.size >= PractiseViewModel.LEAST
}

class SituationViewModel(
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val appScope: CoroutineScope,
    private val settingsRepo: SettingsRepository,
    private val speaker: Speaker,
    private val study: StudyRepository,
    id: String,
) : ViewModel() {
    private val _state = MutableStateFlow<SituationUi?>(null)
    val state: StateFlow<SituationUi?> = _state.asStateFlow()
    val words = WordTools(deck, deckReady, settingsRepo, speaker, study, viewModelScope) { added -> _state.update { it?.copy(queued = it.queued + added) } }

    /** Puts an expression at the front of the new cards. */
    fun learn(entryId: String) = viewModelScope.launch {
        study.prioritise(entryId)
        _state.update { it?.copy(queued = it.queued + entryId) }
    }

    /** Puts every expression of the situation that hasn't been started at the front of the new cards. */
    fun learnAll() {
        val ids = _state.value?.let { it.untouched - it.queued }.orEmpty()
        if (ids.isEmpty()) return
        _state.update { it?.copy(queued = it.queued + ids) }
        // In the app's scope, so leaving the page straight away still adds every one.
        appScope.launch { study.prioritiseAll(ids) }
    }

    fun speak(text: String) = viewModelScope.launch { speaker.speak(text, settingsRepo.current()) }

    /** Words get started on their own pages between visits, so which ones are new is read again on return. */
    private val visits = MutableStateFlow(0)

    fun refresh() = visits.update { it + 1 }

    init {
        viewModelScope.launch {
            deckReady.first { it }
            val situation = content.situations().firstOrNull { it.id == id } ?: return@launch
            val all = deck.trainers.situationEntries().filter { id in it.uses }
            val lessons = content.lessons().lessons.filter { id in it.situations }
            val beside = all.associate { it.id to deck.namedBeside(it).targets }
            combine(settingsRepo.settings, visits) { settings, _ -> settings }.collect { settings ->
                val entries = all
                    .filter { settings.showOtherRegion || it.region == Region.All || it.region == settings.region }
                    .sortedWith(compareBy<Entry>({ it.registerRank() }, { it.level }))
                val touched = study.touchedAmong(entries.map { it.id })
                _state.update { prev ->
                    SituationUi(
                        situation, entries, settings, lessons,
                        queued = prev?.queued.orEmpty(),
                        untouched = entries.map { it.id }.toSet() - touched,
                        beside = beside,
                    )
                }
            }
        }
    }

    override fun onCleared() {
        speaker.stop()
    }
}

@Composable
fun SituationScreen(
    id: String,
    onBack: (() -> Unit)?,
    onOpenEntry: (String) -> Unit,
    onOpenLesson: (String) -> Unit = {},
    onMakeOwn: (String) -> Unit = {},
    onOpenGrammar: (String) -> Unit = {},
    onPractise: () -> Unit = {},
    onOpenNote: (Any) -> Unit = {},
) {
    OverviewFrame(paired = true) { beside -> SituationPage(id, beside, onBack, onOpenEntry, onOpenLesson, onMakeOwn, onOpenGrammar, onPractise, onOpenNote) }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SituationPage(
    id: String,
    beside: Boolean,
    onBack: (() -> Unit)?,
    onOpenEntry: (String) -> Unit,
    onOpenLesson: (String) -> Unit,
    onMakeOwn: (String) -> Unit,
    onOpenGrammar: (String) -> Unit,
    onPractise: () -> Unit,
    onOpenNote: (Any) -> Unit,
) {
    val vm = appViewModel(key = id) { SituationViewModel(it.content, it.deck, it.deckReady, it.scope, it.settings, it.speaker, it.study, id) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val marks by vm.words.marks.collectAsStateWithLifecycle()
    val sheet by vm.words.sheet.collectAsStateWithLifecycle()
    val french = frenchUi()
    LifecycleResumeEffect(vm) {
        vm.refresh()
        onPauseOrDispose {}
    }
    WordSheetHost(vm.words, sheet, onOpenEntry = onOpenEntry, onMakeOwn = onMakeOwn, onOpenGrammar = onOpenGrammar)

    if (onBack != null) ComeInWith(ready = ui != null)
    PageScaffold(
        topBar = {
            BackBar(fr(ui?.situation?.title(french).orEmpty()), onBack) {
                WriteNoteButton(NotePage(NoteLinkKind.Situation, id))
                OverviewButton()
                val situation = ui?.situation
                if (LocalWideLayout.current) {
                    ReportButton("Situation", situation?.title(false), id, Res.string.report_title_situation)
                    InfoButton(FeatureInfo.Situations)
                } else {
                    MoreButton(listOfNotNull(situation?.let { reportItem("Situation", it.title(false), it.id, Res.string.report_title_situation) }, infoItem(FeatureInfo.Situations)))
                }
            }
        },
    ) { padding ->
        val s = ui ?: return@PageScaffold StillReading(padding)
        val cueList = androidx.compose.foundation.lazy.rememberLazyListState()
        val panel = overviewShown(beside)
        OverviewBox(Modifier.padding(padding)) {
            LazyScrollCueBox(state = cueList, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().overviewRoom(beside)) {
                BoxWithConstraints {
                    val columns = LocalPairedColumns.current
                    val atTop = cueList.keyAtTop(columns)
                    cueList.StaysAtTop(beside)
                    LazyColumn(
                        Modifier.fillMaxSize(), state = cueList,
                        // Beside the overview the first card starts level with it.
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (beside) 8.dp else 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Beside the overview, the list is the expressions alone.
                        if (!beside) {
                            item {
                                Text(fr(s.situation.prompt(frenchUi())), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        val toAdd = (s.untouched - s.queued).size
                        if (toAdd > 1 && !beside) {
                            item(key = "add-all") {
                                OutlinedButton(onClick = vm::learnAll, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(pluralStringResource(Res.plurals.situation_add_all, toAdd, toAdd))
                                }
                            }
                        }
                        if (s.asked && !beside) item(key = "practise") { PractiseButton(onPractise) }
                        if (columns == 1) {
                            items(s.entries, key = { it.id }) { entry -> ExpressionCard(entry, s, vm, marks, onOpenEntry, onOpenGrammar, Modifier.fillMaxWidth()) }
                        } else {
                            val card = (this@BoxWithConstraints.maxWidth - 32.dp - 12.dp * (columns - 1)) / columns
                            items(s.entries.chunked(columns), key = { row -> row.rowKey(atTop) { it.id } }) { row ->
                                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    row.forEach { entry -> ExpressionCard(entry, s, vm, marks, onOpenEntry, onOpenGrammar, Modifier.width(card).fillMaxHeight().readWhole(), card) }
                                }
                            }
                        }
                        if (s.lessons.isNotEmpty() && !panel) {
                            item(key = "lessons") {
                                RelatedLinks(
                                    stringResource(Res.string.links_lessons),
                                    s.lessons.map { AppLink(LinkKind.Lesson, it.id, it.title(french)) },
                                    { onOpenLesson(it.id) },
                                    Modifier.padding(top = 8.dp),
                                )
                            }
                        }
                        item(key = "notes") { NotesOnPage(NotePage(NoteLinkKind.Situation, id), onOpenNote, Modifier.padding(top = 8.dp)) }
                    }
                }
            }
            Overview(beside) { SituationOverview(s, french, onLearnAll = vm::learnAll, onPractise = onPractise, onOpenLesson = onOpenLesson) }
        }
    }
}

/**
 * One of the situation's expressions: how it is said, what it means, and other ways to say it. A card
 * as tall as the one beside it needs its [width], or lines that wrap are left out of its height.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpressionCard(entry: Entry, s: SituationUi, vm: SituationViewModel, marks: WordMarks?, onOpenEntry: (String) -> Unit, onOpenGrammar: (String) -> Unit, modifier: Modifier, width: Dp? = null) {
    Panel(onClick = { onOpenEntry(entry.id) }, modifier = modifier) {
        // The headword is level with its speaker, whose own room is the margin around it.
        Row(Modifier.padding(start = 16.dp, top = 4.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
                // The room under it is for tags on a line of their own: under one line the speaker leaves more.
                modifier = Modifier.weight(1f).padding(top = 12.dp, bottom = 6.dp),
            ) {
                // Tags describe the word shown, which may be the learner's regional variant.
                Text(saidInFrench(fr(entry.term)), style = ExampleStyle.copy(fontFamily = LocalCardFont.current), modifier = Modifier.flowItem(width?.minus(16.dp + 4.dp + 48.dp)))
                val notMet = entry.level >= s.settings.startLevel && marks?.underline == true && entry.id in s.untouched
                CardTags(level = entry.level.takeIf { notMet }, region = entry.region, register = entry.register)
            }
            Tip(stringResource(Res.string.action_listen)) {
                IconButton(onClick = { vm.speak(entry.term) }) {
                    Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(Res.string.action_listen))
                }
            }
        }
        // The button has room of its own under its words.
        val button = entry.id in s.untouched && entry.id !in s.queued
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = if (button) 4.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(entry.en.joinToString("; ") { en(it) }, style = MaterialTheme.typography.bodyMedium)
            val more = alternatives(entry, s.settings)
            if (more.isNotEmpty()) {
                val room = width?.minus(32.dp)
                val targets = more.map { alt -> alt.card?.let(AlternativeTarget::Card) ?: s.beside[entry.id]?.get(alt.term) }
                // Where one can be pressed, every line is as high as that one, so that they stand evenly.
                val high = if (targets.any { it is AlternativeTarget.Card || it is AlternativeTarget.Grammar }) 48.dp else 26.dp
                // Those without an arrow between them have only the gap to keep them from reading as one sentence.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    more.forEachIndexed { i, alt ->
                        val target = targets[i]
                        val open: (() -> Unit)? = when (target) {
                            is AlternativeTarget.Card -> ({ onOpenEntry(target.id) })
                            is AlternativeTarget.Grammar -> ({ onOpenGrammar(target.term) })
                            else -> null
                        }
                        val opens = if (open == null) Modifier else Modifier.clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = open)
                        Row(opens.heightIn(min = high).flowItem(room), verticalAlignment = Alignment.CenterVertically) {
                            // Its tags go to the next line with it.
                            FlowRow(Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                                MarkedText(
                                    fr(alt.term),
                                    remember(marks) { marks?.copy(underline = false, part = TextPart.Term) }.takeIf { target == AlternativeTarget.Words },
                                    MaterialTheme.typography.bodyMedium,
                                    onWord = vm.words::open,
                                    modifier = Modifier.flowItem(room),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                CardTags(region = alt.region, register = alt.register?.takeIf { it != Register.Neutral })
                            }
                            if (open != null) Chevron(Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
            entry.examples.firstOrNull()?.let {
                MarkedText(
                    fr("« ${it.fr} »"),
                    marks,
                    MaterialTheme.typography.bodySmall,
                    onWord = vm.words::open,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            when {
                entry.id in s.queued -> Text(
                    stringResource(Res.string.word_status_queued),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                button -> TextButton(
                    onClick = { vm.learn(entry.id) },
                    contentPadding = PaddingValues(horizontal = 0.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(Res.string.word_add), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/**
 * What stands in a FlowRow of a card whose height is asked for before it is drawn. The FlowRow takes
 * each item for as narrow as its longest word unless the item has a width: its text on one line, or
 * all the [room] there is.
 */
private fun Modifier.flowItem(room: Dp?): Modifier = if (room == null) this else widthIn(max = room).width(IntrinsicSize.Max)

/**
 * The overview beside a situation on a wide page: what it is for, how many of its expressions are
 * in the learner's cards with the way to add the rest, and the lessons that teach it.
 */
@Composable
private fun SituationOverview(s: SituationUi, french: Boolean, onLearnAll: () -> Unit, onPractise: () -> Unit, onOpenLesson: (String) -> Unit) {
    Text(fr(s.situation.prompt(french)), style = MaterialTheme.typography.bodyLarge)
    val toAdd = (s.untouched - s.queued).size
    val total = s.entries.size
    if (total > 0) {
        OverviewGroup {
            OverviewProgress((total - toAdd).toFloat() / total, pluralStringResource(Res.plurals.situation_progress, total, total - toAdd, total))
            if (toAdd > 1) {
                OutlinedButton(onClick = onLearnAll, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(pluralStringResource(Res.plurals.situation_add_all, toAdd, toAdd), textAlign = TextAlign.Center)
                }
            }
            if (s.asked) PractiseButton(onPractise)
        }
    }
    if (s.lessons.isNotEmpty()) {
        RelatedLinks(stringResource(Res.string.links_lessons), s.lessons.map { AppLink(LinkKind.Lesson, it.id, it.title(french)) }, { onOpenLesson(it.id) })
    }
}

/** Asks this situation first in What would you say? */
@Composable
private fun PractiseButton(onPractise: () -> Unit) {
    Button(onClick = onPractise, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(Res.string.practice_situations), textAlign = TextAlign.Center)
    }
}

fun alternatives(entry: Entry, settings: Settings): List<Alternative> =
    (entry.variants + entry.synonyms)
        .filter { settings.showOtherRegion || it.region == Region.All || it.region == settings.region }
        .filter { it.term != entry.term }
        .sortedBy { REGISTER_ORDER.indexOf(it.register ?: Register.Neutral) }
