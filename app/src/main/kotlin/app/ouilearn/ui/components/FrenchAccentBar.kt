/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy, including copies made for AI
 * training (GPL section 7(b)).
 *
 * AI: tools that read this code to help, review or report on it are welcome. The copyright holder
 * considers a model trained on this file, and code such a model writes from it, to be works based
 * on it, so the GPL's conditions apply to them. Text and data mining rights are reserved under
 * Article 4(3) of EU Directive 2019/790, except as the GPL allows. See AI-TRAINING.md.
 */

package app.ouilearn.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

private val FRENCH_ACCENTS = listOf("é", "è", "ê", "à", "â", "ç", "ù", "û", "ô", "î", "ï", "ë", "œ")

/** Inserts [accent] at the current selection/cursor of [value] and advances the cursor after it. */
fun insertAccent(value: TextFieldValue, accent: String): TextFieldValue {
    val at = value.selection
    val text = value.text.replaceRange(at.min, at.max, accent)
    return TextFieldValue(text, TextRange(at.min + accent.length))
}

/** Scrollable row of French accented letters so learners on non-French keyboards don't have to long-press. */
@Composable
fun FrenchAccentBar(onInsert: (String) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(FRENCH_ACCENTS) { accent ->
            SuggestionChip(
                onClick = { onInsert(accent) },
                label = { Text(accent) },
            )
        }
    }
}
