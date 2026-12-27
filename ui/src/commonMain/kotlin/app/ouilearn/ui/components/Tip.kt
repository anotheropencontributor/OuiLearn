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

import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import app.ouilearn.ui.platform.tooltipIsInTheWay

/** Where a [Tip] stands: beside the icons of a column, so that it doesn't cover the next one. */
enum class TipPlace { Below, Left, Right }

/**
 * The name of an icon-only button in a small label, shown while a mouse rests on it or after a long
 * press, as the tabs do, so an icon never has to be guessed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Tip(label: String, place: TipPlace = TipPlace.Below, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            when (place) {
                TipPlace.Below -> TooltipAnchorPosition.Below
                TipPlace.Left -> TooltipAnchorPosition.Left
                TipPlace.Right -> TooltipAnchorPosition.Right
            },
        ),
        // As in a sheet: on a page whose text can be selected, a press on the label would crash.
        tooltip = { PlainTooltip { DisableSelection { Text(label) } } },
        state = rememberTooltipState(),
        // Without its long press and hover the box adds nothing to the button for a screen reader.
        enableUserInput = !tooltipIsInTheWay(),
        content = content,
    )
}
