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
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.list_last
import app.ouilearn.ui.res.list_more
import app.ouilearn.ui.res.list_two
import org.jetbrains.compose.resources.stringResource

/** [items] as a sentence lists them: "A1 and A2", "A1, A2, and B1". */
@Composable
fun inWords(items: List<String>): String = when (items.size) {
    0 -> ""
    1 -> items.single()
    2 -> stringResource(Res.string.list_two, items[0], items[1])
    else -> {
        var said = items.first()
        for (item in items.subList(1, items.size - 1)) said = stringResource(Res.string.list_more, said, item)
        stringResource(Res.string.list_last, said, items.last())
    }
}
