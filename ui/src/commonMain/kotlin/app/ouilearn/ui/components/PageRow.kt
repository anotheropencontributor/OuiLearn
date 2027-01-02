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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.theme.LocalAnimations
import app.ouilearn.ui.theme.Spacing

/** A row of a page that leads to another one: an [icon], a [title], a line of [detail], and the [Chevron]. [frenchDetail] is for an example, which a screen reader hears as French. */
@Composable
fun PageRow(icon: ImageVector, title: String, onClick: () -> Unit, modifier: Modifier = Modifier, detail: String? = null, frenchDetail: Boolean = false) {
    val presses = remember { MutableInteractionSource() }
    RowBody(icon, title, detail, frenchDetail, modifier.bleed(PLACE_INSET).clip(MaterialTheme.shapes.medium).clickable(presses, LocalIndication.current, role = Role.Button, onClick = onClick).padding(horizontal = PLACE_INSET)) {
        Chevron(presses = presses)
    }
}

/** What a [PageRow] looks like when it leads nowhere. */
@Composable
fun PlainRow(icon: ImageVector, title: String, modifier: Modifier = Modifier, detail: String? = null) = RowBody(icon, title, detail, frenchDetail = false, modifier) {}

/** A [PageRow] that unfolds [content] in its place instead of leaving the page. In a list where every [icon] would be the same, it has none. While it doesn't fold, the content is there without the row. */
@Composable
fun FoldRow(
    icon: ImageVector?,
    title: String,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    frenchDetail: Boolean = false,
    folds: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier) {
        if (folds) {
            RowBody(icon, title, detail, frenchDetail, Modifier.bleed(PLACE_INSET).clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onToggle).unfolds(open, onToggle).padding(horizontal = PLACE_INSET)) {
                FoldArrow(open, Modifier.size(20.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Unfold(open || !folds) { Column(Modifier.fillMaxWidth().padding(bottom = if (folds) Spacing.m else 0.dp), verticalArrangement = Arrangement.spacedBy(Spacing.m), content = content) }
    }
}

/** The arrow at the end of a row that unfolds: down, and turned up while it is [open]. */
@Composable
fun FoldArrow(open: Boolean, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    val turn = animateFloatAsState(
        if (open) 180f else 0f,
        if (LocalAnimations.current) MaterialTheme.motionScheme.fastSpatialSpec() else snap(),
        label = "fold",
    )
    Icon(Icons.Outlined.ExpandMore, contentDescription = null, tint = tint, modifier = modifier.graphicsLayer { rotationZ = turn.value })
}

/** The line between two rows of a page. */
@Composable
fun RowDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun RowBody(icon: ImageVector?, title: String, detail: String?, frenchDetail: Boolean, modifier: Modifier, end: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (detail != null) Text(if (frenchDetail) saidInFrench(detail) else AnnotatedString(detail), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        end()
    }
}
