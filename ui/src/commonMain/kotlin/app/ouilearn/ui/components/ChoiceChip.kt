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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The outline of what is chosen among several: its fill alone is faint in the quiet colour sets. */
val CHOSEN_OUTLINE = 1.5.dp

/**
 * How high a chip is drawn. Each keeps 48 dp to touch, so in [ChipRows] the lines end up as far apart
 * as the chips beside each other.
 */
private val CHIP_HEIGHT = 40.dp

/**
 * The height of a chip. One that large text or a long name makes taller gets the gap to the next line that the others have.
 * [line] is how high one line of its label is drawn, and [over] the padding over and under it.
 */
fun Modifier.chipHeight(line: TextUnit = 18.sp, over: Dp = 0.dp): Modifier = layout { measurable, constraints ->
    val chip = measurable.measure(constraints)
    // Up to 48 dp a chip measures the same, however high it is drawn, so its one line has to tell.
    val grown = (line.toDp() + over * 2 - CHIP_HEIGHT).coerceIn(0.dp, CHIP_GAP)
    val gap = (if (chip.height > TOUCH_SIZE.roundToPx()) CHIP_GAP else grown).roundToPx()
    layout(chip.width, chip.height + gap) { chip.placeRelative(0, gap / 2) }
}.heightIn(min = CHIP_HEIGHT)

/** What Material gives everything that can be pressed, however small it is drawn. */
internal val TOUCH_SIZE = 48.dp
internal val CHIP_GAP = 8.dp

/** Chips on as many lines as they need, evenly spaced across and down. Each is a [ChoiceChip] or has [chipHeight]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipRows(modifier: Modifier = Modifier, side: Alignment.Horizontal = Alignment.Start, content: @Composable FlowRowScope.() -> Unit) =
    FlowRow(modifier, Arrangement.spacedBy(CHIP_GAP, side), itemVerticalAlignment = Alignment.CenterVertically, content = content)

/**
 * A chip that is one of several choices. Chosen, it has an outline in the main colour besides its
 * fill, and with [tick] a tick, for a list with room for the chip to grow. [over] is the padding over and under
 * its label, so that a second line doesn't touch the edges.
 */
@Composable
fun ChoiceChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    tick: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    over: Dp = 4.dp,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Box(Modifier.padding(vertical = over)) { label() } },
        modifier = modifier.chipHeight(over = over).heardAsTicked(selected),
        leadingIcon = leadingIcon ?: if (tick && selected) {
            { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
        trailingIcon = trailingIcon,
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
            selectedBorderWidth = CHOSEN_OUTLINE,
        ),
    )
}
