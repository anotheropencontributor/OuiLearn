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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.deck.Situation
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.KeyHint
import app.ouilearn.ui.components.NextKeyHint
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RegionTag
import app.ouilearn.ui.components.RegisterTag
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.centredPage
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.isNextKey
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.key_space
import app.ouilearn.ui.res.phrasebook_practise
import app.ouilearn.ui.res.practise_hint
import app.ouilearn.ui.res.practise_next
import app.ouilearn.ui.res.practise_question
import app.ouilearn.ui.res.practise_register_formal
import app.ouilearn.ui.res.practise_register_informal
import app.ouilearn.ui.res.practise_register_literary
import app.ouilearn.ui.res.practise_register_neutral
import app.ouilearn.ui.res.practise_register_slang
import app.ouilearn.ui.res.practise_register_technical
import app.ouilearn.ui.res.practise_register_vulgar
import app.ouilearn.ui.res.practise_reveal
import app.ouilearn.ui.res.report_title_situation
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

data class Drill(
    val situation: Situation,
    val register: Register,
    val answers: List<Entry>,
    val revealed: Boolean,
    val settings: Settings,
)

class PractiseViewModel(
    private val activityProgress: ActivityProgress,
    private val content: ContentRepository,
    private val deck: DeckRepository,
    private val deckReady: StateFlow<Boolean>,
    private val settingsRepo: SettingsRepository,
    private val speaker: Speaker,
) : ViewModel() {
    private val _state = MutableStateFlow<Drill?>(null)
    val state: StateFlow<Drill?> = _state.asStateFlow()
    private var pool: Map<Situation, List<Entry>> = emptyMap()
    private var settings = Settings()

    init {
        viewModelScope.launch {
            deckReady.first { it }
            settings = settingsRepo.current()
            val entries = deck.trainers.situationEntries()
                .filter { settings.showOtherRegion || it.region == Region.All || it.region == settings.region }
            pool = content.situations()
                .associateWith { s -> entries.filter { s.id in it.uses } }
                .filterValues { it.size >= 2 }
            next()
        }
    }

    fun next() {
        // A different situation each time, when there is more than one.
        val previous = _state.value?.situation
        val (situation, entries) = pool.entries.filter { it.key != previous }.randomOrNull() ?: pool.entries.randomOrNull() ?: return
        val region = settings.region
        val registers = entries.map { it.registerFor(region) }.distinct()
        val register = registers.random()
        _state.value = Drill(
            situation = situation,
            register = register,
            answers = entries.sortedWith(compareBy<Entry>({ it.registerFor(region) != register }, { it.registerRank(region) })),
            revealed = false,
            settings = settings,
        )
    }

    fun reveal() {
        val wasRevealed = _state.value?.revealed == true
        _state.update { it?.copy(revealed = true) }
        if (!wasRevealed) activityProgress.recordSituationDrill()
    }

    fun speak(text: String) {
        speaker.speak(text, settings)
    }

    override fun onCleared() {
        speaker.stop()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PractiseScreen(onBack: () -> Unit) {
    val vm = appViewModel { PractiseViewModel(it.activityProgress, it.content, it.deck, it.deckReady, it.settings, it.speaker) }
    val drill by vm.state.collectAsStateWithLifecycle()
    // Nothing here is lost on leaving, so a swipe to the right goes back; once the answers show, a
    // swipe to the left brings another situation.
    PageScaffold(
        modifier = Modifier.sideSwipe(accepts = { it == Swipe.Previous || drill?.revealed == true }) { way ->
            if (way == Swipe.Previous) onBack() else vm.next()
        },
        topBar = {
            ScreenBar(
                stringResource(Res.string.phrasebook_practise),
                actions = {
                    drill?.situation?.let { ReportButton("Situation", it.title(false), it.id, Res.string.report_title_situation) }
                },
                onBack = onBack,
            ) { barActions ->
                TopAppBar(
                    title = { BarTitle(stringResource(Res.string.phrasebook_practise)) },
                    navigationIcon = {
                        Tip(stringResource(Res.string.action_back)) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                            }
                        }
                    },
                    actions = barActions,
                )
            }
        },
    ) { padding ->
        val d = drill ?: return@PageScaffold
        // Space or Enter shows the answers, and again brings another situation.
        KeyHandler { event -> event.isNextKey().also { if (it) { if (d.revealed) vm.next() else vm.reveal() } } }
        val cueScroll = rememberScrollState()
        ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).centredPage()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(cueScroll).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(fr(d.situation.title(frenchUi())), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(fr(d.situation.prompt(frenchUi())), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(
                        Res.string.practise_question,
                        stringResource(
                            when (d.register) {
                                Register.Formal -> Res.string.practise_register_formal
                                Register.Neutral -> Res.string.practise_register_neutral
                                Register.Informal -> Res.string.practise_register_informal
                                Register.Slang -> Res.string.practise_register_slang
                                Register.Vulgar -> Res.string.practise_register_vulgar
                                Register.Literary -> Res.string.practise_register_literary
                                Register.Technical -> Res.string.practise_register_technical
                            },
                        ),
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!d.revealed) {
                    Button(onClick = vm::reveal, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(Res.string.practise_reveal))
                        KeyHint(stringResource(Res.string.key_space), Modifier.padding(start = 10.dp))
                    }
                } else {
                    d.answers.forEach { entry ->
                        val phrase = entry.termFor(d.settings.region)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FrenchText(fr(phrase), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true)
                                    RegisterTag(entry.registerFor(d.settings.region))
                                    RegionTag(entry.regionFor(d.settings.region))
                                }
                                Text(entry.en.joinToString("; ") { en(it) }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Tip(stringResource(Res.string.action_listen)) {
                                IconButton(onClick = { vm.speak(phrase) }) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.VolumeUp,
                                        contentDescription = stringResource(Res.string.action_listen),
                                    )
                                }
                            }
                        }
                    }
                    FilledTonalButton(onClick = vm::next, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(Res.string.practise_next))
                        NextKeyHint(Modifier.padding(start = 10.dp))
                    }
                }
                Text(
                    stringResource(Res.string.practise_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Start,
                )
            }
        }
    }
}
