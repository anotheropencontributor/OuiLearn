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

package app.ouilearn.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentWithReceiverOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.core.lessons.Lessons
import app.ouilearn.data.NotePage
import app.ouilearn.data.Settings
import app.ouilearn.ui.notes.PinButton
import app.ouilearn.ui.platform.Sound
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_done
import app.ouilearn.ui.res.asked_for_answer
import app.ouilearn.ui.res.gender_add_to_fsrs
import app.ouilearn.ui.res.gender_in_fsrs
import app.ouilearn.ui.res.missed_one
import app.ouilearn.ui.res.missed_put_right
import app.ouilearn.ui.res.missed_several
import app.ouilearn.ui.res.mistake_rule
import app.ouilearn.ui.res.mistakes_you_answered
import app.ouilearn.ui.res.next_for_you
import app.ouilearn.ui.res.phrase_another_round
import app.ouilearn.ui.res.phrase_practise_missed
import app.ouilearn.ui.res.phrase_results_all_right
import app.ouilearn.ui.res.review_show_more
import app.ouilearn.ui.res.round_first_try
import app.ouilearn.ui.res.round_score
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/**
 * The end of a round or a session: how it went and what to look at again in [content], which scrolls
 * over what to do next in [foot]. The foot keeps to the bottom of the page, within reach of a thumb.
 * In a wide window it follows a short page instead, so the two don't drift apart. A foot that would
 * take most of the page, as at a large text size, scrolls along at the end of [content]. A page that
 * never has more than a few lines is [centred] in a wide window. Where the page splits at a fold,
 * [foot] has the half under the thumbs, and on a phone on its side it stands beside [content].
 */
@Composable
fun EndPage(foot: @Composable ColumnScope.() -> Unit, centred: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    NewUnderFinger()
    val scroll = rememberScrollState()
    // It moves from one layout to the other with the rows it has opened.
    val nowSaid by rememberUpdatedState(content)
    val said = remember { movableContentWithReceiverOf<ColumnScope> { nowSaid() } }
    val read: @Composable () -> Unit = {
        HalfColumn(scroll, middle = false) { CompositionLocalProvider(LocalEndHeight provides LocalHalfHeight.current / LocalDensity.current.fontScale) { said() } }
    }
    val next: @Composable () -> Unit = {
        HalfColumn(rememberScrollState()) { Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.m), content = foot) }
    }
    val fold = LocalFold.current
    if (fold != null && !centred) {
        FoldHalves(fold, first = { read() }) { next() }
        return
    }
    val low = !centred && LocalWideLayout.current && lowWindow()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (low && maxWidth >= BESIDE * readingScale()) {
            Row(Modifier.fillMaxSize()) {
                // A screen reader goes through one side and then the other.
                Box(Modifier.weight(1f - NEXT_BESIDE).semantics { isTraversalGroup = true }) { read() }
                Box(Modifier.weight(NEXT_BESIDE).semantics { isTraversalGroup = true }) { next() }
            }
        } else {
            EndColumn(foot, centred, scroll, said)
        }
    }
}

/** An [EndPage] in one column, the [foot] under what was [said]. */
@Composable
private fun BoxWithConstraintsScope.EndColumn(foot: @Composable ColumnScope.() -> Unit, centred: Boolean, scroll: ScrollState, said: @Composable ColumnScope.() -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    var footHeight by remember { mutableIntStateOf(0) }
    val scrollsAlong = footHeight > page * MOST_FOOT
    val end: @Composable ColumnScope.() -> Unit = {
        Column(
            // Buttons across a page of two columns would be too wide to take in at once.
            Modifier.align(Alignment.CenterHorizontally).widthIn(max = FocusWidth * readingScale()).fillMaxWidth().onSizeChanged { footHeight = it.height }.padding(start = 20.dp, end = 20.dp, top = Spacing.m, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
            content = foot,
        )
    }
    CompositionLocalProvider(LocalEndHeight provides maxHeight / LocalDensity.current.fontScale) {
        Column(
            Modifier.fillMaxSize().onSizeChanged { page = it.height },
            verticalArrangement = if (centred && LocalWideLayout.current) Arrangement.Center else Arrangement.Top,
        ) {
            ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.weight(1f, fill = !LocalWideLayout.current).fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().verticalScroll(scroll)) {
                    Column(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = Spacing.s, bottom = Spacing.xl),
                        verticalArrangement = Arrangement.spacedBy(Spacing.m),
                        content = said,
                    )
                    if (scrollsAlong) end()
                }
            }
            if (!scrollsAlong) end()
        }
    }
}

/** The height of the [EndPage] around, at the usual text size. */
private val LocalEndHeight = compositionLocalOf { 0.dp }

/** How many rows that are each about [row] tall fit on the page beside the rest of it, which takes about [others]. */
@Composable
private fun rowsThatFit(row: Dp, others: Dp): Int = ((LocalEndHeight.current - others) / row).toInt().coerceAtLeast(REVIEW_SHOWN)

/** The part of a page such as an [EndPage] that its foot may take and still stay on screen. */
internal const val MOST_FOOT = 0.5f

/** From this width a low [EndPage] has its foot at the side, which gets the [NEXT_BESIDE] part. */
private val BESIDE = 520.dp
private const val NEXT_BESIDE = 0.42f

/** What an [EndPage] offers first: the page's one filled button. */
@Composable
fun EndButton(label: String, onClick: () -> Unit) = EndButton(onClick) { Text(label, textAlign = TextAlign.Center) }

@Composable
internal fun EndButton(onClick: () -> Unit, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Button(onClick = onClick, enabled = enabled, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).keepsScrollArrowOff(), content = content)
}

/** The other ways on from an [EndPage], paler than its [EndButton] and side by side where they fit. */
@Composable
fun EndLinks(vararg links: Pair<String, () -> Unit>) {
    SideBySideOrStacked(Modifier.fillMaxWidth(), spacing = 10.dp, uneven = true) {
        links.forEach { (label, onClick) ->
            FilledTonalButton(onClick = onClick, shapes = pressShapes(), border = panelOutline(), contentPadding = PaddingValues(horizontal = Spacing.m, vertical = Spacing.s), modifier = Modifier.heightIn(min = 48.dp).keepsScrollArrowOff()) {
                Text(label, textAlign = TextAlign.Center)
            }
        }
    }
}

/** The ways on from a round: [onMissed], what the learner missed, comes first where there is something, and else [onAgain], another round. */
@Composable
fun EndChoices(onMissed: (() -> Unit)?, onAgain: () -> Unit, onDone: () -> Unit) =
    EndChoices(onMissed, stringResource(Res.string.phrase_another_round) to onAgain, onDone)

/** The same for a round that leads [onward] to something else than another one, or to nothing more. */
@Composable
fun EndChoices(onMissed: (() -> Unit)?, onward: Pair<String, () -> Unit>?, onDone: () -> Unit) {
    val missed = onMissed?.let { stringResource(Res.string.phrase_practise_missed) to it }
    val choices = listOfNotNull(missed, onward, stringResource(Res.string.action_done) to onDone)
    val (label, onClick) = choices.first()
    EndButton(label, onClick)
    if (choices.size > 1) EndLinks(*choices.drop(1).toTypedArray())
}

/** How a round went: [right] out of [asked], a [line] on what that means, and at the end of the row what it earned. */
@Composable
fun EndScore(right: Int, asked: Int, line: String?, earned: (@Composable () -> Unit)? = null) {
    val score = stringResource(Res.string.round_score, right, asked)
    // What was earned goes under them where the score would need a second line beside it.
    EndOrUnder(end = { earned?.invoke() }, modifier = Modifier.fillMaxWidth(), gap = if (earned == null) 0.dp else Spacing.l, under = Spacing.s) {
        EndWords(score, line, Modifier.width(IntrinsicSize.Max))
    }
}

/**
 * The end of a trainer's round: how many were [right] out of [asked], what was missed in [content] unless it was
 * [allRight], and what to do next.
 */
@Composable
fun EndRound(right: Int, asked: Int, allRight: Boolean, onMissed: () -> Unit, onAgain: () -> Unit, onDone: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    EndPage(foot = { EndChoices(onMissed.takeIf { !allRight }, onAgain, onDone) }) {
        RoundScore(right, asked, allRight)
        content()
    }

/** The [EndScore] of a round, with a line on whether it was [allRight]. */
@Composable
fun RoundScore(right: Int, asked: Int, allRight: Boolean) =
    EndScore(right, asked, stringResource(if (allRight) Res.string.phrase_results_all_right else Res.string.round_first_try))

/** The same for an end without a score. */
@Composable
fun EndTitle(title: String, line: String?, earned: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
        Box(Modifier.weight(1f)) { EndWords(title, line) }
        earned?.invoke()
    }
}

@Composable
private fun EndWords(title: String, line: String?, modifier: Modifier = Modifier) {
    Column {
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp, lineHeight = 34.sp).linesToSize(),
            modifier = modifier.semantics { heading() },
            autoSize = WholeWords(min = 16.sp, max = 28.sp),
        )
        if (line != null) Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The heading of a part of an [EndPage], larger than the French under it, with a [line] about it. */
@Composable
fun EndHeading(text: String, line: String? = null) {
    Column(Modifier.fillMaxWidth().padding(top = Spacing.m)) {
        Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        if (line != null) Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A smaller part of an [EndPage]: its [title] and a [line] under it, with a button at the [end] of the row. */
@Composable
fun EndLine(title: String, line: String, end: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = Spacing.xs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        end?.invoke()
    }
}

/** The heading over what was missed, which says how many there are when it is one. */
@Composable
fun missedHeading(count: Int): String = stringResource(if (count == 1) Res.string.missed_one else Res.string.missed_several)

/**
 * A sentence answered wrong: the [french] with the right word in colour, the [reason] or its English,
 * and what was [answered] instead, which is null when the learner asked for the answer. One that was
 * [putRight] at the end of the round says so.
 */
class MissedSentence(
    val french: AnnotatedString,
    val spoken: String?,
    val reason: String?,
    val answered: String?,
    val putRight: Boolean = false,
    /** The page the sentence is kept from in My notes; null where it can't be. */
    val page: NotePage? = null,
    /** Opens the page that explains it; null on a round about that page alone. */
    val onRule: (() -> Unit)? = null,
    /** The French it answers, where it says little without it. */
    val replyTo: String? = null,
)

/** [sentences] on a yellow panel each, those put right after the others. A page with room for it has them two by two. */
@Composable
fun MissedSentences(sentences: List<MissedSentence>, onListen: (String) -> Unit) {
    if (sentences.isEmpty()) return
    EndHeading(missedHeading(sentences.size))
    val sorted = sentences.sortedBy { it.putRight }
    BoxWithConstraints {
        val across = if (LocalWideLayout.current && maxWidth >= MISSED_WIDTH * 2 * readingScale() && sorted.size > 1) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            sorted.chunked(across).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    row.forEach { Missed(it, onListen, Modifier.weight(1f)) }
                    repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** The narrowest a missed sentence gets beside another. */
private val MISSED_WIDTH = 360.dp

@Composable
private fun Missed(missed: MissedSentence, onListen: (String) -> Unit, modifier: Modifier) {
    val french = @Composable {
        missed.replyTo?.let { Text(saidInFrench(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = Spacing.xs)) }
        Text(missed.french)
    }
    NotePanel(french = french, modifier = modifier, onListen = missed.spoken?.let { { onListen(it) } }, pin = pin(missed)) {
        missed.reason?.let { Text(quotesInFrench(it), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        val answer = @Composable {
            // Two lines are as tall as the button, and would lose the room it gives up.
            Column(Modifier.padding(vertical = if (missed.onRule == null) 0.dp else BUTTON_ROOM), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    if (missed.answered == null) stringResource(Res.string.asked_for_answer) else stringResource(Res.string.mistakes_you_answered, missed.answered),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (missed.putRight) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(stringResource(Res.string.missed_put_right), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        val open = missed.onRule
        if (open == null) answer() else {
            EndOrUnder(
                end = { TextButton(onClick = open, contentPadding = PaddingValues(horizontal = Spacing.s), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.mistake_rule)) } },
                // The room over and under the words of a button counts as the panel's own.
                modifier = Modifier.fillMaxWidth().bleedDown(BUTTON_ROOM),
                under = -BUTTON_ROOM,
                oneLine = true,
                reach = Spacing.s,
                main = answer,
            )
        }
    }
}

private val BUTTON_ROOM = 14.dp

/** Takes [by] less room at the top and at the bottom than it needs. */
private fun Modifier.bleedDown(by: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0))
    layout(placeable.width, (placeable.height - 2 * by.roundToPx()).coerceAtLeast(0)) { placeable.place(0, -by.roundToPx()) }
}

private fun pin(missed: MissedSentence): (@Composable () -> Unit)? {
    val page = missed.page ?: return null
    val sentence = missed.spoken ?: return null
    return { PinButton(sentence, missed.reason.orEmpty(), page) }
}

/** What to do next: a small [line] that says what it is, its [title], and what it is [about]. The page's main button starts it. */
@Composable
fun NextForYou(line: String, title: String, about: String?) {
    EndHeading(stringResource(Res.string.next_for_you))
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title, style = MaterialTheme.typography.headlineSmall)
            if (about != null) Text(about, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/**
 * One thing to look at again: the French, what it means or why it is right, and the way to its own
 * page if it has one. [end] is what else the row offers, and [lookOut] a pitfall to know about.
 */
class ReviewItem(
    val french: AnnotatedString,
    val detail: String?,
    val onOpen: (() -> Unit)? = null,
    val end: (@Composable RowScope.() -> Unit)? = null,
    val lookOut: LookOut? = null,
)

/** What is often got wrong with a word: its [title], a [text] that says it all or null, and the [links] to its pages. */
class LookOut(val title: String, val text: String?, val links: List<AppLink>, val onOpen: (AppLink) -> Unit)

/** How many rows show at least until the learner asks for the rest. */
private const val REVIEW_SHOWN = 3

/** What a round leaves to look at again under its [title], as many rows as the page has room for with [below] under them. */
@Composable
fun ReviewList(title: String, items: List<ReviewItem>, modifier: Modifier = Modifier, below: Dp = 0.dp) {
    if (items.isEmpty()) return
    var all by rememberSaveable { mutableStateOf(false) }
    // A button at the end makes a row taller than its two lines.
    val row = if (items.any { it.end != null }) 69.dp else 58.dp
    val shown = if (all) items else items.take(shownAtFirst(items.size, rowsThatFit(row, others = 340.dp + below)))
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        EndHeading(title)
        Panel(Modifier.fillMaxWidth()) {
            shown.forEachIndexed { i, item ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = Spacing.l))
                ReviewRow(item, arrows = items.any { it.onOpen != null })
            }
            if (shown.size < items.size) {
                HorizontalDivider(Modifier.padding(horizontal = Spacing.l))
                TextButton(onClick = { all = true }, modifier = Modifier.padding(horizontal = Spacing.xs).heightIn(min = 48.dp)) {
                    Text(stringResource(Res.string.review_show_more, items.size - shown.size))
                }
            }
        }
    }
}

@Composable
private fun ReviewRow(item: ReviewItem, arrows: Boolean) {
    val presses = remember { MutableInteractionSource() }
    val open = item.onOpen
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (open != null) Modifier.clickable(presses, LocalIndication.current, role = Role.Button, onClick = open) else Modifier)
            .heightIn(min = 48.dp)
            .padding(horizontal = Spacing.l, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EndOrUnder(end = { item.end?.let { Row(content = it) } }, modifier = Modifier.weight(1f), gap = Spacing.s) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(saidInFrench(item.french), style = ExampleStyle.copy(fontFamily = LocalCardFont.current, color = LocalContentColor.current))
                item.detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (open != null) {
            Spacer(Modifier.width(Spacing.s))
            CompositionLocalProvider(LocalRowPresses provides presses) { Chevron() }
        } else if (arrows) {
            // What stands at the end of the rows stays in line.
            Spacer(Modifier.width(Spacing.s + CHEVRON_SIZE))
        }
    }
}

/**
 * French words with their English at the end of the row, on one grey panel, each group under its small title.
 * A single group with nothing under the panel ([last]) shows as many of them as the page has room for.
 */
@Composable
fun WordBlock(vararg groups: Pair<String, List<ReviewItem>>, last: Boolean = false) {
    val shown = groups.filter { it.second.isNotEmpty() }
    if (shown.isEmpty()) return
    val rows = if (last && shown.size == 1) rowsThatFit(row = 48.dp, others = 480.dp) else REVIEW_SHOWN
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = Spacing.s)) {
            shown.forEach { (title, items) ->
                var all by rememberSaveable(title) { mutableStateOf(false) }
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.s).semantics { heading() },
                )
                val some = if (all) items else items.take(shownAtFirst(items.size, rows))
                some.forEachIndexed { i, item ->
                    if (i > 0) HorizontalDivider(Modifier.padding(horizontal = Spacing.l))
                    WordRow(item)
                    item.lookOut?.let { WordPitfall(it) }
                }
                if (some.size < items.size) {
                    TextButton(onClick = { all = true }, modifier = Modifier.padding(horizontal = Spacing.xs).heightIn(min = 48.dp)) {
                        Text(stringResource(Res.string.review_show_more, items.size - some.size))
                    }
                }
            }
        }
    }
}

@Composable
private fun WordRow(item: ReviewItem) {
    val open = item.onOpen
    val french = @Composable { Text(saidInFrench(item.french), style = ExampleStyle.copy(fontFamily = LocalCardFont.current, color = LocalContentColor.current)) }
    val modifier = Modifier
        .fillMaxWidth()
        .then(if (open != null) Modifier.clickable(role = Role.Button, onClick = open) else Modifier)
        .heightIn(min = 48.dp)
        .padding(horizontal = Spacing.l, vertical = Spacing.s)
    val detail = item.detail
    if (detail == null) {
        Box(modifier, contentAlignment = Alignment.CenterStart) { french() }
    } else {
        WordAndMeaning(
            word = french,
            meaning = { Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End) },
            modifier = modifier,
        )
    }
}

/** Under the word it is about, and plain, since it is there to read and not to put right. */
@Composable
private fun WordPitfall(about: LookOut) {
    Column(Modifier.fillMaxWidth().padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.s), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(about.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        about.text?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        LinkChips(about.links, about.onOpen)
    }
}

/** Adds something missed to the learner's cards, or says that it is there. */
@Composable
fun AddButton(added: Boolean, onAdd: () -> Unit) {
    FilledTonalButton(
        onClick = onAdd,
        shapes = pressShapes(),
        enabled = !added,
        // Nothing left to press, so it reads as a note.
        colors = ButtonDefaults.filledTonalButtonColors(
            disabledContainerColor = Color.Transparent,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = if (added) null else panelOutline(),
        modifier = Modifier.heightIn(min = 48.dp).widthIn(max = 160.dp),
    ) {
        Text(stringResource(if (added) Res.string.gender_in_fsrs else Res.string.gender_add_to_fsrs), textAlign = TextAlign.Center)
    }
}

/** The sound of a round that is over, once each time its end comes on screen and not again after a rotation. */
@Composable
fun EndSound(settings: Settings) {
    val sounds = appContainer().sounds
    var played by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (played) return@LaunchedEffect
        played = true
        sounds.play(Sound.Done, settings)
    }
}

/** [gap] in [text] filled with [answer], which is bold and in the accent colour; [show] writes French the learner's way. */
@Composable
fun filledIn(text: String, gap: String, answer: String, show: @Composable (String) -> String = { fr(it) }): AnnotatedString {
    val whole = show(Lessons.fill(text, answer, gap))
    val bold = show(answer)
    // Spacing can add a character or two before the gap, never take the answer's own away.
    val at = if (gap in text) whole.indexOf(bold, (text.indexOf(gap) - 2).coerceAtLeast(0)) else -1
    val style = answerStyle()
    return buildAnnotatedString {
        append(whole)
        if (at >= 0) addStyle(style, at, at + bold.length)
    }
}

/** How the right word stands out in a sentence. */
@Composable
fun answerStyle() = SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
