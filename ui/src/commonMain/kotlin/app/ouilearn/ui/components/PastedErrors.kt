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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ouilearn.ui.res.Res
import app.ouilearn.ui.res.errors_copy_end
import app.ouilearn.ui.res.errors_line
import app.ouilearn.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource

/** A line of a pasted text or routine that can't be used: its number, how it was written, and why. */
@Immutable
data class ShownError(val line: Int?, val written: String, val reason: String)

/** [errors] in one panel, each with its line as it was written. */
@Composable
fun PastedErrors(errors: List<ShownError>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Panel(modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            errors.forEachIndexed { i, error ->
                if (i > 0) HorizontalDivider(color = colors.outlineVariant)
                // A screen reader hears a line, what it says, and what is wrong with it as one thing.
                Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    val number = error.line?.let { stringResource(Res.string.errors_line, it) }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        Icon(Icons.Outlined.Close, contentDescription = null, tint = colors.error, modifier = Modifier.size(20.dp))
                        Text(number ?: error.reason, style = MaterialTheme.typography.titleSmall)
                    }
                    if (error.written.isNotEmpty()) {
                        Surface(shape = MaterialTheme.shapes.small, color = colors.background, border = panelOutline(), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                error.written,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = WRITTEN_LINES,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = Spacing.m, vertical = Spacing.s),
                            )
                        }
                    }
                    if (number != null) Text(error.reason, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** [errors] as a message to whoever wrote the text, after [intro], which says what it is about. */
@Composable
fun errorsAsText(intro: String, errors: List<ShownError>): String {
    val lines = errors.map { error ->
        val number = error.line?.let { stringResource(Res.string.errors_line, it) }
        if (number == null) error.reason else "$number: ${error.written}\n${error.reason}"
    }
    return (listOf(intro) + lines + stringResource(Res.string.errors_copy_end)).joinToString("\n\n")
}

/** Enough to know a line by. The rest of a long paragraph would only push the reason away. */
private const val WRITTEN_LINES = 3
