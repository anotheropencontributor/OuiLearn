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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import app.ouilearn.core.deck.Region
import app.ouilearn.core.mistakes.Mistake
import app.ouilearn.core.text.Punctuation

/** The learner's main variety of French, which decides how punctuation is spaced on screen. */
val LocalRegion = staticCompositionLocalOf { Region.France }

/**
 * Deck text as a screen shows it: punctuation spaced for the learner's region (France: « Ça va ? »,
 * Québec: « Ça va? ») and typographic apostrophes. The decks keep the apostrophe a keyboard types.
 */
@Composable
fun fr(text: String): String = Punctuation.display(text, LocalRegion.current)

/**
 * English deck text as a screen shows it, with the apostrophes and quotation marks the interface's
 * own English has. Text that can hold French as well (a note, an explanation, a title in either
 * language) goes through [fr], which does the same and spaces the French.
 */
fun en(text: String): String = Punctuation.typographic(text)

/** A mistake's title as [fr] shows it. The one about punctuation spacing sets the two regions side by side, so it stays as written. */
@Composable
fun Mistake.shownTitle(): String = if (verbatim) title else fr(title)
