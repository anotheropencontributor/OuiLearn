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
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.conjugation.ConjugationVerb
import app.ouilearn.core.conjugation.VerbSenses
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.PartOfSpeech
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.notes.NoteLimits
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.notes.noteFirstLine
import app.ouilearn.core.progress.IdTable
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.text.FrenchConjugator
import app.ouilearn.core.text.Inflection
import app.ouilearn.core.text.ParticipleWords
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.GenderHistory
import app.ouilearn.data.LookUps
import app.ouilearn.data.LookedUpKind
import app.ouilearn.data.NoteChange
import app.ouilearn.data.NotePage
import app.ouilearn.data.SameCards
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.WordBeside
import app.ouilearn.data.WordsNamed
import app.ouilearn.data.db.CardEntity
import app.ouilearn.data.db.Flag
import app.ouilearn.data.db.FreeNoteEntity
import app.ouilearn.ui.EditRoute
import app.ouilearn.ui.LeaveLinksButton
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.BarButton
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.ConfirmDialog
import app.ouilearn.ui.components.ConjugationSection
import app.ouilearn.ui.components.EntryDetails
import app.ouilearn.ui.components.EntryMeaning
import app.ouilearn.ui.components.FoldRow
import app.ouilearn.ui.components.Headword
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.MOST_LINES
import app.ouilearn.ui.components.NotePanel
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.OverviewBox
import app.ouilearn.ui.components.OverviewButton
import app.ouilearn.ui.components.OverviewFrame
import app.ouilearn.ui.components.OverviewSection
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.RowDivider
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SelectableText
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.Unfold
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.collectOnceInPlace
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.familyLinks
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.overviewRoom
import app.ouilearn.ui.components.overviewShown
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.practiceLinks
import app.ouilearn.ui.components.tabLeavesField
import app.ouilearn.ui.feedback.rememberFeedback
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.grammar.title
import app.ouilearn.ui.notes.LocalOpenNotes
import app.ouilearn.ui.notes.NoteRows
import app.ouilearn.ui.notes.NoteTooLong
import app.ouilearn.ui.notes.WriteNoteButton
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.action_delete
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.action_edit
import app.ouilearn.ui.res.entry_also_verb_form
import app.ouilearn.ui.res.entry_delete_body
import app.ouilearn.ui.res.entry_delete_title
import app.ouilearn.ui.res.entry_deleted
import app.ouilearn.ui.res.entry_joined
import app.ouilearn.ui.res.entry_participle_adjective
import app.ouilearn.ui.res.entry_participle_adjective_noun
import app.ouilearn.ui.res.entry_participle_from_verb
import app.ouilearn.ui.res.entry_participle_noun
import app.ouilearn.ui.res.entry_reset
import app.ouilearn.ui.res.entry_reset_body
import app.ouilearn.ui.res.entry_reset_title
import app.ouilearn.ui.res.family_title
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.links_lessons
import app.ouilearn.ui.res.links_practise
import app.ouilearn.ui.res.note_from_word
import app.ouilearn.ui.res.note_hint
import app.ouilearn.ui.res.notes_on_page
import app.ouilearn.ui.res.report_title
import app.ouilearn.ui.res.section_my_note
import app.ouilearn.ui.res.stats_reviews
import app.ouilearn.ui.res.study_add_note
import app.ouilearn.ui.res.study_edit_note
import app.ouilearn.ui.res.topics_title
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.topics.COUNTRIES
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource

data class EntryLink(val kind: LinkKind, val id: String, val title: String, val titleFr: String?)

/** The free notes that belong to a word: those it was added [from], and those written [beside] its page. */
data class WordNotes(val from: List<FreeNoteEntity> = emptyList(), val beside: List<FreeNoteEntity> = emptyList()) {
    val isEmpty: Boolean get() = from.isEmpty() && beside.isEmpty()
}

/** The regional words [taught] beside a word, what is known of the words [named] on its page, and its [differences] from the ones it is mixed up with. */
data class WordsBeside(val taught: List<WordBeside>, val named: WordsNamed, val differences: List<Pair<String, List<Entry>>>)

data class EntryUi(
    val entry: Entry?,
    val cards: List<CardEntity>,
    val settings: Settings,
    val note: String?,
    val lastReview: Long? = null,
    val same: SameCards? = null,
    /** Null if it takes too long to wait for: the page then reads it itself. */
    val beside: WordsBeside? = null,
    /** The forms that can't be guessed, null for a word without any, and like [beside] when they take too long. */
    val forms: Inflection? = null,
)

/**
 * A card made from a verb's present participle but spelled differently from it, or the verb it is
 * made from: on « fatiguer », the adjective « fatigant »; on « fatigant », the verb « fatiguer ».
 * [linkId] is the card the row opens, [term] the word it shows, [participle] the verb's present participle.
 */
data class ParticipleLink(val linkId: String, val term: String, val adjective: Boolean, val noun: Boolean, val participle: String, val toVerb: Boolean)

/** How long a word's page waits for the words beside it and its forms. Only the first page after a start can take longer. */
private const val BESIDE_WAIT_MS = 250L

class EntryViewModel(
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val appScope: CoroutineScope,
    private val settingsRepo: SettingsRepository,
    private val speaker: Speaker,
    private val study: StudyRepository,
    private val lookUps: LookUps,
    private val genders: GenderHistory,
    private val id: String,
) : ViewModel() {
    val state: StateFlow<EntryUi?> = combine(
        deck.observe(id),
        study.observeCards(id),
        settingsRepo.settings,
        deck.observeNote(id),
        study.observeLastReview(id),
    ) { entry, cards, settings, note, last -> EntryUi(entry, cards, settings, note, last) }
        // Looking for the other card can take a moment, and the page doesn't wait for it.
        .combine(deck.observeSame(id).onStart { emit(null) }) { ui, same -> ui.copy(same = same) }
        .combine(
            deck.observe(id).transform { entry ->
                // Both go on after the wait, so that the page has them soon.
                val beside = entry?.let { viewModelScope.async { WordsBeside(deck.taughtBeside(id), deck.namedBeside(it), deck.answers.differences(it)) } }
                // From a large file, read once: the line of forms would push the rest of the page down.
                val forms = entry?.let { viewModelScope.async { deck.answers.inflection(it) } }
                withTimeoutOrNull(BESIDE_WAIT_MS) {
                    beside?.await()
                    forms?.await()
                }
                // The words beside it are there at once, also where the forms take longer.
                emit(beside?.takeIf { it.isCompleted }?.await() to forms?.takeIf { it.isCompleted }?.await())
                // The page reads what took longer itself, and has it at once when the learner comes back to it.
                emit(beside?.await() to forms?.await())
            },
        ) { ui, (beside, forms) -> ui.copy(beside = beside, forms = forms) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val custom = id.startsWith(DeckRepository.CUSTOM_PREFIX)

    /** Where this word comes up, or null until that is known. */
    private val _places = MutableStateFlow<EntryPlaces?>(null)
    val places: StateFlow<EntryPlaces?> = _places.asStateFlow()

    /** Verb entries whose conjugated form matches this non-verb headword (e.g. est -> être). */
    private val _verbHomographs = MutableStateFlow<List<app.ouilearn.core.text.MarkWord>>(emptyList())
    val verbHomographs: StateFlow<List<app.ouilearn.core.text.MarkWord>> = _verbHomographs.asStateFlow()

    private val _participleLink = MutableStateFlow<ParticipleLink?>(null)
    val participleLink: StateFlow<ParticipleLink?> = _participleLink.asStateFlow()

    private val _askedAs = MutableStateFlow<String?>(null)
    /** The infinitive Conjugation asks this verb as, « se gorger » for gorger, or null when it doesn't. */
    val askedAs: StateFlow<String?> = _askedAs.asStateFlow()

    var deleted = false
        private set

    /** The deck's card that this one has just become part of, until its page takes this one's place. */
    var joinedInto: String? = null
        private set

    fun leftForJoined() {
        joinedInto = null
    }

    init {
        viewModelScope.launch {
            deckReady.first { it }
            val entry = deck.get(id) ?: return@launch
            val situations = content.situations().filter { it.id in entry.uses }.map { EntryLink(LinkKind.Situation, it.id, it.title, it.titleFr) }
            val marker = deck.finder.wordMarker()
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
            val level = settingsRepo.current().startLevel
            _places.value = withContext(Dispatchers.Default) {
                // A card for a small word has what the word's own page says about it. « mon / ma » is the card of two.
                val small = marker.allGrammarWords().filter { if (custom) it.term == entry.term else it.card == id }
                // Read beside the expressions: the first page after a start waits for both to be worked out.
                val meetings = async { deck.finder.sentences.of(small.firstOrNull { it.card == id }?.id ?: id, level) }
                val expressions = deck.finder.expressionWords()
                val using = expressions.using(id)
                val phrases = deck.getAll(using)
                val all = content.lessons().lessons
                val lessons = if (small.isNotEmpty()) all.filter { l -> small.any { it.term in l.teaches } } else Lessons.practising(id, all)
                val topics = content.topics().filter { id in it.entries }
                // Small words asks for a small word itself, and which one goes with a country.
                val groups = when {
                    small.isNotEmpty() -> content.smallWords().let { words -> small.flatMap { words.groupsWith(it.term) }.distinct() }
                    topics.any { it.id == COUNTRIES } && content.places().places.any { it.name == entry.term } -> WordGroup.entries.filter { it.countries }
                    // « Bon », « bien », and the words that compare them. The nouns written like them are other words: « le bien et le mal ».
                    entry.pos in listOf(PartOfSpeech.Adjective.french, PartOfSpeech.Adverb.french) && WordGroup.BonBien in content.smallWords().groupsWith(entry.term) -> listOf(WordGroup.BonBien)
                    else -> emptyList()
                }
                EntryPlaces(
                    meetings = meetings.await(),
                    situations = situations,
                    topics = topics,
                    lessons = lessons,
                    points = if (lessons.isEmpty()) emptyList() else content.grammarPoints().let { points -> lessons.mapNotNull { points.of(it.id) }.distinct() },
                    phrases = using.mapNotNull { phrases[it] },
                    words = expressions.of(id),
                    mistakes = content.mistakes().mistakes.filter { id in it.words || small.any { s -> s.term in it.grammarWords } },
                    practice = Practice(smallWords = groups.map { it.id }),
                )
            }
            _askedAs.value = if (!isVerb) null else {
                deck.trainers.conjugationVerbs(settingsRepo.current(), allLevels = true).firstOrNull { it.id == entry.id || it.infinitive == entry.term }?.infinitive
            }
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

    fun exclude() = viewModelScope.launch {
        study.unprioritise(id)
        deck.paused.pausedByLearner(only = id)
    }

    fun flag(flag: Flag) = viewModelScope.launch {
        study.setFlag(id, flag, settingsRepo.current())
    }

    fun reset() = viewModelScope.launch { study.reset(id) }

    /** The free notes the word was added from, then those written beside its page. */
    val fromNotes: StateFlow<WordNotes> = combine(deck.notes.observeWithWord(id), deck.notes.observeOn(NotePage(NoteLinkKind.Entry, id))) { from, beside ->
        WordNotes(from, beside.filter { note -> from.none { it.id == note.id } })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WordNotes())

    /** The learner's note while it waits to be saved, on this page or an earlier one; null once it is. */
    val unsavedNote: StateFlow<String?> = deck.notes.unsavedOnWords.map { it[id] }
        .stateIn(viewModelScope, SharingStarted.Eagerly, deck.notes.unsavedOnWords.value[id])

    /** The note to show; null until it is read. */
    val shownNote: StateFlow<String?> = deck.notes.observeOnWord(id).map { it.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, deck.notes.unsavedOnWords.value[id])

    /** The note as the page's field last gave it. The field can go before it has noted that itself. */
    var givenNote: String? = null
        private set

    /**
     * Saved in the app's scope, so a note typed just before leaving the screen isn't lost. [removed] is
     * told how to bring back a note that was emptied.
     */
    fun saveNote(text: String, removed: (NoteChange) -> Unit = {}) {
        if (deleted) return
        givenNote = text
        // At once, so that an app that is quitting waits for it.
        appScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val change = deck.saveNote(id, text)
            if (text.isBlank() && change != null) removed(change)
        }
    }

    /** Deletes the learner's own card, and tells [then] how to bring it back with its note and its line among the words looked up. */
    fun delete(then: (undo: suspend () -> Unit) -> Unit) = viewModelScope.launch {
        deleted = true
        // Leaving the page meanwhile may not cost the Undo.
        withContext(NonCancellable) {
            val card = deck.own.delete(id)
            val lookedUp = lookUps.current.value.orEmpty().filter { it.kind == LookedUpKind.Card && it.word == id }
            lookUps.remove(lookedUp)
            then {
                deck.own.undelete(card)
                lookUps.putBack(lookedUp)
                deleted = false
            }
        }
    }

    /** Makes one card of this word's two (see [SameCards]), and tells [then] how to make them two again. */
    fun join(cards: SameCards, then: (undo: suspend () -> Unit) -> Unit) = viewModelScope.launch {
        val own = cards.own.id
        val into = cards.deck.id
        if (id == own) joinedInto = into
        // Leaving the page meanwhile may cost neither the Undo nor what else is kept about the word.
        withContext(NonCancellable) {
            val joined = deck.joiner.join(cards)
            if (joined == null) {
                joinedInto = null
                return@withContext
            }
            val missed = genders.missed()
            val moved = genders.move(own, into)
            val lookedUp = lookUps.current.value.orEmpty().filter { it.kind == LookedUpKind.Card && it.word == own || it.word == into }
            lookUps.rename(IdTable(renamed = mapOf(own to into)))
            then {
                joinedInto = null
                deck.joiner.undo(joined)
                if (moved && genders.move(into, own) && into in missed) genders.record(into, correct = false)
                if (lookedUp.none { it.word == into }) lookUps.removeCards(listOf(into))
                lookUps.putBack(lookedUp)
            }
        }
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
    onEdit: (EditRoute) -> Unit,
    onOpenLink: (AppLink) -> Unit = {},
    onOpenText: (id: String, paragraph: Int) -> Unit = { _, _ -> },
    onOpenNote: (Any) -> Unit = {},
    /** Opens the setting that shows explicit meanings. */
    onExplicitSetting: () -> Unit = {},
    /** Opens another card's page in the place of this one, once the two are joined. */
    onReplace: (id: String) -> Unit = {},
    onNoteFocusChanged: (Boolean) -> Unit = {},
    inPane: Boolean = false,
    /** Beside a list, the way back to the word shown there before this one. */
    onPaneBack: (() -> Unit)? = null,
) {
    if (inPane) {
        // Beside the Browse list the word has the pane to itself, in one column.
        EntryPage(id, beside = false, onBack, onEdit, onOpenLink, onOpenText, onOpenNote, onExplicitSetting, onReplace, onNoteFocusChanged, inPane = true, onPaneBack)
    } else {
        OverviewFrame { beside -> EntryPage(id, beside, onBack, onEdit, onOpenLink, onOpenText, onOpenNote, onExplicitSetting, onReplace, onNoteFocusChanged, inPane = false, barBack = onBack) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryPage(
    id: String,
    beside: Boolean,
    onBack: () -> Unit,
    onEdit: (EditRoute) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    onOpenText: (id: String, paragraph: Int) -> Unit,
    onOpenNote: (Any) -> Unit,
    onExplicitSetting: () -> Unit,
    onReplace: (id: String) -> Unit,
    onNoteFocusChanged: (Boolean) -> Unit,
    inPane: Boolean,
    barBack: (() -> Unit)?,
) {
    val vm = appViewModel(key = id) { EntryViewModel(it.content, it.deck, it.deckReady, it.scope, it.settings, it.speaker, it.study, it.lookUps, it.genderHistory, id) }
    val ui by vm.state.collectOnceInPlace { it != null }
    val places by vm.places.collectOnceInPlace()
    val verbHomographs by vm.verbHomographs.collectOnceInPlace()
    val french = frenchUi()
    val askedAs by vm.askedAs.collectOnceInPlace()
    val participleLink by vm.participleLink.collectOnceInPlace()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var reportOpen by rememberSaveable { mutableStateOf(false) }
    val feedback = rememberFeedback()
    val openNotes = LocalOpenNotes.current

    // A card of one's own can be deleted from a page opened after this one, and going back to it would show nothing.
    val gone = vm.custom && ui?.let { it.entry == null } == true
    val inFront by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    LaunchedEffect(gone, inFront) {
        if (!gone || vm.deleted || inFront != Lifecycle.State.RESUMED) return@LaunchedEffect
        val into = vm.joinedInto ?: return@LaunchedEffect onBack()
        vm.leftForJoined()
        onReplace(into)
    }

    if (!inPane) ComeInWith(ready = ui != null)
    PageScaffold(
        topBar = {
            ScreenBar(
                "",
                actions = {
                    LeaveLinksButton()
                    if (!gone) WriteNoteButton(NotePage(NoteLinkKind.Entry, id))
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
                    if (vm.custom && !gone) {
                        BarButton(stringResource(Res.string.action_edit), "pencil", onClick = { onEdit(EditRoute(id)) }) {
                            Tip(stringResource(Res.string.action_edit)) {
                                IconButton(onClick = { onEdit(EditRoute(id)) }) {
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
                onBack = barBack,
            ) { barActions ->
                TopAppBar(
                    title = {},
                    // The first word beside a list has nothing to go back to: the list stays in view.
                    navigationIcon = {
                        if (barBack != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Tip(stringResource(Res.string.action_back)) {
                                    IconButton(onClick = barBack) {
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
        val state = ui ?: return@PageScaffold StillReading(padding)
        val entry = state.entry ?: return@PageScaffold
        val cueScroll = rememberScrollState()
        OverviewBox(Modifier.padding(padding).consumeWindowInsets(padding)) {
            ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().imePadding().overviewRoom(beside)) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(cueScroll).padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    val narrow = !overviewShown(beside)
                    val verb = remember(entry) { VerbSenses.conjugated(entry.en, entry.term) }
                    val conjugation = remember(verb, entry.pos) { FrenchConjugator.conjugate(verb, entry.pos) }
                    SelectableText(parts = true) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Headword(entry, state.settings, { vm.speak(it) }, Modifier.fillMaxWidth(), own = vm.custom, titlesPage = true)
                            EntryMeaning(entry, state.settings, Modifier.fillMaxWidth(), centred = true, past = conjugation == null, onExplicitSetting = onExplicitSetting, inflection = state.forms)
                        }
                    }
                    EntryStanding(state, entry, own = vm.custom, onAdd = { vm.learn() }, onMark = { vm.flag(it) })
                    EntryLeftOut(state, entry, onLearn = { vm.learn() }, onExclude = { vm.exclude() })
                    val focus = LocalFocusManager.current
                    EntrySame(state, own = vm.custom) { cards ->
                        // A note that is being written is saved first, so that it goes along.
                        focus.clearFocus()
                        vm.join(cards) { undo -> openNotes?.say(Res.string.entry_joined, undo) }
                    }
                    var writing by rememberSaveable { mutableStateOf(false) }
                    var reviews by rememberSaveable { mutableStateOf(false) }
                    // It stands above the note, so it waits while one is being written: « Done » would move away from the finger.
                    var placed by remember { mutableStateOf(places != null) }
                    if (places != null && !(narrow && writing)) placed = true
                    val ready = places.takeIf { placed }
                    // One that waits for room on the device shows as written, not as it was before.
                    val shown by vm.shownNote.collectAsStateWithLifecycle()
                    val note = shown ?: state.note.orEmpty()
                    val noted = note.isNotBlank()
                    val notes by vm.fromNotes.collectAsStateWithLifecycle()
                    if (narrow && noted && !writing) {
                        MyNote(note, notes, onOpenNote, onEdit = { writing = true })
                    } else if (narrow && !notes.isEmpty) {
                        NotePanel(
                            french = { Text(stringResource(Res.string.notes_on_page), style = MaterialTheme.typography.titleMedium) },
                            under = { WordNoteRows(notes, onOpenNote) },
                        )
                    }
                    if (conjugation != null) {
                        SelectableText(parts = true) {
                            ConjugationSection(
                                conjugation = conjugation,
                                settings = state.settings,
                                onSpeak = { vm.speak(it) },
                                // A word only the other region uses still gets its English.
                                englishGloss = ConjugationVerb.glossFor(entry.en, verb, state.settings.region)
                                    ?: ConjugationVerb.glossFor(entry.en, verb),
                                onPractise = askedAs?.let { asked -> ({ onOpenLink(AppLink(LinkKind.Verb, asked, asked)) }) },
                            )
                        }
                    }
                    // What is read from the lessons and texts comes later than the word on a slow phone. Everything it
                    // brings stands under the synonyms and opposites, so none of them moves away from a finger.
                    SelectableText(parts = true) {
                        EntryDetails(
                            entry, state.settings, { vm.speak(it) }, meanings = emptyList(), forms = false, beside = state.beside,
                            onOpenEntry = { id, term -> onOpenLink(AppLink(LinkKind.Word, id, term)) },
                            onOpenGrammar = { onOpenLink(AppLink(LinkKind.GrammarWord, it, it)) },
                        )
                    }
                    val bare = vm.custom && entry.examples.isEmpty()
                    val met = ready != null && (ready.hasPhrases(state.settings) || ready.hasMeetings || bare)
                    val meetings: @Composable () -> Unit = {
                        ready?.let {
                            EntryPhrases(it, state.settings, onOpenLink)
                            // With a mouse, the text of the page can be selected and copied.
                            SelectableText(parts = true) {
                                EntryMeetings(it, state.settings, onOpenLink, onOpenText, onAddSentence = if (bare) ({ onEdit(EditRoute(id, sentence = true)) }) else null)
                            }
                        }
                    }
                    if (narrow) {
                        // A finger may be on its way to one of the rows, so what comes in above them moves them down
                        // instead of being there at once.
                        Column {
                            Unfold(met) { Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { meetings() } }
                            EntryRows(state, vm, noted, writing, onWriting = { writing = it }, reviews, onReviews = { reviews = it }, onNoteFocusChanged, onReset = { confirmReset = true })
                        }
                    } else if (met) {
                        meetings()
                    }
                    SelectableText(parts = true) {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            RelatedLinks(
                                stringResource(Res.string.topics_title),
                                ready?.topics.orEmpty().map { AppLink(LinkKind.Topic, it.id, it.title(french)) },
                                onOpenLink,
                            )
                            RelatedLinks(
                                stringResource(Res.string.links_lessons),
                                places?.lessons.orEmpty().map { AppLink(LinkKind.Lesson, it.id, it.title(french)) },
                                onOpenLink,
                            )
                            RelatedLinks(
                                stringResource(Res.string.grammar_title),
                                places?.points.orEmpty().map { AppLink(LinkKind.Grammar, it.id, it.title(french)) },
                                onOpenLink,
                            )
                            RelatedLinks(stringResource(Res.string.links_practise), practiceLinks(ready?.practice ?: Practice()), onOpenLink)
                            RelatedLinks(stringResource(Res.string.family_title), familyLinks(entry.tags), onOpenLink)
                            if (verbHomographs.isNotEmpty()) VerbForms(verbHomographs) { onOpenLink(AppLink(LinkKind.Word, it.id, it.term)) }
                            participleLink?.let { link -> ParticipleRow(link) { onOpenLink(AppLink(LinkKind.Word, link.linkId, link.term)) } }
                        }
                    }
                }
            }
            Overview(beside, Modifier.imePadding(), readFirst = false) {
                EntryOverview(state, vm, onNoteFocusChanged, onOpenNote, onReset = { confirmReset = true })
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(Res.string.entry_delete_title),
            text = stringResource(Res.string.entry_delete_body),
            confirm = stringResource(Res.string.action_delete),
            cancel = stringResource(Res.string.action_cancel),
            onConfirm = {
                confirmDelete = false
                vm.delete { undo ->
                    openNotes?.say(Res.string.entry_deleted, undo)
                    onBack()
                }
            },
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
 * What is the learner's own on the word page: a note, and how its cards are doing. A wide page has
 * them beside the text instead (see [EntryOverview]).
 */
@Composable
private fun EntryRows(
    state: EntryUi,
    vm: EntryViewModel,
    noted: Boolean,
    writing: Boolean,
    onWriting: (Boolean) -> Unit,
    reviews: Boolean,
    onReviews: (Boolean) -> Unit,
    onNoteFocusChanged: (Boolean) -> Unit,
    onReset: () -> Unit,
) {
    Column {
        if (!noted || writing) {
            FoldRow(
                Icons.Outlined.EditNote,
                stringResource(if (noted) Res.string.study_edit_note else Res.string.study_add_note),
                open = writing,
                onToggle = { onWriting(!writing) },
            ) { WordNote(state, vm, onNoteFocusChanged, onSaved = { onWriting(false) }) }
            RowDivider()
        }
        val detail = lastReview(state)
        FoldRow(Icons.Outlined.History, stringResource(Res.string.stats_reviews), open = reviews, onToggle = { onReviews(!reviews) }, detail = detail.takeIf { !reviews }) {
            EntryCards(state, onReset)
        }
    }
}

@Composable
private fun EntryOverview(state: EntryUi, vm: EntryViewModel, onNoteFocusChanged: (Boolean) -> Unit, onOpenNote: (Any) -> Unit, onReset: () -> Unit) {
    val notes by vm.fromNotes.collectAsStateWithLifecycle()
    OverviewSection(stringResource(Res.string.section_my_note)) {
        WordNote(state, vm, onNoteFocusChanged)
        if (!notes.isEmpty) WordNoteRows(notes, onOpenNote)
    }
    OverviewSection(stringResource(Res.string.stats_reviews)) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) { EntryCards(state, onReset) }
    }
}

/** The [notes] a word was added from, then the others that belong to it. */
@Composable
private fun WordNoteRows(notes: WordNotes, onOpenNote: (Any) -> Unit) {
    val from = stringResource(Res.string.note_from_word)
    NoteRows(notes.from + notes.beside, { note -> if (note in notes.from) from else noteFirstLine(note.text).ifEmpty { null } }, onOpenNote)
}

/** The learner's note, on the yellow of French worth keeping, with the other [notes] that belong to the word under it. */
@Composable
private fun MyNote(note: String, notes: WordNotes, onOpenNote: (Any) -> Unit, onEdit: () -> Unit) {
    NotePanel(
        french = {
            Text(stringResource(Res.string.section_my_note), style = MaterialTheme.typography.titleMedium)
            SelectableText { Text(note) }
        },
        pin = {
            val label = stringResource(Res.string.study_edit_note)
            Tip(label) {
                IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = label) }
            }
        },
        under = if (notes.isEmpty) null else ({
            HorizontalDivider(Modifier.padding(vertical = Spacing.xs), color = MaterialTheme.colorScheme.outlineVariant)
            WordNoteRows(notes, onOpenNote)
        }),
    )
}

/** « Also a form of être (to be) », for a word spelled like a verb's form. */
@Composable
private fun VerbForms(verbs: List<app.ouilearn.core.text.MarkWord>, onOpen: (app.ouilearn.core.text.MarkWord) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    verbs.forEach { w ->
        val verb = if (w.gloss.isNotBlank()) "${fr(w.term)} (${en(w.gloss)})" else fr(w.term)
        OtherCardRow(stringResource(Res.string.entry_also_verb_form, verb)) { onOpen(w) }
    }
}

@Composable
private fun WordNote(state: EntryUi, vm: EntryViewModel, onNoteFocusChanged: (Boolean) -> Unit, onSaved: () -> Unit = {}) =
    EntryNote(state.note.orEmpty(), vm.unsavedNote.value, vm.givenNote, vm::saveNote, onNoteFocusChanged, onSaved)

/**
 * The learner's note on the word as they write it. It is saved at each pause in the typing. [stored] is
 * the note in the database, which can be a moment behind. When the field opens, [unsaved] is what still
 * waits to be saved and [given] what the page gave last.
 */
@Composable
fun EntryNote(
    stored: String,
    unsaved: String?,
    given: String?,
    onSave: (text: String, removed: (NoteChange) -> Unit) -> Unit,
    onNoteFocusChanged: (Boolean) -> Unit,
    onSaved: () -> Unit = {},
) {
    val open = LocalOpenNotes.current
    val focus = LocalFocusManager.current
    // What this page gave to be saved before the field was here, which may still wait for room.
    val waiting = remember { unsaved }
    var draft by rememberSaveable { mutableStateOf(waiting ?: stored) }
    // The note as this field last gave or got it, and what was given that hasn't come back yet, after the note it follows.
    var agreed by rememberSaveable { mutableStateOf(stored) }
    val sent = remember {
        (waiting ?: given?.takeIf { it == draft.trim() })?.let { agreed = it }
        ArrayDeque(if (waiting == null) emptyList() else listOf(stored, waiting))
    }
    var tooLong by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(stored) {
        if (stored == sent.lastOrNull()) {
            sent.clear()
        } else if (stored !in sent && draft.trim() == agreed) {
            // It was changed elsewhere, as by an undo.
            draft = stored
            agreed = stored
        }
    }
    val save = {
        val text = draft.trim()
        if (text != agreed) {
            agreed = text
            if (sent.isEmpty()) sent.addLast(stored)
            sent.addLast(text)
            onSave(text) { open?.sayDeleted(it) }
        }
    }
    val latest by rememberUpdatedState(save)
    LaunchedEffect(draft) {
        delay(TYPING_PAUSE)
        // An emptied note goes once the learner is done here: they may be about to write another.
        if (draft.isNotBlank()) latest()
    }
    // Leaving with Back doesn't always take the focus away first.
    DisposableEffect(Unit) { onDispose { latest() } }
    // Done takes the focus from the field as it is pressed, and mustn't go before it is let go.
    Column(Modifier.onFocusChanged { focused = it.hasFocus }) {
        OutlinedTextField(
            value = draft,
            onValueChange = {
                if (it == draft) return@OutlinedTextField
                tooLong = it.length > NoteLimits.TEXT && it.length > draft.length
                if (!tooLong) draft = it
            },
            modifier = Modifier.fillMaxWidth().tabLeavesField().onFocusChanged {
                onNoteFocusChanged(it.isFocused)
                if (!it.isFocused) save()
            },
            placeholder = { Text(stringResource(Res.string.note_hint)) },
            supportingText = if (tooLong) ({ NoteTooLong() }) else null,
            minLines = 2,
            maxLines = MOST_LINES,
        )
        if (focused) {
            TextButton(onClick = {
                save()
                focus.clearFocus()
                onSaved()
            }) { Text(stringResource(Res.string.action_done)) }
        }
    }
}

private const val TYPING_PAUSE = 500L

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
    OtherCardRow(text, onOpen)
}

/** A line about a card close to this one, which a tap opens. */
@Composable
private fun OtherCardRow(text: String, onOpen: () -> Unit) {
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
