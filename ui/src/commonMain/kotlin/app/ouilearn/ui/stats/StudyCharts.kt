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

package app.ouilearn.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ouilearn.data.Maturity
import app.ouilearn.ui.components.EndOrUnder
import app.ouilearn.ui.components.Panel
import app.ouilearn.ui.components.WholeWords
import app.ouilearn.ui.components.grouped
import app.ouilearn.ui.components.linesToSize
import app.ouilearn.ui.components.rememberGrowth
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.maturity_mature
import app.ouilearn.ui.res.maturity_young
import app.ouilearn.ui.res.stats_cards
import app.ouilearn.ui.res.stats_cards_each
import app.ouilearn.ui.res.stats_chart_summary
import app.ouilearn.ui.res.stats_goal_line_legend
import app.ouilearn.ui.res.status_ignored
import app.ouilearn.ui.res.status_learning
import app.ouilearn.ui.res.status_mastered
import app.ouilearn.ui.res.status_new
import app.ouilearn.ui.res.status_shaky
import app.ouilearn.ui.theme.LocalHighContrast
import app.ouilearn.ui.theme.Spacing
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun Figure(label: String, value: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.headlineSmall.fontSize))
            Text(
                label,
                style = MaterialTheme.typography.bodySmall.linesToSize(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // Three tiles share a row: at large text a long word shrinks rather than splitting.
                autoSize = WholeWords(min = 5.sp, max = MaterialTheme.typography.bodySmall.fontSize),
            )
        }
    }
    // A figure with a list behind it, such as lessons done, opens that list.
    if (onClick != null) {
        Panel(onClick = onClick, modifier = modifier.semantics(mergeDescendants = true) {}) { content() }
    } else {
        Panel(modifier.semantics(mergeDescendants = true) {}) { content() }
    }
}

/** The top of the scale, always a value whose half, written beside the middle line, is whole. */
internal fun niceChartCeiling(rawMax: Int): Int {
    if (rawMax <= 4) return 4
    val step = when {
        rawMax <= 20 -> 4
        rawMax <= 50 -> 10
        rawMax <= 100 -> 20
        else -> 50
    }
    return ((rawMax + step - 1) / step) * step
}

@Composable
internal fun ChartCard(
    title: String,
    values: List<Int>,
    labels: List<String>,
    color: Color,
    startLabel: String,
    midLabel: String,
    endLabel: String,
    goalLine: Int?,
    modifier: Modifier = Modifier,
) {
    if (values.isEmpty()) return
    val rawMax = maxOf(values.maxOrNull() ?: 0, goalLine ?: 0)
    val ceiling = niceChartCeiling(rawMax)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val goalColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
    val summary = pluralStringResource(Res.plurals.stats_chart_summary, values.sum(), grouped(values.sum()))
    val growth = rememberGrowth()
    var selected by remember(values.size) { mutableStateOf<Int?>(null) }

    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EndOrUnder(
                end = {
                    val readout = selected?.let { idx ->
                        val label = labels.getOrNull(idx).orEmpty()
                        val count = values.getOrElse(idx) { 0 }
                        "$label · ${pluralStringResource(Res.plurals.stats_chart_summary, count, grouped(count))}"
                    } ?: summary
                    Text(
                        readout,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                gap = Spacing.xs,
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            }
            Row(Modifier.fillMaxWidth().height(132.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Y-axis scale labels aligned with the top, middle, and bottom gridlines.
                Column(
                    Modifier.widthIn(min = 28.dp).fillMaxHeight().clearAndSetSemantics {},
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(grouped(ceiling), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Text(grouped(ceiling / 2), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    Text("0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
                Canvas(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pointerInput(values) {
                            detectTapGestures { offset ->
                                val idx = ((offset.x / size.width) * values.size).toInt().coerceIn(0, values.lastIndex)
                                selected = if (selected == idx) null else idx
                            }
                        }
                        .semantics { contentDescription = "$title, $summary" },
                ) {
                    // Horizontal gridlines at 0%, 50%, 100%.
                    val gridStroke = 1.dp.toPx()
                    listOf(0f, size.height / 2f, size.height - gridStroke / 2f).forEach { y ->
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = gridStroke)
                    }
                    // Dashed daily goal line on the 30-day review chart.
                    if (goalLine != null && goalLine in 1..ceiling) {
                        val gy = size.height * (1f - goalLine.toFloat() / ceiling)
                        drawLine(
                            color = goalColor,
                            start = Offset(0f, gy),
                            end = Offset(size.width, gy),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        )
                    }
                    val slot = size.width / values.size
                    val barWidth = (slot * 0.68f).coerceAtLeast(2.dp.toPx())
                    val grown = growth.value
                    values.forEachIndexed { i, v ->
                        if (v > 0) {
                            val x = i * slot + (slot - barWidth) / 2f
                            val rise = (grown * 1.5f - 0.5f * i / values.size).coerceIn(0f, 1f)
                            val h = (size.height * v / ceiling * rise).coerceAtLeast(3.dp.toPx())
                            val barColor = when {
                                selected == null || selected == i -> color
                                else -> color.copy(alpha = 0.35f)
                            }
                            drawRoundRect(
                                barColor,
                                Offset(x, size.height - h),
                                Size(barWidth, h),
                                CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            )
                        }
                    }
                }
            }
            ChartEnds(startLabel, midLabel, endLabel, Modifier.padding(start = 36.dp))
            if (goalLine != null && goalLine > 0) {
                Text(
                    stringResource(Res.string.stats_goal_line_legend, goalLine),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 36.dp),
                )
            }
        }
    }
}

/** The labels under a chart: its two ends, the last on a line of its own where they would touch, and its [middle] where the three have room beside each other. */
@Composable
private fun ChartEnds(start: String, middle: String, end: String, modifier: Modifier) {
    Layout(
        content = {
            listOf(start, middle, end).forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        },
        modifier = modifier,
    ) { labels, constraints ->
        val width = constraints.maxWidth
        val (first, mid, last) = labels.map { it.measure(Constraints(maxWidth = width)) }
        val spare = width - first.width - mid.width - last.width
        val lastTop = if (first.width + Spacing.s.roundToPx() + last.width <= width) 0 else first.height
        layout(width, maxOf(first.height, lastTop + last.height)) {
            first.placeRelative(0, 0)
            if (spare >= Spacing.s.roundToPx() * 2) mid.placeRelative((first.width + spare / 2f).roundToInt(), 0)
            last.placeRelative(width - last.width, lastTop)
        }
    }
}

/** How the cards are spread across stages, as one bar and a list with a colour key. */
@Composable
internal fun CardsCard(counts: Map<Maturity, Int>, modifier: Modifier = Modifier) {
    val total = counts.values.sum()
    val colors = Maturity.entries.associateWith { maturityColor(it) }
    val empty = MaterialTheme.colorScheme.surfaceContainerLow
    val growth = rememberGrowth(durationMs = 800)
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(Res.string.stats_cards), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(stringResource(Res.string.stats_cards_each), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (total > 0) {
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clearAndSetSemantics {},
                ) {
                    drawRect(colors.getValue(Maturity.New).copy(alpha = 0.4f))
                    var x = 0f
                    val width = size.width * growth.value
                    Maturity.entries.forEach { m ->
                        val n = counts[m] ?: 0
                        if (n > 0) {
                            val w = width * n / total
                            if (m == Maturity.Ignored) drawOutlined(Offset(x, 0f), Size(w, size.height), colors.getValue(m), empty)
                            else drawRect(colors.getValue(m), Offset(x, 0f), Size(w, size.height))
                            x += w
                        }
                    }
                }
            }
            Maturity.entries.forEach { m ->
                Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
                    val dot = if (m == Maturity.Ignored) Modifier.border(OUTLINE, colors.getValue(m), CircleShape) else Modifier.background(colors.getValue(m), CircleShape)
                    Spacer(Modifier.size(10.dp).then(dot))
                    Spacer(Modifier.width(10.dp))
                    Text(maturityLabel(m), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(grouped(counts[m] ?: 0), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private val OUTLINE = 1.5.dp

/** A part of a bar that is [empty] inside a line of [color]. The bar's own round end cuts its corners, so the line follows it. */
private fun DrawScope.drawOutlined(topLeft: Offset, size: Size, color: Color, empty: Color) {
    val line = OUTLINE.toPx()
    val end = CornerRadius(size.height / 2)
    val shape = Path().apply {
        addRoundRect(RoundRect(Rect(topLeft, size).deflate(line / 2), topRight = end, bottomRight = end))
    }
    drawRect(empty, topLeft, size)
    if (size.width > line * 2) drawPath(shape, color, style = Stroke(line)) else drawRect(color, topLeft, size)
}

@Composable
private fun maturityColor(m: Maturity): Color {
    val scheme = MaterialTheme.colorScheme
    return when (m) {
        Maturity.New -> scheme.outlineVariant
        // The colour deepens as a word settles.
        Maturity.Learning -> scheme.primary.copy(alpha = 0.5f)
        Maturity.Young -> comingFill()
        Maturity.Mature -> scheme.primary
        Maturity.Shaky -> scheme.error
        Maturity.Mastered -> scheme.onPrimaryContainer
        // Drawn as an outline, since a grey of its own would look like the one of new cards.
        Maturity.Ignored -> scheme.outline
    }
}

/** Paler than the full colour: words on their way, and reviews still to come. */
@Composable
internal fun comingFill(): Color = MaterialTheme.colorScheme.primary.copy(alpha = if (LocalHighContrast.current) 0.85f else 0.75f)

@Composable
private fun maturityLabel(m: Maturity) = stringResource(
    when (m) {
        Maturity.New -> Res.string.status_new
        Maturity.Learning -> Res.string.status_learning
        Maturity.Young -> Res.string.maturity_young
        Maturity.Mature -> Res.string.maturity_mature
        Maturity.Shaky -> Res.string.status_shaky
        Maturity.Mastered -> Res.string.status_mastered
        Maturity.Ignored -> Res.string.status_ignored
    },
)
