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

package app.ouilearn.ui.routine

import androidx.compose.runtime.Composable
import app.ouilearn.core.routine.Routine
import app.ouilearn.core.routine.numbers
import app.ouilearn.ui.components.fr
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.routine_title
import app.ouilearn.ui.res.routine_title_number
import org.jetbrains.compose.resources.stringResource

/** What a routine in use is called that has this [name], or else this [number] among those without one. */
@Composable
internal fun routineName(name: String?, number: Int?): String = when {
    name != null -> fr(name)
    number != null -> stringResource(Res.string.routine_title_number, number)
    else -> stringResource(Res.string.routine_title)
}

/** What [one] of the routines [inUse] is called. Several without a name have numbers, in the order that My routines has them. */
@Composable
internal fun routineName(one: Routine, inUse: List<Routine>): String =
    routineName(one.name, inUse.numbers().getOrNull(inUse.indexOfFirst { it.beside == one.beside }))
