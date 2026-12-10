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

package app.ouilearn.ui.phrasebook

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.deck.Alternative
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.deck.Situation
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.MarkedText
import app.ouilearn.ui.components.RegionTag
import app.ouilearn.ui.components.RegisterTag
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.WordSheetHost
import app.ouilearn.ui.components.WordTools
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Formal first, vulgar last, so the list reads like a register ladder. */
val REGISTER_ORDER = listOf(
    Register.Literary, Register.Formal, Register.Neutral, Register.Technical,
    Register.Informal, Register.Slang, Register.Vulgar,
)

fun Entry.registerRank(region: Region = Region.All) = REGISTER_ORDER.indexOf(registerFor(region))

data class SituationUi(
    val situation: Situation,
    val entries: List<Entry>,
    val settings: Settings,
    val lessons: List<Lesson> = emptyList(),
    val queued: Set<String> = emptySet(),
    val untouched: Set<String> = emptySet(),
)

class SituationViewModel(private val container: AppContainer, id: String) : ViewModel() {
    private val _state = MutableStateFlow<SituationUi?>(null)
    val state: StateFlow<SituationUi?> = _state.asStateFlow()
    val words = WordTools(container, viewModelScope) { added -> _state.update { it?.copy(queued = it.queued + added) } }

    /** Puts an expression at the front of the new cards. */
    fun learn(entryId: String) = viewModelScope.launch {
        container.study.prioritise(entryId)
        _state.update { it?.copy(queued = it.queued + entryId) }
    }

    init {
        viewModelScope.launch {
            container.deckReady.first { it }
            val situation = container.deck.situations().firstOrNull { it.id == id } ?: return@launch
            val all = container.deck.situationEntries().filter { id in it.uses }
            val lessons = container.deck.lessons().lessons.filter { id in it.situations }
            container.settings.settings.collect { settings ->
                val entries = all
                    .filter { settings.showOtherRegion || it.region == Region.All || it.region == settings.region }
                    .sortedWith(compareBy<Entry>({ it.registerRank(settings.region) }, { it.level }))
                val touched = container.database.cards().touchedAmong(entries.map { it.id }).toSet()
                _state.update { prev ->
                    SituationUi(
                        situation, entries, settings, lessons,
                        queued = prev?.queued.orEmpty(),
                        untouched = entries.map { it.id }.toSet() - touched,
                    )
                }
            }
        }
    }

    override fun onCleared() {
        container.speaker.stop()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SituationScreen(
    id: String,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onOpenLesson: (String) -> Unit = {},
    onMakeOwn: (String) -> Unit = {},
) {
    val vm = appViewModel(key = id) { SituationViewModel(it, id) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val marks by vm.words.marks.collectAsStateWithLifecycle()
    val sheet by vm.words.sheet.collectAsStateWithLifecycle()
    val french = frenchUi()
    WordSheetHost(vm.words, sheet, onOpenEntry = onOpenEntry, onMakeOwn = onMakeOwn)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ui?.situation?.title(frenchUi()).orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = { InfoButton(FeatureInfo.Situations) },
            )
        },
    ) { padding ->
        val s = ui ?: return@Scaffold
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(s.situation.prompt(frenchUi()), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(s.entries, key = { it.id }) { entry ->
                OutlinedCard(onClick = { onOpenEntry(entry.id) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            // Tags describe the word shown, which may be the learner's regional variant.
                            Text(fr(entry.termFor(s.settings.region)), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                            if (entry.level >= s.settings.startLevel && marks?.underline == true && entry.id in s.untouched) {
                                Tag(entry.level.name, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            RegisterTag(entry.registerFor(s.settings.region))
                            RegionTag(entry.regionFor(s.settings.region))
                        }
                        Text(entry.en.joinToString("; "), style = MaterialTheme.typography.bodyMedium)
                        val more = alternatives(entry, s.settings)
                        if (more.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                more.forEach { alt ->
                                    Text(fr(alt.term), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    alt.register?.takeIf { it != Register.Neutral }?.let { RegisterTag(it) }
                                    RegionTag(alt.region)
                                }
                            }
                        }
                        entry.examples.firstOrNull()?.let {
                            MarkedText(
                                fr("« ${it.fr} »"),
                                marks,
                                MaterialTheme.typography.bodySmall,
                                onWord = vm.words::open,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        when {
                            entry.id in s.queued -> Text(
                                stringResource(R.string.word_status_queued),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            entry.id in s.untouched -> TextButton(
                                onClick = { vm.learn(entry.id) },
                                contentPadding = PaddingValues(horizontal = 0.dp),
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.word_add))
                            }
                        }
                    }
                }
            }
            if (s.lessons.isNotEmpty()) {
                item {
                    RelatedLinks(
                        stringResource(R.string.links_lessons),
                        s.lessons.map { AppLink(LinkKind.Lesson, it.id, it.title(french)) },
                        { onOpenLesson(it.id) },
                        Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

fun alternatives(entry: Entry, settings: Settings): List<Alternative> =
    (entry.variants + entry.synonyms)
        .filter { settings.showOtherRegion || it.region == Region.All || it.region == settings.region }
        .filter { it.term != entry.termFor(settings.region) }
        .sortedBy { REGISTER_ORDER.indexOf(it.register ?: Register.Neutral) }
