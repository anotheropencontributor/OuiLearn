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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.text.MarkWord
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.NotePage
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.ui.LeaveLinksButton
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.ArrowsScroll
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.CardTags
import app.ouilearn.ui.components.CentredLine
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.Headword
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.TagRow
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.addOwnWord
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.collectOnceInPlace
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.practiceLinks
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.quotesInFrench
import app.ouilearn.ui.components.shownTitle
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.feedback.rememberFeedback
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.grammar.title
import app.ouilearn.ui.notes.NotesOnPage
import app.ouilearn.ui.notes.WriteNoteButton
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.grammar_word_open_card
import app.ouilearn.ui.res.grammar_word_tag
import app.ouilearn.ui.res.links_practise
import app.ouilearn.ui.res.links_taught_in
import app.ouilearn.ui.res.mistakes_title
import app.ouilearn.ui.res.report_title_word
import app.ouilearn.ui.res.word_add
import app.ouilearn.ui.res.word_grammar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

data class GrammarWordUi(
    val word: MarkWord,
    /** Lessons about this word. */
    val taught: List<EntryLink> = emptyList(),
    /** The points of grammar those lessons teach. */
    val points: List<GrammarPoint> = emptyList(),
    val mistakes: List<Mistake> = emptyList(),
    /** What Small words asks about this word. */
    val practice: Practice = Practice(),
    /** Where it is met, null until that is known. */
    val places: EntryPlaces? = null,
    val settings: Settings = Settings(),
    /** The card for this word: the deck's, or one the learner made. */
    val cardId: String? = null,
)

/** The card for a grammar word: one the learner made, which can be older than the deck's, or else the deck's. */
internal suspend fun cardFor(word: MarkWord, deck: DeckRepository): String? = deck.own.idForTerm(word.term) ?: word.card

/**
 * Puts a grammar word first among the new cards, and returns the card's id. One that the deck has no card
 * for becomes one of the learner's own.
 */
internal suspend fun addGrammarWord(word: MarkWord, deck: DeckRepository, study: StudyRepository): String =
    cardFor(word, deck)?.also { study.prioritise(it) }
        // A grammar word is one of the first words anyone learns, whatever their level.
        ?: addOwnWord(word.term, word.gloss, word.note, Level.A1, deck, study)

/**
 * A grammar word (de, à, pendant) on a page of its own, as Browse opens any other word: what it
 * means, how it is used, and where the learner will meet it. There is no progress here. The page leads to
 * the word's card, or, for the many that have none, **Add to my cards** makes one of the learner's own.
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
            _state.value = GrammarWordUi(word, cardId = cardFor(word, deck))
            val lessons = content.lessons().lessons
            val taught = lessons.filter { term in it.teaches }
            val settings = settingsRepo.current()
            val meetings = deck.finder.sentences.of(word.id, settings.startLevel)
            val grammar = content.grammarPoints()
            val points = taught.mapNotNull { grammar.of(it.id) }.distinct()
            val practice = Practice(smallWords = content.smallWords().groupsWith(term).map { it.id })
            val mistakes = content.mistakes().mistakes.filter { term in it.grammarWords }
            _state.update { ui ->
                ui?.copy(taught = taught.map { EntryLink(LinkKind.Lesson, it.id, it.title, it.titleFr) }, points = points, mistakes = mistakes, practice = practice, places = EntryPlaces(meetings, situations = emptyList()), settings = settings)
            }
        }
    }

    /** Read again each time the page shows: its card can be deleted on the card's own page. */
    fun refreshCard() = viewModelScope.launch {
        val word = _state.value?.word ?: return@launch
        val id = cardFor(word, deck)
        _state.update { it?.copy(cardId = id) }
    }

    private var adding = false

    /** Makes the grammar word one of the learner's own cards, at the front of the new cards. */
    fun learn() {
        val current = _state.value ?: return
        if (adding || current.cardId != null) return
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
        _state.update { it?.copy(cardId = id) }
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
    onOpenText: (id: String, paragraph: Int) -> Unit = { _, _ -> },
    onOpenNote: (Any) -> Unit = {},
) {
    val vm = appViewModel(key = "grammar:$term") { GrammarWordViewModel(it.content, it.deck, it.deckReady, it.settings, it.speaker, it.study, term) }
    val ui by vm.state.collectOnceInPlace { it != null }
    LaunchedEffect(Unit) { vm.refreshCard() }
    val french = frenchUi()
    val feedback = rememberFeedback()
    var reportOpen by rememberSaveable { mutableStateOf(false) }

    if (onBack != null) ComeInWith(ready = ui != null)
    ArrowsScroll()
    PageScaffold(
        topBar = {
            ScreenBar(
                "",
                actions = {
                    LeaveLinksButton()
                    WriteNoteButton(NotePage(NoteLinkKind.GrammarWord, term))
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
        val state = ui ?: return@PageScaffold StillReading(padding)
        val word = state.word
        val scroll = rememberScrollState()
        ScrollCueBox(state = scroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val colors = MaterialTheme.colorScheme
                Headword(word.term, state.settings, { vm.speak(it) }, Modifier.fillMaxWidth(), titlesPage = true) {
                    TagRow {
                        CardTags(level = word.level)
                        Tag(stringResource(Res.string.grammar_word_tag), colors.secondaryContainer, colors.onSecondaryContainer)
                    }
                }
                if (word.gloss.isNotBlank()) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CentredLine(en(word.gloss), MaterialTheme.typography.titleLarge, colors.onSurface) }
                }
                // A note is English with French in it, so it is spaced as French is.
                word.note?.let { Text(quotesInFrench(fr(it)), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant) }
                val card = state.cardId
                if (card == null) {
                    Text(stringResource(Res.string.word_grammar), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    Button(onClick = { vm.learn() }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(Res.string.word_add), textAlign = TextAlign.Center)
                    }
                } else {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { onOpenEntry(card) },
                        shapes = pressShapes(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(stringResource(Res.string.grammar_word_open_card), textAlign = TextAlign.Center) }
                }
                if (state.taught.isNotEmpty() || state.practice.hasTrainer || state.mistakes.isNotEmpty() || state.places?.meetings?.sources?.isNotEmpty() == true) HorizontalDivider()
                RelatedLinks(
                    stringResource(Res.string.links_taught_in),
                    state.taught.map { AppLink(it.kind, it.id, if (french) it.titleFr ?: it.title else it.title) },
                    onOpenLink,
                )
                RelatedLinks(stringResource(Res.string.grammar_title), state.points.map { AppLink(LinkKind.Grammar, it.id, it.title(french)) }, onOpenLink)
                RelatedLinks(stringResource(Res.string.links_practise), practiceLinks(state.practice), onOpenLink)
                RelatedLinks(
                    stringResource(Res.string.mistakes_title),
                    state.mistakes.map { AppLink(LinkKind.Mistake, it.id, it.shownTitle(), asWritten = true) },
                    onOpenLink,
                )
                state.places?.let { EntryMeetings(it, state.settings, onOpenLink, onOpenText, onAddSentence = null) }
                NotesOnPage(NotePage(NoteLinkKind.GrammarWord, word.term), onOpenNote, Modifier.padding(top = 8.dp))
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
