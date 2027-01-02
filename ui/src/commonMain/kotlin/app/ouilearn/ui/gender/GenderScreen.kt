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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Entry
import app.ouilearn.core.deck.EntryType
import app.ouilearn.core.deck.Gender
import app.ouilearn.core.deck.Level
import app.ouilearn.core.gender.DayEnding
import app.ouilearn.core.gender.EndingRule
import app.ouilearn.core.gender.GenderFile
import app.ouilearn.core.gender.GenderQuestion
import app.ouilearn.core.gender.GenderTrainer
import app.ouilearn.core.gender.NounGender
import app.ouilearn.core.gender.Strength
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.data.DeckRepository
import app.ouilearn.data.GenderPractice
import app.ouilearn.data.NotePage
import app.ouilearn.data.Settings
import app.ouilearn.data.Trainer
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FlowColumns
import app.ouilearn.ui.components.FrenchHeading
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.NotePanel
import app.ouilearn.ui.components.NotePanelToCome
import app.ouilearn.ui.components.OptionRow
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.SetupPage
import app.ouilearn.ui.components.SetupTitle
import app.ouilearn.ui.components.SheetTitle
import app.ouilearn.ui.components.SwitchOption
import app.ouilearn.ui.components.Tag
import app.ouilearn.ui.components.TrainerCard
import app.ouilearn.ui.components.TrainerChoice
import app.ouilearn.ui.components.TrainerChoices
import app.ouilearn.ui.components.TrainerColumn
import app.ouilearn.ui.components.TrainerHeading
import app.ouilearn.ui.components.TrainerLayout
import app.ouilearn.ui.components.TrainerPage
import app.ouilearn.ui.components.TrainerScaffold
import app.ouilearn.ui.components.WholeText
import app.ouilearn.ui.components.WindowSize
import app.ouilearn.ui.components.WrappingRow
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.detailLine
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.headlineMargins
import app.ouilearn.ui.components.middleDrop
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.quotesInFrench
import app.ouilearn.ui.components.readWhole
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.sheetEnd
import app.ouilearn.ui.components.slidIn
import app.ouilearn.ui.components.studyToday
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.PinButton
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.gender_add_rule_to_fsrs
import app.ouilearn.ui.res.gender_add_to_fsrs
import app.ouilearn.ui.res.gender_always
import app.ouilearn.ui.res.gender_browse_ending
import app.ouilearn.ui.res.gender_change_nouns
import app.ouilearn.ui.res.gender_doubles
import app.ouilearn.ui.res.gender_doubles_body
import app.ouilearn.ui.res.gender_elision
import app.ouilearn.ui.res.gender_elision_body
import app.ouilearn.ui.res.gender_ending_always_f
import app.ouilearn.ui.res.gender_ending_always_m
import app.ouilearn.ui.res.gender_ending_today
import app.ouilearn.ui.res.gender_ending_usually_f
import app.ouilearn.ui.res.gender_ending_usually_m
import app.ouilearn.ui.res.gender_ending_words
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
import app.ouilearn.ui.res.gender_round_questions
import app.ouilearn.ui.res.gender_sheet_exceptions
import app.ouilearn.ui.res.gender_sheet_words
import app.ouilearn.ui.res.gender_some_exceptions
import app.ouilearn.ui.res.gender_title
import app.ouilearn.ui.res.gender_usually
import app.ouilearn.ui.res.gender_verb_compounds
import app.ouilearn.ui.res.gender_verb_compounds_body
import app.ouilearn.ui.res.settings_gender_advanced
import app.ouilearn.ui.res.settings_gender_advanced_help
import app.ouilearn.ui.res.trainer_or_one
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun genderFile(): GenderFile? {
    val container = appContainer()
    val file by produceState<GenderFile?>(null) { value = container.content.genderFile() }
    return file
}

internal suspend fun addEndingRuleToFsrs(container: AppServices, rule: EndingRule) {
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
    withContext(NonCancellable) {
        // A card that is there may have been changed since, so it stays as it is.
        if (container.deck.get(entry.id) == null) container.deck.own.save(entry)
        container.study.prioritise(entry.id)
    }
}

/** The cards for the lesson's own words: the exceptions, and the words that change meaning with their gender. */
@Composable
internal fun lessonNounCards(file: GenderFile?, inQueue: Set<String>): Map<Pair<String, NounGender>, String> {
    val container = appContainer()
    // Read again as cards join the queue: a word added from here has a card from then on.
    val cards by produceState(emptyMap<Pair<String, NounGender>, String>(), file, inQueue) {
        if (file == null) return@produceState
        container.deckReady.first { it }
        val terms = file.endings.flatMap { rule -> rule.exceptions.map { it.term } } + file.doubles.map { it.term }
        value = container.deck.trainers.nounCards(terms)
    }
    return cards
}

/** The level of each exception's card, or null until the decks are read. */
@Composable
internal fun exceptionLevels(file: GenderFile?): Map<Pair<String, NounGender>, Level>? {
    val container = appContainer()
    val levels by produceState<Map<Pair<String, NounGender>, Level>?>(null, file) {
        if (file == null) return@produceState
        container.deckReady.first { it }
        value = container.deck.trainers.nounLevels(file.endings.flatMap { rule -> rule.exceptions.map { it.term } })
    }
    return levels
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

/**
 * Le or la: what to practise, an ending a day, and the lesson with every ending that gives the gender
 * away, its exceptions, and the words that change meaning.
 */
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
    // Every noun by the ending it follows, ready before the sheet of an ending asks for its own.
    val nouns by produceState<Map<String, List<GenderQuestion>>?>(null, settings?.region, file, advanced) {
        val s = settings ?: return@produceState
        if (file == null) return@produceState
        container.deckReady.first { it }
        val all = container.deck.trainers.allGenderWords(s)
        value = withContext(Dispatchers.Default) {
            // The C1 and C2 nouns come with the rarer exceptions, so the sheet matches the lesson.
            all.filter { advanced || it.level < Level.C1 }
                .groupBy { q -> GenderTrainer.hint(file, q.term, q.gender)?.takeIf { it.follows }?.rule?.ending.orEmpty() }
        }
    }
    val nounCards = lessonNounCards(bundled, inQueue)
    val levels = exceptionLevels(bundled)
    val chosen by container.genderSetup.practice.collectAsStateWithLifecycle()
    val totals by container.activityProgress.totals.collectAsStateWithLifecycle()
    val practised = chosen != null || totals.genderRight > 0
    val practice = chosen ?: GenderPractice.default(practised)
    var changing by rememberSaveable { mutableStateOf(false) }
    var browsingEnding by rememberSaveable { mutableStateOf<String?>(null) }
    var addedRules by rememberSaveable { mutableStateOf("") }
    val addedRuleSet = remember(addedRules) { addedRules.split(',').filter { it.isNotEmpty() }.toSet() }

    val start = { which: GenderPractice -> onPractise(which == GenderPractice.Infinite, which == GenderPractice.Endings) }
    val startChosen = {
        container.genderSetup.choose(practice)
        start(practice)
    }
    val leave = { if (changing) changing = false else onBack() }

    ComeInWith(ready = settings != null && file != null)
    TrainerColumn(starts = !changing, still = true) {
        TrainerScaffold(
            changing,
            topBar = {
                BackBar(stringResource(Res.string.gender_title), leave) {
                    app.ouilearn.ui.components.RewardsButton()
                    InfoButton(FeatureInfo.Gender)
                }
            },
        ) { padding, isChanging ->
            val s = settings ?: return@TrainerScaffold
            if (isChanging) {
                CentredColumn(padding) {
                    SetupPage(ready = true, onStart = startChosen) {
                        SetupTitle(stringResource(Res.string.gender_mode_title))
                        GenderPractice.entries.forEach { which ->
                            OptionRow(practiceName(which), practiceHelp(which), selected = which == practice) { container.genderSetup.choose(which) }
                        }
                        SetupTitle(stringResource(Res.string.gender_change_nouns))
                        SwitchOption(stringResource(Res.string.settings_gender_advanced), stringResource(Res.string.settings_gender_advanced_help), advanced) { on ->
                            container.scope.launch { container.settings.update { it.copy(genderAdvancedExceptions = on) } }
                        }
                    }
                }
                return@TrainerScaffold
            }
            // Kept above the page's layouts: a turned device goes on with all of them, and at its place.
            val endingsShown = rememberSaveable { mutableIntStateOf(0) }
            TrainerPage(
                padding,
                card = {
                    TrainerCard(
                        when (practice) {
                            GenderPractice.Round -> detailLine(s.startLevel.name, stringResource(Res.string.gender_round_questions))
                            GenderPractice.Infinite -> detailLine(s.startLevel.name, practiceName(practice))
                            GenderPractice.Endings -> practiceName(practice)
                        },
                        if (practice == GenderPractice.Endings) listOf(practiceHelp(practice)) else emptyList(),
                        onStart = startChosen,
                        onChange = { changing = true },
                        result = s.trainerResults[Trainer.Gender],
                    )
                },
                choices = {
                    // The one on the card above isn't offered a second time.
                    TrainerHeading(stringResource(Res.string.trainer_or_one))
                    TrainerChoices((GenderPractice.entries - practice).map { which -> TrainerChoice(practiceName(which), practiceHelp(which)) { start(which) } })
                },
                few = true,
                worth = { layout ->
                    val today = studyToday()
                    // The examples need the nouns from B1 only, so a beginner's panel doesn't wait for them.
                    val examples = nouns ?: if (s.startLevel < Level.B1) emptyMap() else null
                    val ending = remember(file, levels, s.startLevel, today, examples) {
                        if (file == null || levels == null || examples == null) null else GenderTrainer.endingOfTheDay(file, today, s.startLevel, levels, examples)
                    }
                    if (ending != null) {
                        val rule = ending.rule
                        TrainerHeading(stringResource(Res.string.gender_ending_today), stringResource(Res.string.gender_ending_words)) { browsingEnding = rule.ending }
                        EndingPanel(ending, s)
                    } else if (file == null || levels == null || examples == null) {
                        TrainerHeading(stringResource(Res.string.gender_ending_today), stringResource(Res.string.gender_ending_words), waiting = true)
                        NotePanelToCome(ENDING_HEIGHT)
                    }
                    if (layout != TrainerLayout.One && file != null) EndingsIntro(Modifier.padding(top = Spacing.l))
                },
                rest = { layout -> if (file != null) Endings(file, layout, endingsShown) { browsingEnding = it } },
            )
        }
    }
    app.ouilearn.ui.platform.BackHandler(enabled = changing) { leave() }

    val selectedRule = file?.endings?.firstOrNull { it.ending == browsingEnding }
    if (selectedRule != null) {
        val ruleAdded = selectedRule.ending in addedRuleSet || DeckRepository.endingRuleId(selectedRule.ending) in inQueue
        AppSheet(onDismissRequest = { browsingEnding = null }, title = "-${selectedRule.ending}", heading = { EndingHeading(selectedRule) }, size = WindowSize.Compact, margin = 16.dp) {
            EndingBrowseSheet(
                rule = selectedRule,
                words = nouns?.get(selectedRule.ending).orEmpty(),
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

@Composable
private fun practiceName(practice: GenderPractice) = stringResource(
    when (practice) {
        GenderPractice.Infinite -> Res.string.gender_mode_infinite
        GenderPractice.Round -> Res.string.gender_mode_round
        GenderPractice.Endings -> Res.string.gender_mode_endings
    },
)

@Composable
private fun practiceHelp(practice: GenderPractice) = stringResource(
    when (practice) {
        GenderPractice.Infinite -> Res.string.gender_mode_infinite_help
        GenderPractice.Round -> Res.string.gender_mode_round_help
        GenderPractice.Endings -> Res.string.gender_mode_endings_help
    },
)

/** About how high the panel of an ending is. */
private val ENDING_HEIGHT = 152.dp

/** One ending with its nouns and exceptions near the learner's level. The speaker reads them all. */
@Composable
private fun EndingPanel(ending: DayEnding, settings: Settings) {
    val rule = ending.rule
    val container = appContainer()
    val examples = rule.examples.map { GenderTrainer.withArticle(it, rule.gender) }
    val exceptions = rule.exceptions.map { GenderTrainer.withArticle(it.term, it.gender) }
    val style = ExampleStyle.copy(fontFamily = LocalCardFont.current)
    val gender = stringResource(
        when {
            rule.gender == NounGender.Masculine && rule.strength == Strength.Always -> Res.string.gender_ending_always_m
            rule.gender == NounGender.Masculine -> Res.string.gender_ending_usually_m
            rule.strength == Strength.Always -> Res.string.gender_ending_always_f
            else -> Res.string.gender_ending_usually_f
        },
    )
    val exceptionsLabel = stringResource(if (ending.all) Res.string.gender_sheet_exceptions else Res.string.gender_some_exceptions)
    NotePanel(
        french = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.m), itemVerticalAlignment = Alignment.CenterVertically) {
                Text(saidInFrench("-${rule.ending}"), style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current))
                Text(gender, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        onListen = { container.speaker.speak((examples + exceptions).joinToString(". "), settings) },
        pin = {
            val kept = listOf(gender, examples.joinToString(", "), "", exceptionsLabel, exceptions.joinToString(", "))
            PinButton("-${rule.ending}", kept.joinToString("\n"), NotePage(NoteLinkKind.Ending, rule.ending))
        },
    ) {
        FrenchHeading(rule.examples.joinToString(", ") { inOneLine(it, rule.gender) }, style)
        Text(
            exceptionsLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.s),
        )
        FrenchHeading(rule.exceptions.joinToString(", ") { inOneLine(it.term, it.gender) }, style.copy(color = MaterialTheme.colorScheme.primary))
    }
}

/** The narrowest a column of the texts under the endings gets. */
private val TEXT_WIDTH = 440.dp

/** Every ending, the nouns made from a verb, the words with two genders, and what hides a gender. */
@Composable
private fun Endings(file: GenderFile, layout: TrainerLayout, howMany: MutableIntState, onBrowse: (String) -> Unit) {
    val french = frenchUi()
    val columns = layout != TrainerLayout.One
    val across = when (layout) {
        TrainerLayout.One -> 1
        TrainerLayout.Two -> 2
        TrainerLayout.Large -> 4
    }
    // All of them at once would hold the page up as it slides in, so they wait for that and then come a
    // few in each frame, from the top. Back on the page they are all there, or it would lose its place.
    var shown by howMany
    val rules = remember(file) { file.endings.groupBy { it.gender } }
    val feminine = rules[NounGender.Feminine].orEmpty()
    val masculine = rules[NounGender.Masculine].orEmpty()
    val rows = feminine.size + masculine.size
    val slidIn = slidIn()
    LaunchedEffect(slidIn) {
        while (slidIn && shown < rows + file.doubles.size) {
            withFrameNanos {}
            shown += 2 * across
        }
        if (slidIn) shown = Int.MAX_VALUE
    }
    @Composable
    fun Rules(title: StringResource, rules: List<EndingRule>) {
        Column(Modifier.readWhole(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Section(stringResource(title))
            rules.chunked(across).forEach { row ->
                if (across == 1) {
                    // Not the list, which is a new one each time and would make every row again as more come in.
                    val rule = row.single()
                    RuleRow(rule, Modifier.fillMaxWidth(), onClick = { onBrowse(rule.ending) })
                    return@forEach
                }
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { rule -> RuleRow(rule, Modifier.weight(1f).fillMaxHeight(), onClick = { onBrowse(rule.ending) }) }
                    repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    Column(Modifier.padding(top = if (columns) 0.dp else Spacing.xl).widthIn(max = if (columns) Dp.Unspecified else ReadableWidth * readingScale()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Two columns have it at the foot of the second.
        if (!columns) EndingsIntro()
        Rules(Res.string.gender_feminine_endings, feminine.take(shown))
        if (shown > feminine.size) Rules(Res.string.gender_masculine_endings, masculine.take(shown - feminine.size))
        if (shown < rows) return@Column

        FlowColumns(minWidth = TEXT_WIDTH, most = 3, gap = Spacing.xxl, spacing = 12.dp) {
            part(keptWithNext = true) { Section(stringResource(Res.string.gender_verb_compounds)) }
            part { Text(stringResource(Res.string.gender_verb_compounds_body), style = MaterialTheme.typography.bodyMedium) }

            part(keptWithNext = true) { Section(stringResource(Res.string.gender_doubles)) }
            part { Text(stringResource(Res.string.gender_doubles_body), style = MaterialTheme.typography.bodyMedium) }
            file.doubles.take(shown - rows).forEach { d ->
                part(keptWithNext = true) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(saidInFrench("le ${d.term} · ${if (french) fr(d.masculine.fr) else en(d.masculine.en)}", "le ${d.term}"), style = MaterialTheme.typography.bodyLarge)
                        Text(saidInFrench("la ${d.term} · ${if (french) fr(d.feminine.fr) else en(d.feminine.en)}", "la ${d.term}"), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                part { HorizontalDivider() }
            }
            if (shown < rows + file.doubles.size) return@FlowColumns

            part(keptWithNext = true) { Section(stringResource(Res.string.gender_elision)) }
            part { Text(stringResource(Res.string.gender_elision_body), style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun EndingsIntro(modifier: Modifier = Modifier) {
    Text(stringResource(Res.string.gender_intro), style = MaterialTheme.typography.bodyLarge, modifier = modifier.widthIn(max = ReadableWidth * readingScale()))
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
private fun RuleRow(rule: EndingRule, modifier: Modifier, onClick: () -> Unit) {
    val browse = stringResource(Res.string.gender_browse_ending)
    Panel(onClick = onClick, modifier = modifier.semantics { onClick(label = browse, action = null) }) {
        val margins = headlineMargins()
        Row(
            Modifier.fillMaxHeight().padding(margins),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // From the top in a card that the one beside it makes taller, with the arrows level.
            Column(Modifier.weight(1f).align(Alignment.Top), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                WrappingRow(gap = 12.dp, between = 0.dp) {
                    Text(saidInFrench("-${rule.ending}"), style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current), fontWeight = FontWeight.Medium)
                    Text(
                        stringResource(if (rule.strength == Strength.Always) Res.string.gender_always else Res.string.gender_usually),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                WholeText(saidInFrench(rule.examples.joinToString(", ") { inOneLine(it, rule.gender) }), MaterialTheme.typography.bodyLarge)
                rule.note?.let { note ->
                    // English with French words in it, so it is spaced as French is.
                    Text(quotesInFrench(fr(if (frenchUi()) note.fr else note.en)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (rule.exceptions.isNotEmpty()) {
                    val exceptions = rule.exceptions.joinToString(", ") { inOneLine(it.term, it.gender) }
                    WholeText(
                        saidInFrench(stringResource(Res.string.gender_exceptions, exceptions), exceptions),
                        MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.primary),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.offset(y = margins.middleDrop)) { app.ouilearn.ui.components.Chevron() }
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = sheetEnd()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SheetTitle()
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
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                    )
                }
                items(rule.exceptions, key = { "ex-${it.term}" }) { ex ->
                    val cardId = cards[ex.term to ex.gender]
                    val queued = (cardId != null && cardId in inQueue) || ex.term in addedExceptions
                    val meaning = if (french) ex.fr else ex.en
                    ListItem(
                        content = {
                            NounToAdd(fr(GenderTrainer.withArticle(ex.term, ex.gender)), fr(meaning), queued) {
                                addedExceptionsRaw = (addedExceptions + ex.term).joinToString("\n")
                                onAddException(ex.term, ex.gender, ex.en)
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = if (cardId != null) Modifier.clickable(role = Role.Button) { onOpenEntry(cardId) } else Modifier,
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
                    content = { NounToAdd(fr(GenderTrainer.withArticle(word.term, word.gender)), en(word.meaning), queued) { onAddWord(word.id) } },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable(role = Role.Button) { onOpenEntry(word.id) },
                )
                HorizontalDivider()
            }
        }
    }
}

/** An ending, the gender it gives, and how surely. */
@Composable
private fun EndingHeading(rule: EndingRule) {
    FlowRow(itemVerticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            saidInFrench("-${rule.ending}"),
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
}

/** A noun and its [meaning] with **Add** beside them, or under them where large text would break the noun in two. */
@Composable
private fun NounToAdd(noun: String, meaning: String, queued: Boolean, onAdd: () -> Unit) {
    EndOrUnder(end = { QueueButton(queued, onAdd) }) {
        Column {
            Text(saidInFrench(noun))
            if (meaning.isNotBlank()) {
                Text(
                    meaning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
