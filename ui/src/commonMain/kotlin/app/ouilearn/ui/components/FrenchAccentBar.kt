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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp

internal val FRENCH_ACCENTS = listOf("é", "è", "ê", "à", "â", "ç", "ù", "û", "ô", "î", "ï", "ë", "œ")

/** The keys under a note: the same letters with ü, and the quotation marks. */
internal val NOTE_LETTERS = FRENCH_ACCENTS + listOf("ü", "«", "»")

/** Inserts [accent] at the current selection/cursor of [value] and advances the cursor after it. */
fun insertAccent(value: TextFieldValue, accent: String): TextFieldValue {
    val at = value.selection
    val text = value.text.replaceRange(at.min, at.max, accent)
    return TextFieldValue(text, TextRange(at.min + accent.length))
}

/**
 * French accented letters, so learners on non-French keyboards don't have to long-press. The row
 * scrolls, or with [wrap] makes equal rows, since scrolling sideways is awkward with a mouse.
 */
@Composable
fun FrenchAccentBar(onInsert: (String) -> Unit, modifier: Modifier = Modifier, wrap: Boolean = false, letters: List<String> = FRENCH_ACCENTS) {
    if (wrap) {
        EvenRows(modifier) { letters.forEach { AccentKey(it, onInsert) } }
    } else {
        val row = rememberLazyListState()
        LazyRow(modifier.fadingEnds(row), row, horizontalArrangement = Arrangement.spacedBy(KEY_GAP)) { items(letters) { AccentKey(it, onInsert) } }
    }
}

/** As few rows of [keys] as fit, each as long as the others but the last, so no key is left on a line of its own. */
@Composable
private fun EvenRows(modifier: Modifier, keys: @Composable () -> Unit) {
    Layout(keys, modifier) { measurables, room ->
        val gap = KEY_GAP.roundToPx()
        // Up to 48 dp it is only the room to touch, which the gaps beside a key leave it anyway.
        val natural = measurables.maxOf { it.maxIntrinsicWidth(Constraints.Infinity) }
        val least = if (natural > TOUCH_SIZE.roundToPx()) natural else KEY_WIDTH.roundToPx()
        val fit = if (room.hasBoundedWidth) ((room.maxWidth + gap) / (least + gap)).coerceIn(1, measurables.size) else measurables.size
        val rows = (measurables.size + fit - 1) / fit
        val inRow = (measurables.size + rows - 1) / rows
        val width = if (room.hasBoundedWidth) minOf((room.maxWidth - gap * (inRow - 1)) / inRow, KEY_WIDEST.roundToPx()).coerceAtLeast(1) else least
        val placed = measurables.map { it.measure(Constraints.fixedWidth(width)) }
        val height = placed.maxOf { it.height }
        layout(room.constrainWidth((width + gap) * inRow - gap), room.constrainHeight(height * rows)) {
            placed.forEachIndexed { i, key -> key.placeRelative(i % inRow * (width + gap), i / inRow * height) }
        }
    }
}

private val KEY_WIDTH = 44.dp
private val KEY_GAP = CHIP_GAP

/** Wide enough for the rows to end where the field above them does, unless the window is very wide. */
private val KEY_WIDEST = 160.dp

/** Fades the row at the ends where more of it is out of sight, since a key or chip cut off exactly at its edge looks like the last one. */
internal fun Modifier.fadingEnds(row: LazyListState): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
    drawContent()
    val end = END_FADE.toPx().coerceAtMost(size.width / 2)
    if (row.canScrollBackward) drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, end), blendMode = BlendMode.DstIn)
    if (row.canScrollForward) drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - end, size.width), blendMode = BlendMode.DstIn)
}

private val END_FADE = 24.dp

@Composable
private fun AccentKey(accent: String, onInsert: (String) -> Unit) = SuggestionChip(onClick = { onInsert(accent) }, modifier = Modifier.chipHeight(), label = { Text(accent, Modifier.fillMaxWidth(), textAlign = TextAlign.Center) })
