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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Situation
import app.ouilearn.core.deck.SituationGroup
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.SettingsRepository
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.ConnectedChoice
import app.ouilearn.ui.components.ConnectedChoices
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.sideStep
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.lessons.LessonsList
import app.ouilearn.ui.reading.ReadingList
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.folder_collapsed
import app.ouilearn.ui.res.folder_expanded
import app.ouilearn.ui.res.mistakes_short
import app.ouilearn.ui.res.mistakes_title
import app.ouilearn.ui.res.nav_phrasebook
import app.ouilearn.ui.res.phrasebook_expression_count
import app.ouilearn.ui.res.phrasebook_folder_count
import app.ouilearn.ui.res.phrasebook_intro
import app.ouilearn.ui.res.phrasebook_other
import app.ouilearn.ui.res.phrasebook_practise
import app.ouilearn.ui.res.phrasebook_practise_short
import app.ouilearn.ui.res.sayit_tab_lessons
import app.ouilearn.ui.res.sayit_tab_reading
import app.ouilearn.ui.res.sayit_tab_situations
import app.ouilearn.ui.theme.LocalAnimationSpeed
import app.ouilearn.ui.theme.LocalAnimations
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

data class Phrasebook(val situations: List<Situation>, val groups: List<SituationGroup>, val counts: Map<String, Int>)

class PhrasebookViewModel(
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<Phrasebook?>(null)
    val state: StateFlow<Phrasebook?> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            deckReady.first { it }
            val entries = deck.trainers.situationEntries()
            val list = content.situationList()
            settingsRepo.settings.map { it.region to it.showOtherRegion }.distinctUntilChanged().collect { (region, showOther) ->
                val visible = entries.filter { showOther || it.region == Region.All || it.region == region }
                _state.value = Phrasebook(
                    list.situations,
                    list.groups,
                    visible.flatMap { it.uses }.groupingBy { it }.eachCount(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhrasebookScreen(
    onOpen: (String) -> Unit,
    onPractise: () -> Unit,
    onMistakes: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenReading: (String) -> Unit = {},
    tab: Int = 0,
    onTab: (Int) -> Unit = {},
) {
    val vm = appViewModel { PhrasebookViewModel(it.content, it.deck, it.deckReady, it.settings) }
    val book by vm.state.collectAsStateWithLifecycle()
    // Open folders, kept as one string so it survives rotation and process death.
    var openIds by rememberSaveable { mutableStateOf("") }
    val open = openIds.split(',').filter { it.isNotEmpty() }.toSet()
    val stateHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()

    PageScaffold(
        modifier = Modifier
            // Swipes move between these three first (including on the header/tab bar); past either end they change the main tab.
            .sideSwipe(accepts = { (if (it == Swipe.Next) tab + 1 else tab - 1) in LearnSection.entries.indices }) {
                onTab(tab + if (it == Swipe.Next) 1 else -1)
            },
        topBar = {
            Column {
                ScreenBar(
                    stringResource(Res.string.nav_phrasebook),
                    actions = {
                        app.ouilearn.ui.components.RewardsButton()
                        InfoButton(LearnSection.entries[tab].info)
                    },
                ) { barActions ->
                    TopAppBar(
                        title = { BarTitle(stringResource(Res.string.nav_phrasebook)) },
                        actions = barActions,
                    )
                }
                LearnSections(tab, onTab)
            }
        },
    ) { padding ->
        val animate = LocalAnimations.current
        val speed = LocalAnimationSpeed.current
        AnimatedContent(
            targetState = tab,
            transitionSpec = {
                if (animate) sideStep(targetState > initialState, speed) else EnterTransition.None togetherWith ExitTransition.None
            },
            label = "learn tab",
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) { shown ->
            // Each list keeps its place, its level and its open folders while another one is shown.
            stateHolder.SaveableStateProvider("learn-$shown") {
            when (LearnSection.entries[shown]) {
                LearnSection.Reading -> ReadingList(onOpen = onOpenReading, contentPadding = listPadding(), modifier = Modifier.fillMaxSize())
                LearnSection.Lessons -> LessonsList(onOpen = onOpenLesson, contentPadding = listPadding(), modifier = Modifier.fillMaxSize())
                LearnSection.Situations -> book?.let { b ->
                    Situations(
                        b,
                        open = open,
                        onToggle = { id -> openIds = (if (id in open) open - id else open + id).joinToString(",") },
                        onOpen = onOpen,
                        onPractise = onPractise,
                        onMistakes = onMistakes,
                    )
                }
            }
            }
        }
    }
}

/** The Learn tab's own sections, in the order they are shown. [PhrasebookScreen]'s `tab` is the ordinal. */
enum class LearnSection(val label: StringResource, val icon: ImageVector, val info: FeatureInfo) {
    Reading(Res.string.sayit_tab_reading, Icons.Outlined.AutoStories, FeatureInfo.Reading),
    Lessons(Res.string.sayit_tab_lessons, Icons.Outlined.School, FeatureInfo.Lessons),
    Situations(Res.string.sayit_tab_situations, Icons.Outlined.ChatBubbleOutline, FeatureInfo.Situations),
}

/** Learn's sections as a connected button group, read out as tabs. */
@Composable
private fun LearnSections(tab: Int, onTab: (Int) -> Unit) {
    ConnectedChoices(
        choices = LearnSection.entries.map { ConnectedChoice(stringResource(it.label), it.icon) },
        selected = tab,
        onSelect = onTab,
        padding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
    )
}

/** The Learn lists' padding, running on under the floating tabs on a phone. */
@Composable
private fun listPadding() = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = app.ouilearn.ui.components.tabPageBottom(16.dp))

@Composable
private fun Situations(
    b: Phrasebook,
    open: Set<String>,
    onToggle: (String) -> Unit,
    onOpen: (String) -> Unit,
    onPractise: () -> Unit,
    onMistakes: () -> Unit,
) {
    val french = frenchUi()
    val otherTitle = stringResource(Res.string.phrasebook_other)
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    app.ouilearn.ui.components.ScrollToTopOnReselect(listState)
    app.ouilearn.ui.components.LazyScrollCueBox(
        state = listState,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize(),
        bottomInset = app.ouilearn.ui.components.LocalTabBarClearance.current,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = listPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Shortcut(
                        icon = Icons.Outlined.ErrorOutline,
                        title = stringResource(Res.string.mistakes_title),
                        body = stringResource(Res.string.mistakes_short),
                        onClick = onMistakes,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Shortcut(
                        icon = Icons.Outlined.Quiz,
                        title = stringResource(Res.string.phrasebook_practise),
                        body = stringResource(Res.string.phrasebook_practise_short),
                        onClick = onPractise,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            item {
                Text(
                    stringResource(Res.string.phrasebook_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            // Situations are grouped into folders; any without a known folder go in a last one.
            val known = b.groups.map { it.id }.toSet()
            val folders = b.groups.map { g -> g.id to g.title(french) } +
                listOfNotNull(if (b.situations.any { it.group !in known }) OTHER to otherTitle else null)
            folders.forEach { (id, title) ->
                val inFolder = b.situations.filter { if (id == OTHER) it.group !in known else it.group == id }
                val isOpen = id in open
                item(key = "folder-$id") {
                    FolderHeader(title, inFolder.size, isOpen) { onToggle(id) }
                }
                if (isOpen) {
                    items(inFolder, key = { it.id }) { s ->
                        Panel(onClick = { onOpen(s.id) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Row {
                                    Text(fr(s.title(french)), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    Spacer(Modifier.width(12.dp))
                                    val count = b.counts[s.id] ?: 0
                                    val spoken = pluralStringResource(Res.plurals.phrasebook_expression_count, count, count)
                                    Text(
                                        "$count",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.semantics { contentDescription = spoken },
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(fr(s.prompt(french)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val OTHER = "other"

@Composable
private fun FolderHeader(title: String, count: Int, open: Boolean, onToggle: () -> Unit) {
    val state = stringResource(if (open) Res.string.folder_expanded else Res.string.folder_collapsed)
    Surface(
        onClick = onToggle,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = panelOutline(),
        modifier = Modifier.fillMaxWidth().semantics { stateDescription = state },
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (open) Icons.Outlined.FolderOpen else Icons.Outlined.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            // The count goes under the title, so a long title has the row's width at large text sizes.
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    pluralStringResource(Res.plurals.phrasebook_folder_count, count, count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun Shortcut(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Panel(onClick = onClick, modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
