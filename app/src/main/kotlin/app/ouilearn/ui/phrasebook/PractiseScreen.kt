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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.Region
import app.ouilearn.core.deck.Register
import app.ouilearn.core.deck.Situation
import app.ouilearn.data.Settings
import app.ouilearn.ui.components.RegionTag
import app.ouilearn.ui.components.RegisterTag
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.registerLabel
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class Drill(
    val situation: Situation,
    val register: Register,
    val answers: List<Entry>,
    val revealed: Boolean,
    val settings: Settings,
)

class PractiseViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<Drill?>(null)
    val state: StateFlow<Drill?> = _state.asStateFlow()
    private var pool: Map<Situation, List<Entry>> = emptyMap()
    private var settings = Settings()

    init {
        viewModelScope.launch {
            container.deckReady.first { it }
            settings = container.settings.current()
            val entries = container.deck.situationEntries()
                .filter { settings.showOtherRegion || it.region == Region.All || it.region == settings.region }
            pool = container.deck.situations()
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
        if (!wasRevealed) container.activityProgress.recordSituationDrill()
    }

    fun speak(text: String) {
        container.speaker.speak(text, settings)
    }

    override fun onCleared() {
        container.speaker.stop()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PractiseScreen(onBack: () -> Unit) {
    val vm = appViewModel { PractiseViewModel(it) }
    val drill by vm.state.collectAsStateWithLifecycle()
    // Nothing here is lost on leaving, so a swipe to the right goes back; once the answers show, a
    // swipe to the left brings another situation.
    Scaffold(
        modifier = Modifier.sideSwipe(accepts = { it == Swipe.Previous || drill?.revealed == true }) { way ->
            if (way == Swipe.Previous) onBack() else vm.next()
        },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.phrasebook_practise)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        val d = drill ?: return@Scaffold
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(d.situation.title(frenchUi()), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(d.situation.prompt(frenchUi()), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(
                    R.string.practise_question,
                    stringResource(
                        when (d.register) {
                            Register.Formal -> R.string.practise_register_formal
                            Register.Neutral -> R.string.practise_register_neutral
                            Register.Informal -> R.string.practise_register_informal
                            Register.Slang -> R.string.practise_register_slang
                            Register.Vulgar -> R.string.practise_register_vulgar
                            Register.Literary -> R.string.practise_register_literary
                            Register.Technical -> R.string.practise_register_technical
                        },
                    ),
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!d.revealed) {
                Button(onClick = vm::reveal, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.practise_reveal))
                }
            } else {
                d.answers.forEach { entry ->
                    val phrase = entry.termFor(d.settings.region)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(fr(phrase), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
                                RegisterTag(entry.registerFor(d.settings.region))
                                RegionTag(entry.regionFor(d.settings.region))
                            }
                            Text(entry.en.joinToString("; "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { vm.speak(phrase) }) {
                            Icon(
                                Icons.AutoMirrored.Outlined.VolumeUp,
                                contentDescription = stringResource(R.string.action_listen),
                            )
                        }
                    }
                }
                FilledTonalButton(onClick = vm::next, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.practise_next))
                }
            }
            Text(
                stringResource(R.string.practise_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start,
            )
        }
    }
}
