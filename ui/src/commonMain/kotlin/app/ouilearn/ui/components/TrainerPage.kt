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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ouilearn.data.Settings
import app.ouilearn.data.StudyDay
import app.ouilearn.data.Trainer
import app.ouilearn.data.TrainerResult
import app.ouilearn.ui.platform.AppServices
import app.ouilearn.ui.platform.DateStyle
import app.ouilearn.ui.platform.nowMillis
import app.ouilearn.ui.platform.rememberDateFormatter
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.phrase_loading
import app.ouilearn.ui.res.trainer_change
import app.ouilearn.ui.res.trainer_last_result
import app.ouilearn.ui.res.trainer_last_result_today
import app.ouilearn.ui.res.trainer_start
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** From this width, a trainer's first page has its card and its yellow panel in one column and the single choices in another. */
val TrainerColumnsWidth = 840.dp

/** From this width the single choices have the larger part of the page, in several columns of their own. */
private val TRAINER_LARGE_WIDTH = 1400.dp

/** The widest that two columns side by side get. */
val TwoColumnsMaxWidth = 1200.dp

/** How a trainer's first page stands: in [One] column, in [Two], or in two in a [Large] window, whose second is much the wider. */
enum class TrainerLayout { One, Two, Large }

/**
 * A trainer's first page: the [card] that says what will be asked, single [choices] to start at once,
 * and French [worth] keeping. On a wide page the choices stand beside the other two, and [onHeights]
 * is told how tall the two columns are. With [across], the card and what is worth keeping stand side by
 * side there, equally tall, and the choices have the whole width under them. What goes [under] the card
 * stands in its column. With [few] choices, they
 * stand under the card, and what is worth keeping has the other column. [rest] comes under them all.
 * [padding] is the Scaffold's.
 */
@Composable
fun TrainerPage(
    padding: PaddingValues,
    card: @Composable () -> Unit,
    choices: @Composable ColumnScope.(TrainerLayout) -> Unit,
    worth: @Composable ColumnScope.(TrainerLayout) -> Unit,
    rest: (@Composable ColumnScope.(TrainerLayout) -> Unit)? = null,
    across: Boolean = false,
    few: Boolean = false,
    under: @Composable () -> Unit = {},
    onHeights: (left: Int, right: Int) -> Unit = { _, _ -> },
) {
    QuietAfterwards()
    val scroll = rememberScrollState()
    val heights = remember { IntArray(2) }
    fun told(column: Int, height: Int) {
        heights[column] = height
        if (heights.all { it > 0 }) onHeights(heights[0], heights[1])
    }
    BoxWithConstraints(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val shape = when {
            !LocalWideLayout.current || maxWidth < TrainerColumnsWidth * readingScale() -> TrainerLayout.One
            maxWidth < TRAINER_LARGE_WIDTH * readingScale() -> TrainerLayout.Two
            else -> TrainerLayout.Large
        }
        ScrollCueBox(scroll, MaterialTheme.colorScheme.background, Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
                if (shape != TrainerLayout.One && across) {
                    val columns = rememberFoldColumns(Spacing.l)
                    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = Spacing.s, bottom = Spacing.xl)) {
                        Row(Modifier.fillMaxWidth().then(columns.modifier).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(columns.gap)) {
                            Column(Modifier.weight(columns.first).fillMaxHeight()) {
                                Box(Modifier.weight(1f), propagateMinConstraints = true) { card() }
                                under()
                            }
                            Column(Modifier.weight(columns.second).fillMaxHeight()) { worth(shape) }
                        }
                        choices(shape)
                        rest?.invoke(this, shape)
                    }
                } else if (shape != TrainerLayout.One) {
                    val columns = rememberFoldColumns(Spacing.xl, second = if (shape == TrainerLayout.Large && !few) LARGE_SHARE else 1f)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = Spacing.s).then(columns.modifier),
                        horizontalArrangement = Arrangement.spacedBy(columns.gap),
                    ) {
                        Column(Modifier.weight(columns.first).readWhole().onSizeChanged { told(0, it.height) }) {
                            card()
                            under()
                            if (few) choices(shape) else worth(shape)
                        }
                        Column(Modifier.weight(columns.second).readWhole().onSizeChanged { told(1, it.height) }) { if (few) worth(shape) else choices(shape) }
                    }
                    if (rest != null) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = Spacing.l)) { rest(shape) }
                    }
                } else {
                    Column(Modifier.widthIn(max = ReadableWidth * readingScale()).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = Spacing.s, bottom = Spacing.xl)) {
                        card()
                        under()
                        choices(shape)
                        worth(shape)
                        rest?.invoke(this, shape)
                    }
                }
            }
        }
    }
}

/** The choices' part of a large window, beside one part for the card. */
private const val LARGE_SHARE = 1.6f

/**
 * The column of a trainer's page: the whole of a large window while it [starts], and nothing to keep to in a round or
 * in its choices, which centre themselves. The top bar is [still] from the one to the other.
 */
@Composable
fun TrainerColumn(starts: Boolean, still: Boolean = starts, content: @Composable () -> Unit) {
    val large = LargePageWidth * readingScale()
    PageColumn(if (starts) large else Dp.Unspecified, bar = if (still) large else Dp.Unspecified, content = content)
}

/** A trainer's first page, or every choice while it is [changing]. Its top bar stays, as the two have the same. */
@Composable
internal fun TrainerSteps(changing: Boolean, content: @Composable (changing: Boolean) -> Unit) =
    SideSteps(if (changing) 1 else 0, Unit, "trainer") { step, _ ->
        // The column of the page is already the other step's while this one leaves.
        val width = if (step == 0) Modifier.wrapContentWidth().widthIn(max = LargePageWidth * readingScale()).fillMaxWidth() else Modifier
        Box(width, propagateMinConstraints = true) { content(step == 1) }
    }

/** The page under a trainer's [topBar]: its first one, or every choice while it is [changing]. */
@Composable
internal fun TrainerScaffold(changing: Boolean, topBar: @Composable () -> Unit, content: @Composable (PaddingValues, changing: Boolean) -> Unit) =
    PageScaffold(topBar = topBar) { padding -> TrainerSteps(changing) { content(padding, it) } }

/** Stops the voice when the page is left: a verb in every person or an ending's exceptions take a while to read. */
@Composable
fun QuietAfterwards() {
    val speaker = appContainer().speaker
    DisposableEffect(speaker) { onDispose { speaker.stop() } }
}

/**
 * What a trainer asks when **Start** is pressed: its [title] with a [label] over it, the [parts] that are
 * mixed, the rest in [lines], and how the last round went. **Change** leads to every choice. A [low] card
 * has **Start** beside its text where that leaves the text enough room.
 */
@Composable
fun TrainerCard(
    title: String,
    lines: List<String>,
    onStart: () -> Unit,
    onChange: (() -> Unit)?,
    label: String? = null,
    parts: List<String> = emptyList(),
    result: TrainerResult? = null,
    ready: Boolean = true,
    loading: Boolean = false,
    problem: String? = null,
    low: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.large, colors.primaryContainer, colors.onPrimaryContainer, border = panelOutline()) {
        val says = @Composable {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (label != null) Text(label, style = MaterialTheme.typography.labelLarge)
                Text(
                    title.keepingParts(", ", (WHOLE_NAME / LocalDensity.current.fontScale).toInt()),
                    style = MaterialTheme.typography.headlineSmall.linesToSize(),
                    modifier = Modifier.semantics { heading() },
                    autoSize = WholeWords(min = 12.sp, max = MaterialTheme.typography.headlineSmall.fontSize),
                )
                if (parts.isNotEmpty()) {
                    WrappingRow(gap = 6.dp, between = 6.dp) {
                        parts.forEach { Tag(it, colors.onPrimaryContainer.copy(alpha = PART_GROUND), colors.onPrimaryContainer) }
                    }
                }
                // As far from one line to the next as inside one that breaks.
                val even = MaterialTheme.typography.bodyMedium.copy(lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))
                val most = (WHOLE_PART / LocalDensity.current.fontScale).toInt()
                if (lines.isNotEmpty() || result != null || problem != null) Column {
                    lines.forEach { Text(it.keepingParts(" · ", most), style = even) }
                    if (result != null) Text(lastResult(result), style = even)
                    if (problem != null) Text(problem, style = even)
                }
            }
        }
        val start = @Composable {
            Button(onClick = onStart, shapes = pressShapes(), enabled = ready, modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 104.dp).keepsScrollArrowOff()) {
                Text(stringResource(if (loading) Res.string.phrase_loading else Res.string.trainer_start))
            }
        }
        val margins = if (label == null) headlineMargins() else TitledMargins
        if (low && onChange == null) {
            return@Surface EndOrUnder({ start() }, Modifier.padding(margins), gap = Spacing.l, under = 6.dp + Spacing.s, lower = margins.middleDrop) { says() }
        }
        // The buttons stay at the foot of a card that the one beside it makes taller.
        Column(Modifier.padding(margins), verticalArrangement = Arrangement.SpaceBetween) {
            says()
            PanelButtons(Modifier.padding(top = 6.dp + Spacing.s)) {
                start()
                if (onChange != null) {
                    OutlinedButton(
                        onClick = onChange,
                        shapes = pressShapes(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onPrimaryContainer),
                        border = BorderStroke(1.dp, colors.onPrimaryContainer.copy(alpha = CHANGE_OUTLINE)),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text(stringResource(Res.string.trainer_change)) }
                }
            }
        }
    }
}

/** How far the ground of a part stands out from the card. Four parts in the page's own colour would draw the eye before **Start**. */
private const val PART_GROUND = 0.12f
private const val CHANGE_OUTLINE = 0.6f

/** The longest part of a card's line, and of its title, that stays on one line at the usual text size. */
private const val WHOLE_PART = 20f
private const val WHOLE_NAME = 16f

/** The same text, which breaks after a [mark] and not inside a part of up to [most] letters: « 10 questions », « and 5 more ». A number stays with the words at its sides. */
internal fun String.keepingParts(mark: String, most: Int): String =
    split(mark).joinToString(mark.replaceFirst(" ·", "\u00A0·")) { if (it.length <= most) it.replace(' ', '\u00A0') else it.replace(BESIDE_A_NUMBER, "\u00A0") }

private val BESIDE_A_NUMBER = Regex(" (?=\\d)|(?<=\\d) ")

@Composable
private fun lastResult(result: TrainerResult): String {
    val today = studyToday()
    if (result.day == today) return stringResource(Res.string.trainer_last_result_today, result.right, result.asked)
    val day = LocalDate.fromEpochDays(result.day)
    val thisYear = day.year == LocalDate.fromEpochDays(today).year
    val date = rememberDateFormatter(if (thisYear) DateStyle.DayMonth else DateStyle.Medium)
    return stringResource(Res.string.trainer_last_result, result.right, result.asked, date(day))
}

/** The study day it is now, which starts at the hour chosen in Settings. */
@Composable
fun studyToday(): Long {
    val settings by appContainer().settingsState.collectAsStateWithLifecycle()
    return StudyDay((settings ?: Settings()).dayStartHour).dayNumber(nowMillis())
}

/** Keeps how a round of [trainer] went, for the card on its first page. A round with no answer leaves the last one. */
fun AppServices.keepResult(trainer: Trainer, right: Int, asked: Int) {
    if (asked <= 0) return
    scope.launch {
        settings.update { s ->
            val day = StudyDay(s.dayStartHour).dayNumber(nowMillis())
            s.copy(trainerResults = s.trainerResults + (trainer to TrainerResult(right.coerceIn(0, asked), asked, day)))
        }
    }
}

private const val LARGEST_TEXT = 1.5f

/** A heading on a trainer's page, with a [link] at its end. Its line has the same room over its words as under them, so it needs no more over it. While what is under it is still [waiting] to be read, the link only keeps its room. */
@Composable
fun TrainerHeading(text: String, link: String? = null, waiting: Boolean = false, onLink: () -> Unit = {}) {
    EndOrUnder(
        // Its words, and not its edge, stand over the end of what is under it.
        end = { if (link != null) TextButton(onClick = onLink, enabled = !waiting, modifier = Modifier.heldBack(waiting), contentPadding = PaddingValues(horizontal = Spacing.s)) { Text(link) } },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        gap = 0.dp,
        under = 0.dp,
        // At the largest text sizes a heading beside its link stood in a tall column of short lines.
        oneLine = LocalDensity.current.fontScale > LARGEST_TEXT,
        reach = Spacing.s,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = Spacing.s).semantics { heading() })
    }
}

/** One thing to practise at once: its [name] and what it asks. */
class TrainerChoice(val name: String, val help: String, val onClick: () -> Unit)

/** [choices] one under the other, each a row to press. With [fill], they share the height there is. */
@Composable
fun TrainerChoices(choices: List<TrainerChoice>, fill: Boolean = false) {
    Panel(Modifier.fillMaxWidth().then(if (fill) Modifier.fillMaxHeight() else Modifier)) {
        choices.forEachIndexed { i, choice ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = Spacing.l))
            PressRow(choice.onClick, if (fill) Modifier.weight(1f) else Modifier) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(choice.name, style = MaterialTheme.typography.titleSmall)
                    Text(choice.help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Chevron()
            }
        }
    }
}

/** The words of a line such as « Common verbs · typed · 10 questions », which starts with a capital. */
fun detailLine(vararg parts: String?): String = parts.filterNotNull().joinToString(" · ").replaceFirstChar { it.uppercase() }
