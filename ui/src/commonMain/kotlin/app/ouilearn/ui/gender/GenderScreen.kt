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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.deck.Region
import app.ouilearn.core.gender.EndingRule
import app.ouilearn.core.gender.GenderFile
import app.ouilearn.core.gender.GenderQuestion
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.gender.Strength
import app.ouilearn.data.DeckRepository
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.keepsScrollArrowOff
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.gender_add_rule_to_fsrs
import app.ouilearn.ui.res.gender_add_to_fsrs
import app.ouilearn.ui.res.gender_always
import app.ouilearn.ui.res.gender_browse_ending
import app.ouilearn.ui.res.gender_doubles
import app.ouilearn.ui.res.gender_doubles_body
import app.ouilearn.ui.res.gender_elision
import app.ouilearn.ui.res.gender_elision_body
import app.ouilearn.ui.res.gender_exceptions
import app.ouilearn.ui.res.gender_feminine
import app.ouilearn.ui.res.gender_feminine_endings
import app.ouilearn.ui.res.gender_in_fsrs
import app.ouilearn.ui.res.gender_intro
import app.ouilearn.ui.res.gender_masculine
import app.ouilearn.ui.res.gender_masculine_endings
import app.ouilearn.ui.res.gender_mode_endings
import app.ouilearn.ui.res.gender_mode_endings_help
import app.ouilearn.ui.res.gender_mode_infinite
import app.ouilearn.ui.res.gender_mode_infinite_help
import app.ouilearn.ui.res.gender_mode_round
import app.ouilearn.ui.res.gender_mode_round_help
import app.ouilearn.ui.res.gender_mode_title
import app.ouilearn.ui.res.gender_sheet_exceptions
import app.ouilearn.ui.res.gender_sheet_words
import app.ouilearn.ui.res.gender_start
import app.ouilearn.ui.res.gender_start_endings
import app.ouilearn.ui.res.gender_start_infinite
import app.ouilearn.ui.res.gender_title
import app.ouilearn.ui.res.gender_usually
import app.ouilearn.ui.res.gender_verb_compounds
import app.ouilearn.ui.res.gender_verb_compounds_body
import app.ouilearn.ui.res.settings_gender_advanced
import app.ouilearn.ui.res.settings_gender_advanced_help
import app.ouilearn.ui.settings.SwitchRow
import app.ouilearn.ui.theme.LocalCardFont
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun genderFile(): GenderFile? {
    val container = appContainer()
    val file by produceState<GenderFile?>(null) { value = container.content.genderFile() }
    return file
}

internal suspend fun addEndingRuleToFsrs(container: AppServices, rule: EndingRule): String {
    val genderLabel = if (rule.gender == NounGender.Masculine) "masculine" else "feminine"
    val strengthLabel = if (rule.strength == Strength.Always) "almost always" else "usually"
    val examples = rule.examples.take(3).joinToString(", ") { GenderTrainer.withArticle(it, rule.gender) }
    val exceptions = if (rule.exceptions.isNotEmpty()) {
        "Exceptions: " + rule.exceptions.take(4).joinToString(", ") { GenderTrainer.withArticle(it.term, it.gender) }
    } else null
    // One card per ending, so adding it again (from the lesson, then from the flashcards) can't make
    // a second one. It is a study card, not a word: Browse lists it only under My cards.
    val entry = Entry(
        id = DeckRepository.endingRuleId(rule.ending),
        type = EntryType.Expression,
        term = "-${rule.ending}",
        tags = listOf(DeckRepository.ENDING_RULE_TAG),
        en = listOf("$genderLabel ($strengthLabel): e.g. $examples"),
        level = Level.A2,
        gender = if (rule.gender == NounGender.Masculine) Gender.Masculine else Gender.Feminine,
        notes = listOfNotNull(rule.note?.en, exceptions).joinToString(" ").ifEmpty { null },
    )
    return withContext(NonCancellable) {
        container.deck.own.save(entry).also { container.study.prioritise(it) }
    }
}

/** The cards for the lesson's own words: the exceptions, and the words that change meaning with their gender. */
@Composable
internal fun lessonNounCards(file: GenderFile?, region: Region?, inQueue: Set<String>): Map<Pair<String, NounGender>, String> {
    val container = appContainer()
    // Read again as cards join the queue: a word added from here has a card from then on.
    val cards by produceState(emptyMap<Pair<String, NounGender>, String>(), file, region, inQueue) {
        if (file == null || region == null) return@produceState
        container.deckReady.first { it }
        val terms = file.endings.flatMap { rule -> rule.exceptions.map { it.term } } + file.doubles.map { it.term }
        value = container.deck.trainers.nounCards(terms, region)
    }
    return cards
}

/** Makes a card of the learner's own for a noun the decks don't have. [meaning] is in English, like every card's. */
internal suspend fun addExceptionToFsrs(container: AppServices, term: String, gender: NounGender, meaning: String): String {
    val entry = Entry(
        id = "",
        type = EntryType.Word,
        term = term,
        en = listOf(meaning.ifBlank { GenderTrainer.withArticle(term, gender) }),
        level = Level.A2,
        gender = if (gender == NounGender.Masculine) Gender.Masculine else Gender.Feminine,
        pos = "nom",
    )
    return withContext(NonCancellable) {
        container.deck.own.save(entry).also { container.study.prioritise(it) }
    }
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
    val bundled = genderFile()
    val french = frenchUi()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val advanced = settings?.genderAdvancedExceptionsOn == true
    val file = remember(bundled, advanced) { bundled?.withExceptions(advanced) }
    val inQueue by container.study.observeInQueue().collectAsStateWithLifecycle(emptySet())
    val allNouns by produceState<List<GenderQuestion>>(emptyList(), settings?.region) {
        val s = settings ?: return@produceState
        container.deckReady.first { it }
        value = container.deck.trainers.allGenderWords(s)
    }
    val nounCards = lessonNounCards(bundled, settings?.region, inQueue)
    var mode by rememberSaveable { mutableStateOf(GenderPracticeMode.Infinite) }
    var browsingEnding by rememberSaveable { mutableStateOf<String?>(null) }
    var addedRules by rememberSaveable { mutableStateOf("") }
    val addedRuleSet = remember(addedRules) { addedRules.split(',').filter { it.isNotEmpty() }.toSet() }

    val startLabel = when (mode) {
        GenderPracticeMode.Endings -> stringResource(Res.string.gender_start_endings)
        GenderPracticeMode.Infinite -> stringResource(Res.string.gender_start_infinite)
        GenderPracticeMode.Round -> stringResource(Res.string.gender_start)
    }
    val launchPractice = {
        onPractise(mode == GenderPracticeMode.Infinite, mode == GenderPracticeMode.Endings)
    }

    PageScaffold(
        topBar = {
            BackBar(stringResource(Res.string.gender_title), onBack) {
                app.ouilearn.ui.components.RewardsButton()
                InfoButton(FeatureInfo.Gender)
            }
        },
    ) { padding ->
        val cueScroll = rememberScrollState()
        ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(cueScroll).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(Res.string.gender_intro), style = MaterialTheme.typography.bodyLarge)

                Panel(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            stringResource(Res.string.gender_mode_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        ModeOptionRow(
                            title = stringResource(Res.string.gender_mode_infinite),
                            summary = stringResource(Res.string.gender_mode_infinite_help),
                            selected = mode == GenderPracticeMode.Infinite,
                            onSelect = { mode = GenderPracticeMode.Infinite },
                        )
                        HorizontalDivider()
                        ModeOptionRow(
                            title = stringResource(Res.string.gender_mode_round),
                            summary = stringResource(Res.string.gender_mode_round_help),
                            selected = mode == GenderPracticeMode.Round,
                            onSelect = { mode = GenderPracticeMode.Round },
                        )
                        HorizontalDivider()
                        ModeOptionRow(
                            title = stringResource(Res.string.gender_mode_endings),
                            summary = stringResource(Res.string.gender_mode_endings_help),
                            selected = mode == GenderPracticeMode.Endings,
                            onSelect = { mode = GenderPracticeMode.Endings },
                        )
                    }
                }

                if (settings != null) {
                    Panel(Modifier.fillMaxWidth()) {
                        SwitchRow(
                            stringResource(Res.string.settings_gender_advanced),
                            advanced,
                            { on -> container.scope.launch { container.settings.update { it.copy(genderAdvancedExceptions = on) } } },
                            stringResource(Res.string.settings_gender_advanced_help),
                        )
                    }
                }

                Button(
                    onClick = launchPractice,
                    shapes = pressShapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).keepsScrollArrowOff(),
                ) {
                    Text(startLabel)
                }
                if (file == null) return@Column

                Section(stringResource(Res.string.gender_feminine_endings))
                file.endings.filter { it.gender == NounGender.Feminine }.forEach { rule ->
                    RuleRow(rule, onClick = { browsingEnding = rule.ending })
                }
                Section(stringResource(Res.string.gender_masculine_endings))
                file.endings.filter { it.gender == NounGender.Masculine }.forEach { rule ->
                    RuleRow(rule, onClick = { browsingEnding = rule.ending })
                }

                Section(stringResource(Res.string.gender_verb_compounds))
                Text(stringResource(Res.string.gender_verb_compounds_body), style = MaterialTheme.typography.bodyMedium)

                Section(stringResource(Res.string.gender_doubles))
                Text(stringResource(Res.string.gender_doubles_body), style = MaterialTheme.typography.bodyMedium)
                file.doubles.forEach { d ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("le ${d.term} · ${if (french) fr(d.masculine.fr) else en(d.masculine.en)}", style = MaterialTheme.typography.bodyLarge)
                        Text("la ${d.term} · ${if (french) fr(d.feminine.fr) else en(d.feminine.en)}", style = MaterialTheme.typography.bodyLarge)
                    }
                    HorizontalDivider()
                }

                Section(stringResource(Res.string.gender_elision))
                Text(stringResource(Res.string.gender_elision_body), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = launchPractice,
                    shapes = pressShapes(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).keepsScrollArrowOff(),
                ) {
                    Text(startLabel)
                }
            }
        }
    }

    val selectedRule = file?.endings?.firstOrNull { it.ending == browsingEnding }
    if (selectedRule != null) {
        // The C1 and C2 nouns come with the rarer exceptions, so the sheet matches the lesson.
        val matchingWords = remember(selectedRule, file, allNouns, advanced) {
            allNouns.filter { q ->
                if (!advanced && q.level >= Level.C1) return@filter false
                val hint = GenderTrainer.hint(file, q.term, q.gender)
                hint != null && hint.rule.ending == selectedRule.ending && hint.follows
            }
        }
        val ruleAdded = selectedRule.ending in addedRuleSet
        AppSheet(onDismissRequest = { browsingEnding = null }) {
            EndingBrowseSheet(
                rule = selectedRule,
                words = matchingWords,
                cards = nounCards,
                inQueue = inQueue,
                french = french,
                ruleAdded = ruleAdded,
                onAddRule = {
                    if (!ruleAdded) {
                        container.scope.launch {
                            addEndingRuleToFsrs(container, selectedRule)
                            addedRules = (addedRuleSet + selectedRule.ending).joinToString(",")
                        }
                    }
                },
                onAddWord = { entryId ->
                    container.scope.launch { container.study.prioritise(entryId) }
                },
                onAddException = { term, gender, meaning ->
                    container.scope.launch {
                        val existing = nounCards[term to gender]
                        if (existing != null) container.study.prioritise(existing)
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
    Panel(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("-${rule.ending}", style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current), fontWeight = FontWeight.Medium)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(if (rule.strength == Strength.Always) Res.string.gender_always else Res.string.gender_usually),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(rule.examples.joinToString(", ") { GenderTrainer.withArticle(it, rule.gender) }, style = MaterialTheme.typography.bodyLarge)
                rule.note?.let { note ->
                    // English with French words in it, so it is spaced as French is.
                    Text(fr(if (frenchUi()) note.fr else note.en), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (rule.exceptions.isNotEmpty()) {
                    Text(
                        stringResource(Res.string.gender_exceptions, rule.exceptions.joinToString(", ") { GenderTrainer.withArticle(it.term, it.gender) }),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            app.ouilearn.ui.components.Chevron(contentDescription = stringResource(Res.string.gender_browse_ending))
        }
    }
}

@Composable
private fun EndingBrowseSheet(
    rule: EndingRule,
    words: List<GenderQuestion>,
    cards: Map<Pair<String, NounGender>, String>,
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
    val cueList = androidx.compose.foundation.lazy.rememberLazyListState()
    LazyScrollCueBox(state = cueList, fadeColor = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
        LazyColumn(
            Modifier.fillMaxWidth().heightIn(max = 560.dp), state = cueList,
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
                            stringResource(if (rule.gender == NounGender.Masculine) Res.string.gender_masculine else Res.string.gender_feminine),
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            stringResource(if (rule.strength == Strength.Always) Res.string.gender_always else Res.string.gender_usually),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = onAddRule,
                        shapes = pressShapes(),
                        enabled = !ruleAdded,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            if (ruleAdded) Icons.Outlined.Check else Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(if (ruleAdded) Res.string.gender_in_fsrs else Res.string.gender_add_rule_to_fsrs))
                    }
                }
            }
            if (rule.exceptions.isNotEmpty()) {
                item {
                    Text(
                        stringResource(Res.string.gender_sheet_exceptions),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                    )
                }
                items(rule.exceptions, key = { "ex-${it.term}" }) { ex ->
                    val cardId = cards[ex.term to ex.gender]
                    val queued = (cardId != null && cardId in inQueue) || ex.term in addedExceptions
                    val meaning = if (french) ex.fr else ex.en
                    ListItem(
                        content = { Text(fr(GenderTrainer.withArticle(ex.term, ex.gender))) },
                        supportingContent = { Text(fr(meaning), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = {
                            QueueButton(queued = queued) {
                                addedExceptionsRaw = (addedExceptions + ex.term).joinToString("\n")
                                onAddException(ex.term, ex.gender, ex.en)
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = if (cardId != null) Modifier.clickable { onOpenEntry(cardId) } else Modifier,
                    )
                    HorizontalDivider()
                }
            }
            item {
                Text(
                    pluralStringResource(Res.plurals.gender_sheet_words, words.size, grouped(words.size), rule.ending),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                )
            }
            items(words, key = { it.id }) { word ->
                val queued = word.id in inQueue
                ListItem(
                    content = { Text(fr(GenderTrainer.withArticle(word.term, word.gender))) },
                    supportingContent = {
                        if (word.meaning.isNotBlank()) {
                            Text(en(word.meaning), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    trailingContent = {
                        QueueButton(queued = queued) { onAddWord(word.id) }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable { onOpenEntry(word.id) },
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun QueueButton(queued: Boolean, onAdd: () -> Unit) {
    if (queued) {
        Tag(
            stringResource(Res.string.gender_in_fsrs),
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
    } else {
        FilledTonalButton(
            onClick = onAdd,
            shapes = pressShapes(),
            border = panelOutline(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(Res.string.gender_add_to_fsrs), style = MaterialTheme.typography.labelMedium)
        }
    }
}
