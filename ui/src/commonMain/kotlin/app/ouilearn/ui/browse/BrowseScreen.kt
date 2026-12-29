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

package app.ouilearn.ui.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Articles
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.LookUps
import app.ouilearn.data.Settings
import app.ouilearn.data.StatsRepository
import app.ouilearn.data.db.HardWord
import app.ouilearn.data.db.WordCounts
import app.ouilearn.ui.EnglishChoice
import app.ouilearn.ui.GrammarRoute
import app.ouilearn.ui.LookedUpRoute
import app.ouilearn.ui.NotesRoute
import app.ouilearn.ui.SituationsRoute
import app.ouilearn.ui.TopicRoute
import app.ouilearn.ui.TopicsRoute
import app.ouilearn.ui.WordsRoute
import app.ouilearn.ui.components.AddCardButton
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.FamilyChoice
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LargePageWidth
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageColumn
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.PlaceRow
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.SearchDoor
import app.ouilearn.ui.components.SearchInBar
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TILE_GAP
import app.ouilearn.ui.components.TWO_PANE_WIDTH
import app.ouilearn.ui.components.Tile
import app.ouilearn.ui.components.TileInColumn
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.collectOnceInPlace
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.labelWidths
import app.ouilearn.ui.components.labelsFit
import app.ouilearn.ui.components.readWhole
import app.ouilearn.ui.components.rememberFoldColumns
import app.ouilearn.ui.components.rememberTabVisitScrollState
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.browse_all_words
import app.ouilearn.ui.res.browse_all_words_line
import app.ouilearn.ui.res.browse_expressions_line
import app.ouilearn.ui.res.browse_filter_level
import app.ouilearn.ui.res.browse_find_by
import app.ouilearn.ui.res.browse_grammar_line
import app.ouilearn.ui.res.browse_home_search
import app.ouilearn.ui.res.browse_known
import app.ouilearn.ui.res.browse_level_line
import app.ouilearn.ui.res.browse_my_cards
import app.ouilearn.ui.res.browse_notes_line
import app.ouilearn.ui.res.browse_situations_line
import app.ouilearn.ui.res.browse_slipping
import app.ouilearn.ui.res.browse_topics_line
import app.ouilearn.ui.res.browse_your_words
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.looked_up_line
import app.ouilearn.ui.res.looked_up_title
import app.ouilearn.ui.res.nav_browse
import app.ouilearn.ui.res.notes_title
import app.ouilearn.ui.res.sayit_tab_situations
import app.ouilearn.ui.res.search_expressions
import app.ouilearn.ui.res.status_learning
import app.ouilearn.ui.res.status_shaky
import app.ouilearn.ui.res.today_done_cards
import app.ouilearn.ui.res.topics_title
import app.ouilearn.ui.res.topics_word_count
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.topics.TopicGrid
import app.ouilearn.ui.topics.TopicsViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The words of the learner's that Browse counts, each group with the filter its list opens on. */
enum class WordGroup(val label: StringResource, val icon: ImageVector, val count: (WordCounts) -> Int, val filter: BrowseFilter) {
    Learning(Res.string.status_learning, Icons.AutoMirrored.Outlined.TrendingUp, { it.learning }, BrowseFilter(statuses = setOf(Status.Learning))),

    // A word marked I know it is known as well as one learned here, as on Progress.
    Known(Res.string.browse_known, Icons.Outlined.Check, { it.known }, BrowseFilter(statuses = setOf(Status.Known, Status.Mastered))),
    Unsure(Res.string.status_shaky, Icons.Outlined.WarningAmber, { it.unsure }, BrowseFilter(statuses = setOf(Status.Shaky))),
    Own(Res.string.browse_my_cards, Icons.Outlined.EditNote, { it.own }, BrowseFilter(customOnly = true)),
}

/** What Progress counts of a level: the words known, and those being learned. */
private val begun = setOf(Status.Learning, Status.Known, Status.Shaky, Status.Mastered)

/** The search and filters the word list of [route] opens with, or null until the learner's level is known for one that needs it. */
fun wordsStart(route: WordsRoute, settings: Settings?): BrowseFilter? {
    if (route.byLevel) return settings?.let { BrowseFilter(query = route.query, levels = setOf(it.startLevel), listSort = BrowseSort.Common, byLevel = true) }
    val group = WordGroup.entries.firstOrNull { it.name == route.show }
    val part = ListPart.entries.firstOrNull { it.name == route.part } ?: ListPart.All
    val level = Level.entries.firstOrNull { it.name == route.level }
    val family = PhraseFamily.entries.firstOrNull { it.name == route.family }?.takeIf { part == ListPart.Expressions }?.let(::FamilyChoice)
    return (group?.filter ?: BrowseFilter(statuses = if (route.started) begun else emptySet())).copy(query = route.query, part = part, levels = setOfNotNull(level), family = family)
}

/** A word the learner keeps forgetting, written with its article. */
data class SlippingWord(val id: String, val term: String, val meaning: String)

/** [hard] as their cards show them. Today lists them the same way. */
internal suspend fun slippingWords(hard: List<HardWord>, deck: DeckRepository): List<SlippingWord> {
    val entries = deck.getAll(hard.map { it.id })
    return hard.map { w -> SlippingWord(w.id, entries[w.id]?.let { Articles.inList(it) ?: it.term } ?: w.term, EnglishChoice.gloss(w.id, w.gloss)) }
}

data class BrowseUi(val counts: WordCounts, val slipping: List<SlippingWord>, val topics: Int, val lookedUp: Boolean = false)

class BrowseHomeViewModel(
    stats: StatsRepository,
    private val deck: DeckRepository,
    private val content: ContentRepository,
    private val deckReady: StateFlow<Boolean>,
    lookUps: LookUps,
) : ViewModel() {
    val state: StateFlow<BrowseUi?> = combine(
        stats.wordCounts(),
        stats.hardWords(SLIPPING),
        lookUps.current.filterNotNull().map { it.isNotEmpty() }.distinctUntilChanged(),
    ) { counts, hard, lookedUp ->
        deckReady.first { it }
        BrowseUi(counts, slippingWords(hard, deck), content.topics().size, lookedUp)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private companion object {
        const val SLIPPING = 8
    }
}

/**
 * The Browse tab: the way into the search, the learner's own words, and everything else to look
 * through. Where the platform draws the search field in its bar, what is typed there finds things
 * on this page, drawn by [search].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    onSearch: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Any) -> Unit,
    onOpenEntry: (String) -> Unit,
    search: @Composable (query: String) -> Unit,
) {
    val vm = appViewModel { BrowseHomeViewModel(it.stats, it.deck, it.content, it.deckReady, it.lookUps) }
    val topicsVm = appViewModel { TopicsViewModel(it.content, it.deck, it.settings) }
    val ui by vm.state.collectOnceInPlace(saved = false) { it != null }
    // The words are being installed right after setup, which takes longer than a page can wait.
    val installing = !appContainer().deckReady.value
    ComeInWith(ready = ui != null || installing)
    var typed by rememberSaveable { mutableStateOf("") }
    // The topics in focus come first, as on their own page, and stay where they are while it is open.
    var topicsInFront by rememberSaveable { mutableStateOf<List<String>?>(null) }
    val hint = stringResource(Res.string.browse_home_search)
    PageColumn(LargePageWidth) {
        PageScaffold(
            topBar = {
                val title = stringResource(Res.string.nav_browse)
                ScreenBar(title, actions = { AddCardButton(onAdd) }) { barActions ->
                    TopAppBar(title = { BarTitle(title) }, actions = barActions)
                }
            },
        ) { padding ->
            val inBar = SearchInBar(typed, hint) { typed = it }
            if (inBar && typed.isNotBlank()) {
                Column(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) { search(typed) }
                return@PageScaffold
            }
            BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
                val twoColumns = LocalWideLayout.current && maxWidth >= TWO_PANE_WIDTH
                // A phone on its side is wide too, but has no height for a list.
                val meanings = LocalWideLayout.current && maxHeight >= LIST_HEIGHT
                val large = twoColumns && meanings && maxWidth >= LARGE
                // Counted only for a window that shows them.
                val topicsUi = if (large) topicsVm.state.collectAsStateWithLifecycle().value else null
                // Read together, so nothing on the page moves once it shows.
                val shown = ui
                if (shown == null || large && topicsUi == null) return@BoxWithConstraints StillReading(PaddingValues())
                val scroll = rememberTabVisitScrollState()
                ScrollToTopOnReselect(scroll)
                ScrollCueBox(
                    state = scroll,
                    fadeColor = MaterialTheme.colorScheme.background,
                    bottomInset = LocalTabBarClearance.current,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, top = Spacing.xs, bottom = tabPageBottom(Spacing.xl)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(
                            Modifier.widthIn(max = if (twoColumns) Dp.Unspecified else ReadableWidth).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
                        ) {
                            if (!inBar) SearchDoor(hint, onSearch)
                            val learned = WordGroup.entries.any { it.count(shown.counts) > 0 } || shown.slipping.isNotEmpty()
                            // A large window has the room for every topic, so nothing leads to them.
                            val places = places(shown, topics = topicsUi == null)
                            if (large && !learned) {
                                FindByTiles(places, onOpen)
                            } else if (twoColumns && learned) {
                                val three = large && shown.slipping.isNotEmpty()
                                val columns = rememberFoldColumns(COLUMN_GAP)
                                Row(columns.modifier, horizontalArrangement = Arrangement.spacedBy(if (three) COLUMN_GAP else columns.gap)) {
                                    Column(Modifier.weight(if (three) 1f else columns.first).readWhole(), verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                                        YourWords(shown, onOpen)
                                        if (!large) Slipping(shown.slipping, meanings, onOpenEntry)
                                    }
                                    if (three) Column(Modifier.weight(1f).readWhole()) { Slipping(shown.slipping.take(SLIPPING_BESIDE), meanings, onOpenEntry) }
                                    FindBy(places, onOpen, Modifier.weight(if (three) 1f else columns.second).readWhole())
                                }
                            } else {
                                YourWords(shown, onOpen)
                                // In a window about as wide as high the whole list would leave no room for what is under it.
                                val low = this@BoxWithConstraints.maxHeight < WHOLE_LIST_HEIGHT
                                Slipping(if (meanings && low) shown.slipping.take(SLIPPING_BESIDE) else shown.slipping, meanings, onOpenEntry)
                                FindBy(places, onOpen)
                            }
                            if (topicsUi != null) {
                                val inFront = topicsInFront ?: topicsUi.inFocus.toList().also { topicsInFront = it }
                                Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                                    GroupHeading(stringResource(Res.string.topics_title))
                                    TopicGrid(topicsUi.topics.sortedBy { it.id !in inFront }, topicsUi, columns = (this@BoxWithConstraints.maxWidth / TOPIC_WIDTH).toInt().coerceIn(4, 9)) { onOpen(TopicRoute(it)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** From this width the topics show on the page itself, each of them at least [TOPIC_WIDTH] wide. */
private val LARGE = 1160.dp
private val TOPIC_WIDTH = 180.dp
private val COLUMN_GAP = 40.dp
private val LIST_HEIGHT = 480.dp
private val WHOLE_LIST_HEIGHT = 1000.dp

/** How many slipping words show as buttons; a list has room for all of them. */
private const val SLIPPING_CHIPS = 6

/** How many are as tall as the columns on their sides, or leave room under them in a low window. */
private const val SLIPPING_BESIDE = 4

/** The learner's words, how many of each kind, and the ways to their notes and to the words they looked up. */
@Composable
private fun YourWords(ui: BrowseUi, onOpen: (Any) -> Unit) {
    val groups = WordGroup.entries.filter { it.count(ui.counts) > 0 }
    if (groups.isEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) { OwnDoors(ui, onOpen) }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        GroupHeading(stringResource(Res.string.browse_your_words))
        Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            CountTiles(groups.map { it to it.count(ui.counts) }) { onOpen(WordsRoute(show = it.name)) }
            OwnDoors(ui, onOpen)
        }
    }
}

/** The words the learner keeps forgetting, with their [meanings] where there is room. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Slipping(words: List<SlippingWord>, meanings: Boolean, onOpenEntry: (String) -> Unit) {
    if (words.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            GroupHeading(stringResource(Res.string.browse_slipping))
            if (meanings) {
                Column(Modifier.bleed(PLACE_INSET)) {
                    words.forEachIndexed { i, word ->
                        if (i > 0) PlaceDivider()
                        PlaceRow(null, fr(word.term), en(word.meaning), { onOpenEntry(word.id) }, french = true, lines = 1)
                    }
                }
                return@Column
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                words.take(SLIPPING_CHIPS).forEach { word ->
                    AssistChip(
                        onClick = { onOpenEntry(word.id) },
                        label = {
                            Text(
                                saidInFrench(fr(word.term)),
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = LocalCardFont.current),
                                modifier = Modifier.padding(vertical = 6.dp),
                            )
                        },
                    )
                }
            }
        }
    }
}

/** The ways to My notes and, once there are any, to the words looked up lately. */
@Composable
private fun OwnDoors(ui: BrowseUi, onOpen: (Any) -> Unit) {
    Door(Icons.AutoMirrored.Outlined.StickyNote2, stringResource(Res.string.notes_title), stringResource(Res.string.browse_notes_line)) { onOpen(NotesRoute) }
    if (ui.lookedUp) Door(Icons.Outlined.History, stringResource(Res.string.looked_up_title), stringResource(Res.string.looked_up_line)) { onOpen(LookedUpRoute) }
}

/** The way to the words of [group], with how many there are. */
@Composable
private fun GroupDoor(group: WordGroup, count: Int, onClick: () -> Unit) =
    Door(group.icon, stringResource(group.label), pluralStringResource(if (group == WordGroup.Own) Res.plurals.today_done_cards else Res.plurals.topics_word_count, count, grouped(count)), onClick)

@Composable
private fun Door(icon: ImageVector, title: String, line: String, onClick: () -> Unit) {
    Panel(onClick, Modifier.fillMaxWidth().semantics { role = Role.Button }) {
        Row(
            Modifier.padding(Spacing.l),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Chevron()
        }
    }
}

/**
 * How many words each of [counts] has, as tiles that fill their rows, two or three to one, all of them
 * set the same way: the number and its name on one line, with an icon where every tile has room for it.
 * Where they are too long for one line the name goes under the number. A kind of words that has a row to
 * itself, alone or because the text is too large for tiles, is a [Door] instead: a number stretched
 * across the page would look like a figure with nothing to compare it to.
 */
@Composable
private fun CountTiles(counts: List<Pair<WordGroup, Int>>, onOpen: (WordGroup) -> Unit) {
    val names = labelWidths(counts.map { (group, _) -> stringResource(group.label) }, MaterialTheme.typography.bodyMedium)
    val numbers = labelWidths(counts.map { (_, count) -> grouped(count) }, MaterialTheme.typography.titleLarge)
    // The measures are rounded, so a dp more keeps the widest on its line.
    val widest = names.zip(numbers) { name, number -> name + number }.max() + COUNT_GAP + 1.dp
    BoxWithConstraints {
        val columns = if (counts.size == 3) 3 else 2
        val tile = (maxWidth - TILE_GAP * (columns - 1)) / columns
        val inset = if (widest <= tile - Spacing.l * 2) Spacing.l else Spacing.m
        val room = tile - inset * 2
        val oneLine = widest <= room
        val icons = oneLine && widest + COUNT_GAP + COUNT_ICON <= room
        Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            if (counts.size == 1 || maxOf(names.max(), numbers.max()) > room) {
                counts.forEach { (group, count) -> GroupDoor(group, count) { onOpen(group) } }
            } else counts.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                    row.forEach { (group, count) -> CountTile(group, count, oneLine, icons, inset, Modifier.weight(1f)) { onOpen(group) } }
                }
            }
        }
    }
}

@Composable
private fun CountTile(group: WordGroup, count: Int, oneLine: Boolean, icon: Boolean, inset: Dp, modifier: Modifier, onClick: () -> Unit) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val number = @Composable { place: Modifier -> Text(grouped(count), style = MaterialTheme.typography.titleLarge, modifier = place) }
    val name = @Composable { place: Modifier -> Text(stringResource(group.label), style = MaterialTheme.typography.bodyMedium, color = quiet, modifier = place) }
    Panel(onClick, modifier.semantics { role = Role.Button }) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = inset, vertical = Spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(COUNT_GAP),
        ) {
            if (oneLine) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(COUNT_GAP)) {
                    number(Modifier.alignByBaseline())
                    name(Modifier.alignByBaseline())
                }
            } else {
                Column(Modifier.weight(1f)) {
                    number(Modifier)
                    name(Modifier)
                }
            }
            if (icon) Icon(group.icon, contentDescription = null, tint = quiet, modifier = Modifier.size(COUNT_ICON))
        }
    }
}

private val COUNT_GAP = 8.dp
private val COUNT_ICON = 20.dp

/** A way to look something up, with what it opens. */
private class Place(val icon: ImageVector, val name: String, val line: String, val route: Any)

/** What can be looked through, whoever the learner is, [topics] first where the page doesn't show them itself. */
@Composable
private fun places(ui: BrowseUi, topics: Boolean): List<Place> = listOfNotNull(
    if (topics) Place(Icons.Outlined.Category, stringResource(Res.string.topics_title), stringResource(Res.string.browse_topics_line, ui.topics - TOPICS_NAMED), TopicsRoute) else null,
    Place(Icons.Outlined.FormatQuote, stringResource(Res.string.search_expressions), stringResource(Res.string.browse_expressions_line), WordsRoute(part = ListPart.Expressions.name)),
    Place(Icons.Outlined.Spellcheck, stringResource(Res.string.grammar_title), stringResource(Res.string.browse_grammar_line), GrammarRoute),
    Place(Icons.Outlined.QuestionAnswer, stringResource(Res.string.sayit_tab_situations), stringResource(Res.string.browse_situations_line), SituationsRoute),
    Place(Icons.Outlined.SignalCellularAlt, stringResource(Res.string.browse_filter_level), stringResource(Res.string.browse_level_line), WordsRoute(byLevel = true)),
    Place(Icons.AutoMirrored.Outlined.FormatListBulleted, stringResource(Res.string.browse_all_words), stringResource(Res.string.browse_all_words_line), WordsRoute()),
)

/** [places] in a list under their heading. */
@Composable
private fun FindBy(places: List<Place>, onOpen: (Any) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        GroupHeading(stringResource(Res.string.browse_find_by), Modifier.padding(bottom = Spacing.xs))
        // The rows keep room around them for the press, and what they hold lines up with the page.
        Column(Modifier.bleed(PLACE_INSET)) {
            places.forEachIndexed { i, place ->
                if (i > 0) PlaceDivider()
                PlaceRow(place.icon, place.name, place.line, { onOpen(place.route) })
            }
        }
    }
}

/**
 * [places] and My notes for a learner without words yet, on a large window: tiles in full rows, like the
 * topics under them. A column for the notes alone would be nearly empty. Text too large for that goes in a list.
 */
@Composable
private fun FindByTiles(places: List<Place>, onOpen: (Any) -> Unit) {
    val all = places + Place(Icons.AutoMirrored.Outlined.StickyNote2, stringResource(Res.string.notes_title), stringResource(Res.string.browse_notes_line), NotesRoute)
    BoxWithConstraints {
        val name = MaterialTheme.typography.titleSmall
        val line = MaterialTheme.typography.bodySmall
        val names = all.map { it.name }
        val about = all.map { it.line }
        val room = { columns: Int -> (maxWidth - TILE_GAP * (columns - 1)) / columns - Spacing.m * 2 }
        // Two rows only where both are full.
        val columns = listOfNotNull(all.size, (all.size / 2).takeIf { all.size % 2 == 0 }).filter {
            labelsFit(names, room(it), name, min = name.fontSize) && labelsFit(about, room(it), line, min = line.fontSize, lines = 2)
        }.firstOrNull()
        if (columns == null) {
            FindBy(all, onOpen)
            return@BoxWithConstraints
        }
        val lines = if (labelsFit(about, room(columns), line, min = line.fontSize)) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            GroupHeading(stringResource(Res.string.browse_find_by))
            Column(verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                all.chunked(columns).forEach { row ->
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                        row.forEach { place ->
                            TileInColumn(Tile(place.icon, place.name, place.line) { onOpen(place.route) }, Modifier.weight(1f).fillMaxHeight(), inset = Spacing.m, lines = lines)
                        }
                    }
                }
            }
        }
    }
}

/** How many topics the line under Topics names before "and … more". */
private const val TOPICS_NAMED = 3
