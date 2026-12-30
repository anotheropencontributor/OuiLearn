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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import app.ouilearn.ui.res.conj_fewer_tenses
import app.ouilearn.ui.res.phrase_loading
import app.ouilearn.ui.res.trainer_change
import app.ouilearn.ui.res.trainer_first_choice
import app.ouilearn.ui.res.trainer_last_choice
import app.ouilearn.ui.res.trainer_last_result
import app.ouilearn.ui.res.trainer_last_result_today
import app.ouilearn.ui.res.trainer_start
import app.ouilearn.ui.theme.Spacing
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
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
 * is told how tall the two columns are. [rest] comes under them all. [padding] is the Scaffold's.
 */
@Composable
fun TrainerPage(
    padding: PaddingValues,
    card: @Composable () -> Unit,
    choices: @Composable ColumnScope.(TrainerLayout) -> Unit,
    worth: @Composable ColumnScope.(TrainerLayout) -> Unit,
    rest: (@Composable ColumnScope.(TrainerLayout) -> Unit)? = null,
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
                if (shape != TrainerLayout.One) {
                    val columns = rememberFoldColumns(Spacing.xl, second = if (shape == TrainerLayout.Large) LARGE_SHARE else 1f)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = Spacing.s).then(columns.modifier),
                        horizontalArrangement = Arrangement.spacedBy(columns.gap),
                    ) {
                        Column(Modifier.weight(columns.first).readWhole().onSizeChanged { told(0, it.height) }) {
                            card()
                            worth(shape)
                        }
                        Column(Modifier.weight(columns.second).readWhole().onSizeChanged { told(1, it.height) }) { choices(shape) }
                    }
                    if (rest != null) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = Spacing.l)) { rest(shape) }
                    }
                } else {
                    Column(Modifier.widthIn(max = ReadableWidth * readingScale()).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = Spacing.s, bottom = Spacing.xl)) {
                        card()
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

/** The column of a trainer's page: the whole of a large window while it [starts], and nothing to keep to in a round, which centres itself. */
@Composable
fun TrainerColumn(starts: Boolean, content: @Composable () -> Unit) =
    PageColumn(if (starts) LargePageWidth * readingScale() else Dp.Unspecified, content = content)

/** Stops the voice when the page is left: a verb in every person or an ending's exceptions take a while to read. */
@Composable
fun QuietAfterwards() {
    val speaker = appContainer().speaker
    DisposableEffect(speaker) { onDispose { speaker.stop() } }
}

/**
 * What a trainer asks when **Start** is pressed: its [title], the rest under it in [lines], and how the
 * last round went. [label] says where the choice comes from. **Change** leads to every choice.
 */
@Composable
fun TrainerCard(
    title: String,
    lines: List<String>,
    label: StringResource,
    onStart: () -> Unit,
    onChange: (() -> Unit)?,
    result: TrainerResult? = null,
    ready: Boolean = true,
    loading: Boolean = false,
    problem: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.large, colors.primaryContainer, colors.onPrimaryContainer, border = panelOutline()) {
        Column(Modifier.padding(TitledMargins), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall.linesToSize(),
                modifier = Modifier.semantics { heading() },
                autoSize = WholeWords(min = 12.sp, max = MaterialTheme.typography.headlineSmall.fontSize),
            )
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (result != null) Text(lastResult(result), style = MaterialTheme.typography.bodyMedium)
            if (problem != null) Text(problem, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Spacing.xs))
            PanelButtons(Modifier.padding(top = Spacing.m)) {
                Button(onClick = onStart, shapes = pressShapes(), enabled = ready, modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 104.dp).keepsScrollArrowOff()) {
                    Text(stringResource(if (loading) Res.string.phrase_loading else Res.string.trainer_start))
                }
                if (onChange != null) {
                    TextButton(onClick = onChange, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.trainer_change)) }
                }
            }
        }
    }
}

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

/** A heading on a trainer's page, with a [link] at its end. While what is under it is still [waiting] to be read, the link only keeps its room. */
@Composable
fun TrainerHeading(text: String, link: String? = null, top: Dp = Spacing.m, waiting: Boolean = false, onLink: () -> Unit = {}) {
    EndOrUnder(
        // Its words, and not its edge, stand over the end of what is under it.
        end = { if (link != null) TextButton(onClick = onLink, enabled = !waiting, modifier = Modifier.heldBack(waiting), contentPadding = PaddingValues(horizontal = Spacing.s)) { Text(link) } },
        modifier = Modifier.fillMaxWidth().padding(top = top).heightIn(min = 48.dp),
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

/** [choices] one under the other, each a row to press. */
@Composable
fun TrainerChoices(choices: List<TrainerChoice>) {
    Panel(Modifier.fillMaxWidth()) {
        choices.forEachIndexed { i, choice ->
            if (i > 0) HorizontalDivider(Modifier.padding(horizontal = Spacing.l))
            PressRow(choice.onClick) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(choice.name, style = MaterialTheme.typography.titleSmall)
                    Text(choice.help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Chevron()
            }
        }
    }
}

/** What the card says over a choice, until the learner has [practised] with the trainer and after that. */
fun choiceLabel(practised: Boolean): StringResource = if (practised) Res.string.trainer_last_choice else Res.string.trainer_first_choice

/** The words of a line such as « Common verbs · typed · 10 questions », which starts with a capital. */
fun detailLine(vararg parts: String?): String = parts.filterNotNull().joinToString(" · ").replaceFirstChar { it.uppercase() }

/**
 * Single things to practise under [title], each started from its tile: four on a phone, as many as [wide] says where
 * there is room, and the rest once they are [asked] for. [all] names the way to them, and [what] says what
 * they are. A large window has them all at once, [across] to a row.
 */
@Composable
fun OneAtATime(
    title: String,
    tiles: List<ExampleTile>,
    layout: TrainerLayout,
    asked: Boolean,
    onAll: () -> Unit,
    all: String,
    what: String,
    wide: Int,
    across: Int,
) {
    val roomy = LocalWideLayout.current
    val large = layout == TrainerLayout.Large
    val columns = layout != TrainerLayout.One
    val shown = if (asked || large) tiles else tiles.take(if (roomy) wide else NARROW)
    val more = if (asked || large) stringResource(Res.string.conj_fewer_tenses) else all
    // In two columns the odd place at the end of the grid holds it instead.
    TrainerHeading(title, more.takeUnless { columns }, top = if (columns) 0.dp else Spacing.m, onLink = onAll)
    ExampleTileGrid(
        shown,
        columns = if (large) across else if (columns || !roomy) 2 else 3,
        minHeight = if (columns) 124.dp else 116.dp,
        last = if (!columns || large) null else { place ->
            Panel(onAll, place.semantics { role = Role.Button }) {
                Column(Modifier.weight(1f).padding(Spacing.l), verticalArrangement = Arrangement.Center) {
                    Text(more, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text(what, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
    )
}

private const val NARROW = 4
