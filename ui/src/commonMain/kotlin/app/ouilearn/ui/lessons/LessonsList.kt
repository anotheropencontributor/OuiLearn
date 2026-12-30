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

package app.ouilearn.ui.lessons

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.GrammarPoints
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.LessonRecord
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.core.lessons.NextStep
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.LessonProgress
import app.ouilearn.data.Offer
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LevelChips
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.OfferRow
import app.ouilearn.ui.components.Offers
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PanelButtons
import app.ouilearn.ui.components.RowMotion
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.SearchDoor
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.TitledMargins
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.keepsScrollArrowOff
import app.ouilearn.ui.components.keyAtTop
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.components.moving
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rememberRowMotion
import app.ouilearn.ui.components.rowKey
import app.ouilearn.ui.components.unfolds
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.browse_home_search
import app.ouilearn.ui.res.lesson_stars
import app.ouilearn.ui.res.lessons_done
import app.ouilearn.ui.res.lessons_grammar
import app.ouilearn.ui.res.lessons_hide_done
import app.ouilearn.ui.res.lessons_level_complete
import app.ouilearn.ui.res.lessons_level_progress
import app.ouilearn.ui.res.lessons_next
import app.ouilearn.ui.res.lessons_show_done
import app.ouilearn.ui.res.lessons_start_next
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource


data class LessonsUi(
    val lessons: List<Lesson>,
    val records: Map<String, LessonRecord>,
    val settings: Settings,
    val points: GrammarPoints,
    /** How many of each lesson's words the learner already knows, which Today says. */
    val known: Map<String, Int>,
    /** How many of each lesson's words the learner has started, which decides what fits them best. */
    val started: Map<String, Int>,
    /** Lessons the learner marked done or not done by hand. */
    val marks: Map<String, Boolean> = emptyMap(),
) {
    /** The lessons that count as done, by a run or by hand. */
    val done: Set<String> = LessonProgress.done(records, marks)

    fun startedShare(lesson: Lesson): Float =
        if (lesson.words.isEmpty()) 0f else (started[lesson.id] ?: 0).toFloat() / lesson.words.size

    /** The lesson to do next, or null once every one is done. */
    val next: Lesson? get() = NextStep.lesson(lessons, settings.startLevel, done, ::startedShare)
}

/**
 * The library with the learner's progress and how many of each lesson's words they know or have started. Shared by
 * the lesson list and Today, which both show the lesson to do next.
 */
class LessonLibrary(
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val lessonProgress: LessonProgress,
    private val settingsRepo: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private class Counts(val known: Map<String, Int>, val started: Map<String, Int>)

    private val words = MutableStateFlow<Counts?>(null)

    val state: Flow<LessonsUi?> = combine(
        words,
        lessonProgress.records,
        lessonProgress.marks,
        settingsRepo.settings,
    ) { counts, records, marks, settings ->
        counts?.let { LessonsUi(content.lessons().lessons, records, settings, content.grammarPoints(), it.known, it.started, marks) }
    }

    /** Words get studied between visits, so the counts are worked out again when a screen shows. */
    fun refresh() = scope.launch {
        deckReady.first { it }
        val lessons = content.lessons().lessons
        val ids = lessons.flatMapTo(HashSet()) { it.words }
        fun perLesson(among: Set<String>) = lessons.associate { l -> l.id to l.words.count { it in among } }
        words.value = Counts(perLesson(deck.knownAmong(ids)), perLesson(deck.startedAmong(ids)))
    }
}

class LessonsViewModel(
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val lessonProgress: LessonProgress,
    private val settingsRepo: SettingsRepository,
    study: StudyRepository,
) : ViewModel() {
    private val library = LessonLibrary(content, deck, deckReady, lessonProgress, settingsRepo, viewModelScope)

    val state: StateFlow<LessonsUi?> = library.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val offers = Offers(deckReady, settingsRepo, study, viewModelScope)

    fun refresh() {
        library.refresh()
        offers.refresh()
    }
}

/** The lessons of one level: how far the learner is, those done folded into a line, the next one, and the rest. */
@Composable
fun LessonsList(onSearch: () -> Unit, onOpen: (String) -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val vm = appViewModel { LessonsViewModel(it.content, it.deck, it.deckReady, it.lessonProgress, it.settings, it.study) }
    val offer by vm.offers.current.collectAsStateWithLifecycle()
    val ui by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }
    // The words are being installed right after setup, which takes longer than a page can wait.
    val installing = !appContainer().deckReady.value
    ComeInWith(ready = ui != null || installing)
    val data = ui ?: return Box(modifier) { StillReading(contentPadding) }
    val french = frenchUi()
    val next = data.next
    // A new level of the learner's shows its own lessons, not the ones looked at before.
    // Under a key, since what was saved comes back whatever its inputs are.
    var picked by key(data.settings.startLevel) { rememberSaveable { mutableStateOf<String?>(null) } }
    val level = picked?.let(Level::valueOf) ?: next?.level ?: data.settings.startLevel
    var doneShown by rememberSaveable { mutableStateOf(false) }
    val atLevel = data.lessons.filter { it.level == level }
    val (done, open) = atLevel.partition { it.id in data.done }

    val listState = rememberLazyListState()
    ScrollToTopOnReselect(listState)
    val wide = LocalWideLayout.current
    // Finished lessons fold out, and another level's come in, as the texts of Reading do.
    val motion = rememberRowMotion()
    LazyScrollCueBox(
        state = listState,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
        bottomInset = LocalTabBarClearance.current,
    ) {
        BoxWithConstraints {
            val room = maxWidth - contentPadding.calculateLeftPadding(LayoutDirection.Ltr) - contentPadding.calculateRightPadding(LayoutDirection.Ltr)
            val columns = if (wide) ((room + CARD_GAP) / (LESSON_MIN_WIDTH + CARD_GAP)).toInt().coerceAtLeast(1) else 1
            val atTop = listState.keyAtTop(columns)
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(CARD_GAP),
            ) {
                item(key = "search") { SearchDoor(stringResource(Res.string.browse_home_search), onSearch) }
                item(key = "levels") { LevelChips(level, onPick = { picked = it.name }, maxWidth = Dp.Infinity) }
                // Only the level matters here; what to do about easier words is Today's.
                (offer as? Offer.HigherLevel)?.let { item(key = "offer") { OfferRow(it, vm.offers) } }
                item(key = "progress") { LevelProgressLine(level, done.size, atLevel.size, moving(motion)) }
                // With the whole level done, its lessons are all there is to show.
                if (done.isNotEmpty() && open.isNotEmpty()) {
                    item(key = "done") { DoneFold(done.size, doneShown, moving(motion)) { doneShown = !doneShown } }
                }
                if (doneShown || open.isEmpty()) cards(done, columns, atTop, motion) { lesson, card -> LessonCard(lesson, data, french, onOpen, card) }
                if (next != null && next.level == level) {
                    item(key = "next") { NextLesson(next, data, french, moving(motion), onOpen) }
                }
                cards(open.filter { it != next }, columns, atTop, motion) { lesson, card -> LessonCard(lesson, data, french, onOpen, card) }
            }
        }
    }
}

/** The narrowest a lesson's card gets beside another on a wide layout. */
private val LESSON_MIN_WIDTH = 300.dp
private val CARD_GAP = 12.dp

/** Cards side by side, those of a row as tall as the tallest, which a lazy grid can't do. */
private fun LazyListScope.cards(lessons: List<Lesson>, columns: Int, atTop: Any?, motion: RowMotion?, card: @Composable (Lesson, Modifier) -> Unit) {
    items(lessons.chunked(columns), key = { row -> row.rowKey(atTop) { it.id } }) { row ->
        Row(if (columns > 1) moving(motion).height(IntrinsicSize.Min) else moving(motion), horizontalArrangement = Arrangement.spacedBy(CARD_GAP)) {
            row.forEach { card(it, Modifier.weight(1f).fillMaxHeight()) }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** What the level stands for, and how many of its lessons are done. */
@Composable
private fun LevelProgressLine(level: Level, done: Int, total: Int, modifier: Modifier) {
    Column(modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EndOrUnder(
            end = {
                Text(
                    if (done == total && done > 0) stringResource(Res.string.lessons_level_complete)
                    else pluralStringResource(Res.plurals.lessons_level_progress, done, done, total),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        ) {
            Text(levelTitle(level), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        }
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else done.toFloat() / total },
            // The numbers beside the title say it already.
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            drawStopIndicator = {},
        )
    }
}

/** The level's finished lessons in one line, which opens and folds them away again. */
@Composable
private fun DoneFold(count: Int, open: Boolean, modifier: Modifier, onToggle: () -> Unit) {
    Row(
        modifier
            .bleed(PLACE_INSET)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onToggle)
            .unfolds(open, onToggle)
            .heightIn(min = 48.dp)
            .padding(horizontal = PLACE_INSET),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
            pluralStringResource(if (open) Res.plurals.lessons_hide_done else Res.plurals.lessons_show_done, count, count),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null)
    }
}

/** The lesson to do next, as Today suggests it. */
@Composable
private fun NextLesson(lesson: Lesson, data: LessonsUi, french: Boolean, modifier: Modifier, onOpen: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.primaryContainer, contentColor = colors.onPrimaryContainer, shape = MaterialTheme.shapes.large, border = panelOutline(), modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(TitledMargins), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.lessons_next), style = MaterialTheme.typography.labelLarge)
            Text(fr(lesson.title(french)), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text(fr(lesson.goal(french)), style = MaterialTheme.typography.bodyLarge)
            data.points.beside(lesson.id, french)?.let { GrammarTag(it, colors.surface, colors.onSurface) }
            PanelButtons(Modifier.padding(top = Spacing.s)) {
                Button(onClick = { onOpen(lesson.id) }, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp).keepsScrollArrowOff()) {
                    Text(stringResource(Res.string.lessons_start_next), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
internal fun GrammarTag(point: String, container: Color, content: Color) {
    Tag(stringResource(Res.string.lessons_grammar, fr(point)), container, content, Modifier.padding(top = 4.dp))
}

@Composable
private fun LessonCard(lesson: Lesson, data: LessonsUi, french: Boolean, onOpen: (String) -> Unit, modifier: Modifier) {
    val done = lesson.id in data.done
    val colors = MaterialTheme.colorScheme
    Panel(onClick = { onOpen(lesson.id) }, modifier = modifier) {
        Row(Modifier.padding(TitledMargins).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            // The tags of cards side by side stand level, at the foot of each.
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(fr(lesson.title(french)), style = MaterialTheme.typography.titleMedium)
                    Text(fr(lesson.goal(french)), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    data.points.beside(lesson.id, french)?.let { Box(Modifier.padding(top = 4.dp)) { GrammarTag(it, colors.secondaryContainer, colors.onSecondaryContainer) } }
                    val stars = data.records[lesson.id]?.stars
                    if (stars != null && data.settings.lessonRewards) Stars(stars, Modifier.padding(top = 6.dp), size = 16.dp)
                }
            }
            if (done) Icon(Icons.Filled.CheckCircle, contentDescription = stringResource(Res.string.lessons_done), tint = colors.primary)
        }
    }
}

@Composable
fun Stars(count: Int, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    val label = pluralStringResource(Res.plurals.lesson_stars, count, count)
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = label }) {
        repeat(3) { i ->
            Icon(
                if (i < count) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = if (i < count) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(size),
            )
        }
    }
}
