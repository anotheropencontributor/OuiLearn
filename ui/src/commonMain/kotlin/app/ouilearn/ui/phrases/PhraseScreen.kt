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

package app.ouilearn.ui.phrases

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.PhraseFamily
import app.ouilearn.core.phrases.PhraseItem
import app.ouilearn.core.phrases.PhraseKind
import app.ouilearn.data.ActivityKind
import app.ouilearn.data.PhraseSetup
import app.ouilearn.data.Settings
import app.ouilearn.data.Trainer
import app.ouilearn.ui.components.AddButton
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndRound
import app.ouilearn.ui.components.EndSound
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.KeepRound
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.QuietAfterwards
import app.ouilearn.ui.components.ReviewItem
import app.ouilearn.ui.components.ReviewList
import app.ouilearn.ui.components.RoundBar
import app.ouilearn.ui.components.RoundOverview
import app.ouilearn.ui.components.RoundPlace
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TrainerColumn
import app.ouilearn.ui.components.TrainerSteps
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.infoItem
import app.ouilearn.ui.components.keepResult
import app.ouilearn.ui.components.missedHeading
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.rewardsItem
import app.ouilearn.ui.components.setupItem
import app.ouilearn.ui.entry.reportItem
import app.ouilearn.ui.feedback.CardProblem
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.conj_change_setup
import app.ouilearn.ui.res.phrase_card_constructions
import app.ouilearn.ui.res.phrase_card_expressions
import app.ouilearn.ui.res.phrase_card_linking
import app.ouilearn.ui.res.phrase_constructions_title
import app.ouilearn.ui.res.phrase_expressions_title
import app.ouilearn.ui.res.phrase_linking_title
import app.ouilearn.ui.res.phrase_study_all
import app.ouilearn.ui.res.report_title_question
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * One of the three phrase trainers: a first page with a round to start and a phrase worth keeping,
 * every choice behind **Change**, then rounds of questions, each ending with the score and the
 * phrases missed.
 */
@Composable
fun PhraseScreen(
    kind: PhraseKind,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit = {},
    onOpenGrammar: (String) -> Unit = {},
    focus: Set<String> = emptySet(),
    family: PhraseFamily? = null,
) {
    val container = appContainer()
    // Outlives the page's view model when Android closes the app meanwhile.
    var picked by rememberSaveable { mutableStateOf(family?.name) }
    val vm = appViewModel(key = "phrases-${kind.name}") {
        val start = PhraseFamily.entries.firstOrNull { f -> f.name == picked && f.group.type in kind.types }
        PhraseViewModel(kind, it.activityProgress, it.deck, it.deckReady, it.phraseSetup, it.scope, it.study, { it.lastActivity.finished(ActivityKind.Phrases, kind.name) }, { right, asked -> it.keepResult(Trainer.of(kind), right, asked) }, start)
    }
    val settings by container.settingsState.collectAsStateWithLifecycle()
    val started by vm.started.collectAsStateWithLifecycle()
    val asked by vm.asked.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    var changing by rememberSaveable { mutableStateOf(false) }
    QuietAfterwards()
    KeepRound(vm::saved, vm::restore)
    LaunchedEffect(settings?.region, settings?.startLevel, settings?.mixLevels, settings?.finishedLevels) { settings?.let { vm.load(it) } }
    val open: (PhraseItem) -> Unit = { if (it.card) onOpenEntry(it.id) else onOpenGrammar(it.term) }
    // Opened from a lesson's "Practise it": one round with the lesson's own phrases first, once.
    val items by vm.items.collectAsStateWithLifecycle()
    var focusUsed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(items, focus) {
        if (!focusUsed && focus.isNotEmpty() && items != null) {
            focusUsed = true
            vm.startFocused(focus)
        }
    }
    // The page stays empty until a round that starts by itself is there: its first page would only flash by.
    val comingBack by vm.comingBack.collectAsStateWithLifecycle()
    val starting = !started && (comingBack || focus.isNotEmpty() && !focusUsed)
    ComeInWith(ready = !starting)

    val leave = {
        when {
            started -> {
                changing = false
                vm.stop()
            }
            changing -> changing = false
            else -> onBack()
        }
    }
    val change = {
        vm.stop()
        changing = true
    }

    TrainerColumn(starts = !started && !changing && !starting, still = !started && !starting) {
        PageScaffold(
            topBar = {
                if (started) {
                    val round by vm.round.collectAsStateWithLifecycle()
                    val report = asked?.let { q ->
                        reportItem(
                            "Phrases",
                            "${q.item.term} (${q.exercise.name}): ${q.example?.fr ?: q.item.meaning}",
                            "${kind.name}|${q.item.id}|${q.exercise.name}",
                            Res.string.report_title_question,
                            CardProblem.forQuestions,
                        )
                    }
                    RoundBar(
                        stringResource(kind.title),
                        onClose = leave,
                        place = if (results != null) null else RoundPlace.Question(round.index + 1, round.length),
                        menu = listOfNotNull(setupItem(change), report, rewardsItem(), infoItem(kind.info)),
                    )
                } else {
                    BackBar(stringResource(kind.title), onBack = leave) { InfoButton(kind.info) }
                }
            },
        ) { padding ->
            val s = settings ?: return@PageScaffold
            if (starting) return@PageScaffold StillReading(padding)
            if (!started) {
                TrainerSteps(changing) { isChanging ->
                    if (!isChanging) PhraseStart(vm, kind, padding, s, onChange = { changing = true }, open)
                    else CentredColumn(padding, Modifier.imePadding(), halves = false) {
                        PhraseSetup(vm, kind) { choice ->
                            picked = choice?.name
                            vm.family.value = choice
                        }
                    }
                }
                return@PageScaffold
            }
            val done = results
            CentredColumn(padding, Modifier.imePadding(), overview = if (done == null) { { QuestionStatus(vm, change) } } else null, halves = true) {
                when {
                    done != null -> Results(vm, done, s, open, onDone = leave)
                    else -> PhraseQuestionPage(vm, s, open)
                }
            }
        }
    }
    app.ouilearn.ui.platform.BackHandler(enabled = started || changing) { leave() }
}

internal val PhraseKind.title: StringResource
    get() = when (this) {
        PhraseKind.Expressions -> Res.string.phrase_expressions_title
        PhraseKind.Constructions -> Res.string.phrase_constructions_title
        PhraseKind.LinkingWords -> Res.string.phrase_linking_title
    }

internal val PhraseKind.counted: PluralStringResource
    get() = when (this) {
        PhraseKind.Expressions -> Res.plurals.phrase_card_expressions
        PhraseKind.Constructions -> Res.plurals.phrase_card_constructions
        PhraseKind.LinkingWords -> Res.plurals.phrase_card_linking
    }

private val PhraseKind.info: FeatureInfo
    get() = when (this) {
        PhraseKind.Expressions -> FeatureInfo.Expressions
        PhraseKind.Constructions -> FeatureInfo.Constructions
        PhraseKind.LinkingWords -> FeatureInfo.LinkingWords
    }

/** The question's number in the corner panel of a wide page, with the way back to the setup. */
@Composable
private fun QuestionStatus(vm: PhraseViewModel, onSetup: () -> Unit) {
    val round by vm.round.collectAsStateWithLifecycle()
    RoundOverview(round.index, round.length) {
        OutlinedButton(onClick = onSetup, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(Res.string.conj_change_setup), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Results(vm: PhraseViewModel, results: PhraseResults, settings: Settings, onOpen: (PhraseItem) -> Unit, onDone: () -> Unit) {
    val container = appContainer()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    val own by vm.own.collectAsStateWithLifecycle()
    EndSound(settings)
    EndRound(results.right, results.total, allRight = results.missed.isEmpty(), onMissed = { vm.practiseMissed() }, onAgain = { vm.again() }, onDone) {
        ReviewList(
            missedHeading(results.missed.size),
            results.missed.map { item ->
                val added = item.id in inQueue || item.id in own
                ReviewItem(
                    AnnotatedString(fr(item.term)), en(item.meaning),
                    onOpen = { onOpen(item) },
                    end = { AddButton(added) { vm.add(listOf(item)) } },
                )
            },
            // The button that adds them all. Its room stays once it is gone, so no row goes with it.
            below = if (results.missed.size > 1) 60.dp else 0.dp,
        )
        val toAdd = results.missed.filter { it.id !in inQueue && it.id !in own }
        if (toAdd.size > 1) {
            FilledTonalButton(onClick = { vm.add(toAdd) }, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.phrase_study_all), textAlign = TextAlign.Center)
            }
        }
    }
}
