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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.action_listen
import app.ouilearn.ui.res.action_more
import app.ouilearn.ui.res.action_next
import app.ouilearn.ui.res.conj_change_setup
import app.ouilearn.ui.res.mistakes_correct
import app.ouilearn.ui.res.mistakes_incorrect
import app.ouilearn.ui.res.round_place
import app.ouilearn.ui.res.round_question_of
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource

private val QUESTION_PADDING = 20.dp

/** The most of the page the feedback takes. A longer explanation scrolls inside its panel. */
private const val FEEDBACK_SHARE = 0.62f

/** Where the right answer stands, told to its [QuestionPage] so it can keep it in view. */
private val LocalRightAnswer = staticCompositionLocalOf<(LayoutCoordinates) -> Unit> { {} }

/**
 * One question of a drill, a trainer, or a lesson: the question and its answers in a page that
 * scrolls, and once it is [answered] the [feedback] at the foot, an [AnswerPanel] whose Next stands
 * in the same place every time. The panel takes room from the question instead of covering it, and
 * the page then scrolls to the right answer if that has gone out of sight. [key] names the
 * question. Once answered, a swipe to the left is the same as Next.
 */
@Composable
fun QuestionPage(
    key: Any?,
    answered: Boolean,
    onNext: () -> Unit,
    feedback: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    var page by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var rightAnswer by remember(key) { mutableStateOf<IntRange?>(null) }
    KeepInView(scroll, key, answered) { rightAnswer }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val most = maxHeight * FEEDBACK_SHARE
        Column(Modifier.fillMaxSize().sideSwipe(accepts = { it == Swipe.Next && answered }) { onNext() }) {
            ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.weight(1f).fillMaxWidth()) {
                Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    Column(
                        Modifier.fillMaxWidth().entrance(rememberArrival(key), rise = 16.dp).onGloballyPositioned { page = it }.padding(QUESTION_PADDING),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CompositionLocalProvider(
                            LocalRightAnswer provides { choice ->
                                page?.takeIf { it.isAttached && choice.isAttached }?.let {
                                    val top = it.localPositionOf(choice).y.roundToInt()
                                    rightAnswer = top..top + choice.size.height
                                }
                            },
                        ) { content() }
                    }
                }
            }
            if (answered) Box(Modifier.heightIn(max = most)) { feedback() }
        }
    }
}

/** Once the question is answered, scrolls just far enough to show the [place] of the right answer. */
@Composable
private fun KeepInView(scroll: ScrollState, key: Any?, answered: Boolean, place: () -> IntRange?) {
    val animate = LocalAnimations.current
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val margin = with(LocalDensity.current) { Spacing.m.roundToPx() }
    var shown by rememberSaveable(key) { mutableStateOf(false) }
    LaunchedEffect(key, answered) {
        if (!answered || shown) return@LaunchedEffect
        val span = snapshotFlow(place).filterNotNull().first()
        // The panel takes its room from the question in the frame it comes in.
        repeat(2) { withFrameNanos {} }
        shown = true
        val target = when {
            span.last + margin > scroll.value + scroll.viewportSize -> span.last + margin - scroll.viewportSize
            span.first - margin < scroll.value -> span.first - margin
            else -> return@LaunchedEffect
        }.coerceIn(0, scroll.maxValue)
        if (animate) scroll.animateScrollTo(target, spec) else scroll.scrollTo(target)
    }
}

/**
 * One answer to pick. Once the question is answered, the [right] one is ticked and a [wrong] pick
 * crossed, in words for a screen reader, so neither rests on its colour. [index] is its number key,
 * shown until then, unless [keys] is off.
 */
@Composable
fun AnswerChoice(text: String, index: Int, right: Boolean, wrong: Boolean, keys: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shapes = pressShapes(),
        colors = answerColors(right),
        border = answerBorder(wrong),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).rightAnswer(right),
    ) {
        if (keys) ChoiceKeyHint(index, Modifier.padding(end = 12.dp))
        Text(text, Modifier.weight(1f))
        AnswerMark(right, wrong)
    }
}

/** Tells the [QuestionPage] around it where the right answer is. */
@Composable
fun Modifier.rightAnswer(right: Boolean): Modifier {
    val tell = LocalRightAnswer.current
    return if (right) onGloballyPositioned(tell) else this
}

/** The tick on the [right] answer or the cross on a [wrong] pick. It draws nothing before the question is answered. */
@Composable
fun AnswerMark(right: Boolean, wrong: Boolean) {
    if (!right && !wrong) return
    Icon(
        if (right) Icons.Outlined.Check else Icons.Outlined.Close,
        contentDescription = stringResource(if (right) Res.string.mistakes_correct else Res.string.mistakes_incorrect),
        tint = if (right) LocalContentColor.current else MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(start = 12.dp).size(20.dp),
    )
}

/** Something to do with an answer besides going on, such as studying its word. One that is [done] is ticked and can't be pressed. */
class AnswerLink(val label: String, val done: Boolean = false, val onClick: () -> Unit)

/** How many of an answer's links stand in the panel. The rest are in its menu. */
private const val LINKS_SHOWN = 2

/** How far a link's button goes from a right answer's panel to Next's colour. */
private const val LINK_TINT = 0.16f

/**
 * What a question says once it is answered, at the foot of its [QuestionPage]: whether the answer
 * was [good], with a tick or a cross and the [title] in words, the right answer and the reason in
 * [content], a few [links], and Next. When there is more than fits, the text scrolls and Next stays.
 * [onListen] reads the French aloud.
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
    tags: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val container = verdictContainer(good)
    val ink = verdictInk(good)
    // Level with the corner panel's edge on a wide page.
    val margin = if (cornerOverview()) 20.dp else 12.dp
    val scroll = rememberScrollState()
    Surface(
        color = container,
        contentColor = ink,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = margin).entrance(rememberArrival(), rise = 12.dp),
    ) {
        Column(Modifier.padding(Spacing.l)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VerdictTitle(good, title, tags, Modifier.weight(1f).heightIn(min = 40.dp))
                if (onListen != null) {
                    val listen = stringResource(Res.string.action_listen)
                    Tip(listen) { IconButton(onClick = onListen) { Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = listen) } }
                }
                if (links.size > LINKS_SHOWN) MoreLinks(links.drop(LINKS_SHOWN))
            }
            ScrollCueBox(scroll, container, Modifier.weight(1f, fill = false), showArrow = false) {
                Column(Modifier.fillMaxWidth().verticalScroll(scroll)) {
                    Column(
                        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        content = content,
                    )
                    if (links.isNotEmpty()) {
                        SideBySideOrStacked(Modifier.fillMaxWidth().padding(top = Spacing.m), uneven = true) {
                            links.take(LINKS_SHOWN).forEach { LinkButton(it, if (good) lerp(container, colors.primary, LINK_TINT) else colors.secondaryContainer) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(Spacing.s))
            Button(onClick = onNext, shapes = pressShapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(next)
                NextKeyHint(Modifier.padding(start = 10.dp))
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

/** Right or Not quite, with its tick or cross, announced when it comes in. [tags] follow it, on a line of their own at large text sizes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VerdictTitle(good: Boolean, title: String, tags: (@Composable () -> Unit)? = null, modifier: Modifier = Modifier) {
    Row(modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
        VerdictIcon(good)
        Spacer(Modifier.width(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            tags?.invoke()
        }
    }
}

/** A soft blue on either panel, so it stays quieter than Next. */
@Composable
private fun LinkButton(link: AnswerLink, container: Color) {
    Button(
        onClick = link.onClick,
        enabled = !link.done,
        shapes = pressShapes(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = LocalContentColor.current,
        ),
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
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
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

/**
 * Where a round is, in one line under a narrow page's top bar: a bar and "3 of 10" for a round of
 * [size] questions, or [score] for one without an end. [onSetup] is the way back to the round's
 * choices. On a wide page the corner panel says it instead ([RoundOverview]), and this draws nothing.
 */
@Composable
fun RoundLine(position: Int = 0, size: Int = 0, score: String? = null, onSetup: (() -> Unit)? = null) {
    if (cornerOverview()) return
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = QUESTION_PADDING, end = if (onSetup == null) QUESTION_PADDING else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        if (score == null) {
            val total = size.coerceAtLeast(1)
            val place = position.coerceIn(1, total)
            val spoken = stringResource(Res.string.round_question_of, place, total)
            LinearProgressIndicator(
                progress = springProgress((place - 1f) / total),
                modifier = Modifier.weight(1f).clearAndSetSemantics {},
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                drawStopIndicator = {},
            )
            Text(
                stringResource(Res.string.round_place, place, total),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { contentDescription = spoken },
            )
        } else {
            Text(score, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        }
        if (onSetup != null) {
            val label = stringResource(Res.string.conj_change_setup)
            Tip(label) { IconButton(onClick = onSetup) { Icon(Icons.Outlined.Tune, contentDescription = label) } }
        }
    }
}
