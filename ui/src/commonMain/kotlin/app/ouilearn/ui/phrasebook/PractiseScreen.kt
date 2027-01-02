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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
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
import app.ouilearn.core.deck.near
import app.ouilearn.data.ActivityProgress
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.Settings
import app.ouilearn.data.SettingsRepository
import app.ouilearn.ui.components.Ask
import app.ouilearn.ui.components.CardTags
import app.ouilearn.ui.components.CentredLine
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndButton
import app.ouilearn.ui.components.EndLinks
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FoldHalves
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.HalfColumn
import app.ouilearn.ui.components.KeyHandler
import app.ouilearn.ui.components.KeyHint
import app.ouilearn.ui.components.LocalCentredColumn
import app.ouilearn.ui.components.LocalFold
import app.ouilearn.ui.components.NewUnderFinger
import app.ouilearn.ui.components.NextKeyHint
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.RoundBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.centredPage
import app.ouilearn.ui.components.pageFoot
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.infoItem
import app.ouilearn.ui.components.isNextKey
import app.ouilearn.ui.components.pastEnd
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.entry.reportItem
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.phrases.title
import app.ouilearn.ui.platform.Speaker
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.action_next
import app.ouilearn.ui.res.key_space
import app.ouilearn.ui.res.practice_situations
import app.ouilearn.ui.res.practise_hint
import app.ouilearn.ui.res.practise_open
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
import app.ouilearn.ui.theme.Spacing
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
    private val first: String? = null,
) : ViewModel() {
    private val _state = MutableStateFlow<Drill?>(null)
    val state: StateFlow<Drill?> = _state.asStateFlow()
    private var pool: Map<Situation, List<Entry>> = emptyMap()

    /** Those of [pool] a next situation comes from. */
    private var suited: Set<Situation> = emptySet()

    /** Those asked since all of [suited] last had their turn. */
    private val asked = mutableSetOf<Situation>()
    private var settings = Settings()

    init {
        viewModelScope.launch {
            deckReady.first { it }
            settings = settingsRepo.current()
            val entries = deck.trainers.situationEntries()
                .filter { settings.showOtherRegion || it.region == Region.All || it.region == settings.region }
            pool = content.situations()
                .associateWith { s -> entries.filter { s.id in it.uses } }
                .filterValues { it.size >= LEAST }
            suited = pool.near(settings.startLevel, LEAST)
            ask(pool.keys.firstOrNull { it.id == first } ?: return@launch next())
        }
    }

    fun next() {
        // A long phrase would go on over the next situation.
        speaker.stop()
        // None comes back before the others have had their turn, nor twice in a row when there is more than one.
        val previous = _state.value?.situation
        if (asked.containsAll(suited)) asked.clear()
        ask((suited - asked - setOfNotNull(previous)).randomOrNull() ?: suited.randomOrNull() ?: return)
    }

    private fun ask(situation: Situation) {
        val entries = pool.getValue(situation)
        asked += situation
        // A register whose only expressions are far from the learner's level would ask for one they can't know.
        val near = settings.startLevel.near
        val registers = entries.filter { it.level in near }.ifEmpty { entries }.map { it.register }.distinct()
        val register = registers.random()
        _state.value = Drill(
            situation = situation,
            register = register,
            // The easiest of each register first, as on the situation's own page.
            answers = entries.sortedWith(compareBy<Entry>({ it.register != register }, { it.registerRank() }, { it.level })),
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

    companion object {
        /** The fewest expressions a situation needs, so that there is a choice of how to say it. */
        const val LEAST = 2
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PractiseScreen(situation: String? = null, onOpenSituation: (String) -> Unit, onBack: () -> Unit) {
    val vm = appViewModel { PractiseViewModel(it.activityProgress, it.content, it.deck, it.deckReady, it.settings, it.speaker, situation) }
    val drill by vm.state.collectAsStateWithLifecycle()
    // Nothing here is lost on leaving, so a swipe to the right goes back; once the answers show, a
    // swipe to the left brings another situation.
    ComeInWith(ready = drill != null)
    PageScaffold(
        modifier = Modifier.sideSwipe(accepts = { it == Swipe.Previous || drill?.revealed == true }) { way ->
            if (way == Swipe.Previous) onBack() else vm.next()
        },
        topBar = {
            val report = drill?.situation?.let { reportItem("Situation", it.title(false), it.id, Res.string.report_title_situation) }
            RoundBar(stringResource(Res.string.practice_situations), onClose = onBack, menu = listOfNotNull(report, infoItem(FeatureInfo.Situations)))
        },
    ) { padding ->
        val d = drill ?: return@PageScaffold StillReading(padding)
        // Space or Enter shows the answers, and again brings another situation.
        KeyHandler { event -> event.isNextKey().also { if (it) { if (d.revealed) vm.next() else vm.reveal() } } }
        NewUnderFinger(d.situation.id, d.revealed)
        // Each situation starts at its top, also when Next is pressed halfway down a long list.
        val cueScroll = rememberSaveable(d.situation.id, saver = ScrollState.Saver) { ScrollState(0) }
        val fold = LocalFold.current
        if (fold != null) {
            FoldHalves(fold, Modifier.padding(padding).consumeWindowInsets(padding), first = { HalfColumn(rememberScrollState()) { SituationAsked(d) } }) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f)) { HalfColumn(cueScroll) { SituationAnswers(d, vm, onOpenSituation) } }
                    if (d.revealed) NextSituation(vm::next, Modifier.widthIn(max = LocalCentredColumn.current))
                }
            }
            return@PageScaffold
        }
        // Next follows a list that fits on the page, and stays in view under one that scrolls.
        Column(Modifier.padding(padding).centredPage()) {
            ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.weight(1f, fill = false).fillMaxWidth(), endsBare = d.revealed) {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(cueScroll).padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = if (d.revealed) 0.dp else 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SituationAsked(d)
                    SituationAnswers(d, vm, onOpenSituation)
                }
            }
            if (d.revealed) NextSituation(vm::next)
        }
    }
}

/** The way to another situation, which is the last thing on the page as in the trainers. */
@Composable
private fun NextSituation(onNext: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.pageFoot().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 20.dp)) {
        EndButton(onNext) {
            Text(stringResource(Res.string.action_next))
            NextKeyHint(Modifier.padding(start = 10.dp))
        }
    }
}

/** What to say, and to whom. */
@Composable
private fun SituationAsked(d: Drill) {
    val prompt = fr(d.situation.prompt(frenchUi()))
    Ask(
        line = fr(d.situation.title(frenchUi())),
        asked = prompt,
        under = {
            CentredLine(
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
                MaterialTheme.typography.bodyLarge,
            )
        },
    ) { style -> Text(prompt, style = style) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SituationAnswers(d: Drill, vm: PractiseViewModel, onOpenSituation: (String) -> Unit) {
    if (!d.revealed) {
        Button(onClick = vm::reveal, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(Res.string.practise_reveal), textAlign = TextAlign.Center)
            KeyHint(stringResource(Res.string.key_space), Modifier.padding(start = 10.dp))
        }
    } else {
        d.answers.forEach { entry ->
            val phrase = entry.term
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                        FrenchText(fr(phrase), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true)
                        CardTags(region = entry.region, register = entry.register)
                    }
                    Text(entry.en.joinToString("; ") { en(it) }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Tip(stringResource(Res.string.action_listen)) {
                    IconButton(onClick = { vm.speak(phrase) }, modifier = Modifier.pastEnd(Spacing.m)) {
                        Icon(
                            Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = stringResource(Res.string.action_listen),
                        )
                    }
                }
            }
        }
        Box(Modifier.padding(top = 4.dp)) { EndLinks(stringResource(Res.string.practise_open) to { onOpenSituation(d.situation.id) }) }
        return
    }
    Text(
        stringResource(Res.string.practise_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}
