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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.ListBesidePage
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ScrollToTopOnReselect
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.folder_collapsed
import app.ouilearn.ui.res.folder_expanded
import app.ouilearn.ui.res.phrasebook_expression_count
import app.ouilearn.ui.res.phrasebook_folder_count
import app.ouilearn.ui.res.phrasebook_intro
import app.ouilearn.ui.res.phrasebook_other
import app.ouilearn.ui.res.practice_situations
import app.ouilearn.ui.res.practice_situations_line
import app.ouilearn.ui.res.sayit_tab_situations
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The situations in their folders, and how many expressions the learner sees for each. */
data class Phrasebook(val situations: List<Situation>, val groups: List<SituationGroup>, val counts: Map<String, Int>)

class SituationsViewModel(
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

/**
 * Every situation, in folders, with what is open beside them on a wide window ([pane]). [onShow] is
 * told of one picked to show there, not of the first, which opens by itself.
 */
@Composable
fun SituationsScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onShow: (String) -> Unit,
    onPractise: () -> Unit,
    pane: @Composable (String) -> Unit,
) {
    val vm = appViewModel { SituationsViewModel(it.content, it.deck, it.deckReady, it.settings) }
    val book by vm.state.collectAsStateWithLifecycle()
    // Open folders, kept as one string so it survives rotation and process death. Null until one is pressed.
    var openIds by rememberSaveable { mutableStateOf<String?>(null) }
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    PageScaffold(
        topBar = {
            BackBar(stringResource(Res.string.sayit_tab_situations), onBack) { InfoButton(FeatureInfo.Situations) }
        },
    ) { padding ->
        val b = book ?: return@PageScaffold
        Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
            // The first situation opens beside the list, so that half of the window is never empty.
            val first = b.groups.firstNotNullOfOrNull { g -> b.situations.firstOrNull { it.group == g.id } }
            ListBesidePage(shown ?: first?.id, pane) { beside ->
                val folders = openIds?.split(',')?.toSet() ?: setOfNotNull(first?.group.takeIf { beside })
                Situations(
                    b,
                    folders = folders,
                    onToggle = { id -> openIds = (if (id in folders) folders - id else folders + id).joinToString(",") },
                    shown = (shown ?: first?.id).takeIf { beside },
                    onOpen = {
                        if (beside) {
                            shown = it
                            onShow(it)
                        } else {
                            onOpen(it)
                        }
                    },
                    onPractise = onPractise,
                )
            }
        }
    }
}

@Composable
private fun Situations(
    b: Phrasebook,
    folders: Set<String>,
    onToggle: (String) -> Unit,
    shown: String?,
    onOpen: (String) -> Unit,
    onPractise: () -> Unit,
) {
    val french = frenchUi()
    val otherTitle = stringResource(Res.string.phrasebook_other)
    val listState = rememberLazyListState()
    ScrollToTopOnReselect(listState)
    LazyScrollCueBox(
        state = listState,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize(),
        bottomInset = LocalTabBarClearance.current,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = tabPageBottom(16.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Shortcut(
                    icon = Icons.Outlined.QuestionAnswer,
                    title = stringResource(Res.string.practice_situations),
                    body = stringResource(Res.string.practice_situations_line),
                    onClick = onPractise,
                    modifier = Modifier.fillMaxWidth(),
                )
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
            val all = b.groups.map { g -> g.id to g.title(french) } +
                listOfNotNull(if (b.situations.any { it.group !in known }) OTHER to otherTitle else null)
            all.forEach { (id, title) ->
                val inFolder = b.situations.filter { if (id == OTHER) it.group !in known else it.group == id }
                val isOpen = id in folders
                item(key = "folder-$id") {
                    FolderHeader(title, inFolder.size, isOpen) { onToggle(id) }
                }
                if (isOpen) {
                    items(inFolder, key = { it.id }) { s ->
                        Panel(onClick = { onOpen(s.id) }, modifier = Modifier.fillMaxWidth(), open = s.id == shown) {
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
    icon: ImageVector,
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
