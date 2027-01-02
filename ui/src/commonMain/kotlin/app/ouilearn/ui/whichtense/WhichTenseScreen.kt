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

package app.ouilearn.ui.whichtense

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Level
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.core.routine.RoutineKind
import app.ouilearn.core.today.TodayTile
import app.ouilearn.core.whichtense.TenseGroup
import app.ouilearn.core.whichtense.TenseKind
import app.ouilearn.core.whichtense.TenseQuestion
import app.ouilearn.core.whichtense.WhichTense
import app.ouilearn.data.NotePage
import app.ouilearn.data.Settings
import app.ouilearn.data.TenseAnswering
import app.ouilearn.data.Trainer
import app.ouilearn.data.WhichTensePractice
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.AppSheet
import app.ouilearn.ui.components.CentredColumn
import app.ouilearn.ui.components.CheckRow
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.ExampleTile
import app.ouilearn.ui.components.ExampleTileGrid
import app.ouilearn.ui.components.FeatureInfo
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
import app.ouilearn.ui.components.PageRow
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
import app.ouilearn.ui.components.sheetEnd
import app.ouilearn.ui.components.shownTitle
import app.ouilearn.ui.components.studyToday
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.grammar.title
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.notes.NoteAction
import app.ouilearn.ui.notes.NotesOnPage
import app.ouilearn.ui.notes.PinButton
import app.ouilearn.ui.notes.rememberNoteWriter
import app.ouilearn.ui.platform.BackHandler
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.compare_tenses_line
import app.ouilearn.ui.res.compare_tenses_title
import app.ouilearn.ui.res.conj_all_tenses
import app.ouilearn.ui.res.conj_answer_choose
import app.ouilearn.ui.res.conj_answer_title
import app.ouilearn.ui.res.conj_answer_typing
import app.ouilearn.ui.res.conj_fewer_tenses
import app.ouilearn.ui.res.gender_mode_infinite
import app.ouilearn.ui.res.note_write
import app.ouilearn.ui.res.places_how_many
import app.ouilearn.ui.res.trainer_recommended
import app.ouilearn.ui.res.trainer_until_stop
import app.ouilearn.ui.res.which_tense_answer_choose
import app.ouilearn.ui.res.which_tense_answer_then_help
import app.ouilearn.ui.res.which_tense_from
import app.ouilearn.ui.res.which_tense_from_groups
import app.ouilearn.ui.res.which_tense_how
import app.ouilearn.ui.res.which_tense_practise
import app.ouilearn.ui.res.which_tense_round
import app.ouilearn.ui.res.which_tense_title
import app.ouilearn.ui.res.words_all
import app.ouilearn.ui.res.words_endless_from
import app.ouilearn.ui.res.words_endless_from_groups
import app.ouilearn.ui.res.words_or_one
import app.ouilearn.ui.res.words_rule_of
import app.ouilearn.ui.res.words_use_level
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import app.ouilearn.ui.today.AddToDay
import kotlinx.coroutines.flow.flow
import org.jetbrains.compose.resources.stringResource

/** How many contrasts the card names. A longer list would be read by nobody. */
private const val NAMED = 3

private const val ON_A_PHONE = 4

/** About how high the panel of a sentence is. */
private val SENTENCE_HEIGHT = 112.dp

/** How many answers show how to choose in a group. */
private const val ANSWERS = 4

/**
 * The first page of Which tense?: what a round will ask, one contrast to start at once, a sentence for the
 * day, and how to choose the tense in each. [onPractise] takes the contrasts to ask, or null for the ones on
 * the card. With [open], the page shows how to choose in that contrast as it opens.
 */
@Composable
fun WhichTenseScreen(open: String?, onBack: () -> Unit, onPractise: (groups: String?, endless: Boolean) -> Unit, onOpenLink: (AppLink) -> Unit, onOpenNote: (Any) -> Unit) {
    val container = appContainer()
    val tenses = whichTense()
    val settings by container.settings.settings.collectAsStateWithLifecycle(null)
    val setup = container.whichTenseSetup
    val chosen by setup.practice.collectAsStateWithLifecycle()
    val practice = chosen ?: WhichTensePractice()
    var changing by rememberSaveable { mutableStateOf(false) }
    var allGroups by rememberSaveable { mutableStateOf(false) }
    var explained by rememberSaveable { mutableStateOf(TenseGroup.of(open)) }
    // A phone has no room for a button in each tile, so there the rules are a list of their own.
    val wide = LocalWideLayout.current
    val startChosen = {
        setup.choose(practice)
        onPractise(null, practice.endless)
    }
    val leave = { if (changing) changing = false else onBack() }

    ComeInWith(ready = settings != null && tenses != null)
    TrainerColumn(starts = !changing, still = true) {
        TrainerScaffold(
            changing,
            topBar = {
                BackBar(stringResource(Res.string.which_tense_title), leave) {
                    RewardsButton()
                    InfoButton(FeatureInfo.WhichTense)
                }
            },
        ) { padding, isChanging ->
            val s = settings ?: return@TrainerScaffold
            if (isChanging) {
                CentredColumn(padding) {
                    SetupPage(ready = true, onStart = startChosen) { Setup(practice, s.startLevel) { setup.choose(it) } }
                }
                return@TrainerScaffold
            }
            TrainerPage(
                padding,
                card = {
                    val groups = practice.groupsFor(s.startLevel)
                    TrainerCard(
                        when {
                            groups.size > NAMED -> stringResource(if (practice.endless) Res.string.words_endless_from_groups else Res.string.which_tense_from_groups, groups.size)
                            else -> stringResource(if (practice.endless) Res.string.words_endless_from else Res.string.which_tense_from)
                        },
                        if (practice.endless) listOf(stringResource(Res.string.trainer_until_stop)) else emptyList(),
                        onStart = startChosen,
                        onChange = { changing = true },
                        label = stringResource(Res.string.trainer_recommended, s.startLevel.name).takeIf { groups == TenseGroup.startingAt(s.startLevel) },
                        parts = if (groups.size <= NAMED) groups.map { stringResource(it.title) } else emptyList(),
                        result = s.trainerResults[Trainer.WhichTense],
                    )
                },
                across = true,
                choices = { layout ->
                    AddToDay(TodayTile.WhichTense, RoutineKind.WhichTense, Modifier.padding(top = Spacing.m))
                    val start = { group: TenseGroup -> onPractise(group.id, practice.endless) }
                    if (wide) {
                        BY_KIND.forEach { (kind, groups) ->
                            TrainerHeading(stringResource(kind.title))
                            Groups(groups, if (layout == TrainerLayout.Large) kind.across else 2, about = { explained = it }, onStart = start)
                        }
                    } else {
                        val order = remember(s.startLevel) { TenseGroup.order(s.startLevel) }
                        val all = if (allGroups) stringResource(Res.string.conj_fewer_tenses) else stringResource(Res.string.conj_all_tenses, order.size)
                        TrainerHeading(stringResource(Res.string.words_or_one), all) { allGroups = !allGroups }
                        Groups(if (allGroups) order else order.take(ON_A_PHONE), 2, about = null, onStart = start)
                    }
                    Spacer(Modifier.height(Spacing.m))
                    PageRow(
                        Icons.Outlined.Timeline,
                        stringResource(Res.string.compare_tenses_title),
                        { onOpenLink(AppLink(LinkKind.CompareTenses, "", "")) },
                        detail = stringResource(Res.string.compare_tenses_line),
                        frenchDetail = true,
                    )
                },
                worth = { layout ->
                    val today = studyToday()
                    val question = remember(tenses, today, s.startLevel) { tenses?.ofTheDay(s.startLevel, today) }
                    if (layout == TrainerLayout.One) Spacer(Modifier.height(Spacing.m))
                    if (tenses == null || question == null) {
                        NotePanelToCome(SENTENCE_HEIGHT)
                    } else {
                        SentencePanel(tenses, question, s, if (layout == TrainerLayout.One) Modifier else Modifier.weight(1f))
                    }
                },
                rest = { if (!wide && tenses != null) HowItWorks(tenses, onOpenLink, onOpenNote) },
            )
            val group = explained
            if (group != null && tenses != null) {
                GroupSheet(group, tenses, onDismiss = { explained = null }, onOpenLink = { explained = null; onOpenLink(it) }, onOpenNote = { explained = null; onOpenNote(it) }) {
                    explained = null
                    onPractise(group.id, practice.endless)
                }
            }
        }
    }
    BackHandler(enabled = changing) { leave() }
}

/** How many tiles of a kind stand side by side in a large window, so that every row comes out full. */
private val TenseKind.across: Int
    get() = when (this) {
        TenseKind.Past -> 3
        TenseKind.Future, TenseKind.Subjunctive -> 4
        TenseKind.If -> 2
    }

@Composable
private fun Groups(groups: List<TenseGroup>, columns: Int, about: ((TenseGroup) -> Unit)?, onStart: (TenseGroup) -> Unit) = ExampleTileGrid(
    groups.map { group ->
        val (french, english) = group.example
        val name = stringResource(group.title)
        ExampleTile(fr(french), en(english), name, about?.let { TileAbout(stringResource(Res.string.words_rule_of, name)) { it(group) } }) { onStart(group) }
    },
    columns = columns,
)

/** Which contrasts to ask, how to answer, and how many questions. */
@Composable
private fun ColumnScope.Setup(practice: WhichTensePractice, level: Level, onChoose: (WhichTensePractice) -> Unit) {
    val groups = practice.groupsFor(level)
    BY_KIND.forEach { (kind, those) ->
        Text(stringResource(kind.title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Spacing.s).semantics { heading() })
        those.forEach { group ->
            val checked = group in groups
            // The last one can't be unticked: a round needs one.
            CheckRow(stringResource(group.title), "${group.level.name} · ${fr(group.example.first)}", checked, enabled = !checked || groups.size > 1) { on ->
                onChoose(practice.copy(groups = if (on) groups + group else groups - group))
            }
        }
    }
    // The words of these buttons stand level with the headings, not the edges of their room to touch.
    FlowRow(Modifier.bleed(Spacing.m), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        if (groups.size < TenseGroup.entries.size) {
            TextButton(onClick = { onChoose(practice.copy(groups = TenseGroup.entries.toSet())) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.words_all))
            }
        }
        if (groups != TenseGroup.startingAt(level)) {
            TextButton(onClick = { onChoose(practice.copy(groups = emptySet())) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.words_use_level, level.name))
            }
        }
    }
    SetupTitle(stringResource(Res.string.conj_answer_title))
    val answering = practice.answeringFor(level)
    TenseAnswering.entries.forEach { one ->
        val help = if (one == TenseAnswering.ChooseThenType) stringResource(Res.string.which_tense_answer_then_help) else null
        OptionRow(answeringName(one), help, selected = one == answering) { onChoose(practice.copy(answering = one)) }
    }
    SetupTitle(stringResource(Res.string.places_how_many))
    listOf(false, true).forEach { endless ->
        OptionRow(lengthName(endless), null, selected = endless == practice.endless) { onChoose(practice.copy(endless = endless)) }
    }
}

@Composable
private fun answeringName(answering: TenseAnswering) = stringResource(
    when (answering) {
        TenseAnswering.Choose -> Res.string.which_tense_answer_choose
        TenseAnswering.ChooseThenType -> Res.string.conj_answer_choose
        TenseAnswering.Type -> Res.string.conj_answer_typing
    },
)

@Composable
private fun lengthName(endless: Boolean) = stringResource(if (endless) Res.string.gender_mode_infinite else Res.string.which_tense_round)

/** One sentence and why its verb is in that tense. */
@Composable
private fun SentencePanel(tenses: WhichTense, question: TenseQuestion.InStory, settings: Settings, modifier: Modifier) {
    val container = appContainer()
    val sentence = question.sentence(question.answer.form)
    val why = whyOf(tenses, question)
    NotePanel(
        modifier = modifier,
        french = { FrenchText(inItsSentence(question), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true) },
        onListen = { container.speaker.speak(sentence, settings) },
        pin = { PinButton(sentence, why, NotePage(NoteLinkKind.Tense, question.group.id)) },
    ) {
        Text(tenseNameWithHint(question.answer.tense).replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(quotesInFrench(why), style = MaterialTheme.typography.bodyMedium)
    }
}

/** How to choose in each contrast, folded, with the pages that say more. */
@Composable
private fun ColumnScope.HowItWorks(tenses: WhichTense, onOpenLink: (AppLink) -> Unit, onOpenNote: (Any) -> Unit) {
    val pages = pagesOn(tenses)
    Spacer(Modifier.height(Spacing.xl))
    GroupHeading(stringResource(Res.string.which_tense_how))
    TenseGroup.entries.forEach { group ->
        var open by rememberSaveable { mutableStateOf(false) }
        FoldRow(null, stringResource(group.title), open, { open = !open }, detail = fr(group.example.first), frenchDetail = true) {
            HowOneWorks(group, tenses, pages[group].orEmpty(), onOpenLink, onOpenNote)
        }
    }
}

/** A few answers of [group] with their reasons, where to read more, and the learner's notes on it. */
@Composable
private fun HowOneWorks(group: TenseGroup, tenses: WhichTense, links: List<AppLink>, onOpenLink: (AppLink) -> Unit, onOpenNote: (Any) -> Unit) {
    val answers = remember(tenses, group) { tenses.explained(group, ANSWERS) }
    answers.forEach { question ->
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            FrenchText(inItsSentence(question), ExampleStyle.copy(fontFamily = LocalCardFont.current), answered = true)
            Text(quotesInFrench(whyOf(tenses, question)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    LinkChips(listOf(AppLink(LinkKind.CompareTenses, "", stringResource(Res.string.compare_tenses_title), asWritten = true)) + links, onOpenLink)
    PageNotes(NotePage(NoteLinkKind.Tense, group.id), onOpenNote)
}

/** The notes on [page] and the button that writes one, for a part of a page that has notes of its own. */
@Composable
internal fun PageNotes(page: NotePage, onOpenNote: (Any) -> Unit) {
    val write = rememberNoteWriter(onOpenNote)
    NotesOnPage(page, onOpenNote)
    if (write != null) NoteAction(stringResource(Res.string.note_write), { write(page) })
}

/** How to choose in one [group], over the page. In a round there is no [onPractise]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GroupSheet(group: TenseGroup, tenses: WhichTense, onDismiss: () -> Unit, onOpenLink: (AppLink) -> Unit, onOpenNote: (Any) -> Unit, onPractise: (() -> Unit)? = null) {
    val scroll = rememberScrollState()
    val links = pagesOn(tenses)[group].orEmpty()
    AppSheet(onDismissRequest = onDismiss, title = stringResource(group.title), fullHeight = true) {
        ScrollCueBox(scroll, MaterialTheme.colorScheme.surfaceContainerLow, Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(scroll).padding(start = Spacing.xl, end = Spacing.xl, bottom = sheetEnd()),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                SheetTitle()
                HowOneWorks(group, tenses, links, onOpenLink, onOpenNote)
                if (onPractise != null) {
                    Button(onPractise, modifier = Modifier.heightIn(min = 48.dp).keepsScrollArrowOff(), shapes = pressShapes()) { Text(stringResource(Res.string.which_tense_practise), textAlign = TextAlign.Center) }
                }
            }
        }
    }
}

/** The grammar points, the lessons, and the common mistakes on each contrast. */
@Composable
private fun pagesOn(tenses: WhichTense): Map<TenseGroup, List<AppLink>> {
    val french = frenchUi()
    val rules = keptWithPage("tense-rules", emptyMap<TenseGroup, List<GrammarPoint>>()) { data ->
        flow {
            val all = data.content.grammarPoints()
            emit(TenseGroup.entries.associateWith { group -> tenses.points(group).mapNotNull { all.point(it) } })
        }
    }
    val points = rules.mapValues { (_, those) -> those.map { AppLink(LinkKind.Grammar, it.id, it.title(french)) } }
    val lessons = keptWithPage("tense-lessons", emptyList<Lesson>()) { data -> flow { emit(data.content.lessons().lessons.filter { it.practice.tenseGroups.isNotEmpty() }) } }
    val mistakes = keptWithPage("tense-mistakes", emptyList<Mistake>()) { data -> flow { emit(data.content.mistakes().mistakes.filter { it.practice.tenseGroups.isNotEmpty() }) } }
    val slips = mistakes.map { it.practice.tenseGroups to AppLink(LinkKind.Mistake, it.id, it.shownTitle(), asWritten = true) }
    return remember(points, lessons, slips, french) {
        val taught = lessons.map { it.practice.tenseGroups to AppLink(LinkKind.Lesson, it.id, it.title(french)) }
        TenseGroup.entries.associateWith { group -> points[group].orEmpty() + (taught + slips).filter { group in it.first }.map { it.second } }
    }
}
