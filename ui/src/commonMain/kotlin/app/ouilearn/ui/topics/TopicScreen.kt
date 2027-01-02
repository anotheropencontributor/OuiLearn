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

package app.ouilearn.ui.topics

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.smallwords.WordChoice
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.data.db.EntryRow
import app.ouilearn.data.db.TopicCount
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.browse.Status
import app.ouilearn.ui.browse.isWord
import app.ouilearn.ui.browse.status
import app.ouilearn.ui.browse.statusLabel
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.FoldRow
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LinkChips
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PanelButtons
import app.ouilearn.ui.components.PageRow
import app.ouilearn.ui.components.RowDivider
import app.ouilearn.ui.components.StartedBar
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.WholeText
import app.ouilearn.ui.components.WordMenu
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.arrowsMove
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.keyAtTop
import app.ouilearn.ui.components.menuState
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.regionLabel
import app.ouilearn.ui.components.regional
import app.ouilearn.ui.components.rowKey
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.shownTitle
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_cancel
import app.ouilearn.ui.res.culture_line
import app.ouilearn.ui.res.culture_title
import app.ouilearn.ui.res.entry_include
import app.ouilearn.ui.res.entry_include_word_named
import app.ouilearn.ui.res.gender_add_to_fsrs
import app.ouilearn.ui.res.gender_in_fsrs
import app.ouilearn.ui.res.report_title_topic
import app.ouilearn.ui.res.search_expressions
import app.ouilearn.ui.res.search_words
import app.ouilearn.ui.res.topics_add_named
import app.ouilearn.ui.res.topics_add_next
import app.ouilearn.ui.res.topics_first
import app.ouilearn.ui.res.topics_first_help
import app.ouilearn.ui.res.topics_free_note
import app.ouilearn.ui.res.topics_how
import app.ouilearn.ui.res.topics_in_focus_first
import app.ouilearn.ui.res.topics_in_focus_mixed
import app.ouilearn.ui.res.topics_known
import app.ouilearn.ui.res.topics_lessons
import app.ouilearn.ui.res.topics_mistakes
import app.ouilearn.ui.res.topics_mixed
import app.ouilearn.ui.res.topics_mixed_help
import app.ouilearn.ui.res.topics_practice_counts
import app.ouilearn.ui.res.topics_practice_counts_on
import app.ouilearn.ui.res.topics_put_in_focus
import app.ouilearn.ui.res.topics_stop
import app.ouilearn.ui.res.topics_study
import app.ouilearn.ui.res.topics_texts
import app.ouilearn.ui.res.topics_word_excluded
import app.ouilearn.ui.res.topics_word_ignored
import app.ouilearn.ui.res.topics_word_known
import app.ouilearn.ui.routine.activity
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.res.words_link
import app.ouilearn.ui.smallwords.help
import app.ouilearn.ui.smallwords.title
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** A word of a topic, with its article, and whether it is already in study or left out as the other region's. */
data class TopicWord(val row: EntryRow, val queued: Boolean, val excluded: Boolean) {
    val status: Status get() = row.status()

    /** Not in study yet, and nothing the learner has done or chosen keeps it out. */
    val canAdd: Boolean get() = !queued && !excluded && status != Status.Ignored
}

data class TopicUi(
    val topic: Topic,
    val count: TopicCount?,
    val words: List<TopicWord>,
    val settings: Settings,
    val lessons: List<Lesson> = emptyList(),
    val mistakes: List<Mistake> = emptyList(),
    val texts: List<ReadingText> = emptyList(),
) {
    val known: Int = words.count { it.row.known && !it.excluded }
}

@OptIn(ExperimentalCoroutinesApi::class)
class TopicViewModel(
    content: ContentRepository,
    deck: DeckRepository,
    deckReady: StateFlow<Boolean>,
    private val appScope: CoroutineScope,
    private val settingsRepo: SettingsRepository,
    private val study: StudyRepository,
    private val id: String,
) : ViewModel() {
    private val rows = deck.observeTopicEntries(id)

    /** The French of each word as a card shows it, with its article: « une maison ». */
    private val shownTerms = rows.map { all -> all.map { it.id } }.distinctUntilChanged().map { ids ->
        deckReady.first { it }
        deck.getAll(ids).mapValues { (_, entry) -> Articles.inList(entry) ?: entry.shownTerm() }
    }.flowOn(Dispatchers.Default)

    private val words = combine(rows, shownTerms, study.observeInQueue(), settingsRepo.settings) { rows, terms, inQueue, settings ->
        rows.map { TopicWord(it.copy(term = terms[it.id] ?: it.term), it.id in inQueue, settings.excludes(it.region, it.priority)) }
    }

    /** The topic, and what teaches and uses its words, read together so that nothing on the page moves when it comes. */
    private val topic = flow {
        val topic = content.topics().firstOrNull { it.id == id } ?: return@flow
        emit(
            TopicUi(
                topic, null, emptyList(), settingsRepo.current(),
                lessons = content.lessons().lessons.filter { id in it.practice.topics },
                mistakes = content.mistakes().mistakes.filter { id in it.practice.topics },
                texts = content.reading().texts.filter { id in it.topics },
            ),
        )
    }

    val state: StateFlow<TopicUi?> = combine(
        topic,
        settingsRepo.settings.distinctUntilChangedBy { it.regionsToStudy }.flatMapLatest { deck.observeTopicCounts(it) },
        words,
        settingsRepo.settings,
    ) { topic, counts, words, settings -> topic.copy(count = counts[id], words = words, settings = settings) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        // The next thing opened here is often a word's page, which would show its links seconds late after a start.
        viewModelScope.launch {
            deckReady.first { it }
            delay(USES_AFTER_MS)
            deck.finder.prepareUses()
        }
    }

    /** Focuses the topic, with its words either before every other new card or mixed in with them. */
    fun focus(first: Boolean) = viewModelScope.launch {
        settingsRepo.update { s -> s.copy(topics = s.topics + id, firstTopics = if (first) s.firstTopics + id else s.firstTopics - id) }
    }

    fun unfocus() = viewModelScope.launch {
        settingsRepo.update { s -> s.copy(topics = s.topics - id, firstTopics = s.firstTopics - id) }
    }

    /** Whether practising a topic grades its cards as usual, or is a free run that changes nothing. */
    fun setPracticeCounts(on: Boolean) = viewModelScope.launch {
        settingsRepo.update { it.copy(topicPracticeCounts = on) }
    }

    /** In the app's scope, so leaving the page straight away still adds every one. */
    fun add(entryIds: List<String>) = appScope.launch { study.prioritiseAll(entryIds) }

    private companion object {
        /** Once the page is in place and its first words have been read. */
        const val USES_AFTER_MS = 1_000L
    }
}

/**
 * One topic: how far the learner is, a way to practise it or put it in focus, and all its words, then its expressions.
 * [onBack] is null where the page stands beside the list of topics.
 */
@Composable
fun TopicScreen(id: String, onBack: (() -> Unit)?, onPractise: () -> Unit, onOpenEntry: (String) -> Unit, onOpenLink: (AppLink) -> Unit) {
    val vm = appViewModel(key = "topic-$id") { TopicViewModel(it.content, it.deck, it.deckReady, it.scope, it.settings, it.study, id) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var choosing by rememberSaveable { mutableStateOf(false) }
    val french = frenchUi()
    if (onBack != null) ComeInWith(ready = ui != null)
    PageScaffold(
        topBar = {
            if (onBack != null) BackBar(fr(ui?.topic?.title(french).orEmpty()), onBack) { ui?.let { ReportTopic(it.topic) } }
        },
    ) { padding ->
        val shown = ui ?: return@PageScaffold StillReading(padding)
        val parts = remember(shown.words) { shown.words.partition { it.row.isWord } }
        val list = rememberLazyListState()
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
            val columns = ((maxWidth / LocalDensity.current.fontScale + COLUMN_GAP) / COLUMN_WIDTH).toInt().coerceIn(1, MOST_COLUMNS)
            val atTop = list.keyAtTop(columns)
            LazyScrollCueBox(
                state = list,
                fadeColor = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize(),
                bottomInset = LocalTabBarClearance.current,
            ) {
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = Spacing.s, bottom = tabPageBottom(Spacing.xl)),
                ) {
                    item(key = "head") {
                        TopicHead(shown, titled = onBack == null, onPractise, onFocus = { choosing = true }, onCounts = { vm.setPracticeCounts(it) })
                    }
                    if (shown.topic.id == COUNTRIES || shown.lessons.isNotEmpty() || shown.mistakes.isNotEmpty() || shown.texts.isNotEmpty()) item(key = "beyond") { TopicBeyond(shown, french, onOpenLink) }
                    val (words, expressions) = parts
                    listOf(Res.string.search_words to words, Res.string.search_expressions to expressions).forEach { (title, part) ->
                        if (part.isEmpty()) return@forEach
                        item(key = title.key) { WordsHeading(stringResource(title), part) { vm.add(it) } }
                        items(part.chunked(columns), key = { row -> row.rowKey(atTop) { it.row.id } }) { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(COLUMN_GAP), modifier = Modifier.height(IntrinsicSize.Min)) {
                                pair.forEach { word ->
                                    Column(Modifier.weight(1f).fillMaxHeight()) {
                                        WordRow(word, onAdd = { vm.add(listOf(word.row.id)) }, { onOpenEntry(word.row.id) }, Modifier.weight(1f))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    }
                                }
                                repeat(columns - pair.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
        if (choosing) {
            FocusDialog(
                topic = shown.topic,
                focused = id in shown.settings.topics,
                first = id in shown.settings.firstTopics,
                onFocus = { first -> vm.focus(first); choosing = false },
                onUnfocus = { vm.unfocus(); choosing = false },
                onDismiss = { choosing = false },
            )
        }
    }
}

/** The narrowest a column of words gets beside another at the default text size, with the gap after it. */
private val COLUMN_WIDTH = 296.dp
private const val MOST_COLUMNS = 5
private val COLUMN_GAP = 32.dp

/** How many words **Add the next** adds: about a day's worth. */
private const val BATCH = 5

@Composable
private fun ReportTopic(topic: Topic) = ReportButton("Topic", topic.title(false), topic.id, Res.string.report_title_topic, CardProblem.forTopics)

/** What the topic is about and how far the learner is. [titled] says its name, where no bar does. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicHead(ui: TopicUi, titled: Boolean, onPractise: () -> Unit, onFocus: () -> Unit, onCounts: (Boolean) -> Unit) {
    val french = frenchUi()
    val focused = ui.topic.id in ui.settings.topics
    Panel(Modifier.fillMaxWidth()) {
        // The title shares its line with a button, whose room to touch is higher than the title.
        Column(Modifier.padding(start = Spacing.l, end = Spacing.l, top = if (titled) 6.dp else Spacing.l, bottom = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Column {
                if (titled) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WholeText(fr(ui.topic.title(french)), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).semantics { heading() })
                        ReportTopic(ui.topic)
                    }
                }
                Text(fr(ui.topic.summary(french)), style = MaterialTheme.typography.bodyMedium)
            }
            ui.count?.let { count ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val small = MaterialTheme.typography.bodySmall
                    val ink = MaterialTheme.colorScheme.onSurfaceVariant
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(startedInWords(count), style = small, color = ink, modifier = Modifier.padding(end = Spacing.m))
                        if (ui.known > 0) Text(pluralStringResource(Res.plurals.topics_known, ui.known, grouped(ui.known)), style = small, color = ink)
                    }
                    count.progress?.let { StartedBar(it) }
                }
            }
            PanelButtons {
                Button(onClick = onPractise, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.topics_study), textAlign = TextAlign.Center) }
                FilledTonalButton(onClick = onFocus, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.heightIn(min = 48.dp)) {
                    if (focused) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(Spacing.s))
                    }
                    Text(
                        stringResource(
                            when {
                                !focused -> Res.string.topics_put_in_focus
                                ui.topic.id in ui.settings.firstTopics -> Res.string.topics_in_focus_first
                                else -> Res.string.topics_in_focus_mixed
                            },
                        ),
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(Spacing.s))
                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }
            // The same switch as in Settings: turned off, practising a topic changes nothing.
            Row(
                Modifier
                    .fillMaxWidth()
                    .bleed(Spacing.s)
                    .clip(MaterialTheme.shapes.medium)
                    .heightIn(min = 48.dp)
                    .toggleable(value = ui.settings.topicPracticeCounts, role = Role.Switch, onValueChange = onCounts)
                    .padding(horizontal = Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(Res.string.topics_practice_counts), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(if (ui.settings.topicPracticeCounts) Res.string.topics_practice_counts_on else Res.string.topics_free_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = ui.settings.topicPracticeCounts, onCheckedChange = null)
            }
        }
    }
}

/** The topic whose words Small words asks about. */
internal const val COUNTRIES = "countries"
private val COUNTRY_WORDS = WordChoice.write(WordGroup.entries.filter { it.countries }.map(::WordChoice))

/** The topic that leads to the Culture page. */
private const val CULTURE = "culture"

/** The lessons, the common mistakes, and the texts of the topic, folded so that its words stay close to the top. */
@Composable
private fun TopicBeyond(ui: TopicUi, french: Boolean, onOpenLink: (AppLink) -> Unit) {
    var lessons by rememberSaveable { mutableStateOf(false) }
    var mistakes by rememberSaveable { mutableStateOf(false) }
    var texts by rememberSaveable { mutableStateOf(false) }
    val more = ui.lessons.isNotEmpty() || ui.mistakes.isNotEmpty() || ui.texts.isNotEmpty()
    Column(Modifier.fillMaxWidth().padding(top = Spacing.m)) {
        if (ui.topic.id == COUNTRIES) {
            PageRow(requireNotNull(LinkKind.SmallWords.routine?.activity?.icon), stringResource(Res.string.words_link, stringResource(WordGroup.CountriesIn.title)), onClick = { onOpenLink(AppLink(LinkKind.SmallWords, COUNTRY_WORDS, "")) }, detail = stringResource(WordGroup.CountriesIn.help))
            if (more) RowDivider()
        }
        if (ui.topic.id == CULTURE) {
            PageRow(requireNotNull(LinkKind.Culture.routine?.activity?.icon), stringResource(Res.string.culture_title), onClick = { onOpenLink(AppLink(LinkKind.Culture, "", "")) }, detail = stringResource(Res.string.culture_line))
            if (more) RowDivider()
        }
        if (ui.lessons.isNotEmpty()) {
            FoldRow(requireNotNull(LinkKind.Lesson.routine?.activity?.icon), pluralStringResource(Res.plurals.topics_lessons, ui.lessons.size, ui.lessons.size), lessons, { lessons = !lessons }) {
                LinkChips(ui.lessons.map { AppLink(LinkKind.Lesson, it.id, it.title(french)) }, onOpenLink)
            }
        }
        if (ui.mistakes.isNotEmpty()) {
            if (ui.lessons.isNotEmpty()) RowDivider()
            FoldRow(requireNotNull(LinkKind.Mistake.routine?.activity?.icon), pluralStringResource(Res.plurals.topics_mistakes, ui.mistakes.size, ui.mistakes.size), mistakes, { mistakes = !mistakes }) {
                LinkChips(ui.mistakes.map { AppLink(LinkKind.Mistake, it.id, it.shownTitle(), asWritten = true) }, onOpenLink)
            }
        }
        if (ui.texts.isNotEmpty()) {
            if (ui.lessons.isNotEmpty() || ui.mistakes.isNotEmpty()) RowDivider()
            FoldRow(requireNotNull(LinkKind.Reading.routine?.activity?.icon), pluralStringResource(Res.plurals.topics_texts, ui.texts.size, ui.texts.size), texts, { texts = !texts }) {
                LinkChips(ui.texts.map { AppLink(LinkKind.Reading, it.id, "${it.title} · ${it.level.name}") }, onOpenLink)
            }
        }
    }
}

@Composable
private fun WordsHeading(title: String, words: List<TopicWord>, onAdd: (List<String>) -> Unit) {
    val next = words.filter { it.canAdd }.take(BATCH).map { it.row.id }
    EndOrUnder(
        end = {
            if (next.isNotEmpty()) {
                TextButton(
                    onClick = { onAdd(next) },
                    shape = MaterialTheme.shapes.extraSmall,
                    contentPadding = PaddingValues(vertical = Spacing.s),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(pluralStringResource(Res.plurals.topics_add_next, next.size, next.size), textAlign = TextAlign.Center)
                }
            }
        },
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.l).heightIn(min = 48.dp),
        under = 0.dp,
    ) { GroupHeading(title) }
}

/**
 * The other region's words (when the learner doesn't study it) and ignored words stay in the list
 * with a word that says so: the topic shows everything it has.
 */
@Composable
private fun WordRow(word: TopicWord, onAdd: () -> Unit, onOpen: () -> Unit, modifier: Modifier) {
    val row = word.row
    WordMenu(word = { row.menuState(word.queued) }, onOpen = onOpen) {
        Row(
            modifier.fillMaxWidth().bleed(Spacing.s).clickable(role = Role.Button, onClick = onOpen).heightIn(min = 64.dp).padding(Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Column(Modifier.weight(1f)) {
                WholeText(saidInFrench(fr(row.term)), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                Text(
                    listOfNotNull(row.regional()?.let { regionLabel(it) }, en(EnglishChoice.gloss(row.id, row.gloss))).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            when {
                // Un-ignoring is done on the word's page, where the other flags are.
                word.status == Status.Ignored -> State(stringResource(Res.string.topics_word_ignored))
                word.excluded -> Column(horizontalAlignment = Alignment.End) {
                    State(stringResource(Res.string.topics_word_excluded))
                    AddButton(stringResource(Res.string.entry_include), stringResource(Res.string.entry_include_word_named, fr(row.term)), onAdd)
                }
                word.canAdd -> AddButton(stringResource(Res.string.gender_add_to_fsrs), stringResource(Res.string.topics_add_named, fr(row.term)), onAdd)
                word.status == Status.New -> State(stringResource(Res.string.gender_in_fsrs))
                word.status == Status.Known -> State(stringResource(Res.string.topics_word_known))
                else -> State(statusLabel(word.status))
            }
        }
    }
}

@Composable
private fun State(text: String) = Tag(text, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)

/** [named] is what a screen reader says: a page full of buttons that all say « Add » tells nothing apart. */
@Composable
private fun AddButton(label: String, named: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shapes = pressShapes(),
        border = panelOutline(),
        contentPadding = PaddingValues(horizontal = Spacing.l),
        modifier = Modifier.semantics { contentDescription = named },
    ) { Text(label, textAlign = TextAlign.Center) }
}

/** Asks whether a topic's words should come before every other new card or be mixed in with them. */
@Composable
private fun FocusDialog(topic: Topic, focused: Boolean, first: Boolean, onFocus: (Boolean) -> Unit, onUnfocus: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        modifier = Modifier.arrowsMove(),
        onDismissRequest = onDismiss,
        title = { Text(fr(topic.title(frenchUi()))) },
        text = {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(Res.string.topics_how), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                FocusOption(
                    title = stringResource(Res.string.topics_first),
                    summary = stringResource(Res.string.topics_first_help),
                    selected = focused && first,
                    onClick = { onFocus(true) },
                )
                FocusOption(
                    title = stringResource(Res.string.topics_mixed),
                    summary = stringResource(Res.string.topics_mixed_help),
                    selected = focused && !first,
                    onClick = { onFocus(false) },
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
        dismissButton = if (focused) {
            { TextButton(onClick = onUnfocus) { Text(stringResource(Res.string.topics_stop)) } }
        } else {
            null
        },
    )
}

@Composable
private fun FocusOption(title: String, summary: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .bleed(Spacing.s)
            .clip(MaterialTheme.shapes.medium)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(Spacing.s),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
