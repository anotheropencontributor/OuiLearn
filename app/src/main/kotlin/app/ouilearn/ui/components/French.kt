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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import app.ouilearn.core.deck.Region
import app.ouilearn.core.text.Punctuation

/** The learner's main variety of French, which decides how punctuation is spaced on screen. */
val LocalRegion = staticCompositionLocalOf { Region.France }

/** French text as it is punctuated in the learner's region (France: « Ça va ? », Québec: « Ça va? »). */
@Composable
fun fr(text: String): String = Punctuation.format(text, LocalRegion.current)
