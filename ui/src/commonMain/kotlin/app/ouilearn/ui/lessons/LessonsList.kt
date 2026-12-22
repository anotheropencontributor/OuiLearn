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

import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import app.ouilearn.ui.components.LocalWideLayout
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.LessonRecord
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.LessonProgress
import app.ouilearn.data.Offer
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.data.StudyRepository
import app.ouilearn.ui.components.OfferRow
import app.ouilearn.ui.components.Offers
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.lesson_stars
import app.ouilearn.ui.res.lessons_for_you
import app.ouilearn.ui.res.lessons_for_you_help
import app.ouilearn.ui.res.lessons_intro
import app.ouilearn.ui.res.lessons_known_words
import app.ouilearn.ui.res.lessons_level_complete
import app.ouilearn.ui.res.lessons_level_progress
import app.ouilearn.ui.res.lessons_level_stars
import app.ouilearn.ui.res.lessons_mark_done
import app.ouilearn.ui.res.lessons_mark_done_named
import app.ouilearn.ui.res.lessons_mark_not_done
import app.ouilearn.ui.res.lessons_mark_not_done_named
import app.ouilearn.ui.res.lessons_points
import app.ouilearn.ui.res.lessons_rewards_turn_off
import app.ouilearn.ui.res.lessons_rewards_turn_on
import app.ouilearn.ui.res.lessons_stars_total
import app.ouilearn.ui.res.lessons_summary
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.animMs
import app.ouilearn.ui.theme.screenSpring
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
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
    /** How many of each lesson's words the learner already knows. */
    val known: Map<String, Int>,
    /** Lessons the learner marked done or not done by hand. */
    val marks: Map<String, Boolean> = emptyMap(),
) {
    /** The lessons that count as done, by a run or by hand. */
    val done: Set<String> = LessonProgress.done(records, marks)

    fun knownShare(lesson: Lesson): Float =
        if (lesson.words.isEmpty()) 0f else (known[lesson.id] ?: 0).toFloat() / lesson.words.size

    val suggested: List<Lesson>
        get() = Lessons.suggest(lessons, settings.startLevel, done, ::knownShare)
}

/**
 * The library with the learner's progress and how many of each lesson's words they know. Shared by
 * the lesson list and Today, which both show what fits the learner best.
 */
class LessonLibrary(
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val lessonProgress: LessonProgress,
    private val settingsRepo: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private val known = MutableStateFlow<Map<String, Int>?>(null)

    val state: Flow<LessonsUi?> = combine(
        known,
        lessonProgress.records,
        lessonProgress.marks,
        settingsRepo.settings,
    ) { k, records, marks, settings ->
        k?.let { LessonsUi(content.lessons().lessons, records, settings, it, marks) }
    }

    /** Words get studied between visits, so the counts are worked out again when a screen shows. */
    fun refresh() = scope.launch {
        deckReady.first { it }
        val lessons = content.lessons().lessons
        val knownIds = deck.knownAmong(lessons.flatMap { it.words }.toSet())
        known.value = lessons.associate { l -> l.id to l.words.count { it in knownIds } }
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

    fun setRewards(on: Boolean) = viewModelScope.launch { settingsRepo.update { it.copy(lessonRewards = on) } }

    fun mark(id: String, done: Boolean) = lessonProgress.mark(id, done)

    /** Marks a lesson done after a pause; if the screen goes away first, it's marked straight away. */
    fun markLater(id: String, delayMs: Long) = viewModelScope.launch {
        try {
            delay(delayMs)
        } finally {
            lessonProgress.mark(id, true)
        }
    }
}

/** The lesson library: lessons picked for the learner, then every lesson of one level. */
@Composable
fun LessonsList(onOpen: (String) -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val vm = appViewModel { LessonsViewModel(it.content, it.deck, it.deckReady, it.lessonProgress, it.settings, it.study) }
    val offer by vm.offers.current.collectAsStateWithLifecycle()
    val ui by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }
    val data = ui ?: return
    val french = frenchUi()
    var shownLevel by rememberSaveable(data.settings.startLevel) { mutableStateOf(data.settings.startLevel.name) }
    val level = Level.valueOf(shownLevel)
    val rewards = data.settings.lessonRewards
    val suggested = data.suggested
    val animate = LocalAnimations.current
    val swapMs = animMs(250)
    val markPause = animMs(350)
    val scope = rememberCoroutineScope()
    var leavingIds by remember { mutableStateOf(emptySet<String>()) }

    // On a wide layout the lessons sit side by side in a grid; headings and chips span the full width.
    val listState = rememberLazyGridState()
    app.ouilearn.ui.components.ScrollToTopOnReselect(listState)
    app.ouilearn.ui.components.LazyGridScrollCueBox(
        state = listState,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
        bottomInset = app.ouilearn.ui.components.LocalTabBarClearance.current,
    ) {
        LazyVerticalGrid(
            columns = if (LocalWideLayout.current) GridCells.Adaptive(LESSON_MIN_WIDTH) else GridCells.Fixed(1),
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = FullLine) {
                Text(
                    stringResource(Res.string.lessons_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Only the level matters here; what to do about easier words is Today's.
            (offer as? Offer.HigherLevel)?.let { item(span = FullLine) { OfferRow(it, vm.offers, onShowWords = {}) } }
            if (rewards) item(span = FullLine) { RewardsSummary(data) }
            if (suggested.isNotEmpty()) {
                item(span = FullLine) {
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(Res.string.lessons_for_you), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        Text(
                            stringResource(Res.string.lessons_for_you_help),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(suggested, key = { "for-you-${it.id}" }) { lesson ->
                    // A lesson checked off here shows its tick for a moment, then fades out, and the
                    // next one fades in after it, so the swap can be followed.
                    val leaving = lesson.id in leavingIds
                    LessonCard(
                        lesson,
                        data,
                        french,
                        rewards,
                        highlighted = true,
                        onMark = { done ->
                            if (done && animate) {
                                leavingIds = leavingIds + lesson.id
                                // Saved by the view model, so leaving the screen meanwhile still saves it.
                                vm.markLater(lesson.id, markPause.toLong())
                                scope.launch {
                                    delay(markPause.toLong() + 3L * swapMs)
                                    leavingIds = leavingIds - lesson.id
                                }
                            } else {
                                vm.mark(lesson.id, done)
                            }
                        },
                        onClick = { onOpen(lesson.id) },
                        markedNow = leaving,
                        modifier = if (animate) {
                            Modifier.animateItem(
                                fadeInSpec = tween(swapMs, delayMillis = swapMs),
                                placementSpec = screenSpring(LocalAnimationSpeed.current, IntOffset.VisibilityThreshold),
                                fadeOutSpec = tween(swapMs),
                            )
                        } else {
                            Modifier
                        },
                    )
                }
            }
            item(span = FullLine) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Level.entries.forEach { l ->
                        FilterChip(
                            selected = l == level,
                            onClick = { shownLevel = l.name },
                            label = { Text(l.name) },
                        )
                    }
                }
            }
            val atLevel = data.lessons.filter { it.level == level }
            item(span = FullLine) { LevelHeader(level, atLevel, data.records, data.done, rewards) }
            items(atLevel, key = { it.id }) { lesson ->
                LessonCard(lesson, data, french, rewards, highlighted = false, onMark = { vm.mark(lesson.id, it) }, onClick = { onOpen(lesson.id) })
            }
            item(span = FullLine) {
                TextButton(onClick = { vm.setRewards(!rewards) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (rewards) Res.string.lessons_rewards_turn_off else Res.string.lessons_rewards_turn_on))
                }
            }
        }
    }
}

/** The narrowest a lesson's card gets in the grid on a wide layout. */
private val LESSON_MIN_WIDTH = 300.dp

private val FullLine: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

@Composable
private fun RewardsSummary(data: LessonsUi) {
    var showRewards by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val stars = data.records.values.sumOf { it.stars }
    val points = data.records.values.sumOf { it.points }
    Panel(onClick = { showRewards = true }, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(pluralStringResource(Res.plurals.lessons_points, points, grouped(points)), style = MaterialTheme.typography.titleLarge)
                Text(
                    pluralStringResource(Res.plurals.lessons_stars_total, stars, grouped(stars)) + " · " +
                        stringResource(Res.string.lessons_summary, data.lessons.count { it.id in data.done }, data.lessons.size),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            app.ouilearn.ui.components.Chevron()
        }
    }
    if (showRewards) {
        app.ouilearn.ui.components.RewardsBreakdownSheet(onDismiss = { showRewards = false })
    }
}

@Composable
private fun LevelHeader(level: Level, lessons: List<Lesson>, records: Map<String, LessonRecord>, doneIds: Set<String>, rewards: Boolean) {
    val done = lessons.count { it.id in doneIds }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${level.name} · ${levelTitle(level)}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Text(
                if (done == lessons.size && done > 0) stringResource(Res.string.lessons_level_complete)
                else pluralStringResource(Res.plurals.lessons_level_progress, done, done, lessons.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        LinearProgressIndicator(
            progress = { if (lessons.isEmpty()) 0f else done.toFloat() / lessons.size },
            modifier = Modifier.fillMaxWidth(),
            drawStopIndicator = {},
        )
        if (rewards) {
            val stars = lessons.sumOf { records[it.id]?.stars ?: 0 }
            Text(
                pluralStringResource(Res.plurals.lessons_level_stars, stars, stars, lessons.size * 3),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LessonCard(
    lesson: Lesson,
    data: LessonsUi,
    french: Boolean,
    rewards: Boolean,
    highlighted: Boolean,
    onMark: (Boolean) -> Unit,
    onClick: () -> Unit,
    markedNow: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val record = data.records[lesson.id]
    val done = markedNow || lesson.id in data.done
    val known = data.known[lesson.id] ?: 0
    val content: @Composable () -> Unit = {
        // The text on the left, one line under another, and the tick on the right, centred on the
        // card, so nothing has to line up across the two corners.
        Row(Modifier.padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(lesson.level.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    if (record != null && rewards) Stars(record.stars, size = 16.dp)
                }
                Text(fr(lesson.title(french)), style = MaterialTheme.typography.titleMedium)
                Text(
                    fr(lesson.goal(french)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (highlighted) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (known > 0) {
                    Text(
                        pluralStringResource(Res.plurals.lessons_known_words, known, known, lesson.words.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            val markLabel = stringResource(
                if (done) Res.string.lessons_mark_not_done_named else Res.string.lessons_mark_done_named,
                fr(lesson.title(french)),
            )
            Tip(stringResource(if (done) Res.string.lessons_mark_not_done else Res.string.lessons_mark_done)) {
                IconToggleButton(
                    checked = done,
                    onCheckedChange = onMark,
                    modifier = Modifier.semantics { contentDescription = markLabel },
                ) {
                    Icon(
                        if (done) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
    if (highlighted) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
        ) { content() }
    } else {
        Panel(onClick = onClick, modifier = modifier.fillMaxWidth()) { content() }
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
