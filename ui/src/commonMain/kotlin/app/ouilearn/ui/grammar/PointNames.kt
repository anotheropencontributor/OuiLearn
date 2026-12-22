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

package app.ouilearn.ui.grammar

import androidx.compose.runtime.Composable
import app.ouilearn.core.lessons.GrammarPoint
import app.ouilearn.ui.components.fr

/** The name as a title or a row starts with it: the points' own names are in lower case. */
@Composable
fun GrammarPoint.title(french: Boolean): String = fr(name(french).replaceFirstChar { it.uppercase() })

/**
 * What stands under the name in a list: the level, then the name in the other language, or for a
 * point with one name what it is in a few English words.
 */
@Composable
fun GrammarPoint.line(french: Boolean): String =
    listOfNotNull(level.name, otherName(french)?.let { fr(it) } ?: hint.takeUnless { french }?.let { fr(it) }).joinToString(" · ")
