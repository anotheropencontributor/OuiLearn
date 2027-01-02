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

package app.ouilearn.ui.smallwords

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.places.Place
import app.ouilearn.core.places.PlaceReason
import app.ouilearn.core.places.PlaceTrainer
import app.ouilearn.core.places.PlaceWord
import app.ouilearn.core.places.PlacesFile
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.smallwords.SmallWordQuestion
import app.ouilearn.core.smallwords.SmallWords
import app.ouilearn.core.smallwords.WordGroup
import app.ouilearn.core.smallwords.WordKind
import app.ouilearn.core.today.TodayTile
import app.ouilearn.data.Settings
import app.ouilearn.data.SmallWordsPractice
import app.ouilearn.data.Trainer
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.CheckRow
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.ExampleTile
import app.ouilearn.ui.components.ExampleTileGrid
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FlowColumns
import app.ouilearn.ui.components.FoldRow
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LinkChips
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.NotePanel
import app.ouilearn.ui.components.NotePanelToCome
import app.ouilearn.ui.components.OptionRow
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.RewardsButton
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.SetupPage
import app.ouilearn.ui.components.SetupTitle
import app.ouilearn.ui.components.SheetTitle
import app.ouilearn.ui.components.TileAbout
import app.ouilearn.ui.components.TrainerCard
import app.ouilearn.ui.components.TrainerColumn
import app.ouilearn.ui.components.TrainerHeading
import app.ouilearn.ui.components.TrainerLayout
import app.ouilearn.ui.components.TrainerPage
import app.ouilearn.ui.components.TrainerScaffold
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.keepsScrollArrowOff
import app.ouilearn.ui.components.keptWithPage
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.quotesInFrench
import app.ouilearn.ui.components.readWhole
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.sheetEnd
import app.ouilearn.ui.components.shownTitle
import app.ouilearn.ui.components.studyToday
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.grammar.title
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.PinButton
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.conj_all_tenses
import app.ouilearn.ui.res.conj_answer_title
import app.ouilearn.ui.res.conj_fewer_tenses
import app.ouilearn.ui.res.gender_mode_infinite
import app.ouilearn.ui.res.places_cities
import app.ouilearn.ui.res.places_cities_body
import app.ouilearn.ui.res.places_how_many
import app.ouilearn.ui.res.places_intro
import app.ouilearn.ui.res.places_masculine_e
import app.ouilearn.ui.res.places_round
import app.ouilearn.ui.res.places_rule_a
import app.ouilearn.ui.res.places_rule_a_la
import app.ouilearn.ui.res.places_rule_au
import app.ouilearn.ui.res.places_rule_aux
import app.ouilearn.ui.res.places_rule_en
import app.ouilearn.ui.res.places_two_ways
import app.ouilearn.ui.res.places_two_ways_body
import app.ouilearn.ui.res.small_words_title
import app.ouilearn.ui.res.trainer_recommended
import app.ouilearn.ui.res.trainer_until_stop
import app.ouilearn.ui.res.words_all
import app.ouilearn.ui.res.words_answer_choose
import app.ouilearn.ui.res.words_answer_typing
import app.ouilearn.ui.res.words_answer_typing_help
import app.ouilearn.ui.res.words_endless_from
import app.ouilearn.ui.res.words_endless_from_groups
import app.ouilearn.ui.res.words_from
import app.ouilearn.ui.res.words_from_groups
import app.ouilearn.ui.res.words_or_one
import app.ouilearn.ui.res.words_practise
import app.ouilearn.ui.res.words_rule_of
import app.ouilearn.ui.res.words_rules
import app.ouilearn.ui.res.words_use_level
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.today.AddToDay
import kotlinx.coroutines.flow.flow
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun placesFile(): PlacesFile? {
    val container = appContainer()
    val file by produceState<PlacesFile?>(null) { value = container.content.places() }
    return file
}

/**
 * The first page of Small words: what a round will ask, one group to start at once, a sentence for the
 * day, and how to choose the word in each group. [onPractise] takes the groups to ask, or null for the ones on the card.
 */
@Composable
fun SmallWordsScreen(onBack: () -> Unit, onPractise: (words: String?, endless: Boolean) -> Unit, onOpenLink: (AppLink) -> Unit) {
    val container = appContainer()
    val file = placesFile()
    val words = smallWords()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val chosen by container.smallWordsSetup.practice.collectAsStateWithLifecycle()
    val practice = chosen ?: SmallWordsPractice()
    var changing by rememberSaveable { mutableStateOf(false) }
    var allGroups by rememberSaveable { mutableStateOf(false) }
    var explained by rememberSaveable { mutableStateOf<WordGroup?>(null) }
    // A phone has no room for a button in each tile, so there the rules are a list of their own.
    val wide = LocalWideLayout.current
    val startChosen = {
        container.smallWordsSetup.choose(practice)
        onPractise(null, practice.endless)
    }
    val leave = { if (changing) changing = false else onBack() }

    ComeInWith(ready = settings != null && file != null && words != null)
    TrainerColumn(starts = !changing, still = true) {
        TrainerScaffold(
            changing,
            topBar = {
                BackBar(stringResource(Res.string.small_words_title), leave) {
                    RewardsButton()
                    InfoButton(FeatureInfo.SmallWords)
                }
            },
        ) { padding, isChanging ->
            val s = settings ?: return@TrainerScaffold
            if (isChanging) {
                CentredColumn(padding) {
                    SetupPage(ready = true, onStart = startChosen) { Setup(practice, s.startLevel) { container.smallWordsSetup.choose(it) } }
                }
                return@TrainerScaffold
            }
            TrainerPage(
                padding,
                card = {
                    val groups = practice.groupsFor(s.startLevel)
                    TrainerCard(
                        when {
                            groups.size > NAMED -> stringResource(if (practice.endless) Res.string.words_endless_from_groups else Res.string.words_from_groups, groups.size)
                            else -> stringResource(if (practice.endless) Res.string.words_endless_from else Res.string.words_from)
                        },
                        if (practice.endless) listOf(stringResource(Res.string.trainer_until_stop)) else emptyList(),
                        onStart = startChosen,
                        onChange = { changing = true },
                        label = stringResource(Res.string.trainer_recommended, s.startLevel.name).takeIf { groups == WordGroup.startingAt(s.startLevel) },
                        parts = if (groups.size <= NAMED) groups.map { stringResource(it.title) } else emptyList(),
                        result = s.trainerResults[Trainer.SmallWords],
                    )
                },
                across = true,
                under = { AddToDay(TodayTile.SmallWords, RoutineKind.SmallWords, Modifier.padding(top = Spacing.m)) },
                choices = { layout ->
                    val order = remember(s.startLevel) { WordGroup.order(s.startLevel) }
                    val shown = if (wide || allGroups) order else order.take(ON_A_PHONE)
                    val all = if (allGroups) stringResource(Res.string.conj_fewer_tenses) else stringResource(Res.string.conj_all_tenses, order.size)
                    TrainerHeading(stringResource(Res.string.words_or_one), all.takeUnless { wide }) { allGroups = !allGroups }
                    ExampleTileGrid(
                        shown.map { group ->
                            val (french, english) = group.example
                            val name = stringResource(group.title)
                            val about = if (wide) TileAbout(stringResource(Res.string.words_rule_of, name)) { explained = group } else null
                            ExampleTile(fr(french), en(english), name, about) { onPractise(group.id, practice.endless) }
                        },
                        columns = if (layout == TrainerLayout.One) 2 else ACROSS,
                    )
                },
                worth = { layout ->
                    val today = studyToday()
                    val beside = layout != TrainerLayout.One
                    // Beside the card there is room for two, with a different word each.
                    val questions = remember(words, today, s.startLevel, beside) { words?.ofTheDay(s.startLevel, today, if (beside) 2 else 1) }
                    if (!beside) Spacer(Modifier.height(Spacing.l))
                    if (words == null || questions == null) {
                        NotePanelToCome(SENTENCE_HEIGHT)
                    } else {
                        questions.forEachIndexed { i, question ->
                            if (i > 0) Spacer(Modifier.height(Spacing.m))
                            SentencePanel(words, question, s, if (beside) Modifier.weight(1f) else Modifier)
                        }
                    }
                },
                rest = { if (!wide && file != null && words != null) HowItWorks(file.places, words, onOpenLink) },
            )
            val group = explained
            if (group != null && file != null && words != null) {
                RuleSheet(group, file.places, words, onDismiss = { explained = null }, onOpenLink = { explained = null; onOpenLink(it) }) {
                    explained = null
                    onPractise(group.id, practice.endless)
                }
            }
        }
    }
    BackHandler(enabled = changing) { leave() }
}

/** How many groups the card names. A longer list would be read by nobody. */
private const val NAMED = 4

private const val ON_A_PHONE = 4

/** A wide window has every group at once, in rows that all come out full. */
private const val ACROSS = 4

/** The groups that go together, in the order of the page. */
private val BY_KIND = WordKind.entries.map { kind -> kind to WordGroup.entries.filter { it.kind == kind } }

/** Which groups to ask, how to answer, and how many questions. */
@Composable
private fun ColumnScope.Setup(practice: SmallWordsPractice, level: Level, onChoose: (SmallWordsPractice) -> Unit) {
    val groups = practice.groupsFor(level)
    BY_KIND.forEach { (kind, those) ->
        Text(stringResource(kind.title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Spacing.s).semantics { heading() })
        those.forEach { group ->
            val checked = group in groups
            // The last one can't be unticked: a round needs one.
            CheckRow(stringResource(group.title), "${group.level.name} · ${stringResource(group.help)}", checked, enabled = !checked || groups.size > 1) { on ->
                onChoose(practice.copy(groups = if (on) groups + group else groups - group))
            }
        }
    }
    // The words of these buttons stand level with the headings, not the edges of their room to touch.
    FlowRow(Modifier.bleed(Spacing.m), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        if (groups.size < WordGroup.entries.size) {
            TextButton(onClick = { onChoose(practice.copy(groups = WordGroup.entries.toSet())) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.words_all))
            }
        }
        if (groups != WordGroup.startingAt(level)) {
            TextButton(onClick = { onChoose(practice.copy(groups = emptySet())) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.words_use_level, level.name))
            }
        }
    }
    SetupTitle(stringResource(Res.string.conj_answer_title))
    val typing = practice.typesFor(level)
    OptionRow(stringResource(Res.string.words_answer_choose), null, selected = !typing) { onChoose(practice.copy(typing = false)) }
    OptionRow(stringResource(Res.string.words_answer_typing), stringResource(Res.string.words_answer_typing_help), selected = typing) { onChoose(practice.copy(typing = true)) }
    SetupTitle(stringResource(Res.string.places_how_many))
    listOf(false, true).forEach { endless ->
        OptionRow(lengthName(endless), null, selected = endless == practice.endless) { onChoose(practice.copy(endless = endless)) }
    }
}

@Composable
private fun lengthName(endless: Boolean) = stringResource(if (endless) Res.string.gender_mode_infinite else Res.string.places_round)

/** About how high the panel of a sentence is. */
private val SENTENCE_HEIGHT = 112.dp

/** One sentence, what it means, and why its small word is the right one. */
@Composable
private fun SentencePanel(words: SmallWords, question: SmallWordQuestion, settings: Settings, modifier: Modifier) {
    val container = appContainer()
    val page = notePages(words)(question)
    NotePanel(
        modifier = modifier,
        french = { FrenchText(marked(question), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true) },
        onListen = { container.speaker.speak(question.sentence, settings) },
        pin = if (page == null) null else { { PinButton(question.sentence, en(question.english) + "\n" + whyOf(words, question), page) } },
    ) {
        Text(en(question.english), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(quotesInFrench(whyOf(words, question)), style = MaterialTheme.typography.bodyMedium)
    }
}

/** The sentence of [question], with the small word standing out. */
@Composable
private fun marked(question: SmallWordQuestion): AnnotatedString =
    if (question is SmallWordQuestion.Gap) filledSentence(question, question.answer) else AnnotatedString(fr(question.sentence))

/** How many sentences show what a group is about. */
private const val SENTENCES = 3

/** How to choose the word in each group, folded, with sentences and the pages that say more. */
@Composable
private fun ColumnScope.HowItWorks(places: List<Place>, words: SmallWords, onOpenLink: (AppLink) -> Unit) {
    val pages = pagesOn()
    // The two groups on countries have one rule between them.
    val sorted = remember { WordGroup.entries.groupBy { it.rule }.values.sortedBy { it.first().kind } }
    Spacer(Modifier.height(Spacing.xl))
    GroupHeading(stringResource(Res.string.words_rules))
    sorted.forEach { groups ->
        val group = groups.first()
        var open by rememberSaveable { mutableStateOf(false) }
        FoldRow(null, stringResource(group.title), open, { open = !open }, detail = stringResource(group.help)) {
            HowOneWorks(group, places, words, groups.flatMap { pages[it].orEmpty() }.distinct(), onOpenLink)
        }
    }
}

@Composable
private fun HowOneWorks(group: WordGroup, places: List<Place>, words: SmallWords, links: List<AppLink>, onOpenLink: (AppLink) -> Unit) {
    if (group.countries) {
        Rules(places)
    } else {
        RuleLines(stringResource(group.rule))
        words.examples(group, SENTENCES).forEach { example ->
            Column {
                FrenchText(marked(example), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true)
                Text(en(example.english), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (links.isNotEmpty()) LinkChips(links, onOpenLink)
}

/** The lines of a [rule], each of which says when a word is used and, after a bar, shows it. */
@Composable
private fun RuleLines(rule: String) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val beside = maxWidth >= LINE_WIDTH * readingScale()
    Column(verticalArrangement = Arrangement.spacedBy(if (beside) Spacing.s else Spacing.m)) {
        rule.lines().forEach { line ->
            val says = @Composable { Text(line.substringBefore('|'), style = MaterialTheme.typography.bodyMedium) }
            val shows = @Composable { FrenchText(line.substringAfter('|'), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true) }
            if (beside) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
                    Box(Modifier.weight(1f).alignByBaseline()) { says() }
                    Box(Modifier.weight(1f).alignByBaseline()) { shows() }
                }
            } else {
                Column { says(); shows() }
            }
        }
    }
}

/** From this width an example stands beside what it shows. */
private val LINE_WIDTH = 480.dp

/**
 * How to choose the word in one [group], over the page. In a round there is no [onPractise], and the page
 * on the grammar [point] of the question comes before the others.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RuleSheet(group: WordGroup, places: List<Place>, words: SmallWords, onDismiss: () -> Unit, onOpenLink: (AppLink) -> Unit, point: String? = null, onPractise: (() -> Unit)? = null) {
    val scroll = rememberScrollState()
    val content = appContainer().content
    val french = frenchUi()
    val grammar by produceState<GrammarPoint?>(null, point) { value = point?.let { content.grammarPoints().point(it) } }
    val links = listOfNotNull(grammar?.let { AppLink(LinkKind.Grammar, it.id, it.title(french)) }) + pagesOn()[group].orEmpty()
    AppSheet(onDismissRequest = onDismiss, title = stringResource(group.title), fullHeight = true) {
        ScrollCueBox(scroll, MaterialTheme.colorScheme.surfaceContainerLow, Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(scroll).padding(start = Spacing.xl, end = Spacing.xl, bottom = sheetEnd()),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                SheetTitle()
                HowOneWorks(group, places, words, links, onOpenLink)
                if (onPractise != null) {
                    Button(onPractise, modifier = Modifier.heightIn(min = 48.dp).keepsScrollArrowOff(), shapes = pressShapes()) { Text(stringResource(Res.string.words_practise), textAlign = TextAlign.Center) }
                }
            }
        }
    }
}

/** The lessons and the common mistakes that lead to each group. */
@Composable
private fun pagesOn(): Map<WordGroup, List<AppLink>> {
    val french = frenchUi()
    val lessons = keptWithPage("words-lessons", emptyList<Lesson>()) { data -> flow { emit(data.content.lessons().lessons) } }
    val mistakes = keptWithPage("words-mistakes", emptyList<Mistake>()) { data -> flow { emit(data.content.mistakes().mistakes) } }
    val slips = mistakes.map { it to AppLink(LinkKind.Mistake, it.id, it.shownTitle(), asWritten = true) }
    return remember(lessons, slips, french) {
        val taught = lessons.map { it.practice to AppLink(LinkKind.Lesson, it.id, it.title(french)) } + slips.map { (mistake, link) -> mistake.practice to link }
        WordGroup.entries.associateWith { group -> taught.filter { (practice, _) -> practice.wordChoices.any { it.group == group } }.map { it.second } }
    }
}

/** The narrowest a rule gets beside another. */
private val RULE_WIDTH = 300.dp

/** How many countries show a rule. */
private const val EXAMPLES = 5

/** Which word goes with which country, with examples a beginner knows first. */
@Composable
private fun Rules(places: List<Place>) {
    val byLevel = remember(places) { places.sortedBy { it.level } }
    fun shown(word: PlaceWord): List<Place> {
        val all = byLevel.filter { it.to == word }
        // One that starts with a vowel although it is masculine, or that has no article, shows what the rule covers.
        val vowel = if (word == PlaceWord.En) all.firstOrNull { PlaceTrainer.reason(it) == PlaceReason.Vowel } else null
        return (all.filter { it != vowel }.take(EXAMPLES - if (vowel == null) 0 else 1) + listOfNotNull(vowel))
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Text(stringResource(Res.string.places_intro), style = MaterialTheme.typography.bodyLarge)
        FlowColumns(minWidth = RULE_WIDTH, most = 3, gap = Spacing.m, spacing = Spacing.m) {
            part { Rule("en", "de, d’", Res.string.places_rule_en, shown(PlaceWord.En)) }
            part { Rule("au", "du", Res.string.places_rule_au, shown(PlaceWord.Au)) }
            part { Rule("aux", "des", Res.string.places_rule_aux, shown(PlaceWord.Aux)) }
            part { Rule("à", "de, d’", Res.string.places_rule_a, shown(PlaceWord.A)) }
            part { Rule("à la", "de la", Res.string.places_rule_a_la, shown(PlaceWord.ALa)) }
        }
        FlowColumns(minWidth = RULE_WIDTH, most = 3, gap = Spacing.xxl, spacing = Spacing.m) {
            part {
                val list = byLevel.filter { PlaceTrainer.reason(it) == PlaceReason.MasculineInE }.joinToString(", ") { it.withArticle }
                Section(Res.string.places_masculine_e) { FrenchText(list, ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true) }
            }
            part { Section(Res.string.places_two_ways) { Text(stringResource(Res.string.places_two_ways_body), style = MaterialTheme.typography.bodyMedium) } }
            part { Section(Res.string.places_cities) { Text(stringResource(Res.string.places_cities_body), style = MaterialTheme.typography.bodyMedium) } }
        }
    }
}

@Composable
private fun Section(title: StringResource, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.semantics { heading() })
        content()
    }
}

/** The word for in and to, the one for from, what they go with, and countries that show it. */
@Composable
private fun Rule(to: String, from: String, what: StringResource, places: List<Place>) {
    Panel(Modifier.fillMaxWidth().readWhole()) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(saidInFrench("$to · $from"), style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current), fontWeight = FontWeight.Medium)
            Text(stringResource(what), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FrenchText(places.joinToString(", ") { it.to.before(it.name) }, ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true)
        }
    }
}
