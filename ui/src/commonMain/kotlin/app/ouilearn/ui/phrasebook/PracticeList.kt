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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.PlaceRow
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.practiceLinks
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.practice_listening
import app.ouilearn.ui.res.practice_phrases
import app.ouilearn.ui.res.practice_suggested
import app.ouilearn.ui.search.look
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
    val shown = ui ?: return
    val scroll = rememberScrollState()
    ScrollToTopOnReselect(scroll)
    ScrollCueBox(
        state = scroll,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
        bottomInset = LocalTabBarClearance.current,
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(contentPadding), verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            shown.suggested?.let { Suggested(it, onOpenLink) }
            Group(Res.string.grammar_title, GRAMMAR, onOpen)
            Group(Res.string.practice_listening, LISTENING, onOpen)
            Group(Res.string.practice_phrases, PHRASES, onOpen)
        }
    }
}

@Composable
private fun Suggested(lesson: Lesson, onOpenLink: (AppLink) -> Unit) {
    val french = frenchUi()
    val link = practiceLinks(lesson.practice, emptyList(), french).first()
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = { onOpenLink(link) },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(colors.secondaryContainer, colors.onSecondaryContainer),
        border = panelOutline(),
        modifier = Modifier.fillMaxWidth().semantics { role = Role.Button },
    ) {
        Row(Modifier.padding(Spacing.l), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(Res.string.practice_suggested), style = MaterialTheme.typography.bodyMedium)
                Text(fr(lesson.title(french)), style = MaterialTheme.typography.titleMedium)
                Text(link.label, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.Outlined.PlayCircle, contentDescription = null, modifier = Modifier.size(40.dp))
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
