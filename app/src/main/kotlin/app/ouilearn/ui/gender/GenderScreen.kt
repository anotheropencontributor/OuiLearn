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

package app.ouilearn.ui.gender

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.AppContainer
import app.ouilearn.R
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.gender.EndingRule
import app.ouilearn.core.gender.GenderFile
import app.ouilearn.core.gender.GenderQuestion
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.gender.Strength
import app.ouilearn.data.Autoplay
import app.ouilearn.data.Settings
import app.ouilearn.sound.Sound
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.Swipe
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.rememberHaptics
import app.ouilearn.ui.components.sideSwipe
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val ROUND_SIZE = 20

/** A wrong answer comes back this many questions later, once. */
private const val COME_BACK_AFTER = 3

@Composable
private fun genderFile(): GenderFile? {
    val container = appContainer()
    val file by produceState<GenderFile?>(null) { value = container.deck.genderFile() }
    return file
}

private suspend fun addEndingRuleToFsrs(container: AppContainer, rule: EndingRule): String {
    val genderLabel = if (rule.gender == NounGender.Masculine) "masculine" else "feminine"
    val strengthLabel = if (rule.strength == Strength.Always) "almost always" else "usually"
    val examples = rule.examples.take(3).joinToString(", ") { GenderTrainer.withArticle(it, rule.gender) }
    val exceptions = if (rule.exceptions.isNotEmpty()) {
        "Exceptions: " + rule.exceptions.take(4).joinToString(", ") { GenderTrainer.withArticle(it.term, it.gender) }
    } else null
    val entry = Entry(
        id = "",
        type = EntryType.Expression,
        term = "-${rule.ending}",
        en = listOf("$genderLabel ($strengthLabel): e.g. $examples"),
        level = Level.A2,
        gender = if (rule.gender == NounGender.Masculine) Gender.Masculine else Gender.Feminine,
        notes = exceptions,
    )
    val id = container.deck.saveCustom(entry)
    container.study.prioritise(id)
    return id
}

private suspend fun addExceptionToFsrs(container: AppContainer, term: String, gender: NounGender, meaning: String): String {
    val entry = Entry(
        id = "",
        type = EntryType.Word,
        term = term,
        en = listOf(meaning.ifBlank { GenderTrainer.withArticle(term, gender) }),
        level = Level.A2,
        gender = if (gender == NounGender.Masculine) Gender.Masculine else Gender.Feminine,
        pos = "nom",
    )
    val id = container.deck.saveCustom(entry)
    container.study.prioritise(id)
    return id
}

/** The lesson: endings that give the gender away, their exceptions, and the words that change meaning. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenderScreen(
    onBack: () -> Unit,
    onPractise: (infinite: Boolean, endingsMode: Boolean) -> Unit,
    onOpenEntry: (String) -> Unit = {},
) {
    val container = appContainer()
    val file = genderFile()
    val french = frenchUi()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    val allNouns by produceState<List<GenderQuestion>>(emptyList(), settings?.region) {
        val s = settings ?: return@produceState
        container.deckReady.first { it }
        value = container.deck.allGenderWords(s)
    }
    var mode by rememberSaveable { mutableStateOf(GenderPracticeMode.Infinite) }
    var browsingEnding by rememberSaveable { mutableStateOf<String?>(null) }
    var addedRules by rememberSaveable { mutableStateOf("") }
    val addedRuleSet = remember(addedRules) { addedRules.split(',').filter { it.isNotEmpty() }.toSet() }
    val scope = rememberCoroutineScope()

    val startLabel = when (mode) {
        GenderPracticeMode.Endings -> stringResource(R.string.gender_start_endings)
        GenderPracticeMode.Infinite -> stringResource(R.string.gender_start_infinite)
        GenderPracticeMode.Round -> stringResource(R.string.gender_start)
    }
    val launchPractice = {
        onPractise(mode == GenderPracticeMode.Infinite, mode == GenderPracticeMode.Endings)
    }

    Scaffold(
        topBar = {
            BackBar(stringResource(R.string.gender_title), onBack) {
                app.ouilearn.ui.components.RewardsButton()
                InfoButton(FeatureInfo.Gender)
            }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.gender_intro), style = MaterialTheme.typography.bodyLarge)

            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.gender_mode_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    ModeOptionRow(
                        title = stringResource(R.string.gender_mode_infinite),
                        summary = stringResource(R.string.gender_mode_infinite_help),
                        selected = mode == GenderPracticeMode.Infinite,
                        onSelect = { mode = GenderPracticeMode.Infinite },
                    )
                    HorizontalDivider()
                    ModeOptionRow(
                        title = stringResource(R.string.gender_mode_round),
                        summary = stringResource(R.string.gender_mode_round_help),
                        selected = mode == GenderPracticeMode.Round,
                        onSelect = { mode = GenderPracticeMode.Round },
                    )
                    HorizontalDivider()
                    ModeOptionRow(
                        title = stringResource(R.string.gender_mode_endings),
                        summary = stringResource(R.string.gender_mode_endings_help),
                        selected = mode == GenderPracticeMode.Endings,
                        onSelect = { mode = GenderPracticeMode.Endings },
                    )
                }
            }

            Button(
                onClick = launchPractice,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(startLabel)
            }
            if (file == null) return@Column

            Section(stringResource(R.string.gender_feminine_endings))
            file.endings.filter { it.gender == NounGender.Feminine }.forEach { rule ->
                RuleRow(rule, onClick = { browsingEnding = rule.ending })
            }
            Section(stringResource(R.string.gender_masculine_endings))
            file.endings.filter { it.gender == NounGender.Masculine }.forEach { rule ->
                RuleRow(rule, onClick = { browsingEnding = rule.ending })
            }

            Section(stringResource(R.string.gender_doubles))
            Text(stringResource(R.string.gender_doubles_body), style = MaterialTheme.typography.bodyMedium)
            file.doubles.forEach { d ->
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("le ${d.term} · ${if (french) d.masculine.fr else d.masculine.en}", style = MaterialTheme.typography.bodyLarge)
                    Text("la ${d.term} · ${if (french) d.feminine.fr else d.feminine.en}", style = MaterialTheme.typography.bodyLarge)
                }
                HorizontalDivider()
            }

            Section(stringResource(R.string.gender_elision))
            Text(stringResource(R.string.gender_elision_body), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = launchPractice,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(startLabel)
            }
        }
    }

    val selectedRule = file?.endings?.firstOrNull { it.ending == browsingEnding }
    if (selectedRule != null && file != null) {
        val byTerm = remember(allNouns) { allNouns.associateBy { it.term.trim().lowercase() } }
        val matchingWords = remember(selectedRule, file, allNouns) {
            allNouns.filter { q ->
                val hint = GenderTrainer.hint(file, q.term, q.gender)
                hint != null && hint.rule.ending == selectedRule.ending && hint.follows
            }
        }
        val ruleAdded = selectedRule.ending in addedRuleSet
        ModalBottomSheet(onDismissRequest = { browsingEnding = null }) {
            EndingBrowseSheet(
                rule = selectedRule,
                words = matchingWords,
                byTerm = byTerm,
                inQueue = inQueue,
                french = french,
                ruleAdded = ruleAdded,
                onAddRule = {
                    if (!ruleAdded) {
                        scope.launch {
                            addEndingRuleToFsrs(container, selectedRule)
                            addedRules = (addedRuleSet + selectedRule.ending).joinToString(",")
                        }
                    }
                },
                onAddWord = { entryId ->
                    scope.launch { container.study.prioritise(entryId) }
                },
                onAddException = { term, gender, meaning ->
                    scope.launch {
                        val existing = byTerm[term.trim().lowercase()]
                        if (existing != null) container.study.prioritise(existing.id)
                        else addExceptionToFsrs(container, term, gender, meaning)
                    }
                },
                onOpenEntry = { id ->
                    browsingEnding = null
                    onOpenEntry(id)
                },
            )
        }
    }
}

private enum class GenderPracticeMode { Infinite, Round, Endings }

@Composable
private fun ModeOptionRow(title: String, summary: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp).semantics { heading() },
    )
}

@Composable
private fun RuleRow(rule: EndingRule, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("-${rule.ending}", style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current), fontWeight = FontWeight.Medium)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(if (rule.strength == Strength.Always) R.string.gender_always else R.string.gender_usually),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(rule.examples.joinToString(", ") { GenderTrainer.withArticle(it, rule.gender) }, style = MaterialTheme.typography.bodyLarge)
                if (rule.exceptions.isNotEmpty()) {
                    Text(
                        stringResource(R.string.gender_exceptions, rule.exceptions.joinToString(", ") { GenderTrainer.withArticle(it.term, it.gender) }),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = stringResource(R.string.gender_browse_ending),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EndingBrowseSheet(
    rule: EndingRule,
    words: List<GenderQuestion>,
    byTerm: Map<String, GenderQuestion>,
    inQueue: Set<String>,
    french: Boolean,
    ruleAdded: Boolean,
    onAddRule: () -> Unit,
    onAddWord: (String) -> Unit,
    onAddException: (String, NounGender, String) -> Unit,
    onOpenEntry: (String) -> Unit,
) {
    var addedExceptionsRaw by rememberSaveable(rule.ending) { mutableStateOf("") }
    val addedExceptions = remember(addedExceptionsRaw) { addedExceptionsRaw.split('\n').filter { it.isNotEmpty() }.toSet() }
    LazyColumn(
        Modifier.fillMaxWidth().heightIn(max = 560.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "-${rule.ending}",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current),
                    )
                    Tag(
                        stringResource(if (rule.gender == NounGender.Masculine) R.string.gender_masculine else R.string.gender_feminine),
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        stringResource(if (rule.strength == Strength.Always) R.string.gender_always else R.string.gender_usually),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = onAddRule,
                    enabled = !ruleAdded,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        if (ruleAdded) Icons.Outlined.Check else Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (ruleAdded) R.string.gender_added_to_fsrs else R.string.gender_add_rule_to_fsrs))
                }
            }
        }
        if (rule.exceptions.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.gender_sheet_exceptions),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(rule.exceptions, key = { "ex-${it.term}" }) { ex ->
                val deckEntry = byTerm[ex.term.trim().lowercase()]
                val queued = (deckEntry != null && deckEntry.id in inQueue) || ex.term in addedExceptions
                val meaning = if (french) ex.fr else ex.en
                ListItem(
                    headlineContent = { Text(fr(GenderTrainer.withArticle(ex.term, ex.gender))) },
                    supportingContent = { Text(meaning, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingContent = {
                        QueueButton(queued = queued) {
                            addedExceptionsRaw = (addedExceptions + ex.term).joinToString("\n")
                            onAddException(ex.term, ex.gender, meaning)
                        }
                    },
                    modifier = if (deckEntry != null) Modifier.clickable { onOpenEntry(deckEntry.id) } else Modifier,
                )
                HorizontalDivider()
            }
        }
        item {
            Text(
                pluralStringResource(R.plurals.gender_sheet_words, words.size, words.size, rule.ending),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        items(words, key = { it.id }) { word ->
            val queued = word.id in inQueue
            ListItem(
                headlineContent = { Text(fr(GenderTrainer.withArticle(word.term, word.gender))) },
                supportingContent = {
                    if (word.meaning.isNotBlank()) {
                        Text(word.meaning, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                trailingContent = {
                    QueueButton(queued = queued) { onAddWord(word.id) }
                },
                modifier = Modifier.clickable { onOpenEntry(word.id) },
            )
            HorizontalDivider()
        }
    }
}

@Composable
private fun QueueButton(queued: Boolean, onAdd: () -> Unit) {
    if (queued) {
        Tag(
            stringResource(R.string.gender_in_fsrs),
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
    } else {
        FilledTonalButton(
            onClick = onAdd,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.gender_add_to_fsrs), style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** A round (or endless stream) of le or la questions, with the reason and FSRS integration after each answer. */
@Composable
fun GenderDrillScreen(
    onBack: () -> Unit,
    infinite: Boolean = true,
    endingsMode: Boolean = false,
) {
    val container = appContainer()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val file = genderFile()
    val english = !frenchUi()
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    val scope = rememberCoroutineScope()

    if (endingsMode) {
        EndingsFlashcardScreen(
            file = file,
            settings = settings,
            infinite = infinite,
            onBack = onBack,
            onAddRule = { rule -> scope.launch { addEndingRuleToFsrs(container, rule) } },
        )
        return
    }

    val pool by produceState<List<GenderQuestion>?>(null, settings?.levels, settings?.region) {
        val current = settings ?: return@produceState
        container.deckReady.first { it }
        value = container.deck.genderWords(current)
    }
    val allNouns by produceState<List<GenderQuestion>>(emptyList(), settings?.region) {
        val current = settings ?: return@produceState
        container.deckReady.first { it }
        value = container.deck.allGenderWords(current)
    }
    val byTerm = remember(allNouns) { allNouns.associateBy { it.term.trim().lowercase() } }

    DisposableEffect(Unit) {
        onDispose { container.speaker.stop() }
    }
    var round by rememberSaveable { mutableIntStateOf(0) }
    val seed by rememberSaveable(round) { mutableIntStateOf(Random.nextInt()) }
    // The missed words are read once per round and saved with it: answering changes them, so reading
    // them again after a rotation would build a different round under the saved order and index.
    val missedBefore by rememberSaveable(round) { mutableStateOf(container.genderHistory.missed().joinToString("\n")) }
    val first = remember(file, pool, seed, missedBefore, english) {
        if (file == null || pool == null) null
        else GenderTrainer.round(file, pool.orEmpty(), missedBefore.split("\n").filter { it.isNotEmpty() }.toSet(), ROUND_SIZE, Random(seed), english)
    }
    // The order can grow as missed words come back, so it's kept as ids that survive rotation.
    var order by rememberSaveable(round) { mutableStateOf("") }
    var index by rememberSaveable(round) { mutableIntStateOf(0) }
    var score by rememberSaveable(round) { mutableIntStateOf(0) }
    var totalAnswered by rememberSaveable { mutableIntStateOf(0) }
    var totalCorrect by rememberSaveable { mutableIntStateOf(0) }
    var missedIds by rememberSaveable(round) { mutableStateOf("") }

    Scaffold(
        topBar = {
            BackBar(stringResource(R.string.gender_title), onBack) {
                if (infinite && totalAnswered > 0) {
                    TextButton(onClick = onBack) { Text(stringResource(R.string.action_done)) }
                }
            }
        },
    ) { padding ->
        val s = settings ?: return@Scaffold
        val questions = first ?: return@Scaffold
        if (questions.isEmpty()) {
            Text(stringResource(R.string.gender_empty), Modifier.padding(padding).padding(20.dp), style = MaterialTheme.typography.bodyLarge)
            return@Scaffold
        }
        val byId = remember(questions) { questions.associateBy { it.id } }
        val ids = order.ifEmpty { questions.joinToString("\n") { it.id } }
            .split("\n")
            .filter { it in byId }
            .ifEmpty { questions.map { it.id } }
        val missed = missedIds.split("\n").filter { it in byId }
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (infinite) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.gender_infinite_status, totalCorrect, totalAnswered),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(R.string.gender_mode_infinite),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
            } else {
                LinearProgressIndicator(
                    progress = { (index.toFloat() / ids.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    drawStopIndicator = {},
                )
            }
            if (!infinite && index >= ids.size) {
                Finished(score, questions.size, missed.mapNotNull { byId[it] }, onAgain = { round++ }, onDone = onBack)
            } else {
                val safeIndex = index.coerceIn(0, (ids.size - 1).coerceAtLeast(0))
                val question = byId.getValue(ids[safeIndex])
                val deckEntryId = when (question.kind) {
                    GenderQuestion.Kind.Word -> question.id
                    else -> byTerm[question.term.trim().lowercase()]?.id
                }
                var addedHere by rememberSaveable("$round-$safeIndex") { mutableStateOf(false) }
                val isQueued = addedHere || (deckEntryId != null && deckEntryId in inQueue)
                Question(
                    file = file ?: return@Column,
                    question = question,
                    key = "$round-$safeIndex",
                    settings = s,
                    cameBack = ids.take(safeIndex).contains(ids[safeIndex]),
                    inFsrs = isQueued,
                    onAddToFsrs = {
                        if (!isQueued) {
                            addedHere = true
                            scope.launch {
                                if (deckEntryId != null) container.study.prioritise(deckEntryId)
                                else addExceptionToFsrs(container, question.term, question.gender, question.meaning)
                            }
                        }
                    },
                    onAnswered = { correct ->
                        val q = ids[safeIndex]
                        val firstTry = !ids.take(safeIndex).contains(q)
                        if (firstTry) {
                            container.genderHistory.record(q, correct)
                            totalAnswered++
                            if (correct) totalCorrect++
                        }
                        if (correct) {
                            if (firstTry) {
                                score++
                                container.activityProgress.recordGenderRight()
                            }
                            container.sounds.play(Sound.Correct, s)
                        } else if (firstTry) {
                            missedIds = (missed + q).joinToString("\n")
                            val at = minOf(ids.size, safeIndex + 1 + COME_BACK_AFTER)
                            order = (ids.take(at) + q + ids.drop(at)).joinToString("\n")
                        }
                    },
                    onNext = {
                        if (index != safeIndex) return@Question
                        if (infinite && safeIndex + 1 >= ids.size) {
                            round++
                            index = 0
                            order = ""
                            missedIds = ""
                        } else {
                            index++
                            if (!infinite && index >= ids.size) container.sounds.play(Sound.Done, s)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun EndingsFlashcardScreen(
    file: GenderFile?,
    settings: Settings?,
    infinite: Boolean,
    onBack: () -> Unit,
    onAddRule: (EndingRule) -> Unit,
) {
    val container = appContainer()
    var round by rememberSaveable { mutableIntStateOf(0) }
    val seed by rememberSaveable(round) { mutableIntStateOf(Random.nextInt()) }
    val rules = remember(file, seed) { file?.endings?.shuffled(Random(seed)).orEmpty() }
    var index by rememberSaveable(round) { mutableIntStateOf(0) }
    var answered by rememberSaveable { mutableIntStateOf(0) }
    var correctCount by rememberSaveable { mutableIntStateOf(0) }
    var addedEndings by rememberSaveable { mutableStateOf("") }
    val addedSet = remember(addedEndings) { addedEndings.split(',').filter { it.isNotEmpty() }.toSet() }

    Scaffold(
        topBar = {
            BackBar(stringResource(R.string.gender_mode_endings), onBack) {
                if (infinite && answered > 0) {
                    TextButton(onClick = onBack) { Text(stringResource(R.string.action_done)) }
                }
            }
        },
    ) { padding ->
        val s = settings ?: return@Scaffold
        if (rules.isEmpty()) return@Scaffold
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (infinite) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.gender_infinite_status, correctCount, answered),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(R.string.gender_mode_infinite),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
            } else {
                LinearProgressIndicator(
                    progress = { (index.toFloat() / rules.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    drawStopIndicator = {},
                )
            }
            if (!infinite && index >= rules.size) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(R.string.mistakes_score, correctCount, answered), style = MaterialTheme.typography.headlineSmall)
                    Button(onClick = { round++; index = 0; answered = 0; correctCount = 0 }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(R.string.mistakes_again))
                    }
                    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(R.string.action_done))
                    }
                }
            } else {
                val safeIndex = index.coerceIn(0, rules.lastIndex)
                val rule = rules[safeIndex]
                val key = "end-$round-$safeIndex"
                var picked by rememberSaveable(key) { mutableStateOf<NounGender?>(null) }
                val haptics = rememberHaptics(s.haptics)
                val ruleAdded = rule.ending in addedSet

                fun answer(g: NounGender) {
                    if (picked != null) return
                    picked = g
                    val right = g == rule.gender
                    answered++
                    if (right) {
                        correctCount++
                        container.activityProgress.recordGenderRight()
                        container.sounds.play(Sound.Correct, s)
                    }
                    haptics.answer(right)
                }

                Column(
                    Modifier
                        .fillMaxSize()
                        .sideSwipe(accepts = { it == Swipe.Next && picked != null }) {
                            if (infinite && safeIndex + 1 >= rules.size) { round++; index = 0 } else index++
                        }
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "-${rule.ending}",
                        style = MaterialTheme.typography.displayMedium.copy(fontFamily = LocalCardFont.current),
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Text(
                        stringResource(R.string.gender_ending_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Spacer(Modifier.height(8.dp))
                    GenderChoiceRow(picked = picked, correct = rule.gender, onPick = ::answer)
                    picked?.let { p ->
                        val right = p == rule.gender
                        Surface(
                            color = if (right) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                            contentColor = if (right) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(stringResource(if (right) R.string.mistakes_correct else R.string.mistakes_incorrect), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(
                                        when {
                                            rule.gender == NounGender.Masculine && rule.strength == Strength.Always -> R.string.gender_rule_always_m
                                            rule.gender == NounGender.Masculine -> R.string.gender_rule_usually_m
                                            rule.strength == Strength.Always -> R.string.gender_rule_always_f
                                            else -> R.string.gender_rule_usually_f
                                        },
                                        rule.ending,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    rule.examples.joinToString(", ") { GenderTrainer.withArticle(it, rule.gender) },
                                    style = ExampleStyle.copy(fontFamily = LocalCardFont.current),
                                )
                                if (rule.exceptions.isNotEmpty()) {
                                    Text(
                                        stringResource(R.string.gender_exceptions, rule.exceptions.joinToString(", ") { GenderTrainer.withArticle(it.term, it.gender) }),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                if (!ruleAdded) {
                                    addedEndings = (addedSet + rule.ending).joinToString(",")
                                    onAddRule(rule)
                                }
                            },
                            enabled = !ruleAdded,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(if (ruleAdded) Icons.Outlined.Check else Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(if (ruleAdded) R.string.gender_added_to_fsrs else R.string.gender_add_rule_to_fsrs))
                        }
                        Button(
                            onClick = {
                                if (infinite && safeIndex + 1 >= rules.size) { round++; index = 0 } else index++
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) {
                            Text(stringResource(R.string.action_next))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GenderChoiceRow(picked: NounGender?, correct: NounGender, onPick: (NounGender) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (gender in NounGender.entries) {
            val label = stringResource(if (gender == NounGender.Masculine) R.string.gender_pick_m else R.string.gender_pick_f)
            val name = stringResource(if (gender == NounGender.Masculine) R.string.gender_masculine else R.string.gender_feminine)
            val colors = when {
                picked != null && gender == correct -> ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                picked == gender -> ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                )
                else -> ButtonDefaults.outlinedButtonColors()
            }
            OutlinedButton(
                onClick = { onPick(gender) },
                colors = colors,
                modifier = Modifier.weight(1f).heightIn(min = 72.dp).semantics { contentDescription = "$name, $label" },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.titleLarge)
                    Text(name, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun Question(
    file: GenderFile,
    question: GenderQuestion,
    key: String,
    settings: Settings,
    cameBack: Boolean,
    inFsrs: Boolean,
    onAddToFsrs: () -> Unit,
    onAnswered: (Boolean) -> Unit,
    onNext: () -> Unit,
) {
    val container = appContainer()
    var picked by rememberSaveable(key) { mutableStateOf<NounGender?>(null) }
    val haptics = rememberHaptics(settings.haptics)

    fun answer(gender: NounGender) {
        if (picked != null) return
        picked = gender
        val right = gender == question.gender
        onAnswered(right)
        haptics.answer(right)
        // Spoken only after answering, because the article gives the answer away.
        if (settings.autoplay != Autoplay.Never) container.speaker.speak(GenderTrainer.withArticle(question.term, question.gender), settings)
    }

    Column(
        Modifier
            .fillMaxSize()
            // Once answered, a swipe to the left is the same as Next.
            .sideSwipe(accepts = { it == Swipe.Next && picked != null }) { onNext() }
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            fr(question.term),
            style = MaterialTheme.typography.displaySmall.copy(fontFamily = LocalCardFont.current),
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        if (question.kind == GenderQuestion.Kind.Double) {
            Text(
                stringResource(R.string.gender_double_question),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        if (question.meaning.isNotBlank()) {
            Text(
                question.meaning,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        Spacer(Modifier.height(8.dp))
        GenderChoiceRow(picked = picked, correct = question.gender, onPick = ::answer)
        picked?.let { p ->
            Feedback(file, question, right = p == question.gender, cameBack = cameBack)
            OutlinedButton(
                onClick = onAddToFsrs,
                enabled = !inFsrs,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    if (inFsrs) Icons.Outlined.Check else Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(if (inFsrs) R.string.gender_in_fsrs else R.string.gender_add_word_to_fsrs))
            }
            Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.action_next))
            }
        }
    }
}

@Composable
private fun Feedback(file: GenderFile, question: GenderQuestion, right: Boolean, cameBack: Boolean) {
    val french = frenchUi()
    val hint = remember(file, question) { GenderTrainer.hint(file, question.term, question.gender) }
    val isException = question.kind == GenderQuestion.Kind.Exception || (hint != null && !hint.follows)
    Surface(
        color = if (right) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
        contentColor = if (right) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(if (right) R.string.mistakes_correct else R.string.mistakes_incorrect), style = MaterialTheme.typography.titleSmall)
                if (isException) {
                    Tag(
                        stringResource(R.string.gender_exception_badge),
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
            Text(GenderTrainer.withArticle(question.term, question.gender), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
            Text(reason(file, question, french), style = MaterialTheme.typography.bodyMedium)
            // h is left out: before an aspirated h (le héros) the article stays whole.
            if (GenderTrainer.elides(question.term) && !question.term.trim().startsWith('h', ignoreCase = true)) {
                Text(stringResource(R.string.gender_elision_hint, GenderTrainer.withArticle(question.term, question.gender)), style = MaterialTheme.typography.bodyMedium)
            }
            if (!right && !cameBack) Text(stringResource(R.string.gender_comes_back), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Why the word has its gender: the ending rule, the exception to it, or the meaning for a double. */
@Composable
private fun reason(file: GenderFile, question: GenderQuestion, french: Boolean): String {
    if (question.kind == GenderQuestion.Kind.Double) {
        val d = file.doubles.firstOrNull { it.term == question.term } ?: return stringResource(R.string.gender_no_rule)
        return stringResource(
            R.string.gender_double_hint,
            d.term,
            if (french) d.masculine.fr else d.masculine.en,
            if (french) d.feminine.fr else d.feminine.en,
        )
    }
    val hint = GenderTrainer.hint(file, question.term, question.gender) ?: return stringResource(R.string.gender_no_rule)
    val rule = hint.rule
    return when {
        !hint.follows && question.gender == NounGender.Masculine -> stringResource(R.string.gender_exception_m, rule.ending)
        !hint.follows -> stringResource(R.string.gender_exception_f, rule.ending)
        rule.gender == NounGender.Masculine && rule.strength == Strength.Always -> stringResource(R.string.gender_rule_always_m, rule.ending)
        rule.gender == NounGender.Masculine -> stringResource(R.string.gender_rule_usually_m, rule.ending)
        rule.strength == Strength.Always -> stringResource(R.string.gender_rule_always_f, rule.ending)
        else -> stringResource(R.string.gender_rule_usually_f, rule.ending)
    }
}

@Composable
private fun Finished(score: Int, total: Int, missed: List<GenderQuestion>, onAgain: () -> Unit, onDone: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.mistakes_score, score, total), style = MaterialTheme.typography.headlineSmall)
        if (missed.isEmpty()) {
            Text(stringResource(R.string.mistakes_score_perfect), style = MaterialTheme.typography.bodyLarge)
        } else {
            Text(stringResource(R.string.gender_to_review), style = MaterialTheme.typography.titleMedium)
            missed.forEach { q ->
                Text(
                    GenderTrainer.withArticle(q.term, q.gender) + if (q.meaning.isNotBlank()) " · ${q.meaning}" else "",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(onClick = onAgain, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.mistakes_again))
        }
        OutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.action_done))
        }
    }
}
