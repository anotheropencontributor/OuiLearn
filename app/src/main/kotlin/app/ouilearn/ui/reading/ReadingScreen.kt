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

package app.ouilearn.ui.reading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.MarkedText
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.WordSheetHost
import app.ouilearn.ui.components.WordTools
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.theme.LocalCardFont
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReadingListUi(val texts: List<ReadingText> = emptyList(), val level: Level = Level.A1)

class ReadingListViewModel(container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(ReadingListUi())
    val state: StateFlow<ReadingListUi> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val texts = container.deck.reading().texts
            container.settings.settings.map { it.startLevel }.distinctUntilChanged().collect { level ->
                _state.value = ReadingListUi(texts, level)
            }
        }
    }
}

/** The Reading tab: stories and poems by level, the learner's own level first. */
@Composable
fun ReadingList(onOpen: (String) -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val vm = appViewModel { ReadingListViewModel(it) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val targetLevel = if (ui.level == Level.C2) Level.C1 else ui.level
    val levels = ui.texts.map { it.level }.distinct().sortedBy { if (it == targetLevel) -1 else it.ordinal }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    app.ouilearn.ui.components.LazyScrollCueBox(
        state = listState,
        fadeColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(
                    stringResource(R.string.reading_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            levels.forEach { level ->
                item(key = "level-$level") {
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${level.name} · ${levelTitle(level)}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        if (level == ui.level || (ui.level == Level.C2 && level == Level.C1)) {
                            val colors = MaterialTheme.colorScheme
                            Tag(stringResource(R.string.lessons_your_level), colors.primaryContainer, colors.onPrimaryContainer)
                        }
                    }
                }
                items(ui.texts.filter { it.level == level }, key = { it.id }) { text ->
                    ReadingCard(text) { onOpen(text.id) }
                }
            }
        }
    }
}

@Composable
private fun ReadingCard(text: ReadingText, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(fr(text.title), style = MaterialTheme.typography.titleMedium.copy(fontFamily = LocalCardFont.current))
            Text(text.titleEn, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                stringResource(
                    if (text.kind == ReadingKind.Retold) R.string.reading_card_retold else R.string.reading_card_original,
                    text.author,
                    text.year,
                    text.minutes,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

data class ReadingUi(
    val text: ReadingText? = null,
    val lessons: List<Lesson> = emptyList(),
    val topics: List<Topic> = emptyList(),
)

class ReadingViewModel(private val container: AppContainer, id: String) : ViewModel() {
    private val _state = MutableStateFlow(ReadingUi())
    val state: StateFlow<ReadingUi> = _state.asStateFlow()
    val words = WordTools(container, viewModelScope)

    init {
        viewModelScope.launch {
            val text = container.deck.reading().texts.firstOrNull { it.id == id } ?: return@launch
            words.setGlossary(text.glossary)
            val lessons = container.deck.lessons().lessons.filter { it.id in text.lessons }
            _state.update { it.copy(text = text, lessons = lessons) }
            container.deckReady.first { it }
            val topics = container.deck.topics().filter { it.id in text.topics }
            _state.update { it.copy(topics = topics) }
        }
    }

    fun speak(text: String) = words.speak(text)

    override fun onCleared() {
        container.speaker.stop()
    }
}

@Composable
fun ReadingScreen(
    id: String,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onMakeOwn: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
) {
    val container = app.ouilearn.ui.components.appContainer()
    androidx.compose.runtime.LaunchedEffect(id) { container.activityProgress.recordReading(id) }
    val vm = appViewModel(key = "reading-$id") { ReadingViewModel(it, id) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val marks by vm.words.marks.collectAsStateWithLifecycle()
    val sheet by vm.words.sheet.collectAsStateWithLifecycle()
    val speaking by container.speaker.speaking.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(settings?.keepScreenOn) {
        view.keepScreenOn = settings?.keepScreenOn == true
        onDispose { view.keepScreenOn = false }
    }
    var english by rememberSaveable { mutableStateOf(false) }
    val french = frenchUi()

    WordSheetHost(vm.words, sheet, onOpenEntry = onOpenEntry, onMakeOwn = onMakeOwn)
    Scaffold(
        topBar = {
            BackBar("", onBack) {
                IconToggleButton(checked = english, onCheckedChange = { english = it }) {
                    Icon(Icons.Outlined.Translate, contentDescription = stringResource(R.string.reading_show_english))
                }
                InfoButton(FeatureInfo.Reading)
            }
        },
    ) { padding ->
        val text = ui.text ?: return@Scaffold
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "${text.level.name} · ${levelTitle(text.level)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        fr(text.title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current),
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(text.titleEn, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (text.kind == ReadingKind.Retold) {
                            stringResource(R.string.reading_byline_retold, text.author, text.year)
                        } else {
                            stringResource(R.string.reading_byline_original, text.author, text.work, text.year)
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            text.note?.let { note ->
                item {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large) {
                        Text(fr(note), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(16.dp))
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.reading_tap_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(text.paragraphs) { p ->
                val playing = speaking == app.ouilearn.speech.Speaker.speakable(p.fr)
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MarkedText(
                            fr(p.fr),
                            marks,
                            MaterialTheme.typography.bodyLarge.copy(fontFamily = LocalCardFont.current, lineHeight = 28.sp),
                            onWord = vm.words::open,
                        )
                        if (english) {
                            Text(p.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = { vm.speak(p.fr) }) {
                        if (playing) {
                            Icon(
                                Icons.Outlined.Stop,
                                contentDescription = stringResource(R.string.action_stop_audio),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(R.string.action_listen))
                        }
                    }
                }
            }
            if (text.glossary.isNotEmpty()) {
                item {
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.reading_glossary), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        text.glossary.forEach { g ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(fr(g.term), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalCardFont.current), modifier = Modifier.weight(0.4f))
                                Text(g.en, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.6f))
                            }
                        }
                    }
                }
            }
            val links = ui.lessons.map { AppLink(LinkKind.Lesson, it.id, it.title(french)) } +
                ui.topics.map { AppLink(LinkKind.Topic, it.id, it.title(french)) }
            if (links.isNotEmpty()) {
                item { RelatedLinks(stringResource(R.string.links_go_further), links, onOpenLink, Modifier.padding(top = 8.dp)) }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider()
                    Text(
                        if (text.kind == ReadingKind.Retold) {
                            stringResource(R.string.reading_source_retold, text.author, text.work, text.year)
                        } else if (text.law) {
                            stringResource(R.string.reading_source_law, text.author, text.work, text.year)
                        } else {
                            stringResource(R.string.reading_source_original, text.author, text.work, text.year)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    text.edition?.let { edition ->
                        Text(
                            stringResource(R.string.reading_edition, edition),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
