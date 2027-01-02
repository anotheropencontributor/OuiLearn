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

package app.ouilearn.ui.grammar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.core.lessons.GrammarQuote
import app.ouilearn.core.lessons.Lesson
import app.ouilearn.core.lessons.PointPractice
import app.ouilearn.core.lessons.Practice
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.data.ContentRepository
import app.ouilearn.data.LessonProgress
import app.ouilearn.ui.LeaveLinksButton
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.ArrowsScroll
import app.ouilearn.ui.components.ComeInWith
import app.ouilearn.ui.components.GroupHeading
import app.ouilearn.ui.components.LinkKind
import app.ouilearn.ui.components.LocalTabBarClearance
import app.ouilearn.ui.components.PLACE_INSET
import app.ouilearn.ui.components.PageScaffold
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.PlaceDivider
import app.ouilearn.ui.components.PlaceRow
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.ScrollCueBox
import app.ouilearn.ui.components.StillReading
import app.ouilearn.ui.components.TitledMargins
import app.ouilearn.ui.components.appViewModel
import app.ouilearn.ui.components.bleed
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.practiceLinks
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.shownTitle
import app.ouilearn.ui.components.tabPageBottom
import app.ouilearn.ui.frenchUi
import app.ouilearn.ui.mistakes.BackBar
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.grammar_also
import app.ouilearn.ui.res.grammar_builds_on
import app.ouilearn.ui.res.grammar_in_texts
import app.ouilearn.ui.res.grammar_practise
import app.ouilearn.ui.res.grammar_practise_few
import app.ouilearn.ui.res.grammar_practise_note
import app.ouilearn.ui.res.grammar_practise_round
import app.ouilearn.ui.res.lessons_done
import app.ouilearn.ui.res.links_more_practice
import app.ouilearn.ui.res.mistakes_title
import app.ouilearn.ui.res.mistakes_words
import app.ouilearn.ui.res.sayit_tab_lessons
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** A point with everything in the app that goes with it. */
data class PointUi(
    val point: GrammarPoint,
    val lessons: List<Lesson>,
    /** What the [lessons] count on the learner knowing. */
    val before: List<Lesson>,
    val mistakes: List<Mistake>,
    val practice: Practice,
    val quotes: List<Pair<GrammarQuote, ReadingText>>,
    /** The small words its lessons teach, such as « dont ». */
    val words: List<String>,
    val also: List<Lesson>,
    val done: Set<String>,
    /** How many questions the lessons and the mistakes have on it. */
    val questions: Int = 0,
)

class GrammarPointViewModel(content: ContentRepository, lessonProgress: LessonProgress, id: String) : ViewModel() {
    val state: StateFlow<PointUi?> = combine(lessonProgress.records, lessonProgress.marks) { records, marks ->
        // The page may be opened again from an address kept since the point had another ID.
        val point = content.grammarPoints().point(content.idChanges().points.current(id)) ?: return@combine null
        val library = content.lessons().lessons.associateBy { it.id }
        val lessons = point.lessons.mapNotNull(library::get)
        val before = lessons.flatMap { it.after }.distinct() - point.lessons
        val texts = content.reading().texts.associateBy { it.id }
        PointUi(
            point = point,
            lessons = lessons,
            before = before.mapNotNull(library::get),
            mistakes = content.mistakes().mistakes.filter { it.id in point.mistakes },
            practice = practiceOn(point, lessons),
            quotes = point.texts.mapNotNull { quote -> texts[quote.id]?.let { quote to it } },
            words = point.lessons.flatMap { library[it]?.teaches.orEmpty() }.distinct(),
            also = (point.also - before).mapNotNull(library::get),
            done = LessonProgress.done(records, marks),
            questions = content.questionsOn(point).size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** The [point]'s own tenses, and what else its [lessons] practise. A lesson's topics are about its words, not its grammar. */
internal fun practiceOn(point: GrammarPoint, lessons: List<Lesson>): Practice {
    val all = lessons.map { it.practice }
    return Practice(
        tenses = point.tenses,
        gender = all.any { it.gender },
        smallWords = all.flatMap { it.smallWords }.distinct(),
        whichTense = all.flatMap { it.whichTense }.distinct(),
        expressions = all.flatMap { it.expressions }.distinct(),
        constructions = all.flatMap { it.constructions }.distinct(),
        linking = all.flatMap { it.linking }.distinct(),
    )
}

/**
 * One point of grammar: its lessons and the ones they build on, the mistakes learners make with it,
 * practice, and sentences from the texts that use it. A part with nothing in it is left out.
 * [onBack] is null where the page stands beside its list.
 */
@Composable
fun GrammarPointScreen(
    id: String,
    onBack: (() -> Unit)?,
    onOpenLink: (AppLink) -> Unit,
    onOpenText: (textId: String, paragraph: Int) -> Unit,
    onPractise: () -> Unit,
) {
    val vm = appViewModel(key = "point-$id") { GrammarPointViewModel(it.content, it.lessonProgress, id) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val french = frenchUi()
    if (onBack != null) ComeInWith(ready = ui != null)
    ArrowsScroll()
    PageScaffold(topBar = { BackBar(ui?.point?.title(french).orEmpty(), onBack) { LeaveLinksButton() } }) { padding ->
        val shown = ui ?: return@PageScaffold StillReading(padding)
        val scroll = rememberScrollState()
        ScrollCueBox(
            state = scroll,
            fadeColor = MaterialTheme.colorScheme.background,
            modifier = Modifier.padding(padding).fillMaxSize(),
            bottomInset = LocalTabBarClearance.current,
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(start = Spacing.l, end = Spacing.l, bottom = tabPageBottom(Spacing.xl)),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl),
            ) {
                PointHead(shown.point, french)
                LessonRows(stringResource(Res.string.sayit_tab_lessons), shown.lessons, shown.done, french, onOpenLink)
                LessonRows(stringResource(Res.string.grammar_builds_on), shown.before, shown.done, french, onOpenLink)
                if (shown.mistakes.isNotEmpty()) {
                    Rows(stringResource(Res.string.mistakes_title), shown.mistakes) { mistake ->
                        PlaceRow(null, mistake.shownTitle(), mistake.level.name, { onOpenLink(AppLink(LinkKind.Mistake, mistake.id, mistake.title)) })
                    }
                }
                PractisePoint(shown.questions, onPractise)
                RelatedLinks(stringResource(Res.string.links_more_practice), practiceLinks(shown.practice), onOpenLink)
                RelatedLinks(stringResource(Res.string.mistakes_words), shown.words.map { AppLink(LinkKind.GrammarWord, it, it) }, onOpenLink)
                if (shown.quotes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                        GroupHeading(stringResource(Res.string.grammar_in_texts))
                        shown.quotes.forEach { (quote, text) -> Quote(quote, text) { onOpenText(text.id, quote.paragraph) } }
                    }
                }
                LessonRows(stringResource(Res.string.grammar_also), shown.also, shown.done, french, onOpenLink)
            }
        }
    }
}

/** A round on the point itself, or why there is none. */
@Composable
private fun PractisePoint(questions: Int, onPractise: () -> Unit) {
    val enough = questions >= PointPractice.FEWEST
    val round = PointPractice.sizeWith(questions)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        if (enough) {
            Button(onClick = onPractise, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.grammar_practise), textAlign = TextAlign.Center)
            }
        }
        Text(
            when {
                !enough -> stringResource(Res.string.grammar_practise_few)
                round < questions -> stringResource(Res.string.grammar_practise_round, round, questions)
                else -> pluralStringResource(Res.plurals.grammar_practise_note, questions, questions)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PointHead(point: GrammarPoint, french: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            listOfNotNull(point.level.name, point.otherName(french)?.let { fr(it) }).joinToString(" · "),
            style = MaterialTheme.typography.labelLarge,
            color = colors.primary,
        )
        // The hints are in English, for those who don't know the French name yet.
        if (!french) Text(fr(point.hint.replaceFirstChar { it.uppercase() }), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun <T> Rows(title: String, items: List<T>, row: @Composable (T) -> Unit) {
    Column {
        GroupHeading(title, Modifier.padding(bottom = Spacing.xs))
        Column(Modifier.bleed(PLACE_INSET)) {
            items.forEachIndexed { i, item ->
                if (i > 0) PlaceDivider()
                row(item)
            }
        }
    }
}

@Composable
private fun LessonRows(title: String, lessons: List<Lesson>, done: Set<String>, french: Boolean, onOpenLink: (AppLink) -> Unit) {
    if (lessons.isEmpty()) return
    val doneLabel = stringResource(Res.string.lessons_done)
    Rows(title, lessons) { lesson ->
        PlaceRow(
            null,
            fr(lesson.title(french)),
            listOfNotNull(lesson.level.name, doneLabel.takeIf { lesson.id in done }, fr(lesson.goal(french))).joinToString(" · "),
            { onOpenLink(AppLink(LinkKind.Lesson, lesson.id, lesson.title(french))) },
        )
    }
}

@Composable
private fun Quote(quote: GrammarQuote, text: ReadingText, onOpen: () -> Unit) {
    Panel(onOpen, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(TitledMargins), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(saidInFrench(fr(quote.shown(text.paragraphs[quote.paragraph].fr))), style = ExampleStyle.copy(fontFamily = LocalCardFont.current))
            Text(
                saidInFrench(listOf(text.level.name, fr(text.title), fr(text.author)).filter { it.isNotBlank() }.joinToString(" · "), fr(text.title)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
