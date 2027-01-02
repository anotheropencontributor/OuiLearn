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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.LocalHighContrast
import app.ouilearn.ui.theme.Spacing

/**
 * A block of related things set on a slightly darker ground with large corners, with no shadow, and
 * an outline only with **Higher contrast** ([panelOutline]). Screens group content in these rather
 * than in outlined cards.
 */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier, shape = MaterialTheme.shapes.large, colors = panelColors(), border = panelOutline(), content = content)
}

/** A [Panel] that opens something when pressed. A [Chevron] in it moves with the press. [open] tints the one whose page is beside the list, and a screen reader hears it as selected. */
@Composable
fun Panel(onClick: () -> Unit, modifier: Modifier = Modifier, open: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val presses = remember { MutableInteractionSource() }
    Card(
        onClick = pressInList(open, onClick),
        modifier = modifier.semantics {
            role = Role.Button
            if (open) selected = true
        },
        shape = MaterialTheme.shapes.large,
        colors = if (open) {
            CardDefaults.cardColors(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        } else {
            panelColors()
        },
        // Material lifts a card under the mouse, and its shadow shows around the corners.
        elevation = CardDefaults.cardElevation(hoveredElevation = 0.dp),
        border = panelOutline(),
        interactionSource = presses,
    ) {
        val column = this
        CompositionLocalProvider(LocalRowPresses provides presses) { column.content() }
    }
}

/**
 * The margins of a panel that starts with a title or French and ends in a button, a bar, a tag, or
 * small print. A line of text has room of its own over its capitals, so with the same margin all
 * round the space at the top looks the larger one.
 */
val TitledMargins = PaddingValues(start = Spacing.l, end = Spacing.l, top = Spacing.m, bottom = Spacing.l)

/** The same for a panel or a tile whose first line is a headline. That has more room over its capitals, the more the larger the text. */
@Composable
fun headlineMargins(inset: Dp = Spacing.l): PaddingValues {
    val over = with(LocalDensity.current) { MaterialTheme.typography.headlineSmall.lineHeight.toDp() } * OVER_CAPITALS
    return PaddingValues(start = inset, end = inset, top = (inset - over).coerceAtLeast(0.dp), bottom = inset)
}

/**
 * These margins have less room over the first line than under the last, so the middle of what they hold is over
 * the middle of the card. What stands at the end of the card is this much lower, in the middle of what is seen.
 */
internal val PaddingValues.middleDrop: Dp get() = (calculateBottomPadding() - calculateTopPadding()) / 2

/** The part of a headline's line that is over its capitals. */
private const val OVER_CAPITALS = 0.3f

/** A row of a [Panel] that opens something when pressed. A [Chevron] in it moves with the press. */
@Composable
fun PressRow(onClick: () -> Unit, modifier: Modifier = Modifier, minHeight: Dp = 56.dp, above: Dp = 10.dp, side: Dp = Spacing.l, content: @Composable RowScope.() -> Unit) {
    val presses = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            .clickable(presses, LocalIndication.current, role = Role.Button, onClick = onClick)
            .heightIn(min = minHeight)
            .padding(horizontal = side, vertical = above),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        val row = this
        CompositionLocalProvider(LocalRowPresses provides presses) { row.content() }
    }
}

@Composable
private fun panelColors() = CardDefaults.cardColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor = MaterialTheme.colorScheme.onSurface,
)

/**
 * The outline of a panel, a tile, a note, or a pale filled button with **Higher contrast** on: their
 * grounds are close to the page's colour. Null without it.
 */
@Composable
fun panelOutline(): BorderStroke? =
    if (LocalHighContrast.current) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
