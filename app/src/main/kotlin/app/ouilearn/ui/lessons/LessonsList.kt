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

package app.ouilearn.ui.lessons

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.LessonRecord
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.frenchUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The levels the library covers. C2 learners get the C1 lessons. */
val LessonLevels = listOf(Level.A1, Level.A2, Level.B1, Level.B2, Level.C1)

fun lessonLevelFor(learner: Level): Level = if (learner > Level.C1) Level.C1 else learner

data class LessonsUi(
    val lessons: List<Lesson>,
    val records: Map<String, LessonRecord>,
    val settings: Settings,
    /** How many of each lesson's words the learner already knows. */
    val known: Map<String, Int>,
) {
    fun knownShare(lesson: Lesson): Float =
        if (lesson.words.isEmpty()) 0f else (known[lesson.id] ?: 0).toFloat() / lesson.words.size

    val suggested: List<Lesson>
        get() = Lessons.suggest(lessons, settings.startLevel, records, ::knownShare)
}

/**
 * The library with the learner's progress and how many of each lesson's words they know. Shared by
 * the lesson list and Today, which both show what fits the learner best.
 */
class LessonLibrary(private val container: AppContainer, private val scope: CoroutineScope) {
    private val known = MutableStateFlow<Map<String, Int>?>(null)

    val state: Flow<LessonsUi?> = combine(
        known,
        container.lessonProgress.records,
        container.settings.settings,
    ) { k, records, settings ->
        k?.let { LessonsUi(container.deck.lessons().lessons, records, settings, it) }
    }

    /** Words get studied between visits, so the counts are worked out again when a screen shows. */
    fun refresh() = scope.launch {
        container.deckReady.first { it }
        val lessons = container.deck.lessons().lessons
        val knownIds = container.deck.knownAmong(lessons.flatMap { it.words }.toSet())
        known.value = lessons.associate { l -> l.id to l.words.count { it in knownIds } }
    }
}

class LessonsViewModel(private val container: AppContainer) : ViewModel() {
    private val library = LessonLibrary(container, viewModelScope)

    val state: StateFlow<LessonsUi?> = library.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        refresh()
    }

    fun refresh() = library.refresh()

    fun setRewards(on: Boolean) = viewModelScope.launch { container.settings.update { it.copy(lessonRewards = on) } }
}

/** The lesson library: lessons picked for the learner, then every lesson of one level. */
@Composable
fun LessonsList(onOpen: (String) -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val vm = appViewModel { LessonsViewModel(it) }
    val ui by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }
    val data = ui ?: return
    val french = frenchUi()
    var shownLevel by rememberSaveable(data.settings.startLevel) { mutableStateOf(lessonLevelFor(data.settings.startLevel).name) }
    val level = Level.valueOf(shownLevel)
    val rewards = data.settings.lessonRewards
    val suggested = data.suggested

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    app.ouilearn.ui.components.LazyScrollCueBox(
        state = listState,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.lessons_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (rewards) item { RewardsSummary(data) }
            if (suggested.isNotEmpty()) {
                item {
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(R.string.lessons_for_you), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        Text(
                            stringResource(R.string.lessons_for_you_help),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(suggested, key = { "for-you-${it.id}" }) { lesson ->
                    LessonCard(lesson, data, french, rewards, highlighted = true, onClick = { onOpen(lesson.id) })
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LessonLevels.forEach { l ->
                        FilterChip(
                            selected = l == level,
                            onClick = { shownLevel = l.name },
                            label = { Text(l.name) },
                        )
                    }
                }
            }
            val atLevel = data.lessons.filter { it.level == level }
            item { LevelHeader(level, atLevel, data.records, rewards) }
            items(atLevel, key = { it.id }) { lesson ->
                LessonCard(lesson, data, french, rewards, highlighted = false, onClick = { onOpen(lesson.id) })
            }
            item {
                TextButton(onClick = { vm.setRewards(!rewards) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (rewards) R.string.lessons_rewards_turn_off else R.string.lessons_rewards_turn_on))
                }
            }
        }
    }
}

@Composable
private fun RewardsSummary(data: LessonsUi) {
    var showRewards by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val stars = data.records.values.sumOf { it.stars }
    val points = data.records.values.sumOf { it.points }
    Card(
        onClick = { showRewards = true },
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.EmojiEvents, contentDescription = null, modifier = Modifier.size(36.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(pluralStringResource(R.plurals.lessons_points, points, points), style = MaterialTheme.typography.titleLarge)
                Text(
                    pluralStringResource(R.plurals.lessons_stars_total, stars, stars) + " · " +
                        stringResource(R.string.lessons_summary, data.records.size, data.lessons.size),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Icon(
                androidx.compose.material.icons.Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
            )
        }
    }
    if (showRewards) {
        app.ouilearn.ui.components.RewardsBreakdownSheet(onDismiss = { showRewards = false })
    }
}

@Composable
private fun LevelHeader(level: Level, lessons: List<Lesson>, records: Map<String, LessonRecord>, rewards: Boolean) {
    val done = lessons.count { it.id in records }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${level.name} · ${levelTitle(level)}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Text(
                if (done == lessons.size && done > 0) stringResource(R.string.lessons_level_complete)
                else stringResource(R.string.lessons_level_progress, done, lessons.size),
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
                pluralStringResource(R.plurals.lessons_stars_total, stars, stars) + " / ${lessons.size * 3}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LessonCard(lesson: Lesson, data: LessonsUi, french: Boolean, rewards: Boolean, highlighted: Boolean, onClick: () -> Unit) {
    val record = data.records[lesson.id]
    val known = data.known[lesson.id] ?: 0
    val atLevel = lesson.level == lessonLevelFor(data.settings.startLevel)
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(lesson.title(french), style = MaterialTheme.typography.titleMedium)
                    Text(
                        lesson.goal(french),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (highlighted) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                when {
                    record != null && rewards -> Stars(record.stars)
                    record != null -> Icon(
                        Icons.Outlined.CheckCircle,
                        contentDescription = stringResource(R.string.lessons_done),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    else -> Text(lesson.level.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            val notes = buildList {
                if (highlighted && atLevel) add(stringResource(R.string.lessons_your_level))
                if (known > 0) add(pluralStringResource(R.plurals.lessons_known_words, known, known, lesson.words.size))
            }
            if (notes.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(notes.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    if (highlighted) {
        Card(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
        ) { content() }
    } else {
        OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) { content() }
    }
}

@Composable
fun Stars(count: Int, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    val label = pluralStringResource(R.plurals.lesson_stars, count, count)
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
