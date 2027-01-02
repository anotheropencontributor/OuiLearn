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

package app.ouilearn.ui.reading

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.core.answer.Choices
import app.ouilearn.core.reading.ReadingKind
import app.ouilearn.core.reading.ReadingLicence
import app.ouilearn.core.reading.ReadingPage
import app.ouilearn.core.reading.ReadingQuestion
import app.ouilearn.core.reading.ReadingText
import app.ouilearn.core.text.MarkWord
import app.ouilearn.ui.components.AnswerChoice
import app.ouilearn.ui.components.AnswerKeys
import app.ouilearn.ui.components.AppLink
import app.ouilearn.ui.components.MarkedText
import app.ouilearn.ui.components.OverviewGroup
import app.ouilearn.ui.components.OverviewPlace
import app.ouilearn.ui.components.OverviewProgress
import app.ouilearn.ui.components.OverviewSection
import app.ouilearn.ui.components.RelatedLinks
import app.ouilearn.ui.components.SelectableText
import app.ouilearn.ui.components.VerdictTitle
import app.ouilearn.ui.components.WholeText
import app.ouilearn.ui.components.WordAndMeaning
import app.ouilearn.ui.components.WordMarks
import app.ouilearn.ui.components.en
import app.ouilearn.ui.components.entrance
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.components.levelTitle
import app.ouilearn.ui.components.panelOutline
import app.ouilearn.ui.components.pastEnd
import app.ouilearn.ui.components.pointerWording
import app.ouilearn.ui.components.pressShapes
import app.ouilearn.ui.components.quotesInFrench
import app.ouilearn.ui.components.rememberArrival
import app.ouilearn.ui.components.saidInFrench
import app.ouilearn.ui.components.verdictContainer
import app.ouilearn.ui.components.verdictInk
import app.ouilearn.ui.grammar.title
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.lesson_next
import app.ouilearn.ui.res.links_go_further
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.own_source
import app.ouilearn.ui.res.reading_about
import app.ouilearn.ui.res.reading_byline_original
import app.ouilearn.ui.res.reading_byline_retold
import app.ouilearn.ui.res.reading_byline_written
import app.ouilearn.ui.res.reading_contents
import app.ouilearn.ui.res.reading_dash_hint
import app.ouilearn.ui.res.reading_edition
import app.ouilearn.ui.res.reading_glossary
import app.ouilearn.ui.res.reading_long_meta
import app.ouilearn.ui.res.reading_mark_read
import app.ouilearn.ui.res.reading_mark_unread
import app.ouilearn.ui.res.reading_page_numbered
import app.ouilearn.ui.res.reading_page_of
import app.ouilearn.ui.res.reading_progress
import app.ouilearn.ui.res.reading_read
import app.ouilearn.ui.res.reading_source_law
import app.ouilearn.ui.res.reading_source_open
import app.ouilearn.ui.res.reading_source_original
import app.ouilearn.ui.res.reading_source_retold
import app.ouilearn.ui.res.reading_source_written
import app.ouilearn.ui.res.reading_tap_hint
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource

/**
 * The overview beside a text on a wide page: what the text is, how far the reader is, a long read's
 * pages, the note on the text and its words to know, which then stay in view while reading.
 */
@Composable
internal fun TextOverview(text: ReadingText, pages: List<ReadingPage>, page: Int, progress: Float, read: Boolean, onPage: (Int) -> Unit) {
    val paged = pages.size > 1
    OverviewGroup {
        TextHead(text)
        OverviewProgress(
            progress,
            label = if (paged) stringResource(Res.string.reading_page_of, page + 1, pages.size) else null,
            described = stringResource(Res.string.reading_progress),
            announced = true,
        ) {
            if (read) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Text(stringResource(Res.string.reading_read), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    if (paged) {
        OverviewSection(stringResource(Res.string.reading_contents)) {
            val view = remember { BringIntoViewRequester() }
            var height by remember { mutableIntStateOf(0) }
            // The open page comes into view with the pages on either side of it.
            androidx.compose.runtime.LaunchedEffect(page, height > 0) {
                if (height > 0) view.bringIntoView(Rect(0f, -height.toFloat(), 1f, 2f * height))
            }
            Column(Modifier.selectableGroup()) {
                pages.forEach { p ->
                    val label = p.title?.let { "${p.index + 1}. ${fr(it)}" } ?: stringResource(Res.string.reading_page_numbered, p.index + 1)
                    val open = p.index == page
                    OverviewPlace(
                        label,
                        open = open,
                        modifier = if (open) Modifier.bringIntoViewRequester(view).onSizeChanged { height = it.height } else Modifier,
                        onClick = { onPage(p.index) },
                    )
                }
            }
        }
    }
    text.note?.let { note ->
        OverviewSection(stringResource(Res.string.reading_about)) {
            SelectableText { Text(quotesInFrench(fr(note)), style = MaterialTheme.typography.bodyMedium) }
        }
    }
    if (text.glossary.isNotEmpty()) {
        OverviewSection(stringResource(Res.string.reading_glossary)) {
            // One under the other: side by side, a panel this narrow breaks most terms over two lines.
            text.glossary.forEach { g ->
                Column {
                    Text(saidInFrench(fr(g.term)), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalCardFont.current))
                    Text(en(g.en), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
internal fun WordHint(dashes: Boolean) {
    Text(
        listOfNotNull(
            stringResource(pointerWording(Res.string.reading_tap_hint)),
            if (dashes) stringResource(Res.string.reading_dash_hint) else null,
        ).joinToString(" "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun TextHead(text: ReadingText) {
    if (text.own != null) return SelectableText { OwnTextHead(text) }
    SelectableText {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                listOfNotNull(text.level.name, levelTitle(text.level), text.place?.let { stringResource(it) }).joinToString(" · "),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            WholeText(
                saidInFrench(fr(text.title)),
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = LocalCardFont.current),
                modifier = Modifier.semantics { heading() },
            )
            Text(en(text.titleEn), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                when (text.kind) {
                    ReadingKind.Retold -> stringResource(Res.string.reading_byline_retold, fr(text.author), text.year)
                    ReadingKind.Written -> stringResource(Res.string.reading_byline_written)
                    ReadingKind.Original -> stringResource(Res.string.reading_byline_original, fr(text.author), fr(text.work), text.year)
                },
                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (text.pages.size > 1) {
                Text(
                    stringResource(Res.string.reading_long_meta, text.pages.size, text.minutes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The top of a later page: which text and page it is, and the part's title when it has one. */
@Composable
internal fun PageHead(text: ReadingText, page: ReadingPage, count: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
        Text(
            fr(text.title) + " · " + stringResource(Res.string.reading_page_of, page.index + 1, count),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        page.title?.let { PartTitle(it) }
    }
}

@Composable
internal fun PartTitle(title: String) {
    Text(
        saidInFrench(fr(title)),
        style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalCardFont.current),
        modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
    )
}

@Composable
internal fun readerStyle(): TextStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = LocalCardFont.current, lineHeight = 28.sp)

@Composable
internal fun footnoteStyle(): TextStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalCardFont.current, fontStyle = FontStyle.Italic)

/**
 * A paragraph with its speaker. A tap on a word opens its meaning, except while the voice reads: the text
 * moves by itself then, and with [onHear] a tap anywhere on the paragraph takes the voice there. [onLines]
 * tells where its lines are meanwhile.
 */
@Composable
internal fun ParagraphRow(
    french: String,
    english: String,
    footnote: String?,
    showEnglish: Boolean,
    marks: WordMarks?,
    onWord: (MarkWord) -> Unit,
    onSpeak: () -> Unit,
    current: Boolean,
    onHear: (() -> Unit)?,
    facing: Dp?,
    gap: Dp,
    covered: Boolean,
    onLines: (TextLayoutResult) -> Unit,
) {
    val style = readerStyle()
    val colors = MaterialTheme.colorScheme
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val plain = if (current) colors.onSecondaryContainer else colors.onSurface
    val fading by animateColorAsState(plain, spec, label = "paragraph ink")
    val small = if (current) colors.onSecondaryContainer else colors.onSurfaceVariant
    val reading = onHear != null
    // Each new colour makes all the words anew while they are buttons, so there it changes at once.
    val ink = if (reading) fading else plain
    // The words and the paragraph take turns at being buttons. The keyboard's place in one goes to the speaker, which stays.
    val speaker = remember { FocusRequester() }
    // Whether the row has the focus, and whether its speaker has it already.
    val focused = remember { booleanArrayOf(false, false) }
    val goes = remember(reading) { focused[0] && !focused[1] }
    LaunchedEffect(reading) { if (goes) speaker.requestFocus() }
    FirstLineRow(
        modifier = Modifier.onFocusChanged { focused[0] = it.hasFocus }.heardGround(current, onHear),
        line = style.lineHeight,
        text = {
            val lines: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (reading) Text(saidInFrench(fr(french)), style = style, color = ink, onTextLayout = onLines)
                    else MarkedText(fr(french), marks, style, onWord = onWord, color = ink)
                    // French under a line that isn't French, so it shows with the English hidden too.
                    footnote?.let {
                        if (reading) Text(saidInFrench(fr(it)), style = footnoteStyle(), color = small)
                        else MarkedText(fr(it), marks, footnoteStyle(), onWord = onWord, color = small)
                    }
                    if (showEnglish && facing == null && english.isNotEmpty()) {
                        Text(en(english), style = MaterialTheme.typography.bodyMedium, color = small)
                    }
                }
            }
            // A click on a word still opens its meaning; a drag from beside the words selects them to copy.
            if (reading) lines() else SelectableText(copy = fr(french)) { lines() }
        },
        button = {
            IconButton(
                onClick = onSpeak,
                modifier = Modifier.pastEnd(Spacing.m).focusRequester(speaker).onFocusChanged { focused[1] = it.hasFocus }.semantics { if (current) selected = true },
            ) {
                Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = stringResource(Res.string.action_listen), tint = if (current) ink else LocalContentColor.current)
            }
        },
        gap = gap,
        // Under a panel it keeps its height, so that the French stays where it is.
        facing = facing?.let { width ->
            {
                Text(
                    en(english),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp).width(width).hiddenIf(covered),
                )
            }
        },
    )
}

/** Out of sight under a panel, at its usual height. */
internal fun Modifier.hiddenIf(covered: Boolean): Modifier = if (covered) alpha(0f).clearAndSetSemantics {} else this

/** [left] on the left page of a book, with [right] level with it on the other side of the fold, a [gap] beyond its own width. */
@Composable
internal fun TwoPages(right: (@Composable () -> Unit)?, gap: Dp, left: @Composable () -> Unit) {
    Layout(content = {
        Box { left() }
        right?.let { Box { it() } }
    }) { measurables, constraints ->
        val own = measurables[0].measure(constraints)
        val across = measurables.getOrNull(1)?.measure(Constraints())
        layout(own.width, maxOf(own.height, across?.height ?: 0)) {
            own.placeRelative(0, 0)
            across?.placeRelative(constraints.maxWidth + gap.roundToPx(), 0)
        }
    }
}

/** The note on a text, before it. */
@Composable
internal fun AboutText(note: String, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large, border = panelOutline(), modifier = modifier) {
        SelectableText {
            Text(quotesInFrench(fr(note)), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(16.dp))
        }
    }
}

/**
 * Text with a button at its end, the button level with the text's first line however many lines
 * follow. The button reaches into the space between two paragraphs, so that a paragraph of one line
 * stands no further from the next than a longer one does. What is [facing] it starts level with it on
 * the other side of the fold, a [gap] beyond the row's own width.
 */
@Composable
private fun FirstLineRow(line: TextUnit, text: @Composable () -> Unit, button: @Composable () -> Unit, gap: Dp, modifier: Modifier = Modifier, facing: (@Composable () -> Unit)? = null) {
    Layout(modifier = modifier, content = {
        Box { text() }
        Box { button() }
        facing?.let { Box { it() } }
    }) { measurables, constraints ->
        val side = measurables[1].measure(Constraints())
        val body = measurables[0].measure(Constraints(maxWidth = (constraints.maxWidth - side.width).coerceAtLeast(0)))
        val across = measurables.getOrNull(2)?.measure(Constraints())
        val own = maxOf(body.height, side.height - PARAGRAPHS_APART.roundToPx())
        val top = (own - body.height) / 2
        val height = maxOf(own, top + (across?.height ?: 0))
        val buttonTop = top + (line.roundToPx() - side.height) / 2
        layout(constraints.maxWidth, height) {
            body.placeRelative(0, top)
            side.placeRelative(constraints.maxWidth - side.width, buttonTop)
            across?.placeRelative(constraints.maxWidth + gap.roundToPx(), top)
        }
    }
}

internal val PARAGRAPHS_APART = HEARD_ABOVE * 2

@Composable
internal fun Glossary(text: ReadingText) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.reading_glossary), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        text.glossary.forEach { g ->
            WordAndMeaning(
                word = { Text(saidInFrench(fr(g.term)), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalCardFont.current)) },
                meaning = { Text(en(g.en), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                gap = 12.dp,
                share = 0.4f,
                byFirstLine = true,
            )
        }
    }
}

/** The end of the last page: mark it read, the next text, where to go further and where the text comes from. */
internal fun LazyListScope.endOfText(
    text: ReadingText,
    read: Boolean,
    next: ReadingText?,
    links: List<AppLink>,
    onMarkRead: (Boolean) -> Unit,
    onOpenReading: (String) -> Unit,
    onOpenLink: (AppLink) -> Unit,
) {
    item(key = "mark-read") {
        if (read) {
            OutlinedButton(onClick = { onMarkRead(false) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.reading_mark_unread))
            }
        } else {
            FilledTonalButton(onClick = { onMarkRead(true) }, shapes = pressShapes(), border = panelOutline(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.reading_mark_read))
            }
        }
    }
    if (next != null) {
        item(key = "next-text") {
            OutlinedButton(onClick = { onOpenReading(next.id) }, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(Res.string.lesson_next, fr(next.title)), maxLines = 2)
            }
        }
    }
    if (links.isNotEmpty()) {
        item(key = "links") { RelatedLinks(stringResource(Res.string.links_go_further), links, onOpenLink, Modifier.padding(top = 8.dp)) }
    }
    item(key = "source") { SourceNote(text) }
}

/** Where the text comes from and under which terms the app may carry it. */
@Composable
private fun SourceNote(text: ReadingText) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider()
        val work = fr(text.work)
        val line = when {
            text.own != null -> stringResource(Res.string.own_source)
            text.kind == ReadingKind.Written -> stringResource(Res.string.reading_source_written)
            text.kind == ReadingKind.Retold -> stringResource(Res.string.reading_source_retold, fr(text.author), work, text.year)
            text.law -> stringResource(Res.string.reading_source_law, fr(text.author), work, text.year)
            text.licence == ReadingLicence.LicenceOuverte ->
                stringResource(Res.string.reading_source_open, fr(text.author), work, text.year, text.source.orEmpty())
            else -> stringResource(Res.string.reading_source_original, fr(text.author), work, text.year)
        }
        Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        text.edition?.let { edition ->
            Text(stringResource(Res.string.reading_edition, fr(edition)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A comprehension question: pick an answer, then see which was right and the line that says so. [picked] is null until then. */
@Composable
internal fun QuestionCard(q: ReadingQuestion, key: String, picked: String?, english: Boolean, keys: Boolean, foot: Dp, room: () -> Int, onPick: (String) -> Unit) {
    val choices = remember(key) { Choices.order(q.choices, key) }
    val colors = MaterialTheme.colorScheme
    // At the foot of the screen, the reason would come in below it. One that was there before stays where the page was left.
    val reason = remember(key) { BringIntoViewRequester() }
    var fresh by remember(key) { mutableStateOf(false) }
    var height by remember(key) { mutableIntStateOf(0) }
    val below = with(LocalDensity.current) { foot.toPx() }
    fun pick(choice: String) {
        if (picked != null) return
        fresh = true
        onPick(choice)
    }
    val active = keys && picked == null
    AnswerKeys(count = choices.size, choosing = true, onChoose = { pick(choices[it]) }, onNext = null, enabled = active)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(saidInFrench(fr(q.question)), style = MaterialTheme.typography.bodyLarge.copy(fontFamily = LocalCardFont.current))
        if (english) Text(en(q.questionEn), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        choices.forEachIndexed { index, choice ->
            AnswerChoice(
                fr(choice), index,
                answered = picked != null,
                right = picked != null && choice == q.answer,
                wrong = picked != null && choice != q.answer && choice == picked,
                keys = active,
            ) { pick(choice) }
        }
        picked?.let { answer ->
            val good = answer == q.answer
            LaunchedEffect(height > 0) { if (fresh && height > 0) reason.bringIntoView(Rect(0f, 0f, 1f, minOf(height + below, room().toFloat()))) }
            Surface(
                color = verdictContainer(good),
                contentColor = verdictInk(good),
                shape = MaterialTheme.shapes.medium,
                border = panelOutline(),
                modifier = Modifier.fillMaxWidth().bringIntoViewRequester(reason).onSizeChanged { height = it.height }.entrance(rememberArrival(), rise = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    VerdictTitle(good, stringResource(if (good) Res.string.mistakes_correct else Res.string.mistakes_incorrect))
                    Text(quotesInFrench(fr(q.why)), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
