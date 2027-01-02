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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.movableContentWithReceiverOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.action_more
import app.ouilearn.ui.res.action_next
import app.ouilearn.ui.res.aside_harder_missed
import app.ouilearn.ui.res.mistakes_also
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.verdict_shown
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource

private val QUESTION_PADDING = 20.dp

/** The most of the page the feedback takes. A longer explanation scrolls inside its panel. */
private const val FEEDBACK_SHARE = 0.62f

/** The same in the half of a page that has no question over it. */
private const val FOLDED_FEEDBACK_SHARE = 0.66f

/** About how tall a question and its feedback are together. A third of what a wide window has beyond that goes over them. */
private val TOGETHER = 600.dp

/** From this width, a question that is a text to read has its answers and its feedback beside it. */
private val APART_WIDTH = 840.dp

/** From this width, a low window has the feedback beside the question, since it would have no room under it. */
private val BESIDE_WIDTH = 480.dp

/** True for a question that has a half of the page to itself, where a word on its own is drawn larger. */
private val LocalAloneInHalf = compositionLocalOf { false }

/** What scrolls the answers of the [QuestionPage] around it. */
internal val LocalQuestionScroll = staticCompositionLocalOf<ScrollState?> { null }

/** Where the right answer stands, told to its [QuestionPage] so it can keep it in view. */
private val LocalRightAnswer = staticCompositionLocalOf<(LayoutCoordinates) -> Unit> { {} }

/**
 * One question of a drill, a trainer, or a lesson: the question and its answers in a page that
 * scrolls, and once it is [answered] the [feedback] at the foot, an [AnswerPanel] whose Next stands
 * in the same place every time. The panel takes room from the question instead of covering it, and
 * the page then scrolls to the right answer if that has gone out of sight. In a wide
 * window the feedback comes right under the answers and not at the foot of a page that is mostly empty. [key] names the
 * question. Once answered, a swipe to the left is the same as Next.
 *
 * What the question asks is in [ask], and what answers it in [content]. While a device stands half
 * open, the two and the feedback go to the halves on either side of its fold. A question answered
 * at the keyboard ([typed]) stays above a fold across the page, since the keyboard covers what is
 * below, all but the accents and buttons next to the fold. [apart] is for a question that is a text to read: a
 * wide window has the text on the left, and the answers and the feedback on the right. On a phone on its side,
 * the feedback has the right half to itself.
 */
@Composable
fun QuestionPage(
    key: Any?,
    answered: Boolean,
    onNext: () -> Unit,
    feedback: @Composable () -> Unit,
    typed: Boolean = false,
    apart: Boolean = false,
    ask: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    NewUnderFinger(key, answered, typed)
    // A long answer would go on over the next question.
    val speaker = appContainer().speaker
    DisposableEffect(speaker, key) { onDispose { speaker.stop() } }
    val scroll = questionScroll(key)
    // They move from one layout to the other as they are, with what was typed, picked, or opened in them.
    val nowAsked by rememberUpdatedState(ask)
    val nowOffered by rememberUpdatedState(content)
    val nowTold by rememberUpdatedState(feedback)
    val asked = remember { movableContentWithReceiverOf<ColumnScope> { nowAsked() } }
    val offered = remember { movableContentWithReceiverOf<ColumnScope> { nowOffered() } }
    val told = remember { movableContentOf { nowTold() } }
    val fold = LocalFold.current
    val typing = remember { booleanArrayOf(false) }
    val cursor = remember(fold) { AnswerCursor(comesBack = typing[0]) { typing[0] = it } }
    var page by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var rightAnswer by remember(key) { mutableStateOf<IntRange?>(null) }
    KeepInView(scroll, key, answered, low = LocalFold.current != null) { rightAnswer }
    val tellRightAnswer: (LayoutCoordinates) -> Unit = { choice ->
        page?.takeIf { it.isAttached && choice.isAttached }?.let {
            val top = it.localPositionOf(choice).y.roundToInt()
            rightAnswer = top..top + choice.size.height
        }
    }
    val swipes = Modifier.sideSwipe(accepts = { it == Swipe.Next && answered }) { onNext() }
    if (fold != null) {
        val arrival = rememberArrival(key)
        val together = typed && fold.across
        val keys = remember { KeysUnderFold() }
        val below = together && !keyboardFillsHalf(fold)
        FoldHalves(fold, swipes, first = {
            HalfColumn(if (together) scroll else questionScroll(key), Modifier.entrance(arrival, rise = 16.dp, inPlace = true).onGloballyPositioned { if (together) page = it }) {
                CompositionLocalProvider(LocalAloneInHalf provides !typed) { asked() }
                if (together) CompositionLocalProvider(LocalRightAnswer provides tellRightAnswer, LocalKeysUnderFold provides keys.takeIf { below }, LocalAnswerCursor provides cursor, LocalQuestionScroll provides scroll) { offered() }
            }
        }) {
            // No BoxWithConstraints around a HalfColumn, which is one itself: the content that moves out of two of them closes the app.
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (!together) {
                        // The arrow would stand on the answers in the little room the feedback leaves them.
                        HalfColumn(scroll, arrow = !answered, modifier = Modifier.entrance(arrival, rise = 16.dp, inPlace = true).onGloballyPositioned { page = it }) {
                            CompositionLocalProvider(LocalRightAnswer provides tellRightAnswer, LocalAnswerCursor provides cursor, LocalQuestionScroll provides scroll) { offered() }
                        }
                    } else if (!answered) {
                        HalfColumn(questionScroll(key), Modifier.entrance(arrival, rise = 16.dp, inPlace = true), middle = false) { keys.keys?.invoke() }
                    }
                }
                if (answered) Box(Modifier.takesAtMost(if (together) 1f else FOLDED_FEEDBACK_SHARE).pageFoot()) { told() }
            }
        }
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val most = maxHeight * FEEDBACK_SHARE
        val wide = LocalWideLayout.current
        // The room over a question is the same before and after it is answered.
        val over = if (wide) ((maxHeight - TOGETHER * readingScale()) / 3).coerceAtLeast(0.dp) else 0.dp
        val beside = answered && lowWindow() && maxWidth >= BESIDE_WIDTH
        val arrival = rememberArrival(key)
        val besideText = apart && wide && !beside && maxWidth >= APART_WIDTH * readingScale()
        // The field has left the fold by the time this is laid out, so what it left there is passed on.
        val moved = remember(cursor, besideText) { AnswerCursor(cursor.comesBack || typing[0], cursor.onMove).also { cursor.comesBack = false } }
        if (besideText) {
            Row(Modifier.fillMaxSize().then(swipes).padding(top = over)) {
                val textScroll = questionScroll(key)
                ScrollCueBox(textScroll, MaterialTheme.colorScheme.background, Modifier.weight(1f).fillMaxHeight()) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(textScroll).entrance(arrival, rise = 16.dp, inPlace = true).padding(QUESTION_PADDING),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) { asked() }
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.weight(1f, fill = false).fillMaxWidth()) {
                        Column(
                            Modifier.fillMaxWidth().verticalScroll(scroll).entrance(arrival, rise = 16.dp, inPlace = true).onGloballyPositioned { page = it }.padding(QUESTION_PADDING),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CompositionLocalProvider(LocalRightAnswer provides tellRightAnswer, LocalAnswerCursor provides moved, LocalQuestionScroll provides scroll) { offered() }
                        }
                    }
                    if (answered) Box(Modifier.heightIn(max = most).pageFoot()) { told() }
                }
            }
            return@BoxWithConstraints
        }
        val question: @Composable (Modifier) -> Unit = { modifier ->
            ScrollCueBox(scroll, MaterialTheme.colorScheme.background, modifier) {
                Box((if (wide) Modifier.fillMaxWidth() else Modifier.fillMaxSize()).verticalScroll(scroll)) {
                    Column(
                        Modifier.fillMaxWidth().entrance(arrival, rise = 16.dp, inPlace = true).onGloballyPositioned { page = it }.padding(QUESTION_PADDING),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        asked()
                        CompositionLocalProvider(LocalRightAnswer provides tellRightAnswer, LocalAnswerCursor provides moved, LocalQuestionScroll provides scroll) { offered() }
                    }
                }
            }
        }
        if (beside) {
            Row(Modifier.fillMaxSize().then(swipes)) {
                question(Modifier.weight(1f).fillMaxHeight())
                Box(Modifier.weight(1f).align(Alignment.Bottom)) { told() }
            }
            return@BoxWithConstraints
        }
        // A page with room for the text and its answers side by side is wider than the questions of other rounds. Without that room it keeps to their width.
        val narrow = if (apart) Modifier.wrapContentWidth().widthIn(max = LocalCentredColumn.current) else Modifier
        Column(Modifier.fillMaxSize().then(swipes).padding(top = over).then(narrow)) {
            question(Modifier.weight(1f, fill = !wide).fillMaxWidth())
            if (answered) Box(Modifier.heightIn(max = most).pageFoot()) { told() }
        }
    }
}

/** A scroll position that starts at the top again with each question, which would otherwise open where the last one was left. */
@Composable
private fun questionScroll(key: Any?): ScrollState = rememberSaveable(key, saver = ScrollState.Saver) { ScrollState(0) }

/** Limits what stands at the foot of a column to this [share] of the column's height. */
private fun Modifier.takesAtMost(share: Float) = layout { measurable, room ->
    val foot = measurable.measure(room.copy(minHeight = 0, maxHeight = (room.maxHeight * share).roundToInt()))
    layout(foot.width, foot.height) { foot.place(0, 0) }
}

/** Once the question is answered, scrolls just far enough to show the [place] of the right answer, or to the middle of a page with [low] room for it. */
@Composable
private fun KeepInView(scroll: ScrollState, key: Any?, answered: Boolean, low: Boolean, place: () -> IntRange?) {
    val animate = LocalAnimations.current
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val margin = with(LocalDensity.current) { Spacing.m.roundToPx() }
    val fade = with(LocalDensity.current) { FADE_ROOM.roundToPx() }
    var shown by rememberSaveable(key) { mutableStateOf(false) }
    LaunchedEffect(key, answered) {
        if (!answered || shown) return@LaunchedEffect
        val span = snapshotFlow(place).filterNotNull().first()
        // The panel takes its room from the question in the frame it comes in.
        repeat(2) { withFrameNanos {} }
        shown = true
        val target = when {
            low -> (span.first + span.last - scroll.viewportSize) / 2
            // Clear of the fade too, where there is more under it, but never so far that its top goes.
            span.last + fade > scroll.value + scroll.viewportSize -> minOf(span.last + fade - scroll.viewportSize, span.first - margin)
            span.first - margin < scroll.value -> span.first - margin
            else -> return@LaunchedEffect
        }.coerceIn(0, scroll.maxValue)
        if (animate) scroll.animateScrollTo(target, spec) else scroll.scrollTo(target)
    }
}

/**
 * One answer to pick. Once the question is [answered], the [right] one is ticked and a [wrong] pick
 * crossed, in words for a screen reader, so neither rests on its colour. [index] is its number key,
 * shown until then, unless [keys] is off.
 */
@Composable
fun AnswerChoice(text: String, index: Int, answered: Boolean, right: Boolean, wrong: Boolean, keys: Boolean = true, french: Boolean = true, onClick: () -> Unit) {
    AnswerButton(onClick, answered, right, wrong, (if (index == 0 && !answered) Modifier.arrowsStartHere() else Modifier).fillMaxWidth().heightIn(min = CHOICE_HEIGHT).rightAnswer(right), shape = CHOICE_SHAPE) {
        // The mark takes the key's place. The key does nothing any more, so the other choices lose theirs.
        if (right || wrong) AnswerMark(right) else if (keys && !answered) ChoiceKeyHint(index, Modifier.padding(end = 12.dp))
        WholeText(if (french) saidInFrench(text) else remember(text) { AnnotatedString(text) }, LocalTextStyle.current, Modifier.weight(1f))
    }
}

private val CHOICE_HEIGHT = 52.dp

/** A pill on one line. Several lines keep its corners: those of a pill that tall would cut into the first and the last line. */
private val CHOICE_SHAPE = RoundedCornerShape(CHOICE_HEIGHT / 2)

/** Tells the [QuestionPage] around it where the right answer is. */
@Composable
fun Modifier.rightAnswer(right: Boolean): Modifier {
    val tell = LocalRightAnswer.current
    return if (right) onGloballyPositioned(tell) else this
}

/** The tick before the [right] answer, or the cross before a wrong pick. */
@Composable
fun AnswerMark(right: Boolean) {
    Icon(
        if (right) Icons.Outlined.Check else Icons.Outlined.Close,
        contentDescription = stringResource(if (right) Res.string.mistakes_correct else Res.string.mistakes_incorrect),
        tint = if (right) LocalContentColor.current else MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(end = 12.dp).size(20.dp),
    )
}

/** Something to do with an answer besides going on, such as studying its word. One that is [done] is ticked and can't be pressed. */
class AnswerLink(val label: String, val done: Boolean = false, val onClick: () -> Unit)

/** Where the [label] rule behind a missed question is explained. */
class RuleLink(val label: String, val onClick: () -> Unit)

/** How many of an answer's links stand in the panel. The rest are in its menu. */
private const val LINKS_SHOWN = 2

/** How far a link's button goes from a right answer's panel to Next's colour. */
private const val LINK_TINT = 0.16f

/**
 * What a question says once it is answered, at the foot of its [QuestionPage]: whether the answer
 * was [good], with a tick or a cross and the [title] in words, the right answer and the reason in
 * [content], a few [links], and Next. When there is more than fits, the text scrolls and Next stays.
 * [rule] leads to the page that explains the question. [onListen] reads the French aloud. With [asked],
 * the learner asked for the answer rather than gave a wrong one, so there is no cross.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnswerPanel(
    good: Boolean,
    onNext: () -> Unit,
    title: String = stringResource(if (good) Res.string.mistakes_correct else Res.string.mistakes_incorrect),
    next: String = stringResource(Res.string.action_next),
    onListen: (() -> Unit)? = null,
    links: List<AnswerLink> = emptyList(),
    rule: RuleLink? = null,
    tags: (@Composable () -> Unit)? = null,
    asked: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val container = verdictContainer(good)
    val ink = verdictInk(good)
    // Level with the corner panel's edge on a wide page.
    val margin = if (cornerOverview()) 20.dp else 12.dp
    val scroll = rememberScrollState()
    // Half of a large phone that stands like a laptop is wide and low.
    val inOneRow = LocalFold.current?.across == true && LocalWideLayout.current
    Surface(
        color = container,
        contentColor = ink,
        shape = MaterialTheme.shapes.large,
        border = panelOutline(),
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = margin).entrance(rememberArrival(), rise = 12.dp),
    ) {
        // The end margin is each part's own, so that the scroll bar stands in it and not over the words.
        val buttons = onListen != null || links.size > LINKS_SHOWN
        // A button's icon is smaller than its room to touch, and the title lower than its own, which would look like a wider margin.
        Column(Modifier.padding(start = Spacing.l, top = if (buttons) Spacing.xs else Spacing.s, bottom = Spacing.l)) {
            Row(Modifier.padding(end = if (buttons) Spacing.xs else Spacing.l), verticalAlignment = Alignment.CenterVertically) {
                VerdictTitle(good.takeUnless { asked }, if (asked) stringResource(Res.string.verdict_shown) else title, tags, Modifier.weight(1f).heightIn(min = 40.dp))
                if (onListen != null) {
                    val listen = stringResource(Res.string.action_listen)
                    Tip(listen) { IconButton(onClick = onListen) { Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = listen) } }
                }
                if (links.size > LINKS_SHOWN) MoreLinks(links.drop(LINKS_SHOWN))
            }
            ScrollCueBox(scroll, container, Modifier.weight(1f, fill = false), showArrow = false, endsBare = true) {
                Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(end = Spacing.l)) {
                    Column(
                        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        content()
                        val aside = LocalAside.current
                        if (!good && aside?.harder == true) Text(stringResource(Res.string.aside_harder_missed, aside.level.name), style = MaterialTheme.typography.bodySmall)
                    }
                    if (rule != null) RuleRow(rule, Modifier.padding(top = Spacing.m))
                    if (links.isNotEmpty() && !inOneRow) {
                        SideBySideOrStacked(Modifier.fillMaxWidth().padding(top = Spacing.m), uneven = true) {
                            links.take(LINKS_SHOWN).forEach { LinkButton(it, if (good) lerp(container, colors.primary, LINK_TINT) else colors.secondaryContainer) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(Spacing.m))
            val goOn: @Composable (Modifier) -> Unit = { modifier ->
                Button(onClick = onNext, shapes = pressShapes(), modifier = modifier.pageFoot().heightIn(min = 52.dp)) {
                    Text(next)
                    NextKeyHint(Modifier.padding(start = 10.dp))
                }
            }
            if (inOneRow) {
                SideBySideOrStacked(Modifier.fillMaxWidth().padding(end = Spacing.l), uneven = true) {
                    links.take(LINKS_SHOWN).forEach { LinkButton(it, if (good) lerp(container, colors.primary, LINK_TINT) else colors.secondaryContainer) }
                    goOn(Modifier)
                }
            } else {
                goOn(Modifier.fillMaxWidth().padding(end = Spacing.l))
            }
        }
    }
}

/**
 * What a verdict stands on. Getting one wrong is part of learning, so it is a plain grey panel, with
 * red kept for the small cross. A right answer gets the colour.
 */
@Composable
fun verdictContainer(good: Boolean): Color = with(MaterialTheme.colorScheme) { if (good) secondaryContainer else surfaceContainer }

/** The text on a [verdictContainer]. */
@Composable
fun verdictInk(good: Boolean): Color = with(MaterialTheme.colorScheme) { if (good) onSecondaryContainer else onSurface }

@Composable
fun VerdictIcon(good: Boolean) {
    Icon(
        if (good) Icons.Outlined.CheckCircle else Icons.Outlined.HighlightOff,
        contentDescription = null,
        tint = if (good) LocalContentColor.current else MaterialTheme.colorScheme.error,
        modifier = Modifier.size(24.dp),
    )
}

/** Right or Not quite, with its tick or cross, announced when it comes in. Nothing was answered when [good] is null. [tags] follow it, on a line of their own at large text sizes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VerdictTitle(good: Boolean?, title: String, tags: (@Composable () -> Unit)? = null, modifier: Modifier = Modifier) {
    Row(modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
        if (good != null) {
            VerdictIcon(good)
            Spacer(Modifier.width(10.dp))
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            WholeText(title, MaterialTheme.typography.titleLarge)
            tags?.invoke()
        }
    }
}

/** Other right answers under the reason for this one. Two are enough to show that there are others. */
@Composable
fun AlsoRight(answers: List<String>) {
    if (answers.isEmpty()) return
    val shown = answers.take(2).joinToString(" / ")
    Text(stringResource(Res.string.mistakes_also, shown), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun RuleRow(rule: RuleLink, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = rule.onClick,
        shape = MaterialTheme.shapes.medium,
        color = colors.surface,
        contentColor = colors.onSurface,
        border = panelOutline(),
        modifier = modifier.fillMaxWidth().semantics { role = Role.Button },
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(OpenBook, contentDescription = null, tint = colors.primary)
            Text(rule.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Chevron()
        }
    }
}

/** A soft blue on either panel, so it stays quieter than Next. */
@Composable
private fun LinkButton(link: AnswerLink, container: Color) {
    // A link can go once it's used. Its focus would pass to the next one, which then takes Enter from Next.
    val focus = LocalFocusManager.current
    Button(
        onClick = {
            focus.clearFocus()
            link.onClick()
        },
        enabled = !link.done,
        shapes = pressShapes(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = LocalContentColor.current,
        ),
        border = if (link.done) null else panelOutline(),
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        if (link.done) Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.padding(end = 6.dp).size(18.dp))
        Text(link.label, textAlign = TextAlign.Center)
    }
}

@Composable
private fun MoreLinks(links: List<AnswerLink>) {
    var open by remember { mutableStateOf(false) }
    val more = stringResource(Res.string.action_more)
    Box {
        Tip(more) { IconButton(onClick = { open = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = more) } }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
            links.forEach { link ->
                DropdownMenuItem(
                    text = { Text(link.label) },
                    enabled = !link.done,
                    trailingIcon = if (link.done) { { Icon(Icons.Outlined.Check, contentDescription = null) } } else null,
                    onClick = {
                        open = false
                        link.onClick()
                    },
                )
            }
        }
    }
}

/** French up to this many letters is asked about as a headword; longer French, as a sentence. */
private const val HEADWORD_LETTERS = 20

/**
 * What a question asks, in the middle of the page: a small [line] such as "What does it mean?" with
 * its [tags] and the mark of [LocalAside] over it, and under it the word or sentence, large, which [content] draws in the style it
 * is given, small enough for the longest word of [asked]. [onListen] reads it aloud. A word taken in
 * at a [glance] is larger where it has half of a folded page to itself, and what isn't is no larger than a
 * sentence. A sentence with a gap gives [filled], the same with its answer, and [asked] stays the one with the gap once it is
 * answered. Both then have the same size and lines, and what is under them stays where it is.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Ask(
    line: String?,
    asked: String,
    filled: String = asked,
    onListen: (() -> Unit)? = null,
    glance: Boolean = true,
    tags: (@Composable () -> Unit)? = null,
    under: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable (TextStyle) -> Unit,
) {
    val sentence = asked.length > HEADWORD_LETTERS || !glance
    val usual = (if (sentence) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp, lineHeight = 40.sp))
        .copy(fontFamily = LocalCardFont.current, textAlign = TextAlign.Center)
    val larger = LocalAloneInHalf.current && !sentence
    val gap = if (larger) LARGER_WORD_GAP else WORD_GAP
    Column(
        // In the middle of its half already, and there is none to spare where the keyboard has the other one.
        Modifier.fillMaxWidth().padding(vertical = if (LocalFold.current == null) Spacing.m else 0.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val aside = LocalAside.current
        if (tags != null || aside != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                tags?.invoke()
                aside?.let { AsideTag(it) }
            }
        }
        if (line != null) CentredLine(line, MaterialTheme.typography.bodyMedium)
        BoxWithConstraints(contentAlignment = Alignment.Center) {
            val full = if (larger) usual.largerInHalf(asked, maxWidth) else usual
            val style = full.keepingWhole(if (filled == asked) asked else "$asked $filled", maxWidth)
            if (onListen != null) WordAndSpeaker(asked, style, onListen, gap) { content(style) }
            else Box(Modifier.asTallAsLetters(asked, style, balanced = !keepsItsLines(filled), other = filled)) { content(style) }
        }
        under?.invoke(this)
    }
}
