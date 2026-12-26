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
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

private val FRENCH_ACCENTS = listOf("é", "è", "ê", "à", "â", "ç", "ù", "û", "ô", "î", "ï", "ë", "œ")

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
 * scrolls, or goes onto another line with [wrap], since scrolling sideways is awkward with a mouse.
 */
@Composable
fun FrenchAccentBar(onInsert: (String) -> Unit, modifier: Modifier = Modifier, wrap: Boolean = false) {
    val gaps = Arrangement.spacedBy(6.dp)
    if (wrap) {
        FlowRow(modifier, gaps) { FRENCH_ACCENTS.forEach { AccentKey(it, onInsert) } }
    } else {
        val row = rememberLazyListState()
        LazyRow(modifier.fadingEnds(row), row, horizontalArrangement = gaps) { items(FRENCH_ACCENTS) { AccentKey(it, onInsert) } }
    }
}

/** Fades the row at the ends where more of it is out of sight, since a key cut off exactly at its edge looks like the last one. */
private fun Modifier.fadingEnds(row: LazyListState): Modifier = graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
    drawContent()
    val end = END_FADE.toPx().coerceAtMost(size.width / 2)
    if (row.canScrollBackward) drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, end), blendMode = BlendMode.DstIn)
    if (row.canScrollForward) drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - end, size.width), blendMode = BlendMode.DstIn)
}

private val END_FADE = 24.dp

@Composable
private fun AccentKey(accent: String, onInsert: (String) -> Unit) = SuggestionChip(onClick = { onInsert(accent) }, label = { Text(accent) })
