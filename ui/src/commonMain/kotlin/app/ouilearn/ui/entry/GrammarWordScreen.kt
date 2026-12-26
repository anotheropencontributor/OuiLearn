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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.text.MarkWord
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.ui.LeaveLinksButton
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.shownTitle
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.feedback.rememberFeedback
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.grammar.title
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.grammar_word_open_card
import app.ouilearn.ui.res.grammar_word_tag
import app.ouilearn.ui.res.links_taught_in
import app.ouilearn.ui.res.links_where_used
import app.ouilearn.ui.res.mistakes_title
import app.ouilearn.ui.res.report_title_word
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.res.word_grammar
import app.ouilearn.ui.theme.LocalCardFont
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

data class GrammarWordUi(
    val word: MarkWord,
    /** Lessons about this word. */
    val taught: List<EntryLink> = emptyList(),
    /** The points of grammar those lessons teach. */
    val points: List<GrammarPoint> = emptyList(),
    val mistakes: List<Mistake> = emptyList(),
    /** Other lessons, and texts, that use it. */
    val links: List<EntryLink> = emptyList(),
    /** The learner's own card for this word, once they added one. */
    val ownCardId: String? = null,
)

/** Makes a grammar word one of the learner's own cards, first among the new ones, and returns the card's id. */
internal suspend fun addGrammarWord(word: MarkWord, deck: DeckRepository, study: StudyRepository): String {
    val entry = Entry(
        id = "",
        type = if (' ' in word.term.trim()) EntryType.Expression else EntryType.Word,
        term = word.term,
        en = listOf(word.gloss),
        // A grammar word is one of the first words anyone learns, whatever their level.
        level = Level.A1,
        notes = word.note,
    )
    // The card and its place in the new cards are saved together, even if the page closes meanwhile.
    return withContext(NonCancellable) {
        deck.own.save(entry).also { study.prioritise(it) }
    }
}

/**
 * A grammar word (de, à, pendant) on a page of its own, as Browse opens any other word: what it
 * means, how it is used, and where the learner will meet it. Grammar words aren't cards, so there is
 * no progress here; **Add to my cards** makes one of the learner's own cards from it.
 */
class GrammarWordViewModel(
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val settingsRepo: SettingsRepository,
    private val speaker: Speaker,
    private val study: StudyRepository,
    private val term: String,
) : ViewModel() {
    private val _state = MutableStateFlow<GrammarWordUi?>(null)
    val state: StateFlow<GrammarWordUi?> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            deckReady.first { it }
            val marker = deck.finder.wordMarker()
            val word = marker.allGrammarWords().firstOrNull { it.term == term } ?: return@launch
            _state.value = GrammarWordUi(word, ownCardId = deck.own.idForTerm(term))
            val lessons = content.lessons().lessons
            val reading = content.reading().texts
            val taught = lessons.filter { term in it.teaches }
            val usedInLessons = deck.finder.lessonUses().of(word.id).toSet()
            val usedInTexts = deck.finder.textUses().of(word.id).toSet()
            val inLessons = lessons.filter { it !in taught && it.id in usedInLessons }
            val inTexts = reading.filter { it.id in usedInTexts }
            val links = inLessons.take(6).map { EntryLink(LinkKind.Lesson, it.id, it.title, it.titleFr) } +
                inTexts.take(6).map { EntryLink(LinkKind.Reading, it.id, it.title, it.title) }
            val grammar = content.grammarPoints()
            val points = taught.mapNotNull { grammar.of(it.id) }.distinct()
            val mistakes = content.mistakes().mistakes.filter { term in it.grammarWords }
            _state.update { ui ->
                ui?.copy(taught = taught.map { EntryLink(LinkKind.Lesson, it.id, it.title, it.titleFr) }, points = points, mistakes = mistakes, links = links)
            }
        }
    }

    /** Read again each time the page shows: its card can be deleted on the card's own page. */
    fun refreshOwnCard() = viewModelScope.launch {
        if (_state.value == null) return@launch
        val id = deck.own.idForTerm(term)
        _state.update { it?.copy(ownCardId = id) }
    }

    private var adding = false

    /** Makes the grammar word one of the learner's own cards, at the front of the new cards. */
    fun learn() {
        val current = _state.value ?: return
        if (adding || current.ownCardId != null) return
        adding = true
        viewModelScope.launch {
            try {
                add(current.word)
            } finally {
                adding = false
            }
        }
    }

    private suspend fun add(w: MarkWord) {
        val id = addGrammarWord(w, deck, study)
        _state.update { it?.copy(ownCardId = id) }
    }

    fun speak(text: String) = viewModelScope.launch {
        speaker.speak(text, settingsRepo.current())
    }

    override fun onCleared() {
        speaker.stop()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GrammarWordScreen(
    term: String,
    onBack: (() -> Unit)?,
    onOpenEntry: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit = {},
) {
    val vm = appViewModel(key = "grammar:$term") { GrammarWordViewModel(it.content, it.deck, it.deckReady, it.settings, it.speaker, it.study, term) }
    val ui by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshOwnCard() }
    val french = frenchUi()
    val feedback = rememberFeedback()
    var reportOpen by rememberSaveable { mutableStateOf(false) }

    if (onBack != null) ComeInWith(ready = ui != null)
    PageScaffold(
        topBar = {
            ScreenBar(
                "",
                actions = {
                    LeaveLinksButton()
                    if (reportButtonsOn()) {
                        BarButton(stringResource(Res.string.report_title_word), "flag", onClick = { reportOpen = true }) {
                            Tip(stringResource(Res.string.report_title_word)) {
                                IconButton(onClick = { reportOpen = true }) {
                                    Icon(Icons.Outlined.Flag, contentDescription = stringResource(Res.string.report_title_word))
                                }
                            }
                        }
                    }
                },
                onBack = onBack,
            ) { barActions ->
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        if (onBack != null) {
                            Tip(stringResource(Res.string.action_back)) {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                                }
                            }
                        }
                    },
                    actions = barActions,
                )
            }
        },
    ) { padding ->
        val state = ui ?: return@PageScaffold
        val word = state.word
        val scroll = rememberScrollState()
        ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        fr(word.term),
                        style = MaterialTheme.typography.displaySmall.copy(fontFamily = LocalCardFont.current),
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    Tip(stringResource(Res.string.action_listen)) {
                        IconButton(onClick = { vm.speak(word.term) }) {
                            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(Res.string.action_listen))
                        }
                    }
                }
                val colors = MaterialTheme.colorScheme
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Tag(word.level.name, colors.primaryContainer, colors.onPrimaryContainer)
                    Tag(stringResource(Res.string.grammar_word_tag), colors.secondaryContainer, colors.onSecondaryContainer)
                }
                if (word.gloss.isNotBlank()) Text(en(word.gloss), style = MaterialTheme.typography.titleMedium)
                // A note is English with French in it, so it is spaced as French is.
                word.note?.let { Text(fr(it), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant) }
                val own = state.ownCardId
                if (own == null) {
                    Text(stringResource(Res.string.word_grammar), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    Button(onClick = { vm.learn() }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(Res.string.word_add))
                    }
                } else {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { onOpenEntry(own) },
                        shapes = pressShapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(stringResource(Res.string.grammar_word_open_card)) }
                }
                if (state.taught.isNotEmpty() || state.mistakes.isNotEmpty() || state.links.isNotEmpty()) HorizontalDivider()
                RelatedLinks(
                    stringResource(Res.string.links_taught_in),
                    state.taught.map { AppLink(it.kind, it.id, if (french) it.titleFr ?: it.title else it.title) },
                    onOpenLink,
                )
                RelatedLinks(stringResource(Res.string.grammar_title), state.points.map { AppLink(LinkKind.Grammar, it.id, it.title(french)) }, onOpenLink)
                RelatedLinks(
                    stringResource(Res.string.mistakes_title),
                    state.mistakes.map { AppLink(LinkKind.Mistake, it.id, it.shownTitle(), asWritten = true) },
                    onOpenLink,
                )
                if (state.links.isNotEmpty()) {
                    RelatedLinks(
                        stringResource(Res.string.links_where_used),
                        state.links.map { AppLink(it.kind, it.id, if (french) it.titleFr ?: it.title else it.title) },
                        onOpenLink,
                    )
                }
            }
        }
    }

    if (reportOpen) {
        ui?.word?.let { word ->
            ReportDialog(
                onDismiss = { reportOpen = false },
                onSend = { problem, comment ->
                    reportOpen = false
                    feedback.reportItem("Grammar word", word.term, word.id, problem.english, comment)
                },
                title = Res.string.report_title_word,
                problems = CardProblem.forGrammarWords,
            )
        }
    }
}
