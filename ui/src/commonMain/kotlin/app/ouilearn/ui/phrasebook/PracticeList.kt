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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.NextStep
import app.ouilearn.core.search.SearchPlace
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.LessonProgress
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.FlowColumns
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PanelButtons
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.PlaceRow
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TILE_GAP
import app.ouilearn.ui.components.Tile
import app.ouilearn.ui.components.TileInColumn
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.largeText
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.practiceLinks
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.readWhole
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.practice_listening
import app.ouilearn.ui.res.practice_phrases
import app.ouilearn.ui.res.practice_suggested
import app.ouilearn.ui.res.trainer_start
import app.ouilearn.ui.search.look
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** [suggested] is the finished lesson whose practice Learn suggests, if there is one. */
data class PracticeUi(val suggested: Lesson?)

class PracticeViewModel(content: ContentRepository, lessonProgress: LessonProgress) : ViewModel() {
    val state: StateFlow<PracticeUi?> = combine(lessonProgress.records, lessonProgress.marks) { records, marks ->
        PracticeUi(NextStep.practice(content.lessons().lessons, lessonProgress.finished(records, marks)))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

private val GRAMMAR = listOf(SearchPlace.Gender, SearchPlace.Conjugation, SearchPlace.Mistakes)
private val LISTENING = listOf(SearchPlace.Listening)
private val PHRASES = listOf(SearchPlace.Expressions, SearchPlace.Constructions, SearchPlace.LinkingWords, SearchPlace.SituationDrill)

/** Everything to practise with, under practice for a lesson the learner has finished. */
@Composable
fun PracticeList(onOpen: (Any) -> Unit, onOpenLink: (AppLink) -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val vm = appViewModel { PracticeViewModel(it.content, it.lessonProgress) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val shown = ui ?: return Box(modifier) { StillReading(contentPadding) }
    val scroll = rememberScrollState()
    ScrollToTopOnReselect(scroll)
    ScrollCueBox(
        state = scroll,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
        bottomInset = LocalTabBarClearance.current,
    ) {
        BoxWithConstraints {
            val tiles = LocalWideLayout.current && !largeText() && maxWidth >= TILES_FROM
            // What the window leaves two rows of tiles, under the suggestion and their headings.
            val tall = ((maxHeight - AROUND_THE_TILES) / 2).coerceIn(LOWEST_TILE, HIGHEST_TILE)
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(contentPadding), verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
                shown.suggested?.let { Suggested(it, onOpenLink) }
                if (tiles) {
                    Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                        TileGroup(Res.string.grammar_title, GRAMMAR, tall, onOpen, Modifier.weight(1f))
                        TileGroup(Res.string.practice_listening, LISTENING, tall, onOpen, Modifier.width((this@BoxWithConstraints.maxWidth - Spacing.l * 2 - TILE_GAP * 3) / 4))
                    }
                    TileGroup(Res.string.practice_phrases, PHRASES, tall, onOpen)
                } else {
                    // Side by side only where they would not all be in sight, or they leave the lower half empty.
                    val most = if (this@BoxWithConstraints.maxHeight >= ONE_COLUMN_FROM) 1 else 2
                    FlowColumns(minWidth = GROUP_WIDTH, most = most, gap = Spacing.xxl, spacing = Spacing.xl) {
                        part { Group(Res.string.grammar_title, GRAMMAR, onOpen) }
                        part { Group(Res.string.practice_listening, LISTENING, onOpen) }
                        part { Group(Res.string.practice_phrases, PHRASES, onOpen) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Suggested(lesson: Lesson, onOpenLink: (AppLink) -> Unit) {
    val french = frenchUi()
    val link = practiceLinks(lesson.practice).first()
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.primaryContainer, contentColor = colors.onPrimaryContainer, shape = MaterialTheme.shapes.large, border = panelOutline()) {
        Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.practice_suggested), style = MaterialTheme.typography.labelLarge)
            Text(
                fr(lesson.title(french)),
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current),
                modifier = Modifier.semantics { heading() },
            )
            Text(link.label, style = MaterialTheme.typography.bodyMedium)
            PanelButtons(Modifier.padding(top = Spacing.s)) {
                Button(onClick = { onOpenLink(link) }, shapes = pressShapes(), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.trainer_start)) }
            }
        }
    }
}

@Composable
private fun Group(title: StringResource, places: List<SearchPlace>, onOpen: (Any) -> Unit) {
    Column {
        GroupHeading(stringResource(title), Modifier.padding(bottom = Spacing.xs))
        Column(Modifier.bleed(PLACE_INSET)) {
            places.forEachIndexed { i, place ->
                if (i > 0) PlaceDivider()
                val look = place.look
                PlaceRow(look.icon, stringResource(look.title), look.line?.let { stringResource(it) }, { onOpen(look.opens) })
            }
        }
    }
}

/** The narrowest a group of rows gets beside another. */
private val GROUP_WIDTH = 340.dp

/** From this height the groups fill the page one under the other. */
private val ONE_COLUMN_FROM = 800.dp

/** From this width everything to practise with is a tile, four to a row. */
private val TILES_FROM = 1100.dp
private val LOWEST_TILE = 112.dp
private val HIGHEST_TILE = 220.dp
private val AROUND_THE_TILES = 250.dp

/** [places] as tiles side by side, each [height] tall. */
@Composable
private fun TileGroup(title: StringResource, places: List<SearchPlace>, height: Dp, onOpen: (Any) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.readWhole()) {
        GroupHeading(stringResource(title), Modifier.padding(bottom = Spacing.m))
        Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            places.forEach { place ->
                val look = place.look
                TileInColumn(Tile(look.icon, stringResource(look.title), look.line?.let { stringResource(it) }) { onOpen(look.opens) }, Modifier.weight(1f).height(height), lines = 2)
            }
        }
    }
}
