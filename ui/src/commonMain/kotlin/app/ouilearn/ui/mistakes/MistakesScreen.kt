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

package app.ouilearn.ui.mistakes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.core.deck.Topic
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.mistakes.MistakeFile
import app.ouilearn.core.notes.NoteLinkKind
import app.ouilearn.data.DataServices
import app.ouilearn.data.NotePage
import app.ouilearn.data.Settings
import app.ouilearn.data.Trainer
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.ArrowsScroll
import app.ouilearn.ui.components.BarTitle
import app.ouilearn.ui.components.Chevron
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.FeatureInfo
import app.ouilearn.ui.components.FrenchText
import app.ouilearn.ui.components.InfoButton
import app.ouilearn.ui.components.LazyScrollCueBox
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalPageWindow
import app.ouilearn.ui.components.LocalWideLayout
import app.ouilearn.ui.components.Overview
import app.ouilearn.ui.components.OverviewBox
import app.ouilearn.ui.components.OverviewButton
import app.ouilearn.ui.components.OverviewFrame
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.PageWindowBar
import app.ouilearn.ui.components.ReadableWidth
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.ScreenBar
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.Tip
import app.ouilearn.ui.components.TrainerCard
import app.ouilearn.ui.components.TrainerChoice
import app.ouilearn.ui.components.TrainerChoices
import app.ouilearn.ui.components.appContainer
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.keptWithPage
import app.ouilearn.ui.components.keyAtTop
import app.ouilearn.ui.components.overviewRoom
import app.ouilearn.ui.components.overviewShown
import app.ouilearn.ui.components.practiceLinks
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.quotesInFrench
import app.ouilearn.ui.components.readWhole
import app.ouilearn.ui.components.readingScale
import app.ouilearn.ui.components.rowKey
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.shownTitle
import app.ouilearn.ui.entry.ReportButton
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.grammar.title
import app.ouilearn.ui.notes.NotesOnPage
import app.ouilearn.ui.notes.WriteNoteButton
import app.ouilearn.ui.phrases.title
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_back
import app.ouilearn.ui.res.gender_title
import app.ouilearn.ui.res.grammar_title
import app.ouilearn.ui.res.links_lessons
import app.ouilearn.ui.res.links_practise
import app.ouilearn.ui.res.mistakes_card
import app.ouilearn.ui.res.mistakes_card_line
import app.ouilearn.ui.res.mistakes_intro
import app.ouilearn.ui.res.mistakes_practise_this
import app.ouilearn.ui.res.mistakes_right
import app.ouilearn.ui.res.mistakes_title
import app.ouilearn.ui.res.mistakes_words
import app.ouilearn.ui.res.mistakes_wrong
import app.ouilearn.ui.res.practice_gender_line
import app.ouilearn.ui.res.report_title_mistake
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import kotlinx.coroutines.flow.flow
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun mistakeFile(): MistakeFile? {
    val container = appContainer()
    val file by produceState<MistakeFile?>(null) { value = container.content.mistakes() }
    return file
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackBar(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    LocalPageWindow.current?.let { window -> return PageWindowBar(window, title, onBack ?: {}) }
    ScreenBar(title, actions, onBack) { barActions ->
        TopAppBar(
            title = { BarTitle(title) },
            actions = barActions,
            navigationIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // A page beside its list has nothing to go back to.
                    if (onBack != null) {
                        Tip(stringResource(Res.string.action_back)) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(Res.string.action_back))
                            }
                        }
                    }
                    OverviewButton(leading = true)
                }
            },
        )
    }
}

@Composable
fun MistakesScreen(onBack: () -> Unit, onOpen: (String) -> Unit, onPractiseMix: () -> Unit, onGender: () -> Unit) {
    val file = mistakeFile()
    val settings by appContainer().settingsState.collectAsStateWithLifecycle()
    ComeInWith(ready = file != null)
    PageScaffold(
        topBar = {
            BackBar(stringResource(Res.string.mistakes_title), onBack) {
                app.ouilearn.ui.components.RewardsButton()
                InfoButton(FeatureInfo.Mistakes)
            }
        },
    ) { padding ->
        val data = file ?: return@PageScaffold StillReading(padding)
        val cueList = androidx.compose.foundation.lazy.rememberLazyListState()
        LazyScrollCueBox(state = cueList, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.padding(padding).fillMaxSize()) {
            BoxWithConstraints {
                val columns = if (LocalWideLayout.current && maxWidth > ReadableWidth) (maxWidth / (MISTAKE_WIDTH * readingScale())).toInt().coerceIn(1, MOST_COLUMNS) else 1
                val atTop = cueList.keyAtTop(columns)
                LazyColumn(
                    Modifier.fillMaxSize(), state = cueList,
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    item { MistakesTop(settings, columns, onPractiseMix, onGender) }
                    data.categories.forEach { category ->
                        item(key = "c-${category.id}") {
                            Text(
                                category.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp).semantics { heading() },
                            )
                        }
                        itemsIndexed(data.mistakes.filter { it.category == category.id }.chunked(columns), key = { _, row -> row.rowKey(atTop) { it.id } }) { i, row ->
                            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
                            Row(Modifier.height(IntrinsicSize.Min)) {
                                row.forEach { m -> MistakeRow(m, Modifier.weight(1f).fillMaxHeight().readWhole()) { onOpen(m.id) } }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The narrowest a mistake gets beside another on a wide layout. */
private val MISTAKE_WIDTH = 400.dp
private const val MOST_COLUMNS = 4

/** What the page is for, a mix of questions, and the way to the gender trainer, the last two side by side where there are [columns]. */
@Composable
private fun MistakesTop(settings: Settings?, columns: Int, onPractiseMix: () -> Unit, onGender: () -> Unit) {
    val beside = columns > 1
    val mix: @Composable () -> Unit = {
        TrainerCard(
            pluralStringResource(Res.plurals.mistakes_card, MIX_SIZE, MIX_SIZE),
            listOf(stringResource(Res.string.mistakes_card_line)),
            onStart = onPractiseMix,
            onChange = null,
            result = settings?.trainerResults?.get(Trainer.Mistakes),
            low = beside,
        )
    }
    // Gender is the most common mistake of all, so its trainer is one tap away here too.
    val gender: @Composable () -> Unit = {
        TrainerChoices(listOf(TrainerChoice(stringResource(Res.string.gender_title), stringResource(Res.string.practice_gender_line), onGender)), fill = beside)
    }
    val intro: @Composable () -> Unit = {
        Text(
            stringResource(Res.string.mistakes_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (beside) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            intro()
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight(), propagateMinConstraints = true) { mix() }
                Box(Modifier.weight(1f)) { gender() }
            }
        }
    } else {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            intro()
            mix()
            gender()
        }
    }
}

@Composable
private fun MistakeRow(m: Mistake, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(m.shownTitle(), style = MaterialTheme.typography.bodyLarge)
            Text(if (m.verbatim) m.summary else fr(m.summary), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Text(m.level.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Chevron(Modifier.padding(start = 4.dp))
    }
}

@Composable
fun MistakeScreen(id: String, onBack: () -> Unit, onPractise: (String) -> Unit, onOpenLesson: (String) -> Unit = {}, onOpenLink: (AppLink) -> Unit = {}, onOpenNote: (Any) -> Unit = {}) {
    OverviewFrame { beside -> MistakePage(id, beside, onBack, onPractise, onOpenLesson, onOpenLink, onOpenNote) }
}

/** What the page of a mistake leads to, which stands near its end. */
private class NextToMistake(
    val lessons: List<Lesson> = emptyList(),
    val points: List<GrammarPoint> = emptyList(),
    val topics: List<Topic> = emptyList(),
    val words: List<AppLink> = emptyList(),
)

private suspend fun nextTo(id: String, data: DataServices): NextToMistake {
    val m = data.content.mistakes().mistakes.firstOrNull { it.id == id }
    val topics = data.content.topics().filter { it.id in m?.practice?.topics.orEmpty() }
    // The countries are too many to list here, and their topic has them all.
    val cards = m?.words.orEmpty() - topics.flatMap { it.entries }.toSet()
    val entries = data.deck.getAll(cards)
    return NextToMistake(
        lessons = data.content.lessons().lessons.filter { id in it.mistakes },
        points = data.content.grammarPoints().forMistake(id),
        topics = topics,
        words = cards.mapNotNull { entries[it] }.map { AppLink(LinkKind.Word, it.id, it.shownTerm()) }.distinctBy { it.label } +
            m?.grammarWords.orEmpty().map { AppLink(LinkKind.GrammarWord, it, it) },
    )
}

@Composable
private fun MistakePage(id: String, beside: Boolean, onBack: () -> Unit, onPractise: (String) -> Unit, onOpenLesson: (String) -> Unit, onOpenLink: (AppLink) -> Unit, onOpenNote: (Any) -> Unit) {
    val file = mistakeFile()
    val m = file?.mistakes?.firstOrNull { it.id == id }
    val next = keptWithPage("mistake-next:$id", NextToMistake()) { data -> flow { emit(nextTo(id, data)) } }
    val french = frenchUi()
    ComeInWith(ready = file != null)
    ArrowsScroll()
    PageScaffold(
        topBar = {
            BackBar("", onBack) {
                WriteNoteButton(NotePage(NoteLinkKind.Mistake, id))
                OverviewButton()
                ReportButton("Common mistake", m?.title, id, Res.string.report_title_mistake)
            }
        },
    ) { padding ->
        if (m == null) return@PageScaffold StillReading(padding)
        val cueScroll = rememberScrollState()
        OverviewBox(Modifier.padding(padding)) {
            ScrollCueBox(state = cueScroll, fadeColor = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().overviewRoom(beside)) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(cueScroll).padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(m.shownTitle(), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                    val show: @Composable (String) -> String = { if (m.verbatim) it else fr(it) }
                    Text(quotesInFrench(show(m.explanation)), style = MaterialTheme.typography.bodyLarge)
                    if (m.examples.isNotEmpty()) {
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        m.examples.forEach { ex ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Marked(show(ex.wrong), right = false)
                                Marked(show(ex.right), right = true)
                                Text(
                                    en(ex.en),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 32.dp),
                                )
                            }
                        }
                    }
                    if (!overviewShown(beside)) {
                        Spacer(Modifier.height(4.dp))
                        MistakeNext(m, next.points, next.lessons, next.topics, next.words, french, onPractise, onOpenLesson, onOpenLink, Modifier.padding(top = 8.dp))
                    }
                    NotesOnPage(NotePage(NoteLinkKind.Mistake, id), onOpenNote, Modifier.padding(top = 8.dp))
                    Spacer(Modifier.height(24.dp))
                }
            }
            // Beside the mistake on a wide page: its drill and where it is taught and practised.
            Overview(beside, readFirst = false) { MistakeNext(m, next.points, next.lessons, next.topics, next.words, french, onPractise, onOpenLesson, onOpenLink) }
        }
    }
}

/** What follows a mistake's explanation: its drill, the grammar behind it, the lessons that teach it and the trainers that practise it. */
@Composable
private fun MistakeNext(
    m: Mistake,
    points: List<GrammarPoint>,
    lessons: List<Lesson>,
    topics: List<Topic>,
    words: List<AppLink>,
    french: Boolean,
    onPractise: (String) -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
    links: Modifier = Modifier,
) {
    Button(onClick = { onPractise(m.id) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(pluralStringResource(Res.plurals.mistakes_practise_this, m.drills.size, m.drills.size), textAlign = TextAlign.Center)
    }
    RelatedLinks(stringResource(Res.string.grammar_title), points.map { AppLink(LinkKind.Grammar, it.id, it.title(french)) }, onOpenLink, links)
    RelatedLinks(stringResource(Res.string.links_lessons), lessons.map { AppLink(LinkKind.Lesson, it.id, it.title(french)) }, { onOpenLesson(it.id) }, links)
    if (m.practice != Practice()) {
        RelatedLinks(stringResource(Res.string.links_practise), topics.map { AppLink(LinkKind.Topic, it.id, it.title(french)) } + practiceLinks(m.practice), onOpenLink, links)
    }
    RelatedLinks(stringResource(Res.string.mistakes_words), words, onOpenLink, links)
}

@Composable
private fun Marked(text: String, right: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (right) Icons.Outlined.Check else Icons.Outlined.Close,
            contentDescription = stringResource(if (right) Res.string.mistakes_right else Res.string.mistakes_wrong),
            tint = if (right) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(end = 8.dp),
        )
        val style = ExampleStyle.copy(fontFamily = LocalCardFont.current)
        if (right) {
            FrenchText(text, style, answered = true, color = MaterialTheme.colorScheme.onSurface)
        } else {
            Text(saidInFrench(text), style = style.copy(textDecoration = TextDecoration.LineThrough), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
