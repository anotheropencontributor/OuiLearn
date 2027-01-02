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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.ExampleStyle
import app.ouilearn.ui.theme.LocalCardFont
import app.ouilearn.ui.theme.Spacing

/**
 * A line of a page that leads to another: an [icon], its [name], a [line] about it, and an arrow.
 * [french] sets the name as French to learn, in the card font, and [frenchLine] says that the line is an example. [open] tints the row of the page
 * shown beside the list.
 */
@Composable
fun PlaceRow(
    icon: ImageVector?,
    name: String,
    line: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    french: Boolean = false,
    frenchLine: Boolean = false,
    open: Boolean = false,
    lines: Int = 2,
) {
    val presses = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(if (open) Modifier.background(colors.secondaryContainer) else Modifier)
            .clickable(presses, LocalIndication.current, role = Role.Button, onClick = pressInList(open, onClick))
            .semantics { if (open) selected = true }
            .heightIn(min = 56.dp)
            .padding(horizontal = PLACE_INSET, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (french) WholeText(saidInFrench(name), style = ExampleStyle.copy(fontFamily = LocalCardFont.current)) else WholeText(name, style = MaterialTheme.typography.titleSmall)
            if (!line.isNullOrEmpty()) {
                Text(if (frenchLine) saidInFrench(line) else AnnotatedString(line), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = if (largeText()) maxOf(lines, LARGE_LINES) else lines, overflow = TextOverflow.Ellipsis)
            }
        }
        Chevron(presses = presses)
    }
}

/** Large text takes twice the lines or more, so a line that is whole at the usual size isn't cut short. */
private const val LARGE_LINES = 5

/** How far a [PlaceRow] keeps what it holds from its edges, so a press shows around it. A page takes as much off its own margin. */
val PLACE_INSET = 8.dp

/** The line between two [PlaceRow]s. */
@Composable
fun PlaceDivider() = HorizontalDivider(Modifier.padding(horizontal = PLACE_INSET), color = MaterialTheme.colorScheme.outlineVariant)

/** The name of a group of rows on a page. */
@Composable
fun GroupHeading(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.semantics { heading() })
}
